package com.nammagamingtamil.droidlab.feature.notiflow.data

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.withTransaction
import com.nammagamingtamil.droidlab.core.model.Profile
import com.nammagamingtamil.droidlab.feature.notiflow.domain.*
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface NotiQueries {
    fun summaries(since: Long): Flow<Summary>
    fun priorityEvents(since: Long): Flow<List<PriorityEvent>>
    suspend fun rulesFor(profile: Profile): List<Rule>
}

data class Summary(val received: Int, val priority: Int, val filtered: Int)

class NotiRepository(context: Context) : NotiQueries {
    private val db = Room.databaseBuilder(context.applicationContext, NotiDatabase::class.java, "notiflow.db")
        .addMigrations(profileMigration, notiMigration2To3).build()
    val dao = db.dao()
    val rules = dao.observeRules().map { rows -> rows.map(SavedRule::domain) }

    override fun summaries(since: Long) = dao.metrics(since).map(::summarize)
    override fun priorityEvents(since: Long) = dao.priorityEvents(since)
    override suspend fun rulesFor(profile: Profile): List<Rule> = dao.rules().map(SavedRule::domain).filter { it.appliesTo(profile) }

    suspend fun save(rule: Rule) = db.withTransaction {
        val order = if (rule.id == 0L) (dao.rules().maxOfOrNull { it.position } ?: -1) + 1 else rule.order
        dao.save(rule.copy(order = order).entity())
    }

    /**
     * Installs any missing preset rules (disabled by default) in order without overwriting customized ones.
     */
    suspend fun installPreset(presetRules: List<Rule>): Int = db.withTransaction {
        val existing = dao.rules()
        val existingNames = existing.map { it.presetId to it.name }.toSet()
        var nextOrder = (existing.maxOfOrNull { it.position } ?: -1) + 1
        var inserted = 0
        presetRules.forEach { presetRule ->
            if ((presetRule.presetId to presetRule.name) !in existingNames) {
                dao.save(presetRule.copy(id = 0, enabled = false, order = nextOrder++).entity())
                inserted++
            }
        }
        inserted
    }

    suspend fun move(id: Long, by: Int) = db.withTransaction {
        val rules = dao.rules().toMutableList()
        val index = rules.indexOfFirst { it.id == id }
        if (index < 0 || index + by !in rules.indices) return@withTransaction
        rules.add(index + by, rules.removeAt(index))
        rules.forEachIndexed { position, row -> if (row.position != position) dao.save(row.copy(position = position)) }
    }

    suspend fun change(id: String, update: (Entry) -> Entry) = db.withTransaction {
        dao.entry(id)?.let { dao.put(update(it)) }
    }

    suspend fun removeHistory(id: String) = db.withTransaction {
        val entry = dao.entry(id) ?: return@withTransaction
        if (entry.state == "active" || entry.guardUntil > System.currentTimeMillis()) dao.put(entry.tombstone())
        else dao.delete(id)
    }

    suspend fun clearHistory() = db.withTransaction {
        val now = System.currentTimeMillis()
        dao.clearInactive(now)
        dao.active().forEach { dao.put(it.tombstone()) }
        // Any surviving inactive rows are only snooze guards.
        dao.guardedHistory(now).forEach { dao.put(it.tombstone()) }
    }

    suspend fun clean(days: Int, now: Long = System.currentTimeMillis()) = db.withTransaction {
        retentionCutoff(now, days)?.let { dao.expire(it, now) }
        dao.cap(now, 10_000)
        dao.expireRequests(now - 20_000)
    }

    suspend fun simulate(rule: Rule): Pair<Int, List<Entry>> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        val sample = dao.sample()
        val observations = sample.map { it.simulationNotice() to Instant.ofEpochMilli(it.posted).atZone(ZoneId.systemDefault()).toLocalTime() }
        sample.size to preview(rule, observations).map(sample::get)
    }

    suspend fun simulateAll(
        overrideRules: List<Rule>? = null,
        topicConfig: TopicConfig = TopicConfig.DEFAULT,
        includeDisabledIds: Set<Long> = emptySet(),
    ): List<Pair<Entry, Decision>> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        val sample = dao.sample()
        val rules = overrideRules ?: dao.rules().map(SavedRule::domain)
        val observations = sample.map {
            it.simulationNotice() to Instant.ofEpochMilli(it.posted).atZone(ZoneId.systemDefault()).toLocalTime()
        }
        simulateRuleSet(rules, observations, topicConfig, includeDisabledIds).map { item ->
            sample[item.index] to item.decision
        }
    }
}

fun summarize(metrics: List<Metric>) = Summary(
    metrics.size, metrics.count { it.category == Category.Priority },
    metrics.count { it.filteredByRule },
)

private fun Entry.tombstone() = copy(
    label = "", title = "", body = "", expanded = "", channel = "", platformCategory = "",
    conversation = null, groupKey = null, ruleId = null, ruleName = null,
    pinned = false, archived = false, deleted = true,
    channelName = "", sender = "", origin = "Unknown", topics = "",
    decisionReason = "", suggestedCategory = null, interestPrediction = "Neutral",
)

internal const val PROFILE_MIGRATION_SQL = "ALTER TABLE SavedRule ADD COLUMN profileKeys TEXT NOT NULL DEFAULT ''"

internal val NOTI_MIGRATION_2_3_STATEMENTS = listOf(
    "ALTER TABLE Entry ADD COLUMN channelName TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE Entry ADD COLUMN sender TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE Entry ADD COLUMN origin TEXT NOT NULL DEFAULT 'Unknown'",
    "ALTER TABLE Entry ADD COLUMN topics TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE Entry ADD COLUMN decisionReason TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE Entry ADD COLUMN suggestedCategory TEXT DEFAULT NULL",
    "ALTER TABLE Entry ADD COLUMN interestPrediction TEXT NOT NULL DEFAULT 'Neutral'",
    "ALTER TABLE SavedRule ADD COLUMN conditionTreeJson TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE SavedRule ADD COLUMN presetId TEXT NOT NULL DEFAULT ''",
)

private val profileMigration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) = db.execSQL(PROFILE_MIGRATION_SQL)
}

internal val notiMigration2To3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        NOTI_MIGRATION_2_3_STATEMENTS.forEach(db::execSQL)
    }
}
