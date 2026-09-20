package com.hamdars.app.core.model

/** Session kinds. */
enum class SessionType { LECTURE, LAB, TUTORIAL }

/** Task kinds. EXAM = a dated event (no deadline alarms, no auto-plan). */
enum class TaskType { ASSIGNMENT, LAB_REPORT, EXAM_PREP, EXAM, PROJECT, OTHER }

/** Task priority. */
enum class TaskPriority { HIGH, MEDIUM, LOW }

/** Task lifecycle status. */
enum class TaskStatus { TODO, IN_PROGRESS, DONE }

/** Fixed (recurring) commitment kinds. */
enum class FixedKind { SLEEP, MEAL, COMMUTE, OTHER }

/** Where a plan chunk came from. */
enum class PlanSource { AUTO, MANUAL }

/** Plan chunk lifecycle. */
enum class PlanStatus { PLANNED, DONE, SKIPPED }

/** How study minutes were logged. */
enum class StudySource { POMODORO, MANUAL, VOCAB }

/** Metric kind of a growth habit (§17.1). */
enum class ChellehMetric { TIME, QUANTITY }

/** The three bite kinds (§17.1). SMALL is always available. */
enum class BiteKind { SMALL, SPECIAL, EMERGENCY }

/** Lifecycle of a single chelleh (40-day attempt). */
enum class ChellehStatus { ACTIVE, COMPLETED, FAILED }

/** Lifecycle of a growth habit. */
enum class GrowthStatus { ACTIVE, GRADUATED, ARCHIVED }
