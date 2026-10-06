# HamDars — OBSERVED BUGS (Phase 0)

> This is **not** the QA phase. It is the bug list that accumulated while
> establishing the baseline. **Nothing here was fixed.**
>
> **Evidence classes**, used consistently below:
> **[DEVICE]** — reproduced on the owner's physical device (Samsung SM-A546E,
> Android 16 / API 36), 2026-10-06, against the installed **debug** build with
> the owner's real data present.
> **[STATIC]** — proven by reading the code; the file:line is the evidence and
> the defect is deterministic by construction.
> **[CONTRA]** — a repository document contradicts the code.
>
> **Severity rubric applied**
> **CRITICAL** — silent loss of user-authored data, a security breach reachable
> without user action, or the app becoming unusable in normal use.
> **HIGH** — data destroyed or navigation broken in normal use, or a genuine
> security exposure; recoverable only by deliberate user action.
> **MEDIUM** — wrong or missing behaviour with a workaround.
> **LOW** — cosmetic, dead code, or documentation-only.
>
> **Totals: 21 findings — 0 CRITICAL, 3 HIGH, 12 MEDIUM, 6 LOW.**
> No finding met the CRITICAL bar; see §"Why nothing is CRITICAL" at the end.

---

## BUG-001 — Weekly planner schedules work into past dates and destroys today's plan
- **Severity:** HIGH
- **Evidence class:** **[DEVICE]** reproduced, and **[STATIC]** root cause
- **Area:** `core/plan` + `service/PlanService` + SCREEN-001 (Today)

**Reproduction (deterministic, 6 days out of 7):**
1. Open the app on any day that is **not Saturday**.
2. Tap the «برنامه هفتگی» button on the Today screen.
3. Observe the success message «برنامه هفته چیده شد · ۱ بلاک».

**Expected:** chunks are placed only on today or later; today's existing plan is
preserved or sensibly updated.

**Actual (measured on device, 2026-10-06):** the pre-existing at-risk chunk was
deleted and a replacement was inserted on a **date three days in the past**:

```
BEFORE (pre-session snapshot)                AFTER (one tap)
id  date        start  dur task src  risk    id  date        start  dur task src  risk
23  2026-10-06  1125   30   10  AUTO  1  ->  (deleted)
                                             24  2026-10-03   420   30   10  AUTO  0
```

Row count was unchanged (6 → 6), so the count-only digest in
`pretest_backup.sh` would **not** have detected this. Content hashing did.

**Evidence:**
- `PlanService.generateWeekly()` (`service/PlanService.kt:48-53`) builds the
  window as `sat … sat+6` from the **Iranian week start**, so on any day after
  Saturday the window **contains days already in the past**.
- `AutoPlanner.plan` (`core/plan/AutoPlanner.kt:177-181`) applies its
  past-guard **only** when the date is today:
  ```kotlin
  val earliest = if (dateIso == todayIso) {
      maxOf(dayStart, minuteOfDay(now) + PAST_GUARD_MINUTES)
  } else {
      dayStart            // <-- every PAST date lands here, unguarded
  }
  ```
  The comment at `:172-176` shows the guard was designed for "today" only and
  never generalised.
- `PlanService.generateFor` then calls
  `planDao.deleteAutoChunksBetween(from, to)` (`:111`) **before** inserting the
  new placements, and `from` is `dates.min()` — the **past** Saturday. So
  today's chunks are destroyed first, and the replacement is placed in the past.
- `TaskDaos.kt:154-155` — the delete is scoped to
  `source='AUTO' AND pinned=0`, which is why **pinned chunks survived** and why
  the severity is HIGH rather than CRITICAL.

**Likely root cause (supported by evidence):** an off-by-design window in
`generateWeekly()` combined with a guard in `AutoPlanner` that special-cases
`todayIso` instead of comparing against `now.toLocalDate()`.

**Impact:** the user's plan for the current day is silently replaced by
unusable past-dated blocks, and the UI reports success. A user who taps the
button on any non-Saturday day loses their day plan and gets no warning.

**Note:** `AutoPlannerTest` (16) and `AutoPlannerNowBoundTest` (14) both pass —
they never exercise a multi-day window containing past days.

---

## BUG-002 — «برنامه هفتگی» labels two unrelated actions on the same screen
- **Severity:** MEDIUM
- **Evidence class:** **[DEVICE]**
- **Area:** SCREEN-001 (Today) + bottom navigation

