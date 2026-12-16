package com.sincronia.app.ui.levels

import com.sincronia.app.core.i18n.AppDates
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import com.sincronia.app.R
import com.sincronia.app.core.database.DailySpinDao
import com.sincronia.app.core.database.DailySpinEntity
import com.sincronia.app.data.ActiveAccount
import com.sincronia.app.data.settings.SettingsRepository
import com.sincronia.app.ui.theme.Blue
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Sprint 12: what the roulette overlay shows. */
sealed interface SpinScreen {
    data object Hidden : SpinScreen
    data class Ask(val preview: SpinPreview) : SpinScreen
    data class Spinning(val prize: SpinPrize, val preview: SpinPreview) : SpinScreen
    data class Reveal(val prize: SpinPrize) : SpinScreen
    data class Declining(val preview: SpinPreview) : SpinScreen
    data class Declined(val bonus: Int) : SpinScreen
}

/**
 * Sprint 12: the daily roulette. The choice is written the moment it is made (the prize is drawn on "Girar",
 * before the animation), so closing the app mid-spin shows the same prize again instead of drawing another.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DailySpinViewModel @Inject constructor(
    private val dao: DailySpinDao,
    private val account: ActiveAccount,
    settings: SettingsRepository,
) : ViewModel() {
    private val now = MutableStateFlow(LocalDate.now() to LocalTime.now())
    private val local = MutableStateFlow<SpinScreen?>(null)

    val sound: StateFlow<Boolean> = account.id.flatMapLatest { settings.levelPrefs(it) }.map { it.celebrationSound }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val screen: StateFlow<SpinScreen> = combine(
        account.id.flatMapLatest { owner -> dao.observe(owner) }, now, local,
    ) { rows, (today, time), override ->
        if (override != null) return@combine override
        val spins = rows.map(::toDaySpin)
        val mine = rows.firstOrNull { it.date == today }
        when {
            mine != null && mine.choice == SpinChoice.SPIN.name && !mine.seen -> SpinScreen.Reveal(prizeOf(mine.prize))
            SpinRules.shouldAsk(today, time, spins) -> SpinScreen.Ask(SpinRules.preview(today, spins))
            else -> SpinScreen.Hidden
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SpinScreen.Hidden)

    /** Called when the app comes back to the screen: a new day may have started. */
    fun refresh() { now.value = LocalDate.now() to LocalTime.now() }

    fun spin(preview: SpinPreview) {
        if (local.value is SpinScreen.Spinning) return
        val prize = SpinRules.draw(Random.Default)
        local.value = SpinScreen.Spinning(prize, preview)
        viewModelScope.launch {
            val owner = account.current() ?: return@launch
            dao.choose(DailySpinEntity(owner, now.value.first, SpinChoice.SPIN.name, prize.hundredths, seen = false))
        }
    }

    fun spinEnded(prize: SpinPrize) { local.value = SpinScreen.Reveal(prize) }

    fun take() {
        viewModelScope.launch {
            account.current()?.let { dao.markSeen(it, now.value.first) }
            local.value = null
        }
    }

    fun askDecline(preview: SpinPreview) { local.value = SpinScreen.Declining(preview) }

    fun back() { local.value = null }

    fun decline(preview: SpinPreview) {
        viewModelScope.launch {
            val owner = account.current() ?: return@launch
            dao.choose(DailySpinEntity(owner, now.value.first, SpinChoice.DECLINE.name, null, seen = true))
            local.value = SpinScreen.Declined(preview.afterDecline)
            delay(1_800)
            local.value = null
        }
    }

    private fun toDaySpin(row: DailySpinEntity) = DaySpin(row.date, SpinChoice.valueOf(row.choice),
        row.prize?.let { prizeOf(it) })

    private fun prizeOf(hundredths: Int?) = SpinPrize.entries.firstOrNull { it.hundredths == hundredths } ?: SpinPrize.NORMAL
}

private val Scrim = Color(0xCC1C1F24)
private val ScrimDark = Color(0xEB16181C)
private val WheelGray = Color(0xFF6E757C)
private const val SLICES = 5
private const val SLICE = 360f / SLICES

