package com.flowfolio.core.designsystem

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.model.ReaderText
import com.flowfolio.core.model.ReadingFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The seven reading fonts (ADR-0027) as cards of one size in a row that scrolls: "Ag" in the font itself at one size
 * (so its real shape, x-height and weight show), its name below in the app's own face. The chosen one is outlined.
 * Shared by the reader's "Aa" sheet and Settings. The first card is the book's own font ([bookLabel]), drawn in
 * [bookFont] when the open book has one. The reader's own font files ([OwnFonts]) follow the seven, and a last card
 * adds another ([addLabel]).
 */
@Composable
fun FlowFolioFontPicker(
    text: ReaderText,
    onSelect: (ReaderText) -> Unit,
    bookLabel: String,
    addLabel: String,
    modifier: Modifier = Modifier,
    bookFont: FontFamily? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val own = remember(OwnFonts.revision) { OwnFonts.names(context) }
    val latest by rememberUpdatedState(text)
    val select by rememberUpdatedState(onSelect)
    val refused = stringResource(R.string.own_font_refused)
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val name = withContext(Dispatchers.IO) { OwnFonts.add(context, uri) }
                if (name != null) {
                    select(latest.copy(ownFont = name))
                } else {
                    Toast.makeText(context, refused, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val chosen = text.ownFont?.takeIf { it in own }
    val index = chosen?.let { ReadingFont.entries.size + own.indexOf(it) } ?: ReadingFont.entries.indexOf(text.font)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = index)
    // A saved scroll position can hide the chosen card: bring it into view whenever the choice changes.
    LaunchedEffect(index) {
        if (list.layoutInfo.visibleItemsInfo.none { it.index == index }) list.animateScrollToItem(index)
    }
    LazyRow(
        modifier.fillMaxWidth().selectableGroup(),
        state = list,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(ReadingFont.entries, key = { it.name }) { font ->
            val book = font == ReadingFont.BOOK
            FontCard(
                if (book) bookLabel else font.displayName,
                if (book) bookFont ?: FontFamily.Serif else font.fontFamily,
                on = chosen == null && font == text.font,
                italic = book && bookFont == null
            ) { onSelect(text.copy(font = font, ownFont = null)) }
        }
        items(own, key = { "own:$it" }) { name ->
            val face = remember(name, OwnFonts.revision) { ownFontFamily(context, name) }
            FontCard(OwnFonts.label(name), face ?: FontFamily.Serif, on = name == chosen) {
                onSelect(text.copy(ownFont = name))
            }
        }
        item(key = "add") {
            FontCard(addLabel, UiFamily, on = false, sample = "+", role = Role.Button) { pick.launch(arrayOf("*/*")) }
        }
    }
}

/** The reader's own font [name] for Compose text, or null when its file is gone. */
fun ownFontFamily(context: android.content.Context, name: String): FontFamily? =
    OwnFonts.typeface(context, name)?.let { FontFamily(Typeface(it)) }

/** One font: its sample over its name, outlined in the accent when it is the chosen one (ADR-0052). */
@Composable
private fun FontCard(
    label: String,
    family: FontFamily,
    on: Boolean,
    italic: Boolean = false,
    sample: String = "Ag",
    role: Role = Role.RadioButton,
    onClick: () -> Unit
) {
    val p = FlowFolio.palette
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .size(FONT_CARD_WIDTH, FONT_CARD_HEIGHT)
            .clip(shape)
            .border(if (on) 2.dp else 1.dp, if (on) p.accent else p.line, shape)
            .then(
                if (role == Role.RadioButton) {
                    Modifier.selectable(on, role = role, onClick = onClick)
                } else {
                    Modifier.clickable(role = role, onClick = onClick)
                }
            )
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Every sample on one baseline, whatever the font's own ascent and descent, with room above and below.
        Box(Modifier.fillMaxWidth().height(SAMPLE_HEIGHT), contentAlignment = Alignment.TopCenter) {
            Text(
                sample,
                modifier = Modifier.paddingFromBaseline(top = SAMPLE_BASELINE),
                style = TextStyle(
                    fontFamily = family,
                    fontSize = 28.sp,
                    fontStyle = if (italic) FontStyle.Italic else null
                ),
                color = p.ink,
                maxLines = 1
            )
        }
        Text(
            label,
            style = FlowFolioType.pill.merge(if (on) FlowFolio.title else FlowFolio.hint),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val FONT_CARD_WIDTH = 92.dp
private val FONT_CARD_HEIGHT = 86.dp
private val SAMPLE_HEIGHT = 46.dp
private val SAMPLE_BASELINE = 34.dp
