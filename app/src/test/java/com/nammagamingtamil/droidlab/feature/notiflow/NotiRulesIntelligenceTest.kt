package com.nammagamingtamil.droidlab.feature.notiflow

import com.google.gson.JsonParser
import com.nammagamingtamil.droidlab.feature.notiflow.data.ConditionConverter
import com.nammagamingtamil.droidlab.feature.notiflow.data.Entry
import com.nammagamingtamil.droidlab.feature.notiflow.data.NOTI_MIGRATION_2_3_STATEMENTS
import com.nammagamingtamil.droidlab.feature.notiflow.data.SavedRule
import com.nammagamingtamil.droidlab.feature.notiflow.domain.*
import java.io.File
import java.sql.DriverManager
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class NotiRulesIntelligenceTest {
    private val noon = LocalTime.NOON

    @Test fun nestedAndOrNotGroupsAndWordBoundaryMatchCorrectly() {
        val rule = Rule(
            name = "Tech not mukbang",
            action = Action.Allow,
            conditionTree = ConditionNode.And(
                listOf(
                    ConditionNode.Leaf(Condition(Field.Channel, Operator.Equals, "5")),
                    ConditionNode.Or(
                        listOf(
                            ConditionNode.Leaf(Condition(Field.Title, Operator.ContainsWord, "AI")),
                            ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "tech")),
                        )
                    ),
                    ConditionNode.Not(
                        ConditionNode.Leaf(Condition(Field.Title, Operator.ContainsWord, "mukbang"))
                    ),
                )
            ),
        )
        val aiVideo = Notice("com.google.android.youtube", "Local AI coding guide", "", "5")
        val dailyBrief = Notice("com.google.android.youtube", "Daily morning briefing", "", "5")
        val mukbangTitle = Notice("com.google.android.youtube", "AI robot mukbang challenge", "", "5")

        assertTrue(matches(rule, aiVideo, noon))
        assertFalse(matches(rule, dailyBrief, noon)) // "daily" must not match word "AI"
        assertFalse(matches(rule, mukbangTitle, noon))
    }

    @Test fun conditionTreeCodecRoundTripsNestedAstAndHandlesCorruptInput() {
        val tree = ConditionNode.And(
            listOf(
                ConditionNode.Leaf(Condition(Field.Origin, Operator.Equals, "Recommendation")),
                ConditionNode.Not(
                    ConditionNode.Or(
                        listOf(
                            ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "tech")),
                            ConditionNode.Leaf(Condition(Field.Sender, Operator.Contains, "Alex")),
                        )
                    )
                ),
            )
        )
        val encoded = ConditionTreeCodec.encode(tree)
        assertEquals(tree, ConditionTreeCodec.decode(encoded))
        assertNull(ConditionTreeCodec.decode("{not-valid-json"))
        assertNull(ConditionTreeCodec.decode(""))

        val legacyAnd = Rule(conditions = listOf(Condition(Field.Title, Operator.Contains, "hi")), any = false)
        assertTrue(legacyAnd.effectiveTree() is ConditionNode.And)
        val legacyOr = Rule(conditions = listOf(Condition(Field.Title, Operator.Contains, "hi")), any = true)
        assertTrue(legacyOr.effectiveTree() is ConditionNode.Or)
    }

    @Test fun originAnalyzerDistinguishesSubscriptionRecommendationAndUnknown() {
        val sub = Notice("com.google.android.youtube", "New video from Creator", "", "1", channelName = "Subscriptions")
        val revSub = Notice("app.revanced.android.youtube", "Creator uploaded a video", "", "1")
        val rec = Notice("com.google.android.youtube", "Watch next: Kotlin Coroutines", "", "5", channelName = "Recommendations")
        val unknown = Notice("com.google.android.youtube", "Weekend Vlog", "", "generic_notifications")

        assertEquals(NotificationOrigin.Subscription, detectOrigin(sub))
        assertEquals(NotificationOrigin.Subscription, detectOrigin(revSub))
        assertEquals(NotificationOrigin.Recommendation, detectOrigin(rec))
        assertEquals(NotificationOrigin.Unknown, detectOrigin(unknown))
    }

    @Test fun personalSmartFilterIsDisabledByDefaultAndFiltersOnlyIntendedTargets() {
        val disabledPreset = personalSmartFilterPreset()
        assertTrue(disabledPreset.isNotEmpty())
        assertTrue(disabledPreset.all { !it.enabled })
        assertTrue(disabledPreset.all { it.presetId == PERSONAL_SMART_FILTER_PRESET_ID })

        val enabledPreset = disabledPreset.map { it.copy(enabled = true) }

        val routineWeather = Notice("com.coloros.weather2", "Today's Weather", "Partly cloudy, 29°C", "oppo.oplus.weather.remind_info")
        val severeWeather = Notice("com.coloros.weather2", "Red Alert: Cyclone Warning", "Heavy rainfall and flash flood warning issued", "oppo.oplus.weather.remind_info")
        assertEquals(Action.Dismiss, evaluateDetailed(routineWeather, enabledPreset, noon).rule?.action)
        assertEquals(Action.Allow, evaluateDetailed(severeWeather, enabledPreset, noon).rule?.action)

        val igPromo = Notice("com.instagram.android", "New Shopping Drops", "Check out trending highlights", "ig_shopping_drops")
        val igDm = Notice("com.instagram.android", "Alex", "Hey, are you free today?", "ig_direct", "msg", sender = "Alex")
        val igSecurity = Notice("com.instagram.android", "Security Alert", "Unrecognized login attempt near Mumbai", "ig_alerts")
        assertEquals(Action.Dismiss, evaluateDetailed(igPromo, enabledPreset, noon).rule?.action)
        assertEquals(Action.Allow, evaluateDetailed(igDm, enabledPreset, noon).rule?.action)
        assertEquals(Action.Allow, evaluateDetailed(igSecurity, enabledPreset, noon).rule?.action)

        val bmsPromo = Notice("com.bt.bms", "Weekend Blockbusters", "Flat 20% off! Book now for trending shows", "fcm_fallback_notification_channel", "promo")
        val bmsTicket = Notice("com.bt.bms", "Booking Confirmed", "2 tickets for Dune: Part Two, Seat G12, M-Ticket ready", "general")
        assertEquals(Action.Dismiss, evaluateDetailed(bmsPromo, enabledPreset, noon).rule?.action)
        assertEquals(Action.Allow, evaluateDetailed(bmsTicket, enabledPreset, noon).rule?.action)

        val ytSubFood = Notice("com.google.android.youtube", "Street Food Recipe Uploaded", "Watch this new recipe video", "1", channelName = "Subscriptions")
        val ytTechRec = Notice("app.revanced.android.youtube", "Local LLMs with Ollama on Linux", "Android development & cybersecurity workflow", "5", channelName = "Recommendations")
        val ytFoodRec = Notice("com.google.android.youtube", "10 Street Food Recipes & Mukbang", "Spicy cooking vlog", "5", channelName = "Recommendations")
        val ytAmbiguousUnknown = Notice("com.google.android.youtube", "Tasty Street Food Recipe", "New post", "generic_notifications")
        val ytGameRec = Notice("com.google.android.youtube", "Recommended for you: Elden Ring Lore", "Full walkthrough", "5")
        val foodOrder = Notice("in.swiggy.android", "Order Delivered", "Your biryani cooking order has arrived", "orders")
        val techCookingMetaphor = Notice("com.google.android.youtube", "Cooking up a local AI Python agent", "Ollama & Java backend", "5")

        assertEquals(Action.Allow, evaluateDetailed(ytSubFood, enabledPreset, noon).rule?.action)
        assertEquals(Action.Allow, evaluateDetailed(ytTechRec, enabledPreset, noon).rule?.action)
        assertEquals(Action.Dismiss, evaluateDetailed(ytFoodRec, enabledPreset, noon).rule?.action)
        assertNull(evaluateDetailed(ytAmbiguousUnknown, enabledPreset, noon).rule)
        assertNull(evaluateDetailed(ytGameRec, enabledPreset, noon).rule)
        assertNull(evaluateDetailed(foodOrder, enabledPreset, noon).rule)
        assertEquals(Action.Allow, evaluateDetailed(techCookingMetaphor, enabledPreset, noon).rule?.action)
    }

    @Test fun editableTopicListsControlTechRetentionAndFoodFiltering() {
        val enabledPreset = personalSmartFilterPreset().map { it.copy(enabled = true) }
        val customTopics = TopicConfig(
            techKeywords = TopicConfig.DEFAULT.techKeywords + "rust",
            unwantedKeywords = TopicConfig.DEFAULT.unwantedKeywords - "cooking" - "cook",
        )
        val rustRec = Notice("com.google.android.youtube", "Async Rust systems guide", "", "5")
        val cookingOnlyRec = Notice("com.google.android.youtube", "Slow Sunday Cooking Session", "", "5")

        assertEquals(Action.Allow, evaluateDetailed(rustRec, enabledPreset, noon, customTopics).rule?.action)
        assertNull(evaluateDetailed(cookingOnlyRec, enabledPreset, noon, customTopics).rule)
    }

    @Test fun ruleSetSimulationEvaluatesOrderedRulesWithExplanations() {
        val preset = personalSmartFilterPreset().map { it.copy(enabled = true) }
        val items = listOf(
            Notice("com.google.android.youtube", "Local Ollama LLM setup", "", "5") to noon,
            Notice("com.google.android.youtube", "Street food mukbang", "", "5") to noon,
            Notice("com.example.bank", "OTP 824135", "Your verification code", "alerts") to noon,
        )
        val simulated = simulateRuleSet(preset, items)
        assertEquals(3, simulated.size)
        assertEquals(Action.Allow, simulated[0].decision.rule?.action)
        assertTrue(simulated[0].decision.explanation.isNotBlank())
        assertFalse(simulated[0].decision.explanation.contains("%"))
        assertEquals(Action.Dismiss, simulated[1].decision.rule?.action)
        assertTrue(simulated[2].decision.protected)
        assertNull(simulated[2].decision.rule)
    }

    @Test fun conditionConverterPreservesLegacyJsonAndSurvivesCorruption() {
        val converter = ConditionConverter()
        val legacyJson = """[{"field":"Title","operator":"Contains","value":"OTP"}]"""
        assertEquals(listOf(Condition(Field.Title, Operator.Contains, "OTP")), converter.decode(legacyJson))
        assertEquals(emptyList<Condition>(), converter.decode("not json"))
        assertEquals(emptyList<Condition>(), converter.decode("""[{"field":"FutureField","operator":"Contains","value":"x"}]"""))
    }

    @Test fun roomMigration2To3PreservesLegacyRowsAndMatchesExportedSchema() {
        val schemaDir = listOf(
            File("schemas/com.nammagamingtamil.droidlab.feature.notiflow.data.NotiDatabase"),
            File("app/schemas/com.nammagamingtamil.droidlab.feature.notiflow.data.NotiDatabase"),
        ).firstOrNull { it.isDirectory }
        assertNotNull("Expected exported Room schema directory", schemaDir)
        val v2Root = JsonParser.parseString(File(schemaDir!!, "2.json").readText()).asJsonObject
            .getAsJsonObject("database")
        val v3Root = JsonParser.parseString(File(schemaDir, "3.json").readText()).asJsonObject
            .getAsJsonObject("database")

        val connection = org.sqlite.JDBC().connect("jdbc:sqlite::memory:", java.util.Properties())
            ?: DriverManager.getConnection("jdbc:sqlite::memory:")
        connection.use { conn ->
            conn.createStatement().use { stmt ->
                v2Root.getAsJsonArray("entities").forEach { entityElem ->
                    val entity = entityElem.asJsonObject
                    val tableName = entity.get("tableName").asString
                    val createSql = entity.get("createSql").asString.replace("\${TABLE_NAME}", tableName)
                    stmt.execute(createSql)
                    entity.getAsJsonArray("indices").forEach { idxElem ->
                        val idxSql = idxElem.asJsonObject.get("createSql").asString
                            .replace("\${TABLE_NAME}", tableName)
                        stmt.execute(idxSql)
                    }
                }
                stmt.execute(
                    """
                    INSERT INTO Entry (
                        id, key, pkg, label, title, body, expanded, channel, platformCategory,
                        conversation, groupKey, posted, received, lastPost, updated, logDelivery,
                        summary, imported, critical, state, reason, read, pinned, archived,
                        category, manualCategory, ruleId, ruleName, action, outcome,
                        guardUntil, deleted, automatic, requestedAt, filteredByRule
                    ) VALUES (
                        'e1', 'k1', 'com.example.app', 'Example', 'Legacy title', 'Legacy body', '',
                        'alerts', 'msg', NULL, NULL, 1000, 1000, 1000, 1000, 1,
                        0, 0, 0, 'active', NULL, 0, 0, 0,
                        'Personal', 1, NULL, NULL, NULL, 'none',
                        0, 0, 0, 0, 0
                    )
                    """.trimIndent(),
                )
                stmt.execute(
                    """
                    INSERT INTO SavedRule (
                        id, name, enabled, pkg, conditions, any, start, end, action, category, minutes, position, profileKeys
                    ) VALUES (
                        7, 'Legacy rule', 1, '*', '[{"field":"Title","operator":"Contains","value":"Legacy"}]',
                        0, NULL, NULL, 'Priority', 'Priority', 30, 0, 'work'
                    )
                    """.trimIndent(),
                )
                NOTI_MIGRATION_2_3_STATEMENTS.forEach { sql -> stmt.execute(sql) }
            }

            conn.createStatement().use { stmt ->
                stmt.executeQuery(
                    "SELECT title, manualCategory, channelName, sender, origin, topics, decisionReason, suggestedCategory, interestPrediction FROM Entry WHERE id = 'e1'",
                ).use { rs ->
                    assertTrue(rs.next())
                    assertEquals("Legacy title", rs.getString("title"))
                    assertEquals(1, rs.getInt("manualCategory"))
                    assertEquals("", rs.getString("channelName"))
                    assertEquals("", rs.getString("sender"))
                    assertEquals("Unknown", rs.getString("origin"))
                    assertEquals("", rs.getString("topics"))
                    assertEquals("", rs.getString("decisionReason"))
                    assertNull(rs.getString("suggestedCategory"))
                    assertEquals("Neutral", rs.getString("interestPrediction"))
                }

                stmt.executeQuery(
                    "SELECT name, conditionTreeJson, presetId FROM SavedRule WHERE id = 7",
                ).use { rs ->
                    assertTrue(rs.next())
                    assertEquals("Legacy rule", rs.getString("name"))
                    assertEquals("", rs.getString("conditionTreeJson"))
                    assertEquals("", rs.getString("presetId"))
                }

                v3Root.getAsJsonArray("entities").forEach { entityElem ->
                    val entity = entityElem.asJsonObject
                    val tableName = entity.get("tableName").asString
                    val expectedCols = linkedMapOf<String, Pair<String, Boolean>>()
                    entity.getAsJsonArray("fields").forEach { fieldElem ->
                        val f = fieldElem.asJsonObject
                        expectedCols[f.get("columnName").asString] =
                            f.get("affinity").asString to f.get("notNull").asBoolean
                    }
                    val actualCols = linkedMapOf<String, Pair<String, Boolean>>()
                    stmt.executeQuery("PRAGMA table_info(`$tableName`)").use { rs ->
                        while (rs.next()) {
                            actualCols[rs.getString("name")] =
                                rs.getString("type") to (rs.getInt("notnull") == 1)
                        }
                    }
                    assertEquals("Schema mismatch on table $tableName", expectedCols, actualCols)
                }
            }
        }
    }

    @Test fun batchEvaluationRemainsFastAndRespectsBookingAndCriticalProtection() {
        val preset = personalSmartFilterPreset().map { it.copy(enabled = true) }
        val learner = NotiAdaptiveLearner()
        val bankPayment = Notice("com.bt.bms", "Transaction Successful", "Rs 480 paid for tickets", "general")
        val urgentAlert = Notice("com.coloros.weather2", "Red Alert", "Cyclone evacuation advisory", "oppo.oplus.weather.remind_info", critical = true)

        val paymentResult = evaluateWithIntelligence(bankPayment, preset, noon, classifier = learner, autoCategorizeLearned = true)
        val urgentResult = evaluateWithIntelligence(urgentAlert, preset, noon, classifier = learner, autoCategorizeLearned = true)
        assertTrue(paymentResult.decision.protected)
        assertTrue(urgentResult.decision.protected)
        assertNull(paymentResult.decision.rule)
        assertNull(urgentResult.decision.rule)

        val batch = List(500) { i ->
            when (i % 4) {
                0 -> Notice("com.google.android.youtube", "Local AI coding with Ollama #$i", "", "5")
                1 -> Notice("com.google.android.youtube", "Street food recipes #$i", "", "5")
                2 -> Notice("com.instagram.android", "New highlights #$i", "Trending", "ig_highlights")
                else -> Notice("com.bt.bms", "Booking confirmed seat A$i", "2 tickets ready", "general")
            }
        }
        val elapsedMs = kotlin.system.measureTimeMillis {
            batch.forEach { n ->
                evaluateWithIntelligence(n, preset, noon, classifier = learner, autoCategorizeLearned = true)
            }
        }
        assertTrue("500 nested + adaptive evaluations took too long: ${elapsedMs}ms", elapsedMs < 1_500L)
    }

    @Test fun weatherSafetyAdvisoriesAreProtectedAgainstPresetAndManualDismiss() {
        val enabledPreset = personalSmartFilterPreset().map { it.copy(enabled = true) }
        val manualWildcardDismiss = listOf(
            Rule(
                name = "Dismiss all weather",
                enabled = true,
                pkg = "com.coloros.weather2",
                action = Action.Dismiss,
                conditions = listOf(Condition(Field.Package, Operator.Contains, "weather")),
            ),
        )
        val cases = listOf(
            Notice("com.coloros.weather2", "Heavy Rain Warning", "Expected tonight across the district", "oppo.oplus.weather.remind_info"),
            Notice("com.coloros.weather2", "Heat Advisory", "High temperature outlook until 17:00", "Silent PUSH"),
            Notice("com.coloros.weather2", "Storm Warning", "Gusty winds and lightning expected", "oppo.oplus.weather.remind_info"),
        )
        val learner = NotiAdaptiveLearner()
        for (notice in cases) {
            assertEquals(NotificationOrigin.AlertOrSafety, detectOrigin(notice))
            val topics = detectTopics(notice)
            assertTrue("Expected severe_weather for ${notice.title}", "severe_weather" in topics)
            assertFalse("Routine weather must not tag ${notice.title}", "weather_routine" in topics)

            val presetDecision = evaluateDetailed(notice, enabledPreset, noon)
            assertNotEquals(Action.Dismiss, presetDecision.rule?.action)

            val manualDecision = evaluateDetailed(notice, manualWildcardDismiss, noon)
            assertTrue("Expected safety protection against manual dismiss for ${notice.title}", manualDecision.protected)
            assertNull(manualDecision.rule)

            assertFalse(
                "Safety alert must not be learned as NotInterested",
                learner.recordFeedback("safe-${notice.title}", LearningInput(notice), null, InterestDecision.NotInterested, 100L),
            )
        }

        val uncertainWeather = Notice("com.example.skywatch", "Today outlook", "Sky condition updated", "misc")
        assertEquals(NotificationOrigin.Unknown, detectOrigin(uncertainWeather))
        assertNull(evaluateDetailed(uncertainWeather, enabledPreset, noon).rule)

        val promoFlashAlert = Notice("in.shop.app", "Flash Sale Alert", "Up to 40% off electronics", "promos")
        assertNotEquals(NotificationOrigin.AlertOrSafety, detectOrigin(promoFlashAlert))
    }

    @Test fun corruptAndUnsupportedRulesFailClosedInsteadOfWildcardMatch() {
        val corruptConditionsRule = SavedRule(
            id = 11L,
            name = "Broken Dismiss",
            enabled = true,
            pkg = "*",
            conditions = emptyList(),
            any = false,
            start = null,
            end = null,
            action = Action.Dismiss,
            category = Category.Unknown,
            minutes = 30,
            position = 0,
            profileKeys = "",
            conditionTreeJson = "",
        ).domain()

        val corruptTreeRule = SavedRule(
            id = 12L,
            name = "Corrupt AST",
            enabled = true,
            pkg = "com.example.app",
            conditions = emptyList(),
            any = false,
            start = null,
            end = null,
            action = Action.Dismiss,
            category = Category.Unknown,
            minutes = 30,
            position = 1,
            profileKeys = "",
            conditionTreeJson = """{"type":"and","children":[{"type":"unsupported_node"}]}""",
        ).domain()

        val invalidJsonTreeRule = SavedRule(
            id = 13L,
            name = "Invalid JSON AST",
            enabled = true,
            pkg = "com.example.app",
            conditions = listOf(Condition(Field.Package, Operator.Equals, "com.example.app")),
            any = false,
            start = null,
            end = null,
            action = Action.Dismiss,
            category = Category.Unknown,
            minutes = 30,
            position = 2,
            profileKeys = "",
            conditionTreeJson = "{broken-json",
        ).domain()

        val sample = Notice("com.example.app", "Hello", "Normal message", "general")
        assertFalse(matches(corruptConditionsRule, sample, noon))
        assertFalse(matches(corruptTreeRule, sample, noon))
        assertFalse(matches(invalidJsonTreeRule, sample, noon))
        assertNull(ConditionTreeCodec.decode("""{"type":"and","children":[{"type":"unsupported_node"}]}"""))

        // Legitimate app-scoped Allow rule with empty conditions continues to work.
        val appAllow = Rule(name = "Allow WhatsApp", enabled = true, pkg = "com.whatsapp", action = Action.Allow, conditions = emptyList())
        assertTrue(matches(appAllow, Notice("com.whatsapp", "Hi", "Text", "chat"), noon))
    }

    @Test fun channelNameAndSenderFieldsMatchAndPreserveExistingRules() {
        val rule = Rule(
            name = "VIP Sender on Priority Channel",
            enabled = true,
            pkg = "com.whatsapp",
            action = Action.Allow,
            conditionTree = ConditionNode.And(
                listOf(
                    ConditionNode.Leaf(Condition(Field.ChannelName, Operator.Contains, "Messages")),
                    ConditionNode.Leaf(Condition(Field.Sender, Operator.Equals, "Priya")),
                ),
            ),
        )
        val entry = Entry(
            id = "e1",
            key = "k1",
            pkg = "com.whatsapp",
            label = "WhatsApp",
            title = "Priya",
            body = "Call me after 6",
            expanded = "",
            channel = "individual_chat_1",
            platformCategory = "msg",
            conversation = null,
            groupKey = null,
            posted = 1_000L,
            received = 1_000L,
            lastPost = 1_000L,
            updated = 1_000L,
            logDelivery = true,
            summary = false,
            imported = false,
            critical = false,
            category = Category.Personal,
            channelName = "Private Messages",
            sender = "Priya",
        )
        val decision = evaluateDetailed(entry.notice(), listOf(rule), noon)
        assertEquals(rule, decision.rule)
        assertTrue(decision.explanation.contains("VIP Sender on Priority Channel"))
    }

    @Test fun convertingTreeRuleToSimpleModeClearsStaleConditionTree() {
        val treeRule = personalSmartFilterPreset().first { it.name.contains("Tech Recommendations") }.copy(enabled = true)
        assertNotNull(treeRule.conditionTree)
        val flattened = treeRule.copy(
            conditionTree = null,
            conditions = listOf(Condition(Field.Title, Operator.ContainsWord, "Rust")),
        )
        assertNull(flattened.conditionTree)
        assertTrue(matches(flattened, Notice("app.revanced.android.youtube", "Learning Rust", "", "5"), noon))
        assertFalse(matches(flattened, Notice("app.revanced.android.youtube", "Local Ollama guide", "", "5"), noon))
    }

    @Test fun simulationNoticeEvaluatesPreRuleCategoryInsteadOfStoredHistoricalCategory() {
        val historical = Entry(
            id = "e-sim",
            key = "k-sim",
            pkg = "com.example.chat",
            label = "Chat",
            title = "Weekend Plans",
            body = "Let's meet",
            expanded = "",
            channel = "general",
            platformCategory = "msg",
            conversation = null,
            groupKey = null,
            posted = 1_000L,
            received = 1_000L,
            lastPost = 1_000L,
            updated = 1_000L,
            logDelivery = true,
            summary = false,
            imported = false,
            critical = false,
            category = Category.Priority,
        )
        assertEquals(Category.Priority, historical.notice().assignedCategory)
        assertNull(historical.simulationNotice().assignedCategory)
    }
}
