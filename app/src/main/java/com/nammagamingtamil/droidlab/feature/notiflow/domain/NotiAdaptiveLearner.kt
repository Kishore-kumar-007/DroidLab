package com.nammagamingtamil.droidlab.feature.notiflow.domain

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.nammagamingtamil.droidlab.core.engine.AdaptiveClassifier
import com.nammagamingtamil.droidlab.core.engine.FeatureSignal
import com.nammagamingtamil.droidlab.core.engine.HeadPrediction
import com.nammagamingtamil.droidlab.core.engine.LearnedEntrySummary
import java.io.File
import java.time.LocalTime
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write
import kotlin.math.max

enum class InterestDecision { Keep, NotInterested, Neutral }

data class LearningInput(
    val notice: Notice,
    val topicConfig: TopicConfig = TopicConfig.DEFAULT,
    val excluded: Boolean = false,
    val metadataOnly: Boolean = false,
)

data class LearnedRuleDraft(
    val key: String,
    val rule: Rule,
    val evidenceSummary: String,
    val isDismissalSuggestion: Boolean,
)

data class IntelligenceResult(
    val decision: Decision,
    val suggestedCategory: Category?,
    val interestPrediction: HeadPrediction<InterestDecision>,
    val categoryPrediction: HeadPrediction<Category>,
)

interface LearningStore {
    fun load(): LoadOutcome
    fun save(snapshot: AdaptiveStateSnapshot)
    fun clear()

    data class LoadOutcome(
        val snapshot: AdaptiveStateSnapshot,
        val recoveredCorrupt: Boolean = false,
    )
}

data class FeatureBucketState(
    val key: String = "",
    val displayLabel: String = "",
    val isNarrow: Boolean = false,
    val weight: Int = 1,
    val pkg: String = "",
    val channel: String = "",
    val categoryCounts: MutableMap<String, Int> = linkedMapOf(),
    val interestCounts: MutableMap<String, Int> = linkedMapOf(),
    var lastUpdated: Long = 0L,
) {
    fun totalEvidence(): Int = categoryCounts.values.sum() + interestCounts.values.sum()
    fun isEmpty(): Boolean = totalEvidence() <= 0
}

data class FeedbackRecordState(
    val itemId: String = "",
    val timestamp: Long = 0L,
    val category: String? = null,
    val interest: String? = null,
    val featureKeys: List<String> = emptyList(),
)

data class AdaptiveStateSnapshot(
    val version: Int = SCHEMA_VERSION,
    val features: MutableMap<String, FeatureBucketState> = linkedMapOf(),
    val feedbackLog: MutableList<FeedbackRecordState> = mutableListOf(),
) {
    companion object {
        const val SCHEMA_VERSION = 1
    }
}

class FileLearningStore(private val targetFile: File) : LearningStore {
    private val gson: Gson = GsonBuilder().create()
    private val corruptBackup: File
        get() = File(
            targetFile.parentFile,
            targetFile.nameWithoutExtension + ".corrupt." + targetFile.extension.ifEmpty { "json" },
        )

    override fun load(): LearningStore.LoadOutcome {
        if (!targetFile.exists()) return LearningStore.LoadOutcome(AdaptiveStateSnapshot())
        return runCatching {
            val raw = targetFile.readText()
            if (raw.isBlank()) return@runCatching LearningStore.LoadOutcome(AdaptiveStateSnapshot())
            val parsed = gson.fromJson(raw, AdaptiveStateSnapshot::class.java)
            val safeFeatures: Any? = parsed?.features
            val safeLog: Any? = parsed?.feedbackLog
            if (parsed == null || parsed.version != AdaptiveStateSnapshot.SCHEMA_VERSION ||
                safeFeatures == null || safeLog == null
            ) {
                quarantineCorrupt(raw)
                LearningStore.LoadOutcome(AdaptiveStateSnapshot(), recoveredCorrupt = true)
            } else {
                LearningStore.LoadOutcome(parsed)
            }
        }.getOrElse {
            runCatching { quarantineCorrupt(targetFile.readText()) }
            LearningStore.LoadOutcome(AdaptiveStateSnapshot(), recoveredCorrupt = true)
        }
    }