**Reproduction:** open Today. Two distinct tappable nodes carry the **identical**
label.

**Expected:** one label, one meaning.

**Actual** (`uiautomator` bounds, screen 1080×2340):

| Bounds | Centre | Meaning |
|---|---|---|
| `[206,1185][384,1238]` | (295, 1211) | **run the weekly planner** (a write) |
| `[666,2192][828,2242]` | (747, 2217) | **navigate to the timetable tab** (a read) |

**Evidence:** the same collision is visible in `uiautomator` node bounds quoted
above; the button is declared in `ui/screens/TodayScreen.kt` next to
«برنامه امروز», and the tab label in `HamdarsNavApp.kt:86`.

**Impact:** a user tapping «برنامه هفتگی» on Today may destroy the day's plan
(**BUG-001**) when they meant to open the timetable — or find the timetable
does not open when they meant to plan. **This ambiguity was in fact what caused
BUG-001 to be triggered accidentally during this phase's own smoke test**, which
is direct evidence of how easy it is to hit.

---

## BUG-003 — The «بیشتر» bottom-navigation tab does not open the More hub
- **Severity:** HIGH
- **Evidence class:** **[DEVICE]**, deterministic
- **Area:** navigation (`ui/HamdarsNavApp.kt`)

**Reproduction:**
1. More → open any sub-page, e.g. «واژگان» (or «تنظیمات»).
2. Tap any bottom-nav tab, e.g. «تقویم».
3. Tap «بیشتر».
4. → **you land on the sub-page from step 1, not on the More hub.** Tapping again
   repeats it forever.

**Expected:** tapping a bottom-nav tab always shows that tab's root.

**Actual:** measured matrix (5 origins × 2 taps, `screen` identified by
`uiautomator` content):

| Current tab | tap #1 «بیشتر» | tap #2 «بیشتر» |
|---|---|---|
| TODAY | **VOCAB_LIST** | VOCAB_LIST |
| TIMETABLE | **VOCAB_LIST** | VOCAB_LIST |
| TASKS | **VOCAB_LIST** | VOCAB_LIST |
| CALENDAR | **VOCAB_LIST** | VOCAB_LIST |
| VOCAB_LIST | **VOCAB_LIST** | VOCAB_LIST |

Repeated with `settings` as the child route: from every tab, tapping «بیشتر»
landed on **SETTINGS**. Only the system **Back** button returns to the More hub
(verified: Settings → Back → More ✅).

The other four tabs (`today`, `timetable`, `tasks`, `calendar`) navigate
correctly from every origin tested, so the defect is specific to the `more`
entry.

**Expected vs actual:** the More hub is the gateway to **12 further
destinations** (`courses`, `fixed`, `habits`, `report`, `pomodoro`, `vocab`,
`settings`, `chat`, `ai-settings`, `webremote`, `backup`, `about`, `guide`).
Once any one of them has been visited, the hub is unreachable from the app's
primary navigation affordance.

**Likely root cause (partially supported):** the tab-switch block
(`HamdarsNavApp.kt:191-195`) uses
`popUpTo(navController.graph.startDestinationId) { saveState = true }` together
with `restoreState = true`. The saved state captured for the popped `more` entry
appears to include the whole subtree that was above it, so restoring re-enters
the last child. **The symptom is proven; the exact `NavController` internal
mechanism is inferred, not proven** — resolving it needs an instrumented
reproduction in Phase 1.

---

## BUG-004 — No bottom-navigation tab renders as selected on any secondary route
- **Severity:** MEDIUM
- **Evidence class:** **[STATIC]** + **[DEVICE]** (Settings screen observed)
- **Area:** navigation chrome

**Reproduction:** open any non-tab destination, e.g. More → «تنظیمات».

**Expected:** the tab that owns the current context is highlighted.

**Actual:** **no** tab is highlighted, while the bottom bar remains fully
visible and tappable.

**Evidence:** `HamdarsNavApp.kt:187` — `val selected = currentRoute == tab.route`,
an exact string match against the five tab routes. Routes such as `settings`,
`vocab`, `course/3`, `pomodoro?taskId=5`, `chat`, `guide`, `report` match
nothing.

