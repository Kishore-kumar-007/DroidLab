package com.nammagamingtamil.droidlab.feature.notiflow.data

import androidx.room.*
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nammagamingtamil.droidlab.core.model.Profile
import com.nammagamingtamil.droidlab.feature.notiflow.domain.*
import kotlinx.coroutines.flow.Flow

@Entity(indices = [Index("key", "state"), Index("received"), Index("pkg", "received")])
data class Entry(
    @PrimaryKey val id: String,
    val key: String,
    val pkg: String,
    val label: String,
    val title: String,
    val body: String,
    val expanded: String,
    val channel: String,
    val platformCategory: String,
    val conversation: String?,
    val groupKey: String?,
    val posted: Long,
    val received: Long,
    val lastPost: Long,
    val updated: Long,
    val logDelivery: Boolean,
    val summary: Boolean,
    val imported: Boolean,
    val critical: Boolean,
    val state: String = "active",
    val reason: Int? = null,
    val read: Boolean = false,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val category: Category,
    val manualCategory: Boolean = false,
    val ruleId: Long? = null,
    val ruleName: String? = null,
    val action: Action? = null,
    val outcome: String = "none",
    val guardUntil: Long = 0,
    val deleted: Boolean = false,
    val automatic: Boolean = false,
    val requestedAt: Long = 0,
    val filteredByRule: Boolean = false,
    @ColumnInfo(defaultValue = "''") val channelName: String = "",
    @ColumnInfo(defaultValue = "''") val sender: String = "",
    @ColumnInfo(defaultValue = "'Unknown'") val origin: String = "Unknown",
    @ColumnInfo(defaultValue = "''") val topics: String = "",
    @ColumnInfo(defaultValue = "''") val decisionReason: String = "",
    @ColumnInfo(defaultValue = "NULL") val suggestedCategory: String? = null,
    @ColumnInfo(defaultValue = "'Neutral'") val interestPrediction: String = "Neutral",
) {
    fun simulationNotice(): Notice = notice(forSimulation = true)

    fun notice(forSimulation: Boolean = false): Notice {
        val parsedOrigin = NotificationOrigin.entries.firstOrNull { it.name == origin }
            ?: NotificationOrigin.Unknown
        val parsedTopics = topics.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        return Notice(
            pkg = pkg,
            title = title,
            body = listOf(body, expanded).filter { it.isNotBlank() }.distinct().joinToString("\n"),
            channel = channel,
            platformCategory = platformCategory,
            critical = critical,
            channelName = channelName,
            sender = sender,
            topics = parsedTopics,
            origin = parsedOrigin,
            assignedCategory = if (forSimulation) null else category,
        )
    }
}

@Entity
data class SavedRule(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    val enabled: Boolean,
    val pkg: String,
    val conditions: List<Condition>,
    val any: Boolean,
    val start: Int?,
    val end: Int?,
    val action: Action,
    val category: Category,
    val minutes: Int,
    val position: Int,
    @ColumnInfo(defaultValue = "''") val profileKeys: String,
    @ColumnInfo(defaultValue = "''") val conditionTreeJson: String = "",
    @ColumnInfo(defaultValue = "''") val presetId: String = "",
) {
    fun domain(): Rule {
        val rawTree = conditionTreeJson
        val decodedTree = if (rawTree.isBlank()) null else ConditionTreeCodec.decode(rawTree)
        val hasCorruptTree = rawTree.isNotBlank() && decodedTree == null
        val hasImplicitWildcardEmpty = rawTree.isBlank() &&
            conditions.isEmpty() &&
            (action != Action.Allow || pkg == "*" || pkg.isBlank())
        return Rule(
            id = id,
            name = name,
            enabled = enabled,
            pkg = pkg,
            conditions = conditions,
            any = any,
            start = start,
            end = end,
            action = action,
            category = category,
            minutes = minutes,
            order = position,
            profiles = Profile.entries.filter { it.key in profileKeys.split(",") }.toSet(),
            conditionTree = decodedTree,
            presetId = presetId,
            corrupt = hasCorruptTree || hasImplicitWildcardEmpty,
        )
    }
}

fun Rule.entity() = SavedRule(
    id = id,
    name = name,
    enabled = enabled,
    pkg = pkg,
    conditions = conditions,
    any = any,
    start = start,
    end = end,
    action = action,
    category = category,
    minutes = minutes,
    position = order,
    profileKeys = profiles.joinToString(",") { it.key },
    conditionTreeJson = ConditionTreeCodec.encode(conditionTree),
    presetId = presetId,
)

class ConditionConverter {
    @TypeConverter
    fun encode(conditions: List<Condition>): String = JsonArray().apply {
        conditions.forEach { condition ->
            add(JsonObject().apply {
                addProperty("field", condition.field.name)
                addProperty("operator", condition.operator.name)
                addProperty("value", condition.value)
            })
        }
    }.toString()

    @TypeConverter
    fun decode(json: String): List<Condition> = runCatching {
        val array = JsonParser.parseString(json).takeIf { it.isJsonArray }?.asJsonArray
            ?: return@runCatching emptyList()
        array.mapNotNull { elem ->
            val obj = elem.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val fieldName = obj.get("field")?.asString ?: return@mapNotNull null
            val opName = obj.get("operator")?.asString ?: return@mapNotNull null
            val value = obj.get("value")?.asString ?: return@mapNotNull null
            val field = Field.entries.firstOrNull { it.name == fieldName } ?: return@mapNotNull null
            val operator = Operator.entries.firstOrNull { it.name == opName } ?: return@mapNotNull null
            Condition(field, operator, value)
        }
    }.getOrDefault(emptyList())
}

