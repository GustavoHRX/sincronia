package com.sincronia.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(events: List<EventEntity>)
    @Query("SELECT * FROM events WHERE accountId = :accountId AND deleted = 0 AND ( (allDay = 1 AND startDate <= :day AND endDate > :day) OR (allDay = 0 AND startAt < :end AND endAt > :start) ) ORDER BY allDay DESC, startAt, title")
    fun observeDay(accountId: String, day: LocalDate, start: Instant, end: Instant): Flow<List<EventEntity>>
    @Query("SELECT * FROM events WHERE accountId = :accountId AND deleted = 0 AND ( (allDay = 1 AND startDate < :toDate AND endDate > :fromDate) OR (allDay = 0 AND startAt < :end AND endAt > :start) )")
    fun observeRange(accountId: String, fromDate: LocalDate, toDate: LocalDate, start: Instant, end: Instant): Flow<List<EventEntity>>
    @Query("SELECT * FROM events WHERE accountId = :accountId AND googleId = :googleId LIMIT 1")
    suspend fun byGoogleId(accountId: String, googleId: String): EventEntity?
    @Query("SELECT * FROM events WHERE accountId = :accountId AND syncState = 'SYNCED'")
    suspend fun synced(accountId: String): List<EventEntity>
    @Query("SELECT * FROM events WHERE accountId = :accountId") suspend fun all(accountId: String): List<EventEntity>
    /** Candidates for alarms: timed events starting in [from, to) and all-day ones in [fromDate, toDate). */
    @Query("SELECT * FROM events WHERE accountId = :accountId AND deleted = 0 AND ((allDay = 0 AND startAt >= :from AND startAt < :to) OR (allDay = 1 AND startDate >= :fromDate AND startDate < :toDate))")
    suspend fun alarmCandidates(accountId: String, from: Instant, to: Instant, fromDate: LocalDate, toDate: LocalDate): List<EventEntity>
    @Query("SELECT * FROM events WHERE accountId = :accountId AND localId = :localId LIMIT 1")
    suspend fun byLocalId(accountId: String, localId: String): EventEntity?
    /** localIds are UUIDs, unique across accounts: finds the account of an item opened by id (Sprint 2). */
    @Query("SELECT * FROM events WHERE localId = :localId LIMIT 1")
    suspend fun byLocalIdAnyAccount(localId: String): EventEntity?
    @Query("SELECT * FROM events WHERE accountId = :accountId AND localId = :localId LIMIT 1")
    fun observe(accountId: String, localId: String): Flow<EventEntity?>
    @Query("DELETE FROM events WHERE accountId = :accountId AND localId IN (:localIds)")
    suspend fun deleteLocal(accountId: String, localIds: List<String>)
    @Query("DELETE FROM events WHERE accountId = :accountId") suspend fun deleteAccount(accountId: String)
}

