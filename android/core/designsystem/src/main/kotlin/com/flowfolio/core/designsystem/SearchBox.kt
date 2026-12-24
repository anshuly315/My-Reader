package com.flowfolio.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * The search box, the same on every page: a pill with a hairline that takes the accent while it is typed in, and a
 * cross that empties it. [onSearch] is the keyboard's Search key; a box that searches as you type passes nothing.
 * [field] goes to the text field itself (focus, a test tag).
 */
@Composable
fun SearchBox(
    text: String,
    onText: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    field: Modifier = Modifier,
    onSearch: () -> Unit = {}
) {
    val p = FlowFolio.palette
    val keyboard = rememberSearchKeyboard(onSearch)
    var typing by remember { mutableStateOf(false) }
    Row(
        modifier.searchPill(lit = typing).padding(start = 18.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FlowFolioGlyph(Glyph.Search, null, color = if (typing) p.accent else p.ink3, size = 20.dp, glow = false)
        BasicTextField(
            text,
            onText,
            singleLine = true,
            textStyle = FlowFolioType.body.copy(color = p.ink),
            cursorBrush = SolidColor(p.accent),
            keyboardOptions = keyboard.options,
            keyboardActions = keyboard.actions,
            modifier = field
                .weight(1f)
                .onFocusChanged { typing = it.isFocused }
                .semantics { contentDescription = hint }
        ) { inner ->
            // As tall as the pill, so a tap anywhere along it reaches the text.
            Box(Modifier.heightIn(min = PILL), contentAlignment = Alignment.CenterStart) {
                if (text.isEmpty()) SearchHint(hint)
                inner()
            }
        }
        if (text.isNotEmpty()) {
            val clear = stringResource(R.string.search_clear)
            Box(
                Modifier
                    .size(PILL - 4.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = clear) { onText("") }
                    .semantics { contentDescription = clear },
                contentAlignment = Alignment.Center
            ) {
                FlowFolioGlyph(Glyph.Close, null, color = p.ink3, size = 16.dp, glow = false)
            }
        }
    }
}

/** What stands in an empty search box, for a box that is really a button too. */
@Composable
fun SearchHint(hint: String) = Text(
    hint,
    style = FlowFolioType.body.copy(color = FlowFolio.palette.ink3),
    maxLines = 1,
    overflow = TextOverflow.Ellipsis
)

/** The box's shape: a paper pill with a hairline, [lit] in the accent while it is in use. */
@Composable
fun Modifier.searchPill(lit: Boolean = false): Modifier {
    val p = FlowFolio.palette
    val shape = RoundedCornerShape(50)
    return fillMaxWidth()
        .heightIn(min = PILL)
        .clip(shape)
        .background(p.surface, shape)
        .border(if (lit) 1.5.dp else 1.dp, if (lit) p.accent else p.line, shape)
}

private val PILL = 48.dp
