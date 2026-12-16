package com.sincronia.app.ui.shell

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.sincronia.app.ui.theme.AgendaModeDark
import com.sincronia.app.ui.theme.AgendaModeLight
import com.sincronia.app.ui.theme.GoalsModeDark
import com.sincronia.app.ui.theme.GoalsModeLight
import com.sincronia.app.ui.theme.GoldDeep
import com.sincronia.app.ui.theme.GoldLight
import com.sincronia.app.ui.theme.HabitsModeDark
import com.sincronia.app.ui.theme.HabitsModeLight
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sincronia.app.R
import com.sincronia.app.ui.goals.GoldBrush
import com.sincronia.app.ui.goals.OnGold
import com.sincronia.app.ui.levels.LocalSkin
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.layout.offset
import com.sincronia.app.data.settings.AppMode

/** Name shown in the top bar and in the mode menu. */
val AppMode.labelRes: Int
    get() = when (this) {
        AppMode.AGENDA -> R.string.mode_agenda
        AppMode.HABITS -> R.string.mode_habits
        AppMode.GOALS -> R.string.mode_goals
    }

/** Sprint 7: icon beside the mode name: a calendar for Agenda, a running character for Hábitos, a star for Metas. */
val AppMode.iconRes: Int
    get() = when (this) {
        AppMode.AGENDA -> R.drawable.ic_mode_agenda
        AppMode.HABITS -> R.drawable.ic_mode_habits
        AppMode.GOALS -> R.drawable.ic_mode_goals
    }

/** Accent of each mode, in light and dark themes: blue for Agenda, green for Hábitos (Sprint 3), yellow for Metas (Sprint 7). */
@Composable
fun AppMode.accent(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return when (this) {
        AppMode.AGENDA -> if (dark) AgendaModeDark else AgendaModeLight
        AppMode.HABITS -> if (dark) HabitsModeDark else HabitsModeLight
        AppMode.GOALS -> if (dark) GoalsModeDark else GoalsModeLight
    }
}

/** Top and middle colors of the bar gradient: the accent fading out, or amber to light gold in Metas. */
@Composable
private fun AppMode.gradient(): Pair<Color, Color> = when (this) {
    AppMode.GOALS -> GoldDeep.copy(alpha = 0.55f) to GoldLight.copy(alpha = 0.28f)
    else -> accent().let { it.copy(alpha = 0.42f) to it.copy(alpha = 0.14f) }
}

/** How far the title must be dragged to switch modes. */
private val SWITCH_DRAG = 56.dp

private const val MODE_ANIMATION_MS = 450

/**
 * The current mode on the left and the square profile avatar on the right (tap to open Perfil).
 * Sprint 3: the bar has a gradient in the color of the mode, which changes smoothly with the mode.
 * Sprint 7 (requests of 12/12): three modes. The bar itself stays fixed; only the title is dragged
 * sideways to switch ("arrastar fica só no canto superior esquerdo, no título"): to the left goes to the
 * next mode, to the right to the previous one, without wrapping. A tap on the title still cycles the
 * three modes, and three dots under the name show where you are.
 */
