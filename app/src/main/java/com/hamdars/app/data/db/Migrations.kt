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
        // NOTE: Room validates migrated tables against @Entity TableInfo exactly
        // (column nullability, PK position, default values). Single-row tables use
        // plain `id` PK like the CREATE TABLE Room generates — NO CHECK() clause
        // and NO DEFAULTs (Room's TableInfo ignores model-level defaults;
        // a wrong DEFAULT text crashes launch with "Migration didn't properly
        // handle", found on-device 2026-09-17).
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `ai_settings` (" +
                "`id` INTEGER NOT NULL, " +
                "`mode` TEXT NOT NULL, " +
                "`consentVersion` INTEGER NOT NULL, " +
                "`consentAt` INTEGER, " +
                "PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `ai_remote_config` (" +
                "`id` INTEGER NOT NULL, " +
                "`baseUrl` TEXT NOT NULL, " +
                "`model` TEXT NOT NULL, " +
                "`timeoutSeconds` INTEGER NOT NULL, " +
                "`maxTokens` INTEGER NOT NULL, " +
                "`temperature` REAL NOT NULL, " +
                "`retryMax` INTEGER NOT NULL, " +
                "`sendCourseNames` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `ai_local_model` (" +
                "`id` INTEGER NOT NULL, " +
                "`displayName` TEXT NOT NULL, " +
                "`fileName` TEXT NOT NULL, " +
                "`expectedSha256` TEXT NOT NULL, " +
                "`sizeBytes` INTEGER NOT NULL, " +
                "`status` TEXT NOT NULL, " +
                "`sourceUrl` TEXT, " +
                "PRIMARY KEY(`id`))",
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
                "`status` TEXT NOT NULL, " +
                "`targetEntity` TEXT, " +
                "`targetId` INTEGER, " +
                "`createdAt` INTEGER NOT NULL, " +
                "`decidedAt` INTEGER)",
        )
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {    override fun migrate(db: SupportSQLiteDatabase) {
        // Study-plan attributes on courses: importance/difficulty 1..5 (default 3),
        // volume in pages (0 = unknown). Plain columns with DEFAULTs so Room's
        // TableInfo validation passes (see the v3→v4 lesson above).
        db.execSQL(
            "ALTER TABLE `courses` ADD COLUMN `importance` INTEGER NOT NULL DEFAULT 3"
        )
        db.execSQL(
            "ALTER TABLE `courses` ADD COLUMN `difficulty` INTEGER NOT NULL DEFAULT 3"
        )
        db.execSQL(
            "ALTER TABLE `courses` ADD COLUMN `volumePages` INTEGER NOT NULL DEFAULT 0"
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {    override fun migrate(db: SupportSQLiteDatabase) {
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

/**
 * Schema v5 → v6: vocab module tables + nightly reminder time.
 * SQL matches the generated 6.json exactly (Room TableInfo validation,
 * REBUILD.md gotchas, "Migration SQL"). New tables carry NO DEFAULT clauses — Room generates
 * none for Kotlin-only defaults (same as the ai_* tables in 3→4). The
 * settings ALTER needs a DEFAULT for existing rows (2→3 precedent, proven
 * green under validate=true).
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `vocab_decks` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`courseId` INTEGER, " +
                "`habitId` INTEGER, " +
                "`dailyNewLimit` INTEGER NOT NULL, " +
                "`dailyReviewLimit` INTEGER NOT NULL, " +
                "`createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `vocab_cards` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`deckId` INTEGER NOT NULL, " +
                "`front` TEXT NOT NULL, " +
                "`back` TEXT NOT NULL, " +
                "`example` TEXT, " +
                "`ease` REAL NOT NULL, " +
                "`intervalDays` INTEGER NOT NULL, " +
                "`reps` INTEGER NOT NULL, " +
                "`lapses` INTEGER NOT NULL, " +
                "`dueEpochDay` INTEGER, " +
                "`lastReviewedAt` INTEGER, " +
                "`suspended` INTEGER NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`deckId`) REFERENCES `vocab_decks`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_vocab_cards_deckId` ON `vocab_cards` (`deckId`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_vocab_cards_dueEpochDay` ON `vocab_cards` (`dueEpochDay`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_vocab_cards_suspended` ON `vocab_cards` (`suspended`)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `vocab_review_logs` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`cardId` INTEGER NOT NULL, " +
                "`rating` INTEGER NOT NULL, " +
                "`reviewedAt` INTEGER NOT NULL, " +
                "`prevIntervalDays` INTEGER NOT NULL, " +
                "`newIntervalDays` INTEGER NOT NULL, " +
                "FOREIGN KEY(`cardId`) REFERENCES `vocab_cards`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_vocab_review_logs_cardId` ON `vocab_review_logs` (`cardId`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_vocab_review_logs_reviewedAt` ON `vocab_review_logs` (`reviewedAt`)"
        )
        db.execSQL(
            "ALTER TABLE `settings` ADD COLUMN `vocabReminderTime` INTEGER NOT NULL DEFAULT 1290"
        )
    }
}

/**
 * Schema v6 → v7: unified tasks data layer.
 * - Adds domain, projectId, milestoneId to tasks (no DEFAULT; Room TableInfo validation).
 * - Creates work_projects, milestones, meeting_notes tables with FKs and indices.
 * - New tables carry NO DEFAULT clauses — Room generates none for Kotlin-only defaults.
 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // --- tasks: add three nullable columns (no DEFAULT) ---
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `domain` TEXT")
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `projectId` INTEGER")
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `milestoneId` INTEGER")
        // Indices for the new columns
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_domain` ON `tasks` (`domain`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_projectId` ON `tasks` (`projectId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_milestoneId` ON `tasks` (`milestoneId`)")

        // --- work_projects ---
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `work_projects` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`domain` TEXT NOT NULL, " +
                "`color` TEXT NOT NULL, " +
                "`createdAt` TEXT NOT NULL" +
            ")"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_work_projects_domain` ON `work_projects` (`domain`)")

        // --- milestones ---
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `milestones` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`projectId` INTEGER NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`targetDate` TEXT NOT NULL, " +
                "`status` TEXT NOT NULL, " +
                "`createdAt` TEXT NOT NULL, " +
                "FOREIGN KEY(`projectId`) REFERENCES `work_projects`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE" +
            ")"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_milestones_projectId` ON `milestones` (`projectId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_milestones_targetDate` ON `milestones` (`targetDate`)")

        // --- meeting_notes ---
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `meeting_notes` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`projectId` INTEGER NOT NULL, " +
                "`milestoneId` INTEGER, " +
                "`title` TEXT NOT NULL, " +
                "`content` TEXT NOT NULL, " +
                "`isPrivate` INTEGER NOT NULL, " +
                "`domain` TEXT NOT NULL, " +
                "`createdAt` TEXT NOT NULL, " +
                "FOREIGN KEY(`projectId`) REFERENCES `work_projects`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE, " +
                "FOREIGN KEY(`milestoneId`) REFERENCES `milestones`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE SET NULL" +
            ")"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_meeting_notes_projectId` ON `meeting_notes` (`projectId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_meeting_notes_milestoneId` ON `meeting_notes` (`milestoneId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_meeting_notes_domain` ON `meeting_notes` (`domain`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_meeting_notes_createdAt` ON `meeting_notes` (`createdAt`)")
    }
}

/**
 * Schema v7 → v8: completes the DATA_MODEL v7 plan that Slice 3 shipped only
 * partially (reported as deviation 1 in docs/TODO.md, 2026-10-31).
 * - `work_projects` gains status/description/startDate/endDate (Slice 4).
 * - `meeting_notes` gains actionItemsJson (Slice 4 encrypted action items).
 * - New `notes` table (Slice 5 private notes, AES-256-GCM payload + nonce).
 * - `ai_local_model` gains fileExists (Slice 6, BUG-015/025).
 * - `settings` gains webremoteTokenHash (Slice 6, BUG-018).
 *
 * The NOT NULL ALTERs must carry a SQLite DEFAULT (mandatory when adding a
 * NOT NULL column to a possibly non-empty table); the entities declare no Room
 * defaultValue, so TableInfo validation does not compare them — the same
 * shape MIGRATION_5_6 used for `vocabReminderTime`.
 */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // --- work_projects: lifecycle + metadata columns ---
        db.execSQL("ALTER TABLE `work_projects` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'ACTIVE'")
        db.execSQL("ALTER TABLE `work_projects` ADD COLUMN `description` TEXT")
        db.execSQL("ALTER TABLE `work_projects` ADD COLUMN `startDate` TEXT")
        db.execSQL("ALTER TABLE `work_projects` ADD COLUMN `endDate` TEXT")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_work_projects_status` ON `work_projects` (`status`)")

        // --- meeting_notes: encrypted action items (AES-256-GCM, added in Slice 4) ---
        db.execSQL("ALTER TABLE `meeting_notes` ADD COLUMN `actionItemsJson` TEXT")

        // --- notes: private encrypted notes (DATA_MODEL §3) ---
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `notes` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`domain` TEXT NOT NULL, " +
                "`ownerEntity` TEXT, " +
                "`ownerId` INTEGER, " +
                "`title` TEXT NOT NULL, " +
                "`payloadEncrypted` BLOB NOT NULL, " +
                "`nonce` BLOB NOT NULL, " +
                "`isPrivate` INTEGER NOT NULL, " +
                "`createdAt` TEXT NOT NULL, " +
                "`updatedAt` TEXT NOT NULL" +
            ")"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_domain` ON `notes` (`domain`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_ownerEntity_ownerId` ON `notes` (`ownerEntity`, `ownerId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_isPrivate` ON `notes` (`isPrivate`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_createdAt` ON `notes` (`createdAt`)")

        // --- ai_local_model: file integrity flag (BUG-015/025) ---
        db.execSQL("ALTER TABLE `ai_local_model` ADD COLUMN `fileExists` INTEGER NOT NULL DEFAULT 1")

        // --- settings: WebRemote token hash (BUG-018) ---
        db.execSQL("ALTER TABLE `settings` ADD COLUMN `webremoteTokenHash` TEXT")
    }
}
