package dev.fistraction.core.enforce

import dev.fistraction.core.apps.EssentialPackages
import dev.fistraction.core.apps.ExemptionPolicy
import dev.fistraction.core.session.FocusSession
import dev.fistraction.core.session.SessionMode
import dev.fistraction.core.session.SessionManager
import dev.fistraction.core.session.SessionRepository
import dev.fistraction.core.session.StartResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

private val t0 = Instant.parse("2026-01-01T10:00:00Z")
private val policy = ExemptionPolicy(
    EssentialPackages(ownPackage = "dev.fistraction", phone = setOf("com.dialer")),
    userExempt = setOf("com.maps"),
)

private fun session(id: Long, pkgs: Set<String>, start: Instant, minutes: Long) =
    FocusSession(id, pkgs, start, start.plus(Duration.ofMinutes(minutes)))

class EnforcementEngineTest {
    private val insta = "com.instagram.android"

    @Test fun `blocks a package in an active session`() {
        val s = session(1, setOf(insta), t0, 60)
        assertEquals(Decision.Block(insta, s), EnforcementEngine.decide(insta, t0.plusSeconds(1), listOf(s), policy))
    }

    @Test fun `allows packages not in the session`() {
        val s = session(1, setOf(insta), t0, 60)
        assertEquals(Decision.Allow, EnforcementEngine.decide("com.reddit", t0, listOf(s), policy))
    }

    @Test fun `session end is exclusive and start is inclusive`() {
        val s = session(1, setOf(insta), t0, 60)
        assertTrue(EnforcementEngine.decide(insta, t0, listOf(s), policy) is Decision.Block)
        assertEquals(Decision.Allow, EnforcementEngine.decide(insta, s.endsAt, listOf(s), policy))
        assertEquals(Decision.Allow, EnforcementEngine.decide(insta, t0.minusMillis(1), listOf(s), policy))
    }

    @Test fun `essential and exempt apps are never blocked even if in a session`() {
        val s = session(1, setOf("com.dialer", "com.maps", "dev.fistraction"), t0, 60)
        listOf("com.dialer", "com.maps", "dev.fistraction").forEach {
            assertEquals(Decision.Allow, EnforcementEngine.decide(it, t0, listOf(s), policy))
        }
    }

    @Test fun `overlapping sessions report the one that ends last`() {
        val short = session(1, setOf(insta), t0, 30)
        val long = session(2, setOf(insta), t0, 90)
        assertEquals(Decision.Block(insta, long), EnforcementEngine.decide(insta, t0, listOf(short, long), policy))
    }
}

internal class FakeSessions : SessionRepository {
    val rows = MutableStateFlow<List<FocusSession>>(emptyList())
    private val keys = mutableSetOf<Pair<Long, String>>()
    override fun observeEndingAfter(since: Instant): Flow<List<FocusSession>> =
        rows.map { list -> list.filter { it.endsAt.isAfter(since) } }
    override fun observeAll(): Flow<List<FocusSession>> = rows
    override suspend fun insert(
        packages: Set<String>, startedAt: Instant, endsAt: Instant,
        mode: SessionMode, scheduleId: Long?, occurrenceKey: String?,
    ): Long? {
        if (scheduleId != null && occurrenceKey != null && !keys.add(scheduleId to occurrenceKey)) return null
        val id = rows.value.size + 1L
        rows.value = rows.value + FocusSession(id, packages, startedAt, endsAt, mode, scheduleId)
        return id
    }
    override suspend fun deleteUpcomingForSchedule(scheduleId: Long, now: Instant) {
        rows.value = rows.value.filterNot { it.scheduleId == scheduleId && it.startedAt.isAfter(now) }
    }
}

class SessionManagerTest {
    private var now = t0
    private val repo = FakeSessions()
    private val manager = SessionManager(repo) { now }

    @Test fun `starting a session persists timestamps and remaining time follows the clock`() = runTest {
        val started = manager.startCountdown(setOf("a"), Duration.ofMinutes(60)) as StartResult.Started
        assertEquals(t0.plus(Duration.ofMinutes(60)), started.session.endsAt)
        now = t0.plus(Duration.ofMinutes(18))
        assertEquals(Duration.ofMinutes(42), manager.activeNow().single().remaining(now))
        now = t0.plus(Duration.ofMinutes(60))
        assertTrue(manager.activeNow().isEmpty())
    }

    @Test fun `rejects empty app sets, bad durations and bad start times`() = runTest {
        assertEquals(StartResult.NoApps, manager.startCountdown(emptySet(), Duration.ofMinutes(5)))
        assertTrue(manager.startCountdown(setOf("a"), Duration.ofSeconds(30)) is StartResult.InvalidDuration)
        assertTrue(manager.startCountdown(setOf("a"), Duration.ofHours(25)) is StartResult.InvalidDuration)
        assertEquals(StartResult.InvalidStart, manager.startCountdown(setOf("a"), Duration.ofMinutes(5), startAt = t0.minusSeconds(3600)))
        assertEquals(StartResult.InvalidStart, manager.startCountdown(setOf("a"), Duration.ofMinutes(5), startAt = t0.plus(Duration.ofDays(8))))
        assertTrue(repo.rows.value.isEmpty())
    }

    @Test fun `a later start creates an upcoming session that is not active yet`() = runTest {
        val r = manager.startCountdown(setOf("a"), Duration.ofMinutes(30), SessionMode.STRICT, t0.plusSeconds(3600)) as StartResult.Started
        assertTrue(r.session.isUpcoming(now))
        assertTrue(manager.activeNow().isEmpty())
        now = t0.plusSeconds(3700)
        assertEquals(SessionMode.STRICT, manager.activeNow().single().mode)
    }

    @Test fun `history is kept after sessions end`() = runTest {
        manager.startCountdown(setOf("a"), Duration.ofMinutes(10))
        now = t0.plus(Duration.ofDays(3))
        manager.startCountdown(setOf("b"), Duration.ofMinutes(10))
        assertEquals(2, repo.rows.value.size)
    }
}
