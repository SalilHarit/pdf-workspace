package org.codeforgelabs.pdfworkspace.core.jobs

/**
 * State machine representing durable job execution states (docs/03-architecture.md).
 */
enum class JobState {
    QUEUED,
    RUNNING,
    PAUSED,
    INTERRUPTED,
    PARTIAL,
    FAILED,
    CANCELLED,
    COMPLETED;

    /**
     * Validates whether transition from `this` to [target] state is permitted.
     */
    fun canTransitionTo(target: JobState): Boolean = when (this) {
        QUEUED -> target in setOf(RUNNING, CANCELLED)
        RUNNING -> target in setOf(PAUSED, INTERRUPTED, PARTIAL, FAILED, CANCELLED, COMPLETED)
        PAUSED -> target in setOf(RUNNING, CANCELLED)
        INTERRUPTED -> target in setOf(RUNNING, CANCELLED, FAILED)
        PARTIAL -> target in setOf(RUNNING, COMPLETED, CANCELLED)
        FAILED -> false // Terminal unless re-enqueued as new job
        CANCELLED -> false // Terminal
        COMPLETED -> false // Terminal
    }
}

/**
 * Journaling phases for durable file operations.
 */
enum class JournalPhase {
    INTENT,
    STAGED,
    COMMITTED,
    FINALIZED;

    /**
     * Determines the recovery action required if app crashed during this phase.
     */
    fun recoveryAction(): RecoveryAction = when (this) {
        INTENT -> RecoveryAction.DISCARD_STAGING_RETRY_INTENT
        STAGED -> RecoveryAction.VERIFY_STAGING_AND_COMMIT
        COMMITTED -> RecoveryAction.VERIFY_DESTINATION_THEN_DELETE_SOURCE_AND_FINALIZE
        FINALIZED -> RecoveryAction.NO_ACTION_REQUIRED
    }
}

enum class RecoveryAction {
    DISCARD_STAGING_RETRY_INTENT,
    VERIFY_STAGING_AND_COMMIT,
    VERIFY_DESTINATION_THEN_DELETE_SOURCE_AND_FINALIZE,
    NO_ACTION_REQUIRED,
}
