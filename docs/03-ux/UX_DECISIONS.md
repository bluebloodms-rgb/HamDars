# HamDars — UX_DECISIONS.md (Phase 3 UX Gate)

> Binding UX decisions for the Life OS redesign. Each entry records what was decided, why, and links to traceability.

---

## Decision Registry

| ID | Decision | Rationale | Status | Traceability |
|----|----------|-----------|--------|--------------|
| **UXD-001** | **Global Navigation Model:** 4-item Bottom Nav (Today, Tasks, Calendar, More) + Domain Switcher in Today Hub header | Accommodates 3 domains + shared Today Hub without clutter; avoids BUG-003/004; Today Hub is highest-frequency screen | ACCEPTED | BUG-003, BUG-004; PD-001, PD-006; FEATURE_MAP.md (Navigation) |
| **UXD-002** | **Modal/Sheet Consolidation:** Single `HamSheet` component replaces FormKit.FormSheet, HamSheet (old), ModalBottomSheet, AlertDialog (simple) | Solves BUG-011 (4 fragmented mechanisms); single canonical pattern reduces cognitive load & maintenance | ACCEPTED | BUG-011; DEBT-UI-3; PRODUCT_DECISIONS.md |
| **UXD-003** | **Backstack Contract:** Hub routes preserve state (`saveState=true`); child routes pop to parent; tab re-select = scroll top + refresh; Bug-003 fix via `popUpTo(more){inclusive=true}` | Solves BUG-003 (More tab stranded) & BUG-004 (no tab selected on child routes) | ACCEPTED | BUG-003, BUG-004; PRODUCT_DECISIONS.md |
| **UXD-003b** | **Tab Selection Logic:** `currentRoute.startsWith(tab.route)` prefix match — not exact string match | Fixes BUG-004 (no tab highlighted on child routes); enables domain-filtered tabs | ACCEPTED | BUG-004; INFORMATION_ARCHITECTURE.md §3.3 |
| **UXD-004** | **Accessibility Standard:** 48dp minimum touch targets; mandatory `contentDescription` for all interactive elements; `LiveRegion` for async results (planner toast, backup result, AI advisor); TalkBack traversal order = visual order (RTL) | Solves DEBT-UI-7; accessibility audit gaps; TalkBack walk required | ACCEPTED | DEBT-UI-7; BUG_TRIAGE.md (accessibility); INFORMATION_ARCHITECTURE.md §6 |
| **UXD-005** | **State Feedback Contract:** Empty = `HamEmptyState` (icon + message + CTA); Loading = `HamSkeleton` (shape-matched shimmer); Error = Banner + Retry action; Priority: Empty > Loading > Error > Content | Solves BUG-008 (loading flag never read), DEBT-UI-4 (inconsistent states); standardized across all 24 destinations | ACCEPTED | BUG-008; DEBT-UI-4; UX_CONTRACT.md §2 |
| **UXD-006** | **Sheet Contract:** Single `HamSheet` component (replaces FormKit.FormSheet, HamSheet-old, ModalBottomSheet, AlertDialog-simple); Full-screen Dialog for immersive tasks (Task Form, Meeting Note); Dismissal: swipe down, backdrop tap, back button | Solves BUG-011 (4 fragmented mechanisms); single canonical pattern | ACCEPTED | BUG-011; DEBT-UI-3; UX_CONTRACT.md §3 |
| **UXD-007** | **RTL Contract:** Forced RTL (`LocalLayoutDirection.Rtl`); `Vazirmatn` font family; Persian digits display (`toPersianDigits`), parse (`toLatinDigits`); `AutoMirrored` icons; start/end padding/margin | Persian-first RTL mandate (PD-004, PD-010); audit_strings.py compliance | ACCEPTED | PD-004, PD-010; INFORMATION_ARCHITECTURE.md §6; UX_CONTRACT.md §6 |
| **UXD-008** | **Motion Tokens:** Single `HamMotion` system (deprecate `core/format/Motion`); 180ms standard, 300ms emphasized, spring 0.78/520; migrate 35 raw `tween`/`spring` literals | Solves DEBT-UI-1 (two token systems + 35 raw literals); single source of truth | ACCEPTED | DEBT-UI-1, BUG-010; UX_CONTRACT.md |
| **UXD-009** | **Loading Skeletons:** `HamSkeleton` matching content shape for ALL async surfaces (Today Hub, Tasks, Calendar, Course Detail, Vocab Deck, Meeting Notes) | Solves BUG-008 (loading flag never read), DEBT-UI-4 (5/24 destinations had loading); shape-matched shimmer | ACCEPTED | BUG-008; DEBT-UI-4; UX_CONTRACT.md §2.1 |
| **UXD-010** | **Touch Target Minimum:** 48×48dp for all interactive elements; `Modifier.minimumInteractiveComponentSize()` enforcement; TalkBack traversal order = visual order (RTL) | Accessibility baseline; DEBT-UI-7; Material 3 compliance | ACCEPTED | DEBT-UI-7; INFORMATION_ARCHITECTURE.md §6 |
| **UXD-011** | **Form Input Contract:** Inline validation on blur+submit; auto-focus first field; IME `next`/`done` handling; Persian digits `toLatinDigits()` before parse; Jalali date picker | Consistent input behavior; Persian-first input | ACCEPTED | UX_CONTRACT.md §4; PD-004 |