@Dao
interface TaskDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(tasks: List<TaskEntity>)
    @Query("SELECT * FROM tasks WHERE accountId = :accountId AND deleted = 0 AND dueDate = :day AND status != 'completed' ORDER BY position, title")
    fun observeDay(accountId: String, day: LocalDate): Flow<List<TaskEntity>>
    @Query("SELECT * FROM tasks WHERE accountId = :accountId AND deleted = 0 AND status != 'completed' AND dueDate >= :start AND dueDate < :end")
    fun observeRange(accountId: String, start: LocalDate, end: LocalDate): Flow<List<TaskEntity>>
    @Query("SELECT * FROM tasks WHERE accountId = :accountId AND deleted = 0 AND status != 'completed' AND dueDate < :today ORDER BY dueDate, position, title")
    fun observeOverdue(accountId: String, today: LocalDate): Flow<List<TaskEntity>>
    @Query("SELECT * FROM tasks WHERE accountId = :accountId AND deleted = 0 AND hidden = 0 AND status = 'completed' AND completedAt >= :start AND completedAt < :end ORDER BY completedAt DESC, title")
    fun observeCompletedBetween(accountId: String, start: Instant, end: Instant): Flow<List<TaskEntity>>
    @Query("SELECT * FROM tasks WHERE accountId = :accountId AND deleted = 0 AND taskListId = :listId AND (status != 'completed' OR completedAt >= :completedSince) ORDER BY status, position, title")
    fun observeList(accountId: String, listId: String, completedSince: Instant): Flow<List<TaskEntity>>
    @Query("SELECT * FROM tasks WHERE accountId = :accountId AND googleId = :googleId LIMIT 1")
    suspend fun byGoogleId(accountId: String, googleId: String): TaskEntity?
    @Query("SELECT * FROM tasks WHERE accountId = :accountId") suspend fun all(accountId: String): List<TaskEntity>
    @Query("SELECT * FROM tasks WHERE accountId = :accountId AND deleted = 0 AND status != 'completed' AND dueDate >= :from AND dueDate < :to")
    suspend fun alarmCandidates(accountId: String, from: LocalDate, to: LocalDate): List<TaskEntity>
    @Query("SELECT * FROM tasks WHERE accountId = :accountId AND localId = :localId LIMIT 1")
    suspend fun byLocalId(accountId: String, localId: String): TaskEntity?
    @Query("SELECT * FROM tasks WHERE localId = :localId LIMIT 1")
    suspend fun byLocalIdAnyAccount(localId: String): TaskEntity?
    @Query("SELECT * FROM tasks WHERE accountId = :accountId AND localId = :localId LIMIT 1")
    fun observe(accountId: String, localId: String): Flow<TaskEntity?>
    @Query("DELETE FROM tasks WHERE accountId = :accountId AND localId IN (:localIds)")
    suspend fun deleteLocal(accountId: String, localIds: List<String>)
    @Query("DELETE FROM tasks WHERE accountId = :accountId AND taskListId = :listId")
    suspend fun deleteList(accountId: String, listId: String)
    @Query("DELETE FROM tasks WHERE accountId = :accountId") suspend fun deleteAccount(accountId: String)
}

@Dao
interface TaskListDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(lists: List<TaskListEntity>)
    @Query("SELECT * FROM task_lists WHERE accountId = :accountId ORDER BY isDefault DESC, title")
    fun observeAll(accountId: String): Flow<List<TaskListEntity>>
    @Query("SELECT * FROM task_lists WHERE accountId = :accountId") suspend fun all(accountId: String): List<TaskListEntity>
    @Query("DELETE FROM task_lists WHERE accountId = :accountId AND googleId = :googleId")
    suspend fun delete(accountId: String, googleId: String)
    @Query("DELETE FROM task_lists WHERE accountId = :accountId") suspend fun deleteAccount(accountId: String)
}

@Dao
interface AlarmDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(alarm: AlarmEntity): Long
    @Query("SELECT * FROM alarms WHERE accountId = :accountId AND itemType = :itemType AND itemLocalId = :itemLocalId AND slot = 0")
    suspend fun forItem(accountId: String, itemType: String, itemLocalId: String): AlarmEntity?
    @Query("SELECT * FROM alarms WHERE accountId = :accountId AND triggerAt > :now ORDER BY triggerAt LIMIT 50")
    suspend fun upcoming(accountId: String, now: Instant): List<AlarmEntity>
    @Query("SELECT * FROM alarms WHERE accountId = :accountId") suspend fun all(accountId: String): List<AlarmEntity>
    @Query("SELECT * FROM alarms WHERE id = :id") suspend fun byId(id: Int): AlarmEntity?
    @Query("SELECT * FROM alarms WHERE scheduled = 1") suspend fun scheduled(): List<AlarmEntity>
    @Query("SELECT * FROM alarms WHERE accountId = :accountId AND itemType = 'TASK' AND mode = 'TIME' AND slot = 0")
    fun observeTaskTimes(accountId: String): Flow<List<AlarmEntity>>
    @Query("SELECT * FROM alarms WHERE accountId = :accountId AND itemType = :itemType AND itemLocalId = :itemLocalId AND slot = 0")
    fun observeForItem(accountId: String, itemType: String, itemLocalId: String): Flow<AlarmEntity?>
    @Query("DELETE FROM alarms WHERE accountId = :accountId") suspend fun deleteAccount(accountId: String)
    @Query("DELETE FROM alarms WHERE accountId = :accountId AND itemType = :itemType AND itemLocalId = :itemLocalId")
    suspend fun deleteForItem(accountId: String, itemType: String, itemLocalId: String)
}

