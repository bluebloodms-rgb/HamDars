# HamDars — PRODUCT_VISION.md (Phase 2 Product Gate)

> Core product statement, value proposition, architectural pillars, and domain definitions for HamDars Life OS.

---

## Core Product Statement

**HamDars is an offline-first, local-only Personal Life OS that unifies Study, Work, and Personal life into a single coherent system — with one unified task engine, one calendar, one notes system, one habit engine, and one AI organizer — running entirely on your device, with zero cloud dependency.**

---

## Value Proposition

Today, your study tasks live in one app, your work tasks in another, your personal notes in a third, and your habits in a fourth. None of them talk to each other. HamDars replaces the fragmentation with a **unified horizontal layer** (Tasks, Notes, Calendar, Goals/Habits, Projects, Search, Daily Overview) that spans all three life domains, so you see the full picture in one Daily Overview and plan with one unified Task engine.

**Key differentiators:**
- **Offline-first, local-only** — your data never leaves your device unless you explicitly export it
- **Single Task engine** — one table, one planning algorithm, domain tags (Study/Work/Personal)
- **Chelleh-powered habits** — the only habit engine with a verified 40-day growth cycle
- **AI as assistive organizer** — local rule-based NL parsing, daily briefing, confirm-gated task creation; no autonomous actions
- **Persian-first RTL** — built for the Iranian academic/work context from day one

---

## Three Life Domains

### 1. Study (Preserved & Enhanced)
**Core capabilities (preserved intact from baseline):**
- Courses & class meetings (CRUD, credits, importance/difficulty 1–5)
- Weekly timetable grid with overlap detection
- Automatic daily/weekly study planner (AutoPlanner — BUG-001 fixed)
- Task & exam tracking with deadlines, priorities, estimates
- Spaced-repetition vocabulary (SM-2, 10k-card performant)
- Weekly report with per-course minute bars + AI study advisor (local fallback)

**Enhancements:**
- Tasks now carry `domain = STUDY` tag + `courseId` FK
- Study sessions appear in unified Calendar & Daily Overview
- Course projects can be created in Projects system

### 2. Work (New Vertical)
**Core capabilities (Phase 6 MVP):**
- **Projects** — Flat containers (Project → Task + optional Milestone)
- **Work Tasks** — Single Task entity with `domain = WORK`, `projectId` FK, assignee (self), time tracking
- **Meeting Notes** — Single-user reference records (metadata, attendees list, Markdown notes, action-item → Task extraction)
- **Milestones** — Lightweight date-bound checkpoints linked to projects
- **Deadlines & Priorities** — Reuses unified Task engine (dueAt, priority, estimate)

**Architectural note:** No deep nesting (Project → Epic → Story → Task). Flat-to-shallow: Project → Task + optional Milestone.

### 3. Personal (Only Explicitly Justified Features)
**Justified features only:**
- **Private Notes** — Encrypted (AES-256-GCM via Keystore), biometric-gated, titles searchable, bodies excluded from FTS
- **Personal Goals** — Lightweight goal tracking via Personal Projects + Tasks; Chelleh engine reserved for daily habits/routines
- **Habits / Routines** — Powered by existing Chelleh engine (40-day challenges, grace backfill, rollover evaluation)

**Deferred:** Finance tracking, health metrics, social features, speculative health trackers — no concrete user problem evidence.

---

## Seven Shared Horizontal Systems (Rule 1)

| System | Domain Coverage | Foundation | Phase 6 Extensions |
|--------|----------------|------------|-------------------|
| **Tasks** | Task entity + TaskService | Add `domain` enum (STUDY/WORK/PERSONAL), `contextId` (nullable FK to course/project/milestone) | Cross-domain queries, unified planning |
| **Notes** | — (new) | Rich text/Markdown, linkable to Task/Project/Course, AES-256-GCM encryption for private notes, biometric gate | Linking to Tasks/Projects/Courses, action-item extraction |
| **Calendar** | Jalali + Sessions | Domain filters (Study/Work/Personal), work/personal events, meeting metadata | Unified view, drag-to-reschedule |
| **Goals/Habits** | Chelleh engine | Generic goal framework: daily habits (Chelleh) + milestone goals (Personal Projects) | Cross-domain goal dashboard |
| **Projects** | — (new) | Flat containers (Project → Task + optional Milestone) | Work projects + Personal projects + Study projects |
| **Search** | — (new) | Cross-domain FTS, domain filters | Private note bodies excluded from FTS |
| **Daily Overview** | TodayScreen + WeeklyReport | Unified timeline (Study/Work/Personal), domain filters, habit checks | Aggregated briefing, AI daily digest |

