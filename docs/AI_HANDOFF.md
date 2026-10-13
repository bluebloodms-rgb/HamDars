# HamDars — AI Handoff / Project Brain

## 1. Project

HamDars is an existing Android application written in Kotlin.

The application currently focuses primarily on academic/student life.

The project is now being transformed into a broader personal life-management application.

The new product direction is:

> A unified Personal Life OS for managing Study + Work + Personal life.

The goal is NOT to simply add a "Work" tab to a study application.

The goal is to redesign the product architecture, UX, information architecture, and visual identity around a unified life-management concept while preserving useful existing functionality.

---

# 2. Core Product Vision

The application should help the user manage the important parts of their life from one place.

Primary contexts:

* Study
* Work
* Personal

These contexts should share common systems where appropriate instead of becoming three disconnected mini-apps.

Examples of shared systems:

* Tasks
* Notes
* Calendar
* Goals
* Projects
* Reminders
* Search
* Planning
* Daily overview

Examples of context-specific systems:

### Study

* Courses
* Exams
* Study sessions
* Assignments
* Academic planning

### Work

* Projects
* Project progress
* Work tasks
* Deadlines
* Milestones
* Meeting notes
* Action items
* Work progress
* Activity/history
* Important links/files where appropriate

### Personal

Personal-life functionality should be considered where useful, but should not be invented arbitrarily.

Any new feature must be justified by:

1. User problem
2. Concrete use case
3. Benefit
4. UX implications
5. Data-model implications
6. Implementation complexity
7. Whether it belongs in the product

Do not add features merely because they sound useful.

---

# 3. Major Objective

The current application should undergo a COMPLETE PRODUCT + UX + UI redesign.

Do NOT interpret the task as:

* changing colors
* changing a few cards
* adding rounded corners
* replacing icons
* polishing the existing screens

The desired result is a genuinely redesigned product.

The redesign must cover:

* Product structure
* Information architecture
* Navigation
* User flows
* Visual identity
* Design system
* Screen layouts
* Components
* Empty states
* Loading states
* Error states
* Dark mode
* Responsive behavior
* Accessibility
* Motion
* Interaction behavior

The design should feel intentional, modern, distinctive, and product-grade rather than like a generic AI-generated dashboard.

Use the installed frontend-design and frontend-design-premium principles when appropriate.

---

# 4. Important Existing Decision

The product should conceptually behave more like:

> Personal Life OS

than:

> Student Planner

Study and Work should be first-class contexts inside one coherent system.

A useful conceptual model is:

Life
├── Study
├── Work
└── Personal

with shared systems such as:

* Tasks
* Notes
* Calendar
* Goals
* Projects
* Daily/Weekly planning

This is a conceptual direction, not a final navigation decision.

The exact information architecture must be derived from the repository audit and UX analysis.

---

# 5. Work Domain

The Work domain needs genuine product design.

It should be investigated at least across:

## Work Dashboard

Possible information:

* Today's work
* Active projects
* Deadlines
* Pending tasks
* Recent notes
* Project progress
* Important upcoming events

## Work Projects

Potential structure:

* Overview
* Tasks
* Milestones
* Notes
* Deadlines
* Progress
* Activity/history
* Links/files where justified

## Work Tasks

Potential attributes:

* Project
* Status
* Priority
* Deadline
* Estimate
* Subtasks
* Notes
* Tags/context

## Work Notes

Potential use cases:

* Meeting notes
* Decisions
* Action items
* Technical notes
* Reference information

These are requirements to investigate, not permission to blindly implement every item.

---

# 6. Bug-Fixing Requirement

Before and during the redesign, the entire existing application must be aggressively audited and debugged.

Do not only look for obvious crashes.

Actively test:

* first launch
* returning user
* empty data
* large datasets
* invalid input
* repeated actions
* rapid tapping
* rapid navigation
* back navigation
* offline states
* slow network
* network failure
* database failure
* database migration
* process death
* background/foreground transitions
* configuration changes
* dark mode
* RTL
* large font sizes
* keyboard behavior
* loading states
* error states
* state restoration
* concurrency/race conditions

Every discovered bug must be documented.

Bug format:

BUG-ID
Severity
Area
Reproduction
Expected
Actual
Root cause
Fix
Regression test
Verification

Never report "fixed" without verification.

---

# 7. Development Philosophy

Do not perform a blind big-bang rewrite.

Use this sequence:

Audit
→ Product definition
→ UX architecture
→ Visual design
→ Technical architecture
→ Incremental implementation
→ QA
→ Visual QA
→ Performance
→ Release

Implementation should use vertical slices where practical.

Example:

Design System
→ Navigation
→ Home/Today
→ Tasks
→ Projects
→ Work
→ Study
→ remaining features

Each slice should be buildable and testable.

---

# 8. Mandatory Phase Gates

Do not silently move between phases.

Required gates:

## Audit Gate

No implementation.

Deliver:

* BASELINE
* AUDIT
* BUGS
* FEATURE INVENTORY
* TECH DEBT
* RISK REGISTER

## Product Gate

Deliver:

* PRODUCT_VISION
* PERSONAS
* FEATURE_MAP
* PRODUCT_DECISIONS

## UX Gate

Deliver:

* INFORMATION_ARCHITECTURE
* USER_FLOWS
* UX_CONTRACT
* UX_DECISIONS

## Visual Gate

Deliver:

* DESIGN
* DESIGN_SYSTEM
* SCREEN_INVENTORY
* VISUAL_DECISIONS
* tldraw designs

## Technical Gate

Deliver:

* ARCHITECTURE
* DATA_MODEL
* DOMAIN_MODEL
* TECH_DECISIONS
* IMPLEMENTATION_PLAN

Never implement major architectural work before this stage is sufficiently resolved.

