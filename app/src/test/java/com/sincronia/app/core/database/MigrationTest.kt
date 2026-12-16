package com.sincronia.app.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val dbName = "migration-test.db"
    private var room: AppDatabase? = null

    @Before fun createVersion1() {
        context.deleteDatabase(dbName)
        val schema = Json.parseToJsonElement(
            File("schemas/com.sincronia.app.core.database.AppDatabase/1.json").readText(),
        ).jsonObject.getValue("database").jsonObject
        val db = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(dbName).apply { parentFile?.mkdirs() }, null)
        for (entity in schema.getValue("entities").jsonArray.map { it.jsonObject }) {
            val table = entity.getValue("tableName").jsonPrimitive.content
            db.execSQL(entity.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
            entity["indices"]?.jsonArray?.forEach {
                db.execSQL(it.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
            }
        }
        schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
        db.execSQL(
            "INSERT INTO events (localId, accountId, googleId, calendarId, title, allDay, startAt, endAt, status, " +
                "eventType, organizerSelf, guestsCanModify, reminderUseDefault, reminderMinutes, updatedAt, deleted, " +
                "syncState) VALUES " +
                "('whole', 'demo', 'whole', 'primary', 'Whole second', 0, '2026-09-29T12:00:00Z', " +
                "'2026-09-29T13:00:00Z', 'confirmed', 'default', 1, 0, 1, '[5,10]', '2026-09-29T11:00:00.123456Z', 0, " +
                "'SYNCED'), " +
                "('fraction', 'demo', 'fraction', 'primary', 'With fraction', 0, '2026-09-29T12:00:00.500Z', " +
                "'2026-09-29T13:00:00Z', 'confirmed', 'default', 1, 0, 1, '[]', '2026-09-29T11:00:00Z', 0, 'SYNCED'), " +
                "('all-day', 'demo', 'all-day', 'primary', 'All day', 1, NULL, NULL, 'confirmed', 'default', 1, 0, 1, " +
                "'[]', '2026-09-29T11:00:00Z', 0, 'SYNCED')",
        )
        db.execSQL("UPDATE events SET startDate = '2026-09-29', endDate = '2026-09-30' WHERE localId = 'all-day'")
        db.execSQL(
            "INSERT INTO tasks (localId, accountId, googleId, taskListId, title, dueDate, status, completedAt, hidden, " +
                "updatedAt, deleted, syncState) VALUES ('done', 'demo', 'done', 'personal', 'Done', '2026-09-29', " +
                "'completed', '2026-09-29T15:30:00.250Z', 0, '2026-09-29T15:30:01Z', 0, 'SYNCED')",
        )
        db.execSQL(
            "INSERT INTO task_lists (accountId, googleId, title, isDefault, remoteUpdated) VALUES " +
                "('demo', 'personal', 'Pessoal', 1, '2026-09-01T08:00:00Z')",
        )
        db.execSQL(
            "INSERT INTO alarms (accountId, itemType, itemLocalId, mode, triggerAt, scheduled, vibrate) VALUES " +
                "('demo', 'EVENT', 'whole', 'AUTO', '2026-09-29T11:50:00Z', 1, 1)",
        )
        db.execSQL(
            "INSERT INTO outbox (accountId, itemType, itemLocalId, operation, changedFields, state, attempts, " +
                "createdAt) VALUES ('demo', 'EVENT', 'whole', 'UPDATE', '[\"title\"]', 'PENDING', 0, " +
                "'2026-09-29T11:00:00Z')",
        )
        db.execSQL("INSERT INTO sync_meta (`key`, accountId, value) VALUES ('demo:k', 'demo', 'v')")
        db.version = 1
        db.close()
    }

    @After fun tearDown() {
        room?.close()
        context.deleteDatabase(dbName)
    }

    // Room validates the migrated schema against the current version when it opens the file.
    @Test fun `migrations 1 to 9 turn ISO text into epoch milliseconds, add alarm slots, habits, goals, XP, important events and the daily roulette and keep the data`() = runBlocking {
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
            .addCallback(TaskXpCallback).allowMainThreadQueries().build().also { room = it }

        val whole = db.eventDao().byGoogleId("demo", "whole")!!
        assertEquals(Instant.parse("2026-09-29T12:00:00Z"), whole.startAt)
        // v8: the important events table exists and starts empty.
        assertEquals(emptyList<String>(), db.importantDao().observe("demo").first())
        db.importantDao().mark(ImportantEventEntity("demo", whole.localId))
        assertEquals(true, db.importantDao().isImportant("demo", whole.localId))
        assertEquals(Instant.parse("2026-09-29T13:00:00Z"), whole.endAt)
        assertEquals(Instant.parse("2026-09-29T11:00:00.123Z"), whole.updatedAt)
        assertEquals(listOf(5, 10), whole.reminderMinutes)
        assertEquals(Instant.parse("2026-09-29T12:00:00.500Z"), db.eventDao().byGoogleId("demo", "fraction")!!.startAt)
        val allDay = db.eventDao().byGoogleId("demo", "all-day")!!
        assertNull(allDay.startAt)
        assertEquals(LocalDate.of(2026, 9, 29), allDay.startDate)

        val task = db.taskDao().byGoogleId("demo", "done")!!
        assertEquals(Instant.parse("2026-09-29T15:30:00.250Z"), task.completedAt)
        assertEquals(LocalDate.of(2026, 9, 29), task.dueDate)
        assertEquals(Instant.parse("2026-09-01T08:00:00Z"), db.taskListDao().all("demo").single().remoteUpdated)
        val alarm = db.alarmDao().forItem("demo", "EVENT", "whole")!!
        assertEquals(Instant.parse("2026-09-29T11:50:00Z"), alarm.triggerAt)
        // v3: the old row is slot 0 with the same id, and the same event can now hold a second alarm.
        assertEquals(0, alarm.slot)
        db.alarmDao().upsert(alarm.copy(id = 0, slot = 1))
        assertEquals(listOf(0, 1), db.alarmDao().all("demo").map { it.slot }.sorted())
        assertEquals(alarm.id, db.alarmDao().forItem("demo", "EVENT", "whole")!!.id)
        val entry = db.outboxDao().forItem("demo", "EVENT", "whole")!!
        assertEquals(Instant.parse("2026-09-29T11:00:00Z"), entry.createdAt)
        assertEquals(listOf("title"), entry.changedFields)
        assertEquals("v", db.syncMetaDao().value("demo", "demo:k"))
        // v4: the habit tables start empty and work, including the cascade from habit to its days.
        val habitId = db.habitDao().insert(HabitEntity(name = "Ler", createdOn = LocalDate.of(2026, 12, 1), position = 0))
        db.habitDao().check(HabitCheckEntity(habitId, LocalDate.of(2026, 12, 2)))
        assertEquals(1, db.habitDao().observeChecks(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)).first().size)
        db.habitDao().delete(habitId)
        assertEquals(0, db.habitDao().observeChecks(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)).first().size)
        // v5 (Sprints 6 and 7): goals with habits attached, each with its own target. Deleting a habit takes it
        // out of the goal; deleting the goal takes its attachments; the habits and their days stay.
        val train = db.habitDao().insert(HabitEntity(name = "Treinar", createdOn = LocalDate.of(2026, 12, 1), position = 0))
        val read = db.habitDao().insert(HabitEntity(name = "Ler", createdOn = LocalDate.of(2026, 12, 1), position = 1))
        db.habitDao().check(HabitCheckEntity(train, LocalDate.of(2026, 12, 3)))
        val goalId = db.goalDao().save(
            GoalEntity(title = "Saúde", period = "MONTHLY", startDate = LocalDate.of(2026, 12, 1), position = 0),
            listOf(GoalHabitEntity(0, train, 12), GoalHabitEntity(0, read, 10)),
        )
        assertEquals(listOf(12, 10), db.goalDao().links(goalId).sortedBy { it.habitId }.map { it.targetCount })
        db.habitDao().delete(read)
        assertEquals(listOf(train), db.goalDao().links(goalId).map { it.habitId })
        db.goalDao().delete(goalId)
        assertEquals(0, db.goalDao().observeLinks().first().size)
        assertEquals(1, db.habitDao().habits().size)
        assertEquals(1, db.habitDao().observeChecks(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)).first().size)
        // v6 (Sprint 8): the XP ledger; the same thing is never paid twice.
        // Each account has its own XP (decision of 12/12): another account on the phone does not see it.
        val pay = XpLedgerEntity(ownerId = "sub-1", date = LocalDate.of(2026, 12, 3), source = "HABIT", refId = train, amount = 10)
        db.xpDao().insertAll(listOf(pay, pay.copy(), pay.copy(source = "STREAK", refId = 0, amount = 5), pay.copy(ownerId = "sub-2")))
        assertEquals(15, db.xpDao().observeTotal("sub-1").first())
        assertEquals(10, db.xpDao().observeTotal("sub-2").first())
        // v7 (Sprint 8, part 3): every task is worth 5 or 10 XP, drawn once. The task already on the phone got
        // its draw in the migration; a new one (created or synced) gets it from the trigger; a rewrite keeps it.
        val values = db.xpDao().observeTaskValues().first().associate { it.taskLocalId to it.value }
        assert(values.getValue("done") in setOf(5, 10))
        val done = db.xpDao().observeCompletedTasks(listOf("demo")).first()
        assertEquals(listOf(Instant.parse("2026-09-29T15:30:00.250Z")), done.map { it.completedAt })
        assertEquals(0, db.xpDao().observeCompletedTasks(listOf("other")).first().size)
        val fresh = (1..40).map { TaskEntity(localId = "t$it", accountId = "demo", googleId = null, taskListId = "personal", title = "T$it") }
        db.taskDao().upsert(fresh)
        val drawn = db.xpDao().observeTaskValues().first().associate { it.taskLocalId to it.value }
        assertEquals(setOf(5, 10), fresh.map { drawn.getValue(it.localId) }.toSet())
        db.taskDao().upsert(listOf(fresh[0].copy(title = "Renamed", status = "completed", completedAt = Instant.now())))
        assertEquals(drawn.getValue("t1"), db.xpDao().observeTaskValues().first().single { it.taskLocalId == "t1" }.value)
        assertEquals(2, db.xpDao().observeCompletedTasks(listOf("demo")).first().size)
        // v9 (Sprint 12): one roulette choice per account and day; the first one wins and "seen" is set later.
        val day = LocalDate.of(2026, 12, 15)
        db.dailySpinDao().choose(DailySpinEntity("sub-1", day, "SPIN", 200, seen = false))
        db.dailySpinDao().choose(DailySpinEntity("sub-1", day, "DECLINE", null, seen = true))
        db.dailySpinDao().choose(DailySpinEntity("sub-2", day, "DECLINE", null, seen = true))
        db.dailySpinDao().markSeen("sub-1", day)
        assertEquals(listOf(DailySpinEntity("sub-1", day, "SPIN", 200, seen = true)), db.dailySpinDao().observe("sub-1").first())
        // A full disconnect wipes the goals with everything else.
        db.goalDao().save(GoalEntity(title = "Ler", period = "OPEN", startDate = LocalDate.of(2026, 12, 1), position = 0),
            listOf(GoalHabitEntity(0, train, 5)))
        db.clearAllTables()
        assertEquals(0, db.goalDao().observeGoals().first().size)
        assertEquals(0, db.xpDao().observeTotal("sub-1").first())

        db.openHelper.readableDatabase.query(
            "SELECT count(*) FROM events WHERE typeof(startAt) = 'text' OR typeof(updatedAt) = 'text'",
        ).use { cursor ->
            cursor.moveToFirst()
            assertEquals(0, cursor.getInt(0))
        }
    }

    // The v1 limitation: as text, "12:00:00.500Z" sorted before "12:00:00Z".
    @Test fun `instants in the same second are ordered by time after the migration`() = runBlocking {
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
            .addCallback(TaskXpCallback).allowMainThreadQueries().build().also { room = it }
        val day = LocalDate.of(2026, 9, 29)
        val ordered = db.eventDao().observeDay(
            "demo", day, Instant.parse("2026-09-29T00:00:00Z"), Instant.parse("2026-09-30T00:00:00Z"),
        ).first().filter { !it.allDay }.map { it.localId }
        assertEquals(listOf("whole", "fraction"), ordered)
    }
}
