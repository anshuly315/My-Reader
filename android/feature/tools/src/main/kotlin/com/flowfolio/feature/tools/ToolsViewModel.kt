@file:Suppress("LongMethod", "CyclomaticComplexMethod", "ThrowsCount", "MagicNumber")

package com.flowfolio.feature.tools

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowfolio.core.pdftools.PageRanges
import com.flowfolio.core.pdftools.PdfToolException
import com.flowfolio.core.pdftools.PdfToolkit
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A file the reader chose, copied into the app's cache so the tools can read it as a plain file. */
data class PickedFile(val file: File, val name: String)

data class ToolsState(
    val tool: PdfTool? = null,
    val files: List<PickedFile> = emptyList(),
    val options: ToolOptions = ToolOptions(),
    val running: Boolean = false,
    val results: List<File> = emptyList(),
    /** For results that are a smaller copy: how big the original was. */
    val before: Map<File, Long> = emptyMap(),
    /** One line about how the run went: an error, or what was saved. */
    val message: String? = null,
    val failed: Boolean = false
)

@HiltViewModel
class ToolsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val kit: PdfToolkit,
    aiSettings: com.flowfolio.core.ai.AiSettingsStore
) : ViewModel() {
    /** The AI provider in use, for the AI card on the Tools tab. */
    val ai: StateFlow<com.flowfolio.core.ai.AiConfig> = aiSettings.config

    private val _state = MutableStateFlow(ToolsState())
    val state: StateFlow<ToolsState> = _state.asStateFlow()

    private val work get() = File(context.cacheDir, "pdf-tools").apply { mkdirs() }

    /** Remembers each tool's last choices and the tools used most recently, on this phone only. */
    private val prefs = context.getSharedPreferences("pdf_tools", Context.MODE_PRIVATE)

    private val _recent = MutableStateFlow(
        prefs.getString(RECENT_KEY, "").orEmpty().split(',').mapNotNull { name ->
            PdfTool.entries.firstOrNull { it.name == name }
        }
    )

    /** The last few tools used, newest first, for the row above the grid. */
    val recent: StateFlow<List<PdfTool>> = _recent.asStateFlow()

    fun open(tool: PdfTool) {
        _state.value =
            ToolsState(tool = tool, options = ToolOptions.decode(prefs.getString(OPTIONS_KEY + tool.name, null)))
        val next = (listOf(tool) + _recent.value.filter { it != tool }).take(RECENT_COUNT)
        _recent.value = next
        prefs.edit().putString(RECENT_KEY, next.joinToString(",") { it.name }).apply()
    }

    fun close() {
        work.deleteRecursively()
        _state.value = ToolsState()
    }

    fun options(change: (ToolOptions) -> ToolOptions) = _state.update { it.copy(options = change(it.options)) }

    fun addFiles(uris: List<Uri>) {
        viewModelScope.launch {
            val tool = _state.value.tool ?: return@launch
            val added = withContext(Dispatchers.IO) { uris.mapNotNull { copyIn(it) } }
            _state.update {
                val single = tool.input == ToolInput.ONE_PDF || tool.input == ToolInput.BOOK
                val files = if (single) added.take(1) else it.files + added
                it.copy(files = files, results = emptyList(), message = null, failed = false)
            }
        }
    }

    fun removeFile(index: Int) = _state.update { it.copy(files = it.files.filterIndexed { i, _ -> i != index }) }

    fun moveFile(index: Int, delta: Int) = _state.update {
        val to = index + delta
        if (to !in
            it.files.indices
        ) {
            it
        } else {
            it.copy(files = it.files.toMutableList().apply { add(to, removeAt(index)) })
        }
    }

    private fun copyIn(uri: Uri): PickedFile? = runCatching {
        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "file"
        val dir = File(work, "in").apply { mkdirs() }
        val safe = name.replace(Regex("[^A-Za-z0-9._ -]"), "_")
        var f = File(dir, safe)
        var n = 1
        while (f.exists()) f = File(dir, "${n++}-$safe")
        context.contentResolver.openInputStream(uri)!!.use { input -> f.outputStream().use { input.copyTo(it) } }
        PickedFile(f, name)
    }.getOrNull()

    /** Runs the open tool on the chosen files. */
    fun run() {
        val s = _state.value
        val tool = s.tool ?: return
        if ((s.files.isEmpty() && tool.input != ToolInput.NONE) || s.running) return
        _state.update { it.copy(running = true, message = null, failed = false, results = emptyList()) }
        prefs.edit().putString(OPTIONS_KEY + tool.name, s.options.encode()).apply()
        viewModelScope.launch {
            note = null
            before = emptyMap()
            try {
                val results = kit.run { execute(tool, s.files.map { it.file }, s.options) }
                _state.update { it.copy(running = false, results = results, before = before, message = note) }
            } catch (e: PdfToolException) {
                _state.update { it.copy(running = false, message = e.message, failed = true) }
            }
        }
    }

    private fun execute(tool: PdfTool, input: List<File>, o: ToolOptions): List<File> {
        val out = File(work, "out/${System.currentTimeMillis()}").apply { mkdirs() }
        val first = input.firstOrNull() ?: File(out, "blank")
        val stem = first.nameWithoutExtension
        fun pdf(suffix: String) = File(out, "$stem-$suffix.pdf")
        val pageCount by lazy { kit.info(first, if (tool == PdfTool.UNLOCK) o.password else "").pages }
        fun pages() = PageRanges.parse(o.pages, pageCount)
        return when (tool) {
            PdfTool.MERGE -> listOf(File(out, "merged.pdf").also { kit.merge(input, it) })

            PdfTool.SPLIT -> kit.split(
                first,
                out,
                o.every.toIntOrNull() ?: throw bad("Pages per file must be a number.")
            )

            PdfTool.EXTRACT -> listOf(pdf("extract").also { kit.extractPages(first, it, pages()) })

            PdfTool.REMOVE -> listOf(pdf("trimmed").also { kit.removePages(first, it, pages()) })

            PdfTool.ROTATE -> listOf(pdf("rotated").also { kit.rotate(first, it, o.degrees, pages()) })

            PdfTool.REORDER -> listOf(
                pdf("reordered").also {
                    kit.reorder(first, it, PageRanges.parse(o.pages, pageCount))
                }
            )

            PdfTool.COMPRESS -> compress(input, out, o)

            PdfTool.PROTECT -> listOf(
                pdf("protected").also {
                    kit.protect(first, it, o.password, o.owner.ifEmpty { o.password })
                }
            )

            PdfTool.UNLOCK -> listOf(pdf("unlocked").also { kit.unlock(first, it, o.password) })

            PdfTool.METADATA -> listOf(
                pdf("details").also {
                    kit.setMetadata(first, it, o.title, o.author, o.subject, o.keywords)
                }
            )

            PdfTool.CROP -> listOf(
                pdf("cropped").also {
                    kit.crop(
                        first,
                        it,
                        o.margin.toFloatOrNull() ?: throw bad("Margin must be a number.")
                    )
                }
            )

            PdfTool.FLATTEN -> listOf(pdf("flat").also { kit.flattenForms(first, it) })

            PdfTool.BLANK_PAGES -> listOf(pdf("no-blanks").also { kit.removeBlankPages(first, it) })

            PdfTool.N_UP -> listOf(pdf("n-up").also { kit.nUp(first, it, o.perSheet) })

            PdfTool.SCALE_A4 -> listOf(pdf("a4").also { kit.scaleToA4(first, it) })

            PdfTool.BOOKLET -> listOf(pdf("booklet").also { kit.booklet(first, it) })

            PdfTool.SPLIT_BOOKMARKS -> kit.splitByBookmarks(first, out)

            PdfTool.REMOVE_ANNOTATIONS -> listOf(pdf("no-notes").also { kit.removeAnnotations(first, it) })

            PdfTool.COMPARE -> {
                if (input.size != 2) throw bad("Choose exactly two PDFs to compare.")
                listOf(File(out, "comparison.txt").also { it.writeText(kit.compare(first, input[1])) })
            }

            PdfTool.PDF_TO_IMAGES -> kit.pdfToImages(
                first,
                out,
                pages(),
                (o.dpi.toIntOrNull() ?: 150).coerceIn(36, 600),
                o.jpeg
            )
        }
    }

    private var note: String? = null

    /** The original size of each compressed file, for the list of results. */
    private var before: Map<File, Long> = emptyMap()

    /**
     * Compresses each of [input] into [out]. Files that could not be made smaller have no result, and one that can't be
     * read does not stop the others.
     */
    private fun compress(input: List<File>, out: File, o: ToolOptions): List<File> {
        val target = if (o.compress == CompressMode.TARGET) {
            val mb = o.targetMb.trim().replace(',', '.').toDoubleOrNull() ?: throw bad("Target size must be a number.")
            if (mb < 0.05) throw bad("Target size must be at least 0.05 MB.")
            (mb * MEGABYTE).toLong()
        } else {
            null
        }
        val pictures = pictureSettings(o)
        if (target == null && pictures == null) {
            throw bad("Picture resolution must be from 36 to 600 dpi, and quality from 1 to 100.")
        }
        val names = _state.value.files.associate { it.file to it.name }
        val done = mutableListOf<Pair<Compressed, File>>()
        input.forEachIndexed { i, file ->
            val name = names[file] ?: file.name
            val result = File(out, "${file.nameWithoutExtension}-compressed.pdf")
            val prefix = if (input.size > 1) "${i + 1} of ${input.size}: " else ""
            fun step(text: String) = _state.update { it.copy(message = prefix + text, failed = false) }
            step("Reading $name…")
            val report = try {
                kit.readable {
                    if (target != null) {
                        val r = kit.compressToSize(file, result, target, !o.keepText, ::step)
                        Compressed(name, file.length(), r.bytes.takeIf { result.exists() }, target, r)
                    } else {
                        Compressed(name, file.length(), kit.compress(file, result, pictures, ::step))
                    }
                }
            } catch (e: PdfToolException) {
                if (input.size == 1) throw e
                Compressed(name, file.length(), null, error = e.message)
            }
            done += report to result
        }
        note = compressReport(done.map { it.first })
        val made = done.filter { it.first.after != null }
        before = made.associate { (report, file) -> file to report.before }
        return made.map { it.second }
    }

    private fun bad(message: String) = PdfToolException(message)

    /** Copies the one result to the place the reader chose. */
    fun saveTo(uri: Uri) {
        val file = _state.value.results.firstOrNull() ?: return
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)!!.use { o -> file.inputStream().use { it.copyTo(o) } }
                }.isSuccess
            }
            _state.update { it.copy(message = if (ok) "Saved." else "Could not save the file.", failed = !ok) }
        }
    }

    /** Copies every result into the folder the reader chose. */
    fun saveAllTo(tree: Uri) {
        val files = _state.value.results
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val parent = DocumentsContract.buildDocumentUriUsingTree(
                        tree,
                        DocumentsContract.getTreeDocumentId(tree)
                    )
                    files.forEach { f ->
                        val doc = DocumentsContract.createDocument(context.contentResolver, parent, mimeOf(f), f.name)!!
                        context.contentResolver.openOutputStream(doc)!!.use { o ->
                            f.inputStream().use { it.copyTo(o) }
                        }
                    }
                }.isSuccess
            }
            _state.update {
                it.copy(message = if (ok) "Saved ${files.size} files." else "Could not save the files.", failed = !ok)
            }
        }
    }

    fun mimeOf(f: File): String = when (f.extension.lowercase()) {
        "pdf" -> "application/pdf"
        "epub" -> "application/epub+zip"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        else -> "text/plain"
    }
}

private const val MEGABYTE = 1024.0 * 1024.0

private const val RECENT_KEY = "recent"
private const val OPTIONS_KEY = "options_"
private const val RECENT_COUNT = 3