---

# 9. tldraw

tldraw should be used as the visual design environment.

The intended pipeline is:

Product
→ UX
→ Design System
→ tldraw
→ Human review
→ implementation

Do not jump directly from requirements to Compose implementation.

Design important screens and important states before implementation.

At minimum consider:

* normal
* empty
* loading
* error
* populated
* dark mode
* long content
* important interaction states

The visual design should become an actual source of truth rather than a loose inspiration.

---

# 10. Feedback System

Feedback is versioned.

Use:

FEEDBACK-001
FEEDBACK-002
FEEDBACK-003
...

Every feedback item should be classified as:

🔴 BLOCKER
🟠 IMPORTANT
🟢 POLISH

Lifecycle:

OPEN
→ IN_PROGRESS
→ RESOLVED
→ VERIFIED

Never discard feedback silently.

Record important product/design/architecture decisions in DECISIONS.md.

---

# 11. External Reviewer Workflow

An external AI reviewer may be used for:

* Product review
* UX review
* UI review
* Design critique
* Architecture critique
* QA critique
* Screenshot analysis
* Feedback generation

The reviewer should NOT directly modify the code unless explicitly requested.

The reviewer produces actionable feedback for OpenCode.

Preferred interaction:

OpenCode
→ produces artifact
→ human reviews output
→ external AI reviews artifact
→ feedback generated
→ OpenCode implements approved changes

---

# 12. OpenCode Responsibilities

OpenCode is the primary implementation agent.

It should:

* inspect the repository before making assumptions
* preserve working functionality unless intentionally redesigned
* keep documentation synchronized
* create tests for important behavior
* verify fixes
* use shared components and design tokens
* avoid screen-local duplication
* verify the application after changes
* report actual results rather than assuming success

OpenCode must not silently skip unresolved blocker findings.

---

# 13. QA Philosophy

The application should be tested as if the QA engineer is actively trying to break it.

Required test categories include:

Functional
UI
Navigation
State
Database
Networking
Error recovery
Accessibility
Localization/RTL
Dark mode
Performance
Regression

Where practical, every important bug fix should gain a regression test.

---

# 14. Visual QA

The intended system is:

tldraw design
→ real Android implementation
→ emulator/device screenshot
→ visual comparison
→ feedback
→ correction

Review:

* hierarchy
* spacing
* typography
* alignment
* visual density
* component consistency
* iconography
* colors
* interaction states
* dark mode
* responsive layouts

---

# 15. Performance

After functionality and visual quality are stable, verify:

* startup
* navigation
* scrolling
* rendering
* jank
* recomposition
* allocations
* memory
* database latency
* network behavior
* background work
* APK size where relevant

Do not sacrifice correctness for micro-optimizations.

---

# 16. Source of Truth

Priority order:

1. Current user requirements
2. Verified product/domain requirements
3. Approved product decisions
4. Approved UX contract
5. Approved design system
6. Verified architecture decisions
7. Existing implementation as evidence
8. Agent assumptions

When two important sources conflict, surface the conflict instead of silently choosing one.

---

# 17. Current Strategic Goal

The desired end result is:

A polished, modern, distinctive Android application that unifies the user's academic and professional life in one coherent experience.

It should feel like one product.

Not:

"Study app + Work tab"

but:

"One personal operating system for managing an important person's life."

---

# 18. Current Workflow

The current project must proceed in this order:

PHASE 0
Baseline

PHASE 1
Deep Audit

PHASE 2
Product Definition

PHASE 3
UX / Information Architecture

PHASE 4
Visual Design / tldraw

PHASE 5
Technical Architecture

PHASE 6
Incremental Implementation

PHASE 7
Automated + Exploratory QA

PHASE 8
Visual QA

PHASE 9
Performance

PHASE 10
Release Candidate

A phase is not considered complete merely because files were created.

It must satisfy its acceptance criteria.

---

# 19. Important Instruction To The AI

You are joining an ongoing product-development process.

Do not assume that previous AI decisions are automatically correct.

Treat them as context and hypotheses.

Your first responsibility is to understand the repository and the current project state.

Do not immediately redesign or code.

First inspect the current state, identify contradictions, and determine what phase the project is actually in.

When uncertain:

* inspect evidence
* document assumptions
* avoid inventing facts
* preserve existing functionality until intentionally replaced
* do not make large irreversible changes without an explicit decision

The goal is quality, not speed.

---

# 20. Handoff Protocol

At the end of each phase, update:

* AI_HANDOFF.md
* relevant phase documents
* DECISIONS.md
* FEEDBACK_LOG.md

The handoff should always make it possible for a completely different AI to continue the project without reading old conversations.

## Phase 1 handoff note (2026-10-13)

Phase 1 Deep Audit executed per `docs/TODO.md` (commits `cd70275` → wrap).
Delivered: `docs/01-audit/BUG_TRIAGE.md` (21 filed: 1 closed/20 open + 5 new
findings), `docs/01-audit/AUDIT.md` (12 unknowns closed out, 13 risks
validated, first perf baseline), one authorised code fix (BUG-001, `d19b073`,
634/634 unit green), instrumented 15/15, owner moments 1.8/1.9 (key saved,
consent gate verified, reboot round-trip green; gateway = tier-policy 403,
paid `jev-1.13` reachable at 402 — awaiting owner funding, then set model +
re-test). Device left: gold data exact, model READY, mode REMOTE, 0 FATAL.
Open owner calls: BUG-002 wording, BUG-014/017/018 posture, jev funding,
TalkBack walk (needs Settings-UI consent). No DECISIONS.md/FEEDBACK_LOG.md
exist in this repo — decisions live in `docs/TODO.md` + `TEST_REPORT.md`.

END OF HANDOFF