**Impact:** the user loses orientation; the bar looks inert-but-present on
detail and editor screens, where it is also arguably in the wrong place
(the `Scaffold` wraps the whole `NavHost`, so it shows on all 24 destinations).

---

## BUG-005 — Cold start silently mutates growth-habit data, with no notice and no undo
- **Severity:** MEDIUM
- **Evidence class:** **[DEVICE]**
- **Area:** `service/ChellehService` + `HamdarsApp.onCreate`

**Reproduction:**
1. Have ≥1 growth habit in state `ACTIVE` (the owner had **2**).
2. Open the app.

**Expected:** either no change, or a visible notice the user can act on.

**Actual (measured):** both of the owner's habits were transitioned and a new
attempt was created — purely because the app was launched:

```
BEFORE                          AFTER (after cold starts only)
id habit attempt start     status   id habit attempt start     end       status
1  1     1       2026-09-06 ACTIVE  1  1     1       2026-09-06 2026-10-06 FAILED
2  2     1       2026-09-09 ACTIVE  2  2     1       2026-09-09 2026-10-06 FAILED
                                    3  1     2       2026-10-06            ACTIVE
                                    4  2     2       2026-10-06            ACTIVE
```

**Evidence:**
- `HamdarsApp.kt:48-50` — `appScope.launch { runCatching { chellehService.evaluateAll() } }`
  runs on **every** `Application.onCreate`, i.e. every cold start.
- `MainActivity.kt:31` additionally runs `scheduler.scheduleAll()` on every open.
- No UI surface reports an evaluation result; the owner is not told that a habit
  failed and a new attempt began.
- Context for the failure: the owner's `daily_bites` table was **empty (0 rows)**
  while both habits were `ACTIVE` — so a day was missed at some point, but the
  failure was only applied when the app was next opened, ~1 month later.

**Likely root cause (supported):** rollover evaluation is coupled to app launch
rather than to a user-visible event, and failure is attributed to "today" rather
than to the actually-missed day. **Whether that attribution is correct is
UNKNOWN** — recorded in `BASELINE.md` Unknowns #4.

**Mitigating:** no rows are **deleted** — attempt 1 is retained as `FAILED`, so
history is preserved. The app was restored to the pre-session snapshot afterwards
(verified byte-identical).

---

## BUG-006 — Dead file: `ui/screens/TimetableScreen.kt`
- **Severity:** LOW · **Evidence class:** [STATIC]
- **Area:** code hygiene

A 24-line Milestone-1 stub declaring `fun TimetableScreen()` (an
`EmptyState` with «برنامه هفتگی»). The nav graph imports
`com.hamdars.app.ui.screens.timetable.TimetableScreen` — the **other** file
(`ui/screens/timetable/TimetableScreen.kt`, 429 lines, the real screen). Grep
confirms zero call sites for the stub.

**Risk:** a second `TimetableScreen` in a sibling package is an import
ambiguity trap, and it still compiles into the app.

---

## BUG-007 — Nine exported design-system components have zero production call sites
- **Severity:** LOW · **Evidence class:** [STATIC]
- **Area:** UI / maintainability

`HamNavBar` (+`HamNavItem`), `HamTimelineRow`, `HamTileMark`, the
`HamNumeralHero` composable, `SmallCard`, `TimelineBar`, `ProxySection`,
`AiActionConfirmation`, plus the whole `ui/screens/TimetableScreen.kt`.

**Evidence:** see `UI_BASELINE.md` §8 for the file:line of each and its use
count. Two are actively misleading:
- `HamNavBar` is the app's own navigation component, yet production uses a raw
  `NavigationBar` with **copy-pasted** colours (`HamdarsNavApp.kt:219-225`);
  the KDoc at `:171-173` documents the deliberate divergence.
- `HamTileMark`'s docstring claims it is "used only on selected vocabulary and
  report surfaces" — **no call site exists**.

**Risk:** roughly a third of the kit is never exercised in production, and the
debug gallery (the only other render site) has already drifted from it.

---

## BUG-008 — Vocab deck page has a loading flag it never reads
- **Severity:** MEDIUM · **Evidence class:** [STATIC]
- **Area:** SCREEN-022 (`vocab/deck/{deckId}`)

`VocabDeckViewModel.Ui.loading` is declared with a default of `true`
(`VocabDeckScreen.kt:108`), set to `true` at `:118` and `false` at `:129` — and
**never read by the composable**. `HamSkeleton` is not used on this screen.

