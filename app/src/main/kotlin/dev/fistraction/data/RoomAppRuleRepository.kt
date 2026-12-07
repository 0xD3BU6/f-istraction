package dev.fistraction.data

import dev.fistraction.core.apps.AppRule
import dev.fistraction.core.apps.AppRuleRepository
import dev.fistraction.data.db.AppRuleDao
import dev.fistraction.data.db.AppRuleEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class RoomAppRuleRepository(
    private val dao: AppRuleDao,
    private val clock: () -> Long = System::currentTimeMillis,
) : AppRuleRepository {

    override fun observeRules(): Flow<Map<String, AppRule>> =
        dao.observeAll()
            .map { rows ->
                // Unknown values (e.g. written by a newer app version) are ignored rather than crashing.
                rows.mapNotNull { row -> AppRule.entries.find { it.name == row.rule }?.let { row.packageName to it } }
                    .toMap()
            }
            .distinctUntilChanged()

    override suspend fun setRule(packageName: String, rule: AppRule?) {
        if (rule == null) {
            dao.delete(packageName)
        } else {
            dao.upsert(AppRuleEntity(packageName, rule.name, clock()))
        }
    }
}
