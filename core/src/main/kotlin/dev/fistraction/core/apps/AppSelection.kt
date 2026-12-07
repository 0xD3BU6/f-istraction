package dev.fistraction.core.apps

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

sealed interface SelectionResult {
    data object Applied : SelectionResult
    data class Rejected(val reason: ProtectionReason) : SelectionResult
}

/**
 * Use cases for managing the block list and the exemption list.
 *
 * Invariants:
 * - Essential packages can be neither blocked nor need exempting.
 * - An app is either BLOCKED, EXEMPT or neither; exempting an app removes it from the block list.
 */
class AppSelection(
    private val repository: AppRuleRepository,
    private val essentialPackages: suspend () -> EssentialPackages,
) {
    /** Merges installed apps with stored rules into the list shown to the user, sorted by label. */
    fun catalog(installedApps: Flow<List<InstalledApp>>): Flow<List<AppEntry>> =
        combine(installedApps, repository.observeRules()) { apps, rules ->
            val policy = policyFor(essentialPackages(), rules)
            apps.map { app -> AppEntry(app, statusOf(app.packageName, rules, policy)) }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.app.label })
        }

    /**
     * Packages that are currently blockable and selected. Rules for essential packages are
     * filtered out here so they can never reach the enforcement engine.
     */
    fun blockedPackages(): Flow<Set<String>> =
        repository.observeRules().map { rules ->
            val policy = policyFor(essentialPackages(), rules)
            rules.filterValues { it == AppRule.BLOCKED }.keys.filterTo(mutableSetOf()) { policy.canBlock(it) }
        }

    suspend fun block(packageName: String): SelectionResult {
        val rules = repository.observeRules().first()
        val reason = policyFor(essentialPackages(), rules).protectionReason(packageName)
        if (reason != null) return SelectionResult.Rejected(reason)
        repository.setRule(packageName, AppRule.BLOCKED)
        return SelectionResult.Applied
    }

    suspend fun unblock(packageName: String) {
        val current = repository.observeRules().first()[packageName]
        if (current == AppRule.BLOCKED) repository.setRule(packageName, null)
    }

    suspend fun exempt(packageName: String): SelectionResult {
        val policy = ExemptionPolicy(essentialPackages())
        val reason = policy.protectionReason(packageName)
        // Essential apps are already protected; storing an exemption for them adds nothing.
        if (reason != null) return SelectionResult.Rejected(reason)
        repository.setRule(packageName, AppRule.EXEMPT)
        return SelectionResult.Applied
    }

    suspend fun removeExemption(packageName: String) {
        val current = repository.observeRules().first()[packageName]
        if (current == AppRule.EXEMPT) repository.setRule(packageName, null)
    }

    private fun policyFor(essential: EssentialPackages, rules: Map<String, AppRule>) =
        ExemptionPolicy(essential, rules.filterValues { it == AppRule.EXEMPT }.keys)

    private fun statusOf(packageName: String, rules: Map<String, AppRule>, policy: ExemptionPolicy): AppStatus {
        policy.protectionReason(packageName)?.let { return AppStatus.Protected(it) }
        return if (rules[packageName] == AppRule.BLOCKED) AppStatus.Blocked else AppStatus.Allowed
    }
}