    override fun save(snapshot: AdaptiveStateSnapshot) {
        val parent = targetFile.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        val temp = File(parent, targetFile.name + ".tmp")
        temp.writeText(gson.toJson(snapshot))
        if (!temp.renameTo(targetFile)) {
            targetFile.writeText(temp.readText())
            temp.delete()
        }
    }

    override fun clear() {
        runCatching { targetFile.delete() }
        runCatching { File(targetFile.parentFile, targetFile.name + ".tmp").delete() }
        runCatching { corruptBackup.delete() }
    }

    private fun quarantineCorrupt(raw: String) {
        val parent = targetFile.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        corruptBackup.writeText(raw)
    }
}

class NotiAdaptiveLearner(
    private val store: LearningStore? = null,
) : AdaptiveClassifier<LearningInput, Category, InterestDecision> {

    private val lock = ReentrantReadWriteLock()
    private val state: AdaptiveStateSnapshot
    @Volatile
    var hadCorruptBackup: Boolean = false
        private set

    init {
        val loaded = store?.load()
        state = loaded?.snapshot ?: AdaptiveStateSnapshot()
        hadCorruptBackup = loaded?.recoveredCorrupt == true
        pruneLocked()
    }

    override fun predictCategory(input: LearningInput): HeadPrediction<Category> = lock.read {
        if (!isEligibleInput(input)) {
            return@read HeadPrediction(
                label = Category.Unknown,
                supportScore = 0,
                runnerUpScore = 0,
                matchingReasons = emptyList(),
                reliable = false,
                explanation = "Learning skipped for protected, excluded, or metadata-only content",
            )
        }
        val signals = extractSignals(input.notice, input.topicConfig)
        scoreHead(
            signals = signals,
            candidates = Category.entries.filter { it != Category.Unknown },
            defaultLabel = Category.Unknown,
            countsSelector = { bucket -> bucket.categoryCounts },
            nameOf = { it.name },
            headTitle = "category",
        )
    }

    override fun predictInterest(input: LearningInput): HeadPrediction<InterestDecision> = lock.read {
        if (!isEligibleInput(input)) {
            return@read HeadPrediction(
                label = InterestDecision.Neutral,
                supportScore = 0,
                runnerUpScore = 0,
                matchingReasons = emptyList(),
                reliable = false,
                explanation = "Learning skipped for protected, excluded, or metadata-only content",
            )
        }
        val signals = extractSignals(input.notice, input.topicConfig)
        scoreHead(
            signals = signals,
            candidates = listOf(InterestDecision.Keep, InterestDecision.NotInterested),
            defaultLabel = InterestDecision.Neutral,
            countsSelector = { bucket -> bucket.interestCounts },
            nameOf = { it.name },
            headTitle = "interest",
        )
    }

    override fun recordFeedback(
        itemId: String,
        input: LearningInput,
        category: Category?,
        interest: InterestDecision?,
        timestamp: Long,
    ): Boolean = lock.write {
        if (itemId.isBlank() || !isEligibleInput(input)) return@write false
        val signals = extractSignals(input.notice, input.topicConfig)
        if (signals.isEmpty()) return@write false

        val existingIndex = state.feedbackLog.indexOfFirst { it.itemId == itemId }
        val existing = if (existingIndex >= 0) state.feedbackLog[existingIndex] else null

        val normalizedCategory = when (category) {
            null -> existing?.category
            Category.Unknown -> null
            else -> category.name
        }
        val normalizedInterest = when (interest) {
            null -> existing?.interest
            InterestDecision.Neutral -> null
            else -> interest.name
        }

        if (existing != null &&
            existing.category == normalizedCategory &&
            existing.interest == normalizedInterest
        ) {
            return@write false
        }

        if (existing == null && normalizedCategory == null && normalizedInterest == null) {
            return@write false
        }

        val keysChangedCat = existing?.category != normalizedCategory
        val keysChangedInt = existing?.interest != normalizedInterest

        if (existing != null) {
            if (keysChangedCat && existing.category != null) {
                adjustCountsLocked(existing.featureKeys, existing.category, delta = -1, isCategory = true, timestamp = timestamp)
            }
            if (keysChangedInt && existing.interest != null) {
                adjustCountsLocked(existing.featureKeys, existing.interest, delta = -1, isCategory = false, timestamp = timestamp)
            }
            state.feedbackLog.removeAt(existingIndex)
        }

        val activeKeys = signals.map { it.key }
        signals.forEach { signal ->
            val bucket = state.features.getOrPut(signal.key) {
                FeatureBucketState(
                    key = signal.key,
                    displayLabel = signal.displayLabel,
                    isNarrow = signal.isNarrowPattern,
                    weight = signal.weight,
                    pkg = input.notice.pkg.lowercase(),
                    channel = input.notice.channel,
                    lastUpdated = timestamp,
                )
            }
            bucket.lastUpdated = max(bucket.lastUpdated, timestamp)
        }

        if (keysChangedCat && normalizedCategory != null) {
            adjustCountsLocked(activeKeys, normalizedCategory, delta = +1, isCategory = true, timestamp = timestamp)
        }
        if (keysChangedInt && normalizedInterest != null) {
            adjustCountsLocked(activeKeys, normalizedInterest, delta = +1, isCategory = false, timestamp = timestamp)
        }

        if (normalizedCategory != null || normalizedInterest != null) {
            state.feedbackLog += FeedbackRecordState(
                itemId = itemId,
                timestamp = timestamp,
                category = normalizedCategory,
                interest = normalizedInterest,
                featureKeys = activeKeys,
            )
        }

        pruneLocked()
        store?.save(state)
        true
    }

    override fun removeFeature(featureKey: String): Boolean = lock.write {
        val removed = state.features.remove(featureKey) != null
        if (removed) store?.save(state)
        removed
    }

    override fun summarizeLearned(): List<LearnedEntrySummary> = lock.read {
        state.features.values
            .filter { !it.isEmpty() }
            .sortedWith(
                compareByDescending<FeatureBucketState> { it.totalEvidence() }
                    .thenByDescending { it.lastUpdated },
            )
            .map { bucket ->
                LearnedEntrySummary(
                    key = bucket.key,
                    displayLabel = bucket.displayLabel,
                    isNarrow = bucket.isNarrow,
                    categoryCounts = bucket.categoryCounts.toMap(),
                    interestCounts = bucket.interestCounts.toMap(),
                    lastUpdated = bucket.lastUpdated,
                )
            }
    }

    override fun reset() {
        lock.write {
            state.features.clear()
            state.feedbackLog.clear()
            hadCorruptBackup = false
            store?.clear()
        }
    }

    fun featureCount(): Int = lock.read { state.features.size }
    fun feedbackRecordCount(): Int = lock.read { state.feedbackLog.size }

    fun suggestRuleDrafts(existingRules: List<Rule>): List<LearnedRuleDraft> = lock.read {
        state.features.values
            .asSequence()
            .filter { it.key.startsWith("chan|") && it.pkg.isNotBlank() && it.channel.isNotBlank() }
            .sortedByDescending { it.totalEvidence() }
            .mapNotNull { bucket ->
                val keepCount = bucket.interestCounts[InterestDecision.Keep.name] ?: 0
                val dismissCount = bucket.interestCounts[InterestDecision.NotInterested.name] ?: 0
                val alreadyHasRule = existingRules.any { rule ->
                    rule.pkg.equals(bucket.pkg, true) &&
                        rule.conditions.any { it.field == Field.Channel && it.value.equals(bucket.channel, true) }
                }
                if (alreadyHasRule) return@mapNotNull null

                when {
                    dismissCount >= 2 && keepCount == 0 -> {
                        val rule = Rule(
                            name = "Learned filter: ${bucket.displayLabel}",
                            enabled = false,
                            pkg = bucket.pkg,
                            conditions = listOf(Condition(Field.Channel, Operator.Equals, bucket.channel)),
                            action = Action.Dismiss,
                        )
                        LearnedRuleDraft(
                            key = "${bucket.key}|dismiss",
                            rule = rule,
                            evidenceSummary = "Marked Not interested $dismissCount times on ${bucket.displayLabel}",
                            isDismissalSuggestion = true,
                        )
                    }
                    keepCount >= 2 && dismissCount == 0 -> {
                        val rule = Rule(
                            name = "Learned keep: ${bucket.displayLabel}",
                            enabled = false,
                            pkg = bucket.pkg,
                            conditions = listOf(Condition(Field.Channel, Operator.Equals, bucket.channel)),
                            action = Action.Allow,
                        )
                        LearnedRuleDraft(
                            key = "${bucket.key}|keep",
                            rule = rule,
                            evidenceSummary = "Marked Keep $keepCount times on ${bucket.displayLabel}",
                            isDismissalSuggestion = false,
                        )
                    }
                    else -> {
                        val bestCat = bucket.categoryCounts.entries.maxByOrNull { it.value }
                        val catOther = bucket.categoryCounts.entries
                            .filter { it.key != bestCat?.key }
                            .sumOf { it.value }
                        val catEnum = bestCat?.key?.let { name -> Category.entries.firstOrNull { it.name == name } }
                        if (bestCat != null && bestCat.value >= 2 && catOther == 0 && catEnum != null) {
                            val rule = Rule(
                                name = "Learned ${catEnum.name}: ${bucket.displayLabel}",
                                enabled = false,
                                pkg = bucket.pkg,
                                conditions = listOf(Condition(Field.Channel, Operator.Equals, bucket.channel)),
                                action = Action.Categorize,
                                category = catEnum,
                            )
                            LearnedRuleDraft(
                                key = "${bucket.key}|cat|${catEnum.name}",
                                rule = rule,
                                evidenceSummary = "Categorized as ${catEnum.name} ${bestCat.value} times on ${bucket.displayLabel}",
                                isDismissalSuggestion = false,
                            )
                        } else null
                    }
                }
            }
            .take(MAX_SUGGESTION_DRAFTS)
            .toList()
    }

    private fun <L> scoreHead(
        signals: List<FeatureSignal>,
        candidates: List<L>,
        defaultLabel: L,
        countsSelector: (FeatureBucketState) -> Map<String, Int>,
        nameOf: (L) -> String,
        headTitle: String,
    ): HeadPrediction<L> {
        if (signals.isEmpty()) {
            return HeadPrediction(defaultLabel, 0, 0, emptyList(), false, "No eligible local features to evaluate")
        }

        val narrowScores = mutableMapOf<L, Int>()
        val broadScores = mutableMapOf<L, Int>()
        val maxBroadNetByLabel = mutableMapOf<L, Int>()
        val reasonsByLabel = mutableMapOf<L, MutableList<String>>()

        for (signal in signals) {
            val bucket = state.features[signal.key] ?: continue
            val counts = countsSelector(bucket)
            if (counts.isEmpty()) continue
            val totalForHead = counts.values.sum()

            for (candidate in candidates) {
                val count = counts[nameOf(candidate)] ?: 0
                if (count <= 0) continue
                val otherCount = totalForHead - count
                val netCount = (count - otherCount).coerceAtLeast(0)
                if (netCount == 0) continue
                val contribution = netCount * signal.weight
                if (signal.isNarrowPattern) {
                    narrowScores[candidate] = (narrowScores[candidate] ?: 0) + contribution
                } else {
                    broadScores[candidate] = (broadScores[candidate] ?: 0) + contribution
                    val prevMax = maxBroadNetByLabel[candidate] ?: 0
                    if (netCount > prevMax) maxBroadNetByLabel[candidate] = netCount
                }
                reasonsByLabel.getOrPut(candidate) { mutableListOf() }
                    .add("${bucket.displayLabel} (+$count)")
            }
        }

        val totalByLabel = candidates.associateWith { (narrowScores[it] ?: 0) + (broadScores[it] ?: 0) }
        val ranked = totalByLabel.entries.sortedByDescending { it.value }
        val best = ranked.firstOrNull()
        val second = ranked.getOrNull(1)
        val bestScore = best?.value ?: 0
        val secondScore = second?.value ?: 0
        val bestLabel = best?.key ?: defaultLabel
        val margin = bestScore - secondScore

        if (best == null || bestScore == 0) {
            return HeadPrediction(
                label = defaultLabel,
                supportScore = 0,
                runnerUpScore = 0,
                matchingReasons = emptyList(),
                reliable = false,
                explanation = "No clear learned $headTitle yet — insufficient local evidence",
            )
        }

        val narrowScore = narrowScores[bestLabel] ?: 0
        val broadScore = broadScores[bestLabel] ?: 0
        val maxBroadNet = maxBroadNetByLabel[bestLabel] ?: 0

        val narrowQualified = narrowScore >= MIN_NARROW_SCORE && margin >= MIN_NARROW_SCORE
        val broadQualified = maxBroadNet >= MIN_BROAD_EVENTS && broadScore >= MIN_BROAD_SCORE && margin >= MIN_BROAD_SCORE
        val reliable = (narrowQualified || broadQualified) && (secondScore == 0 || bestScore >= secondScore * 2)

        return if (reliable) {
            val reasons = reasonsByLabel[bestLabel].orEmpty().distinct().take(3)
            val basis = if (narrowQualified) "local app/channel pattern" else "recurring cross-app pattern ($maxBroadNet confirmations)"
            HeadPrediction(
                label = bestLabel,
                supportScore = bestScore,
                runnerUpScore = secondScore,
                matchingReasons = reasons,
                reliable = true,
                explanation = "Learned ${nameOf(bestLabel)} via $basis: ${reasons.joinToString(", ")}",
            )
        } else {
            HeadPrediction(
                label = defaultLabel,
                supportScore = bestScore,
                runnerUpScore = secondScore,
                matchingReasons = reasonsByLabel[bestLabel].orEmpty().distinct().take(2),
                reliable = false,
                explanation = "Conservative fallback on $headTitle — evidence is mixed or too early to generalize",
            )
        }
    }

    private fun adjustCountsLocked(
        keys: List<String>,
        labelName: String,
        delta: Int,
        isCategory: Boolean,
        timestamp: Long,
    ) {
        keys.forEach { key ->
            val bucket = state.features[key] ?: return@forEach
            val counts = if (isCategory) bucket.categoryCounts else bucket.interestCounts
            val next = (counts[labelName] ?: 0) + delta
            if (next <= 0) counts.remove(labelName) else counts[labelName] = next
            bucket.lastUpdated = max(bucket.lastUpdated, timestamp)
            if (bucket.isEmpty()) state.features.remove(key)
        }
    }

    private fun pruneLocked() {
        while (state.feedbackLog.size > MAX_FEEDBACK_RECORDS) {
            state.feedbackLog.removeAt(0)
        }
        evictGroupLocked(prefixList = listOf("chan|", "org|"), maxAllowed = MAX_NARROW_FEATURES)
        evictGroupLocked(prefixList = listOf("ptok|"), maxAllowed = MAX_SCOPED_TOKENS)
        evictGroupLocked(prefixList = listOf("topic|", "gtok|"), maxAllowed = MAX_BROAD_FEATURES)
    }

    private fun evictGroupLocked(prefixList: List<String>, maxAllowed: Int) {
        val matching = state.features.values.filter { b -> prefixList.any { b.key.startsWith(it) } }
        if (matching.size <= maxAllowed) return
        val toRemove = matching
            .sortedWith(compareBy<FeatureBucketState> { it.totalEvidence() }.thenBy { it.lastUpdated })
            .take(matching.size - maxAllowed)
        toRemove.forEach { state.features.remove(it.key) }
    }

    private fun isEligibleInput(input: LearningInput): Boolean {
        val n = input.notice
        if (input.excluded || input.metadataOnly || n.critical || isSensitive(n)) return false
        val enriched = enrichNotice(n, input.topicConfig)
        if (enriched.origin == NotificationOrigin.AlertOrSafety ||
            "severe_weather" in enriched.topics ||
            "security_alert" in enriched.topics
        ) {
            return false
        }
        val rawText = "${n.title} ${n.body} ${n.channelName}".replace("••••", " ").trim()
        val alphaCount = rawText.count { it.isLetter() }
        return alphaCount >= 3 || (n.channel.isNotBlank() && rawText.isNotEmpty())
    }

    internal fun extractSignals(notice: Notice, topicConfig: TopicConfig): List<FeatureSignal> {
        val enriched = enrichNotice(notice, topicConfig)
        val pkg = enriched.pkg.trim().lowercase()
        if (pkg.isEmpty()) return emptyList()
        val pkgShort = pkg.substringAfterLast('.')
        val signals = linkedMapOf<String, FeatureSignal>()

        val chId = enriched.channel.trim()
        val chLabel = enriched.channelName.trim().ifEmpty { chId }
        if (chId.isNotEmpty() || enriched.channelName.isNotBlank()) {
            val chanKey = "chan|$pkg|${chId.ifEmpty { chLabel.lowercase() }}"
            signals[chanKey] = FeatureSignal(
                key = chanKey,
                displayLabel = "$pkgShort · $chLabel",
                isNarrowPattern = true,
                weight = WEIGHT_CHANNEL,
            )
        }

        if (enriched.origin != NotificationOrigin.Unknown) {
            val orgKey = "org|$pkg|${enriched.origin.name.lowercase()}"
            signals[orgKey] = FeatureSignal(
                key = orgKey,
                displayLabel = "$pkgShort · ${enriched.origin.name}",
                isNarrowPattern = true,
                weight = WEIGHT_ORIGIN,
            )
        }

        enriched.topics.forEach { topic ->
            val topicKey = "topic|$topic"
            signals[topicKey] = FeatureSignal(
                key = topicKey,
                displayLabel = "Topic: $topic",
                isNarrowPattern = false,
                weight = WEIGHT_TOPIC,
            )
        }

        val tokens = tokenize("${enriched.title} ${enriched.body} ${enriched.sender}")
        tokens.take(MAX_SCOPED_PER_ITEM).forEach { token ->
            val pKey = "ptok|$pkg|$token"
            signals[pKey] = FeatureSignal(
                key = pKey,
                displayLabel = "$pkgShort: \"$token\"",
                isNarrowPattern = true,
                weight = WEIGHT_SCOPED_TOKEN,
            )
        }
        tokens.take(MAX_BROAD_PER_ITEM).forEach { token ->
            val gKey = "gtok|$token"
            signals[gKey] = FeatureSignal(
                key = gKey,
                displayLabel = "Keyword: \"$token\"",
                isNarrowPattern = false,
                weight = WEIGHT_BROAD_TOKEN,
            )
        }
        return signals.values.toList()
    }

    private fun tokenize(text: String): List<String> = text
        .replace("••••", " ")
        .lowercase()
        .split(TOKEN_SPLIT_REGEX)
        .asSequence()
        .map { it.trim() }
        .filter { token ->
            token.length >= 3 &&
                token !in STOP_WORDS &&
                token.any(Char::isLetter) &&
                !token.all(Char::isDigit)
        }
        .distinct()
        .toList()

    companion object {
        const val MAX_NARROW_FEATURES = 64
        const val MAX_SCOPED_TOKENS = 256
        const val MAX_BROAD_FEATURES = 192
        const val MAX_TOTAL_FEATURES = MAX_NARROW_FEATURES + MAX_SCOPED_TOKENS + MAX_BROAD_FEATURES
        const val MAX_FEEDBACK_RECORDS = 500
        private const val MAX_SUGGESTION_DRAFTS = 8

        private const val WEIGHT_CHANNEL = 4
        private const val WEIGHT_SCOPED_TOKEN = 3
        private const val WEIGHT_ORIGIN = 2
        private const val WEIGHT_TOPIC = 2
        private const val WEIGHT_BROAD_TOKEN = 1

        private const val MIN_NARROW_SCORE = 6
        private const val MIN_BROAD_EVENTS = 3
        private const val MIN_BROAD_SCORE = 5

        private const val MAX_SCOPED_PER_ITEM = 8
        private const val MAX_BROAD_PER_ITEM = 6

        private val TOKEN_SPLIT_REGEX = Regex("""[^a-z0-9_+]+""")
        private val STOP_WORDS = setOf(
            "the", "and", "for", "you", "your", "with", "from", "this", "that", "have",
            "are", "was", "were", "has", "new", "video", "post", "posts", "today", "just",
            "now", "more", "out", "all", "about", "into", "over", "near", "check", "see",
        )
    }
}

