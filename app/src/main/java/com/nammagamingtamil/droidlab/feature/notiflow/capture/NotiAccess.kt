package com.nammagamingtamil.droidlab.feature.notiflow.capture

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.nammagamingtamil.droidlab.feature.notiflow.data.*
import com.nammagamingtamil.droidlab.feature.notiflow.domain.*
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

class NotiAccess(private val context: Context, internal val effectiveProfile: suspend () -> com.nammagamingtamil.droidlab.core.model.Profile) {
    val repository = NotiRepository(context)
    val preferences = NotiPreferences(context)
    val learner = NotiAdaptiveLearner(
        FileLearningStore(File(context.applicationContext.filesDir, "droid_engine/notiflow_learner.json")),
    )
    val learnedRevision = MutableStateFlow(0)
    val permission = MutableStateFlow(false)
    val connected = MutableStateFlow(false)
    val captureError = MutableStateFlow(false)
    val live = MutableStateFlow<Map<String, ActiveActions>>(emptyMap())
    internal var listener: NotiListener? = null

    fun refresh(): Boolean {
        val granted = if (Build.VERSION.SDK_INT >= 30) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.isNotificationListenerAccessGranted(ComponentName(context, NotiListener::class.java))
        } else {
            context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)
        }
        permission.value = granted
        if (!granted) {
            connected.value = false
            live.value = emptyMap()
        }
        return granted
    }

    fun settingsIntent() = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    fun open(activity: android.app.Activity, entry: Entry): OpenOutcome {
        if (activity.isFinishing || activity.isDestroyed) return OpenOutcome.Unavailable
        val original = if (refresh() && connected.value) listener?.contentIntent(entry) else null
        val options = if (Build.VERSION.SDK_INT >= 34) {
            android.app.ActivityOptions.makeBasic().apply {
                pendingIntentBackgroundActivityStartMode = android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            }.toBundle()
        } else null
        return launchWithFallback(
            original = original?.let { pending ->
                {
                    if (Build.VERSION.SDK_INT >= 31 && pending.isActivity) {
                        activity.startIntentSender(pending.intentSender, null, 0, 0, 0, options)
                    } else {
                        pending.send(activity, 0, null, null, null, null, options)
                    }
                }
            },
            fallback = {
                val manager = activity.packageManager
                if (Build.VERSION.SDK_INT >= 33) {
                    val sender = manager.getLaunchIntentSenderForPackage(entry.pkg)
                    activity.startIntentSender(sender, null, 0, 0, 0, options)
                } else {
                    val intent = manager.getLaunchIntentForPackage(entry.pkg)
                        ?: throw android.content.ActivityNotFoundException()
                    activity.startActivity(intent)
                }
            },
            onOriginalFailed = {
                original?.let { listener?.markIntentConsumed(entry, it) }
            },
        )
    }

    fun request(entry: Entry, action: Action, minutes: Int): Boolean =
        refresh() && listener?.manual(entry, action, minutes) == true

    suspend fun recordCategoryOverride(entry: Entry, category: Category, settings: NotiSettings) {
        val reason = "Manual category override (${category.name})"
        repository.change(entry.id) {
            it.copy(
                category = category,
                manualCategory = true,
                decisionReason = reason,
                suggestedCategory = null,
            )
        }
        if (settings.intelligenceEnabled) {
            withContext(Dispatchers.IO) {
                learner.recordFeedback(
                    itemId = entry.id,
                    input = LearningInput(
                        notice = entry.notice(),
                        topicConfig = settings.topicConfig(),
                        excluded = entry.pkg in settings.excluded,
                        metadataOnly = entry.pkg in settings.metadata,
                    ),
                    category = category,
                )
            }
            learnedRevision.value += 1
        }
    }

    suspend fun recordInterestFeedback(entry: Entry, interest: InterestDecision, settings: NotiSettings): Boolean {
        repository.change(entry.id) { it.copy(interestPrediction = interest.name) }
        if (!settings.intelligenceEnabled) return false
        val recorded = withContext(Dispatchers.IO) {
            learner.recordFeedback(
                itemId = entry.id,
                input = LearningInput(
                    notice = entry.notice(),
                    topicConfig = settings.topicConfig(),
                    excluded = entry.pkg in settings.excluded,
                    metadataOnly = entry.pkg in settings.metadata,
                ),
                interest = interest,
            )
        }
        if (recorded) learnedRevision.value += 1
        return recorded
    }

    suspend fun removeLearnedFeature(featureKey: String): Boolean {
        val removed = withContext(Dispatchers.IO) { learner.removeFeature(featureKey) }
        if (removed) learnedRevision.value += 1
        return removed
    }

    suspend fun resetLearning() {
        withContext(Dispatchers.IO) { learner.reset() }
        learnedRevision.value += 1
    }
}

data class ActiveActions(val open: Boolean, val clearable: Boolean)