**Expected:** a loading indicator while the deck loads, since the ViewModel
already tracks it and the sibling review screen (`VocabReviewScreen.kt:186-203`)
does exactly that.

**Impact:** on a large deck the screen renders as empty/partial with no
feedback; the flag reads as an oversight to any future maintainer.

---

## BUG-009 — The AI assistant's «ویرایش» action silently discards its result
- **Severity:** MEDIUM · **Evidence class:** [STATIC]
- **Area:** SCREEN-018 (Chat) → navigation

`ChatScreen` declares
`onNavigate: (AiNavigationEffect) -> Unit = {}` (`ChatScreen.kt:133`) and calls
it at `:145` when the user accepts an agent proposal's edit request. The nav graph
(`HamdarsNavApp.kt:335-340`) passes **only** `onBack` and `onOpenAiSettings`, so
`onNavigate` is always the **default no-op**.

**Expected:** the edit request opens `TaskFormDialog` pre-filled with the
proposed values.

**Actual:** the prefill is built and then discarded; nothing appears to happen.

**Impact:** a shipped agent action is silently broken. Compounding: the two
other `AiNavigationEffect` variants (`OpenVocabReview`, `OpenPomodoro`) are
**never constructed anywhere**, so the whole navigation-effect mechanism is
inert.

---

## BUG-010 — Two competing motion token systems with different values
- **Severity:** MEDIUM · **Evidence class:** [STATIC]
- **Area:** UI / design system

`ui/theme/Motion.kt` → `HamMotion` (standard **180 ms**, emphasized **300 ms**,
spring **0.78/520**) versus `core/format/Motion.kt` → `Motion` (standard **240
ms**, emphasized **320 ms**, spring **0.85/380**). `HamMotion` is used by 5
files, `Motion` by 9, and **`ui/kit/ham/HamPress.kt` mixes both in a single
expression** (`:47-49`).

Additionally **35 raw `tween(`/`spring(` literals** bypass both token files.
The `Motion` KDoc still calls its constants the "v3 Blossom" values — it was
never updated when the direction changed.

**Impact:** motion cannot be changed globally, audited, or reliably diffed
against the design mockups. The reduced-motion contract is honoured per
component rather than centrally.

---

## BUG-011 — Four coexisting bottom-sheet / dialog mechanisms, with an unfinished migration
- **Severity:** MEDIUM · **Evidence class:** [STATIC]
- **Area:** UI

`FormKit.FormSheet` (4 uses), `HamSheet` (9 uses), a **bare** `ModalBottomSheet`
in `WhatsNewSheet.kt:26`, and ~12 `AlertDialog`s — plus screen-local sheets
(`ChunkActionsSheet`, `TimeFieldDialog`, `DurationFieldDialog`,
`VocabDeckPickerSheet`, `CreateDeckSheet`, `AddCardSheet`, `BulkAddSheet`,
`EditCardSheet`, `DeckSettingsSheet`).

`HamSheet`'s own KDoc (`:28`) says *"D4 migrates FormSheet call sites here screen
by screen"* — the migration is acknowledged and **incomplete**.

**Impact:** inconsistent sheet chrome, padding and dismissal behaviour; new
screens have no rule telling them which to use.

---

## BUG-012 — Duplicated helpers with divergent fallback branches
- **Severity:** MEDIUM · **Evidence class:** [STATIC]
- **Area:** UI / data presentation

| Symbol | Copy A | Copy B | Divergent? |
|---|---|---|---|
| `priorityLabel` | `ui/screens/tasks/TaskDetailDialog.kt:135` → `else -> "کم"` | `ui/screens/JalaliDatePickerDialog.kt:41` → `else -> p` | **YES** |
| `taskTypeLabel` | `TaskDetailDialog.kt:126` | `JalaliDatePickerDialog.kt:31` | both compiled |
| `hamHeaderText` | `ui/screens/today/TodayChrome.kt:94` (3 uses) | private copy in `TodayScreen.kt:466` | **YES** |
| weekly report | `core/report/WeeklyReport.kt` | `webremote/WebApi.kt:595-628` | **two implementations** |

**Impact:** the same task can display a different priority label depending on
which screen is showing it; `AGENTS.md` requires canonical terms via
`audit_strings.py`, but that script cannot detect Kotlin-level duplication.

