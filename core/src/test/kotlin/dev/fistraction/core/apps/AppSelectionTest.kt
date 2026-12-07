package dev.fistraction.core.apps

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeRepo(initial: Map<String, AppRule> = emptyMap()) : AppRuleRepository {
    val state = MutableStateFlow(initial)
    override fun observeRules(): Flow<Map<String, AppRule>> = state
    override suspend fun setRule(packageName: String, rule: AppRule?) {
        state.value = if (rule == null) state.value - packageName else state.value + (packageName to rule)
    }
}

private val essential = EssentialPackages(
    ownPackage = "dev.fistraction",
    launchers = setOf("com.launcher"),
    phone = setOf("com.dialer"),
    settings = setOf("com.android.settings"),
    keyboards = setOf("com.keyboard"),
    messaging = setOf("com.sms"),
    systemUi = setOf("com.android.systemui"),
)

private fun app(pkg: String, label: String = pkg) = InstalledApp(pkg, label, isSystemApp = false)

class ExemptionPolicyTest {
    private val policy = ExemptionPolicy(essential, userExempt = setOf("com.maps"))

    @Test fun `essential packages are protected with the right reason`() {
        assertEquals(ProtectionReason.THIS_APP, policy.protectionReason("dev.fistraction"))
        assertEquals(ProtectionReason.LAUNCHER, policy.protectionReason("com.launcher"))
        assertEquals(ProtectionReason.PHONE, policy.protectionReason("com.dialer"))
        assertEquals(ProtectionReason.SETTINGS, policy.protectionReason("com.android.settings"))
        assertEquals(ProtectionReason.KEYBOARD, policy.protectionReason("com.keyboard"))
        assertEquals(ProtectionReason.MESSAGING, policy.protectionReason("com.sms"))
        assertEquals(ProtectionReason.SYSTEM_UI, policy.protectionReason("com.android.systemui"))
    }

    @Test fun `user exemptions protect but are not essential`() {
        assertEquals(ProtectionReason.USER_EXEMPT, policy.protectionReason("com.maps"))
        assertFalse(policy.canBlock("com.maps"))
        assertFalse(policy.isEssential("com.maps"))
        assertTrue(policy.isEssential("com.dialer"))
    }

    @Test fun `ordinary apps are blockable`() {
        assertNull(policy.protectionReason("com.instagram.android"))
        assertTrue(policy.canBlock("com.instagram.android"))
    }
}

class AppSelectionTest {
    private val repo = FakeRepo()
    private val selection = AppSelection(repo) { essential }

    @Test fun `blocking an ordinary app stores the rule`() = runTest {
        assertEquals(SelectionResult.Applied, selection.block("com.instagram.android"))
        assertEquals(setOf("com.instagram.android"), selection.blockedPackages().first())
    }

    @Test fun `blocking an essential app is rejected`() = runTest {
        assertEquals(SelectionResult.Rejected(ProtectionReason.PHONE), selection.block("com.dialer"))
        assertTrue(repo.state.value.isEmpty())
    }

    @Test fun `blocking an exempt app is rejected`() = runTest {
        selection.exempt("com.maps")
        assertEquals(SelectionResult.Rejected(ProtectionReason.USER_EXEMPT), selection.block("com.maps"))
        assertEquals(AppRule.EXEMPT, repo.state.value["com.maps"])
    }

    @Test fun `exempting a blocked app removes it from the block list`() = runTest {
        selection.block("com.reddit")
        selection.exempt("com.reddit")
        assertEquals(emptySet<String>(), selection.blockedPackages().first())
        assertEquals(AppRule.EXEMPT, repo.state.value["com.reddit"])
    }

    @Test fun `exempting an essential app is rejected`() = runTest {
        assertEquals(SelectionResult.Rejected(ProtectionReason.LAUNCHER), selection.exempt("com.launcher"))
    }

    @Test fun `unblock and removeExemption only clear their own rule`() = runTest {
        selection.exempt("com.maps")
        selection.unblock("com.maps")
        assertEquals(AppRule.EXEMPT, repo.state.value["com.maps"])
        selection.block("com.x")
        selection.removeExemption("com.x")
        assertEquals(AppRule.BLOCKED, repo.state.value["com.x"])
        selection.unblock("com.x")
        selection.removeExemption("com.maps")
        assertTrue(repo.state.value.isEmpty())
    }

    @Test fun `stale rules for essential packages never reach the blocked set`() = runTest {
        // e.g. user blocked an app that later became the default launcher
        repo.setRule("com.launcher", AppRule.BLOCKED)
        repo.setRule("com.youtube", AppRule.BLOCKED)
        assertEquals(setOf("com.youtube"), selection.blockedPackages().first())
    }

    @Test fun `catalog merges status and sorts by label case-insensitively`() = runTest {
        selection.block("com.reddit")
        selection.exempt("com.maps")
        val installed = flowOf(
            listOf(app("com.reddit", "reddit"), app("com.maps", "Maps"), app("com.dialer", "Phone"), app("com.x", "X")),
        )
        val entries = selection.catalog(installed).first()
        assertEquals(listOf("Maps", "Phone", "reddit", "X"), entries.map { it.app.label })
        assertEquals(
            listOf(
                AppStatus.Protected(ProtectionReason.USER_EXEMPT),
                AppStatus.Protected(ProtectionReason.PHONE),
                AppStatus.Blocked,
                AppStatus.Allowed,
            ),
            entries.map { it.status },
        )
    }
}
