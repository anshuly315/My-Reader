@file:Suppress("LongMethod", "CyclomaticComplexMethod", "MagicNumber")

package com.flowfolio.feature.tools

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowfolio.core.designsystem.ButtonStyle
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioButton
import com.flowfolio.core.designsystem.FlowFolioCard
import com.flowfolio.core.designsystem.FlowFolioChip
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioIconButton
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.LocalChromePadding
import com.flowfolio.core.designsystem.Picture
import com.flowfolio.core.designsystem.SoftTile
import com.flowfolio.core.designsystem.chromeStart
import com.flowfolio.core.designsystem.pressFeel

/**
 * The PDF tools (after Stirling-PDF's): a grid of tools, and for the one picked, its files, its choices and its result.
 * Everything runs on the phone.
 */
@Composable
fun PdfToolsScreen(onOpenAi: () -> Unit, viewModel: ToolsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val ai by viewModel.ai.collectAsStateWithLifecycle()
    val tool = state.tool
    val prefs = LocalToolPrefs.current
    var managing by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(false)
    }
    BackHandler(enabled = tool != null) { viewModel.close() }
    BackHandler(enabled = managing && tool == null) { managing = false }
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val chrome = LocalChromePadding.current
    Box(Modifier.fillMaxSize().chromeStart().pinchToResize(prefs.view, prefs.onView)) {
        Column(
            Modifier.fillMaxSize().padding(top = insets.calculateTopPadding()).padding(horizontal = 18.dp)
        ) {
            ToolsHeader(
                title = if (tool == null) stringResource(R.string.tools_title) else stringResource(tool.title),
                sub = if (tool == null) stringResource(R.string.tools_sub) else stringResource(tool.sub),
                backLabel = stringResource(R.string.tools_back),
                onBack = if (tool == null) null else ({ viewModel.close() }),
                picture = Picture.DESK.takeIf { tool == null && !managing },
                actions = if (tool == null && !managing) {
                    {
                        FlowFolioIconButton(
                            onClick = { managing = true },
                            tooltip = stringResource(R.string.tools_choose_tools)
                        ) {
                            FlowFolioGlyph(Glyph.Sliders, null, size = 20.dp)
                        }
                    }
                } else {
                    null
                }
            )
            if (tool == null && managing) {
                ManageTools(prefs) { managing = false }
            } else if (tool == null) {
                LazyVerticalGrid(
                    columns = when (prefs.view) {
                        0 -> GridCells.Adaptive(96.dp)
                        2 -> GridCells.Fixed(1)
                        3 -> GridCells.Adaptive(170.dp)
                        else -> GridCells.Adaptive(132.dp)
                    },
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        bottom =
                            chrome.calculateBottomPadding() + 24.dp
                    )
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) { AiCard(ai.preset.label, ai.ready, onOpenAi) }
                    val shown = recent.filter { it.name !in prefs.hidden }
                    if (shown.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) { RecentTools(shown) { viewModel.open(it) } }
                        item(span = { GridItemSpan(maxLineSpan) }) { SectionLabel(stringResource(R.string.tools_all)) }
                    }
                    items(
                        prefs.ordered.filter { it.name !in prefs.hidden }
                    ) { t -> ToolCard(t, prefs.view) { viewModel.open(t) } }
                }
            } else {
                ToolDetail(tool, state, viewModel, Modifier.weight(1f))
            }
        }
    }
}

/** The way into Settings → AI: what is chosen now and whether it is ready to use. */
@Composable
private fun AiCard(provider: String, ready: Boolean, onClick: () -> Unit) {
    val p = FlowFolio.palette
    FlowFolioCard(
        Modifier.fillMaxWidth().pressFeel().clickable(onClick = onClick),
        padding = androidx.compose.foundation.layout.PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SoftTile(Glyph.Sparkle, size = 42.dp)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.ai_title), style = FlowFolioType.rowLabel.copy(color = p.ink))
                Text(
                    provider + "  ·  " +
                        stringResource(if (ready) R.string.ai_status_ready else R.string.ai_status_setup),
                    style = FlowFolioType.rowDetail.copy(color = if (ready) p.ink2 else p.accent)
                )
            }
        }
    }
}

/** The last tools used, as chips above the grid, so a repeat job is one tap. */
@Composable
private fun RecentTools(tools: List<PdfTool>, onOpen: (PdfTool) -> Unit) {
    Column {
        SectionLabel(stringResource(R.string.tools_recent))
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tools.forEach { t -> FlowFolioChip(stringResource(t.title), selected = false, onClick = { onOpen(t) }) }
        }
    }
}

