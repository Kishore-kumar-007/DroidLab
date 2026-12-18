package com.nammagamingtamil.droidlab.feature.notiflow.domain

internal object KnownPackages {
    val YOUTUBE = setOf(
        "com.google.android.youtube",
        "app.revanced.android.youtube",
    )
    const val INSTAGRAM = "com.instagram.android"
    const val BOOKMYSHOW = "com.bt.bms"
    val WEATHER = setOf(
        "com.coloros.weather2",
        "com.coloros.weather.service",
    )
}

internal object KnownChannels {
    const val YT_SUBSCRIPTIONS = "1"
    const val YT_LIVESTREAMS = "2"
    const val YT_COMMENTS = "3"
    const val YT_RECOMMENDATIONS = "5"
    const val YT_PROMOS = "6"

    val IG_PRESERVED_DM = setOf(
        "ig_direct",
        "ig_direct_requests",
        "ig_direct_video_chat",
    )
    val IG_PRESERVED_SECURITY = setOf(
        "ig_alerts",
        "ig_support_requests",
    )
    val IG_CLUTTER = setOf(
        "ig_product_announcements",
        "ig_highlights",
        "ig_shopping_drops",
        "ig_first_posts_and_stories",
        "ig_friends_on_instagram",
        "ig_view_counts",
        "ig_other",
        "ig_heads_up_reminders_with_vibrations",
    )
    val WEATHER_ROUTINE = setOf(
        "oppo.oplus.weather.remind_info",
        "oppo.oplus.weather.real_time_notify_mute",
        "Silent PUSH",
        "Heytap PUSH",
        "Notify PUSH",
    )
}

private val severeAlertPhrases = listOf(
    "severe weather",
    "weather alert",
    "weather warning",
    "emergency alert",
    "safety alert",
    "red alert",
    "orange alert",
    "yellow alert",
    "amber alert",
    "cyclone",
    "hurricane",
    "typhoon",
    "tornado",
    "tsunami",
    "earthquake",
    "flash flood",
    "flood warning",
    "thunderstorm warning",
    "lightning warning",
    "heatwave warning",
    "heat wave warning",
    "evacuation",
    "disaster warning",
    "extreme weather",
)

private val securityAlertPhrases = listOf(
    "security alert",
    "suspicious login",
    "unrecognized login",
    "new login",
    "login attempt",
    "password changed",
    "two-factor",
    "two factor",
    "account security",
    "verify your identity",
)

private val dmPhrases = listOf(
    "sent you a message",
    "sent a message",
    "replied to your story",
    "replied to your message",
    "missed video chat",
    "video chat from",
)

private val transactionalPhrases = listOf(
    "booking confirmed",
    "booking",
    "booked",
    "ticket",
    "tickets",
    "m-ticket",
    "mticket",
    "pnr",
    "seat",
    "showtime",
    "boarding pass",
    "reservation confirmed",
    "order confirmed",
    "order delivered",
    "out for delivery",
    "dispatched",
    "arriving today",
    "refund",
    "transaction",
    "payment",
    "invoice",
    "receipt",
)

private val orderDeliveryPhrases = listOf(
    "order confirmed",
    "order delivered",
    "out for delivery",
    "arriving today",
    "your order",
    "food order",
    "delivery partner",
)

private val promoPhrases = listOf(
    "exclusive offer",
    "grab now",
    "flat % off",
    "flat 20% off",
    "flat 50% off",
    "book now",
    "trending near you",
    "trending movies",
    "don't miss out",
    "special offer",
    "limited time offer",
    "check out",
    "recommended for you",
    "highlights for you",
    "new shopping drops",
)

private val weatherRoutinePhrases = listOf(
    "partly cloudy",
    "today's forecast",
    "daily forecast",
    "today's weather",
    "weather update",
    "feels like",
    "chance of rain",
    "humidity",
    "air quality",
    "uv index",
    "sunrise",
    "sunset",
    "sunny",
    "overcast",
    "clear sky",
)

private val ytRecPhrases = listOf(
    "recommended for you",
    "recommended video",
    "watch next",
    "because you watched",
    "suggested for you",
)

private val ytSubPhrases = listOf(
    "new video from",
    "uploaded a video",
    "uploaded:",
)