@Dao
interface OutboxDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(entry: OutboxEntity): Long
    @Query("SELECT * FROM outbox WHERE accountId = :accountId AND state = 'PENDING' AND (nextAttemptAt IS NULL OR nextAttemptAt <= :now) ORDER BY createdAt")
    suspend fun ready(accountId: String, now: Instant): List<OutboxEntity>
    @Query("SELECT * FROM outbox WHERE accountId = :accountId AND state IN ('PENDING', 'FAILED')")
    suspend fun blockingDownload(accountId: String): List<OutboxEntity>
    @Query("SELECT * FROM outbox WHERE accountId = :accountId AND itemType = :type AND itemLocalId = :localId LIMIT 1")
    suspend fun forItem(accountId: String, type: String, localId: String): OutboxEntity?
    @Query("DELETE FROM outbox WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM outbox WHERE accountId = :accountId") suspend fun deleteAccount(accountId: String)
    @Query("SELECT * FROM outbox WHERE accountId = :accountId AND state = 'FAILED'")
    fun observeFailed(accountId: String): Flow<List<OutboxEntity>>
}

@Dao
interface SyncMetaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(meta: SyncMetaEntity)
    @Query("SELECT value FROM sync_meta WHERE accountId = :accountId AND key = :key LIMIT 1")
    suspend fun value(accountId: String, key: String): String?
    @Query("SELECT `key` FROM sync_meta WHERE accountId = :accountId AND `key` LIKE :pattern")
    suspend fun keysLike(accountId: String, pattern: String): List<String>
    @Query("DELETE FROM sync_meta WHERE accountId = :accountId") suspend fun deleteAccount(accountId: String)
    @Query("DELETE FROM sync_meta WHERE accountId = :accountId AND `key` = :key")
    suspend fun delete(accountId: String, key: String)
}

/** Sprint 4: habits and the days they were done. */
@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY position, id") fun observeHabits(): Flow<List<HabitEntity>>
    @Query("SELECT * FROM habits ORDER BY position, id") suspend fun habits(): List<HabitEntity>
    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM habits") suspend fun nextPosition(): Int
    @Insert suspend fun insert(habit: HabitEntity): Long
    @Update suspend fun update(habit: HabitEntity)
    @Query("DELETE FROM habits WHERE id = :id") suspend fun delete(id: Long)

    @Query("SELECT * FROM habit_checks WHERE date BETWEEN :from AND :to")
    fun observeChecks(from: LocalDate, to: LocalDate): Flow<List<HabitCheckEntity>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun check(check: HabitCheckEntity)
    @Query("DELETE FROM habit_checks WHERE habitId = :habitId AND date = :date")
    suspend fun uncheck(habitId: Long, date: LocalDate)
}

/** Sprint 7: goals of the Metas mode and the habits attached to them. */
@Dao
interface GoalDao {
    @Query("SELECT * FROM goals ORDER BY position, id") fun observeGoals(): Flow<List<GoalEntity>>
    @Query("SELECT * FROM goal_habits") fun observeLinks(): Flow<List<GoalHabitEntity>>
    @Query("SELECT * FROM goals WHERE id = :id") suspend fun goal(id: Long): GoalEntity?
    @Query("SELECT * FROM goal_habits WHERE goalId = :goalId") suspend fun links(goalId: Long): List<GoalHabitEntity>
    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM goals") suspend fun nextPosition(): Int
    @Insert suspend fun insert(goal: GoalEntity): Long
    @Update suspend fun update(goal: GoalEntity)
    @Query("DELETE FROM goals WHERE id = :id") suspend fun delete(id: Long)
    @Upsert suspend fun link(link: GoalHabitEntity)
    @Query("DELETE FROM goal_habits WHERE goalId = :goalId AND habitId = :habitId") suspend fun unlink(goalId: Long, habitId: Long)
    @Query("DELETE FROM goal_habits WHERE goalId = :goalId") suspend fun unlinkAll(goalId: Long)

