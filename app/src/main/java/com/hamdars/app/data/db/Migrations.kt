package com.hamdars.app.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Schema v1 → v2 (§17.2): adds the Chelleh growth-habit tables.
 * NON-DESTRUCTIVE: all existing v1 tables are untouched.
 * SQL must mirror the @Entity definitions exactly (Room validates).
 */
/** Schema v3 → v4: AI-phase tables (AI execution doc §9). Non-destructive. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `ai_settings` (" +
                "`id` INTEGER PRIMARY KEY CHECK(id = 1), " +
                "`mode` TEXT NOT NULL DEFAULT 'NONE', " +
                "`consentVersion` INTEGER NOT NULL DEFAULT 0, " +
                "`consentAt` INTEGER NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `ai_remote_config` (" +
                "`id` INTEGER PRIMARY KEY CHECK(id = 1), " +
                "`baseUrl` TEXT NOT NULL DEFAULT '', " +
                "`model` TEXT NOT NULL DEFAULT '', " +
                "`timeoutSeconds` INTEGER NOT NULL DEFAULT 60, " +
                "`maxTokens` INTEGER NOT NULL DEFAULT 512, " +
                "`temperature` REAL NOT NULL DEFAULT 0.2, " +
                "`retryMax` INTEGER NOT NULL DEFAULT 2, " +
                "`sendCourseNames` INTEGER NOT NULL DEFAULT 1)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `ai_local_model` (" +
                "`id` INTEGER PRIMARY KEY CHECK(id = 1), " +
                "`displayName` TEXT NOT NULL DEFAULT '', " +
                "`fileName` TEXT NOT NULL DEFAULT '', " +
                "`expectedSha256` TEXT NOT NULL DEFAULT '', " +
                "`sizeBytes` INTEGER NOT NULL DEFAULT 0, " +
                "`status` TEXT NOT NULL DEFAULT 'NOT_INSTALLED', " +
                "`sourceUrl` TEXT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `ai_history` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`capability` TEXT NOT NULL, " +
                "`providerMode` TEXT NOT NULL, " +
                "`promptDigest` TEXT NOT NULL, " +
                "`success` INTEGER NOT NULL, " +
                "`errorKind` TEXT NULL, " +
                "`elapsedMs` INTEGER NOT NULL, " +
                "`createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `ai_suggestions` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`capability` TEXT NOT NULL, " +
                "`payloadJson` TEXT NOT NULL, " +
                "`status` TEXT NOT NULL DEFAULT 'PENDING', " +
                "`targetEntity` TEXT NULL, " +
                "`targetId` INTEGER NULL, " +
                "`createdAt` INTEGER NOT NULL, " +
                "`decidedAt` INTEGER NULL)"
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // §17.4g — add Chelleh settings columns to the single settings row.
        db.execSQL(
            "ALTER TABLE `settings` ADD COLUMN `chellehGraceEnabled` INTEGER NOT NULL DEFAULT 1"
        )
        db.execSQL(
            "ALTER TABLE `settings` ADD COLUMN `chellehNudgeTime` INTEGER NOT NULL DEFAULT 1260"
        )
    }
}
    val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `growth_habits` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`emoji` TEXT NOT NULL, " +
                "`metric` TEXT NOT NULL, " +
                "`unit` TEXT, " +
                "`finalValue` REAL NOT NULL, " +
                "`startDate` TEXT NOT NULL, " +
                "`status` TEXT NOT NULL, " +
                "`createdAt` TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `chellehs` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`habitId` INTEGER NOT NULL, " +
                "`attempt` INTEGER NOT NULL, " +
                "`number` INTEGER NOT NULL, " +
                "`smallValue` REAL NOT NULL, " +
                "`specialValue` REAL NOT NULL, " +
                "`emergencyValue` REAL NOT NULL, " +
                "`startDate` TEXT NOT NULL, " +
                "`endDate` TEXT, " +
                "`status` TEXT NOT NULL, " +
                "FOREIGN KEY(`habitId`) REFERENCES `growth_habits`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_chellehs_habitId` ON `chellehs` (`habitId`)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `daily_bites` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`habitId` INTEGER NOT NULL, " +
                "`chellehId` INTEGER NOT NULL, " +
                "`date` TEXT NOT NULL, " +
                "`bite` TEXT NOT NULL, " +
                "`recordedAt` TEXT NOT NULL, " +
                "FOREIGN KEY(`habitId`) REFERENCES `growth_habits`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`chellehId`) REFERENCES `chellehs`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_bites_habitId` ON `daily_bites` (`habitId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_bites_chellehId` ON `daily_bites` (`chellehId`)")
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_daily_bites_habitId_date` " +
                "ON `daily_bites` (`habitId`, `date`)"
        )
    }
}