fun containsWholeWord(haystack: String, needle: String): Boolean {
    val cleanNeedle = needle.trim()
    if (haystack.isEmpty() || cleanNeedle.isEmpty()) return false
    var fromIndex = 0
    while (fromIndex <= haystack.length - cleanNeedle.length) {
        val hit = haystack.indexOf(cleanNeedle, startIndex = fromIndex, ignoreCase = true)
        if (hit < 0) return false
        val beforeOk = hit == 0 || !isWordChar(haystack[hit - 1])
        val endIndex = hit + cleanNeedle.length
        val afterOk = endIndex == haystack.length || !isWordChar(haystack[endIndex])
        if (beforeOk && afterOk) return true
        fromIndex = hit + 1
    }
    return false
}

private fun isWordChar(c: Char): Boolean = c.isLetterOrDigit() || c == '_'

private fun hasAnyPhrase(text: String, phrases: Collection<String>): Boolean =
    phrases.any { containsWholeWord(text, it) }

private val weatherSafetyKeywordRegex = Regex(
    """\b(alert|alerts|warning|warnings|advisory|advisories|emergency)\b""",
    RegexOption.IGNORE_CASE,
)

internal fun isWeatherSafetySignal(notice: Notice): Boolean {
    val pkg = notice.pkg.lowercase()
    val ch = notice.channel.trim()
    val chName = notice.channelName.lowercase()
    val text = "${notice.title} ${notice.body}"
    if (hasAnyPhrase(text, severeAlertPhrases) || hasAnyPhrase(chName, severeAlertPhrases)) {
        return true
    }
    val weatherContext = pkg in KnownPackages.WEATHER ||
        pkg.contains("weather") ||
        ch.contains("weather", true) ||
        chName.contains("weather") ||
        hasAnyPhrase(text, weatherRoutinePhrases)
    return weatherContext && (
        weatherSafetyKeywordRegex.containsMatchIn(text) ||
            weatherSafetyKeywordRegex.containsMatchIn(notice.channelName) ||
            weatherSafetyKeywordRegex.containsMatchIn(ch)
        )
}

fun detectOrigin(notice: Notice): NotificationOrigin {
    val pkg = notice.pkg.lowercase()
    val ch = notice.channel.trim()
    val chName = notice.channelName.lowercase()
    val body = "${notice.title} ${notice.body}"

    if (notice.critical ||
        notice.platformCategory.equals("alarm", true) ||
        notice.platformCategory.equals("emergency", true) ||
        isWeatherSafetySignal(notice) ||
        hasAnyPhrase(body, securityAlertPhrases) ||
        (pkg == KnownPackages.INSTAGRAM && ch in KnownChannels.IG_PRESERVED_SECURITY)
    ) {
        return NotificationOrigin.AlertOrSafety
    }

    if (hasAnyPhrase(body, transactionalPhrases) &&
        pkg !in KnownPackages.YOUTUBE &&
        pkg != KnownPackages.INSTAGRAM
    ) {
        return NotificationOrigin.Transactional
    }
    if (pkg == KnownPackages.BOOKMYSHOW && hasAnyPhrase(body, transactionalPhrases)) {
        return NotificationOrigin.Transactional
    }

    if (pkg in KnownPackages.YOUTUBE) {
        val hasRecSignal = ch == KnownChannels.YT_RECOMMENDATIONS ||
            chName.contains("recommend") ||
            hasAnyPhrase(body, ytRecPhrases)
        val hasSubSignal = ch == KnownChannels.YT_SUBSCRIPTIONS ||
            chName.startsWith("sub") ||
            hasAnyPhrase(body, ytSubPhrases)
        return when {
            ch == KnownChannels.YT_SUBSCRIPTIONS -> NotificationOrigin.Subscription
            ch == KnownChannels.YT_RECOMMENDATIONS -> NotificationOrigin.Recommendation
            ch == KnownChannels.YT_COMMENTS || chName.contains("comment") -> NotificationOrigin.SocialOrComment
            hasSubSignal && !hasRecSignal -> NotificationOrigin.Subscription
            hasRecSignal && !hasSubSignal -> NotificationOrigin.Recommendation
            notice.platformCategory.equals("recommendation", true) -> NotificationOrigin.Recommendation
            else -> NotificationOrigin.Unknown
        }
    }

    if (pkg == KnownPackages.INSTAGRAM) {
        return when {
            ch in KnownChannels.IG_PRESERVED_DM || hasAnyPhrase(body, dmPhrases) -> NotificationOrigin.SocialOrComment
            ch in KnownChannels.IG_CLUTTER -> NotificationOrigin.Recommendation
            notice.platformCategory.equals("msg", true) -> NotificationOrigin.SocialOrComment
            notice.platformCategory.equals("recommendation", true) ||
                notice.platformCategory.equals("promo", true) -> NotificationOrigin.Recommendation
            else -> NotificationOrigin.Unknown
        }
    }

    if (pkg in KnownPackages.WEATHER || pkg.contains("weather")) {
        return if (ch in KnownChannels.WEATHER_ROUTINE || hasAnyPhrase(body, weatherRoutinePhrases)) {
            NotificationOrigin.SystemOrOther
        } else {
            NotificationOrigin.Unknown
        }
    }

    return when {
        notice.platformCategory.equals("recommendation", true) -> NotificationOrigin.Recommendation
        notice.platformCategory.equals("msg", true) || notice.platformCategory.equals("social", true) ->
            NotificationOrigin.SocialOrComment
        notice.platformCategory.equals("sys", true) || notice.platformCategory.equals("service", true) ->
            NotificationOrigin.SystemOrOther
        else -> NotificationOrigin.Unknown
    }
}

