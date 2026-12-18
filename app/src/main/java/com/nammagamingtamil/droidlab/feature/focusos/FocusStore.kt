package com.nammagamingtamil.droidlab.feature.focusos

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.Condition
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.app.LabApplication
import com.nammagamingtamil.droidlab.app.MainActivity
import com.nammagamingtamil.droidlab.core.model.Profile
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.focusData by preferencesDataStore("focus")
private val sessionKey = stringPreferencesKey("session")
private val corruptSessionBackupKey = stringPreferencesKey("corrupt_session_backup")
private val historyKey = stringPreferencesKey("history")
private val limitsKey = stringPreferencesKey("limits")
private val dndKey = stringPreferencesKey("owned_dnd")
private fun configKey(profile: Profile) = stringPreferencesKey("profile_" + profile.key)

internal const val ACTION_FOCUS_ALARM = "com.nammagamingtamil.droidlab.focusos.ALARM"

internal fun isValidFocusAlarmAction(action: String?, hasActiveSession: Boolean = false): Boolean =
    action == Intent.ACTION_BOOT_COMPLETED || action == ACTION_FOCUS_ALARM || (action == null && hasActiveSession)

internal fun shouldRemoveOwnedDnd(
    storedUri: String?,
    activeSession: FocusSession?,
    expectedActiveUri: String?,
): Boolean = storedUri != null && (activeSession == null || !activeSession.dnd || storedUri != expectedActiveUri)

internal suspend fun executeFocusAlarm(
    hasAction: Boolean,
    hasActiveSession: suspend () -> Boolean,
    reconcile: suspend () -> Unit,
): Boolean = try {
    if (hasAction || hasActiveSession()) reconcile()
    true
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    false
}

internal data class Decoded<T>(val value: T, val corrupt: Boolean = false)

data class FocusConfig(val duration: Int = 25, val work: Int = 25, val rest: Int = 0,
    val dnd: Boolean = false, val goal: Int = 120, val distractions: Set<String> = emptySet(), val focusGoal: Int = 60)

