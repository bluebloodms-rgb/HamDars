package com.hamdars.app.core.pomodoro

/**
 * Whether a completed pomodoro work phase may write its `study_logs` row.
 *
 * ## Why this gate exists
 *
 * On 2026-09-28 an automated test session wrote **two** 25-minute `POMODORO` rows into
 * the owner's real study log. A work phase completed while nobody was using the app.
 * The existing protection was a *procedure* — start, `RESET_POMO`, then count the rows
 * — and it failed, because the count was verified at the wrong moments: each start was
 * followed by a RESET that read clean, and the rows appeared later anyway, from a phase
 * that ran out on its own. The count was never taken between the start and the
 * completion.
 *
 * So the guarantee is now **structural** rather than procedural: in a DEBUG build a work
 * phase that completes while the app is not in the foreground is refused, and says so
 * loudly. Release builds are untouched, because a real background pomodoro completing
 * is legitimate for a real user — the app's whole point is that you can start a timer
 * and put the phone down.
 *
 * The asymmetry is deliberate and is the whole point: **the environment that produced
 * the leak cannot produce it again.** Automation drives the app from a shell with the
 * screen off the user's hands; a person studying does not.
 *
 * ## Why foreground state and not "no input for the phase duration"
 *
 * Input-event timing was the stricter option and was rejected on evidence: a service
 * cannot observe input events without a privileged `InputEventReceiver`, so the signal
 * is not obtainable here. Foreground state is obtainable with no new dependency, and it
 * is what actually distinguishes the two cases in practice. If a stricter signal is ever
 * wired up, add it as a second condition here rather than replacing this one — the
 * function is the single decision point, and the tests are the contract.
 */
enum class StudyLogOutcome {
    /** Write the row. */
    WRITE,

    /**
     * Refuse the row, loudly. Only reachable in a DEBUG build — that is what makes the
     * guard safe to ship in the same source set as production behaviour.
     */
    SUPPRESS_UNATTENDED,
}

/**
 * The decision, pure and free of Android types so it can be unit-tested with injected
 * inputs (the alternative — a test needing a running app — is why the original rule had
 * no test at all).
 *
 * @param debugBuild `BuildConfig.DEBUG`. False in release, which is the only thing that
 *   makes [StudyLogOutcome.SUPPRESS_UNATTENDED] reachable.
 * @param inForeground whether any activity of this process is currently started.
 * @param minutes the minutes the row would carry, for the log message.
 * @param phaseId identifies the cycle, for the log message and the diagnostic counter.
 */
fun decideStudyLog(
    debugBuild: Boolean,
    inForeground: Boolean,
    minutes: Int,
    phaseId: Int,
): StudyLogOutcome =
    if (debugBuild && !inForeground) {
        StudyLogOutcome.SUPPRESS_UNATTENDED
    } else {
        StudyLogOutcome.WRITE
    }

/** The single warning line the guard emits, worded so a test can grep for it. */
fun studyLogSuppressedWarning(minutes: Int, phaseId: Int): String =
    "HamDarsStudyLog: SUPPRESSED an unattended pomodoro completion — " +
        "phase=$phaseId minutes=$minutes. This is a DEBUG-build guard: the app was not in " +
        "the foreground, so no row was written. If you meant to log this session, put the " +
        "app in the foreground and re-run, or arm the guard with " +
        "adb shell am broadcast -n com.hamdars.app/.debug.PomodoroDebugReceiver " +
        "-a com.hamdars.app.ARM_STUDYLOG"
