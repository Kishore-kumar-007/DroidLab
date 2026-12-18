package com.nammagamingtamil.droidlab.feature.notiflow.capture

import android.app.Notification
import android.app.Person
import android.content.ComponentName
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.nammagamingtamil.droidlab.app.LabApplication
import com.nammagamingtamil.droidlab.feature.notiflow.data.*
import com.nammagamingtamil.droidlab.feature.notiflow.domain.*
import java.security.MessageDigest
import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first

class NotiListener : NotificationListenerService() {
    private val access get() = (application as LabApplication).noti
    private val repository get() = access.repository
    private val dao get() = repository.dao
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val jobs = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private val active = mutableMapOf<String, StatusBarNotification>()
    private val identities = mutableMapOf<String, String>()
    private val consumedIntents = ConsumedIntentTracker<android.app.PendingIntent>()
    private var enabled = false
    private var settingsJob: Job? = null
    private val pendingExpiry = PendingExpiryScheduler { waitMs, block ->
        scope.launch {
            delay(waitMs)
            block()
        }
    }
    private var epoch = 0

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            for (job in jobs) {
                try {
                    job()
                    access.captureError.value = false
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    access.captureError.value = true
                }
            }
        }
    }

    private fun schedulePendingExpiry() {
        pendingExpiry.request {
            enqueue { repository.clean(access.preferences.settings.first().days) }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        if (!access.refresh()) return
        epoch++
        access.listener = this
        access.connected.value = true
        settingsJob?.cancel()
        settingsJob = scope.launch {
            var previous: NotiSettings? = null
            access.preferences.settings.collectLatest { settings ->
                enabled = settings.capture
                if (!enabled) {
                    active.clear()
                    identities.clear()
                    consumedIntents.clear()
                    publish()
                }
                val old = previous
                previous = settings
                if (enabled && (old == null || !old.capture || old.excluded != settings.excluded ||
                        old.metadata != settings.metadata)) {
                    val snapshot = runCatching { activeNotifications?.toList() }.getOrNull()
                    if (snapshot != null) {
                        active.clear()
                        snapshot.filter { it.packageName !in settings.excluded }.forEach { active[digest(it.key)] = it }
                        identities.keys.retainAll(active.keys)
                        val session = epoch
                        enqueue {
                            if (session == epoch && access.refresh()) {
                                val keys = snapshot.mapTo(hashSetOf()) { digest(it.key) }
                                dao.active().filter { it.key !in keys }.forEach { markRemoved(it, null) }
                                for (sbn in snapshot) capture(sbn, imported = true, session)
                            }
                        }
                    }
                }
                enqueue { repository.clean(settings.days) }
            }
        }
    }

    override fun onListenerDisconnected() {
        disconnect()
        super.onListenerDisconnected()
        if (access.refresh()) {
            scope.launch {
                delay(1_000)
                if (!access.connected.value && access.refresh()) {
                    runCatching { requestRebind(ComponentName(this@NotiListener, NotiListener::class.java)) }
                }
            }
        }
    }

    override fun onDestroy() {
        disconnect()
        jobs.close()
        scope.cancel()
        super.onDestroy()
    }

    private fun disconnect() {
        epoch++
        settingsJob?.cancel()
        pendingExpiry.cancel()
        enabled = false
        if (access.listener === this) {
            access.listener = null
            access.connected.value = false
            access.live.value = emptyMap()
            access.refresh()
        }
        active.clear()
        identities.clear()
        consumedIntents.clear()
        publish()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!enabled || !access.connected.value) return
        val key = digest(sbn.key)
        active[key] = sbn
        consumedIntents.clearIfChanged(key, sbn.notification.contentIntent)
        val session = epoch
        enqueue { capture(sbn, imported = false, session) }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap, reason: Int) {
        val key = digest(sbn.key)
        active.remove(key)
        identities.remove(key)
        consumedIntents.remove(key)
        publish()
        enqueue { dao.latest(key)?.takeIf { it.state == "active" }?.let { markRemoved(it, reason) } }
    }

    private suspend fun markRemoved(entry: Entry, reason: Int?) {
        repository.change(entry.id) { current ->
            val known = current.outcome in setOf("pending", "unconfirmed") &&
                System.currentTimeMillis() - current.requestedAt in 0..30_000
            val outcome = when {
                known && current.action == Action.Snooze && reason == REASON_SNOOZED -> "snoozed"
                known && current.action == Action.Dismiss && reason == REASON_LISTENER_CANCEL -> "dismissed"
                current.outcome == "pending" -> "unconfirmed"
                else -> current.outcome
            }
            val userDismissed = reason == REASON_CANCEL || reason == REASON_CANCEL_ALL
            val guard = if (current.action == Action.Snooze && reason != REASON_SNOOZED) 0 else current.guardUntil
            current.copy(state = if (userDismissed || outcome == "dismissed") "dismissed" else "removed",
                outcome = outcome, reason = reason,
                filteredByRule = current.filteredByRule || (current.automatic && outcome in setOf("snoozed", "dismissed")),
                guardUntil = if (reason == REASON_SNOOZED) {
                    maxOf(guard, System.currentTimeMillis() + 15 * 60_000)
                } else guard)
        }
    }

    private suspend fun capture(sbn: StatusBarNotification, imported: Boolean, session: Int) {
        if (epoch != session || !access.refresh()) return
        val settings = access.preferences.settings.first()
        val key = digest(sbn.key)
        if (!settings.capture || sbn.packageName in settings.excluded) {
            active.remove(key, sbn)
            return
        }
        val now = System.currentTimeMillis()
        val previous = dao.latest(key)
        val same = previous?.state == "active"
        val returning = previous != null && !same && previous.guardUntil > now
        if (isStaleReplay(previous?.lastPost, sbn.postTime, same, imported, returning)) return
        val base = previous?.takeIf { same || returning }
        val fresh = isNewDelivery(base != null, imported, returning)
        val notification = sbn.notification
        val summary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0
        val metadata = sbn.packageName in settings.metadata
        val extras = notification.extras
        val ranking = Ranking()
        val hasRanking = runCatching { currentRanking?.getRanking(sbn.key, ranking) == true }.getOrDefault(false)
        val rawChannelName = if (hasRanking) ranking.channel?.name?.clean().orEmpty().take(160) else ""
        val rawSender = extractSenderMetadata(extras)
        val raw = Notice(
            pkg = sbn.packageName,
            title = extras.getCharSequence(Notification.EXTRA_TITLE).clean(),
            body = listOf(
                extras.getCharSequence(Notification.EXTRA_TEXT).clean(),
                extras.getCharSequence(Notification.EXTRA_BIG_TEXT).clean(),
                extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES).orEmpty()
                    .take(12).joinToString("\n") { it.clean() }.clean(),
            ).filter(String::isNotBlank).distinct().joinToString("\n"),
            channel = notification.channelId.orEmpty().take(256),
            platformCategory = notification.category.orEmpty().take(64),
            critical = protected(sbn),
            channelName = rawChannelName,
            sender = rawSender,
        )
        val sensitive = isSensitive(raw)
        val notice = raw.copy(
            title = if (metadata || sensitive) "" else redact(raw.title),
            body = if (metadata || sensitive) "" else redact(raw.body),
            channel = if (sensitive) "" else redact(raw.channel),
            channelName = if (metadata || sensitive) "" else redact(raw.channelName),
            sender = if (metadata || sensitive) "" else redact(raw.sender),
            critical = raw.critical || sensitive,
        )
        val topicConfig = settings.topicConfig()
        val result = if (fresh && !summary && base?.deleted != true) {
            val rules = repository.rulesFor(access.effectiveProfile())
            withContext(Dispatchers.Default) {
                evaluateWithIntelligence(
                    notice = notice,
                    ordered = rules,
                    time = LocalTime.now(),
                    topicConfig = topicConfig,
                    classifier = if (settings.intelligenceEnabled) access.learner else null,
                    autoCategorizeLearned = settings.intelligenceEnabled && settings.autoCategorizeLearned,
                    excluded = sbn.packageName in settings.excluded,
                    metadataOnly = metadata,
                )
            }
        } else {
            IntelligenceResult(
                decision = Decision(classify(notice)),
                suggestedCategory = null,
                interestPrediction = com.nammagamingtamil.droidlab.core.engine.HeadPrediction(
                    InterestDecision.Neutral, 0, 0, emptyList(), false, "",
                ),
                categoryPrediction = com.nammagamingtamil.droidlab.core.engine.HeadPrediction(
                    Category.Unknown, 0, 0, emptyList(), false, "",
                ),
            )
        }
        val decision = result.decision
        val rule = decision.rule
        val safeOrigin = if (metadata || sensitive) NotificationOrigin.Unknown.name else decision.origin.name
        val safeTopics = if (metadata || sensitive) "" else decision.topics.sorted().joinToString(",")
        val safeInterest = if (metadata || sensitive || !result.interestPrediction.reliable) {
            InterestDecision.Neutral.name
        } else {
            result.interestPrediction.label.name
        }
        val safeSuggested = if (metadata || sensitive) null else result.suggestedCategory?.name
        val label = withContext(Dispatchers.IO) {
            runCatching { packageManager.getApplicationInfo(sbn.packageName, 0).loadLabel(packageManager).toString().take(160) }
                .getOrDefault(sbn.packageName)
        }
        val title = notice.title
        val body = if (metadata || sensitive) "" else redact(extras.getCharSequence(Notification.EXTRA_TEXT).clean())
        val expanded = notice.body.take(3_000).takeIf { it != body }.orEmpty()
        val conversation = if (!metadata && !sensitive) extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?.clean()?.takeIf(String::isNotBlank)?.let(::redact) else null
        val groupingKey = if (!sensitive) {
            notification.shortcutId?.let { digest("${sbn.packageName}:$it") }
                ?: sbn.groupKey.takeIf { sbn.isGroup }?.let(::digest)
        } else null
        val stamp = base?.posted ?: sbn.postTime
        val proposed = Entry(
            id = base?.id ?: UUID.randomUUID().toString(),
            key = key,
            pkg = sbn.packageName,
            label = label,
            title = title,
            body = body,
            expanded = expanded,
            channel = notice.channel,
            platformCategory = notice.platformCategory,
            conversation = conversation,
            groupKey = groupingKey,
            posted = stamp,
            received = base?.received ?: now,
            lastPost = sbn.postTime,
            updated = now,
            logDelivery = fresh && !summary,
            summary = summary,
            imported = imported,
            critical = notice.critical,
            category = decision.category,
            ruleId = rule?.id,
            ruleName = rule?.name,
            action = rule?.action,
            outcome = when {
                rule?.destructive == true -> if (settings.automation && !metadata) "eligible" else "blocked"
                rule != null -> "applied"
                decision.protected -> "protected"
                else -> "none"
            },
            channelName = notice.channelName,
            sender = notice.sender,
            origin = safeOrigin,
            topics = safeTopics,
            decisionReason = if (sensitive) decision.explanation else if (metadata) "" else decision.explanation,
            suggestedCategory = safeSuggested,
            interestPrediction = safeInterest,
        )
        if (epoch != session || !access.refresh()) return
        if (base == null) dao.put(proposed)
        else repository.change(base.id) { current ->
            if (current.deleted) current.copy(state = "active", reason = null, lastPost = sbn.postTime)
            else {
                val preserveInterest = current.interestPrediction != InterestDecision.Neutral.name
                current.copy(
                    label = label, title = title, body = body, expanded = expanded, channel = notice.channel,
                    conversation = conversation, groupKey = proposed.groupKey, platformCategory = notice.platformCategory,
                    critical = notice.critical, state = "active", reason = null, lastPost = sbn.postTime,
                    updated = if (current.title != title || current.body != body || current.expanded != expanded) now else current.updated,
                    category = if (current.manualCategory || current.ruleId != null) current.category else decision.category,
                    channelName = notice.channelName,
                    sender = notice.sender,
                    origin = if (current.origin != NotificationOrigin.Unknown.name) current.origin else safeOrigin,
                    topics = safeTopics.ifEmpty { current.topics },
                    decisionReason = if (current.manualCategory || current.ruleId != null) current.decisionReason else proposed.decisionReason,
                    suggestedCategory = if (current.manualCategory) null else (safeSuggested ?: current.suggestedCategory),
                    interestPrediction = if (preserveInterest) current.interestPrediction else safeInterest,
                )
            }
        }
        if (active[key] === sbn) {
            identities[key] = proposed.id
            publish()
        }
        if (proposed.outcome == "eligible" && rule != null) issue(proposed, rule.action, rule.minutes, automatic = true, expected = sbn)
        if (base == null) repository.clean(settings.days, now)
    }

    fun contentIntent(entry: Entry): android.app.PendingIntent? {
        if (identities[entry.key] != entry.id) return null
        val intent = active[entry.key]?.notification?.contentIntent ?: return null
        return intent.takeUnless { consumedIntents.isConsumed(entry.key, it) }
    }

    fun markIntentConsumed(entry: Entry, intent: android.app.PendingIntent) {
        if (identities[entry.key] != entry.id) return
        if (active[entry.key]?.notification?.contentIntent === intent) {
            consumedIntents.markConsumed(entry.key, intent)
            publish()
        }
    }

    fun manual(entry: Entry, action: Action, minutes: Int): Boolean {
        if (identities[entry.key] != entry.id || active[entry.key]?.isClearable != true) return false
        val expected = active[entry.key] ?: return false
        enqueue { issue(entry, action, minutes, automatic = false, expected = expected) }
        return true
    }

    private suspend fun issue(
        entry: Entry, action: Action, minutes: Int, automatic: Boolean, expected: StatusBarNotification,
    ) {
        val settings = access.preferences.settings.first()
        val sbn = active[entry.key]
        val current = dao.entry(entry.id) ?: return
        val valid = enabled && access.refresh() && access.connected.value && settings.capture &&
            entry.pkg !in settings.excluded && sbn === expected && sbn.isClearable && !protected(sbn) && !current.critical &&
            identities[entry.key] == entry.id && current.state == "active" && !current.deleted &&
            current.outcome != "pending" && (!automatic || (settings.automation && !current.critical &&
                entry.pkg !in settings.metadata && current.outcome == "eligible"))
        if (!valid || sbn == null) {
            if (automatic) repository.change(entry.id) { if (it.outcome == "eligible") it.copy(outcome = "blocked") else it }
            return
        }
        val now = System.currentTimeMillis()
        val duration = minutes.coerceIn(1, 1440) * 60_000L
        repository.change(entry.id) {
            it.copy(action = action, outcome = "pending", automatic = automatic, requestedAt = now,
                guardUntil = if (action == Action.Snooze) now + duration + DAY else 0)
        }
        val latest = access.preferences.settings.first()
        if (!access.refresh() || active[entry.key] !== sbn || !access.connected.value ||
            !latest.capture || entry.pkg in latest.excluded ||
            (automatic && (!latest.automation || entry.pkg in latest.metadata))) {
            repository.change(entry.id) { it.copy(outcome = "unconfirmed") }
            return
        }
        try {
            if (action == Action.Snooze) snoozeNotification(sbn.key, duration) else cancelNotification(sbn.key)
            schedulePendingExpiry()
        } catch (_: RuntimeException) {
            repository.change(entry.id) { it.copy(outcome = "failed", guardUntil = 0) }
        }
    }

    private fun publish() {
        if (access.listener !== this) return
        access.live.value = identities.mapNotNull { (key, id) ->
            val sbn = active[key] ?: return@mapNotNull null
            val intent = sbn.notification.contentIntent
            id to ActiveActions(intent != null && !consumedIntents.isConsumed(key, intent), sbn.isClearable && !protected(sbn))
        }.toMap()
    }

    private fun enqueue(job: suspend () -> Unit) { jobs.trySend(job) }

    private fun protected(sbn: StatusBarNotification): Boolean {
        val notification = sbn.notification
        return !sbn.isClearable || sbn.isOngoing ||
            notification.flags and (Notification.FLAG_FOREGROUND_SERVICE or Notification.FLAG_GROUP_SUMMARY) != 0 ||
            notification.category in setOf("call", "alarm", "emergency", "navigation") ||
            sbn.packageName == "android" || sbn.packageName == "com.android.systemui"
    }
}