/**
 * Sprint 12 (mockup v4 approved on 15/12): the roulette over the app, the first time it opens on a day from
 * 00h01. Spin ("Girar" or a tap on the wheel) or decline (only before spinning); the prize shows only when
 * the wheel stops, and "Retire seu bônus!" is the "ok" that closes it. [enabled] is false outside the main
 * screens (settings, onboarding), so it waits for the next one.
 */
@Composable
fun DailySpinHost(enabled: Boolean, viewModel: DailySpinViewModel = hiltViewModel()) {
    val screen by viewModel.screen.collectAsState()
    val sound by viewModel.sound.collectAsState()
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    val shown = enabled && screen !is SpinScreen.Hidden
    AnimatedVisibility(shown, enter = fadeIn(tween(400)), exit = fadeOut(tween(400))) {
        // Keeps the last screen while fading out.
        val current = remember { arrayOf<SpinScreen>(SpinScreen.Hidden) }
        if (screen !is SpinScreen.Hidden) current[0] = screen
        SpinOverlay(current[0], sound, viewModel)
    }
}

@Composable
private fun SpinOverlay(screen: SpinScreen, sound: Boolean, viewModel: DailySpinViewModel) {
    BackHandler(enabled = screen is SpinScreen.Declining) { viewModel.back() }
    BackHandler(enabled = screen !is SpinScreen.Declining) { }
    val darker = (screen as? SpinScreen.Reveal)?.prize == SpinPrize.MINUS_HALF
    val scrim by animateColorAsState(if (darker) ScrimDark else Scrim, tween(900), label = "scrim")
    Box(
        Modifier.fillMaxSize().background(scrim)
            // The app behind does not take touches while the roulette is open.
            .clickable(remember { MutableInteractionSource() }, indication = null) { },
    ) {
        val reveal = screen as? SpinScreen.Reveal
        if (reveal?.prize == SpinPrize.DOUBLE) Rays(Modifier.fillMaxSize())
        if (reveal?.prize == SpinPrize.MINUS_HALF) Drizzle(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val revealing = reveal != null
            if (!revealing) {
                Text(stringResource(R.string.spin_title), color = Color.White, style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center)
                Text(stringResource(R.string.spin_subtitle), color = Color(0xFFDFE7F1), style = MaterialTheme.typography.bodyMedium)
                val semester = when (screen) {
                    is SpinScreen.Spinning -> screen.preview.afterSpin
                    is SpinScreen.Ask -> screen.preview.now
                    is SpinScreen.Declining -> screen.preview.now
                    is SpinScreen.Declined -> screen.bonus
                    else -> 0
                }
                SemesterChip(semester, Modifier.padding(top = 12.dp))
            }
            val wheelSize by animateDpAsState(if (revealing) 170.dp else 270.dp, tween(600), label = "wheelSize")
            Wheel(screen, Modifier.padding(top = if (revealing) 16.dp else 24.dp).size(wheelSize),
                onSpin = { (screen as? SpinScreen.Ask)?.let { viewModel.spin(it.preview) } },
                onStopped = viewModel::spinEnded)
            when (screen) {
                is SpinScreen.Ask -> AskButtons(screen.preview, onSpin = { viewModel.spin(screen.preview) },
                    onDecline = { viewModel.askDecline(screen.preview) })
                is SpinScreen.Spinning -> Button(onClick = {}, enabled = false, modifier = Modifier.padding(top = 24.dp),
                    colors = ButtonDefaults.buttonColors(disabledContainerColor = Blue.copy(alpha = 0.45f),
                        disabledContentColor = Color.White.copy(alpha = 0.7f))) {
                    Text(stringResource(R.string.spin_spinning), style = MaterialTheme.typography.titleMedium)
                }
                is SpinScreen.Reveal -> RevealCard(screen.prize, sound, onTake = viewModel::take)
                is SpinScreen.Declined -> Surface(Modifier.padding(top = 28.dp), shape = RoundedCornerShape(16.dp)) {
                    Text(stringResource(R.string.spin_declined, SpinRules.bonusLabel(screen.bonus, AppDates.decimalSeparator())), Modifier.padding(16.dp),
                        style = MaterialTheme.typography.titleSmall, color = Color(0xFF2E7D32))
                }
                else -> Unit
            }
        }
        AnimatedVisibility(screen is SpinScreen.Declining, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it }, exit = slideOutVertically { it }) {
            val preview = (screen as? SpinScreen.Declining)?.preview ?: return@AnimatedVisibility
            DeclineSheet(preview, onBack = viewModel::back, onConfirm = { viewModel.decline(preview) })
        }
    }
}

