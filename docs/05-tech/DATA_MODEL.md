# HamDars — Data Model (Phase 5)

**Phase:** 5 Technical Gate
**Status:** Draft for implementation handoff

---

## 1. Unified Task Schema (PD-001 / DECISION-004)

### Room Entity Changes (`Task` in `TaskEntities.kt`)

```kotlin
@Entity(tableName = "tasks", indices = [
    Index("courseId"), Index("dueAt"), Index("status"),
    Index("domain", "status"), Index("domain", "dueAt"),
    Index("projectId"), Index("milestoneId")
])
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String,                    // TaskType.name
    val domain: String = "PERSONAL",     // TaskDomain.name — NEW
    val courseId: Long? = null,          // Study domain FK
    val projectId: Long? = null,         // Work domain FK — NEW
    val milestoneId: Long? = null,       // Work domain FK — NEW
    val dueAt: String,                   // ISO "yyyy-MM-ddTHH:mm"
    val priority: String,                // TaskPriority.name
    val estimateMinutes: Int = 60,
    val status: String,                  // TaskStatus.name
    val notes: String? = null,
    val createdAt: String,
    val completedAt: String? = null,
)
```

### SQL DDL for `tasks` table (v6 → v7 migration)

```sql
-- ALTER existing tasks table (existing rows need DEFAULT)
ALTER TABLE `tasks` ADD COLUMN `domain` TEXT NOT NULL DEFAULT 'PERSONAL';
ALTER TABLE `tasks` ADD COLUMN `projectId` INTEGER;
ALTER TABLE `tasks` ADD COLUMN `milestoneId` INTEGER;

-- Indexes for domain-routed queries
CREATE INDEX IF NOT EXISTS `index_tasks_domain_status` ON `tasks` (`domain`, `status`);
CREATE INDEX IF NOT EXISTS `index_tasks_domain_dueAt` ON `tasks` (`domain`, `dueAt`);
CREATE INDEX IF NOT EXISTS `index_tasks_projectId` ON `tasks` (`projectId`);
CREATE INDEX IF NOT EXISTS `index_tasks_milestoneId` ON `tasks` (`milestoneId`);
```

### Domain Routing Rules

| Domain | Required FK | Optional FKs | Use Case |
|--------|-------------|--------------|----------|
| `STUDY` | `courseId` | — | Assignments, exam prep, project tasks linked to a course |
| `WORK` | `projectId` | `milestoneId` | Work tasks linked to a project, optionally a milestone |
| `PERSONAL` | — | — | Standalone personal tasks |

**Constraint:** `domain` + FK consistency is validated in `TaskService.validateDraft()` — not at DB level (no CHECK constraints in Room).

---

## 2. New Work Entities

### `work_projects`

```kotlin
@Entity(tableName = "work_projects", indices = [Index("status")])
data class WorkProject(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String? = null,
    val status: String = "ACTIVE",      // ProjectStatus.name
    val color: String = "#3A4F6A",      // Work domain accent
    val startDate: String,              // ISO "yyyy-MM-dd"
    val endDate: String? = null,        // ISO "yyyy-MM-dd"
    val createdAt: String,              // ISO "yyyy-MM-ddTHH:mm"
)
```

**SQL:**
```sql
CREATE TABLE IF NOT EXISTS `work_projects` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    `name` TEXT NOT NULL,
    `description` TEXT,
    `status` TEXT NOT NULL DEFAULT 'ACTIVE',
    `color` TEXT NOT NULL DEFAULT '#3A4F6A',
    `startDate` TEXT NOT NULL,
    `endDate` TEXT,
    `createdAt` TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS `index_work_projects_status` ON `work_projects` (`status`);
```

### `milestones`

```kotlin
@Entity(tableName = "milestones", indices = [Index("projectId"), Index("status")],
    foreignKeys = [ForeignKey(entity = WorkProject::class,
        parentColumns = ["id"], childColumns = ["projectId"],
        onDelete = ForeignKey.CASCADE, onUpdate = ForeignKey.NO_ACTION)])
data class Milestone(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,                // FK to work_projects (CASCADE)
    val name: String,
    val targetDate: String,             // ISO "yyyy-MM-dd"
    val status: String = "ACTIVE",      // MilestoneStatus.name
    val createdAt: String,              // ISO "yyyy-MM-ddTHH:mm"
)
```

**SQL:**
```sql
CREATE TABLE IF NOT EXISTS `milestones` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    `projectId` INTEGER NOT NULL,
    `name` TEXT NOT NULL,
    `targetDate` TEXT NOT NULL,
    `status` TEXT NOT NULL DEFAULT 'ACTIVE',
    `createdAt` TEXT NOT NULL,
    FOREIGN KEY(`projectId`) REFERENCES `work_projects`(`id`) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS `index_milestones_projectId` ON `milestones` (`projectId`);
CREATE INDEX IF NOT EXISTS `index_milestones_status` ON `milestones` (`status`);
```

### `meeting_notes`