data class AppCount(val pkg: String, val label: String, val count: Int)
data class Metric(val received: Long, val category: Category, val filteredByRule: Boolean, val ruleId: Long?, val ruleName: String?)
data class PriorityEvent(val id: String, val pkg: String, val received: Long)
data class PatternCount(val pkg: String, val label: String, val channel: String, val count: Int)

@Dao
interface NotiDao {
    @Upsert suspend fun put(entry: Entry)
    @Query("SELECT * FROM Entry WHERE id = :id") suspend fun entry(id: String): Entry?
    @Query("SELECT * FROM Entry WHERE `key` = :key ORDER BY received DESC LIMIT 1") suspend fun latest(key: String): Entry?
    @Query("SELECT * FROM Entry WHERE state = 'active'") suspend fun active(): List<Entry>
    @Query("UPDATE Entry SET outcome = 'unconfirmed' WHERE outcome = 'pending' AND requestedAt < :cutoff")
    suspend fun expireRequests(cutoff: Long)
    @Query("DELETE FROM Entry WHERE received < :cutoff AND guardUntil <= :now AND state != 'active'")
    suspend fun expire(cutoff: Long, now: Long)
    @Query("DELETE FROM Entry WHERE id IN (SELECT id FROM Entry WHERE guardUntil <= :now AND state != 'active' ORDER BY received DESC LIMIT -1 OFFSET :limit)")
    suspend fun cap(now: Long, limit: Int)
    @Query("DELETE FROM Entry WHERE id = :id") suspend fun delete(id: String)
    @Query("DELETE FROM Entry WHERE state != 'active' AND guardUntil <= :now") suspend fun clearInactive(now: Long)
    @Query("SELECT * FROM Entry WHERE state != 'active' AND guardUntil > :now")
    suspend fun guardedHistory(now: Long): List<Entry>
    @Query("SELECT * FROM Entry WHERE deleted = 0 AND archived = :archived AND received >= :since AND (:pkg = '' OR pkg = :pkg) AND (:query = '' OR instr(lower(label), lower(:query)) > 0 OR instr(lower(pkg), lower(:query)) > 0 OR instr(lower(title), lower(:query)) > 0 OR instr(lower(body), lower(:query)) > 0 OR instr(lower(expanded), lower(:query)) > 0) AND (:filter = 0 OR (:filter = 1 AND category = 'Priority') OR (:filter = 2 AND filteredByRule = 1) OR (:filter = 3 AND read = 0) OR (:filter = 4 AND pinned = 1)) ORDER BY received DESC, id LIMIT :limit")
    fun inbox(query: String, pkg: String, since: Long, filter: Int, archived: Boolean, limit: Int): Flow<List<Entry>>
    @Query("SELECT pkg, max(label) AS label, count(*) AS count FROM Entry WHERE deleted = 0 GROUP BY pkg ORDER BY label COLLATE NOCASE")
    fun apps(): Flow<List<AppCount>>
    @Query("SELECT received, category, filteredByRule, ruleId, ruleName FROM Entry WHERE received >= :since AND deleted = 0 AND logDelivery = 1")
    fun metrics(since: Long): Flow<List<Metric>>
    @Query("SELECT id, pkg, received FROM Entry WHERE received >= :since AND deleted = 0 AND logDelivery = 1 AND category = 'Priority' ORDER BY received DESC LIMIT 100")
    fun priorityEvents(since: Long): Flow<List<PriorityEvent>>
    @Query("SELECT pkg, max(label) AS label, count(*) AS count FROM Entry WHERE received >= :since AND deleted = 0 AND logDelivery = 1 GROUP BY pkg ORDER BY count DESC, pkg")
    fun appMetrics(since: Long): Flow<List<AppCount>>
    @Query("SELECT pkg, max(label) AS label, channel, count(*) AS count FROM Entry WHERE received >= :since AND deleted = 0 AND logDelivery = 1 AND critical = 0 GROUP BY pkg, channel HAVING count(*) >= 5 ORDER BY count DESC, pkg, channel LIMIT 20")
    fun patterns(since: Long): Flow<List<PatternCount>>
    @Query("SELECT * FROM Entry WHERE deleted = 0 ORDER BY received DESC LIMIT 500")
    suspend fun sample(): List<Entry>
    @Query("SELECT * FROM SavedRule ORDER BY position, id")
    fun observeRules(): Flow<List<SavedRule>>
    @Query("SELECT * FROM SavedRule ORDER BY position, id")
    suspend fun rules(): List<SavedRule>
    @Upsert suspend fun save(rule: SavedRule)
    @Query("DELETE FROM SavedRule WHERE id = :id")
    suspend fun deleteRule(id: Long)
}

@Database(entities = [Entry::class, SavedRule::class], version = 3)
@TypeConverters(ConditionConverter::class)
abstract class NotiDatabase : RoomDatabase() {
    abstract fun dao(): NotiDao
}