@Composable
private fun SemesterChip(hundredths: Int, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.14f))
        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 5.dp)) {
        Text(stringResource(R.string.spin_semester, SpinRules.bonusLabel(hundredths, AppDates.decimalSeparator())), color = Color.White,
            style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun AskButtons(preview: SpinPreview, onSpin: () -> Unit, onDecline: () -> Unit) {
    Button(onClick = onSpin, modifier = Modifier.padding(top = 24.dp).height(52.dp).width(150.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Color.White)) {
        Text(stringResource(R.string.spin_button), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
    Text(stringResource(R.string.spin_cost, SpinRules.bonusLabel(preview.afterSpin, AppDates.decimalSeparator())), Modifier.padding(top = 8.dp),
        color = Color(0xFFCFD8E3), style = MaterialTheme.typography.bodySmall)
    TextButton(onClick = onDecline, modifier = Modifier.padding(top = 6.dp)) {
        Text(stringResource(R.string.spin_decline), color = Color(0xFFE4EBF4), style = MaterialTheme.typography.bodyMedium,
            textDecoration = TextDecoration.Underline)
    }
}

/**
 * The wheel: one fixed blue with white lines and "?" on every slice (the prizes are never shown on it). On
 * "Girar" it turns about 6 times in 3,6 s and stops with the drawn slice under the pointer, with a light tick
 * on each slice that passes. Revealed, the winning slice gets lighter; the negative prizes take the color out.
 */
@Composable
private fun Wheel(screen: SpinScreen, modifier: Modifier, onSpin: () -> Unit, onStopped: (SpinPrize) -> Unit) {
    val rotation = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    val spinning = screen as? SpinScreen.Spinning
    val revealed = (screen as? SpinScreen.Reveal)?.prize
    LaunchedEffect(spinning?.prize) {
        val prize = spinning?.prize ?: return@LaunchedEffect
        val index = prize.ordinal
        val start = rotation.value
        val landing = (360f - (index * SLICE + SLICE / 2)) % 360f
        val target = start - (start % 360f) + 360f * 6 + landing
        launch {
            var last = -1
            snapshotFlow { (rotation.value / SLICE).toInt() }.collect {
                if (last >= 0 && it != last) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                last = it
            }
        }
        rotation.animateTo(target, tween(3_600, easing = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)))
        onStopped(prize)
    }
    // A wheel shown again after the app reopened lands on the prize's slice without spinning.
    LaunchedEffect(revealed) {
        if (revealed != null && spinning == null && !rotation.isRunning) {
            val landing = (360f - (revealed.ordinal * SLICE + SLICE / 2)) % 360f
            if (abs(rotation.value % 360f - landing) > 0.5f) rotation.snapTo(landing)
        }
    }
    val gray by animateFloatAsState(
        when (revealed) { SpinPrize.MINUS_QUARTER -> 0.5f; SpinPrize.MINUS_HALF -> 1f; else -> 0f },
        tween(900), label = "wheelGray",
    )
    val glow by animateFloatAsState(if (revealed != null) 1f else 0f, tween(500), label = "winner")
    val speedBlur = (abs(rotation.velocity) / 700f).coerceAtMost(4f)
    val measurer = rememberTextMeasurer()
    val description = stringResource(R.string.spin_wheel_description)
    Box(modifier.semantics { contentDescription = description }
        .clickable(enabled = screen is SpinScreen.Ask, onClick = onSpin), contentAlignment = Alignment.Center) {
        val blue = lerp(Blue, WheelGray, gray)
        Canvas(Modifier.fillMaxSize().blur(speedBlur.dp)) {
            val radius = size.minDimension / 2
            val c = center
            rotate(rotation.value, c) {
                drawCircle(blue, radius, c)
                drawCircle(Color.White, radius - 6.dp.toPx(), c, style = Stroke(2.5.dp.toPx()))
                repeat(SLICES) { i ->
                    val a = Math.toRadians((i * SLICE - 90).toDouble())
                    val end = Offset(c.x + (radius - 6.dp.toPx()) * cos(a).toFloat(), c.y + (radius - 6.dp.toPx()) * sin(a).toFloat())
                    drawLine(Color.White, c, end, 2.5.dp.toPx())
                    drawCircle(Color.White, 3.dp.toPx(), Offset(c.x + (radius - 3.dp.toPx()) * cos(a).toFloat(),
                        c.y + (radius - 3.dp.toPx()) * sin(a).toFloat()))
                }
            }
            // The "?" turn with the wheel but always stand upright.
            val style = TextStyle(color = Color.White.copy(alpha = 0.9f), fontSize = (radius / 7).toSp(), fontWeight = FontWeight.ExtraBold)
            val layout = measurer.measure("?", style)
            repeat(SLICES) { i ->
                val mid = Math.toRadians((i * SLICE + SLICE / 2 - 90 + rotation.value).toDouble())
                val r = radius * 0.62f
                drawText(layout, topLeft = Offset(c.x + r * cos(mid).toFloat() - layout.size.width / 2f,
                    c.y + r * sin(mid).toFloat() - layout.size.height / 2f))
            }
            if (glow > 0f) {
                // The winning slice (under the pointer) gets lighter.
                val inner = radius - 6.dp.toPx()
                val path = Path().apply {
                    moveTo(c.x, c.y)
                    arcTo(androidx.compose.ui.geometry.Rect(c.x - inner, c.y - inner, c.x + inner, c.y + inner), -90f - SLICE / 2, SLICE, false)
                    close()
                }
                drawPath(path, Color.White.copy(alpha = 0.35f * glow))
                drawPath(path, Color.White.copy(alpha = glow), style = Stroke(3.dp.toPx()))
            }
        }
        Box(Modifier.size(56.dp * (if (revealed != null) 0.7f else 1f)).clip(CircleShape).background(Color.White)
            .border(3.dp, blue, CircleShape), contentAlignment = Alignment.Center) {
            Text("XP", color = blue, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelLarge)
        }
        Pointer(Modifier.align(Alignment.TopCenter).offset(y = (-12).dp))
    }
}

@Composable
private fun Pointer(modifier: Modifier) {
    Canvas(modifier.size(28.dp, 26.dp)) {
        val path = Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close() }
        drawPath(path, Color.Black.copy(alpha = 0.3f), style = Stroke(3.dp.toPx()))
        drawPath(path, Color.White)
    }
}

/** One look per prize: 2x the biggest party, 1,25x lighter, 1x neutral, the negatives faded. */
private data class RevealLook(val head: Int, val text: Int, val background: Color, val border: Color, val number: Brush, val ink: Color)

private fun lookOf(prize: SpinPrize): RevealLook = when (prize) {
    SpinPrize.DOUBLE -> RevealLook(R.string.spin_double_head, R.string.spin_double_text, Color(0xFFFFF3C4), Color(0xFFF9A825),
        Brush.verticalGradient(listOf(Color(0xFFFFB300), Color(0xFFE65100))), Color(0xFF5A3A00))
    SpinPrize.PLUS_QUARTER -> RevealLook(R.string.spin_quarter_head, R.string.spin_quarter_text, Color.White, Color(0xFF66BB6A),
        Brush.verticalGradient(listOf(Color(0xFF2E7D32), Color(0xFF2E7D32))), Color(0xFF1B5E20))
    SpinPrize.NORMAL -> RevealLook(R.string.spin_normal_head, R.string.spin_normal_text, Color.White, Color(0xFF90A4AE),
        Brush.verticalGradient(listOf(Color(0xFF546E7A), Color(0xFF546E7A))), Color(0xFF37474F))
    SpinPrize.MINUS_QUARTER -> RevealLook(R.string.spin_minus_quarter_head, R.string.spin_minus_quarter_text, Color(0xFFECEFF1),
        Color(0xFFB0BEC5), Brush.verticalGradient(listOf(Color(0xFF78909C), Color(0xFF78909C))), Color(0xFF546E7A))
    SpinPrize.MINUS_HALF -> RevealLook(R.string.spin_minus_half_head, R.string.spin_minus_half_text, Color(0xFFCFD4D9),
        Color(0xFFB7BEC5), Brush.verticalGradient(listOf(Color(0xFF7D8790), Color(0xFF7D8790))), Color(0xFF4B555E))
}

@Composable
private fun RevealCard(prize: SpinPrize, sound: Boolean, onTake: () -> Unit) {
    val look = lookOf(prize)
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scale = remember(prize) { Animatable(if (prize == SpinPrize.DOUBLE) 0.3f else if (prize == SpinPrize.PLUS_QUARTER) 0.85f else 1f) }
    val drop = remember(prize) { Animatable(if (prize.negative) -40f else 0f) }
    val alpha = remember(prize) { Animatable(0f) }
    val pulse = remember(prize) { Animatable(1f) }
    val ring = remember(prize) { Animatable(0f) }
    LaunchedEffect(prize) {
        when (prize) {
            SpinPrize.DOUBLE -> {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                CelebrationSound.play(context, R.raw.prestige_fanfare, sound)
                launch { alpha.animateTo(1f, tween(200)) }
                scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow))
                repeat(2) { pulse.animateTo(1.15f, tween(180)); pulse.animateTo(1f, tween(220)) }
            }
            SpinPrize.PLUS_QUARTER -> {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                CelebrationSound.play(context, R.raw.celebrate_default, sound)
                launch { alpha.animateTo(1f, tween(200)) }
                launch { ring.animateTo(1f, tween(300)); ring.animateTo(0.35f, tween(900)) }
                scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
            }
            SpinPrize.NORMAL -> alpha.animateTo(1f, tween(450))
            SpinPrize.MINUS_QUARTER, SpinPrize.MINUS_HALF -> {
                val time = if (prize == SpinPrize.MINUS_HALF) 1_300 else 900
                launch { alpha.animateTo(if (prize == SpinPrize.MINUS_HALF) 0.96f else 1f, tween(time)) }
                drop.animateTo(0f, tween(time, easing = LinearEasing))
            }
        }
    }
    Box(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 20.dp), contentAlignment = Alignment.Center) {
        if (prize == SpinPrize.DOUBLE) Confetti(Modifier.fillMaxWidth().height(420.dp))
        if (prize == SpinPrize.PLUS_QUARTER) Sparkles(Modifier.fillMaxWidth().height(300.dp))
        Surface(
            Modifier.offset { androidx.compose.ui.unit.IntOffset(0, drop.value.dp.roundToPx()) }.scale(scale.value).graphicsLayer { this.alpha = alpha.value },
            shape = RoundedCornerShape(24.dp), color = look.background,
            border = BorderStroke(if (prize == SpinPrize.DOUBLE) 4.dp else 2.dp,
                if (prize == SpinPrize.PLUS_QUARTER) look.border.copy(alpha = 0.4f + 0.6f * ring.value) else look.border),
            shadowElevation = if (prize.positive) 16.dp else 4.dp,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(look.head), color = look.ink, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                Text(SpinRules.label(prize, AppDates.decimalSeparator()), Modifier.padding(top = 8.dp).scale(pulse.value),
                    style = TextStyle(brush = look.number, fontSize = if (prize == SpinPrize.DOUBLE) 76.sp else 60.sp, fontWeight = FontWeight.Black))
                Text(stringResource(look.text), Modifier.padding(top = 8.dp), color = look.ink,
                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                if (prize != SpinPrize.NORMAL) {
                    Box(Modifier.padding(top = 12.dp).clip(RoundedCornerShape(14.dp)).background(look.ink.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 5.dp)) {
                        Text(stringResource(R.string.spin_until), color = look.ink, style = MaterialTheme.typography.labelLarge)
                    }
                }
                Button(onClick = onTake, modifier = Modifier.padding(top = 16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Color.White)) {
                    Text(stringResource(R.string.spin_take), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** 2x: gold rays turning slowly behind everything. */
@Composable
private fun Rays(modifier: Modifier) {
    val turn by rememberInfiniteTransition(label = "rays").animateFloat(0f, 360f,
        infiniteRepeatable(tween(14_000, easing = LinearEasing)), label = "raysTurn")
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height * 0.55f)
        val r = size.maxDimension
        rotate(turn, c) {
            repeat(16) { i ->
                val start = i * 22.5f
                drawArc(Brush.radialGradient(listOf(Color(0x66FFD54F), Color.Transparent), c, r * 0.5f), start, 9f, true,
                    topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2))
            }
        }
    }
}

/** 2x: confetti falling for a little over two seconds. */
@Composable
private fun Confetti(modifier: Modifier) {
    val pieces = remember {
        val colors = listOf(0xFFFFCA28, 0xFF66BB6A, 0xFF42A5F5, 0xFFEF5350, 0xFFAB47BC)
        List(40) { Triple(Random.nextFloat(), Random.nextFloat() * 0.5f + 0.5f, Color(colors[it % colors.size])) }
    }
    val fall = remember { Animatable(0f) }
    LaunchedEffect(Unit) { fall.animateTo(1f, tween(2_300, easing = LinearEasing)) }
    if (fall.value >= 1f) return
    Canvas(modifier) {
        pieces.forEachIndexed { i, (x, speed, color) ->
            val y = -20f + (size.height + 40f) * fall.value * speed * 1.6f - (i % 5) * 30f
            if (y < -20f || y > size.height) return@forEachIndexed
            rotate(fall.value * 720f * speed + i * 37f, Offset(x * size.width, y)) {
                drawRect(color, Offset(x * size.width - 4f, y - 7f), Size(8.dp.toPx() / 2, 14.dp.toPx() / 2))
            }
        }
    }
}

/** 1,25x: four green sparkles blinking around the card. */
@Composable
private fun Sparkles(modifier: Modifier) {
    val blink by rememberInfiniteTransition(label = "sparkles").animateFloat(0.2f, 1f,
        infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "blink")
    Box(modifier) {
        listOf(Alignment.TopStart to 1f, Alignment.TopEnd to 0.6f, Alignment.BottomStart to 0.7f, Alignment.BottomEnd to 1f)
            .forEachIndexed { i, (where, size) ->
                Text("✦", Modifier.align(where).graphicsLayer { alpha = if (i % 2 == 0) blink else 1.2f - blink },
                    color = Color(0xFFA5D6A7), fontSize = (22 * size).sp)
            }
    }
}

/** −0,50x: a faint gray drizzle behind everything. */
@Composable
private fun Drizzle(modifier: Modifier) {
    val drops = remember { List(36) { Random.nextFloat() to Random.nextFloat() } }
    val t by rememberInfiniteTransition(label = "drizzle").animateFloat(0f, 1f,
        infiniteRepeatable(tween(1_600, easing = LinearEasing)), label = "drizzleFall")
    Canvas(modifier) {
        drops.forEach { (x, phase) ->
            val y = ((phase + t) % 1f) * size.height
            drawLine(Color.White.copy(alpha = 0.12f), Offset(x * size.width, y), Offset(x * size.width - 3f, y + 18.dp.toPx()), 1.5.dp.toPx())
        }
    }
}

@Composable
private fun DeclineSheet(preview: SpinPreview, onBack: () -> Unit, onConfirm: () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 22.dp, bottom = 24.dp).systemBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.spin_decline_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.spin_decline_text), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 14.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.spin_decline_bonus), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text("${SpinRules.bonusLabel(preview.now, AppDates.decimalSeparator())} → ${SpinRules.bonusLabel(preview.afterDecline, AppDates.decimalSeparator())}",
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E7D32))
                }
                Text(stringResource(R.string.spin_decline_reset), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onBack, Modifier.weight(1f)) { Text(stringResource(R.string.spin_decline_back)) }
                Button(onClick = onConfirm, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Blue)) {
                    Text(stringResource(R.string.spin_decline_confirm))
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

/** Sprint 12: the app behind the roulette in shades of gray (a color filter of Android 12+; no-op before). */
fun Modifier.grayscale(): Modifier = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
    graphicsLayer {
        val matrix = android.graphics.ColorMatrix().apply { setSaturation(0f) }
        renderEffect = android.graphics.RenderEffect
            .createColorFilterEffect(android.graphics.ColorMatrixColorFilter(matrix))
            .asComposeRenderEffect()
    }
} else this
