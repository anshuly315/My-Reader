package com.flowfolio.core.designsystem

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.model.BookmarkDesign

/** The painted bookmark, or null for the plain ribbon, which is drawn in its own colour. */
@get:DrawableRes
val BookmarkDesign.picture: Int?
    get() = when (this) {
        BookmarkDesign.RIBBON -> null
        BookmarkDesign.KINGFISHER -> R.drawable.art_bookmark_kingfisher
        BookmarkDesign.LOTUS -> R.drawable.art_bookmark_lotus
        BookmarkDesign.LEAF -> R.drawable.art_bookmark_leaf
        BookmarkDesign.NIGHT -> R.drawable.art_bookmark_night
        BookmarkDesign.BOAT -> R.drawable.art_bookmark_boat
        BookmarkDesign.MARIGOLD -> R.drawable.art_bookmark_marigold
        BookmarkDesign.MOUNTAINS -> R.drawable.art_bookmark_mountains
        BookmarkDesign.ELEPHANT -> R.drawable.art_bookmark_elephant
        BookmarkDesign.CHAI -> R.drawable.art_bookmark_chai
        BookmarkDesign.LANTERN -> R.drawable.art_bookmark_lantern
        BookmarkDesign.BUTTERFLY -> R.drawable.art_bookmark_butterfly
        BookmarkDesign.MANGO -> R.drawable.art_bookmark_mango
    }

@get:StringRes
private val BookmarkDesign.label: Int
    get() = when (this) {
        BookmarkDesign.RIBBON -> R.string.bookmark_design_ribbon
        BookmarkDesign.KINGFISHER -> R.string.bookmark_design_kingfisher
        BookmarkDesign.LOTUS -> R.string.bookmark_design_lotus
        BookmarkDesign.LEAF -> R.string.bookmark_design_leaf
        BookmarkDesign.NIGHT -> R.string.bookmark_design_night
        BookmarkDesign.BOAT -> R.string.bookmark_design_boat
        BookmarkDesign.MARIGOLD -> R.string.bookmark_design_marigold
        BookmarkDesign.MOUNTAINS -> R.string.bookmark_design_mountains
        BookmarkDesign.ELEPHANT -> R.string.bookmark_design_elephant
        BookmarkDesign.CHAI -> R.string.bookmark_design_chai
        BookmarkDesign.LANTERN -> R.string.bookmark_design_lantern
        BookmarkDesign.BUTTERFLY -> R.string.bookmark_design_butterfly
        BookmarkDesign.MANGO -> R.string.bookmark_design_mango
    }

/** The ribbon's shape: straight sides, and a swallowtail cut [notch] deep into its end. */
fun ribbonPath(size: Size, notch: Float): Path = Path().apply {
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width, size.height)
    lineTo(size.width / 2f, size.height - notch)
    lineTo(0f, size.height)
    close()
}

/** Every bookmark design side by side, scrolling sideways, the chosen one outlined. */
@Composable
fun BookmarkDesignPicker(selected: BookmarkDesign, onSelect: (BookmarkDesign) -> Unit, modifier: Modifier = Modifier) {
    val p = FlowFolio.palette
    Row(
        modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        BookmarkDesign.entries.forEach { design ->
            val shape = RoundedCornerShape(12.dp)
            val chosen = design == selected
            Column(
                Modifier
                    .clip(shape)
                    .selectable(chosen, role = Role.RadioButton) { onSelect(design) }
                    .then(if (chosen) Modifier.border(2.dp, p.accent, shape) else Modifier)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(Modifier.size(36.dp, 99.dp), contentAlignment = Alignment.TopCenter) {
                    val picture = design.picture
                    if (picture == null) {
                        Canvas(Modifier.size(24.dp, 84.dp)) { drawPath(ribbonPath(size, size.width / 2f), p.accent) }
                    } else {
                        Image(painterResource(picture), contentDescription = null, Modifier.size(36.dp, 99.dp))
                    }
                }
                Text(
                    stringResource(design.label),
                    style = FlowFolioType.body.copy(fontSize = 12.sp, color = if (chosen) p.ink else p.ink2),
                    maxLines = 1
                )
            }
        }
    }
}
