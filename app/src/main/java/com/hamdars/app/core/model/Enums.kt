package com.hamdars.app.core.model

/** Session kinds. */
enum class SessionType { LECTURE, LAB, TUTORIAL }

/** Task kinds. */
enum class TaskType { ASSIGNMENT, LAB_REPORT, EXAM_PREP, PROJECT, OTHER }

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
enum class StudySource { POMODORO, MANUAL }
