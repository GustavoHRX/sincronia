package com.sincronia.app.ui.levels

import com.sincronia.app.core.i18n.AppDates
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import com.sincronia.app.R
import com.sincronia.app.data.settings.AppMode
import com.sincronia.app.ui.goals.GoldBrush
import com.sincronia.app.ui.goals.OnGold
import com.sincronia.app.ui.goals.ProgressBar
import com.sincronia.app.ui.shell.accent
import com.sincronia.app.ui.theme.GoldDeep
import com.sincronia.app.ui.theme.GoldLight
import java.time.format.DateTimeFormatter
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

private val dayFormat: DateTimeFormatter get() = AppDates.skeleton("EEEdM")
private val startFormat: DateTimeFormatter get() = AppDates.skeleton("dMy")

/** Theme whose look the next celebration uses (answer of 12/12): the next one if it is built, Padrão otherwise. */
private val LevelState.celebrationSkin: AppSkin get() = nextSkin?.takeIf { it.available } ?: AppSkin.DEFAULT

/** Sprint 8: the level under the greeting of Hoje (answer of 12/12: the level shows on every main screen). */
@Composable
fun LevelLine(viewModel: LevelViewModel = hiltViewModel()) {
    val state = viewModel.state.collectAsState().value ?: return
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.level_line, state.level, stringResource(state.category.nameRes)),
                Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = AppMode.GOALS.accent())
            if (state.provisional > 0) {
                Text(stringResource(R.string.level_xp_today, state.provisional), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        ProgressBar(state.status.fraction, GoldBrush, height = 6.dp)
    }
}