---

## Decision Traceability Matrix

| Decision | INFORMATION_ARCHITECTURE | USER_FLOWS | UX_CONTRACT | PRODUCT_DECISIONS | BUG_TRIAGE | TECH_DEBT |
|----------|-------------------------|------------|-------------|-------------------|------------|-----------|
| UXD-001 | §1, §5 | Flow 1,5 | §3.1 | PD-001, PD-006 | BUG-003, 004 | — |
| UXD-002 | — | Flow 2,3,5 | §3 | — | BUG-011 | DEBT-UI-3 |
| UXD-003 | §3.3, §3.4 | All flows | §1 | — | BUG-003, 004 | — |
| UXD-003b | §3.3 | All flows | §1 | — | BUG-004 | — |
| UXD-004 | §6 | All flows | §5 | PD-004, PD-010 | — | DEBT-UI-7 |
| UXD-005 | — | All flows | §2 | — | BUG-008 | DEBT-UI-4 |
| UXD-006 | — | Flow 2,3,5 | §3 | — | BUG-011 | DEBT-UI-3 |
| UXD-007 | §6 | All flows | §6 | PD-004, PD-010 | — | — |
| UXD-008 | — | All flows | — | — | BUG-010 | DEBT-UI-1 |
| UXD-009 | — | All flows | §2.1 | — | BUG-008 | DEBT-UI-4 |
| UXD-010 | — | All flows | §5 | — | — | DEBT-UI-7 |
| UXD-011 | — | Flow 2 | §4 | PD-004 | — | — |

---

## Architectural Trade-offs Documented

| Decision | Trade-off | Accepted Because |
|----------|-----------|------------------|
| **4-item Bottom Nav + Domain Switcher** | Domain switching requires extra tap vs. 5 explicit tabs | Keeps bottom nav uncluttered; Today Hub is primary; domain switch is secondary |
| **Single `HamSheet`** | Less flexibility than specialized components | Eliminates BUG-011 fragmentation; single maintenance point; consistent UX |
| **Prefix-match tab selection** | Slightly more complex logic | Fixes BUG-004 elegantly; works for any depth of child routes |
| **48dp touch targets** | Slightly larger UI elements | Accessibility compliance; Material 3 baseline; Touch exploration reliability |
| **Loading skeletons everywhere** | More design/dev effort per screen | Eliminates BUG-008; consistent perceived performance; trust |
| **RTL forced + Persian digits** | Extra conversion logic | Product mandate; audit_strings.py enforcement; cultural fit |
| **Single `HamMotion` system** | Migration of 35 raw literals | Single source of truth; auditability; design system integrity |
| **Idempotent launch** | User must manually trigger rollover | Prevents BUG-005 silent mutations; explicit user control |
| **Prefix-match tab selection** | `startsWith` slightly more expensive than `==` | Negligible perf; solves BUG-004 completely |

---

## Open Items (Resolved in Phase 2)

| Item | Resolution |
|------|------------|
| Meeting Notes: Multi-user? | Single-user only (offline-first mandate) |
| Projects hierarchy | Flat-to-shallow (Project → Task + optional Milestone) |
| Personal Goals | Split: Chelleh for streaks + Personal Projects for milestone goals |
| Private Notes encryption | AES-256-GCM + BiometricPrompt; titles in FTS, bodies excluded |
| MVP Scope | Aggressively pruned: 7 core items; Phase 7+ explicitly deferred |

---

## Approval

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Product Owner | — | 2026-10-14 | Pending |

---

## Decision Log Format (for future entries)

```markdown
## UXD-XXX — <Short Title>

**Date:** YYYY-MM-DD  
**Status:** ACCEPTED | PROVISIONAL | REJECTED  
**Owner:** Product Owner  

**Decision:** <One-sentence decision statement>

**Rationale:**
- <Bullet points>

**Trade-offs:**
- <Accepted trade-offs>

**Traceability:**
- INFORMATION_ARCHITECTURE.md: <Section>
- USER_FLOWS.md: <Flow IDs>
- UX_CONTRACT.md: <Section>
- PRODUCT_DECISIONS.md: <PD-XXX>
- BUG_TRIAGE.md: <BUG-XXX>
- TECH_DEBT.md: <DEBT-XXX>
```

---

*Generated as part of Phase 3 UX Gate per AI_HANDOFF.md §8*