package com.flowfolio.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A page's name, one size on every page (34 sp folded, 38 sp unfolded). Beside buttons that leave it too little room it
 * shrinks to fit rather than lose letters.
 */
@Composable
fun PageTitle(title: String, modifier: Modifier = Modifier) {
    val wide = LocalWindowInfo.current.containerDpSize.width >= WIDE
    val style = if (wide) FlowFolioType.screenTitle else FlowFolioType.pageTitle
    Text(
        title,
        style = style.merge(FlowFolio.title),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = SMALLEST, maxFontSize = style.fontSize),
        modifier = modifier.semantics { heading() }
    )
}

/**
 * The head of every page: [leading] (Back), the title over what the page is for, then the page's buttons and its
 * [picture].
 */
@Composable
fun PageHeader(
    title: String,
    sub: String,
    modifier: Modifier = Modifier,
    picture: Picture? = null,
    leading: (@Composable () -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null
) {
    Row(
        modifier.fillMaxWidth().padding(start = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f).padding(end = 10.dp), Arrangement.spacedBy(6.dp)) {
            if (title.isNotEmpty()) PageTitle(title)
            if (sub.isNotEmpty()) {
                Text(
                    sub,
                    style = FlowFolioType.sub.merge(FlowFolio.hint),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (picture != null) PictureArt(picture, if (picture.aspect > LONG) LONG_ART else TALL_ART)
        actions?.invoke()
    }
}

private val WIDE = 600.dp
private val SMALLEST = 22.sp

/** Pictures wider than this get a little more width, so all of them stand about as tall. */
private const val LONG = 1.4f
private val LONG_ART = 142.dp
private val TALL_ART = 124.dp
