# HamDars — RISK REGISTER (Phase 0)

> **No mitigation was implemented.** "Mitigation candidate" records what the
> evidence suggests, for a later phase to accept or reject.
>
> Probability and impact are assessed for **the phase-gated transformation
> programme** (evolve HamDars into a unified Personal Life OS), not for ordinary
> maintenance.

| Scale | Probability | Impact |
|---|---|---|
| P | rare · plausible · likely · near-certain | Minor · Major · Severe · **Irreversible** |

---

## RISK-001 — Irreversible loss of the owner's legacy data
- **Probability:** **likely** (to be triggered by ordinary work)
- **Impact:** **Irreversible**
- **Evidence (all verified):**
  1. `AndroidManifest.xml:26` — `android:allowBackup="false"`: **no** Android
     auto-backup and **no** cloud restore.
  2. The only durable copy off the device is the JSON export (FEATURE-025) or
     `GET /api/backup` (BUG-018).
  3. `recovery/backup/` and `recovery/db/` are **git-ignored** (`.gitignore:58`)
     because, in the repository's own words, they "may be the only copies".
  4. `AGENTS.md` records that `connectedAndroidTest` **uninstalls** the app and
     **has wiped real data twice**.
  5. `versionCode` is still **1**; `fallbackToDestructiveMigrationOnDowngrade()`
     (`di/AppModule.kt:37`) destroys everything on any rollback.
  6. There is **no** schema-change protocol requiring a pre-change export
     (DEBT-MAINT-4).
  7. The **5 Room migration tests never run in the gate** (DEBT-TEST-2), so the
     highest-stakes code is the least continuously verified.
- **Why it is the top risk:** this phase's own smoke test changed data **twice**
  by accident — once because two controls shared a label (BUG-002 → BUG-001), and
  once because **merely launching the app** ran the growth-habit rollover
  (BUG-005). Both had to be reverted from a hand-taken snapshot. The data is
  small (19 tables, 45 rows total) but it is a real person's academic record.
- **Mitigation candidate:** before any schema or migration work, require and
  verify a **JSON export** via the app's own screen (FEATURE-025) plus a
  `pretest_backup.sh backup`, and keep both outside the repo. Add a written
  pre-migration checklist: export → back up → migrate → verify → export again.
  Consider removing the destructive-downgrade fallback, or gating it behind an
  explicit debug flag.

---

## RISK-002 — A schema downgrade silently destroys the entire database
- **Probability:** plausible
- **Impact:** **Irreversible**
- **Evidence:** `di/AppModule.kt:34-38` —
  `Room.databaseBuilder(...).addMigrations(1_2 … 5_6).fallbackToDestructiveMigrationOnDowngrade()`.
  Room destroys the database when the on-device version is **newer** than the
  app expects, i.e. whenever an older build is installed over a newer one.
  `versionCode = 1` and `allowBackup="false"` mean there is nothing to recover from.
- **Aggravating factor:** the release build type is signed with the **debug key**
  (`app/build.gradle.kts:37`), so installing a build over the owner's release is
  technically trivial — which is exactly what Phase 1's on-device verification
  will want to do.
- **Mitigation candidate:** replace with an explicit failure dialog on downgrade
  (Room supports `onDowngrade`/`onOpen` handling), or drop the fallback
  entirely. Any `versionCode` change should come with a documented decision about
  downgrade behaviour.

---

## RISK-003 — User data mutates merely by opening the app
- **Probability:** **near-certain** (it happened during this phase)
- **Impact:** Major (silent, no undo)
- **Evidence (BUG-005):** `HamdarsApp.kt:48-50` runs
`chellehService.evaluateAll()` on **every** `Application.onCreate`;
`MainActivity.kt:31` runs `scheduler.scheduleAll()`. Measured: both of the
owner's growth habits went `ACTIVE → FAILED` with `endDate = 2026-10-06`, and
attempt-2 rows were inserted, purely because the app was opened. No UI notice.
- **Why it matters for the programme:** it means "launch the app to check
  something" is a write operation. During Phase 1 debugging, observing a bug can
  itself alter the data being debugged, and it makes any on-device verification
  non-idempotent. It also means the owner's habits were silently failing without
  them knowing.
- **Mitigation candidate:** move rollover evaluation to a deliberate
  user-visible event (or at minimum record and surface "N habits rolled over"),
  and make the evaluation idempotent and timestamped so a failure is attributed
  to the actually-missed day rather than to the launch date.

---

