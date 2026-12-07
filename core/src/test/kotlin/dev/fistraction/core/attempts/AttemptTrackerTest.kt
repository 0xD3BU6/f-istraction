package dev.fistraction.core.attempts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

private val t0 = Instant.parse("2026-01-01T10:00:00Z")

class AttemptTrackerTest {
    private val tracker = AttemptTracker()

    @Test fun `counts separate attempts and folds bursts within the debounce window`() {
        assertEquals(1, tracker.record(1, "insta", t0).record.count)
        val burst = tracker.record(1, "insta", t0.plusMillis(800))
        assertFalse(burst.counted)
        assertEquals(1, burst.record.count)
        val second = tracker.record(1, "insta", t0.plusSeconds(5))
        assertTrue(second.counted)
        assertEquals(2, second.record.count)
    }

    @Test fun `counters are per app and per session`() {
        tracker.record(1, "insta", t0)
        tracker.record(1, "insta", t0.plusSeconds(10))
        assertEquals(1, tracker.record(1, "reddit", t0.plusSeconds(10)).record.count)
        assertEquals(1, tracker.record(2, "insta", t0.plusSeconds(20)).record.count)
    }

    @Test fun `seeding restores counts after process death and keeps the highest`() {
        tracker.seed(listOf(AttemptRecord(1, "insta", 3, t0), AttemptRecord(1, "insta", 2, t0)))
        assertEquals(4, tracker.record(1, "insta", t0.plusSeconds(10)).record.count)
    }

    @Test fun `retainSessions resets counters of ended sessions`() {
        tracker.record(1, "insta", t0)
        tracker.retainSessions(emptySet())
        assertEquals(1, tracker.record(1, "insta", t0.plusSeconds(10)).record.count)
    }
}

class EscalationConfigTest {
    @Test fun `default levels follow the brief`() {
        val c = EscalationConfig()
        assertEquals(EscalationLevel.REMINDER, c.levelFor(1))
        assertEquals(EscalationLevel.PROMINENT, c.levelFor(2))
        assertEquals(EscalationLevel.PROMINENT, c.levelFor(3))
        assertEquals(EscalationLevel.DISTRACTION_FREE, c.levelFor(4))
        assertEquals(EscalationLevel.DISTRACTION_FREE, c.levelFor(50))
    }

    @Test fun `disabled escalation always shows the reminder`() {
        assertEquals(EscalationLevel.REMINDER, EscalationConfig(enabled = false).levelFor(10))
    }

    @Test fun `normalization keeps thresholds ordered and wait capped`() {
        val c = EscalationConfig(prominentFrom = 5, distractionFreeFrom = 2, waitSeconds = 999).normalized()
        assertEquals(5, c.prominentFrom)
        assertEquals(5, c.distractionFreeFrom)
        assertEquals(EscalationConfig.MAX_WAIT_SECONDS, c.waitSeconds)
        assertEquals(2, EscalationConfig(prominentFrom = 0).normalized().prominentFrom)
    }
}
