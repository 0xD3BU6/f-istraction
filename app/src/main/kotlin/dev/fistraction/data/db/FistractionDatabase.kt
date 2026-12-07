package dev.fistraction.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AppRuleEntity::class, SessionEntity::class, AttemptEntity::class,
        CoverageEntity::class, AttemptEventEntity::class, QuestClaimEntity::class,
        AchievementUnlockEntity::class, ScheduleEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class FistractionDatabase : RoomDatabase() {
    abstract fun appRuleDao(): AppRuleDao
    abstract fun sessionDao(): SessionDao
    abstract fun attemptDao(): AttemptDao
    abstract fun coverageDao(): CoverageDao
    abstract fun attemptEventDao(): AttemptEventDao
    abstract fun progressDao(): ProgressDao
    abstract fun scheduleDao(): ScheduleDao

    companion object {
        /** v2 adds countdown sessions. Must match app/schemas/.../2.json exactly. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sessions` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`packages` TEXT NOT NULL, " +
                        "`startedAtEpochMillis` INTEGER NOT NULL, " +
                        "`endsAtEpochMillis` INTEGER NOT NULL)",
                )
            }
        }

        /** v3 adds per-session attempt counters. Must match app/schemas/.../3.json exactly. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `attempts` (" +
                        "`sessionId` INTEGER NOT NULL, " +
                        "`packageName` TEXT NOT NULL, " +
                        "`count` INTEGER NOT NULL, " +
                        "`lastAttemptAtEpochMillis` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`sessionId`, `packageName`))",
                )
            }
        }

        /**
         * v4 keeps session history and adds session modes, schedules, blocker coverage, an
         * attempt log, quest claims and achievements. Statements copied from app/schemas/.../4.json.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                V4_STATEMENTS.forEach(db::execSQL)
            }
        }

        private val V4_STATEMENTS = listOf<String>(
            "ALTER TABLE `sessions` ADD COLUMN `mode` TEXT",
            "ALTER TABLE `sessions` ADD COLUMN `scheduleId` INTEGER",
            "ALTER TABLE `sessions` ADD COLUMN `occurrenceKey` TEXT",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_sessions_scheduleId_occurrenceKey` ON `sessions` (`scheduleId`, `occurrenceKey`)",
            "CREATE TABLE IF NOT EXISTS `coverage` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `startEpochMillis` INTEGER NOT NULL, `endEpochMillis` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `attempt_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sessionId` INTEGER NOT NULL, `packageName` TEXT NOT NULL, `atEpochMillis` INTEGER NOT NULL)",
            "CREATE INDEX IF NOT EXISTS `index_attempt_events_sessionId` ON `attempt_events` (`sessionId`)",
            "CREATE TABLE IF NOT EXISTS `quest_claims` (`questId` TEXT NOT NULL, `periodKey` TEXT NOT NULL, `xp` INTEGER NOT NULL, `claimedAtEpochMillis` INTEGER NOT NULL, PRIMARY KEY(`questId`, `periodKey`))",
            "CREATE TABLE IF NOT EXISTS `achievement_unlocks` (`id` TEXT NOT NULL, `unlockedAtEpochMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `schedules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `packages` TEXT NOT NULL, `startMinuteOfDay` INTEGER NOT NULL, `durationMinutes` INTEGER NOT NULL, `daysMask` INTEGER NOT NULL, `mode` TEXT NOT NULL, `enabled` INTEGER NOT NULL)",
        )

        fun build(context: Context): FistractionDatabase =
            Room.databaseBuilder(context, FistractionDatabase::class.java, "fistraction.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()
    }
}
