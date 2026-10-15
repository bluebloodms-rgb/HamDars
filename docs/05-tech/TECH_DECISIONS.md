# HamDars — Technical Decisions (Phase 5)

**Phase:** 5 Technical Gate
**Format:** Per `docs/design/DECISIONS.md` — binding decisions with reasoning
**Scope:** TD-001 through TD-010

---

## TD-001: Database Migration Strategy — v6→v7 Non-Destructive

**Decision:** Room migration from schema v6 to v7 uses non-destructive `ALTER TABLE` for existing tables (with `DEFAULT` for existing rows) and `CREATE TABLE IF NOT EXISTS` for new tables (no `DEFAULT` clauses per Room TableInfo validation). Target schema version 7 with `exportSchema = true`.

**Reasoning:**
- Precedent: `MIGRATION_2_3` and `MIGRATION_5_6` prove `ALTER TABLE ... ADD COLUMN ... DEFAULT` works for existing rows; `CREATE TABLE` without `DEFAULT` passes Room validation for new tables.
- Zero data loss across all 15 user tables (courses, sessions, tasks, fixed_blocks, habits, habit_checks, plan_chunks, study_logs, settings, growth_habits, chellehs, daily_bites, vocab_decks, vocab_cards, vocab_review_logs).
- Room validates migration at build time via generated schema JSON.

**Reference:** `Migrations.kt` lines 14-19, 156-162; `DATA_MODEL.md` §4.

---

## TD-002: Repository Architecture — All DAOs Wrapped

**Decision:** Every DAO is wrapped by a Repository interface. No DAO is exposed above the Repository layer. Repository interfaces live in `domain.repo`; implementations in `data.repo.impl`.

**Reasoning:**
- Enforces PD-006: single access point per domain, coroutine-safe, main-safe via IO dispatcher.
- Enables unit testing with fake repositories (no Room dependency in domain tests).
- WebRemote and AI agents depend on Repository interfaces, not DAOs.

**Reference:** `ARCHITECTURE.md` §2; `TaskRepository`, `WorkRepository`, etc. in `DOMAIN_MODEL.md`.

---

## TD-003: Service Mutation Invariant — All Writes Through Services

**Decision:** All mutations route through Services (`TaskService`, `CourseService`, `HabitService`, etc.) or Repository implementations. Direct DAO access by WebRemote, AI agents, or any external caller is **forbidden**.

**Reasoning:**
- Fixes BUG-014: 9 WebRemote call sites in `WebApi.kt` currently call `courseDao`, `sessionDao`, `habitDao` directly.
- Services own validation, reminder scheduling, atomic batch semantics, and compensation logic.
- Single source of truth for invariants (e.g., `TaskService.validateDraft()`).

**Reference:** `ARCHITECTURE.md` §2; `TaskService.kt` pattern; `WebApi.kt` lines 373-484.

---

## TD-004: Encryption Primitives — AES-256-GCM for Private Notes

**Decision:** Private Notes payloads encrypted with AES-256-GCM. Keys derived from `EncryptedSharedPreferences` master key (Keystore-backed). Same scheme as `ApiKeyStore`: `AES256_SIV` (key encryption) + `AES256_GCM` (value encryption). Per-note random 12-byte nonce.

**Reasoning:**
- No new dependencies: `androidx.security:security-crypto:1.1.0-alpha06` already in build.
- Proven pattern: `ApiKeyStore` survives force-stop, reboot, and process death.
- Master key never in backup; re-seeded on reinstall from Keystore.

**Reference:** `ApiKeyStore.kt` lines 32-42; `DATA_MODEL.md` §3.

---

## TD-005: WebRemote Binding — Localhost-Only, Bearer Token Auth

**Decision:** WebRemote server socket binds to `127.0.0.1` only (never `0.0.0.0`). All `/api/*` endpoints require `Authorization: Bearer <token>`. Token stored in `EncryptedSharedPreferences` file `"hamdars_webremote"` with same encryption scheme as `ApiKeyStore`. Fail-closed: unreadable token → server refuses to start / returns 503.

**Reasoning:**
- Fixes BUG-018 / PD-005: LAN wildcard endpoints are a security risk.
- `adb reverse` tunnel workflow documented for desktop browser access.
- Passphrase login (`/api/login`) is the only public `/api` route.