/** One tool for the chosen layout: 0 icon over name, 1 compact, 2 list with help text, 3 large. */
@Composable
private fun ToolCard(tool: PdfTool, view: Int, onClick: () -> Unit) {
    val p = FlowFolio.palette
    val icon = when (view) {
        0 -> 42.dp
        3 -> 52.dp
        else -> 36.dp
    }
    FlowFolioCard(
        Modifier.fillMaxWidth().pressFeel().clickable(onClick = onClick),
        padding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 10.dp,
            vertical = if (view >= 2) 14.dp else 9.dp
        )
    ) {
        val stacked = view == 0 || view == 3
        val title = @Composable {
            Box(contentAlignment = if (stacked) Alignment.Center else Alignment.CenterStart) {
                // Room for a two-line name in every card of the grid, so a row's cards are one height.
                if (view != 2) Text("", style = FlowFolioType.rowLabel, minLines = 2)
                Text(
                    stringResource(tool.title),
                    style = FlowFolioType.rowLabel.copy(color = p.ink),
                    textAlign = if (stacked) TextAlign.Center else TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (stacked) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                SoftTile(tool.glyph, size = icon)
                Spacer(Modifier.height(8.dp))
                title()
                if (view == 3) {
                    Text(
                        stringResource(tool.sub),
                        style = FlowFolioType.rowDetail.copy(color = p.ink2),
                        textAlign = TextAlign.Center,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SoftTile(tool.glyph, size = icon)
                Spacer(Modifier.width(12.dp))
                Column {
                    title()
                    if (view == 2) {
                        Text(stringResource(tool.sub), style = FlowFolioType.rowDetail.copy(color = p.ink2))
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolDetail(tool: PdfTool, state: ToolsState, vm: ToolsViewModel, modifier: Modifier) {
    val p = FlowFolio.palette
    val chrome = LocalChromePadding.current
    val pdfMime = arrayOf("application/pdf")
    val imageMime = arrayOf("image/*")
    val bookMime = arrayOf("*/*")
    val pdfAndImageMime = arrayOf("application/pdf", "image/*")
    val pickMany =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { vm.addFiles(it) }
    val pickOne =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { vm.addFiles(listOf(it)) }
        }
    val saveOne =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
            uri?.let { vm.saveTo(it) }
        }
    val saveEpub =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/epub+zip")) { uri ->
            uri?.let { vm.saveTo(it) }
        }
    val saveTree =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            uri?.let { vm.saveAllTo(it) }
        }
    val o = state.options

    Column(modifier.verticalScroll(rememberScrollState()).padding(bottom = chrome.calculateBottomPadding() + 32.dp)) {
        SectionLabel(
            if (tool.input ==
                ToolInput.IMAGES
            ) {
                stringResource(R.string.tools_choose_images)
            } else {
                stringResource(R.string.tools_choose_pdf)
            }
        )
        if (state.files.isEmpty() && tool.input != ToolInput.NONE) {
            Text(stringResource(R.string.tools_no_files), style = FlowFolioType.body.copy(color = p.ink2))
        }
        state.files.forEachIndexed { i, f ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    f.name,
                    style = FlowFolioType.body.copy(color = p.ink),
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                if (tool.usesOrder && state.files.size > 1) {
                    FlowFolioIconButton(onClick = {
                        vm.moveFile(i, -1)
                    }, size = 32.dp, ghost = true, tooltip = stringResource(R.string.tools_up)) {
                        FlowFolioGlyph(
                            Glyph.Back,
                            null,
                            color = p.ink2,
                            size = 18.dp,
                            modifier = Modifier.size(18.dp).rotateUp()
                        )
                    }
                    FlowFolioIconButton(onClick = {
                        vm.moveFile(i, 1)
                    }, size = 32.dp, ghost = true, tooltip = stringResource(R.string.tools_down)) {
                        FlowFolioGlyph(
                            Glyph.Back,
                            null,
                            color = p.ink2,
                            size = 18.dp,
                            modifier = Modifier.size(18.dp).rotateDown()
                        )
                    }
                }
                FlowFolioIconButton(onClick = {
                    vm.removeFile(i)
                }, size = 32.dp, ghost = true, tooltip = stringResource(R.string.tools_remove)) {
                    FlowFolioGlyph(Glyph.Close, null, color = p.ink2, size = 18.dp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (tool.input != ToolInput.NONE) {
            FlowFolioButton(
                text = when (tool.input) {
                    ToolInput.ONE_PDF -> stringResource(R.string.tools_choose_pdf)
                    ToolInput.MANY_PDF -> stringResource(R.string.tools_choose_pdfs)
                    ToolInput.IMAGES -> stringResource(R.string.tools_choose_images)
                    ToolInput.BOOK -> stringResource(R.string.tools_choose_book)
                    ToolInput.PDF_AND_IMAGE -> stringResource(R.string.tools_choose_pdf_image)
                    ToolInput.NONE -> ""
                },
                onClick = {
                    when (tool.input) {
                        ToolInput.ONE_PDF -> pickOne.launch(pdfMime)
                        ToolInput.MANY_PDF -> pickMany.launch(pdfMime)
                        ToolInput.IMAGES -> pickMany.launch(imageMime)
                        ToolInput.BOOK -> pickOne.launch(bookMime)
                        ToolInput.PDF_AND_IMAGE -> pickMany.launch(pdfAndImageMime)
                        ToolInput.NONE -> Unit
                    }
                },
                style = ButtonStyle.SOFT,
                icon = Glyph.Add
            )
        }

        Options(tool, o, vm)

        Spacer(Modifier.height(20.dp))
        FlowFolioButton(
            text = if (state.running) stringResource(R.string.tools_running) else stringResource(R.string.tools_run),
            onClick = vm::run,
            enabled = (state.files.isNotEmpty() || tool.input == ToolInput.NONE) && !state.running,
            modifier = Modifier.fillMaxWidth()
        )

        state.message?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, style = FlowFolioType.body.copy(color = if (state.failed) p.danger else p.ink2))
        }

        if (state.results.isNotEmpty()) {
            SectionLabel(stringResource(R.string.tools_result))
            var previewing by remember { mutableStateOf<java.io.File?>(null) }
            state.results.take(MAX_LISTED).forEach { f ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                    val size = sizeOf(f.length())
                    val was = state.before[f]?.let {
                        "\n" + stringResource(R.string.tools_was, sizeOf(it), saved(it, f.length()))
                    }
                    Text(
                        "${f.name}  ·  $size${was.orEmpty()}",
                        style = FlowFolioType.body.copy(color = p.ink),
                        modifier = Modifier.weight(1f)
                    )
                    FlowFolioChip(stringResource(R.string.tools_preview), false, { previewing = f })
                }
            }
            previewing?.let { ResultPreview(it) { previewing = null } }
            if (state.results.size > MAX_LISTED) {
                Text("+ ${state.results.size - MAX_LISTED}", style = FlowFolioType.rowDetail.copy(color = p.ink2))
            }
            Spacer(Modifier.height(10.dp))
            if (state.results.size == 1) {
                val f = state.results.first()
                FlowFolioButton(
                    text = stringResource(R.string.tools_save),
                    onClick = {
                        when (vm.mimeOf(f)) {
                            "application/pdf" -> saveOne.launch(f.name)
                            "application/epub+zip" -> saveEpub.launch(f.name)
                            else -> saveTree.launch(null)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Glyph.Share
                )
            } else {
                FlowFolioButton(
                    text = stringResource(R.string.tools_save_all),
                    onClick = { saveTree.launch(null) },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Glyph.Folder
                )
            }
        }
    }
}

@Composable
private fun Options(tool: PdfTool, o: ToolOptions, vm: ToolsViewModel) {
    if (tool.usesPages) {
        SectionLabel(stringResource(R.string.tools_pages_hint))
        ToolField(stringResource(R.string.tools_pages_hint), o.pages, { v ->
            vm.options { it.copy(pages = v) }
        }, supporting = stringResource(R.string.opt_all_pages))
    }
    when (tool) {
        PdfTool.SPLIT -> ToolField(stringResource(R.string.opt_every), o.every, { v ->
            vm.options { it.copy(every = v) }
        }, number = true)

        PdfTool.ROTATE -> {
            SectionLabel(stringResource(R.string.opt_degrees))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(90, 180, 270).forEach { d ->
                    FlowFolioChip("$d°", o.degrees == d, { vm.options { it.copy(degrees = d) } })
                }
            }
        }

        PdfTool.COMPRESS -> CompressOptions(o, vm::options)

        PdfTool.PROTECT -> {
            ToolField(stringResource(R.string.opt_password), o.password, { v ->
                vm.options { it.copy(password = v) }
            }, secret = true)
            ToolField(stringResource(R.string.opt_owner), o.owner, { v ->
                vm.options { it.copy(owner = v) }
            }, secret = true)
        }

        PdfTool.UNLOCK -> ToolField(stringResource(R.string.opt_password), o.password, { v ->
            vm.options { it.copy(password = v) }
        }, secret = true)

        PdfTool.METADATA -> {
            ToolField(stringResource(R.string.opt_title), o.title, { v -> vm.options { it.copy(title = v) } })
            ToolField(stringResource(R.string.opt_author), o.author, { v -> vm.options { it.copy(author = v) } })
            ToolField(stringResource(R.string.opt_subject), o.subject, { v -> vm.options { it.copy(subject = v) } })
            ToolField(stringResource(R.string.opt_keywords), o.keywords, { v -> vm.options { it.copy(keywords = v) } })
        }

        PdfTool.CROP -> ToolField(stringResource(R.string.opt_margin), o.margin, { v ->
            vm.options { it.copy(margin = v) }
        }, number = true)

        PdfTool.N_UP -> Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 6.dp)
        ) {
            listOf(2, 4, 6, 9, 16).forEach { n ->
                FlowFolioChip(n.toString(), o.perSheet == n, { vm.options { it.copy(perSheet = n) } })
            }
        }

        PdfTool.PDF_TO_IMAGES -> {
            ToolField(stringResource(R.string.opt_dpi), o.dpi, { v -> vm.options { it.copy(dpi = v) } }, number = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                FlowFolioChip(stringResource(R.string.opt_png), !o.jpeg, { vm.options { it.copy(jpeg = false) } })
                FlowFolioChip(stringResource(R.string.opt_jpeg), o.jpeg, { vm.options { it.copy(jpeg = true) } })
            }
        }

        else -> Unit
    }
}

/** How small to go: a size to reach, one of three strengths, or the reader's own picture settings. */
@Composable
private fun CompressOptions(o: ToolOptions, change: ((ToolOptions) -> ToolOptions) -> Unit) {
    SectionLabel(stringResource(R.string.opt_compress))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CompressMode.entries.forEach { mode ->
            FlowFolioChip(stringResource(mode.title), o.compress == mode, { change { it.copy(compress = mode) } })
        }
    }
    Text(
        stringResource(o.compress.help),
        style = FlowFolioType.rowDetail.copy(color = FlowFolio.palette.ink2),
        modifier = Modifier.padding(vertical = 8.dp)
    )
    when (o.compress) {
        CompressMode.TARGET -> {
            ToolField(stringResource(R.string.opt_target_size), o.targetMb, { v ->
                change { it.copy(targetMb = v) }
            }, number = true)
            // Redrawing pages as pictures reaches small sizes but loses search, selection and links.
            SectionLabel(stringResource(R.string.opt_if_needed))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowFolioChip(stringResource(R.string.opt_keep_text), o.keepText, {
                    change { it.copy(keepText = true) }
                })
                FlowFolioChip(stringResource(R.string.opt_allow_pictures), !o.keepText, {
                    change { it.copy(keepText = false) }
                })
            }
        }

        CompressMode.CUSTOM -> {
            ToolField(stringResource(R.string.opt_picture_dpi), o.pictureDpi, { v ->
                change { it.copy(pictureDpi = v) }
            }, number = true)
            ToolField(stringResource(R.string.opt_picture_quality), o.pictureQuality, { v ->
                change { it.copy(pictureQuality = v) }
            }, number = true)
        }

        else -> Unit
    }
}

private val CompressMode.title: Int
    get() = when (this) {
        CompressMode.TARGET -> R.string.compress_target
        CompressMode.LIGHT -> R.string.compress_light
        CompressMode.BALANCED -> R.string.compress_balanced
        CompressMode.STRONG -> R.string.compress_strong
        CompressMode.CUSTOM -> R.string.compress_custom
    }

private val CompressMode.help: Int
    get() = when (this) {
        CompressMode.TARGET -> R.string.compress_target_help
        CompressMode.LIGHT -> R.string.compress_light_help
        CompressMode.BALANCED -> R.string.compress_balanced_help
        CompressMode.STRONG -> R.string.compress_strong_help
        CompressMode.CUSTOM -> R.string.compress_custom_help
    }

/** The back chevron turned to point up or down. */
private fun Modifier.rotateUp(): Modifier = rotate(90f)

private fun Modifier.rotateDown(): Modifier = rotate(-90f)

private fun sizeOf(bytes: Long): String = when {
    bytes >= 1 shl 20 -> "%.1f MB".format(bytes / 1048576.0)
    bytes >= 1 shl 10 -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

private const val MAX_LISTED = 6
