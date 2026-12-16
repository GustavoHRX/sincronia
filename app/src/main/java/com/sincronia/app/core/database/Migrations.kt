package com.sincronia.app.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.time.Instant

private class InstantTable(
    val name: String,
    val createSql: String,
    val indices: List<String>,
    val instantColumns: List<String>,
)

private val instantTables = listOf(
    InstantTable(
        name = "events",
        createSql = "CREATE TABLE IF NOT EXISTS `events_new` (`localId` TEXT NOT NULL, `accountId` TEXT NOT NULL, " +
            "`googleId` TEXT, `calendarId` TEXT NOT NULL, `title` TEXT NOT NULL, `description` TEXT, `location` TEXT, " +
            "`allDay` INTEGER NOT NULL, `startAt` INTEGER, `endAt` INTEGER, `startDate` TEXT, `endDate` TEXT, " +
            "`timeZone` TEXT, `status` TEXT NOT NULL, `eventType` TEXT NOT NULL, `recurringEventId` TEXT, " +
            "`originalStartTime` TEXT, `organizerSelf` INTEGER NOT NULL, `guestsCanModify` INTEGER NOT NULL, " +
            "`selfResponseStatus` TEXT, `reminderUseDefault` INTEGER NOT NULL, `reminderMinutes` TEXT NOT NULL, " +
            "`colorId` TEXT, `htmlLink` TEXT, `etag` TEXT, `remoteUpdated` INTEGER, `updatedAt` INTEGER NOT NULL, " +
            "`deleted` INTEGER NOT NULL, `syncState` TEXT NOT NULL, PRIMARY KEY(`accountId`, `localId`))",
        indices = listOf(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_events_accountId_googleId` ON `events` (`accountId`, `googleId`)",
            "CREATE INDEX IF NOT EXISTS `index_events_accountId_startAt` ON `events` (`accountId`, `startAt`)",
            "CREATE INDEX IF NOT EXISTS `index_events_accountId_startDate` ON `events` (`accountId`, `startDate`)",
        ),
        instantColumns = listOf("startAt", "endAt", "remoteUpdated", "updatedAt"),
    ),
    InstantTable(
        name = "tasks",
        createSql = "CREATE TABLE IF NOT EXISTS `tasks_new` (`localId` TEXT NOT NULL, `accountId` TEXT NOT NULL, " +
            "`googleId` TEXT, `taskListId` TEXT NOT NULL, `remoteTaskListId` TEXT, `title` TEXT NOT NULL, `notes` TEXT, " +
            "`dueDate` TEXT, `status` TEXT NOT NULL, `completedAt` INTEGER, `parentId` TEXT, `position` TEXT, " +
            "`hidden` INTEGER NOT NULL, `webViewLink` TEXT, `etag` TEXT, `remoteUpdated` INTEGER, " +
            "`updatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, `syncState` TEXT NOT NULL, " +
            "PRIMARY KEY(`accountId`, `localId`))",
        indices = listOf(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_tasks_accountId_googleId` ON `tasks` (`accountId`, `googleId`)",
            "CREATE INDEX IF NOT EXISTS `index_tasks_accountId_taskListId_dueDate` ON `tasks` " +
                "(`accountId`, `taskListId`, `dueDate`)",
            "CREATE INDEX IF NOT EXISTS `index_tasks_accountId_parentId` ON `tasks` (`accountId`, `parentId`)",
        ),
        instantColumns = listOf("completedAt", "remoteUpdated", "updatedAt"),
    ),
    InstantTable(
        name = "task_lists",
        createSql = "CREATE TABLE IF NOT EXISTS `task_lists_new` (`accountId` TEXT NOT NULL, `googleId` TEXT NOT NULL, " +
            "`title` TEXT NOT NULL, `isDefault` INTEGER NOT NULL, `etag` TEXT, `remoteUpdated` INTEGER, " +
            "PRIMARY KEY(`accountId`, `googleId`))",
        indices = emptyList(),
        instantColumns = listOf("remoteUpdated"),
    ),
    InstantTable(
        name = "alarms",
        createSql = "CREATE TABLE IF NOT EXISTS `alarms_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`accountId` TEXT NOT NULL, `itemType` TEXT NOT NULL, `itemLocalId` TEXT NOT NULL, `mode` TEXT NOT NULL, " +
            "`offsetMinutes` INTEGER, `localTime` TEXT, `triggerAt` INTEGER, `scheduled` INTEGER NOT NULL, " +
            "`snoozedUntil` INTEGER, `dismissedTriggerAt` INTEGER, `soundUri` TEXT, `vibrate` INTEGER NOT NULL)",
        indices = listOf(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_alarms_accountId_itemType_itemLocalId` ON `alarms` " +
                "(`accountId`, `itemType`, `itemLocalId`)",
            "CREATE INDEX IF NOT EXISTS `index_alarms_triggerAt` ON `alarms` (`triggerAt`)",
        ),
        instantColumns = listOf("triggerAt", "snoozedUntil", "dismissedTriggerAt"),
    ),
    InstantTable(
        name = "outbox",
        createSql = "CREATE TABLE IF NOT EXISTS `outbox_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`accountId` TEXT NOT NULL, `itemType` TEXT NOT NULL, `itemLocalId` TEXT NOT NULL, " +
            "`operation` TEXT NOT NULL, `changedFields` TEXT NOT NULL, `state` TEXT NOT NULL, " +
            "`attempts` INTEGER NOT NULL, `nextAttemptAt` INTEGER, `lastError` TEXT, `createdAt` INTEGER NOT NULL)",
        indices = listOf(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_outbox_accountId_itemType_itemLocalId` ON `outbox` " +
                "(`accountId`, `itemType`, `itemLocalId`)",
        ),
        instantColumns = listOf("nextAttemptAt", "createdAt"),
    ),
)

/**
 * v1 stored every Instant as ISO-8601 text; v2 stores epoch milliseconds. SQLite cannot change a
 * column type in place, so each table is rebuilt. The copy keeps the ISO text (an INTEGER column
 * leaves non-numeric text untouched) and each distinct value is then parsed here, which is exact
 * for any fraction length that Instant.toString() produced.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        for (table in instantTables) {
            val name = table.name
            db.execSQL(table.createSql)
            db.execSQL("INSERT INTO `${name}_new` SELECT * FROM `$name`")
            db.execSQL("DROP TABLE `$name`")
            db.execSQL("ALTER TABLE `${name}_new` RENAME TO `$name`")
            for (column in table.instantColumns) {
                val texts = mutableListOf<String>()
                db.query("SELECT DISTINCT `$column` FROM `$name` WHERE typeof(`$column`) = 'text'").use { cursor ->
                    while (cursor.moveToNext()) texts += cursor.getString(0)
                }
                for (text in texts) {
                    db.execSQL(
                        "UPDATE `$name` SET `$column` = ? WHERE `$column` = ?",
                        arrayOf<Any>(Instant.parse(text).toEpochMilli(), text),
                    )
                }
            }
            table.indices.forEach(db::execSQL)
        }
    }
}

/**
 * v3: several alarms per event (one per Google reminder, up to 5). The unique index moves from the
 * item to (item, slot); existing rows become slot 0 and keep their id, which is the PendingIntent
 * request code of an alarm already registered in AlarmManager.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `alarms` ADD COLUMN `slot` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("DROP INDEX IF EXISTS `index_alarms_accountId_itemType_itemLocalId`")
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_alarms_accountId_itemType_itemLocalId_slot` ON `alarms` " +
                "(`accountId`, `itemType`, `itemLocalId`, `slot`)",
        )
    }
}

/** v4 (Sprint 4): habits and the days they were done, only on this phone. Nothing existing changes. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `habits` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`createdOn` TEXT NOT NULL, `position` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `habit_checks` (`habitId` INTEGER NOT NULL, `date` TEXT NOT NULL, " +
                "PRIMARY KEY(`habitId`, `date`), FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_habit_checks_date` ON `habit_checks` (`date`)")
    }
}

/**
 * v5 (Sprints 6 and 7, together): the goals of the Metas mode and the habits attached to them.
 * Sprint 6 had a `habit_goals` table at v5, but it only ever ran on the emulator; it was merged into
 * Sprint 7 before reaching a phone, so v5 is rewritten here (path A of the Sprint 7 plan).
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `goals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, " +
                "`period` TEXT NOT NULL, `startDate` TEXT NOT NULL, `archived` INTEGER NOT NULL, `position` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `goal_habits` (`goalId` INTEGER NOT NULL, `habitId` INTEGER NOT NULL, " +
                "`targetCount` INTEGER NOT NULL, PRIMARY KEY(`goalId`, `habitId`), " +
                "FOREIGN KEY(`goalId`) REFERENCES `goals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_habits_habitId` ON `goal_habits` (`habitId`)")
    }
}

/** v6 (Sprint 8): the XP ledger, per account. Nothing existing changes; old habit days stay as legacy (no XP). */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `xp_ledger` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ownerId` TEXT NOT NULL, `date` TEXT NOT NULL, " +
                "`source` TEXT NOT NULL, `refId` INTEGER NOT NULL, `amount` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_xp_ledger_ownerId_date_source_refId` ON `xp_ledger` (`ownerId`, `date`, `source`, `refId`)",
        )
    }
}

