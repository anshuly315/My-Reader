package com.flowfolio.feature.reader

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import com.flowfolio.core.model.Options
import com.flowfolio.core.model.PaperTexture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * What lies on the pages under the controls: the paper's texture, or in the E-Ink look nothing but grey. It takes no
 * input, so every tap reaches the page, and it holds still while pages turn (one small tile, repeated).
 */
@Composable
internal fun PageSurface(options: Map<String, String>) {
    if (Options.eInk(options)) {
        // Grey has no saturation: under this blend everything keeps its lightness and loses its colour.
        Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Gray, blendMode = BlendMode.Saturation) })
        return
    }
    val texture = Options.paperTexture(options)
    if (texture == PaperTexture.NONE) return
    val brush by produceState<ShaderBrush?>(null, texture) {
        value = withContext(Dispatchers.Default) {
            val tile = Bitmap.createBitmap(texture.tile(TILE_PX), TILE_PX, TILE_PX, Bitmap.Config.ARGB_8888)
            ShaderBrush(ImageShader(tile.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
        }
    }
    brush?.let { paper -> Box(Modifier.fillMaxSize().drawBehind { drawRect(paper) }) }
}

private const val TILE_PX = 256