---

## BUG-013 — `tooling/README.md` is corrupted by repeated command output
- **Severity:** LOW · **Evidence class:** [CONTRA] + [STATIC]
- **Area:** documentation / tooling

The file contains the **entire `verify.sh` output block — including its
`verify: FAIL — see above.` line — pasted five times**, inside the `## `
headings of `audit_strings.py`, `render_mockups.py`, `check_16kb_alignment.py`,
`pretest_backup.sh` and `webremote/`. Each section's real heading has been
destroyed, leaving empty `## ` lines, and the pasted text asserts tooling is
"NOT TRACKED" and tests "613 tests" — both now **false** (all tooling is
tracked; the count is 629).

**Root cause (clear from the artifact):** a script wrote with `>>` where `>`
was intended, accumulating across runs — the same class of accident
`gen_status.sh` was written to prevent (its KDoc records it destroying content
twice).

**Impact:** the repository's own tooling documentation is misleading and states
a failing status for a gate that passes. Anyone bootstrapping a clone reads that
`verify.sh` is untracked and that the suite has 613 tests.

---

## BUG-014 — `AGENTS.md`'s DAO invariant is false for WebRemote
- **Severity:** MEDIUM · **Evidence class:** **[CONTRA]** + [STATIC]
- **Area:** architecture / security

`AGENTS.md` asserts: *"AI/WebRemote never write DAOs directly — they go through
services (`TaskService`, `PlanService`, `ChellehService`, `BackupService`,
`AiAssistant`)."*

**AI half: holds.** `ai/agent/AiActionExecutor` writes user tables only through
the `TaskWriter` / `HabitChecker` seams (`ai/agent/AiServices.kt:25-38`, bound in
`ai/di/AiModule.kt:75-79`); its direct `TaskDao`/`CourseDao` access is
read-only and documented as such (`AiActionExecutor.kt:36-38`).

**WebRemote half: violated at 9 sites** in `webremote/WebApi.kt`, which holds
`CourseDao`, `SessionDao` and `HabitDao` (`:58-61`) and calls them directly:

```
courseDao.insert / update / delete      WebApi.kt:373, 396, 402
sessionDao.insert / delete              WebApi.kt:430, 446
habitDao.insert / update / delete       WebApi.kt:468, 477, 484
habitDao.insertCheck / deleteCheck      WebApi.kt:493, 496
```

**Root cause (supported):** no `CourseService`, `SessionService` or
weekly-`HabitService` exists, so the invariant has no enforcement point for
those three tables. UI ViewModels write the same DAOs directly too, so the
invariant is unenforceable app-wide as written.

**Impact:** the LAN API performs destructive, unvalidated, un-undoable deletes
(BUG-018) partly *because* the documented layering does not exist. The
repository's own rule gives false assurance.

---

## BUG-015 — On-device model integrity check is inert
- **Severity:** MEDIUM · **Evidence class:** [STATIC]
- **Area:** AI / on-device model

`LocalAiProvider.verifyAndInstall` only compares SHA-256 **when
`expectedSha256` is non-blank**:

```kotlin
val actual = sha256Of(temp)
if (expectedSha256.isNotBlank() && !actual.equals(expectedSha256, true)) return false
return temp.renameTo(modelFile(fileName))
```
(`ai/provider/local/LocalAiProvider.kt:229-233`)

**Both production callers pass `""`** — `AiSettingsViewModel.kt:406` and
`debug/AiSeedReceiver.kt:57` — so **no imported `.task` file is ever verified**.
Meanwhile the state row is still written as `VERIFYING` (`:402`), so the UI
reports a verification step that performs none.

**Impact:** a truncated or corrupted model is installed silently and only fails
at inference time, as `AiError.ModelNotLoaded`. The owner's device currently has
a 1.49 GB model marked `READY`.

---

## BUG-016 — `ai_suggestions` grows without bound; its cleanup API is never called
- **Severity:** MEDIUM · **Evidence class:** [STATIC]
- **Area:** AI / data

`ai_history` has a retention policy — keep the last **100**, pruned on every
insert (`AiHistoryRepository.kt:21,43`). **`ai_suggestions` has none.** There is
no prune query in `AiDao`; the only deletions are `clearPendingForCapability`
(PENDING-only, capability-scoped) and `clearAll()` — and **`clearAll()` has no
production caller** (its only sibling call site is the debug `AiSelfTestReceiver`).

