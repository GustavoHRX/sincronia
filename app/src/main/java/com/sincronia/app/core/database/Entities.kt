package com.sincronia.app.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

@Entity(
    tableName = "events",
    primaryKeys = ["accountId", "localId"],
    indices = [
        Index(value = ["accountId", "googleId"], unique = true),
        Index(value = ["accountId", "startAt"]),
        Index(value = ["accountId", "startDate"]),
    ],
)
data class EventEntity(
    val localId: String,
    val accountId: String,
    val googleId: String?,
    val calendarId: String = "primary",
    val title: String,
    val description: String? = null,
    val location: String? = null,
    val allDay: Boolean = false,
    val startAt: Instant? = null,
    val endAt: Instant? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val timeZone: String? = null,
    val status: String = "confirmed",
    val eventType: String = "default",
    val recurringEventId: String? = null,
    val originalStartTime: String? = null,
    val organizerSelf: Boolean = true,
    val guestsCanModify: Boolean = false,
    val selfResponseStatus: String? = null,
    val reminderUseDefault: Boolean = true,
    val reminderMinutes: List<Int> = emptyList(),
    val colorId: String? = null,
    val htmlLink: String? = null,
    val etag: String? = null,
    val remoteUpdated: Instant? = null,
    val updatedAt: Instant = Instant.now(),
    val deleted: Boolean = false,
    val syncState: String = "SYNCED",
)

@Entity(
    tableName = "tasks",
    primaryKeys = ["accountId", "localId"],
    indices = [
        Index(value = ["accountId", "googleId"], unique = true),
        Index(value = ["accountId", "taskListId", "dueDate"]),
        Index(value = ["accountId", "parentId"]),
    ],
)
data class TaskEntity(
    val localId: String,
    val accountId: String,
    val googleId: String?,
    val taskListId: String,
    val remoteTaskListId: String? = null,
    val title: String,
    val notes: String? = null,
    val dueDate: LocalDate? = null,
    val status: String = "needsAction",
    val completedAt: Instant? = null,
    val parentId: String? = null,
    val position: String? = null,
    val hidden: Boolean = false,
    val webViewLink: String? = null,
    val etag: String? = null,
    val remoteUpdated: Instant? = null,
    val updatedAt: Instant = Instant.now(),
    val deleted: Boolean = false,
    val syncState: String = "SYNCED",
)

@Entity(tableName = "task_lists", primaryKeys = ["accountId", "googleId"])
data class TaskListEntity(
    val accountId: String,
    val googleId: String,
    val title: String,
    val isDefault: Boolean = false,
    val etag: String? = null,
    val remoteUpdated: Instant? = null,
)

@Entity(
    tableName = "alarms",
    indices = [Index(value = ["accountId", "itemType", "itemLocalId", "slot"], unique = true), Index("triggerAt")],
)
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val accountId: String,
    val itemType: String,
    val itemLocalId: String,
    /**
     * One row per alarm of the item. Slot 0 holds the user's choice (mode, offset, time) and the
     * first alarm; slots 1 to 4 are the other reminders of an AUTO event, nearest to the start last.
     */
    @ColumnInfo(defaultValue = "0") val slot: Int = 0,
    val mode: String = "OFF",
    val offsetMinutes: Int? = null,
    val localTime: LocalTime? = null,
    val triggerAt: Instant? = null,
    val scheduled: Boolean = false,
    val snoozedUntil: Instant? = null,
    val dismissedTriggerAt: Instant? = null,
    val soundUri: String? = null,
    val vibrate: Boolean = true,
)

@Entity(
    tableName = "outbox",
    indices = [Index(value = ["accountId", "itemType", "itemLocalId"], unique = true)],
)
data class OutboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: String,
    val itemType: String,
    val itemLocalId: String,
    val operation: String,
    val changedFields: List<String> = emptyList(),
    val state: String = "PENDING",
    val attempts: Int = 0,
    val nextAttemptAt: Instant? = null,
    val lastError: String? = null,
    val createdAt: Instant = Instant.now(),
)

// The key is also prefixed with "<accountId>:" for future multi-account support.
@Entity(tableName = "sync_meta")
data class SyncMetaEntity(
    @PrimaryKey val key: String,
    val accountId: String,
    val value: String,
)