fun detectTopics(
    notice: Notice,
    origin: NotificationOrigin = detectOrigin(notice),
    topicConfig: TopicConfig = TopicConfig.DEFAULT,
): Set<String> {
    val pkg = notice.pkg.lowercase()
    val ch = notice.channel.trim()
    val chName = notice.channelName.lowercase()
    val text = "${notice.title} ${notice.body}"
    val result = linkedSetOf<String>()

    val isSevere = isWeatherSafetySignal(notice) ||
        (origin == NotificationOrigin.AlertOrSafety &&
            (hasAnyPhrase(text, severeAlertPhrases) || hasAnyPhrase(chName, severeAlertPhrases)))
    if (isSevere) {
        result += "severe_weather"
    }
    if (!isSevere &&
        (pkg in KnownPackages.WEATHER || pkg.contains("weather") || ch.contains("weather", true)) &&
        (ch in KnownChannels.WEATHER_ROUTINE || hasAnyPhrase(text, weatherRoutinePhrases))
    ) {
        result += "weather_routine"
    }

    if ((pkg == KnownPackages.INSTAGRAM && ch in KnownChannels.IG_PRESERVED_DM) ||
        hasAnyPhrase(text, dmPhrases)
    ) {
        result += "direct_message"
    }

    if ((pkg == KnownPackages.INSTAGRAM && ch in KnownChannels.IG_PRESERVED_SECURITY) ||
        hasAnyPhrase(text, securityAlertPhrases)
    ) {
        result += "security_alert"
    }

    if (hasAnyPhrase(text, transactionalPhrases)) {
        result += "booking_ticket"
    }
    if (hasAnyPhrase(text, orderDeliveryPhrases)) {
        result += "order_delivery"
    }

    if ((pkg == KnownPackages.INSTAGRAM && ch in KnownChannels.IG_CLUTTER) ||
        (pkg in KnownPackages.YOUTUBE && ch == KnownChannels.YT_PROMOS) ||
        notice.platformCategory.equals("promo", true) ||
        hasAnyPhrase(text, promoPhrases) ||
        text.contains("% off", ignoreCase = true)
    ) {
        result += "promo_clutter"
    }

    if (topicConfig.techKeywords.any { keyword -> containsWholeWord(text, keyword) }) {
        result += "tech"
    }
    if (topicConfig.unwantedKeywords.any { keyword -> containsWholeWord(text, keyword) }) {
        result += "unwanted_food"
    }

    return result
}

fun enrichNotice(
    notice: Notice,
    topicConfig: TopicConfig = TopicConfig.DEFAULT,
): Notice {
    val origin = if (notice.origin != NotificationOrigin.Unknown) notice.origin else detectOrigin(notice)
    val topics = notice.topics + detectTopics(notice, origin, topicConfig)
    return if (origin == notice.origin && topics == notice.topics) notice else notice.copy(origin = origin, topics = topics)
}
