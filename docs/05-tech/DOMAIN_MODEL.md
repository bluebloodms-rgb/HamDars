# HamDars — Domain Model (Phase 5)

**Phase:** 5 Technical Gate
**Status:** Draft for implementation handoff

---

## 1. Kotlin Domain Contracts

### Enums

```kotlin
// TaskDomain — routes tasks to typed FKs (STUDY=courseId, WORK=projectId/milestoneId, PERSONAL=none)
enum class TaskDomain { STUDY, WORK, PERSONAL }

// ProjectStatus — lifecycle of a work project
enum class ProjectStatus { ACTIVE, ARCHIVED, COMPLETED }

// MilestoneStatus — lifecycle of a milestone
enum class MilestoneStatus { ACTIVE, COMPLETED }

// NoteVisibility — private vs shared notes
enum class NoteVisibility { PRIVATE, SHARED }

// AiLocalModelStatus — includes MISSING for file integrity (BUG-015/025)
enum class AiLocalModelStatus {
    NOT_INSTALLED, DOWNLOADING, IMPORTING, VERIFYING, READY, FAILED, MISSING
}

// AiSuggestionStatus — PENDING → ACCEPTED/REJECTED/DISMISSED
enum class AiSuggestionStatus { PENDING, ACCEPTED, REJECTED, DISMISSED }

// Reused from Enums.kt (no changes needed)
enum class TaskType { ASSIGNMENT, LAB_REPORT, EXAM_PREP, EXAM, PROJECT, OTHER }
enum class TaskPriority { HIGH, MEDIUM, LOW }
enum class TaskStatus { TODO, IN_PROGRESS, DONE }
enum class PlanSource { AUTO, MANUAL }
enum class PlanStatus { PLANNED, DONE, SKIPPED }
enum class StudySource { POMODORO, MANUAL, VOCAB }
enum class ChellehMetric { TIME, QUANTITY }
enum class BiteKind { SMALL, SPECIAL, EMERGENCY }
enum class ChellehStatus { ACTIVE, COMPLETED, FAILED }
enum class GrowthStatus { ACTIVE, GRADUATED, ARCHIVED }
enum class FixedKind { SLEEP, MEAL, COMMUTE, OTHER }
enum class SessionType { LECTURE, LAB, TUTORIAL }
```

### Data Classes

```kotlin
// Extended Task entity (matches Room entity in DATA_MODEL.md)
data class Task(
    val id: Long = 0,
    val title: String,
    val type: TaskType = TaskType.OTHER,
    val domain: TaskDomain = TaskDomain.PERSONAL,
    val courseId: Long? = null,      // STUDY only
    val projectId: Long? = null,     // WORK only
    val milestoneId: Long? = null,   // WORK only
    val dueAt: LocalDateTime,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val estimateMinutes: Int = 60,
    val status: TaskStatus = TaskStatus.TODO,
    val notes: String? = null,
    val createdAt: LocalDateTime,
    val completedAt: LocalDateTime? = null,
) {
    // Domain-routed FK accessors
    val studyCourseId: Long? get() = if (domain == TaskDomain.STUDY) courseId else null
    val workProjectId: Long? get() = if (domain == TaskDomain.WORK) projectId else null
    val workMilestoneId: Long? get() = if (domain == TaskDomain.WORK) milestoneId else null
}

// Work Project
data class WorkProject(
    val id: Long = 0,
    val name: String,
    val description: String? = null,
    val status: ProjectStatus = ProjectStatus.ACTIVE,
    val color: String = "#3A4F6A",
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val createdAt: LocalDateTime,
)

// Milestone
data class Milestone(
    val id: Long = 0,
    val projectId: Long,
    val name: String,
    val targetDate: LocalDate,
    val status: MilestoneStatus = MilestoneStatus.ACTIVE,
    val createdAt: LocalDateTime,
)

// Meeting Note (action items stored as encrypted JSON)
data class MeetingNote(
    val id: Long = 0,
    val projectId: Long? = null,
    val title: String,
    val content: String,
    val actionItemsJson: String? = null,  // Encrypted
    val createdAt: LocalDateTime,
)

// Private Note (AES-256-GCM encrypted payload)
data class Note(
    val id: Long = 0,
    val domain: TaskDomain,
    val ownerEntity: String? = null,     // "task" | "project" | "milestone" | null
    val ownerId: Long? = null,
    val title: String,
    val payload: String,                 // Plaintext (encrypted at repo layer)
    val isPrivate: Boolean = true,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime,
)

// AI Suggestion (capped at 100 rows FIFO)
data class AiSuggestion(
    val id: Long = 0,
    val capability: String,
    val payloadJson: String,             // Serialized TaskDraft
    val status: AiSuggestionStatus = AiSuggestionStatus.PENDING,
    val targetEntity: String? = null,
    val targetId: Long? = null,
    val createdAt: Long,                 // Epoch ms
    val decidedAt: Long? = null,
)

// AI Local Model (with fileExists flag)
data class AiLocalModel(
    val id: Int = 1,
    val displayName: String = "",
    val fileName: String = "",
    val expectedSha256: String = "",
    val sizeBytes: Long = 0,
    val status: AiLocalModelStatus = AiLocalModelStatus.NOT_INSTALLED,
    val sourceUrl: String? = null,
    val fileExists: Boolean = true,      // NEW: verified at startup
)
```