class FocusStore(private val app: Context) {
    private val data = app.focusData
    private val mutex = Mutex()
    private val alarms = app.getSystemService(AlarmManager::class.java)
    private val notifications = app.getSystemService(NotificationManager::class.java)
    val session = data.data.map { decodeFocusSession(it[sessionKey]).value }
    val corruptSessionRecovered = data.data.map { !it[corruptSessionBackupKey].isNullOrBlank() }
    val history = data.data.map { decodeFocusHistory(it[historyKey]).value }
    val configs = data.data.map { prefs -> Profile.entries.associateWith { decodeFocusConfig(prefs[configKey(it)]) } }
    val limits = data.data.map { prefs -> decodeFocusLimits(prefs[limitsKey]).value }
    fun boot() = Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, -1)
    fun hasDnd() = notifications.isNotificationPolicyAccessGranted

    suspend fun dismissCorruptRecovery() = data.edit { it.remove(corruptSessionBackupKey) }

    suspend fun configure(profile: Profile, config: FocusConfig) = data.edit {
        it[configKey(profile)] = JsonObject().apply {
            addProperty("duration", config.duration)
            addProperty("work", config.work)
            addProperty("rest", config.rest)
            addProperty("dnd", config.dnd)
            addProperty("goal", config.goal)
            addProperty("focusGoal", config.focusGoal)
            add("distractions", JsonArray().apply { config.distractions.forEach(::add) })
        }.toString()
    }
    suspend fun limit(pkg: String, minutes: Int) = mutex.withLock {
        data.edit { prefs ->
            val raw = prefs[limitsKey]
            val existing = decodeFocusLimits(raw)
            if (existing.corrupt) throw IllegalStateException("Corrupt FocusOS limits")
            val json = if (raw.isNullOrBlank()) JsonObject() else JsonParser.parseString(raw).asJsonObject
            if (minutes == 0) json.remove(pkg) else json.addProperty(pkg, minutes)
            prefs[limitsKey] = json.toString()
        }
    }
    suspend fun clearHistory() = mutex.withLock { data.edit { it.remove(historyKey) } }

    suspend fun effectiveProfile(base: Profile): Profile {
        val active = session.first() ?: return base
        return if (active.boot == boot() && active.elapsedAt(SystemClock.elapsedRealtime(), boot()) < active.total) {
            active.effectiveProfile(base)
        } else base
    }

    suspend fun start(base: Profile, profile: Profile, label: String, config: FocusConfig) = mutex.withLock {
        val raw = data.data.first()[sessionKey]
        val decoded = decodeFocusSession(raw)
        if (decoded.corrupt) {
            quarantineCorruptSession(raw)
        } else if (decoded.value != null) {
            val existing = decoded.value
            val now = SystemClock.elapsedRealtime()
            val bootNow = boot()
            if (existing.isActiveAt(now, bootNow)) return@withLock
            end(existing, existing.elapsedAt(now, bootNow), existing.boot == bootNow)
        }
        removeDnd()
        val target = config.duration.coerceIn(1, 720) * MINUTE
        val next = FocusSession(UUID.randomUUID().toString(), label.take(80), profile, base, target,
            if (config.rest > 0) config.work.coerceIn(1, 120) * MINUTE else target,
            config.rest.coerceIn(0, 120) * MINUTE, System.currentTimeMillis(), boot(), SystemClock.elapsedRealtime(),
            dnd = config.dnd && hasDnd())
        write(next)
        schedule(next)
        if (next.dnd) attachDnd(next)
    }

    suspend fun pauseResume() = mutex.withLock {
        val active = session.first() ?: return@withLock
        val now = SystemClock.elapsedRealtime()
        val elapsed = active.elapsedAt(now, boot())
        if (active.boot != boot() || elapsed >= active.total) {
            end(active, elapsed, active.boot == boot())
            return@withLock
        }
        val next = active.copy(anchor = now, elapsed = elapsed, paused = !active.paused)
        write(next)
        schedule(next)
    }

    suspend fun finish(cancel: Boolean = false) = mutex.withLock {
        val active = session.first() ?: return@withLock
        val elapsed = active.elapsedAt(SystemClock.elapsedRealtime(), boot())
        end(active, elapsed, !cancel && active.boot == boot(), notify = false)
    }

    suspend fun hasActiveSession(): Boolean =
        decodeFocusSession(data.data.first()[sessionKey]).value != null

    suspend fun reconcile() = mutex.withLock {
        val raw = data.data.first()[sessionKey]
        val decoded = decodeFocusSession(raw)
        if (decoded.corrupt) {
            quarantineCorruptSession(raw)
            return@withLock
        }
        val active = decoded.value
        if (active == null) {
            removeDnd()
            return@withLock
        }
        val elapsed = active.elapsedAt(SystemClock.elapsedRealtime(), boot())
        when {
            active.boot != boot() -> end(active, elapsed, false)
            elapsed >= active.total -> end(active, elapsed, true, notify = true)
            else -> {
                reconcileDnd(active)
                if (!active.paused && elapsed - active.elapsed >= MINUTE) {
                    write(active.copy(elapsed = elapsed, anchor = SystemClock.elapsedRealtime()))
                }
                schedule(active)
            }
        }
    }

    private suspend fun quarantineCorruptSession(raw: String?) {
        data.edit { prefs ->
            prefs.remove(sessionKey)
            if (!raw.isNullOrBlank()) prefs[corruptSessionBackupKey] = raw
        }
        alarms.cancel(alarm())
        removeDnd()
    }

    private suspend fun reconcileDnd(active: FocusSession?) {
        val storedUri = data.data.first()[dndKey]
        val expectedUri = active?.let { conditionUri(it.id).toString() }
        if (shouldRemoveOwnedDnd(storedUri, active, expectedUri)) removeDnd()
    }

    private suspend fun write(active: FocusSession) = data.edit { it[sessionKey] = active.json() }

    private suspend fun end(active: FocusSession, elapsed: Long, complete: Boolean, notify: Boolean = false) {
        val item = FocusRecord(active.id, active.label, active.profile, System.currentTimeMillis(), active.focusedAt(elapsed), complete)
        data.edit {
            it.remove(sessionKey)
            appendFocusHistory(it[historyKey], item)?.let { updated -> it[historyKey] = updated }
        }
        alarms.cancel(alarm())
        removeDnd()
        if (notify) notifyCompletion()
    }

    private fun alarm() = PendingIntent.getBroadcast(app, 31,
        Intent(app, FocusAlarm::class.java).setAction(ACTION_FOCUS_ALARM),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun schedule(active: FocusSession) {
        if (active.paused) alarms.cancel(alarm())
        else alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,
            active.anchor + active.total - active.elapsed, alarm())
    }

    private fun notifyCompletion() {
        if (Build.VERSION.SDK_INT >= 33 && app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val id = "focus_completion"
        notifications.createNotificationChannel(NotificationChannel(id, app.getString(R.string.fo_done), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(app, 32, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        runCatching {
            notifications.notify(32, Notification.Builder(app, id)
                .setSmallIcon(R.drawable.lab_mark).setContentTitle(app.getString(R.string.fo_done))
                .setContentIntent(open).setAutoCancel(true).build())
        }
    }

    private fun conditionUri(id: String) = Uri.parse("condition://${app.packageName}/focus/$id")

    private suspend fun attachDnd(active: FocusSession) {
        if (!hasDnd()) return
        removeDnd()
        if (data.data.first()[dndKey] != null) return
        val uri = conditionUri(active.id)
        // Write the session-specific ownership marker before changing platform state.
        data.edit { it[dndKey] = uri.toString() }
        runCatching {
            val rule = AutomaticZenRule(app.getString(R.string.focusos), null,
                ComponentName(app, MainActivity::class.java), uri, null,
                NotificationManager.INTERRUPTION_FILTER_PRIORITY, true)
            val id = notifications.addAutomaticZenRule(rule)
            notifications.setAutomaticZenRuleState(id, Condition(uri, app.getString(R.string.focusos), Condition.STATE_TRUE))
        }
    }

    private suspend fun removeDnd() {
        val uri = data.data.first()[dndKey] ?: return
        if (!hasDnd()) return
        val cleared = runCatching {
            val rules = notifications.automaticZenRules.mapValues { it.value.conditionId.toString() }
            ownedDndRuleIds(uri, rules).all { notifications.removeAutomaticZenRule(it) }
        }.getOrDefault(false)
        if (cleared) data.edit { it.remove(dndKey) }
    }
}

class FocusAlarm : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != null && !isValidFocusAlarmAction(action)) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8_000L) {
                    val store = (context.applicationContext as? LabApplication)?.focus ?: return@withTimeoutOrNull
                    executeFocusAlarm(action != null, store::hasActiveSession, store::reconcile)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

private fun JsonElement?.asStrictString(): String? =
    this?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

private fun JsonElement?.asStrictInt(): Int? =
    this?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asInt

private fun JsonElement?.asStrictLong(): Long? =
    this?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asLong

private fun JsonElement?.asStrictBool(): Boolean? =
    this?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean

private fun parseProfileName(name: String?): Profile? =
    Profile.entries.find { it.name == name }

private fun parseJsonObject(value: String?): JsonObject? {
    if (value.isNullOrBlank()) return null
    return runCatching { JsonParser.parseString(value).takeIf { it.isJsonObject }?.asJsonObject }.getOrNull()
}

private fun parseJsonArray(value: String?): JsonArray? {
    if (value.isNullOrBlank()) return null
    return runCatching { JsonParser.parseString(value).takeIf { it.isJsonArray }?.asJsonArray }.getOrNull()
}

internal fun decodeFocusConfig(value: String?): FocusConfig {
    if (value.isNullOrBlank()) return FocusConfig()
    val json = parseJsonObject(value) ?: return FocusConfig()
    val list = json.get("distractions")?.takeIf { it.isJsonArray }?.asJsonArray
    val distractions = buildSet {
        list?.forEach { item -> item.asStrictString()?.let(::add) }
    }
    return FocusConfig(
        duration = json.get("duration").asStrictInt() ?: 25,
        work = json.get("work").asStrictInt() ?: 25,
        rest = json.get("rest").asStrictInt() ?: 0,
        dnd = json.get("dnd").asStrictBool() ?: false,
        goal = json.get("goal").asStrictInt() ?: 120,
        distractions = distractions,
        focusGoal = json.get("focusGoal").asStrictInt() ?: 60,
    )
}

internal fun decodeFocusLimits(value: String?): Decoded<Map<String, Int>> {
    if (value.isNullOrBlank()) return Decoded(emptyMap())
    val json = parseJsonObject(value) ?: return Decoded(emptyMap(), corrupt = true)
    val valid = buildMap {
        for ((pkg, rawMinutes) in json.entrySet()) {
            val minutes = rawMinutes.asStrictInt()?.takeIf { it in 1..1440 } ?: continue
            put(pkg, minutes)
        }
    }
    return Decoded(valid)
}

private fun FocusSession.json(): String = JsonObject().apply {
    addProperty("id", id)
    addProperty("label", label)
    addProperty("profile", profile.name)
    addProperty("previous", previous.name)
    addProperty("target", target)
    addProperty("work", work)
    addProperty("rest", rest)
    addProperty("started", started)
    addProperty("boot", boot)
    addProperty("anchor", anchor)
    addProperty("elapsed", elapsed)
    addProperty("paused", paused)
    addProperty("dnd", dnd)
}.toString()

internal fun decodeFocusSession(value: String?): Decoded<FocusSession?> {
    if (value.isNullOrBlank()) return Decoded(null)
    val j = parseJsonObject(value) ?: return Decoded(null, corrupt = true)
    val id = j.get("id").asStrictString() ?: return Decoded(null, corrupt = true)
    val label = j.get("label").asStrictString() ?: return Decoded(null, corrupt = true)
    val profile = parseProfileName(j.get("profile").asStrictString()) ?: return Decoded(null, corrupt = true)
    val previous = parseProfileName(j.get("previous").asStrictString()) ?: return Decoded(null, corrupt = true)
    val target = j.get("target").asStrictLong() ?: return Decoded(null, corrupt = true)
    val work = j.get("work").asStrictLong() ?: return Decoded(null, corrupt = true)
    val rest = j.get("rest").asStrictLong() ?: return Decoded(null, corrupt = true)
    val started = j.get("started").asStrictLong() ?: return Decoded(null, corrupt = true)
    val boot = j.get("boot").asStrictInt() ?: return Decoded(null, corrupt = true)
    val anchor = j.get("anchor").asStrictLong() ?: return Decoded(null, corrupt = true)
    val elapsed = j.get("elapsed").asStrictLong() ?: return Decoded(null, corrupt = true)
    val paused = j.get("paused").asStrictBool() ?: return Decoded(null, corrupt = true)
    val dnd = j.get("dnd").asStrictBool() ?: return Decoded(null, corrupt = true)
    if (target <= 0L || work <= 0L || rest < 0L || elapsed < 0L) return Decoded(null, corrupt = true)
    return Decoded(FocusSession(id, label, profile, previous, target, work, rest, started, boot, anchor, elapsed, paused, dnd))
}

internal fun decodeFocusHistory(value: String?): Decoded<List<FocusRecord>> {
    if (value.isNullOrBlank()) return Decoded(emptyList())
    val array = parseJsonArray(value) ?: return Decoded(emptyList(), corrupt = true)
    val rows = buildList {
        for (element in array) {
            val j = element.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val id = j.get("id").asStrictString() ?: continue
            val label = j.get("label").asStrictString() ?: continue
            val profile = parseProfileName(j.get("profile").asStrictString()) ?: continue
            val end = j.get("end").asStrictLong() ?: continue
            val focused = j.get("focused").asStrictLong() ?: continue
            val complete = j.get("complete").asStrictBool() ?: continue
            add(FocusRecord(id, label, profile, end, focused, complete))
        }
    }
    return Decoded(rows)
}

internal fun appendFocusHistory(rawHistory: String?, item: FocusRecord): String? {
    val decoded = decodeFocusHistory(rawHistory)
    if (decoded.corrupt) return null
    val records = recordSession(decoded.value, item)
    return JsonArray().apply {
        records.forEach { row ->
            add(JsonObject().apply {
                addProperty("id", row.id)
                addProperty("label", row.label)
                addProperty("profile", row.profile.name)
                addProperty("end", row.end)
                addProperty("focused", row.focused)
                addProperty("complete", row.complete)
            })
        }
    }.toString()
}
