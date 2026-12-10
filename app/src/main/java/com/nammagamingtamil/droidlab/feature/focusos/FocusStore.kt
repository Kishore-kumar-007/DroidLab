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
import org.json.JSONArray
import org.json.JSONObject

private val Context.focusData by preferencesDataStore("focus")
private val sessionKey = stringPreferencesKey("session")
private val historyKey = stringPreferencesKey("history")
private val limitsKey = stringPreferencesKey("limits")
private val dndKey = stringPreferencesKey("owned_dnd")
private fun configKey(profile: Profile) = stringPreferencesKey("profile_" + profile.key)

data class FocusConfig(val duration: Int = 25, val work: Int = 25, val rest: Int = 0,
    val dnd: Boolean = false, val goal: Int = 120, val distractions: Set<String> = emptySet(), val focusGoal: Int = 60)

class FocusStore(private val app: Context) {
    private val data = app.focusData
    private val mutex = Mutex()
    private val alarms = app.getSystemService(AlarmManager::class.java)
    private val notifications = app.getSystemService(NotificationManager::class.java)
    val session = data.data.map { readSession(it[sessionKey]) }
    val history = data.data.map { rows(it[historyKey]) }
    val configs = data.data.map { prefs -> Profile.entries.associateWith { config(prefs[configKey(it)]) } }
    val limits = data.data.map { prefs ->
        val json = JSONObject(prefs[limitsKey] ?: "{}")
        json.keys().asSequence().associateWith { json.getInt(it) }
    }
    fun boot() = Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, -1)
    fun hasDnd() = notifications.isNotificationPolicyAccessGranted

    suspend fun configure(profile: Profile, config: FocusConfig) = data.edit {
        it[configKey(profile)] = JSONObject().put("duration", config.duration).put("work", config.work)
            .put("rest", config.rest).put("dnd", config.dnd).put("goal", config.goal).put("focusGoal", config.focusGoal)
            .put("distractions", JSONArray(config.distractions.toList())).toString()
    }
    suspend fun limit(pkg: String, minutes: Int) = data.edit {
        val json = JSONObject(it[limitsKey] ?: "{}")
        if (minutes == 0) json.remove(pkg) else json.put(pkg, minutes)
        it[limitsKey] = json.toString()
    }
    suspend fun clearHistory() = mutex.withLock { data.edit { it.remove(historyKey) } }

    suspend fun effectiveProfile(base: Profile): Profile {
        val active = session.first() ?: return base
        return if (active.boot == boot() && active.elapsedAt(SystemClock.elapsedRealtime(), boot()) < active.total) {
            active.effectiveProfile(base)
        } else base
    }

    suspend fun start(base: Profile, profile: Profile, label: String, config: FocusConfig) = mutex.withLock {
        if (session.first() != null) return@withLock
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

    suspend fun reconcile() = mutex.withLock {
        val active = session.first()
        if (active == null) {
            removeDnd()
            return@withLock
        }
        val elapsed = active.elapsedAt(SystemClock.elapsedRealtime(), boot())
        when {
            active.boot != boot() -> end(active, elapsed, false)
            elapsed >= active.total -> end(active, elapsed, true, notify = true)
            else -> {
                if (!active.paused && elapsed - active.elapsed >= MINUTE) {
                    write(active.copy(elapsed = elapsed, anchor = SystemClock.elapsedRealtime()))
                }
                schedule(active)
            }
        }
    }

    private suspend fun write(active: FocusSession) = data.edit { it[sessionKey] = active.json() }

    private suspend fun end(active: FocusSession, elapsed: Long, complete: Boolean, notify: Boolean = false) {
        val item = FocusRecord(active.id, active.label, active.profile, System.currentTimeMillis(), active.focusedAt(elapsed), complete)
        data.edit {
            it.remove(sessionKey)
            val records = recordSession(rows(it[historyKey]), item)
            it[historyKey] = JSONArray(records.map { row ->
                JSONObject().put("id", row.id).put("label", row.label).put("profile", row.profile.name)
                    .put("end", row.end).put("focused", row.focused).put("complete", row.complete)
            }).toString()
        }
        alarms.cancel(alarm())
        removeDnd()
        if (notify) notifyCompletion()
    }

    private fun alarm() = PendingIntent.getBroadcast(app, 31, Intent(app, FocusAlarm::class.java),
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
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { (context.applicationContext as LabApplication).focus.reconcile() }
            finally { pending.finish() }
        }
    }
}

private fun config(value: String?): FocusConfig {
    val json = JSONObject(value ?: "{}")
    val list = json.optJSONArray("distractions") ?: JSONArray()
    return FocusConfig(json.optInt("duration", 25), json.optInt("work", 25), json.optInt("rest"),
        json.optBoolean("dnd"), json.optInt("goal", 120), List(list.length()) { list.getString(it) }.toSet(), json.optInt("focusGoal", 60))
}

private fun FocusSession.json() = JSONObject().put("id", id).put("label", label).put("profile", profile.name)
    .put("previous", previous.name).put("target", target).put("work", work).put("rest", rest)
    .put("started", started).put("boot", boot).put("anchor", anchor).put("elapsed", elapsed)
    .put("paused", paused).put("dnd", dnd).toString()

private fun readSession(value: String?): FocusSession? = value?.let {
    val j = JSONObject(it)
    FocusSession(j.getString("id"), j.getString("label"), Profile.valueOf(j.getString("profile")),
        Profile.valueOf(j.getString("previous")), j.getLong("target"), j.getLong("work"), j.getLong("rest"),
        j.getLong("started"), j.getInt("boot"), j.getLong("anchor"), j.getLong("elapsed"),
        j.getBoolean("paused"), j.getBoolean("dnd"))
}

private fun rows(value: String?): List<FocusRecord> {
    val array = JSONArray(value ?: "[]")
    return List(array.length()) { index ->
        val j = array.getJSONObject(index)
        FocusRecord(j.getString("id"), j.getString("label"), Profile.valueOf(j.getString("profile")),
            j.getLong("end"), j.getLong("focused"), j.getBoolean("complete"))
    }
}