### Repository Interfaces (in `domain.repo` package)

```kotlin
// TaskRepository
interface TaskRepository {
    fun observeAll(): Flow<List<Task>>
    fun observeByDomain(domain: TaskDomain): Flow<List<Task>>
    suspend fun getById(id: Long): Task?
    suspend fun create(draft: TaskDraft): Long
    suspend fun createBatch(drafts: List<TaskDraft>): List<Long>
    suspend fun update(task: Task)
    suspend fun setStatus(id: Long, done: Boolean)
    suspend fun delete(id: Long)
    suspend fun deleteBatch(ids: List<Long>)
    suspend fun openTasks(): List<Task>
    fun observeOverdueCount(): Flow<Int>
}

// WorkRepository
interface WorkRepository {
    // Projects
    fun observeProjects(): Flow<List<WorkProject>>
    suspend fun getProject(id: Long): WorkProject?
    suspend fun createProject(project: WorkProject): Long
    suspend fun updateProject(project: WorkProject)
    suspend fun deleteProject(id: Long)
    suspend fun setProjectStatus(id: Long, status: ProjectStatus)

    // Milestones
    fun observeMilestones(projectId: Long): Flow<List<Milestone>>
    suspend fun createMilestone(milestone: Milestone): Long
    suspend fun updateMilestone(milestone: Milestone)
    suspend fun deleteMilestone(id: Long)

    // Meeting Notes
    fun observeMeetingNotes(projectId: Long?): Flow<List<MeetingNote>>
    suspend fun createMeetingNote(note: MeetingNote): Long
    suspend fun updateMeetingNote(note: MeetingNote)
    suspend fun deleteMeetingNote(id: Long)
}

// NoteRepository
interface NoteRepository {
    fun observeNotes(domain: TaskDomain?): Flow<List<Note>>
    fun observeNotesForOwner(ownerEntity: String, ownerId: Long): Flow<List<Note>>
    suspend fun getNote(id: Long): Note?
    suspend fun createNote(note: Note): Long
    suspend fun updateNote(note: Note)
    suspend fun deleteNote(id: Long)
}

// AiRepository
interface AiRepository {
    // Settings
    fun observeSettings(): Flow<AiSettings>
    suspend fun updateSettings(settings: AiSettings)

    // Remote config
    fun observeRemoteConfig(): Flow<AiRemoteConfig>
    suspend fun updateRemoteConfig(config: AiRemoteConfig)

    // Local model
    fun observeLocalModel(): Flow<AiLocalModel>
    suspend fun updateLocalModel(model: AiLocalModel)
    suspend fun verifyLocalModel(): Boolean  // Checks file exists + SHA-256

    // History (capped 100)
    suspend fun insertHistory(row: AiHistoryRow): Long
    fun observeRecentHistory(limit: Int): Flow<List<AiHistoryRow>>

    // Suggestions (capped 100 FIFO)
    suspend fun insertSuggestion(row: AiSuggestion): Long
    fun observeSuggestions(): Flow<List<AiSuggestion>>
    suspend fun decideSuggestion(id: Long, status: AiSuggestionStatus, targetId: Long?)
    suspend fun clearPendingForCapability(capability: String)
}

// Other repositories (CourseRepository, HabitRepository, PlanRepository, ChellehRepository, VocabRepository, SettingsRepository)
// follow the same pattern — suspend fns for mutations, Flow for queries
```

---

## 2. Startup Idempotency Contract (BUG-005 / PD-007)

