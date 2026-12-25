package com.flowfolio.feature.tools

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flowfolio.core.catalog.CachedHttp
import com.flowfolio.core.catalog.CatalogBook
import com.flowfolio.core.designsystem.BookShell
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Motion
import com.flowfolio.core.designsystem.softElevation
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Decoded covers, by their size in kilobytes, so big ones cannot crowd the memory. */
private val covers = object : LruCache<String, ImageBitmap>(COVER_MEMORY_KB) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height / PIXELS_PER_KB
}

/** The catalog's server is shared with everyone: a few covers at a time are plenty. */
private val coverGate = Semaphore(COVERS_AT_ONCE)

/** The size of the picture in [bytes], without drawing it; its sides are -1 when there is none. */
private fun pictureSize(bytes: ByteArray) = BitmapFactory.Options().apply {
    inJustDecodeBounds = true
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, this)
}

/** [bytes] as a picture no bigger than a cover is ever shown: some catalogs send scans of many megapixels. */
internal fun decodeCover(bytes: ByteArray): Bitmap? {
    val options = pictureSize(bytes)
    options.inSampleSize = coverSample(minOf(options.outWidth, options.outHeight))
    options.inJustDecodeBounds = false
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}

/** By how much to shrink a cover whose shorter side is [side] pixels: halved while it stays at least [COVER_SIDE]. */
internal fun coverSample(side: Int): Int {
    var sample = 1
    while (side / (sample * 2) >= COVER_SIDE) sample *= 2
    return sample
}

/** Covers seldom change, so they stay on the phone for a month; what is no picture is asked for again the next day. */
internal fun coverStore(cacheDir: File) = CachedHttp(
    File(cacheDir, "covers-online"),
    maxAge = CachedHttp.DAY * MONTH,
    good = { pictureSize(it).outWidth > 0 }
)

/**
 * A book from a catalog, drawn like the ones in the library: with a spine and pages. A recording ([square]) is a
 * sleeve, which has neither.
 */
@Composable
internal fun OnlineBook(book: CatalogBook, modifier: Modifier = Modifier, square: Boolean = false) {
    if (square) {
        val shape = RoundedCornerShape(COVER_CORNER)
        Box(modifier.fillMaxWidth().aspectRatio(1f).softElevation(shape).clip(shape)) {
            RemoteCover(book.coverUrl, Modifier.fillMaxSize(), book.title)
        }
    } else {
        BookShell(modifier.fillMaxWidth()) { RemoteCover(book.coverUrl, Modifier.fillMaxSize(), book.title) }
    }
}

/** A cover from a web address, fading in when it arrives; until then, or without one, [title] on a quiet block. */
@Composable
internal fun RemoteCover(url: String?, modifier: Modifier, title: String = "") {
    val p = FlowFolio.palette
    val cacheDir = LocalContext.current.cacheDir
    var image by remember(url) { mutableStateOf(url?.let(covers::get)) }
    val shown = remember(url) { Animatable(if (image == null) 0f else 1f) }
    LaunchedEffect(url) {
        if (url == null || image != null) return@LaunchedEffect
        image = coverGate.withPermit {
            withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = coverStore(cacheDir).bytes(url)
                    decodeCover(bytes)?.asImageBitmap()
                }.getOrNull()?.also { covers.put(url, it) }
            }
        }
        shown.animateTo(1f, tween(Motion.MEDIUM_MS))
    }
    Box(modifier.background(p.line), contentAlignment = Alignment.Center) {
        val cover = image
        if (cover == null && title.isNotEmpty()) {
            Text(
                title,
                style = FlowFolioType.rowDetail.copy(color = p.ink2),
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(8.dp)
            )
        }
        cover?.let {
            Image(
                it,
                null,
                Modifier.fillMaxSize().graphicsLayer { alpha = shown.value },
                contentScale = ContentScale.Crop
            )
        }
    }
}

private const val COVER_MEMORY_KB = 24 * 1024
private const val PIXELS_PER_KB = 256
private const val COVERS_AT_ONCE = 4

/** Sharp for the largest cover shown, a book's own page on a phone with three pixels to the dp. */
private const val COVER_SIDE = 640
private const val MONTH = 30L