```kotlin
@Entity(tableName = "meeting_notes", indices = [Index("projectId"), Index("createdAt")],
    foreignKeys = [ForeignKey(entity = WorkProject::class,
        parentColumns = ["id"], childColumns = ["projectId"],
        onDelete = ForeignKey.SET_NULL, onUpdate = ForeignKey.NO_ACTION)])
data class MeetingNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long? = null,        // FK to work_projects (SET NULL)
    val title: String,
    val content: String,                // Plain text (may contain action items)
    val actionItemsJson: String? = null, // Encrypted JSON array of action items
    val createdAt: String,              // ISO "yyyy-MM-ddTHH:mm"
)
```

**SQL:**
```sql
CREATE TABLE IF NOT EXISTS `meeting_notes` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    `projectId` INTEGER,
    `title` TEXT NOT NULL,
    `content` TEXT NOT NULL,
    `actionItemsJson` TEXT,             -- Encrypted payload
    `createdAt` TEXT NOT NULL,
    FOREIGN KEY(`projectId`) REFERENCES `work_projects`(`id`) ON DELETE SET NULL
);
CREATE INDEX IF NOT EXISTS `index_meeting_notes_projectId` ON `meeting_notes` (`projectId`);
CREATE INDEX IF NOT EXISTS `index_meeting_notes_createdAt` ON `meeting_notes` (`createdAt`);
```

---

## 3. Private Notes Schema (PD-010)

### `notes`

```kotlin
@Entity(tableName = "notes", indices = [
    Index("domain"), Index("ownerEntity", "ownerId"),
    Index("isPrivate"), Index("createdAt")
])
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val domain: String,                 // TaskDomain.name (STUDY|WORK|PERSONAL)
    val ownerEntity: String? = null,    // "task" | "project" | "milestone" | null
    val ownerId: Long? = null,          // FK to ownerEntity table
    val title: String,
    val payloadEncrypted: ByteArray,    // AES-256-GCM ciphertext
    val nonce: ByteArray,               // 12-byte random nonce per note
    val isPrivate: Boolean = true,      // NoteVisibility.PRIVATE
    val createdAt: String,              // ISO "yyyy-MM-ddTHH:mm"
    val updatedAt: String,              // ISO "yyyy-MM-ddTHH:mm"
)
```

**SQL:**
```sql
CREATE TABLE IF NOT EXISTS `notes` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    `domain` TEXT NOT NULL,
    `ownerEntity` TEXT,
    `ownerId` INTEGER,
    `title` TEXT NOT NULL,
    `payloadEncrypted` BLOB NOT NULL,
    `nonce` BLOB NOT NULL,
    `isPrivate` INTEGER NOT NULL DEFAULT 1,
    `createdAt` TEXT NOT NULL,
    `updatedAt` TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS `index_notes_domain` ON `notes` (`domain`);
CREATE INDEX IF NOT EXISTS `index_notes_owner` ON `notes` (`ownerEntity`, `ownerId`);
CREATE INDEX IF NOT EXISTS `index_notes_isPrivate` ON `notes` (`isPrivate`);
CREATE INDEX IF NOT EXISTS `index_notes_createdAt` ON `notes` (`createdAt`);
```

### Encryption Specification (AES-256-GCM)

- **Key derivation:** From `EncryptedSharedPreferences` master key (same as `ApiKeyStore`)
  - Master key: `MasterKey.Builder(context).setKeyScheme(AES256_GCM).build()`
  - Prefs file: `"hamdars_notes_keys"`
  - Key encryption: `AES256_SIV` (deterministic for key lookup)
  - Value encryption: `AES256_GCM` (authenticated encryption)
- **Per-note nonce:** 12 random bytes generated via `SecureRandom` for each encryption
- **Payload format:** `nonce (12 bytes) || ciphertext || authTag (16 bytes)` — stored as single BLOB in `payloadEncrypted`, with `nonce` duplicated in separate column for query convenience
- **No new dependencies:** Reuses `androidx.security:security-crypto:1.1.0-alpha06` (already in build.gradle.kts)

### Encryption Helper (in `NoteRepository`)

```kotlin
private fun encrypt(plaintext: String): Pair<ByteArray, ByteArray> {
    val nonce = ByteArray(12).also { SecureRandom().nextBytes(it) }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, masterKey, GCMParameterSpec(128, nonce))
    val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
    return Pair(nonce, ciphertext)
}

private fun decrypt(nonce: ByteArray, ciphertext: ByteArray): String {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(128, nonce))
    return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
}
```

---

## 4. Room Migration Plan (v6 → v7)

### Target
- **Schema version:** 7
- **exportSchema:** `true` (Room validates at build time)
- **BACKUP_VERSION:** 7 (in `BackupService`)

### Migration Steps (MIGRATION_6_7)

