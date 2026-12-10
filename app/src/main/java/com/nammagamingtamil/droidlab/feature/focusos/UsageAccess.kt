package com.nammagamingtamil.droidlab.feature.focusos

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UsageAccess(private val context: Context) {
    fun granted(): Boolean = context.getSystemService(AppOpsManager::class.java)
        .unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) ==
        AppOpsManager.MODE_ALLOWED

    suspend fun spans(from: Long, until: Long): List<UsageSpan>? = withContext(Dispatchers.IO) {
        if (!granted()) return@withContext null
        val stream = context.getSystemService(UsageStatsManager::class.java)
            .queryEvents(from - 86_400_000L, until) ?: return@withContext null
        val event = UsageEvents.Event()
        val events = buildList {
            while (stream.hasNextEvent() && stream.getNextEvent(event)) {
                val kind = when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> 1
                    UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> 2
                    UsageEvents.Event.DEVICE_SHUTDOWN, UsageEvents.Event.DEVICE_STARTUP,
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.KEYGUARD_SHOWN -> 3
                    else -> continue
                }
                val pkg = event.packageName.orEmpty()
                if (kind == 3 || pkg.isNotBlank()) add(UsageEvent(event.timeStamp, pkg, event.className.orEmpty(), kind))
            }
        }
        if (events.isEmpty()) null else foregroundSpans(events, from, until)
    }

    fun label(pkg: String): String = runCatching {
        context.packageManager.getApplicationInfo(pkg, 0).loadLabel(context.packageManager).toString()
    }.getOrDefault(pkg)
}

internal fun usageDay(daysAgo: Int = 0): Long = dayBoundary(LocalDate.now().minusDays(daysAgo.toLong()), ZoneId.systemDefault())
