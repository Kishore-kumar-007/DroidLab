package com.nammagamingtamil.droidlab.feature.notiflow.domain

const val PERSONAL_SMART_FILTER_PRESET_ID = "personal_smart_filter"

private fun youtubePackageTree(): ConditionNode = ConditionNode.Or(
    KnownPackages.YOUTUBE.map { pkg ->
        ConditionNode.Leaf(Condition(Field.Package, Operator.Equals, pkg))
    },
)

/**
 * Editable preset reflecting the owner's filtering preferences.
 * Installed disabled by default so the owner can inspect, simulate, and enable rules selectively.
 */
fun personalSmartFilterPreset(): List<Rule> = listOf(
    Rule(
        name = "Personal Smart Filter: Preserve Severe Weather & Safety",
        enabled = false,
        pkg = "*",
        action = Action.Allow,
        presetId = PERSONAL_SMART_FILTER_PRESET_ID,
        conditionTree = ConditionNode.Or(
            listOf(
                ConditionNode.Leaf(Condition(Field.Origin, Operator.Equals, NotificationOrigin.AlertOrSafety.name)),
                ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "severe_weather")),
            ),
        ),
    ),
    Rule(
        name = "Personal Smart Filter: Dismiss Routine Weather",
        enabled = false,
        pkg = "*",
        action = Action.Dismiss,
        presetId = PERSONAL_SMART_FILTER_PRESET_ID,
        conditionTree = ConditionNode.And(
            listOf(
                ConditionNode.Or(
                    KnownPackages.WEATHER.map { ConditionNode.Leaf(Condition(Field.Package, Operator.Equals, it)) } +
                        listOf(
                            ConditionNode.Leaf(Condition(Field.Package, Operator.Contains, "weather")),
                            ConditionNode.Leaf(Condition(Field.Channel, Operator.Contains, "weather")),
                        ),
                ),
                ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "weather_routine")),
                ConditionNode.Not(
                    ConditionNode.Or(
                        listOf(
                            ConditionNode.Leaf(Condition(Field.Origin, Operator.Equals, NotificationOrigin.AlertOrSafety.name)),
                            ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "severe_weather")),
                            ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "booking_ticket")),
                        ),
                    ),
                ),
            ),
        ),
    ),
    Rule(
        name = "Personal Smart Filter: Preserve Instagram DMs & Security",
        enabled = false,
        pkg = KnownPackages.INSTAGRAM,
        action = Action.Allow,
        presetId = PERSONAL_SMART_FILTER_PRESET_ID,
        conditionTree = ConditionNode.Or(
            (KnownChannels.IG_PRESERVED_DM + KnownChannels.IG_PRESERVED_SECURITY).map { channelId ->
                ConditionNode.Leaf(Condition(Field.Channel, Operator.Equals, channelId))
            } + listOf(
                ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "direct_message")),
                ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "security_alert")),
                ConditionNode.Leaf(Condition(Field.Origin, Operator.Equals, NotificationOrigin.AlertOrSafety.name)),
            ),
        ),
    ),
    Rule(
        name = "Personal Smart Filter: Filter Instagram Clutter & Promos",
        enabled = false,
        pkg = KnownPackages.INSTAGRAM,
        action = Action.Dismiss,
        presetId = PERSONAL_SMART_FILTER_PRESET_ID,
        conditionTree = ConditionNode.And(
            listOf(
                ConditionNode.Or(
                    KnownChannels.IG_CLUTTER.map { channelId ->
                        ConditionNode.Leaf(Condition(Field.Channel, Operator.Equals, channelId))
                    } + ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "promo_clutter")),
                ),
                ConditionNode.Not(
                    ConditionNode.Or(
                        listOf(
                            ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "direct_message")),
                            ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "security_alert")),
                            ConditionNode.Leaf(Condition(Field.Origin, Operator.Equals, NotificationOrigin.AlertOrSafety.name)),
                        ),
                    ),
                ),
            ),
        ),
    ),
    Rule(
        name = "Personal Smart Filter: Preserve BookMyShow Tickets & Bookings",
        enabled = false,
        pkg = KnownPackages.BOOKMYSHOW,
        action = Action.Allow,
        presetId = PERSONAL_SMART_FILTER_PRESET_ID,
        conditionTree = ConditionNode.Or(
            listOf(
                ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "booking_ticket")),
                ConditionNode.Leaf(Condition(Field.Origin, Operator.Equals, NotificationOrigin.Transactional.name)),
                ConditionNode.Leaf(Condition(Field.Origin, Operator.Equals, NotificationOrigin.AlertOrSafety.name)),
            ),
        ),
    ),
    Rule(
        name = "Personal Smart Filter: Filter BookMyShow Promos & Recs",
        enabled = false,
        pkg = KnownPackages.BOOKMYSHOW,
        action = Action.Dismiss,
        presetId = PERSONAL_SMART_FILTER_PRESET_ID,
        conditionTree = ConditionNode.And(
            listOf(
                ConditionNode.Or(
                    listOf(
                        ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "promo_clutter")),
                        ConditionNode.Leaf(Condition(Field.Origin, Operator.Equals, NotificationOrigin.Recommendation.name)),
                    ),
                ),
                ConditionNode.Not(
                    ConditionNode.Or(
                        listOf(
                            ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "booking_ticket")),
                            ConditionNode.Leaf(Condition(Field.Origin, Operator.Equals, NotificationOrigin.Transactional.name)),
                            ConditionNode.Leaf(Condition(Field.Origin, Operator.Equals, NotificationOrigin.AlertOrSafety.name)),
                        ),
                    ),
                ),
            ),
        ),
    ),
    Rule(
        name = "Personal Smart Filter: Preserve YouTube Subscriptions",
        enabled = false,
        pkg = "*",
        action = Action.Allow,
        presetId = PERSONAL_SMART_FILTER_PRESET_ID,
        conditionTree = ConditionNode.And(
            listOf(
                youtubePackageTree(),
                ConditionNode.Leaf(Condition(Field.Origin, Operator.Equals, NotificationOrigin.Subscription.name)),
            ),
        ),
    ),
    Rule(
        name = "Personal Smart Filter: Keep YouTube Tech Recommendations",
        enabled = false,
        pkg = "*",
        action = Action.Allow,
        presetId = PERSONAL_SMART_FILTER_PRESET_ID,
        conditionTree = ConditionNode.And(
            listOf(
                youtubePackageTree(),
                ConditionNode.Leaf(Condition(Field.Origin, Operator.Equals, NotificationOrigin.Recommendation.name)),
                ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "tech")),
            ),
        ),
    ),
    Rule(
        name = "Personal Smart Filter: Filter YouTube Food Recommendations",
        enabled = false,
        pkg = "*",
        action = Action.Dismiss,
        presetId = PERSONAL_SMART_FILTER_PRESET_ID,
        conditionTree = ConditionNode.And(
            listOf(
                youtubePackageTree(),
                ConditionNode.Leaf(Condition(Field.Origin, Operator.Equals, NotificationOrigin.Recommendation.name)),
                ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "unwanted_food")),
                ConditionNode.Not(
                    ConditionNode.Or(
                        listOf(
                            ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "tech")),
                            ConditionNode.Leaf(Condition(Field.Origin, Operator.Equals, NotificationOrigin.Subscription.name)),
                            ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "booking_ticket")),
                            ConditionNode.Leaf(Condition(Field.Topic, Operator.Equals, "order_delivery")),
                        ),
                    ),
                ),
            ),
        ),
    ),
)
