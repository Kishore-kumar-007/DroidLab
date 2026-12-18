package com.nammagamingtamil.droidlab.core.engine

/**
 * Normalized evidence signal extracted from a local domain item for lightweight adaptive learning.
 */
data class FeatureSignal(
    val key: String,
    val displayLabel: String,
    val isNarrowPattern: Boolean = false,
    val weight: Int = 1,
)

/**
 * Deterministic result from one classifier head with human-readable local evidence reasoning.
 */
data class HeadPrediction<L>(
    val label: L,
    val supportScore: Int,
    val runnerUpScore: Int,
    val matchingReasons: List<String>,
    val reliable: Boolean,
    val explanation: String,
)

/**
 * Summary of one learned local feature bucket suitable for inspection, undo, or selective removal.
 */
data class LearnedEntrySummary(
    val key: String,
    val displayLabel: String,
    val isNarrow: Boolean,
    val categoryCounts: Map<String, Int>,
    val interestCounts: Map<String, Int>,
    val lastUpdated: Long,
)

/**
 * Lightweight on-device incremental classifier interface shared by DroidEngine features.
 * Implementations must remain offline, bounded in memory/storage, and free of background polling.
 */
interface AdaptiveClassifier<Input, CatLabel, IntLabel> {
    fun predictCategory(input: Input): HeadPrediction<CatLabel>
    fun predictInterest(input: Input): HeadPrediction<IntLabel>
    fun recordFeedback(
        itemId: String,
        input: Input,
        category: CatLabel? = null,
        interest: IntLabel? = null,
        timestamp: Long = System.currentTimeMillis(),
    ): Boolean

    fun removeFeature(featureKey: String): Boolean
    fun summarizeLearned(): List<LearnedEntrySummary>
    fun reset()
}