**Impact:** every decided AI action is retained forever **and is included in
every backup export** (`BackupService.kt:73` → `allSuggestions()`), so
`payloadJson` — real user content — accumulates in files the user is told to
keep as their backup. The owner's device already has 12 such rows.

---

## BUG-017 — The documented cleartext LAN endpoint cannot work, and its warning does not exist
- **Severity:** MEDIUM · **Evidence class:** **[CONTRA]** + [STATIC]
- **Area:** networking

`AndroidManifest.xml:18-20` justifies `usesCleartextTraffic="true"`:
*"it allows the user-chosen Ollama-on-LAN http:// case (spec §5.4); the settings
UI shows a warning whenever an http:// URL is entered."*

Both halves of that justification are false:
1. `res/xml/network_security_config.xml` sets
   `base-config cleartextTrafficPermitted="false"` and permits cleartext **only**
   for `127.0.0.1`, `localhost`, `10.0.2.2`. A LAN `http://` endpoint **will be
   rejected by the platform**.
2. The promised settings warning does not exist:
   `RemoteAiProvider.isInsecureHttp()` (`ai/provider/RemoteAiProvider.kt:203`)
   has **zero call sites**.

**Impact:** a documented, user-facing capability is unreachable, and the code
that was supposed to warn about it is dead. Note the manifest flag itself does
nothing for outbound traffic — `networkSecurityConfig` is what governs it —
so `usesCleartextTraffic="true"` is effectively inert for its stated purpose.

---

## BUG-018 — WebRemote exposes a cleartext, wildcard-bound, destructive LAN API
- **Severity:** HIGH
- **Evidence class:** [STATIC]
- **Area:** security

**Observed facts:**

| # | Fact | Evidence |
|---|---|---|
| 1 | The server binds the **wildcard address** — `ServerSocket(port)` with **no `InetAddress` ever passed** | `webremote/WebServer.kt:38` |
| 2 | Port **51216**, hardcoded, not configurable | `WebServer.kt:31` |
| 3 | **No TLS.** The bearer token, the passphrase and the data all travel in cleartext. `usesCleartextTraffic="true"` does not affect an inbound socket, and the network-security-config governs outbound only. | verified: no `SSLServerSocket`/`SSLContext` anywhere |
| 4 | **`GET /api/backup` returns the entire database** in one cleartext GET | `WebApi.kt:129-131` → `BackupService.exportJson()` |
| 5 | **Destructive deletes with no service validation, no soft delete, no undo:** `DELETE /api/courses/{id}` (`:400-404`), `DELETE /api/sessions/{id}` (`:444-448`), `DELETE /api/habits/{id}` (`:482-486`) | direct DAO writes (BUG-014) |
| 6 | Rate limiting covers **only `POST /api/login`**. Bad bearer tokens on `/api/**` are counted but **not throttled**. | `WebRemoteController.kt:154-163` |
| 7 | **No `Host`-header validation** → classic DNS-rebinding exposure; the limiter is **global, not per-source** | no `Host` check in `Router.kt` |
| 8 | **Unbounded `Executors.newCachedThreadPool()`** and a 10 s per-socket timeout → cheap LAN-side resource exhaustion | `WebServer.kt:25,62,68-70` |
| 9 | `POST /api/parse` can spend remote-LLM tokens per call, **with no rate limit** | `WebApi.kt:332-341` |

**Genuinely mitigating factors, verified:** the server is **user-toggled and off
by default**; every `/api/**` route sits behind a bearer gate with a Keystore-
backed passphrase; the fail-closed paths are well covered by
`WebRemoteFailClosedTest` (9 tests), including "unreadable is never treated as
unset"; tokens are 192-bit `SecureRandom` and never persisted; CSRF is
effectively blocked because the gate is a custom `Authorization` header with zero
CORS headers and `OPTIONS` returns 405; secrets are excluded from the backup
because none of them lives in Room.

**Why HIGH rather than CRITICAL:** every data-bearing route requires the
passphrase, and the server is opt-in. The exposure is real but gated.

**Why it still matters:** the passphrase and the full database cross an
unencrypted socket to every peer on the LAN, and a single authenticated client
can permanently delete a course, a session or a habit with no way back — on the
one device whose data is not backed up anywhere else (RISK-001).

