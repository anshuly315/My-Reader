package com.flowfolio.feature.tools

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioCard
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioIconButton
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.SoftTile
import java.io.File
import java.io.IOException

/**
 * Writes [file] to [target], in place of whatever is there. "wt" empties the old file first: since Android 10 plain
 * "w" may not, and a result saved over a longer PDF then kept that one's end and opened as neither.
 */
internal fun ContentResolver.replace(target: Uri, file: File) {
    val out = openOutputStream(target, "wt") ?: throw IOException("The file could not be opened for writing.")
    out.use { o -> file.inputStream().use { it.copyTo(o) } }
}

/** The files a tool will work on, each on a card with its size; where their order matters, arrows change it. */
@Composable
internal fun ChosenFiles(tool: PdfTool, files: List<PickedFile>, vm: ToolsViewModel) =
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        files.forEachIndexed { i, f ->
            val glyph = if (tool.input == ToolInput.IMAGES) Glyph.Picture else tool.glyph
            FileCard(glyph, f.name, sizeOf(f.file.length())) {
                if (tool.usesOrder && files.size > 1) {
                    Small(Glyph.Back, stringResource(R.string.tools_up), UP) { vm.moveFile(i, -1) }
                    Small(Glyph.Back, stringResource(R.string.tools_down), DOWN) { vm.moveFile(i, 1) }
                }
                Small(Glyph.Close, stringResource(R.string.tools_remove)) { vm.removeFile(i) }
            }
        }
    }

/** A file on a card: its mark, its name, its size and perhaps a [note], and what can be done with it at the end. */
@Composable
internal fun FileCard(
    glyph: Glyph,
    name: String,
    size: String,
    note: String? = null,
    actions: @Composable RowScope.() -> Unit
) = FlowFolioCard(
    Modifier.fillMaxWidth(),
    padding = PaddingValues(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SoftTile(glyph, size = 36.dp)
        FileName(name, listOfNotNull(size, note), Modifier.weight(1f).padding(horizontal = 12.dp))
        actions()
    }
}

@Composable
private fun FileName(name: String, facts: List<String>, modifier: Modifier) {
    val p = FlowFolio.palette
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            name,
            style = FlowFolioType.rowLabel.copy(color = p.ink),
            // The end stays in sight: it tells two results, or two volumes, apart.
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis
        )
        facts.forEach { Text(it, style = FlowFolioType.rowDetail.copy(color = p.ink2)) }
    }
}

@Composable
private fun Small(glyph: Glyph, label: String, turned: Float = 0f, onClick: () -> Unit) =
    FlowFolioIconButton(onClick, size = 40.dp, ghost = true, tooltip = label) {
        FlowFolioGlyph(glyph, null, Modifier.rotate(turned), color = FlowFolio.palette.ink2, size = 18.dp)
    }

/** The back chevron turned to point up or down. */
private const val UP = 90f
private const val DOWN = -90f