@Composable
fun AppTopBar(
    mode: AppMode,
    onModeChange: (AppMode) -> Unit,
    photo: ImageBitmap?,
    profileName: String?,
    onOpenProfile: () -> Unit,
    level: Int? = null,
) {
    val skin = LocalSkin.current
    val modeName = stringResource(mode.labelRes)
    val switchDescription = stringResource(R.string.mode_switch, modeName, stringResource(mode.cycled.labelRes))
    val accent by animateColorAsState(mode.accent(), tween(MODE_ANIMATION_MS), label = "modeAccent")
    val (top, middle) = mode.gradient()
    val gradientTop by animateColorAsState(top, tween(MODE_ANIMATION_MS), label = "modeTop")
    val gradientMiddle by animateColorAsState(middle, tween(MODE_ANIMATION_MS), label = "modeMiddle")
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val threshold = with(LocalDensity.current) { SWITCH_DRAG.toPx() }
    Row(
        Modifier.fillMaxWidth()
            // Gradient from the top edge (behind the clock and battery) fading into the screen.
            .background(Brush.verticalGradient(listOf(gradientTop, gradientMiddle, Color.Transparent)))
            // Edge-to-edge: keep the bar below the status bar (clock, battery).
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The title area reaches the middle of the bar, so it is easy to grab.
        Box(
            Modifier
                .fillMaxWidth(0.6f)
                .pointerInput(mode) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val target = when {
                                drag.value <= -threshold -> mode.next
                                drag.value >= threshold -> mode.previous
                                else -> null
                            }
                            scope.launch { drag.animateTo(0f, tween(200)) }
                            target?.let(onModeChange)
                        },
                        onDragCancel = { scope.launch { drag.animateTo(0f, tween(200)) } },
                    ) { change, amount ->
                        change.consume()
                        // At the ends (Agenda to the right, Metas to the left) the name only gives a little.
                        val blocked = (amount > 0 && mode.previous == null) || (amount < 0 && mode.next == null)
                        scope.launch { drag.snapTo(drag.value + if (blocked) amount / 4 else amount) }
                    }
                },
        ) {
            Column(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { onModeChange(mode.cycled) }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .semantics { heading(); contentDescription = switchDescription },
            ) {
                Row(
                    Modifier.graphicsLayer { translationX = drag.value; alpha = 1f - (kotlin.math.abs(drag.value) / (threshold * 3)).coerceAtMost(0.5f) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // The new name slides in from the side it comes from (next from the right).
                    AnimatedContent(
                        targetState = mode,
                        transitionSpec = {
                            val forward = targetState.ordinal > initialState.ordinal
                            (slideInHorizontally(tween(MODE_ANIMATION_MS)) { if (forward) it else -it } + fadeIn(tween(MODE_ANIMATION_MS)))
                                .togetherWith(slideOutHorizontally(tween(MODE_ANIMATION_MS)) { if (forward) -it else it } + fadeOut(tween(MODE_ANIMATION_MS / 2)))
                                .using(SizeTransform(clip = true))
                        },
                        label = "modeName",
                    ) { shown ->
                        Text(stringResource(shown.labelRes), style = MaterialTheme.typography.headlineMedium, color = shown.accent(),
                            fontFamily = skin.style.titleFont)
                    }
                    // Sprint 7 (request of 12/12): an icon of each mode instead of the arrows; it fades and grows in.
                    AnimatedContent(
                        targetState = mode,
                        transitionSpec = {
                            (fadeIn(tween(MODE_ANIMATION_MS)) + scaleIn(tween(MODE_ANIMATION_MS), initialScale = 0.6f))
                                .togetherWith(fadeOut(tween(MODE_ANIMATION_MS / 2)))
                        },
                        modifier = Modifier.padding(start = 8.dp),
                        label = "modeIcon",
                    ) { shown ->
                        // Sprint 8: the Hábitos character changes with the theme (a sprout in Natureza).
                        val icon = if (shown == AppMode.HABITS) skin.style.habitsIcon else shown.iconRes
                        Icon(painterResource(icon), contentDescription = null, tint = shown.accent(), modifier = Modifier.size(26.dp))
                    }
                }
                ModeDots(mode, accent)
            }
        }
        Spacer(Modifier.weight(1f))
        // Sprint 8: the theme's ornament (leaves in Natureza), faint, beside the avatar.
        skin.style.ornament?.let {
            Icon(painterResource(it), contentDescription = null, tint = accent.copy(alpha = 0.35f),
                modifier = Modifier.padding(end = 10.dp).size(28.dp).rotate(-25f))
        }
        Box {
            ProfileAvatar(photo, profileName, accent, onOpenProfile)
            // Sprint 8: the level on the avatar, in every mode (answer of 12/12).
            level?.let { LevelBadge(it, Modifier.align(Alignment.BottomEnd).offset(x = 6.dp, y = 6.dp)) }
        }
    }
}

/** Sprint 8: small gold seal with the level, on the corner of the avatar. */
@Composable
private fun LevelBadge(level: Int, modifier: Modifier) {
    val description = stringResource(R.string.level_badge, level)
    Box(
        modifier.size(22.dp).clip(CircleShape).background(GoldBrush).border(1.5.dp, Color(0xFFB8860B), CircleShape)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(level.toString(), style = MaterialTheme.typography.labelSmall, color = OnGold, maxLines = 1)
    }
}

/** Sprint 7: one dot per mode, the current one lit. */
@Composable
private fun ModeDots(mode: AppMode, accent: Color) {
    Row(Modifier.padding(top = 4.dp, start = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        AppMode.entries.forEach { each ->
            val alpha by animateFloatAsState(if (each == mode) 1f else 0.28f, tween(MODE_ANIMATION_MS), label = "modeDot")
            Box(Modifier.size(6.dp).clip(CircleShape).background(accent.copy(alpha = alpha)))
        }
    }
}

@Composable
private fun ProfileAvatar(photo: ImageBitmap?, name: String?, accent: Color, onClick: () -> Unit) {
    val description = stringResource(R.string.profile_open)
    val modifier = Modifier
        .size(40.dp)
        .clip(RoundedCornerShape(8.dp))
        .border(2.dp, accent, RoundedCornerShape(8.dp))
        .clickable(role = Role.Button, onClick = onClick)
        .semantics { contentDescription = description }
    if (photo != null) {
        Image(photo, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            val initial = name?.firstOrNull()?.uppercase()
            if (initial != null) {
                Text(initial, style = MaterialTheme.typography.titleMedium, color = accent)
            } else {
                // Demo mode has no name: a person icon instead of "?".
                Icon(painterResource(R.drawable.ic_person), contentDescription = null, tint = accent)
            }
        }
    }
}
