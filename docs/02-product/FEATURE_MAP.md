# HamDars — FEATURE_MAP.md (Phase 2 Product Gate)

> Complete mapping matrix of existing features → target domain/shared system, new Work/Personal capabilities, and horizontal shared systems. Grounded in `FEATURE_INVENTORY.md` (Phase 0 baseline) with Phase 2 adjustments.

---

## Legend

| Symbol | Meaning |
|--------|---------|
| ✅ | Phase 6 Core MVP (must ship in redesign) |
| ⏳ | Phase 7+ (explicitly deferred) |
| ❌ | Not in scope (debug/dev only) |
| 🔄 | Existing feature, modified for Life OS |
| 🆕 | New feature for Life OS |

---

## 1. Existing Features → Target Domain / Shared System

| Feature ID | Feature (from FEATURE_INVENTORY) | Current State | Target Domain | Target Shared System | Phase 6 MVP? |
|------------|----------------------------------|---------------|---------------|----------------------|--------------|
| F-001 | Courses & Class Meetings | Implemented | **Study** | Courses (domain) | ✅ |
| F-002 | Task & Exam Tracking | Implemented | **Study / Work** | **Tasks (shared)** 🔄 | ✅ |
| F-003 | Weekly Timetable Grid | Implemented | Study / Work | **Calendar (shared)** 🔄 | ✅ |
| F-004 | Jalali Calendar Month View | Implemented | All | **Calendar (shared)** 🔄 | ✅ |
| F-005 | Auto Daily/Weekly Planner | Partially (BUG-001 fixed) | Study / Work | **Planning (shared)** 🔄 | ✅ |
| F-006 | Fixed Recurring Blocks | Implemented | All | **Calendar (shared)** 🔄 | ✅ |
| F-007 | Weekly Habit Check-offs | Implemented | All | **Goals/Habits (shared)** 🔄 | ✅ |
| F-008 | Chelleh 40-day Growth Habit | Implemented | Study / Personal | **Goals/Habits (shared)** 🔄 | ✅ |
| F-009 | Pomodoro Timer & Study Log | Implemented | All | **Planning (shared)** 🔄 | ✅ |
| F-010 | Spaced-Repetition Vocab (SM-2) | Implemented | **Study** | Vocab (domain) | ✅ |
| F-011 | Weekly Report | Implemented | All | **Daily Overview (shared)** 🔄 | ✅ |
| F-012 | JSON Backup/Restore | Implemented | All | — | ✅ |
| F-013 | Notifications & Reminders | Implemented | All | — | ✅ |
| F-014 | Rule-based Persian NL Parse | Implemented | All | **AI Assistant (shared)** 🔄 | ✅ |
| F-015 | AI Refinement/Chat/Agent | Implemented | All | **AI Assistant (shared)** 🔄 | ✅ |
| F-016 | On-device LLM (MediaPipe) | Partial | All | **AI Assistant (shared)** 🔄 | ⏳ |
| F-017 | Remote AI Provider + Proxy | Implemented | All | **AI Assistant (shared)** 🔄 | ✅ |
| F-018 | WebRemote (embedded HTTP) | Implemented* | All | WebRemote (shared) | ✅* |
| F-019 | Onboarding/Guide | Implemented | All | — | ✅ |
| F-020 | Settings | Implemented | All | — | ✅ |
| F-021 | Persian/RTL | Implemented | All | — | ✅ |
| F-022 | Design Gallery | Debug only | Dev | — | ❌ |
| F-023 | ADB Debug Harness | Debug only | Dev | — | ❌ |
| F-024 | SharedPreferences (secrets) | Implemented | All | — | ✅ |
| F-025 | Remote Backup Sharing | Implemented | All | — | ✅ |
| F-026 | Preview Activities | Debug only | Dev | — | ❌ |

*\*WebRemote: Security hardening required before MVP (DECISION-002, PD-005)*

---

## 2. New Work Domain Capabilities (Rule 2)

| Feature ID | Feature | Description | Shared System | Phase 6 MVP? |
|------------|---------|-------------|---------------|--------------|
| W-001 | **Projects** | Flat containers (Project → Task + optional Milestone). Fields: title, domain (WORK/PERSONAL), targetDate, status, description. | **Projects (shared)** 🆕 | ✅ |
| W-002 | **Work Tasks** | Task subtype with `domain = WORK`, `projectId` FK, `assignee` (self), `timeTracking` (estimated/actual), `status` (TODO/IN_PROGRESS/DONE). Reuses unified Task entity. | **Tasks (shared)** 🔄 | ✅ |
| W-003 | **Meeting Notes** | Single-user reference records. Fields: title, dateTime, projectId, attendees (chip list), markdown notes, actionItems (checkbox list → one-tap convert to Work Task). | **Notes (shared)** 🆕 | ✅ |
| W-004 | **Milestones** | Lightweight date-bound checkpoints. Fields: title, targetDate, projectId, status. Optional link from Task (`milestoneId`). | **Projects (shared)** 🆕 | ✅ |
| W-005 | **Action-Item Extraction** | One-tap: Meeting Note checkbox → Work Task (prefilled title, linked to project). | **Notes → Tasks** 🆕 | ✅ |
| W-006 | **Deadlines & Priorities** | Reuses unified Task engine (dueAt, priority, estimate). Work tasks inherit all Task engine features (AutoPlanner, atRisk flags). | **Tasks (shared)** 🔄 | ✅ |