fun evaluateWithIntelligence(
    notice: Notice,
    ordered: List<Rule>,
    time: LocalTime,
    topicConfig: TopicConfig = TopicConfig.DEFAULT,
    classifier: AdaptiveClassifier<LearningInput, Category, InterestDecision>? = null,
    autoCategorizeLearned: Boolean = false,
    manualCategoryOverride: Category? = null,
    excluded: Boolean = false,
    metadataOnly: Boolean = false,
): IntelligenceResult {
    val enriched = enrichNotice(notice, topicConfig)
    val base = evaluateDetailedPreEnriched(enriched, ordered, time)
    val learningInput = LearningInput(enriched, topicConfig, excluded = excluded, metadataOnly = metadataOnly)

    val catPred = if (!base.protected && classifier != null) {
        classifier.predictCategory(learningInput)
    } else {
        HeadPrediction(Category.Unknown, 0, 0, emptyList(), false, "")
    }
    val intPred = if (!base.protected && classifier != null) {
        classifier.predictInterest(learningInput)
    } else {
        HeadPrediction(InterestDecision.Neutral, 0, 0, emptyList(), false, "")
    }

    if (base.protected) {
        return IntelligenceResult(base, null, intPred, catPred)
    }

    if (manualCategoryOverride != null && manualCategoryOverride != Category.Unknown) {
        return IntelligenceResult(
            decision = base.copy(
                category = manualCategoryOverride,
                explanation = "Manual category override (${manualCategoryOverride.name})",
            ),
            suggestedCategory = null,
            interestPrediction = intPred,
            categoryPrediction = catPred,
        )
    }

    if (base.rule != null) {
        val suggestion = catPred.takeIf { it.reliable && it.label != Category.Unknown && it.label != base.category }?.label
        return IntelligenceResult(base, suggestion, intPred, catPred)
    }

    val applyLearnedCat = autoCategorizeLearned &&
        catPred.reliable &&
        catPred.label != Category.Unknown

    val finalDecision = if (applyLearnedCat) {
        base.copy(
            category = catPred.label,
            explanation = catPred.explanation,
        )
    } else if (intPred.reliable && intPred.label != InterestDecision.Neutral) {
        val prefix = if (base.explanation.isNotBlank()) "${base.explanation}; " else ""
        base.copy(explanation = "$prefix${intPred.explanation}")
    } else {
        base
    }

    val suggestion = if (!applyLearnedCat && catPred.reliable && catPred.label != Category.Unknown && catPred.label != finalDecision.category) {
        catPred.label
    } else null

    return IntelligenceResult(finalDecision, suggestion, intPred, catPred)
}
