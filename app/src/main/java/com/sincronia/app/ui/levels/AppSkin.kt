package com.sincronia.app.ui.levels

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.sincronia.app.R
import com.sincronia.app.ui.theme.GoldDeep
import com.sincronia.app.ui.theme.GoldLight

/** How the small level-up animation looks (in the style of the next theme, answer of 12/12). */
enum class Celebration { STARS, LEAVES, PIXELS, STAMP, WARP, BUBBLES, CROWN, GLITCH, PETALS, GEARS, GOLD }

/**
 * Sprint 8: the pieces a theme changes. Colors are never here (request of 12/12: "as cores vamos manter");
 * a theme only changes shapes, drawings, icons, the title font, the ring of the perfect day and the
 * celebration. The structure of the app stays the same.
 */
data class SkinStyle(
    val cardShape: Shape,
    val dayShape: Shape,
    val ringColors: Pair<Color, Color>,
    val habitsIcon: Int,
    val ornament: Int?,
    val titleFont: FontFamily,
    val celebration: Celebration,
    val sound: Int,
    /** The day number goes in the middle when the day's shape has no square corner for it. */
    val numberCentered: Boolean = false,
)

/**
 * Sprint 8: the 11 themes. Padrão is the app as it is; each prestige (levels 10, 20… 100) opens the next one.
 * Part 1 of the sprint brought Padrão and Natureza; part 2 the other nine. [available] stays for themes still to come.
 */
enum class AppSkin(val prestige: Int, val nameRes: Int, val available: Boolean) {
    DEFAULT(0, R.string.skin_default, true),
    NATURE(1, R.string.skin_nature, true),
    RETRO(2, R.string.skin_retro, true),
    MILITARY(3, R.string.skin_military, true),
    SPACE(4, R.string.skin_space, true),
    OCEAN(5, R.string.skin_ocean, true),
    MEDIEVAL(6, R.string.skin_medieval, true),
    CYBERPUNK(7, R.string.skin_cyberpunk, true),
    ZEN(8, R.string.skin_zen, true),
    STEAMPUNK(9, R.string.skin_steampunk, true),
    LEGEND(10, R.string.skin_legend, true);

    /** Level at which the prestige that opens this theme happens (0 for Padrão). */
    val level: Int get() = prestige * LevelCurve.LEVELS_PER_PRESTIGE

    fun isUnlocked(prestiges: Int): Boolean = prestige <= prestiges