/**
 * Sprint 4: a daily habit, kept only on this phone (never sent to Google).
 * It counts in the grid from [createdOn] on, so a new habit does not empty the days before it.
 */
@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdOn: LocalDate,
    val position: Int,
)

/** Sprint 4: the habit [habitId] was done on [date]. Deleting the habit deletes its days. */
@Entity(
    tableName = "habit_checks",
    primaryKeys = ["habitId", "date"],
    foreignKeys = [ForeignKey(entity = HabitEntity::class, parentColumns = ["id"], childColumns = ["habitId"],
        onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["date"])],
)
data class HabitCheckEntity(
    val habitId: Long,
    val date: LocalDate,
)

/**
 * Sprint 7: a goal of the Metas mode. It always has habits attached ([GoalHabitEntity]), each with its own
 * target in times. [period] is `MONTHLY` (starts again on day 1, a result per month) or `OPEN` (no end date:
 * counts from [startDate] until every habit reaches its target or the goal is archived). Progress is never
 * stored: it comes from `habit_checks`.
 */
@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val period: String,
    val startDate: LocalDate,
    val archived: Boolean = false,
    val position: Int,
)

/** Sprint 7: the habit [habitId] counts for the goal [goalId], which wants it [targetCount] times. */
@Entity(
    tableName = "goal_habits",
    primaryKeys = ["goalId", "habitId"],
    foreignKeys = [
        ForeignKey(entity = GoalEntity::class, parentColumns = ["id"], childColumns = ["goalId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = HabitEntity::class, parentColumns = ["id"], childColumns = ["habitId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index(value = ["habitId"])],
)
data class GoalHabitEntity(
    val goalId: Long,
    val habitId: Long,
    val targetCount: Int,
)

/**
 * Sprint 8: XP already earned for good. A day is written when it locks (two days later), so unmarking
 * today or yesterday still takes XP back, and deleting a habit later does not. The same thing is never
 * paid twice (unique owner + day + source + reference).
 * [ownerId] is the Google `sub` of the account the XP belongs to ("demo" in demonstration mode), never the
 * e-mail (decision of 12/12: XP stays on the phone but tied to the account, so a level cannot move to
 * another account).
 */
@Entity(tableName = "xp_ledger", indices = [Index(value = ["ownerId", "date", "source", "refId"], unique = true)])
data class XpLedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerId: String,
    val date: LocalDate,
    val source: String,
    val refId: Long,
    val amount: Int,
)

/**
 * Sprint 8 (part 3): what each task is worth, 5 or 10 XP, drawn once when the task is first seen on this
 * phone: created in the app or arriving from Google in the sync (answer 2 of 12/12). A SQLite trigger on
 * `tasks` draws it ([TASK_XP_TRIGGER]), so no write path can forget it. Only on the phone; never sent to
 * Google. [id] is the `refId` of the XP in `xp_ledger` (the task's own id is text).
 */
@Entity(tableName = "task_xp", indices = [Index(value = ["taskLocalId"], unique = true)])
data class TaskXpEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskLocalId: String,
    val value: Int,
)

/** A completed task with its XP value, read by the XP rules. */
data class CompletedTaskXp(val refId: Long, val value: Int, val completedAt: java.time.Instant)

/**
 * Sprint 10: an event the user marked as "Dia importante". Local only, like the alarms: it never goes to
 * Google. Up to 3 important events on a day make the gold ring of the Agenda calendar stronger.
 */
@Entity(tableName = "important_events", primaryKeys = ["accountId", "eventLocalId"])
data class ImportantEventEntity(
    val accountId: String,
    val eventLocalId: String,
)

/**
 * Sprint 12 (request of 15/12): the daily roulette. One row per account and day, written the moment the user
 * chooses: [choice] is SPIN or DECLINE, [prize] the multiplier drawn in hundredths (null when declined), and
 * [seen] whether "Retire seu bônus!" was tapped (if the app closes during the spin, the prize is shown again
 * on the next open, never drawn again). Like the XP, it belongs to the account ([ownerId] is the Google `sub`
 * or "demo") and stays on the phone.
 */
@Entity(tableName = "daily_spin", primaryKeys = ["ownerId", "date"])
data class DailySpinEntity(
    val ownerId: String,
    val date: LocalDate,
    val choice: String,
    val prize: Int?,
    val seen: Boolean,
)