private fun extractSenderMetadata(extras: Bundle?): String {
    if (extras == null) return ""
    return runCatching {
        val messageSender = readMessagingSender(extras)
        if (messageSender.isNotBlank()) return@runCatching messageSender
        val personList: ArrayList<Person>? = if (Build.VERSION.SDK_INT >= 33) {
            extras.getParcelableArrayList(Notification.EXTRA_PEOPLE_LIST, Person::class.java)
        } else {
            @Suppress("DEPRECATION")
            extras.getParcelableArrayList(Notification.EXTRA_PEOPLE_LIST)
        }
        val firstPerson = personList?.firstOrNull()?.name?.clean().orEmpty()
        if (firstPerson.isNotBlank()) return@runCatching firstPerson.take(120)
        extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE).clean().take(120)
    }.getOrDefault("")
}

private fun readMessagingSender(extras: Bundle): String {
    val rawMessages = if (Build.VERSION.SDK_INT >= 33) {
        extras.getParcelableArray(Notification.EXTRA_MESSAGES, android.os.Parcelable::class.java)
    } else {
        @Suppress("DEPRECATION")
        extras.getParcelableArray(Notification.EXTRA_MESSAGES)
    } ?: return ""
    val latest = rawMessages.lastOrNull() as? Bundle ?: return ""
    val senderPerson = if (Build.VERSION.SDK_INT >= 33) {
        latest.getParcelable("sender_person", Person::class.java)
    } else {
        @Suppress("DEPRECATION")
        latest.getParcelable("sender_person")
    }
    val personName = senderPerson?.name?.clean().orEmpty()
    if (personName.isNotBlank()) return personName.take(120)
    return latest.getCharSequence("sender").clean().take(120)
}

private fun CharSequence?.clean() = (this?.take(2_000)?.toString() ?: "").trim()
private fun digest(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
