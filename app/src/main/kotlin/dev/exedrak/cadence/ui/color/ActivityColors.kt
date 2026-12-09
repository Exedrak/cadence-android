package dev.exedrak.cadence.ui.color

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.domain.model.ActivityColor

/** The colors a calendar block is drawn with. */
@Immutable
data class BlockColors(
    /** Block background. */
    val container: Color,
    /** Text on [container]; at least 7:1 contrast. */
    val content: Color,
    /** A stronger tone for edges, swatches and dots. */
    val accent: Color,
)

/** Light and dark tones of one palette entry, in the spirit of Material tonal palettes (90/10/40 and 30/90/80). */
private data class Tones(
    val light: BlockColors,
    val dark: BlockColors,
)

private fun tones(
    lightContainer: Long,
    lightContent: Long,
    lightAccent: Long,
    darkContainer: Long,
    darkContent: Long,
    darkAccent: Long,
) = Tones(
    light = BlockColors(Color(lightContainer), Color(lightContent), Color(lightAccent)),
    dark = BlockColors(Color(darkContainer), Color(darkContent), Color(darkAccent)),
)

private val palette: Map<ActivityColor, Tones> =
    mapOf(
        ActivityColor.TEAL to tones(0xFF9EF2E4, 0xFF00201C, 0xFF006A60, 0xFF005048, 0xFF9EF2E4, 0xFF82D5C8),
        ActivityColor.BLUE to tones(0xFFD3E4FF, 0xFF001C38, 0xFF1F5FA6, 0xFF004787, 0xFFD3E4FF, 0xFFA3C9FF),
        ActivityColor.INDIGO to tones(0xFFDFE0FF, 0xFF000F5C, 0xFF4A55B0, 0xFF313D97, 0xFFDFE0FF, 0xFFBBC3FF),
        ActivityColor.PURPLE to tones(0xFFF2DAFF, 0xFF2B0A3D, 0xFF7B4E9B, 0xFF56307A, 0xFFF2DAFF, 0xFFDFB7FF),
        ActivityColor.PINK to tones(0xFFFFD8E7, 0xFF3D0024, 0xFFA23B72, 0xFF7E2459, 0xFFFFD8E7, 0xFFFFB0CF),
        ActivityColor.RED to tones(0xFFFFDAD6, 0xFF410002, 0xFFB3261E, 0xFF8C1D18, 0xFFFFDAD6, 0xFFFFB4AB),
        ActivityColor.ORANGE to tones(0xFFFFDBC9, 0xFF341100, 0xFF9A4600, 0xFF763300, 0xFFFFDBC9, 0xFFFFB68E),
        ActivityColor.AMBER to tones(0xFFFFDEA6, 0xFF271900, 0xFF7C5800, 0xFF5E4200, 0xFFFFDEA6, 0xFFF8BD48),
        ActivityColor.GREEN to tones(0xFFC7EFB3, 0xFF072100, 0xFF3B6A1F, 0xFF235107, 0xFFC7EFB3, 0xFFA3D389),
        ActivityColor.GRAPHITE to tones(0xFFE0E3E3, 0xFF191C1D, 0xFF5C5F60, 0xFF444748, 0xFFE0E3E3, 0xFFC4C7C8),
    )

/** This color's tones for the current theme. Follows the theme in use, not the system setting, so previews match. */
@Composable
@ReadOnlyComposable
fun ActivityColor.blockColors(): BlockColors {
    val tones = palette.getValue(this)
    return if (MaterialTheme.colorScheme.surface.luminance() < DARK_SURFACE_LUMINANCE) tones.dark else tones.light
}

/** This color's tones for a light or [dark] surface, for places outside the Compose theme such as the widget. */
fun ActivityColor.blockColors(dark: Boolean): BlockColors =
    palette.getValue(this).let { if (dark) it.dark else it.light }

/** The color's name, for screen readers. */
@StringRes
fun ActivityColor.nameRes(): Int =
    when (this) {
        ActivityColor.TEAL -> R.string.color_teal
        ActivityColor.BLUE -> R.string.color_blue
        ActivityColor.INDIGO -> R.string.color_indigo
        ActivityColor.PURPLE -> R.string.color_purple
        ActivityColor.PINK -> R.string.color_pink
        ActivityColor.RED -> R.string.color_red
        ActivityColor.ORANGE -> R.string.color_orange
        ActivityColor.AMBER -> R.string.color_amber
        ActivityColor.GREEN -> R.string.color_green
        ActivityColor.GRAPHITE -> R.string.color_graphite
    }

private const val DARK_SURFACE_LUMINANCE = 0.5f