---

## Architectural Pillars (from Tech Debt Mitigations)

| Pillar | Source | Phase 2 Commitment |
|--------|--------|-------------------|
| **Repository Layer for All Entities** | DEBT-ARCH-1, BUG-014/018 | All 20 tables get a Repository before Phase 3; no direct DAO writes from UI/AI/WebRemote |
| **Idempotent Lifecycle** | BUG-005, FEEDBACK-001 #3 | No silent data mutations on cold start; `evaluateAll()` moved to explicit user action or scheduled with notice |
| **Repository Pattern for WebRemote** | BUG-014, DECISION-002 | WebRemote writes through Services/Repositories, never DAOs directly |
| **Safe-by-Default WebRemote** | DECISION-002, BUG-018 | localhost-only bind, TLS for LAN, per-source rate limiting, Host validation |
| **Unified Task Entity** | PD-001 | Single `tasks` table with `domain` enum (STUDY/WORK/PERSONAL) + nullable `contextId` |
| **Chelleh as Generic Goal Engine** | PD-002 | Habit streaks (Chelleh) + Milestone goals (Personal Projects) |
| **AI = Assistive Organizer Only** | PD-003 | Local NL parse, daily briefing, confirm-gated task creation; no proactive/autonomous actions |
| **Idempotent Launch** | PD-007, FEEDBACK-001 #3 | No silent data mutations on cold start; `evaluateAll()` requires explicit trigger |

---

## Phase 6 MVP Scope (Aggressively Pruned)

**🟢 Phase 6 Core MVP (Must Ship):**
- Unified Navigation Shell: 3 Domain contexts + Shared Today Hub
- Unified Tasks: Single table, domain tagging, course/project FKs
- Daily Overview (Today Hub): Aggregates today's Study/Work/Personal
- Study Vertical: Preserved intact (Courses, Exams, Vocab, Study sessions)
- Work Vertical: Projects, Work Tasks, Deadlines, Meeting Notes (action-item extraction)
- Personal Vertical: Personal Tasks, Private Notes, Habit tracking (Chelleh)
- AI Organizer: Local NL parser, daily digest, confirm-gated task creation

**🟡 Phase 7+ (Explicitly Deferred):**
- Gantt / Timeline dependency charts
- Rich-text media attachments (images/audio in notes)
- Cloud / Multi-device sync (manual JSON export/import only)
- Predictive workload / burnout analytics
- Complex habit variations (non-daily schedules)

---

## Design Principles

1. **Offline-first, local-only** — No cloud dependency; manual JSON export/import for backup
2. **Persian-first RTL** — Forced RTL layout, Persian digits, Jalali calendar, audit_strings.py compliance
3. **Single source of truth** — One Task table, one Calendar, one Notes system, one Habit engine
4. **Safe-by-default** — WebRemote localhost-only, TLS for LAN, biometric-gated private notes
4. **Idempotent** — No silent mutations on launch; explicit user triggers for mutations
5. **Testable** — Repository layer enables unit testing; acceptance criteria in specs

---

## Success Metrics (Phase 6 MVP)

| Metric | Target |
|--------|--------|
| Unified Task queries | < 50 ms (host-side) |
| Cold start (with permission) | < 1.2 s |
| Daily Overview render | < 100 ms |
| Chelleh rollover evaluation | On-demand, < 200 ms |
| Private note encrypt/decrypt | < 50 ms |
| Zero FATAL across device test window | Verified |