### Architectural Rule

> **App launch must be strictly read-only — no DB writes during startup.**

### Chelleh / Habit Evaluation on Launch

**Current problem:** `ChellehService.evaluateAll()` is called during startup (e.g., in `MainActivity` or Hilt module init), writing `FAILED`/`COMPLETED` transitions to DB before user interaction.

**Required behavior:**
1. **Compute in memory only** — `ChellehEngine.evaluate()` returns `RolloverResult` with missed days / completion status
2. **Project for UI** — ViewModels consume the in-memory result for display (e.g., "missed 2 days", "chelleh completed")
3. **Persist only on explicit user action:**
   - User taps "check-in" → `ChellehService.checkIn()` persists
   - User pulls-to-refresh → `ChellehService.evaluateAll()` persists
   - User opens Chelleh detail → `ChellehService.evaluateAll()` persists
   - Midnight alarm fires → `ChellehService.evaluateAll()` persists (this is user-time, not app-launch)

### Forbidden Startup Paths

| Location | Forbidden Call | Replacement |
|----------|---------------|-------------|
| `Application.onCreate()` | Any DAO write | Nothing (DI setup only) |
| Hilt module `@Provides` | Any DB access | Lazy initialization |
| `MainActivity.onCreate()` | `ChellehService.evaluateAll()` | Read-only UI projection |
| `GateViewModel.init()` | Any mutation | `dbHasData` is read-only |

### Lazy Evaluation Pattern

```kotlin
// In ChellehViewModel (or TodayViewModel)
data class ChellehUiState(
    val habit: GrowthHabit,
    val activeChelleh: Chelleh?,
    val todayBite: DailyBite?,
    val lazyEvaluation: ChellehEngine.RolloverResult? = null,  // Computed, not persisted
)

fun computeLazyEvaluation(): ChellehEngine.RolloverResult {
    return chellehRepository.computeEvaluation(habitId)  // Pure, no DB writes
}

// In ChellehRepository
suspend fun computeEvaluation(habitId: Long): ChellehEngine.RolloverResult {
    val habit = dao.habitById(habitId) ?: return RolloverResult.Healthy
    val chelleh = dao.activeChelleh(habitId) ?: return RolloverResult.Healthy
    val bites = dao.bitesForChelleh(chelleh.id)
    return ChellehEngine.evaluate(
        chelleh = chelleh.toState(),
        bites = bites.toStates(),
        today = clock.today(),
        nowHour = clock.now().hour,
        graceEnabled = settingsStore.graceEnabled(),
    )
}
```

---

## 3. Model Lifecycle: AI Local Model (BUG-015 / 025)

### Startup Verification

At app startup, `AiRepository.verifyLocalModel()` runs:

```kotlin
override suspend fun verifyLocalModel(): Boolean {
    val model = aiDao.localModel() ?: return false
    if (model.status != AiLocalModelStatus.READY) return false

    val file = File(appCtx.filesDir, "models/${model.fileName}")
    if (!file.exists() || file.length() == 0L) {
        // Transition to MISSING
        aiDao.upsertLocalModel(model.copy(status = AiLocalModelStatus.MISSING, fileExists = false))
        return false
    }

    // Verify SHA-256
    val actualSha = computeSha256(file)
    if (actualSha != model.expectedSha256) {
        aiDao.upsertLocalModel(model.copy(status = AiLocalModelStatus.MISSING, fileExists = false))
        return false
    }

    // All good
    aiDao.upsertLocalModel(model.copy(fileExists = true))
    return true
}
```

### MISSING State Handling

- **UI shows:** "مدل یافت نشد — از «تنظیمات هوش مصنوعی» بارگذاری مجدد کنید"
- **Action:** "بارگذاری مجدد" triggers `AI_SEED_MODEL` broadcast
- **Broadcast receiver:** Downloads/imports model, updates status to `READY` on success
- **No bogus READY:** File deletion or process death cannot leave `READY` with missing file

### Re-seeding Flow

```
App start → AiRepository.verifyLocalModel()
    → file missing / SHA mismatch
    → AiLocalModel.status = MISSING, fileExists = false
    → UI shows "مدل یافت نشد" banner with "بارگذاری مجدد" button
    → User taps → AI_SEED_MODEL broadcast
    → AiModelImportWorker downloads/imports
    → On success: status = READY, fileExists = true
    → On failure: status = FAILED, fileExists = false
```