    /** Saves a goal and its habits together: a new goal gets an id, an existing one has its habits replaced. */
    @Transaction
    suspend fun save(goal: GoalEntity, links: List<GoalHabitEntity>): Long {
        val id = if (goal.id == 0L) insert(goal.copy(position = nextPosition())) else goal.id.also { update(goal) }
        unlinkAll(id)
        links.forEach { link(it.copy(goalId = id)) }
        return id
    }
}

/** Sprint 8: the XP ledger. */
@Dao
interface XpDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertAll(entries: List<XpLedgerEntity>)
    @Query("SELECT COALESCE(SUM(amount), 0) FROM xp_ledger WHERE ownerId = :owner") fun observeTotal(owner: String): Flow<Int>
    @Query("SELECT * FROM xp_ledger WHERE ownerId = :owner AND date >= :from ORDER BY date DESC")
    fun observeSince(owner: String, from: LocalDate): Flow<List<XpLedgerEntity>>
    @Query("SELECT * FROM xp_ledger WHERE ownerId = :owner AND source = :source")
    suspend fun bySource(owner: String, source: String): List<XpLedgerEntity>
    @Query("SELECT refId FROM xp_ledger WHERE ownerId = :owner AND source = :source")
    fun observeRefIds(owner: String, source: String): Flow<List<Long>>

    /** Sprint 8 (part 3): completed tasks of the given accounts, with what each one is worth. */
    @Query(
        "SELECT x.id AS refId, x.value AS value, t.completedAt AS completedAt FROM tasks t " +
            "JOIN task_xp x ON x.taskLocalId = t.localId " +
            "WHERE t.status = 'completed' AND t.completedAt IS NOT NULL AND t.deleted = 0 AND t.accountId IN (:accounts)",
    )
    fun observeCompletedTasks(accounts: List<String>): Flow<List<CompletedTaskXp>>

    /** Value of every task seen on this phone (task localId to 5 or 10), for the badge on the card. */
    @Query("SELECT * FROM task_xp") fun observeTaskValues(): Flow<List<TaskXpEntity>>
}

/** Sprint 10: events marked as "Dia importante" (local only). */
@Dao
interface ImportantDao {
    @Query("SELECT eventLocalId FROM important_events WHERE accountId = :accountId")
    fun observe(accountId: String): Flow<List<String>>
    @Query("SELECT COUNT(*) > 0 FROM important_events WHERE accountId = :accountId AND eventLocalId = :eventLocalId")
    suspend fun isImportant(accountId: String, eventLocalId: String): Boolean
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun mark(entity: ImportantEventEntity)
    @Query("DELETE FROM important_events WHERE accountId = :accountId AND eventLocalId = :eventLocalId")
    suspend fun unmark(accountId: String, eventLocalId: String)
    @Query("DELETE FROM important_events WHERE accountId = :accountId") suspend fun deleteAccount(accountId: String)
}

/** Sprint 12: the daily roulette (one choice per account and day). */
@Dao
interface DailySpinDao {
    @Query("SELECT * FROM daily_spin WHERE ownerId = :owner ORDER BY date")
    fun observe(owner: String): Flow<List<DailySpinEntity>>
    @Query("SELECT * FROM daily_spin WHERE ownerId = :owner ORDER BY date") suspend fun all(owner: String): List<DailySpinEntity>
    /** IGNORE: a second choice for the same day is never written (the first one wins). */
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun choose(spin: DailySpinEntity): Long
    @Query("UPDATE daily_spin SET seen = 1 WHERE ownerId = :owner AND date = :date")
    suspend fun markSeen(owner: String, date: LocalDate)
}