## RISK-004 — Navigation fragility in a single flat `NavHost`
- **Probability:** **likely** (already realised once)
- **Impact:** Major
- **Evidence:** one `NavHost`, 24 sibling destinations, **no** nested
  navigation, **no** type-safe routes. The tab switcher uses
  `popUpTo(startDestinationId) { saveState = true }` + `restoreState = true`
  (`HamdarsNavApp.kt:191-195`). This already produced **BUG-003**: the More tab
  cannot reach its own hub after any child is visited, stranding the gateway to
  12 destinations. Tab selection is an exact string match (**BUG-004**). No
  `BackHandler` exists anywhere, so no screen can confirm a destructive
  dismissal or protect in-progress input.
- **Why it matters for the programme:** the Life OS concept implies far more
  destinations and genuine hierarchy. Every one of them inherits this
  fragility, and `saveState`/`restoreState` interactions are notoriously
  order-dependent — BUG-003 was only findable by driving the real device.
- **Mitigation candidate:** adopt typed/nested navigation with per-tab graph
  ownership, replace exact-route tab selection with a hierarchical predicate,
  and add `BackHandler` for destructive and form flows. **Do this before adding
  destinations**, not after.

---

## RISK-005 — Architectural coupling with no enforcement point
- **Probability:** **likely**
- **Impact:** Severe
- **Evidence:** no repository layer; **5 of 20 tables have no service**
  (DEBT-ARCH-1). The consequence is already visible: `webremote/WebApi.kt`
  performs **destructive, unvalidated, un-undoable** deletes on `courses`,
  `sessions` and `habits` at 9 sites (`:373,396,402,430,446,468,477,484,493,496`),
  contradicting the repository's own stated invariant (**BUG-014**). UI
  ViewModels write the same DAOs directly, so the invariant is unenforceable as
  written.
- **Why it matters for the programme:** a "Work" domain would need projects,
  milestones and work tasks. Without a data-access boundary there is no place to
  put validation, no way to enforce "all writes go through a service", and no
  single seam to test against — so the same class of defect will recur, now with
  a LAN-reachable API in front of it.
- **Mitigation candidate:** introduce the missing services for the five orphan
  tables first, route `WebApi` through them, and make "no direct DAO writes
  outside `data/`" an enforceable rule.

---

## RISK-006 — Insufficient test coverage exactly where change is riskiest
- **Probability:** **near-certain**
- **Impact:** Severe
- **Evidence:** **zero** Compose UI tests, **zero** Espresso, **zero** screenshot
  tests (Paparazzi/Roborazzi absent), **zero** Robolectric — while
  `ui-test-junit4` and `espresso-core` are **declared and never imported**
  (DEBT-TEST-1). The 92 tests under `ui/` are pure-function tests of extracted
  helpers. The 15 instrumented tests, including **all 5 Room migration tests**,
  are outside the pre-push gate (DEBT-TEST-2). 6 tests can pass while asserting
  nothing (BUG-022). No reusable fixtures, 13 duplicated inline fake clocks,
  46 private nested fakes (DEBT-TEST-3).
- **Why it matters for the programme:** a full UI redesign with zero UI tests
  cannot be regression-tested. RTL bugs in particular have already survived
  visual review once (the 2026‑09‑27 `CenterEnd` incident), and screenshot
  comparison is currently a manual, human-executed process with a tool that
  explicitly reports **candidates, not verdicts**.
- **Mitigation candidate:** add Robolectric for JVM-level Compose logic and a
  Paparazzi/Roborazzi screenshot baseline for light+dark before any visual
  change; wire `MigrationTest` into a runnable, backup-gated step; add a
  configuration-change test for every form. **This is the highest-leverage
  de-risking action available and should precede the redesign.**

---

## RISK-007 — State restoration and form-data loss
- **Probability:** **likely**
- **Impact:** Major
- **Evidence:** five forms hold 7–13 fields each in `remember` with **no**
  `SavedStateHandle` (DEBT-STATE-1); only two ViewModels use `SavedStateHandle`
  and only for a nav argument. **No `BackHandler` anywhere.** No
  configuration-change or process-death test exists. The Chelleh wizard is 6
  steps long; `AiSettingsViewModel` holds 13 mutable fields.
- **Why it matters:** the device allows font-scale and dark-mode changes at any
  moment, each of which recreates the activity and discards in-progress input.
  A user editing an AI endpoint or a 6-step wizard will lose work. For a "Life
  OS" holding personal data, silent input loss is the fastest route to losing
  user trust.
- **Mitigation candidate:** move form state to `ViewModel` + `SavedStateHandle`
  as each screen is touched; add `BackHandler` confirmation to destructive and
  long-form flows; add configuration-change tests.

