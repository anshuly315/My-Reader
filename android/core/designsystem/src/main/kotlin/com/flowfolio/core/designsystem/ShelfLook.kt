@file:Suppress("MagicNumber") // the materials' colours

package com.flowfolio.core.designsystem

import android.content.res.Resources
import android.graphics.Matrix
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flowfolio.core.model.ShelfMaterial
import java.lang.ref.WeakReference

/** What the reader's shelves are made of (the Library's Sort and view sheet). */
val LocalShelfMaterial = staticCompositionLocalOf { ShelfMaterial.AUTO }

/** Whether the bookcase's books stand on their side, their spines showing. */
val LocalShelfSpines = staticCompositionLocalOf { false }

/**
 * One surface of the bookcase: a picture that repeats without a seam, stained [stain]. The pictures are pale, so one
 * wood is oak and walnut and one metal is aluminium, iron and brass. [grain] is how much of the picture shows through:
 * all of it for a bare material, a little of it under paint.
 */
@Immutable
class Stuff internal constructor(internal val picture: ImageBitmap, stain: Color, grain: Float = 1f) {
    /** The picture times the stain where the grain shows, the stain alone where it does not. */
    internal val filter = ColorFilter.lighting(stain.times(grain), stain.times(1f - grain))

    /** The picture repeating every [across] px, starting at [from]; [upright] turns one that lies so that it stands. */
    internal fun brush(across: Float, from: Offset = Offset.Zero, upright: Boolean = false): ShaderBrush {
        val shader = ImageShader(picture, TileMode.Repeated, TileMode.Repeated)
        val scale = across / picture.width
        shader.setLocalMatrix(
            Matrix().apply {
                setScale(scale, scale)
                if (upright) postRotate(QUARTER)
                postTranslate(from.x, from.y)
            }
        )
        return ShaderBrush(shader)
    }
}

/** How a bookcase is put together. */
internal enum class Build {
    /** Its boards are cut from a sheet of the material. */
    SHEETS,

    /** The picture of its boards is one board high. */
    PLANKS,

    /** One piece of furniture round all the shelves, with a frame, a lamp in every box and a drawer (Cabinet.kt). */
    CABINET
}

/** A bookcase's materials: its [back], its [boards], the [posts] at its sides and the [lip] of metal on some. */
@Immutable
class ShelfLook internal constructor(
    internal val back: Stuff,
    internal val boards: Stuff,
    internal val posts: Stuff,
    internal val lip: Stuff? = null,
    /** How brightly the boards' edges catch the light. */
    internal val shine: Float = 0.3f,
    private val build: Build = Build.SHEETS
) {
    internal val planks: Boolean get() = build == Build.PLANKS
    internal val cabinet: Boolean get() = build == Build.CABINET

    /** How far the books keep from the sides of the page. */
    val side: Dp get() = if (cabinet) 36.dp else 22.dp

    /** The room over the books on a shelf. */
    val above: Dp get() = if (cabinet) 28.dp else 20.dp
}

/** [material] as it looks in this theme: the same wood, dimmer, when the app is dark. */
@Composable
fun rememberShelfLook(material: ShelfMaterial = LocalShelfMaterial.current): ShelfLook {
    val dark = FlowFolio.palette.dark
    val resources = LocalContext.current.resources
    return remember(material, dark, resources) { shelfLook(material, dark, resources) }
}