**Reference:** `Router.kt` lines 112-116; `WebRemoteAuth.kt`; `ARCHITECTURE.md` §2.

---

## TD-006: Startup Idempotency — Read-Only Launch, Lazy Evaluation

**Decision:** App launch is strictly read-only. Chelleh/habit evaluation on launch computes missed days / failures **lazily in memory** for UI projection only. Persist evaluations **only** on explicit user interaction (check-in, refresh tap, manual trigger). No `ChellehEngine.evaluateAll()` in `Application.onCreate()`, Hilt init, or `MainActivity` startup.

**Reasoning:**
- Fixes BUG-005 / PD-007: automatic DB writes during startup corrupt user data (observed: growth habit transitions written on cold start).
- `StudyLogGate` pattern proves DEBUG-build structural guard works; apply same principle to Chelleh.
- UI shows correct state via lazy projection; explicit action persists.

**Reference:** `ChellehService.kt` line 166; `StudyLogGate.kt`; `DOMAIN_MODEL.md` §2.

---

## TD-007: AI Model Lifecycle — File Integrity Check at Startup

**Decision:** At startup, `AiRepository.verifyLocalModel()` checks `files/models/<fileName>` exists and SHA-256 matches `expectedSha256`. If absent/mismatch: transition `AiLocalModel.status` to `MISSING`, prompt re-seeding via `AI_SEED_MODEL` broadcast.

**Reasoning:**
- Fixes BUG-015 / 025: `ai_local_model` entity stores `status: READY` without verifying file exists — leads to bogus `READY` after file deletion or process death.
- Structural guard (like `StudyLogGate`) prevents silent corruption.
- No new dependencies; uses existing `AI_SEED_MODEL` broadcast path.

**Reference:** `AiEntities.kt` lines 48-57; `DOMAIN_MODEL.md` §3.

---

## TD-008: ai_suggestions Retention — FIFO Cap 100 Rows

**Decision:** `ai_suggestions` table capped at 100 rows via FIFO eviction in `AiRepository.insertSuggestion()`: `DELETE FROM ai_suggestions WHERE id IN (SELECT id FROM ai_suggestions ORDER BY createdAt ASC LIMIT ?)` with bound parameter `HISTORY_KEEP=100`. Mirrors `ai_history` retention exactly.

**Reasoning:**
- Fixes BUG-016: unbounded growth of suggestions table.
- FIFO (oldest first) preserves recency; 100-row cap is generous for user decisions.
- Single transaction with insert ensures atomicity; bound parameter prevents SQL injection.

**Reference:** `AiDao.kt` line 125; `BackupService.kt` lines 293-294; `DATA_MODEL.md` §5.

---

## TD-009: Test Safety Tooling — pretest_backup.sh Covers files/models/

**Decision:** `pretest_backup.sh` snapshots both `databases/` and `files/models/` (AI local model files). Persistent snapshots stored in gitignored `recovery/backup/pretest/` (not `/tmp`). `/tmp` prohibited for durable backups — reboots wipe `/tmp`. `selftest` extended with path 5 verifying model file snapshot/restore.

**Reasoning:**
- Fixes BUG-024 / BUG-027: connectedAndroidTest uninstalls app, wiping `files/models/` (1.6 GB model) — happened twice historically.
- Row-count digest already proves DB integrity; extend to model file existence + size.
- `recovery/backup/` is gitignored and survives reboots.

**Reference:** `pretest_backup.sh` lines 26, 31, 88-100; `TOOLING.md`.

---

## TD-010: Domain Task Routing — Domain Column Routes to Typed FKs

**Decision:** Unified `tasks` table uses `domain` enum column (`STUDY`|`WORK`|`PERSONAL`) to route to typed foreign keys: `courseId` (STUDY), `projectId` (WORK), `milestoneId` (WORK). `domain` NOT NULL DEFAULT 'PERSONAL' for backward compatibility.

**Reasoning:**
- Fulfills PD-001 / DECISION-004: single tasks table, three domains, typed FKs per domain.
- Avoids three separate task tables (would fragment queries, reminders, planner).
- Indexes on `(domain, status)`, `(domain, dueAt)`, `projectId`, `milestoneId` optimize domain-filtered queries.
- Validation in `TaskService.validateDraft()` ensures domain/FK consistency.

**Reference:** `DATA_MODEL.md` §1; `TaskEntities.kt`; `Enums.kt` (add `TaskDomain`).