---

## RISK-008 — Network and cleartext assumptions
- **Probability:** plausible
- **Impact:** Major
- **Evidence:**
  - `usesCleartextTraffic="true"` app-wide (`AndroidManifest.xml:24`), whose
    stated justification is **false** and whose effect is neutralised for
    outbound traffic by `network_security_config.xml` (**BUG-017**).
  - WebRemote binds the **wildcard** address with **no TLS** and returns the
    entire database over cleartext (BUG-018).
  - No `Host`-header validation → DNS-rebinding exposure.
  - A **process-global** `java.net.Authenticator` is installed for proxy auth
    (DEBT-NET-4).
  - `https://opencode.ai/zen/v1` is configured with **`sendCourseNames = 1`**, so
    **course names are transmitted to a third-party endpoint** on every AI call.
- **Why it matters:** the programme will very likely add network-dependent
  features (sync, AI, sharing). Inheriting an app-wide cleartext flag, a
  wildcard-bound plaintext server and a third-party data flow without a written
  data-handling policy is how a "Life OS" ends up leaking personal data at
  scale.
- **Mitigation candidate:** write an explicit data-flow policy (what leaves the
  device, to whom, under what consent); scope cleartext to loopback via
  `network_security_config` and drop the manifest flag; bound WebRemote to a
  chosen interface and require TLS or an explicit local-only warning; make
  `sendCourseNames` an explicit, visible, revocable consent.

---

## RISK-009 — Build reproducibility
- **Probability:** **near-certain** for a fresh clone
- **Impact:** Major
- **Evidence:** the bundled JDK 17 is **git-ignored**; the machine's default
  `java` is **11**, which AGP 8.5.2 refuses (DEBT-BUILD-1). Every build in this
  phase required manually exporting
  `JAVA_HOME=tooling/jdk-17.0.20.1+1`. Repositories are **mirror-only**
  (`settings.gradle.kts`), with a KSP plugin-resolution workaround
  (DEBT-BUILD-3). Android Lint is unrunnable offline; ktlint/detekt/ktfmt are
  absent; **there is no CI** (DEBT-BUILD-2). `verify.sh` must run
  `./gradlew` and therefore also needs that JDK.
- **Why it matters:** "it built on my machine" is currently the only build
  evidence a reviewer can get, and that machine is one specific account on one
  specific host. The repository's own incident record
  (`INTEGRATION_REPORT.md`, cited in `AGENTS.md`) is about work being unpushed
  and unreproducible across machines — the same class of failure.
- **Mitigation candidate:** declare a Java toolchain in Gradle so Gradle
  provisions/validates JDK 17; add a README bootstrap step; add CI running
  `verify.sh` + `assembleRelease`; make `--offline` optional rather than
  mandatory by warming the cache declaratively.

---