private fun shelfLook(material: ShelfMaterial, dark: Boolean, resources: Resources): ShelfLook {
    fun stuff(@DrawableRes picture: Int, stain: Long, grain: Float = 1f) =
        Stuff(ShelfPictures.get(resources, picture), dimmed(Color(stain), dark), grain)

    fun wood(back: Long, board: Long, grain: Float = 1f) = ShelfLook(
        back = stuff(R.drawable.shelf_wood_back, back, grain),
        boards = stuff(R.drawable.shelf_wood_board, board, grain),
        posts = stuff(R.drawable.shelf_wood_back, board, grain),
        build = Build.PLANKS
    )
    return when (material) {
        ShelfMaterial.AUTO -> shelfLook(if (dark) ShelfMaterial.WALNUT else ShelfMaterial.OAK, dark, resources)

        ShelfMaterial.CABINET -> ShelfLook(
            back = Stuff(ShelfPictures.get(resources, R.drawable.cabinet_back), lamplit(HONEY_BACK, dark)),
            boards = Stuff(ShelfPictures.get(resources, R.drawable.cabinet_board), lamplit(HONEY, dark)),
            posts = Stuff(ShelfPictures.get(resources, R.drawable.cabinet_board), lamplit(HONEY, dark)),
            build = Build.CABINET
        )

        ShelfMaterial.OAK -> wood(back = 0xFFDCD2C6, board = 0xFFFFFAF0)

        // Walnut is a dark wood already: a dark app takes less from it (see [dimmed]).
        ShelfMaterial.WALNUT -> wood(back = 0xFF70564A, board = 0xFF8E6E5C)

        ShelfMaterial.PAINTED -> if (dark) {
            wood(back = 0xFF43564D, board = 0xFF587065, grain = PAINT)
        } else {
            wood(back = 0xFFE9E2D4, board = 0xFFFBF7EE, grain = PAINT)
        }

        ShelfMaterial.ALUMINIUM -> ShelfLook(
            back = stuff(R.drawable.shelf_metal, 0xFFC2C5CA),
            boards = stuff(R.drawable.shelf_metal, 0xFFF8FAFC),
            posts = stuff(R.drawable.shelf_metal, 0xFFE4E7EA),
            shine = 0.7f
        )

        ShelfMaterial.MARBLE -> ShelfLook(
            back = stuff(R.drawable.shelf_marble, 0xFFEBE8E3),
            boards = stuff(R.drawable.shelf_marble, 0xFFFFFFFF),
            posts = stuff(R.drawable.shelf_metal, BRASS),
            lip = stuff(R.drawable.shelf_metal, BRASS),
            shine = 0.6f
        )

        ShelfMaterial.SLATE -> ShelfLook(
            back = stuff(R.drawable.shelf_slate, 0xFF757C85),
            boards = stuff(R.drawable.shelf_metal, 0xFF5A5C60),
            posts = stuff(R.drawable.shelf_metal, 0xFF505256),
            shine = 0.24f
        )
    }
}

/** In a dark app the lamp is lower: pale materials lose the most light, dark ones hardly any. */
internal fun dimmed(stain: Color, dark: Boolean): Color {
    if (!dark) return stain
    val light = maxOf(stain.red, stain.green, stain.blue)
    return stain.times(1f - DIM * light)
}

/** The cabinet has lamps of its own, so a dark app takes less light from it. */
private fun lamplit(stain: Long, dark: Boolean): Color = Color(stain).times(if (dark) LAMPLIGHT else 1f)

/** This colour with [light] of its light. By its channels, as the filter works; `lerp` would go through Oklab. */
private fun Color.times(light: Float) = Color(red * light, green * light, blue * light)

/** The materials' pictures, each read once and shared by every shelf on the screen for as long as one shows it. */
private object ShelfPictures {
    private val held = HashMap<Int, WeakReference<ImageBitmap>>()

    @Synchronized
    fun get(resources: Resources, @DrawableRes id: Int): ImageBitmap =
        held[id]?.get() ?: ImageBitmap.imageResource(resources, id).also { held[id] = WeakReference(it) }
}

private const val BRASS = 0xFFD9AE6A
private const val PAINT = 0.2f
private const val DIM = 0.5f
private const val HONEY = 0xFFFFB35C
private const val HONEY_BACK = 0xFFF0A04E
private const val LAMPLIGHT = 0.74f
private const val QUARTER = 90f