```kotlin
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 1. ALTER tasks — existing rows need DEFAULT
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `domain` TEXT NOT NULL DEFAULT 'PERSONAL'")
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `projectId` INTEGER")
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `milestoneId` INTEGER")

        // 2. Indexes on tasks
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_domain_status` ON `tasks` (`domain`, `status`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_domain_dueAt` ON `tasks` (`domain`, `dueAt`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_projectId` ON `tasks` (`projectId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_milestoneId` ON `tasks` (`milestoneId`)")

        // 3. New work tables
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `work_projects` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `description` TEXT,
                `status` TEXT NOT NULL DEFAULT 'ACTIVE',
                `color` TEXT NOT NULL DEFAULT '#3A4F6A',
                `startDate` TEXT NOT NULL,
                `endDate` TEXT,
                `createdAt` TEXT NOT NULL
            )
        """)
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_work_projects_status` ON `work_projects` (`status`)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `milestones` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `projectId` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `targetDate` TEXT NOT NULL,
                `status` TEXT NOT NULL DEFAULT 'ACTIVE',
                `createdAt` TEXT NOT NULL,
                FOREIGN KEY(`projectId`) REFERENCES `work_projects`(`id`) ON DELETE CASCADE
            )
        """)
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_milestones_projectId` ON `milestones` (`projectId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_milestones_status` ON `milestones` (`status`)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `meeting_notes` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `projectId` INTEGER,
                `title` TEXT NOT NULL,
                `content` TEXT NOT NULL,
                `actionItemsJson` TEXT,
                `createdAt` TEXT NOT NULL,
                FOREIGN KEY(`projectId`) REFERENCES `work_projects`(`id`) ON DELETE SET NULL
            )
        """)
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_meeting_notes_projectId` ON `meeting_notes` (`projectId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_meeting_notes_createdAt` ON `meeting_notes` (`createdAt`)")

        // 4. Private notes table
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `notes` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `domain` TEXT NOT NULL,
                `ownerEntity` TEXT,
                `ownerId` INTEGER,
                `title` TEXT NOT NULL,
                `payloadEncrypted` BLOB NOT NULL,
                `nonce` BLOB NOT NULL,
                `isPrivate` INTEGER NOT NULL DEFAULT 1,
                `createdAt` TEXT NOT NULL,
                `updatedAt` TEXT NOT NULL
            )
        """)
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_domain` ON `notes` (`domain`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_owner` ON `notes` (`ownerEntity`, `ownerId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_isPrivate` ON `notes` (`isPrivate`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_createdAt` ON `notes` (`createdAt`)")

        // 5. AI local model file existence flag (BUG-015/025)
        db.execSQL("ALTER TABLE `ai_local_model` ADD COLUMN `fileExists` INTEGER NOT NULL DEFAULT 1")

        // 6. WebRemote token hash (BUG-018)
        db.execSQL("ALTER TABLE `settings` ADD COLUMN `webremoteTokenHash` TEXT")
    }
}
```

### Room Schema Export
- Run `:app:assembleDebug` after adding migration
- Room generates `app/schemas/com.hamdars.app.data.db.HamdarsDatabase/7.json`
- Commit the generated schema file

### Validation
- Unit test: `MigrationTest` with `runMigrationsAndValidate("6", "7", true)`
- `pretest_backup.sh backup` before any connected test

---

## 5. Eviction & Cleanup (BUG-016)

### `ai_suggestions` FIFO Cap (100 rows)

**Pattern:** Mirrors `AiDao.pruneHistory(keep: Int)` exactly.

```kotlin
// In AiRepositoryImpl.insertSuggestion()
override suspend fun insertSuggestion(row: AiSuggestionRow): Long {
    return db.withTransaction {
        val id = aiDao.insertSuggestion(row)
        // FIFO eviction: delete oldest beyond 100
        aiDao.pruneSuggestions(HISTORY_KEEP)
        id
    }
}

const val HISTORY_KEEP = 100

// In AiDao
@Query("DELETE FROM ai_suggestions WHERE id IN (SELECT id FROM ai_suggestions ORDER BY createdAt ASC LIMIT :keep)")
suspend fun pruneSuggestions(keep: Int)
```

**Why this pattern:**
- Single transaction with insert → atomic
- Bound parameter prevents SQL injection
- FIFO (oldest first) preserves recency
- Matches `ai_history` retention exactly (`HISTORY_KEEP=100`)

### Other Cleanup Rules

| Table | Retention | Trigger |
|-------|-----------|---------|
| `ai_history` | 100 rows | After every insert (existing) |
| `ai_suggestions` | 100 rows | After every insert (new) |
| `study_logs` | None (user data) | Manual only |
| `plan_chunks` | AUTO chunks older than 30 days | `PlanService.cleanupOldAutoChunks()` |
| `daily_bites` | None (user data) | Manual only |

---

## 6. Entity Relationships Summary

```
Task (domain=STUDY) ── courseId ──> Course
Task (domain=WORK)  ── projectId ──> WorkProject
Task (domain=WORK)  ── milestoneId ─> Milestone
Milestone ────────── projectId ──> WorkProject (CASCADE)
MeetingNote ──────── projectId ──> WorkProject (SET NULL)
Note ─────────────── ownerEntity + ownerId ──> Task / WorkProject / Milestone (logical, no FK)
Note ─────────────── domain ──────> TaskDomain
```

All dates/times: ISO strings (`yyyy-MM-dd` or `yyyy-MM-ddTHH:mm`) — locale-agnostic.
Day-of-week: `0=Saturday .. 6=Friday` everywhere.