## RISK-010 — Hidden dependencies on local device state
- **Probability:** plausible
- **Impact:** Major
- **Evidence:**
  - A **1.49 GB** on-device model is installed and `READY` on the owner's device
    (`ai_local_model.qwen15b.task`, 1 597 913 616 bytes);
    `LocalAiProvider` requires **≥1 GiB free RAM** per inference and
    `sizeBytes + 200 MiB` free storage. `HamdarsApp.onTrimMemory` unloads it
    under pressure.
  - **No HTTP client library is declared at all** (`HttpURLConnection` +
    hand-rolled HTTP/1.1 in both `ai/http/CappedHttp.kt` and
    `webremote/WebServer.kt`), so networking behaviour is pinned by this
    repository's own code rather than by a versioned dependency.
  - `Application.onCreate` injects `ChellehService`, `LocalAiProvider` and
    `ProxyAuthenticator` directly (`HamdarsApp.kt:19-23`), so Hilt graph
    construction failures surface at process start, before any UI.
  - Debug-only behaviour is reached via **exported broadcast receivers**; the
    verification story depends on a debug build being installed
    (`AGENTS.md`'s `STUDYLOG_COUNT` procedure; verified working this session).
  - A **Secure Folder (user 150)** exists on the device and is **opaque to
    adb** (`SecurityException: Shell does not have permission to access user
    150`). Whether a second HamDars install or data exists there is **UNKNOWN**.
- **Why it matters:** storage and RAM headroom on the owner's phone is a real
  constraint on any local-AI work, and a Secure Folder could hold data the
  Phase 1 audit cannot see.
- **Mitigation candidate:** inventory free storage and RAM before planning local
  inference work; ask the owner about the Secure Folder; make the debug harness
  discoverable from a README so verification does not depend on tribal knowledge.

---

## RISK-011 — Irreversible UI refactors without a UI safety net
- **Probability:** **likely**
- **Impact:** Severe
- **Evidence:** zero UI/screenshot tests (RISK-006); a design system with
  **two** motion token systems, **four** sheet mechanisms, **nine** unused
  components and **five** duplicated label helpers (DEBT-UI-1…5); an RTL hazard
  that has already produced a bug that **passed visual review** (the 2026‑09‑27
  `CenterEnd` incident, per `AGENTS.md`); `Canvas` components that must mirror
  layout direction manually; and **no responsive strategy** (DEBT-UI-6).
- **Why it matters:** the programme's stated goal is a **complete** product +
  UX + UI redesign. Combined with no UI tests and no screenshot diffing, a
  redesign is a sequence of unverifiable visual changes — and RTL, dark mode,
  font scale, empty/loading/error states and accessibility are exactly the
  properties a redesign touches most and cannot automatically confirm.
- **Mitigation candidate:** before any visual change, establish a screenshot
  baseline (light + dark, plus RTL and font-scale 130 %) and a small set of
  semantics-based Compose tests per screen; then redesign **one vertical slice at
  a time** with the baseline diffed each time, as `docs/AI_HANDOFF.md` §7
  already prescribes.

---

## RISK-012 — Performance is unmeasured
- **Probability:** plausible
- **Impact:** Major
- **Evidence:** nothing profiled in this phase and no profiling infrastructure
  exists (DEBT-PERF-1). Known facts: single-module R8 builds take 9–11 min;
  `TodayScreen.kt` is 1 331 lines composes a 700-line timeline; the deck page
  materialises full `VocabCard` rows where the session queue deliberately uses a
  narrow projection justified by a 10 000-card scenario; the app ships a 1.49 GB
  model and the code quotes 43.3 s/turn at 2.07 GB resident.
- **Why it matters:** the programme sequences Performance after QA, which is
  correct — but with **no baseline captured**, "did we regress?" cannot be
  answered, and a redesign that adds screens to a 1 331-line landing screen
  could regress scrolling and startup invisibly.
- **Mitigation candidate:** capture a cold-start, frame-timing and memory baseline
  **now**, before changes, so later phases have something to compare against.

---

## RISK-013 — `tooling/verify.sh` cannot prove what the docs claim
- **Probability:** plausible
- **Impact:** Minor
- **Evidence:** `tooling/README.md` pastes the full `verify.sh` output —
  including `verify: FAIL — see above.` and **"NOT TRACKED"** for `verify.sh`
  itself, and **"613 tests"** — into **five** sections, having destroyed five
  headings (BUG-013). Independently, the repo asserts an invariant that is false
  (**BUG-014**), a cleartext capability that cannot work (**BUG-017**), and a
  `HamTileMark` call site that does not exist.
- **Why it matters:** the repository's entire quality argument rests on *"every
  claim can be re-run from a fresh clone"* (`tooling/verify.sh:1-16`). When the
  record itself is false, that argument stops working — and `gen_status.sh`
  needed a `--self-check` because the same class of accident destroyed content
  twice.
- **Mitigation candidate:** repair `tooling/README.md`; add the same
  `--self-check`/idempotence guarantee to any script that writes docs; and
  periodically re-audit documented claims against the code rather than trusting
  them.

---

## Risk ranking

| # | Risk | P | Impact |
|---|---|---|---|
| RISK-001 | Legacy data exists in exactly one place | likely | **Irreversible** |
| RISK-002 | Downgrade destroys the database | plausible | **Irreversible** |
| RISK-006 | No UI tests; migrations outside the gate | near-certain | Severe |
| RISK-011 | UI refactor without a safety net | likely | Severe |
| RISK-005 | No data-access boundary | likely | Severe |
| RISK-003 | Data mutates on app launch | near-certain | Major |
| RISK-009 | Fresh clone cannot build | near-certain | Major |
| RISK-004 | Single flat NavHost fragility | likely | Major |
| RISK-007 | State restoration / form loss | likely | Major |
| RISK-008 | Cleartext + third-party data flow | plausible | Major |
| RISK-010 | Hidden device-state dependencies | plausible | Major |
| RISK-012 | Performance unmeasured | plausible | Major |
| RISK-013 | Verification record is false | plausible | Minor |

**Note on RISK-001 and RISK-002 being the only Irreversible entries:** this is
not alarmism. The phase brief calls for transforming the product, which
ordinarily means schema and UI work, and this repository's own history records
that connected tests wiped real data **twice**. Those two risks are the reason
every other mitigation in this register is secondary.
