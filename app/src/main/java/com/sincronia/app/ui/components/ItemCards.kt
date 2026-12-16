package com.sincronia.app.ui.components

import com.sincronia.app.core.i18n.AppDates
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.sincronia.app.R
import com.sincronia.app.core.database.EventEntity
import com.sincronia.app.core.database.TaskEntity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private val hourFormat = DateTimeFormatter.ofPattern("HH:mm")
private val dayHourFormat: DateTimeFormatter get() = AppDates.skeleton("dMHHmm")
private val dayFormat: DateTimeFormatter get() = AppDates.skeleton("dM")

/** Sprint 8 (part 3): XP of each task (localId to 5 or 10), provided by the nav host; missing = no badge. */
val LocalTaskXp = compositionLocalOf<Map<String, Int>> { emptyMap() }

/** ARGB of each connected account (Sprint 2), provided by the screens; empty = no stripe. */
val LocalAccountColors = compositionLocalOf<Map<String, Long>> { emptyMap() }

/** Stripe on the left edge in the color of the item's account; the card's shape rounds it. */
@Composable
private fun Modifier.accountStripe(accountId: String): Modifier {
    val argb = LocalAccountColors.current[accountId] ?: return this
    return drawBehind { drawRect(Color(argb), size = Size(STRIPE_WIDTH.toPx(), size.height)) }
}

private val STRIPE_WIDTH = 6.dp

/** Event card shared by Today and Agenda; times are shown relative to [day]. */
@Composable
fun EventCard(event: EventEntity, day: LocalDate, modifier: Modifier = Modifier, important: Boolean = false, onClick: () -> Unit = {}) {
    Card(onClick = onClick, modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = com.sincronia.app.ui.levels.LocalSkin.current.style.cardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
      Column(Modifier.fillMaxWidth().accountStripe(event.accountId)) {
        // Sprint 10: an event marked as "Dia importante" has a gold star before the title.
        androidx.compose.foundation.layout.Row(Modifier.padding(start = 12.dp, top = 12.dp, end = 12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            if (important) {
                androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_star),
                    contentDescription = stringResource(R.string.event_important), tint = com.sincronia.app.ui.theme.GoldDeep,
                    modifier = Modifier.padding(end = 6.dp).size(18.dp))
            }
            Text(event.title, style = MaterialTheme.typography.titleMedium)
        }
        Text(eventTimeLabel(event, day), Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (event.recurringEventId != null) {
            Text(stringResource(R.string.recurring_read_only), Modifier.padding(start = 12.dp, bottom = 12.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (event.syncState == "FAILED") FailedLabel()
      }
    }
}

@Composable
private fun FailedLabel() {
    Text(stringResource(R.string.sync_failed_short), Modifier.padding(start = 12.dp, bottom = 12.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

/** Task card shared by the screens: the checkbox completes or undoes, a tap opens the editor. */
@Composable
fun TaskCard(
    task: TaskEntity,
    subtitle: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    onCompletedChange: ((Boolean) -> Unit)? = null,
) {
    val completed = task.status == "completed"
    val description = stringResource(R.string.complete_task, task.title)
    Card(onClick = onClick, modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = com.sincronia.app.ui.levels.LocalSkin.current.style.cardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Row(Modifier.fillMaxWidth().accountStripe(task.accountId), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = completed, onCheckedChange = onCompletedChange, enabled = onCompletedChange != null,
                modifier = Modifier.padding(start = 12.dp, end = 4.dp).semantics { contentDescription = description })
            Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                Text(task.title, style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (completed) TextDecoration.LineThrough else null)
                subtitle?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (task.syncState == "FAILED") {
                    Text(stringResource(R.string.sync_failed_short), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                }
            }
            LocalTaskXp.current[task.localId]?.let { TaskXpBadge(it, completed) }
        }
    }
}

/** Sprint 8 (part 3, answer 4): "+5 XP" or "+10 XP" at the end of the card; faded once the task is done. */
@Composable
private fun TaskXpBadge(value: Int, completed: Boolean) {
    val color = MaterialTheme.colorScheme.primary.copy(alpha = if (completed) 0.45f else 1f)
    Text(stringResource(R.string.task_xp_badge, value), style = MaterialTheme.typography.labelMedium, color = color,
        modifier = Modifier.padding(end = 12.dp)
            .border(1.dp, color, androidx.compose.foundation.shape.RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp))
}

@Composable
private fun eventTimeLabel(event: EventEntity, day: LocalDate): String {
    if (event.allDay) {
        val lastDay = event.endDate?.minusDays(1)
        return if (lastDay != null && lastDay > day) {
            stringResource(R.string.all_day_until, lastDay.format(dayFormat))
        } else {
            stringResource(R.string.all_day)
        }
    }
    val zone = ZoneId.systemDefault()
    val start = event.startAt?.atZone(zone) ?: return ""
    val end = event.endAt?.atZone(zone) ?: return relativeTime(start, day)
    return stringResource(R.string.time_range, relativeTime(start, day), relativeTime(end, day))
}

@Composable
private fun relativeTime(time: ZonedDateTime, day: LocalDate): String = when (time.toLocalDate()) {
    day -> time.format(hourFormat)
    day.minusDays(1) -> stringResource(R.string.time_yesterday, time.format(hourFormat))
    day.plusDays(1) -> stringResource(R.string.time_tomorrow, time.format(hourFormat))
    else -> time.format(dayHourFormat)
}