---

## BUG-019 — `ai_remote_config.retryMax` is a dead field; there is no retry
- **Severity:** LOW · **Evidence class:** [STATIC]
- **Area:** AI / networking

The column exists in the entity and in `MIGRATION_3_4`
(`ai/data/AiEntities.kt:37`, `Migrations.kt:35`) with a comment documenting it as
reserved, and it is surfaced nowhere in the UI — but **no code reads it**, and
`RemoteAiProvider.complete()` makes exactly **one** attempt. A 429 becomes
`AiError.RateLimited`, surfaced to the user and never retried.

**Impact:** minor, but a persisted column with no reader is a schema obligation
without a behaviour; anyone reading the schema would assume retries exist.

---

## BUG-020 — `ModelFetcher` never fetches a model
- **Severity:** LOW · **Evidence class:** [STATIC]
- **Area:** AI / naming

Despite its name, `ai/model/ModelFetcher.kt` performs `GET {baseUrl}/models` —
fetching the endpoint's **list of model names** (`ModelFetcher.kt:41,101-118`),
used by the model picker. **There is no `.task` downloader in the repository**;
models are installed only via the Storage Access Framework
(`AiSettingsSections.kt:301-303` → `AiSettingsViewModel.importModel`), which is
consistent with the source comments.

**Impact:** a misleading name in an otherwise carefully documented subsystem;
combined with `AiLocalModel.sourceUrl` having no reader (BUG-015 context) and
`status = DOWNLOADING` existing with no downloader.

---

## BUG-023 — Habits screen renders its title twice
- **Severity:** LOW · **Evidence class:** [STATIC]
- **Area:** SCREEN-009

`ui/screens/more/HabitsScreen.kt:147` and `:148` both render
`Text("عادت‌ها", style = MaterialTheme.typography.headlineSmall)` back to back,
inside the same `Column`, with nothing between them.

**Impact:** a visibly duplicated title on a real screen. Introduced by a
copy-paste when the back button was added on line 146.

---

## Why nothing is CRITICAL

The rubric was applied consistently and **no finding qualified as CRITICAL**:

- **No silent loss of user-authored data.** The two destructive paths found
  (BUG-001, BUG-005) affect *derived* data — `plan_chunks` (recomputable) and
  `chellehs`/`growth_habits` status (attempt 1 is retained, not deleted).
  Both were also fully reverted in this session.
- **No security breach reachable without user action.** BUG-018 is real but
  gated behind an opt-in toggle and a passphrase.
- **The app never became unusable.** 0 `FATAL`/`AndroidRuntime` entries for the
  whole device session; every bug found is a wrong-behaviour or dead-code defect,
  not a crash.

The most consequential issue in this repository is therefore **not a bug but a
posture**: RISK-001 (the owner's data exists in exactly one place, with
`allowBackup="false"`, git-ignored backups, and a history of wipes). A posture
does not fit the bug rubric, so it is registered as a risk instead of being
inflated into a CRITICAL bug here.

---

## Not filed as bugs, deliberately

| Observation | Why it is not a bug |
|---|---|
| Only 5 of 24 destinations have a loading state; 4 have none of empty/loading/error | an inconsistency to resolve in design, not a defect. Recorded in `UI_BASELINE.md` §12 and `TECH_DEBT.md`. |
| Form state lives in `remember`, not `SavedStateHandle` | a design decision with a known consequence; recorded as RISK-007 and TECH_DEBT. |
| The bottom bar is visible on all 24 destinations | deliberate: the `Scaffold` wraps the whole graph and each secondary screen adds its own back button. Recorded in `NAVIGATION_BASELINE.md` §7. |
| `course/{id}` parses its argument from a String | fragile but deliberate — Persian digits must be converted first (`toLatinDigits()`). Recorded in `NAVIGATION_BASELINE.md` §3. |
| No `BackHandler` anywhere | a gap rather than a defect; recorded as RISK-007. |
| `Android Lint` never runs | an environment limitation (`lint-gradle` unavailable offline), recorded as an Unknown and a tooling debt item — **not** as a code bug, because nothing is known to be wrong. |
| Instrumented tests not run | barred by `AGENTS.md` policy; recorded as RISK-006 and Unknown #2. |
