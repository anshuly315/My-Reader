package com.flowfolio.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp

/**
 * The small watercolour that belongs to a page, for light and dark themes. `docs/brand/pagewell-art/make_art.py` draws
 * them; [aspect] is a picture's width over its height.
 */
@Suppress("MagicNumber") // each picture's own size
enum class Picture(
    @param:DrawableRes internal val light: Int,
    @param:DrawableRes internal val dark: Int,
    internal val aspect: Float
) {
    BOOK_CART(R.drawable.art_page_bookcart, R.drawable.art_page_bookcart_dark, 700f / 570f),
    GRAMOPHONE(R.drawable.art_page_gramophone, R.drawable.art_page_gramophone_dark, 700f / 540f),
    DESK(R.drawable.art_page_desk, R.drawable.art_page_desk_dark, 720f / 430f),
    SHELF(R.drawable.art_page_shelf, R.drawable.art_page_shelf_dark, 740f / 380f),
    CHAI(R.drawable.art_page_chai, R.drawable.art_page_chai_dark, 680f / 430f),
    PARCEL(R.drawable.art_page_parcel, R.drawable.art_page_parcel_dark, 580f / 420f)
}

/** [picture] in the theme's light or dark version. It only decorates, so TalkBack skips it. */
@Composable
fun PictureArt(picture: Picture, width: Dp, modifier: Modifier = Modifier) = Image(
    painterResource(if (FlowFolio.palette.dark) picture.dark else picture.light),
    contentDescription = null,
    modifier = modifier.width(width).aspectRatio(picture.aspect)
)
