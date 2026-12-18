package com.nammagamingtamil.droidlab.feature.notiflow

import com.nammagamingtamil.droidlab.core.engine.*
import com.nammagamingtamil.droidlab.feature.notiflow.domain.*
import java.io.File
import java.time.LocalTime
import kotlin.system.measureTimeMillis
import org.junit.Assert.*
import org.junit.Rule as JUnitRule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class NotiAdaptiveLearningTest {
    @get:JUnitRule
    val tempFolder = TemporaryFolder()

    @Test fun learnsNarrowPatternAfterOneOrTwoConsistentCorrections() {
        val engine = NotiAdaptiveLearner()
        val first = Notice("com.slack", "Sprint planning starts", "Backend room 2", "eng-updates")
        assertFalse(engine.predictCategory(LearningInput(first)).reliable)

        assertTrue(engine.recordFeedback("e1", LearningInput(first), category = Category.Work, timestamp = 100L))

        val related = Notice("com.slack", "Sprint retro summary", "Notes posted", "eng-updates")
        val catPred = engine.predictCategory(LearningInput(related))
        assertTrue(catPred.reliable)
        assertEquals(Category.Work, catPred.label)
        assertFalse(catPred.explanation.contains("%"))
        assertTrue(catPred.explanation.isNotBlank())
    }

    @Test fun requiresBroaderEvidenceBeforeGeneralizingAcrossUnrelatedApps() {
        val engine = NotiAdaptiveLearner()
        val yt1 = Notice("com.google.android.youtube", "Ollama local quantization benchmark", "LLM notes", "5")
        engine.recordFeedback("y1", LearningInput(yt1), interest = InterestDecision.Keep, timestamp = 10L)

        val redditPost = Notice("com.reddit.frontpage", "Ollama local quantization discussion", "r/LocalLLaMA", "trending")
        assertFalse(engine.predictInterest(LearningInput(redditPost)).reliable)

        val xPost = Notice("com.twitter.android", "Local LLM agent running with Ollama", "Thread", "for_you")
        engine.recordFeedback("x1", LearningInput(xPost), interest = InterestDecision.Keep, timestamp = 20L)
        assertFalse(engine.predictInterest(LearningInput(redditPost)).reliable)

        val hnPost = Notice("com.news.ycombinator", "Ollama server tips for local LLM inference", "Tech links", "digest")
        engine.recordFeedback("h1", LearningInput(hnPost), interest = InterestDecision.Keep, timestamp = 30L)

        val generalized = engine.predictInterest(LearningInput(redditPost))
        assertTrue(generalized.reliable)
        assertEquals(InterestDecision.Keep, generalized.label)
    }

    @Test fun keepsCategoryAndInterestPredictionsSeparate() {
        val engine = NotiAdaptiveLearner()
        val newsletter1 = Notice("com.substack.app", "Android Kernel & Linux Newsletter", "Issue 14", "newsletters")
        val newsletter2 = Notice("com.substack.app", "Linux Kernel & Cybersecurity Digest", "Issue 15", "newsletters")

        engine.recordFeedback("s1", LearningInput(newsletter1), category = Category.Work, interest = InterestDecision.Keep, timestamp = 10L)
        engine.recordFeedback("s2", LearningInput(newsletter2), category = Category.Work, interest = InterestDecision.Keep, timestamp = 20L)

        val probe = Notice("com.substack.app", "Linux Weekly Kernel Issue 16", "Summary", "newsletters")
        assertEquals(Category.Work, engine.predictCategory(LearningInput(probe)).label)
        assertEquals(InterestDecision.Keep, engine.predictInterest(LearningInput(probe)).label)

        // Category-only feedback does not fabricate an Interest prediction.
        val mediaNotice = Notice("com.spotify.music", "Release Radar", "Fresh tracks", "recs")
        engine.recordFeedback("m1", LearningInput(mediaNotice), category = Category.Media, timestamp = 30L)
        engine.recordFeedback("m2", LearningInput(mediaNotice.copy(title = "Release Radar Mix")), category = Category.Media, timestamp = 40L)
        assertEquals(Category.Media, engine.predictCategory(LearningInput(mediaNotice)).label)
        assertEquals(InterestDecision.Neutral, engine.predictInterest(LearningInput(mediaNotice)).label)
        assertFalse(engine.predictInterest(LearningInput(mediaNotice)).reliable)
    }

    @Test fun handlesConflictingFeedbackConservatively() {
        val engine = NotiAdaptiveLearner()
        val mixedChannel = "5"
        val tech = Notice("com.google.android.youtube", "Local AI coding walkthrough", "Ollama setup", mixedChannel)
        val food = Notice("com.google.android.youtube", "Spicy street food mukbang", "Best recipes", mixedChannel)

        engine.recordFeedback("c1", LearningInput(tech), interest = InterestDecision.Keep, timestamp = 10L)
        engine.recordFeedback("c2", LearningInput(food), interest = InterestDecision.NotInterested, timestamp = 20L)

        // Ambiguous unrelated video in same mixed channel must remain conservative Neutral.
        val ambiguous = Notice("com.google.android.youtube", "Sunday pottery art tour", "Relaxing workshop", mixedChannel)
        val prediction = engine.predictInterest(LearningInput(ambiguous))
        assertFalse(prediction.reliable)
        assertEquals(InterestDecision.Neutral, prediction.label)
    }

    @Test fun excludesSensitiveOtpExcludedAndMetadataOnlyNotificationsFromTraining() {
        val engine = NotiAdaptiveLearner()
        val otp = Notice("com.bank.app", "Verification Code", "Your OTP 824135 is valid for 5m", "security")
        val critical = Notice("com.alarm.app", "Fire Alert", "Evacuate building", "alerts", critical = true)
        val maskedOnly = Notice("com.private.app", "••••", "••••", "direct")
        val normal = Notice("com.demo.app", "Promo", "Weekend event", "events")

        assertFalse(engine.recordFeedback("o1", LearningInput(otp), category = Category.System))
        assertFalse(engine.recordFeedback("c1", LearningInput(critical), interest = InterestDecision.NotInterested))
        assertFalse(engine.recordFeedback("m1", LearningInput(maskedOnly), category = Category.Personal))
        assertFalse(engine.recordFeedback("ex1", LearningInput(normal, excluded = true), category = Category.Promotions))
        assertFalse(engine.recordFeedback("md1", LearningInput(normal, metadataOnly = true), category = Category.Promotions))

        assertTrue(engine.summarizeLearned().isEmpty())
    }

    @Test fun deduplicatesRepeatedUpdatesAndReversesOnChangedFeedback() {
        val engine = NotiAdaptiveLearner()
        val promo = Notice("com.shop.app", "Flash Sale Deals", "50% off electronics", "deals")

        assertTrue(engine.recordFeedback("same-id", LearningInput(promo), interest = InterestDecision.NotInterested, timestamp = 10L))
        // Repeated notification update with identical feedback must NOT duplicate-train.
        assertFalse(engine.recordFeedback("same-id", LearningInput(promo), interest = InterestDecision.NotInterested, timestamp = 20L))

        val before = engine.summarizeLearned().first { it.key.startsWith("chan|") }
        assertEquals(1, before.interestCounts[InterestDecision.NotInterested.name] ?: 0)

        // Owner corrects feedback on the same item to Keep: reverses previous delta cleanly.
        assertTrue(engine.recordFeedback("same-id", LearningInput(promo), interest = InterestDecision.Keep, timestamp = 30L))
        val after = engine.summarizeLearned().first { it.key.startsWith("chan|") }
        assertEquals(0, after.interestCounts[InterestDecision.NotInterested.name] ?: 0)
        assertEquals(1, after.interestCounts[InterestDecision.Keep.name] ?: 0)
    }

    @Test fun explicitRulesAndManualOverridesBeatLearnedPredictions() {
        val engine = NotiAdaptiveLearner()
        val sample = Notice("com.demo.app", "Release note", "Build finished", "builds")
        engine.recordFeedback("r1", LearningInput(sample), category = Category.Work, interest = InterestDecision.NotInterested, timestamp = 10L)
        engine.recordFeedback("r2", LearningInput(sample.copy(title = "Release note v2")), category = Category.Work, interest = InterestDecision.NotInterested, timestamp = 20L)

        val explicitRule = Rule(
            id = 10,
            name = "Keep releases",
            action = Action.Allow,
            conditions = listOf(Condition(Field.Channel, Operator.Equals, "builds")),
        )
        val combined = evaluateWithIntelligence(
            notice = sample,
            ordered = listOf(explicitRule),
            time = LocalTime.NOON,
            classifier = engine,
            autoCategorizeLearned = true,
        )
        // Explicit rule wins; learned NotInterested never converts into auto-dismiss.
        assertEquals(explicitRule, combined.decision.rule)
        assertNotEquals(Action.Dismiss, combined.decision.rule?.action)

        // Without rule, learned high-evidence category assists unknown category while manualCategory locks it.
        val unruled = evaluateWithIntelligence(
            notice = sample.copy(platformCategory = ""),
            ordered = emptyList(),
            time = LocalTime.NOON,
            classifier = engine,
            autoCategorizeLearned = true,
        )
        assertEquals(Category.Work, unruled.decision.category)

        val drafts = engine.suggestRuleDrafts(existingRules = emptyList())
        assertTrue(drafts.any { it.isDismissalSuggestion && !it.rule.enabled })
    }

    @Test fun persistsAcrossRestartHandlesCorruptFileAndResetsCleanly() {
        val storeFile = File(tempFolder.root, "notiflow_learner.json")
        val corruptBackup = File(tempFolder.root, "notiflow_learner.corrupt.json")
        val learnerA = NotiAdaptiveLearner(store = FileLearningStore(storeFile))
        val msg = Notice("com.demo.chat", "Project Update", "Review pull request", "team")
        learnerA.recordFeedback("p1", LearningInput(msg), category = Category.Work, interest = InterestDecision.Keep, timestamp = 50L)
        learnerA.recordFeedback("p2", LearningInput(msg.copy(title = "Project Update 2")), category = Category.Work, interest = InterestDecision.Keep, timestamp = 60L)

        val learnerB = NotiAdaptiveLearner(store = FileLearningStore(storeFile))
        val reloaded = learnerB.predictCategory(LearningInput(msg))
        assertTrue(reloaded.reliable)
        assertEquals(Category.Work, reloaded.label)

        // Corrupt JSON must not crash and must quarantine original corrupt file.
        storeFile.writeText("{corrupt_json_payload!!!")
        val recovered = NotiAdaptiveLearner(store = FileLearningStore(storeFile))
        assertTrue(recovered.hadCorruptBackup)
        assertTrue(corruptBackup.exists())
        assertTrue(recovered.summarizeLearned().isEmpty())

        // Reset clears both state and persisted files.
        learnerB.reset()
        assertTrue(learnerB.summarizeLearned().isEmpty())
    }

    @Test fun enforcesBoundedStorageAndFastExecutionTime() {
        val engine = NotiAdaptiveLearner()
        val elapsedMs = measureTimeMillis {
            repeat(1_000) { i ->
                val notice = Notice(
                    pkg = "com.app.${i % 90}",
                    title = "Topic_$i Alpha_${i % 400} Beta_${(i * 7) % 300}",
                    body = "Body_$i details for alert",
                    channel = "ch_${i % 80}",
                )
                val cat = Category.entries[i % (Category.entries.size - 1)]
                val interest = if (i % 2 == 0) InterestDecision.Keep else InterestDecision.NotInterested
                engine.recordFeedback("item-$i", LearningInput(notice), category = cat, interest = interest, timestamp = i.toLong())
            }
        }
        assertTrue("Learned feature map exceeded bounded cap", engine.featureCount() <= NotiAdaptiveLearner.MAX_TOTAL_FEATURES)
        assertTrue("Dedup log exceeded bounded cap", engine.feedbackRecordCount() <= NotiAdaptiveLearner.MAX_FEEDBACK_RECORDS)
        assertTrue("1000 incremental updates took too long: ${elapsedMs}ms", elapsedMs < 2_000L)
    }

    @Test fun selectiveFeatureRemovalAndManualOverrideRespectPrecedence() {
        val engine = NotiAdaptiveLearner()
        val msg = Notice("com.chat.work", "Team Standup", "Daily notes", "standup")
        val other = Notice("com.media.app", "New Album", "Listen now", "releases")
        engine.recordFeedback("f1", LearningInput(msg), category = Category.Work, timestamp = 10L)
        engine.recordFeedback("f2", LearningInput(other), category = Category.Media, timestamp = 20L)

        // Manual override beats both heuristic and learned category.
        val overridden = evaluateWithIntelligence(
            notice = msg,
            ordered = emptyList(),
            time = LocalTime.NOON,
            classifier = engine,
            autoCategorizeLearned = true,
            manualCategoryOverride = Category.Personal,
        )
        assertEquals(Category.Personal, overridden.decision.category)
        assertNull(overridden.suggestedCategory)

        // Removing the standup channel feature drops only that feature while preserving unrelated learned items.
        val chanKey = engine.summarizeLearned().first { it.key.startsWith("chan|com.chat.work|") }.key
        assertTrue(engine.removeFeature(chanKey))
        assertTrue(engine.summarizeLearned().any { it.key.contains("com.media.app") })
    }
}