/** Sprint 8: level card at the top of Perfil, with the prestige button, the themes and the XP history. */
@Composable
fun LevelCard(onOpenThemes: () -> Unit, viewModel: LevelViewModel = hiltViewModel()) {
    val state = viewModel.state.collectAsState().value ?: return
    var showHistory by remember { mutableStateOf(false) }
    val gold = AppMode.GOALS.accent()
    Card(Modifier.fillMaxWidth(), border = androidx.compose.foundation.BorderStroke(2.dp, GoldBrush),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Emblem(state.category, Modifier.size(48.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.level_short, state.level), style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                    Text(stringResource(R.string.level_category, stringResource(state.category.nameRes)),
                        style = MaterialTheme.typography.bodyMedium, color = gold)
                }
            }
            ProgressBar(state.status.fraction, GoldBrush)
            Text(
                when {
                    state.status.atMax && !state.status.canPrestige -> stringResource(R.string.level_max)
                    state.status.canPrestige -> stringResource(R.string.level_ready_prestige)
                    else -> stringResource(R.string.level_xp_progress, state.status.intoLevel, state.status.levelCost, state.level + 1)
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Sprint 12: today's multiplier (roulette + semester bonus), when it is not 1x.
            if (state.todayMultiplier != 100 || state.semesterBonus > 0) {
                Text(stringResource(R.string.level_multiplier_today, SpinRules.multiplierLabel(state.todayMultiplier, AppDates.decimalSeparator()),
                    SpinRules.bonusLabel(state.semesterBonus, AppDates.decimalSeparator())), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (state.provisional > 0) {
                Text(stringResource(R.string.level_xp_today, state.provisional), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            state.nextSkin?.let { next ->
                Text(stringResource(R.string.level_next_theme, stringResource(next.nameRes), next.level),
                    style = MaterialTheme.typography.bodySmall, color = gold)
            }
            if (state.status.canPrestige) {
                // Answer of 12/12: a special button on the user's page.
                Button(onClick = { viewModel.prestige() }, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldDeep, contentColor = OnGold)) {
                    Text("★  " + stringResource(R.string.level_prestige) + "  ★", fontWeight = FontWeight.Bold)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenThemes, Modifier.weight(1f)) { Text(stringResource(R.string.level_themes)) }
                OutlinedButton(onClick = { showHistory = !showHistory }, Modifier.weight(1f)) {
                    Text(stringResource(R.string.level_history))
                }
            }
            if (showHistory) XpHistory(state)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.level_sound), style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(R.string.level_sound_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = state.celebrationSound, onCheckedChange = viewModel::setCelebrationSound)
            }
        }
    }
}

@Composable
private fun XpHistory(state: LevelState) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (state.history.isEmpty()) {
            Text(stringResource(R.string.level_history_empty), style = MaterialTheme.typography.bodySmall)
        }
        state.history.take(14).forEach { day ->
            val labels = day.sources.keys.associateWith { sourceLabel(it) }
            val parts = day.sources.entries.joinToString(" · ") { (source, amount) -> "${labels[source]} " + (if (amount < 0) "\u2212${-amount}" else "+$amount") }
            Text(stringResource(R.string.level_history_day, day.date.format(dayFormat), day.amount) +
                (if (day.provisional) " " + stringResource(R.string.level_history_open) else ""),
                style = MaterialTheme.typography.bodyMedium)
            Text(parts, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.start?.let {
            Text(stringResource(R.string.level_legacy, it.format(startFormat)), Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun sourceLabel(source: XpSource): String = stringResource(
    when (source) {
        XpSource.HABIT -> R.string.source_habit
        XpSource.PERFECT_DAY -> R.string.source_perfect_day
        XpSource.STREAK -> R.string.source_streak
        XpSource.STREAK_MILESTONE -> R.string.source_streak_milestone
        XpSource.GOAL_MONTHLY -> R.string.source_goal_monthly
        XpSource.GOAL_OPEN -> R.string.source_goal_open
        XpSource.TASK -> R.string.source_task
        XpSource.ROULETTE -> R.string.source_roulette
    },
)

/** The emblem of a category: the theme's character on a gold coin. */
@Composable
fun Emblem(skin: AppSkin, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(50)).background(GoldBrush).border(2.dp, Color(0xFFB8860B), RoundedCornerShape(50)),
        contentAlignment = Alignment.Center) {
        Icon(painterResource(skin.style.habitsIcon), contentDescription = null, tint = OnGold, modifier = Modifier.fillMaxSize(0.6f))
    }
}

/** Sprint 8: the "Temas" screen. Each prestige opens one; colors never change, only shapes and drawings. */
@Composable
fun ThemesScreen(onBack: () -> Unit, viewModel: LevelViewModel = hiltViewModel()) {
    val state = viewModel.state.collectAsState().value ?: return
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.themes_back)) }
            Text(stringResource(R.string.themes_title), style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() })
        }
        Text(stringResource(R.string.themes_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AppSkin.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { skin -> ThemeTile(skin, state, Modifier.weight(1f)) { viewModel.useSkin(skin) } }
                if (pair.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ThemeTile(skin: AppSkin, state: LevelState, modifier: Modifier, onUse: () -> Unit) {
    val unlocked = skin.isUnlocked(state.prestiges)
    val inUse = state.skin == skin
    val usable = unlocked && skin.available && !inUse
    Card(
        modifier.alpha(if (unlocked) 1f else 0.5f).clickable(enabled = usable, onClick = onUse),
        shape = skin.style.cardShape,
        border = if (inUse) androidx.compose.foundation.BorderStroke(2.dp, GoldBrush) else null,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(skin.nameRes), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                    fontFamily = skin.style.titleFont)
                Icon(painterResource(skin.style.habitsIcon), contentDescription = null, tint = AppMode.HABITS.accent(), modifier = Modifier.size(20.dp))
            }
            // Miniature: a few days of the grid in the theme's shape.
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(1f, 0.5f, 1f, 0f).forEach { fill ->
                    Box(Modifier.size(22.dp).clip(skin.style.dayShape).background(MaterialTheme.colorScheme.surfaceDim)) {
                        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(22.dp * fill).background(AppMode.HABITS.accent()))
                    }
                }
            }
            Text(
                when {
                    inUse -> stringResource(R.string.themes_in_use)
                    !unlocked -> "🔒 " + stringResource(R.string.themes_locked, skin.level)
                    !skin.available -> stringResource(R.string.themes_soon)
                    else -> stringResource(R.string.themes_use)
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (usable) AppMode.GOALS.accent() else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Sprint 8: celebrations, on top of everything. Going up a level shows a small card with an animation in
 * the style of the next theme (stars, falling leaves…); a prestige opens a full screen with the new theme.
 * Both play the theme's sound (answer of 12/12).
 */
@Composable
fun CelebrationHost(viewModel: LevelViewModel = hiltViewModel()) {
    val state = viewModel.state.collectAsState().value ?: return
    val context = LocalContext.current
    if (state.prestiges > state.seenPrestiges) {
        val opened = AppSkin.forPrestiges(state.prestiges)
        LaunchedEffect(state.prestiges) { CelebrationSound.play(context, R.raw.prestige_fanfare, state.celebrationSound) }
        PrestigeDialog(opened, state) { use ->
            if (use) viewModel.useSkin(opened)
            viewModel.markSeen(state.level, state.prestiges)
        }
        return
    }
    if (state.level > state.seenLevel) {
        val skin = state.celebrationSkin
        LaunchedEffect(state.level) {
            CelebrationSound.play(context, skin.style.sound, state.celebrationSound)
            delay(CornerGlowFrame.DURATION_MS.toLong())
            viewModel.markSeen(state.level, state.prestiges)
        }
        // Sprint 14: the gradient from the top-right corner, under the card.
        CornerGlow(skin.style.ringColors, key = state.level, modifier = Modifier.fillMaxSize())
        LevelUpToast(state.level, state.nextSkin, skin.style.celebration)
    }
}

@Composable
private fun LevelUpToast(level: Int, next: AppSkin?, style: Celebration) {
    Box(Modifier.fillMaxSize().padding(top = 96.dp), contentAlignment = Alignment.TopCenter) {
        Surface(shape = RoundedCornerShape(20.dp), tonalElevation = 6.dp, shadowElevation = 8.dp,
            modifier = Modifier.border(2.dp, GoldBrush, RoundedCornerShape(20.dp))) {
            Box(Modifier.width(280.dp).height(120.dp).clip(RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
                CelebrationAnimation(style, Modifier.fillMaxSize())
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.level_up_title, level), style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold, color = AppMode.GOALS.accent())
                    next?.let { Text(stringResource(R.string.level_up_text, stringResource(it.nameRes)), style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
private fun PrestigeDialog(opened: AppSkin, state: LevelState, onClose: (use: Boolean) -> Unit) {
    Dialog(onDismissRequest = { onClose(false) }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(GoldDeep, GoldLight))),
            contentAlignment = Alignment.Center) {
            CelebrationAnimation(opened.style.celebration, Modifier.fillMaxSize(), loop = true)
            Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Emblem(opened, Modifier.size(120.dp))
                Text(stringResource(R.string.prestige_title), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
                    color = OnGold, fontFamily = opened.style.titleFont)
                Text(stringResource(R.string.prestige_text, stringResource(opened.nameRes), LevelCurve.cap(state.prestiges)),
                    style = MaterialTheme.typography.titleMedium, color = OnGold, textAlign = TextAlign.Center)
                if (opened.available) {
                    Button(onClick = { onClose(true) }, colors = ButtonDefaults.buttonColors(containerColor = OnGold, contentColor = GoldLight)) {
                        Text(stringResource(R.string.prestige_use))
                    }
                } else {
                    Text(stringResource(R.string.prestige_soon, stringResource(opened.nameRes)), style = MaterialTheme.typography.bodyMedium,
                        color = OnGold, textAlign = TextAlign.Center)
                }
                TextButton(onClick = { onClose(false) }) { Text(stringResource(R.string.prestige_later), color = OnGold) }
            }
        }
    }
}

/**
 * The small celebration of each theme: stars bursting (Padrão), leaves falling (Natureza), pixels (Retrô),
 * an insignia stamped (Militar), a warp of stars (Espaço), bubbles (Oceano), a crown with sparks (Medieval),
 * a neon glitch (Cyberpunk), petals (Zen), gears turning (Steampunk) and golden rays (Lenda).
 */
@Composable
private fun CelebrationAnimation(style: Celebration, modifier: Modifier, loop: Boolean = false) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(style, loop) {
        do {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(if (loop) 3_000 else 1_800, easing = LinearEasing))
        } while (loop)
    }
    val leaf = rememberVectorPainter(ImageVector.vectorResource(R.drawable.ic_leaf))
    val chevrons = rememberVectorPainter(ImageVector.vectorResource(R.drawable.ic_skin_chevrons))
    val crown = rememberVectorPainter(ImageVector.vectorResource(R.drawable.ic_skin_crown))
    Canvas(modifier) {
        val t = progress.value
        val c = center
        fun rnd(i: Int, k: Int) = ((i * 73 + k * 151) % 97) / 97f
        when (style) {
            Celebration.STARS -> repeat(14) { i ->
                val angle = i * (360f / 14) * (Math.PI / 180).toFloat()
                val distance = size.minDimension * 0.55f * t
                val p = Offset(c.x + cos(angle) * distance, c.y + sin(angle) * distance)
                val r = 10f * (1f - t * 0.6f)
                drawPath(star(p, r), Brush.radialGradient(listOf(GoldLight, GoldDeep), p, r * 1.4f), alpha = 1f - t)
            }
            Celebration.LEAVES -> repeat(10) { i ->
                val x = size.width * ((i * 0.13f + 0.05f) % 1f) + sin((t * 6f) + i) * 20f
                val y = -30f + (size.height + 60f) * ((t + i * 0.09f) % 1f)
                translate(x, y) {
                    rotate(t * 360f + i * 40f, Offset(28f, 28f)) {
                        with(leaf) { draw(Size(56f, 56f), alpha = 0.9f, colorFilter = ColorFilter.tint(Color(0xFF7CB342))) }
                    }
                }
            }
            Celebration.PIXELS -> repeat(24) { i ->
                // Squares jumping out in 8-pixel steps, like an old game.
                val angle = rnd(i, 1) * 6.283f
                val d = (size.minDimension * 0.6f * t / 8f).toInt() * 8f * (0.5f + rnd(i, 2))
                val p = Offset(c.x + cos(angle) * d, c.y + sin(angle) * d)
                val side = 14f
                drawRect(if (i % 2 == 0) Color(0xFFFF4081) else Color(0xFF18FFFF), Offset(p.x - side / 2, p.y - side / 2), Size(side, side), alpha = 1f - t)
            }
            Celebration.STAMP -> {
                // The insignia comes down big and stamps; olive rays open around it.
                val hit = (t / 0.3f).coerceAtMost(1f)
                val scale = 3f - 2f * hit
                val shake = if (t in 0.3f..0.45f) sin(t * 200f) * 6f else 0f
                repeat(12) { i ->
                    val a = i * 30f * (Math.PI / 180).toFloat()
                    val r0 = size.minDimension * 0.18f
                    val r1 = r0 + size.minDimension * 0.4f * ((t - 0.3f).coerceAtLeast(0f) / 0.7f)
                    drawLine(Color(0xFF6B7F3A), Offset(c.x + cos(a) * r0, c.y + sin(a) * r0), Offset(c.x + cos(a) * r1, c.y + sin(a) * r1),
                        strokeWidth = 6f, alpha = (1f - t).coerceIn(0f, 1f))
                }
                val side = 72f * scale
                translate(c.x - side / 2 + shake, c.y - side / 2) {
                    with(chevrons) { draw(Size(side, side), alpha = (1.2f - t).coerceIn(0f, 1f), colorFilter = ColorFilter.tint(Color(0xFFC9B97A))) }
                }
            }
            Celebration.WARP -> repeat(40) { i ->
                // Stars flying past, like jumping to light speed.
                val angle = rnd(i, 3) * 6.283f
                val phase = (t * 1.6f + rnd(i, 4)) % 1f
                val r0 = size.minDimension * 0.6f * phase * phase
                val r1 = r0 + 6f + 40f * phase
                drawLine(if (i % 3 == 0) Color(0xFF80D8FF) else Color(0xFF7C4DFF),
                    Offset(c.x + cos(angle) * r0, c.y + sin(angle) * r0), Offset(c.x + cos(angle) * r1, c.y + sin(angle) * r1),
                    strokeWidth = 3f, alpha = phase)
            }
            Celebration.BUBBLES -> repeat(16) { i ->
                val x = size.width * rnd(i, 5) + sin(t * 10f + i) * 12f
                val y = size.height + 20f - (size.height + 60f) * ((t + rnd(i, 6)) % 1f)
                val r = 8f + 14f * rnd(i, 7)
                drawCircle(Color(0xFF84FFFF), r, Offset(x, y), alpha = 0.8f, style = Stroke(3f))
                drawCircle(Color.White, r * 0.25f, Offset(x - r * 0.35f, y - r * 0.35f), alpha = 0.8f)
            }
            Celebration.CROWN -> {
                val fall = (t / 0.4f).coerceAtMost(1f)
                val side = 80f
                translate(c.x - side / 2, -side + (c.y + side / 2) * fall - side / 2) {
                    with(crown) { draw(Size(side, side), colorFilter = ColorFilter.tint(Color(0xFFFFD54F))) }
                }
                if (t > 0.4f) repeat(16) { i ->
                    val a = i * 22.5f * (Math.PI / 180).toFloat()
                    val d = size.minDimension * 0.5f * (t - 0.4f) / 0.6f
                    drawCircle(if (i % 2 == 0) Color(0xFFFFD54F) else Color(0xFFB71C1C), 5f, Offset(c.x + cos(a) * d, c.y + sin(a) * d), alpha = 1f - t)
                }
            }
            Celebration.GLITCH -> {
                // Neon bars jumping sideways for a moment, then the screen settles.
                val frame = (t * 24).toInt()
                if (t < 0.85f) repeat(9) { i ->
                    val y = size.height * rnd(i + frame, 8)
                    val h = 4f + 18f * rnd(i, frame)
                    val x = (rnd(frame, i) - 0.5f) * 80f
                    drawRect(if ((i + frame) % 2 == 0) Color(0xFFFF00E5) else Color(0xFF00FFF0), Offset(x, y), Size(size.width, h), alpha = 0.55f)
                }
            }
            Celebration.PETALS -> repeat(14) { i ->
                val x = size.width * rnd(i, 9) + sin(t * 5f + i) * 30f
                val y = -20f + (size.height + 40f) * ((t * 0.8f + rnd(i, 10)) % 1f)
                rotate(t * 300f + i * 50f, Offset(x, y)) {
                    drawOval(Color(0xFFF48FB1), Offset(x - 10f, y - 6f), Size(20f, 12f), alpha = 0.9f)
                }
            }
            Celebration.GEARS -> listOf(Triple(c.x - 40f, c.y, 1f), Triple(c.x + 38f, c.y - 22f, -1.4f)).forEachIndexed { i, (x, y, speed) ->
                val r = if (i == 0) 48f else 34f
                rotate(t * 360f * speed, Offset(x, y)) {
                    val outline = SkinShapes.Gear.createOutline(Size(r * 2, r * 2), layoutDirection, this@Canvas)
                    translate(x - r, y - r) {
                        drawOutline(outline, if (i == 0) Color(0xFF8D6E63) else Color(0xFFFFB74D), alpha = 0.85f)
                        drawCircle(Color(0xFF3E2723), r * 0.3f, Offset(r, r))
                    }
                }
            }
            Celebration.GOLD -> {
                rotate(t * 90f, c) {
                    repeat(12) { i ->
                        val a = i * 30f * (Math.PI / 180).toFloat()
                        drawLine(GoldLight, c, Offset(c.x + cos(a) * size.maxDimension, c.y + sin(a) * size.maxDimension),
                            strokeWidth = 10f, alpha = 0.35f * (1f - t * 0.5f))
                    }
                }
                repeat(18) { i ->
                    val a = i * 20f * (Math.PI / 180).toFloat()
                    val d = size.minDimension * 0.6f * t
                    val p = Offset(c.x + cos(a) * d, c.y + sin(a) * d)
                    drawPath(star(p, 12f), Brush.radialGradient(listOf(Color.White, GoldDeep), p, 16f), alpha = 1f - t * 0.8f)
                }
            }
        }
    }
}

private fun star(c: Offset, r: Float): Path = Path().apply {
    for (k in 0 until 10) {
        val radius = if (k % 2 == 0) r else r * 0.45f
        val a = (-90f + k * 36f) * (Math.PI / 180).toFloat()
        val p = Offset(c.x + cos(a) * radius, c.y + sin(a) * radius)
        if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
}