    val style: SkinStyle
        get() = when (this) {
            NATURE -> SkinStyle(
                // Leaf-like corners: two round, two almost straight.
                cardShape = RoundedCornerShape(topStart = 28.dp, topEnd = 6.dp, bottomEnd = 28.dp, bottomStart = 6.dp),
                // The day number sits in the top-left corner, so that corner stays almost square.
                dayShape = RoundedCornerShape(topStartPercent = 12, topEndPercent = 50, bottomEndPercent = 12, bottomStartPercent = 50),
                ringColors = Color(0xFF7CB342) to Color(0xFFDCE775),
                habitsIcon = R.drawable.ic_sprout,
                ornament = R.drawable.ic_leaf,
                titleFont = FontFamily.Serif,
                celebration = Celebration.LEAVES,
                sound = R.raw.celebrate_nature,
            )
            RETRO -> SkinStyle(
                cardShape = CutCornerShape(8.dp),
                dayShape = RectangleShape,
                ringColors = Color(0xFFFF4081) to Color(0xFF18FFFF),
                habitsIcon = R.drawable.ic_skin_pixel_guy,
                ornament = R.drawable.ic_skin_pixel_heart,
                titleFont = FontFamily.Monospace,
                celebration = Celebration.PIXELS,
                sound = R.raw.celebrate_retro,
            )
            MILITARY -> SkinStyle(
                cardShape = CutCornerShape(topStart = 14.dp, topEnd = 2.dp, bottomEnd = 14.dp, bottomStart = 2.dp),
                dayShape = CutCornerShape(22),
                ringColors = Color(0xFF6B7F3A) to Color(0xFFC9B97A),
                habitsIcon = R.drawable.ic_skin_soldier,
                ornament = R.drawable.ic_skin_chevrons,
                titleFont = FontFamily.SansSerif,
                celebration = Celebration.STAMP,
                sound = R.raw.celebrate_military,
                numberCentered = true,
            )
            SPACE -> SkinStyle(
                cardShape = RoundedCornerShape(22.dp),
                dayShape = CircleShape,
                ringColors = Color(0xFF7C4DFF) to Color(0xFF80D8FF),
                habitsIcon = R.drawable.ic_skin_rocket,
                ornament = R.drawable.ic_skin_planet,
                titleFont = FontFamily.SansSerif,
                celebration = Celebration.WARP,
                sound = R.raw.celebrate_space,
                numberCentered = true,
            )
            OCEAN -> SkinStyle(
                cardShape = RoundedCornerShape(topStart = 26.dp, topEnd = 8.dp, bottomEnd = 26.dp, bottomStart = 8.dp),
                dayShape = SkinShapes.Drop,
                ringColors = Color(0xFF00838F) to Color(0xFF84FFFF),
                habitsIcon = R.drawable.ic_skin_fish,
                ornament = R.drawable.ic_skin_wave,
                titleFont = FontFamily.SansSerif,
                celebration = Celebration.BUBBLES,
                sound = R.raw.celebrate_ocean,
                numberCentered = true,
            )
            MEDIEVAL -> SkinStyle(
                cardShape = CutCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
                dayShape = SkinShapes.Shield,
                ringColors = Color(0xFFB71C1C) to Color(0xFFFFD54F),
                habitsIcon = R.drawable.ic_skin_knight,
                ornament = R.drawable.ic_skin_crown,
                titleFont = FontFamily.Serif,
                celebration = Celebration.CROWN,
                sound = R.raw.celebrate_medieval,
            )
            CYBERPUNK -> SkinStyle(
                cardShape = CutCornerShape(topStart = 0.dp, topEnd = 18.dp, bottomEnd = 0.dp, bottomStart = 18.dp),
                dayShape = SkinShapes.Hexagon,
                ringColors = Color(0xFFFF00E5) to Color(0xFF00FFF0),
                habitsIcon = R.drawable.ic_skin_robot,
                ornament = R.drawable.ic_skin_circuit,
                titleFont = FontFamily.Monospace,
                celebration = Celebration.GLITCH,
                sound = R.raw.celebrate_cyberpunk,
                numberCentered = true,
            )
            ZEN -> SkinStyle(
                cardShape = RoundedCornerShape(30.dp),
                dayShape = RoundedCornerShape(42),
                ringColors = Color(0xFFF48FB1) to Color(0xFFFFEBEE),
                habitsIcon = R.drawable.ic_skin_meditate,
                ornament = R.drawable.ic_skin_blossom,
                titleFont = FontFamily.Serif,
                celebration = Celebration.PETALS,
                sound = R.raw.celebrate_zen,
                numberCentered = true,
            )
            STEAMPUNK -> SkinStyle(
                cardShape = CutCornerShape(10.dp),
                dayShape = SkinShapes.Gear,
                ringColors = Color(0xFF8D6E63) to Color(0xFFFFB74D),
                habitsIcon = R.drawable.ic_skin_gear,
                ornament = R.drawable.ic_skin_gear,
                titleFont = FontFamily.Serif,
                celebration = Celebration.GEARS,
                sound = R.raw.celebrate_steampunk,
                numberCentered = true,
            )
            LEGEND -> SkinStyle(
                cardShape = RoundedCornerShape(topStart = 4.dp, topEnd = 24.dp, bottomEnd = 4.dp, bottomStart = 24.dp),
                dayShape = SkinShapes.Star,
                ringColors = GoldDeep to Color(0xFFFFF8E1),
                habitsIcon = R.drawable.ic_skin_crown,
                ornament = R.drawable.ic_mode_goals,
                titleFont = FontFamily.Serif,
                celebration = Celebration.GOLD,
                sound = R.raw.celebrate_legend,
                numberCentered = true,
            )
            else -> SkinStyle(
                cardShape = RoundedCornerShape(12.dp),
                dayShape = RoundedCornerShape(6.dp),
                ringColors = GoldDeep to GoldLight,
                habitsIcon = R.drawable.ic_mode_habits,
                ornament = null,
                titleFont = FontFamily.Default,
                celebration = Celebration.STARS,
                sound = R.raw.celebrate_default,
            )
        }

    companion object {
        /** Theme opened by the [prestiges]-th prestige (the name of the category). */
        fun forPrestiges(prestiges: Int): AppSkin = entries.firstOrNull { it.prestige == prestiges.coerceIn(0, 10) } ?: DEFAULT

        /** The chosen theme, if it is still open and already built; Padrão otherwise. */
        fun chosen(name: String?, prestiges: Int): AppSkin =
            entries.firstOrNull { it.name == name }?.takeIf { it.isUnlocked(prestiges) && it.available } ?: DEFAULT
    }
}

/** Sprint 8: the theme in use, read by the screens that change with it. */
val LocalSkin = staticCompositionLocalOf { AppSkin.DEFAULT }
