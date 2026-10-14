# HamDars — PRODUCT_DECISIONS.md (Phase 2 Product Gate)

> Binding product decisions for the Life OS transition. Each entry records what was decided, why, and links to traceability.

---

## Decision Registry

| ID | Decision | Rationale | Status | Traceability |
|----|----------|-----------|--------|--------------|
| **PD-001** | **Single Task entity with typed Foreign Keys** — `domain` enum (STUDY/WORK/PERSONAL) NOT NULL + nullable `courseId` (FK→courses), `projectId` (FK→work_projects), `milestoneId` (FK→milestones), all `ON DELETE SET NULL`; `domain` indexed | Reuses existing Task entity; preserves SQLite referential integrity; eliminates orphans on course/project deletion; enables indexed cross-domain daily queries | ACCEPTED | FEATURE_MAP.md (F-002, W-002, P-001, P-002); PERSONAS.md (all 3); DECISIONS.md (DECISION-004) |
| **PD-002** | **Chelleh engine extended as generic Goal framework** — Habit streaks (Chelleh 40-day) + Milestone goals (Personal Projects) | Reuses proven 40-day engine; avoids duplicate habit logic; milestone goals modeled as Personal Projects with tasks | ACCEPTED | FEATURE_MAP.md (F-008, P-002, P-003); PERSONAS.md (all 3); BUG-005 fix |
| **PD-003** | **AI role = Assistive Organizer only** — Local rule-based NL parsing, daily digest briefing, confirm-gated task creation. No proactive/autonomous actions. | Current implementation scope is well-tested (247 tests); no autonomous actions without explicit user confirmation; aligns with offline-first mandate | ACCEPTED | FEATURE_MAP.md (F-014, F-015); PERSONAS.md (AI briefing + NL parse); AI_HANDOFF.md |
| **PD-004** | **Planner button label = «چیدن برنامه هفته»** (BUG-002 resolution) | Persian wording eliminates ambiguity between "run weekly planner" (write) and "navigate to timetable" (read) | ACCEPTED | BUG-002; BUG_TRIAGE.md; UI spec |
| **PD-005** | **WebRemote: Safe-by-default posture** — localhost-only bind; TLS required for LAN; Host header validation; per-source rate limiting; service-layer deletes | BUG-018 HIGH risk; opt-in toggle + bearer token insufficient; cleartext LAN exposure unacceptable | PROVISIONAL (owner call) | DECISION-002; BUG-018; DEBT-NET-1; BUG-014 |
| **PD-006** | **Repository layer for ALL entities — Architecture spec (Phase 5), Implementation (Phase 6)** — No repository or feature implementation code will be written before Phase 6. Phases 3 (UX/IA), 4 (Visual/tldraw), and 5 (Tech Architecture) remain strictly design, contract, and architecture gates. | DEBT-ARCH-1: 5 tables have no service; WebRemote writes DAOs directly (BUG-014); Validation must live in Services. Architecture specification deliverable for Phase 5, implementation for Phase 6. | ACCEPTED | DEBT-ARCH-1; BUG-014; BUG-018; DECISION-002 |
| **PD-007** | **Idempotent launch: No silent data mutations** — `chellehService.evaluateAll()` requires explicit user trigger or scheduled with notification; no silent mutations on cold start | BUG-005: cold start silently mutates growth-habit data; FEEDBACK-001 #3; breaks debugging trust | ACCEPTED | BUG-005; FEEDBACK-001 #3; BUG-005 fix |
| **PD-008** | **Repository pattern for WebRemote** — WebRemote writes through Services/Repositories, never DAOs directly | BUG-014: AGENTS.md DAO invariant false for WebRemote (9 direct DAO writes); DECISION-002 | ACCEPTED | BUG-014; DECISION-002; DEBT-ARCH-1 |
| **PD-009** | **Notes system: Encrypted, linkable, FTS-aware** — AES-256-GCM via Keystore, biometric gate, titles/dates in FTS, bodies excluded from FTS when `isPrivate=true` | Threat model: casual physical snooping; Keystore AES-256-GCM + BiometricPrompt; titles/dates in FTS, bodies excluded | ACCEPTED | FEATURE_MAP.md (P-001); PERSONAS.md (all 3); Threat model |
| **PD-010** | **Notes system: Encrypted, linkable, FTS-aware** — AES-256-GCM via Keystore, biometric gate, titles/dates in FTS, bodies excluded from FTS when `isPrivate=true` | Threat model: casual physical snooping; Keystore AES-256-GCM + BiometricPrompt; titles/dates in FTS, bodies excluded | ACCEPTED | FEATURE_MAP.md (P-001); PERSONAS.md (all 3); Threat model |

---

## Decision Traceability Matrix

