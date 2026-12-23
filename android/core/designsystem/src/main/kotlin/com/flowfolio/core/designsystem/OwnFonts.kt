package com.flowfolio.core.designsystem

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * The reader's own font files, kept in the app's private `fonts` folder. A text setting names one by its file name
 * (`ReaderText.ownFont`); a name whose file is gone reads as no font, and the text falls back to its reading font.
 */
@Suppress("TooManyFunctions") // the folder's one keeper
object OwnFonts {
    /** Goes up when a font is added or removed, so what lists them draws again. */
    var revision by mutableIntStateOf(0)
        private set

    private val loaded = ConcurrentHashMap<String, Typeface>()

    private fun dir(context: Context) = File(context.applicationContext.filesDir, "fonts")

    /** The names of the fonts added, in order. */
    fun names(context: Context): List<String> =
        dir(context).listFiles { f -> f.isFile && isFontName(f.name) }?.map { it.name }?.sorted().orEmpty()

    /** The font called [name], or null when there is none or it cannot be read. */
    fun typeface(context: Context, name: String): Typeface? = loaded[name] ?: run {
        val file = File(dir(context), name).takeIf { isFontName(name) && it.isFile } ?: return null
        runCatching { Typeface.Builder(file).build() }.getOrNull()?.also { loaded[name] = it }
    }

    /**
     * Copies the font at [uri] into the app and returns its name; null when it is not a font Android can draw, or it
     * is larger than [MAX_BYTES]. Reads a file: not for the main thread.
     */
    fun add(context: Context, uri: Uri): String? {
        val name = cleanName(displayName(context, uri)) ?: return null
        val folder = dir(context).apply { mkdirs() }
        val part = File(folder, "$name.part")
        return try {
            val whole = context.contentResolver.openInputStream(uri)?.use { input ->
                part.outputStream().use { output -> copyUpTo(MAX_BYTES, input, output) }
            } ?: false
            val good = whole && isFont(part) && runCatching { Typeface.Builder(part).build() }.getOrNull() != null
            if (good && part.renameTo(File(folder, name))) {
                loaded.remove(name)
                revision++
                name
            } else {
                null
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } finally {
            part.delete()
        }
    }

    fun remove(context: Context, name: String) {
        if (!isFontName(name)) return
        File(dir(context), name).delete()
        loaded.remove(name)
        revision++
    }

    private fun displayName(context: Context, uri: Uri): String {
        val shown = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        return shown ?: uri.lastPathSegment.orEmpty()
    }

    /** A font's file name without folders or characters a stored setting uses; null when it is no font's name. */
    internal fun cleanName(shown: String): String? = shown.substringAfterLast('/')
        .filter { it.isLetterOrDigit() || it in " ._-" }
        .trim(' ', '.')
        .takeIf(::isFontName)

    private fun isFontName(name: String) = '/' !in name && !name.startsWith('.') &&
        name.substringAfterLast('.', "").lowercase() in EXTENSIONS && name.substringBeforeLast('.').isNotBlank()

    /** A font as its card names it: "OpenDyslexic-Regular.otf" is "OpenDyslexic". */
    fun label(name: String): String = name.substringBeforeLast('.')
        .replace(REGULAR, "")
        .replace('_', ' ')
        .trim()
        .ifEmpty { name }

    /** Android draws TrueType and OpenType fonts, and collections of them. */
    private fun isFont(file: File): Boolean {
        val head = ByteArray(HEAD_BYTES)
        if (file.inputStream().use { it.read(head) } < HEAD_BYTES) return false
        return head.contentEquals(byteArrayOf(0, 1, 0, 0)) || String(head, Charsets.US_ASCII) in SIGNATURES
    }

    private fun copyUpTo(limit: Long, input: java.io.InputStream, output: java.io.OutputStream): Boolean {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) return true
            total += n
            if (total > limit) return false
            output.write(buffer, 0, n)
        }
    }

    private const val HEAD_BYTES = 4
    private const val MAX_BYTES = 30L * 1024 * 1024
    private val EXTENSIONS = setOf("ttf", "otf", "ttc")
    private val SIGNATURES = setOf("OTTO", "true", "ttcf")
    private val REGULAR = Regex("[-_ ]?regular$", RegexOption.IGNORE_CASE)
}
