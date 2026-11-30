package org.codeforgelabs.pdfworkspace.core.jobs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for JobState machine transitions and Journal recovery actions.
 */
class JobStateTransitionTest {

    @Test
    fun testValidTransitionsFromQueued() {
        assertTrue(JobState.QUEUED.canTransitionTo(JobState.RUNNING))
        assertTrue(JobState.QUEUED.canTransitionTo(JobState.CANCELLED))
        assertFalse(JobState.QUEUED.canTransitionTo(JobState.COMPLETED))
    }

    @Test
    fun testValidTransitionsFromRunning() {
        assertTrue(JobState.RUNNING.canTransitionTo(JobState.PAUSED))
        assertTrue(JobState.RUNNING.canTransitionTo(JobState.INTERRUPTED))
        assertTrue(JobState.RUNNING.canTransitionTo(JobState.COMPLETED))
        assertTrue(JobState.RUNNING.canTransitionTo(JobState.FAILED))
        assertTrue(JobState.RUNNING.canTransitionTo(JobState.PARTIAL))
    }

    @Test
    fun testTerminalStatesCannotTransition() {
        for (target in JobState.values()) {
            assertFalse(JobState.COMPLETED.canTransitionTo(target))
            assertFalse(JobState.CANCELLED.canTransitionTo(target))
            assertFalse(JobState.FAILED.canTransitionTo(target))
        }
    }

    @Test
    fun testJournalPhaseRecoveryActionMapping() {
        assertEquals(RecoveryAction.DISCARD_STAGING_RETRY_INTENT, JournalPhase.INTENT.recoveryAction())
        assertEquals(RecoveryAction.VERIFY_STAGING_AND_COMMIT, JournalPhase.STAGED.recoveryAction())
        assertEquals(
            RecoveryAction.VERIFY_DESTINATION_THEN_DELETE_SOURCE_AND_FINALIZE,
            JournalPhase.COMMITTED.recoveryAction(),
        )
        assertEquals(RecoveryAction.NO_ACTION_REQUIRED, JournalPhase.FINALIZED.recoveryAction())
    }
}
