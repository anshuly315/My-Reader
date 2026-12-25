package com.flowfolio.feature.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.ButtonStyle
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioButton
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import java.io.File

/**
 * What a tool made, each file on a card like the one it was made from: its size, how that compares with [before] where
 * the tool changes it, and a look inside before it is saved.
 */
@Composable
internal fun ResultFiles(tool: PdfTool, files: List<File>, before: Map<File, Long>) {
    var viewing by remember { mutableStateOf<File?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        files.take(MAX_LISTED).forEach { f ->
            val was = before[f]?.let { stringResource(R.string.tools_was, sizeOf(it), saved(it, f.length())) }
            FileCard(resultGlyph(tool, f), f.name, sizeOf(f.length()), was) {
                FlowFolioButton(
                    stringResource(R.string.tools_preview),
                    { viewing = f },
                    Modifier.padding(end = 6.dp),
                    style = ButtonStyle.SOFT,
                    small = true
                )
            }
        }
        val more = files.size - MAX_LISTED
        if (more > 0) {
            Text(
                pluralStringResource(R.plurals.tools_more, more, more),
                style = FlowFolioType.rowDetail.copy(color = FlowFolio.palette.ink2),
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp)
            )
        }
    }
    viewing?.let { ResultPreview(it) { viewing = null } }
}

/** The mark of what came out: the tool's own for a PDF, else the kind of file. */
internal fun resultGlyph(tool: PdfTool, file: File): Glyph = when (file.extension.lowercase()) {
    "pdf" -> tool.glyph
    in PICTURE_TYPES -> Glyph.Picture
    "epub" -> Glyph.Book
    else -> Glyph.Page
}

/** A long list of pages or pictures names the first few and counts the rest. */
private const val MAX_LISTED = 6