---

## 3. Justified Personal Domain Capabilities (Rule 3)

| Feature ID | Feature | Justification | Shared System | Phase 6 MVP? |
|------------|---------|---------------|---------------|--------------|
| P-001 | **Private Notes** | Encrypted notes not linked to work/study. Threat model: casual physical snooping. AES-256-GCM via Keystore, biometric gate, titles searchable, bodies excluded from FTS. | **Notes (shared)** 🆕 | ✅ |
| P-002 | **Personal Goals (Milestone Goals)** | Lightweight goal tracking via Personal Projects + Tasks. Chelleh engine reserved for daily habits/routines. Target/milestone goals (e.g., "Read 12 books") modeled as Personal Project with tasks. | **Goals/Habits (shared)** + **Projects (shared)** 🆕 | ✅ |
| P-003 | **Habits / Routines (Chelleh)** | Daily habits/routines powered by existing Chelleh engine (40-day challenges, grace backfill, rollover evaluation). BUG-005 idempotency fixed. | **Goals/Habits (shared)** 🔄 | ✅ |

---

## 4. Horizontal Shared Systems (Rule 1)

| System | Existing Foundation | Phase 6 Extensions | Domain Coverage |
|--------|---------------------|-------------------|-----------------|
| **Tasks** | Task entity + TaskService | Add `domain` enum (STUDY/WORK/PERSONAL), nullable `contextId` (FK to course/project/milestone), `milestoneId` | All |
| **Notes** | — (new) | Rich text/Markdown, linkable to Task/Project/Course, AES-256-GCM encryption for `isPrivate=true`, biometric gate, titles indexed, bodies excluded from FTS | All |
| **Calendar** | Jalali + Sessions | Domain filters (Study/Work/Personal), work/personal events, meeting metadata | All |
| **Goals/Habits** | Chelleh engine | Split: Daily habits (Chelleh engine) + Milestone Goals (Personal Projects) | All |
| **Projects** | — (new) | Flat containers (Project → Task + optional Milestone), domain tag (WORK/PERSONAL) | Work, Personal, Study |
| **Search** | — (new) | Cross-domain FTS, domain filters. Private note bodies excluded from FTS. | All |
| **Daily Overview** | TodayScreen + WeeklyReport | Unified timeline (Study/Work/Personal), domain filters, habit checks, AI daily digest | All |

---

## 5. Domain Mapping Summary

| Domain | Features | Shared Systems Used |
|--------|----------|---------------------|
| **Study** | F-001, F-002, F-003, F-004, F-005, F-006, F-008, F-009, F-010, F-011, F-014, F-015, F-016, F-017 | Tasks, Calendar, Goals/Habits, Planning, Vocab, Daily Overview, AI Assistant |
| **Work** | W-001..W-006, F-002, F-003, F-004, F-005, F-006, F-009 | Tasks, Notes, Calendar, Projects, Planning, Daily Overview |
| **Personal** | P-001..P-003, F-004, F-006, F-007, F-008, F-009 | Notes (private), Goals/Habits, Projects, Calendar, Daily Overview |

---

## 6. Phase 6 MVP Scope (Aggressively Pruned)

### 🟢 Phase 6 Core MVP (Must Ship)
| Category | Items |
|----------|-------|
| **Unified Navigation** | 3 Domain contexts (Study, Work, Personal) + Shared Today Hub |
| **Unified Tasks** | Single table, domain tagging (STUDY/WORK/PERSONAL), course/project/milestone FKs, status, priorities, due dates |
| **Daily Overview (Today Hub)** | Aggregates today's Study/Work/Personal tasks, calendar events, habit checks |
| **Study Vertical** | Preserved intact: Courses, Exams, Vocab deck, Study sessions, AutoPlanner |
| **Work Vertical** | Projects, Work Tasks, Deadlines, Meeting Notes (action-item extraction) |
| **Personal Vertical** | Personal Tasks, Private Notes (encrypted), Habit tracking (Chelleh) |
| **AI Organizer** | Local rule-based NL parser, daily digest briefing, confirm-gated task creation |
| **Shared Systems** | Tasks, Notes, Calendar, Goals/Habits, Projects, Search, Daily Overview |