/** Sprint 8 (part 3): 5 or 10, half the chance each, in SQL so the trigger and the backfill draw alike. */
private const val DRAW_TASK_XP = "CASE WHEN (random() & 1) = 0 THEN 5 ELSE 10 END"

/**
 * Sprint 8 (part 3): draws the XP of a task the first time it lands in `tasks` (created in the app or
 * downloaded from Google); a task rewritten later keeps its value. Not "INSERT OR IGNORE": the DAO writes
 * tasks with INSERT OR REPLACE, and SQLite hands the outer statement's conflict rule to the trigger body,
 * which would draw again on every sync. Created on every open (idempotent) and in [MIGRATION_6_7].
 */
const val TASK_XP_TRIGGER =
    "CREATE TRIGGER IF NOT EXISTS `task_xp_on_insert` AFTER INSERT ON `tasks` " +
        "WHEN NOT EXISTS (SELECT 1 FROM `task_xp` WHERE `taskLocalId` = NEW.`localId`) BEGIN " +
        "INSERT INTO `task_xp` (`taskLocalId`, `value`) VALUES (NEW.`localId`, $DRAW_TASK_XP); END"

/** Sprint 8 (part 3): table of what each task is worth; the tasks already on the phone get their draw now. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `task_xp` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`taskLocalId` TEXT NOT NULL, `value` INTEGER NOT NULL)",
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_task_xp_taskLocalId` ON `task_xp` (`taskLocalId`)")
        db.execSQL("INSERT OR IGNORE INTO `task_xp` (`taskLocalId`, `value`) SELECT `localId`, $DRAW_TASK_XP FROM `tasks`")
        db.execSQL(TASK_XP_TRIGGER)
    }
}

/** Sprint 10: events marked as "Dia importante" (local only); nothing else changes. */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `important_events` (`accountId` TEXT NOT NULL, `eventLocalId` TEXT NOT NULL, " +
                "PRIMARY KEY(`accountId`, `eventLocalId`))",
        )
    }
}

/** Sprint 12: the daily roulette (one choice per account and day); nothing else changes. */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `daily_spin` (`ownerId` TEXT NOT NULL, `date` TEXT NOT NULL, `choice` TEXT NOT NULL, " +
                "`prize` INTEGER, `seen` INTEGER NOT NULL, PRIMARY KEY(`ownerId`, `date`))",
        )
    }
}

/** Sprint 8 (part 3): makes sure the trigger exists however the database was created. */
object TaskXpCallback : androidx.room.RoomDatabase.Callback() {
    override fun onOpen(db: SupportSQLiteDatabase) {
        db.execSQL(TASK_XP_TRIGGER)
    }
}
