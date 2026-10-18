# Phase 6 Slice 3: Unified Data Layer & Tasks - Implementation Plan

## Objective
Implement Room database migration v6→v7, unified TaskRepository, and updated TasksScreen with domain filters and HamSheet-based creation modal.

## Context
- Current database version: 6 → Target: 7
- Slice 2 (Navigation Shell & Today Hub) completed at commit 83e8c39
- Domain values from strings.xml: "همه" (All), "تحصیل" (Study), "کار" (Work), "شخصی" (Personal)
- HamSheet component exists at `ui/kit/ham/HamSheet.kt`

## Required Changes

### 1. Database Schema & Migration (v6 → v7)

#### New/Modified Entities (data/db/)
- **Task.kt** (TaskEntities.kt): Add `domain: String?`, `projectId: Long?`, `milestoneId: Long?` columns
  - Note: `estimateMinutes` already exists (not `estimatedMinutes`)
- **WorkProject.kt** (new): `id`, `name`, `domain`, `color`, `createdAt`
- **Milestone.kt** (new): `id`, `projectId`, `name`, `targetDate`, `status`, `createdAt`
- **MeetingNote.kt** (new): `id`, `projectId`, `milestoneId?`, `title`, `content`, `isPrivate`, `domain`, `createdAt`

#### MIGRATION_6_7 (Migrations.kt)
- ALTER TABLE `tasks` ADD COLUMN `domain` TEXT
- ALTER TABLE `tasks` ADD COLUMN `projectId` INTEGER
- ALTER TABLE `tasks` ADD COLUMN `milestoneId` INTEGER
- CREATE TABLE `work_projects` (id PK, name, domain, color, createdAt)
- CREATE TABLE `milestones` (id PK, projectId FK, name, targetDate, status, createdAt)
- CREATE TABLE `meeting_notes` (id PK, projectId FK, milestoneId FK nullable, title, content, isPrivate, domain, createdAt)
- Add indices for foreign keys

#### HamdarsDatabase.kt
- Bump version from 6 to 7
- Add new entities to entities list
- Add DAO abstract methods for new entities

### 2. DAOs (TaskDaos.kt)
- Add `WorkProjectDao`, `MilestoneDao`, `MeetingNoteDao`
- Add domain-filtered queries to TaskDao: `observeByDomain(domain)`, etc.

### 3. TaskRepository (data/repo/TaskRepository.kt) - NEW FILE
- Single mutation point for all task operations (create, update, delete, setStatus)
- Inject TaskDao, WorkProjectDao, MilestoneDao, MeetingNoteDao, AppClock, TaskReminderSink
- Methods: createTask, updateTask, deleteTask, setStatus, createWorkProject, updateWorkProject, etc.
- Validation in service layer (not ViewModel)

### 4. TasksScreen Updates (ui/screens/TasksScreen.kt)
- Add domain filter chips (همه / تحصیل / کار / شخصی)
- Replace TaskFormDialog with HamSheet-based creation modal
- Keep existing functionality: QuickAddBar, status/type/course filters, swipe-to-done
- Update TasksViewModel to use TaskRepository

### 5. String Resources (res/values/strings.xml)
- Add Persian strings for new UI elements:
  - Domain labels: domain_study, domain_work, domain_personal
  - Work project / milestone / meeting note labels
  - Form field labels

### 6. Validation
- Run: `./gradlew :app:testDebugUnitTest :app:assembleDebug --offline`
- Run: `./gradlew :app:assembleRelease --offline`
- Run: `python3 tooling/audit_strings.py` (must exit 0)
- Install and verify no FATAL logs

## Dependencies & Order
1. Database schema + migration (foundation)
2. DAOs for new entities
3. TaskRepository
4. TasksScreen + ViewModel updates
5. String resources
6. Full build verification

## Risks
- Migration SQL must match Room's TableInfo exactly (no DEFAULT clauses for Kotlin defaults)
- AppClock grep must remain clean
- RTL layout must be verified with mockup
- HamSheet integration follows existing patterns (VocabDeckScreen, ModelPickerSheet)

## Open Questions
- None — all decisions resolved from existing codebase patterns