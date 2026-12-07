package dev.fistraction.core.apps

import kotlinx.coroutines.flow.Flow

/** Persistent store of per-app rules. Implemented by the Android persistence layer. */
interface AppRuleRepository {
    fun observeRules(): Flow<Map<String, AppRule>>

    /** Sets the rule for [packageName]; `null` clears it. Replaces any existing rule atomically. */
    suspend fun setRule(packageName: String, rule: AppRule?)
}
