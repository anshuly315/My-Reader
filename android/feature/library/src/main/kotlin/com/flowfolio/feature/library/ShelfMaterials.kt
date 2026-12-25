package com.flowfolio.feature.library

import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.LocalShelfMaterial
import com.flowfolio.core.designsystem.pressFeel
import com.flowfolio.core.designsystem.rememberShelfLook
import com.flowfolio.core.designsystem.scrollEdgeFades
import com.flowfolio.core.designsystem.shelfSample
import com.flowfolio.core.model.ShelfMaterial

/** What the shelves are made of: a piece of each material to choose from. The page behind the sheet changes at once. */
@Composable
internal fun ShelfMaterials(onPick: (ShelfMaterial) -> Unit) {
    val p = FlowFolio.palette
    Column(Modifier.padding(top = 18.dp)) {
        Text(
            stringResource(R.string.shelf_material).uppercase(),
            style = FlowFolioType.eyebrow.copy(color = p.ink3),
            modifier = Modifier.padding(start = 6.dp, bottom = 10.dp)
        )
        val scroll = rememberScrollState()
        Row(
            Modifier.scrollEdgeFades(scroll).horizontalScroll(scroll),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ShelfMaterial.entries.forEach { material ->
                Sample(material, material == LocalShelfMaterial.current) { onPick(material) }
            }
        }
    }
}

@Composable
private fun Sample(material: ShelfMaterial, on: Boolean, onClick: () -> Unit) {
    val p = FlowFolio.palette
    Column(
        Modifier
            .pressFeel()
            .clip(SAMPLE)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { selected = on }
            .testTag(LibraryTestTags.shelfMaterial(material))
            .padding(4.dp)
            .width(SAMPLE_SIZE),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Spacer(
            Modifier
                .size(SAMPLE_SIZE)
                .clip(SAMPLE)
                .shelfSample(rememberShelfLook(material))
                .border(if (on) 2.5.dp else 1.dp, if (on) p.accent else p.line, SAMPLE)
        )
        Text(
            stringResource(material.label),
            style = FlowFolioType.pill.copy(
                fontSize = 12.sp,
                color = if (on) p.accent else p.ink2,
                textAlign = TextAlign.Center
            ),
            maxLines = 1
        )
    }
}

@get:StringRes
private val ShelfMaterial.label: Int
    get() = when (this) {
        ShelfMaterial.CABINET -> R.string.shelf_cabinet
        ShelfMaterial.AUTO -> R.string.shelf_auto
        ShelfMaterial.OAK -> R.string.shelf_oak
        ShelfMaterial.WALNUT -> R.string.shelf_walnut
        ShelfMaterial.PAINTED -> R.string.shelf_painted
        ShelfMaterial.ALUMINIUM -> R.string.shelf_aluminium
        ShelfMaterial.MARBLE -> R.string.shelf_marble
        ShelfMaterial.SLATE -> R.string.shelf_slate
    }

private val SAMPLE = RoundedCornerShape(14.dp)
private val SAMPLE_SIZE = 64.dp