| Decision | FEATURE_MAP | PERSONAS | BUG_TRIAGE | TECH_DEBT | DECISIONS.md |
|----------|-------------|----------|------------|-----------|--------------|
| PD-001 | Tasks shared system, W-002, P-001 | All 3 personas | — | DEBT-ARCH-1 | DECISION-004 |
| PD-002 | F-008, P-002, P-003 | All 3 personas | BUG-005 | — | DECISION-005 |
| PD-003 | F-014, F-015, AI Assistant | All 3 personas | — | DEBT-ARCH-2 | DECISION-006 |
| PD-004 | F-005 | Persona 1, 3 | BUG-002 | — | DECISION-007 |
| PD-005 | F-018, WebRemote | All (security) | BUG-018 | DEBT-NET-1 | DECISION-008 |
| PD-006 | All (architectural) | All (reliability) | BUG-014 | DEBT-ARCH-1 | DECISION-009 |
| PD-007 | F-008, P-003 | All (trust) | BUG-005 | DEBT-DATA-1 | DECISION-010 |
| PD-008 | F-018, WebRemote | All (security) | BUG-014 | DEBT-ARCH-1 | DECISION-011 |
| PD-009 | P-001, Notes shared | All 3 personas | — | DEBT-ARCH-1 | DECISION-013 |
| PD-010 | P-001, Notes shared | All 3 personas | — | DEBT-ARCH-1 | DECISION-013 |

---

## Architectural Trade-offs Documented

| Decision | Trade-off | Accepted Because |
|----------|-----------|------------------|
| **Single Task entity with typed FKs** | All domains share columns; requires nullable FKs per domain | Preserves SQLite referential integrity; eliminates orphans on course/project deletion; enables indexed cross-domain daily queries |
| **Chelleh for streaks only** | Milestone goals need separate model (Personal Projects) | Chelleh verified for 40-day streaks; forcing all goals into 40-day container is artificial |
| **AI = Assistive only** | No proactive scheduling, no burnout prediction, no autonomous re-planning | Offline-first mandate; no cloud inference; confirm-gated agent already implemented |
| **Private Notes FTS exclusion** | Bodies not searchable | AES-256-GCM encryption makes FTS impossible; titles/dates remain searchable |
| **Flat-to-shallow Projects** | No deep nesting (Epic → Story → Task) | Mobile UX friction; recursive Room queries; Jira-style bloat rejected |
| **WebRemote localhost-only** | No LAN access without TLS cert | Cleartext LAN exposure (BUG-018) unacceptable; opt-in + token insufficient |
| **Idempotent launch** | `evaluateAll()` requires explicit trigger | Silent mutations break debugging trust; BUG-005 observed 3× in Phase 1 |
| **Repository layer: Architecture spec (Phase 5), Implementation (Phase 6)** | No implementation code before Phase 6; Phases 3-5 remain design/contract/architecture gates | DEBT-ARCH-1: 5 tables no service; WebRemote bypasses validation; Architecture spec in Phase 5, impl in Phase 6 |

---

## Owner Calls Resolved (Phase 2 Input)

| Issue | Resolution | Source |
|-------|------------|--------|
| Meeting Notes: Multi-user? | **Single-user only** — offline-first mandate prohibits sync infrastructure | Owner confirmation |
| Projects hierarchy | **Flat-to-shallow** (Project → Task + optional Milestone) | Owner adjustment |
| Personal Goals | **Split**: Chelleh for streaks + Personal Projects for milestone goals | Owner adjustment |
| Private Notes encryption | **AES-256-GCM + BiometricPrompt**; titles in FTS, bodies excluded | Owner confirmation with trade-off |
| MVP Scope | **Aggressively pruned**: Core MVP = 7 items; Phase 7+ explicitly deferred | Owner adjustment |

---

## Phase 6 MVP Scope (Binding)

### 🟢 Must Ship (Core MVP)
1. **Unified Navigation Shell** — 3 Domain contexts + Shared Today Hub
2. **Unified Tasks** — Single table, domain tagging, course/project/milestone FKs
3. **Daily Overview (Today Hub)** — Aggregates Study/Work/Personal
3. **Study Vertical** — Preserved intact (Courses, Exams, Vocab, Study sessions)
4. **Work Vertical** — Projects, Work Tasks, Deadlines, Meeting Notes
4. **Personal Vertical** — Personal Tasks, Private Notes, Habits (Chelleh)
5. **AI Organizer** — Local NL parser, daily digest, confirm-gated task creation

### 🟡 Phase 7+ (Explicitly Deferred)
- Gantt / Timeline dependency charts
- Rich-text media attachments (images/audio)
- Cloud / Multi-device sync
- Predictive workload / burnout analytics
- Complex habit variations

---

## Decision Log Format (for future entries)

```markdown
## DECISION-XXX — <Short Title>

**Date:** YYYY-MM-DD  
**Status:** ACCEPTED | PROVISIONAL | REJECTED  
**Owner:** Product Owner  

**Decision:** <One-sentence decision statement>

**Rationale:**
- <Bullet points>

**Trade-offs:**
- <Accepted trade-offs>

**Traceability:**
- FEATURE_MAP.md: <Feature IDs>
- PERSONAS.md: <Persona IDs>
- BUG_TRIAGE.md: <BUG-XXX>
- TECH_DEBT.md: <DEBT-XXX>
- DECISIONS.md: <DECISION-XXX>
```

---

## Approval

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Product Owner | — | 2026-10-13 | Pending |

---

*Generated as part of Phase 2 Product Gate per AI_HANDOFF.md §8*