### 🟡 Phase 7+ (Explicitly Deferred)
| Capability | Reason |
|------------|--------|
| Gantt / Timeline dependency charts | Unnecessary complexity for mobile MVP |
| Rich-text media attachments | Keep notes plain-text/Markdown; no image/audio storage in Room |
| Cloud / Multi-device sync | Manual JSON export/import backup discipline maintained |
| Predictive workload / burnout analytics | Speculative AI; deferred until inference proven |
| Complex habit variations | Stick to Chelleh rules; defer arbitrary non-daily schedules |
| Rich-text media in notes | Phase 6: plain-text/Markdown only |
| Nested project hierarchies | Flat-to-shallow only (Project → Task + Milestone) |
| Collaborative meeting notes | Single-user only (offline-first mandate) |

---

## 7. Cross-Cutting Concerns

| Concern | Resolution |
|---------|------------|
| **Private Notes FTS** | Titles/dates indexed; bodies excluded from FTS (documented in PD-010) |
| **Chelleh Idempotency** | BUG-005 fixed: `evaluateAll()` requires explicit trigger, no silent mutations on launch |
| **WebRemote Security** | localhost-only bind, TLS for LAN, Host validation, per-source rate limiting (PD-005) |
| **Repository Layer** | All 20 tables get Repository before Phase 3 (PD-006) |
| **Private Note Search** | Titles/dates in FTS; bodies encrypted → excluded (documented) |
| **Chelleh Idempotency** | `evaluateAll()` on explicit user action or scheduled with notification |
| **Task Domain Tag** | `domain` enum (STUDY/WORK/PERSONAL) + nullable `contextId` + nullable `milestoneId` |

---

## 7. Traceability Matrix

| Product Decision | Feature Map Items | Persona Coverage |
|------------------|-------------------|------------------|
| PD-001 (Single Task + domain) | F-002, W-002, P-001, P-002 | All 3 personas |
| PD-002 (Chelleh + Milestone Goals) | F-008, P-002, P-003 | All 3 personas |
| PD-003 (AI = Assistive) | F-014, F-015 | All 3 personas |
| PD-004 (Planner label) | F-005 | Persona 1, 3 |
| PD-005 (WebRemote safe) | F-018 | All (security) |
| PD-006 (Repository layer) | All (architectural) | All (reliability) |
| PD-007 (Idempotent launch) | F-008, P-003 | All (trust) |
| PD-008 (WebRemote repo) | F-018 | All (security) |
| PD-009 (Task domain detail) | F-002, W-002, P-001 | All 3 personas |
| PD-010 (Encrypted notes) | P-001 | All 3 personas |

---

## 8. Phase 6 MVP Acceptance Criteria (Testable)

| Feature | Acceptance Criteria |
|---------|---------------------|
| Unified Tasks | Single `tasks` table; `domain` enum NOT NULL; `contextId` nullable FK; queries by domain < 50ms |
| Daily Overview | Renders < 100ms; shows Study/Work/Personal tasks, calendar events, habit checks |
| Work Projects | Create Project (title, targetDate); add Work Tasks (projectId FK); add Milestones |
| Meeting Notes | Create Note (title, dateTime, projectId, attendees, markdown); checkbox → Task conversion |
| Private Notes | Encrypt/decrypt < 50ms; biometric gate; title in FTS; body excluded from FTS |
| Chelleh Idempotency | Cold start → 0 mutations; `evaluateAll()` only on explicit trigger |
| WebRemote Security | localhost bind; TLS cert for LAN; Host header validation; per-source rate limit |
| Repository Layer | 0 direct DAO writes from UI/AI/WebRemote; all via Services/Repositories |
| Cross-domain Search | FTS query across Tasks/Notes/Projects < 100ms; private note bodies excluded |

---

## 8. Dependencies & Sequencing

| Phase 2 Deliverable | Depends On | Enables |
|---------------------|------------|---------|
| PRODUCT_VISION.md | FEATURE_INVENTORY.md, DECISIONS.md | PERSONAS.md, FEATURE_MAP.md |
| PERSONAS.md | PRODUCT_VISION.md | FEATURE_MAP.md (validation) |
| FEATURE_MAP.md | PRODUCT_VISION.md, PERSONAS.md | PRODUCT_DECISIONS.md (traceability) |
| PRODUCT_DECISIONS.md | FEATURE_MAP.md, DECISIONS.md | Technical Gate (Architecture, Data Model) |

---

## 9. Phase 2 Exit Criteria

- [ ] All four documents exist in `docs/02-product/`
- [ ] All 10 Product Decisions (PD-001..PD-010) recorded in `PRODUCT_DECISIONS.md` and appended to `DECISIONS.md`
- [ ] `FEEDBACK_LOG.md` updated with FEEDBACK-002
- [ ] `tooling/verify.sh` → PASS
- [ ] Git tree clean, pushed to origin

---

*Generated as part of Phase 2 Product Gate per AI_HANDOFF.md §8*