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
        .addMigrations(profileMigration).build()
    val dao = db.dao()
    val rules = dao.observeRules().map { rows -> rows.map(SavedRule::domain) }

    override fun summaries(since: Long) = dao.metrics(since).map(::summarize)
    override fun priorityEvents(since: Long) = dao.priorityEvents(since)
    override suspend fun rulesFor(profile: Profile): List<Rule> = dao.rules().map(SavedRule::domain).filter { it.appliesTo(profile) }

    suspend fun save(rule: Rule) = db.withTransaction {
        val order = if (rule.id == 0L) (dao.rules().maxOfOrNull { it.position } ?: -1) + 1 else rule.order
        dao.save(rule.copy(order = order).entity())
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

    suspend fun simulate(rule: Rule): Pair<Int, List<Entry>> {
        val sample = dao.sample()
        val observations = sample.map { it.notice() to Instant.ofEpochMilli(it.posted).atZone(ZoneId.systemDefault()).toLocalTime() }
        return sample.size to preview(rule, observations).map(sample::get)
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
)

internal const val PROFILE_MIGRATION_SQL = "ALTER TABLE SavedRule ADD COLUMN profileKeys TEXT NOT NULL DEFAULT ''"

private val profileMigration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) = db.execSQL(PROFILE_MIGRATION_SQL)
}
