package com.example.voiceassistant

/**
 * Turns Hindi and Hinglish command sentences into simple English command forms.
 * It keeps names, app names, song titles and places as they were spoken.
 * This only runs before command matching. General questions still go to the AI in the original words.
 */
object CommandNormalizer {

    private data class Rule(val pattern: Regex, val replacement: String)

    private fun rule(pattern: String, replacement: String) =
        Rule(Regex(pattern, RegexOption.IGNORE_CASE), replacement)

    private val rules: List<Rule> = listOf(
        // Full common phrases.
        rule(
            "^(?:hey\\s+arc[,\\s]+)?(?:mujhe\\s+)?(?:batao\\s+)?(?:abhi\\s+)?(?:kitna\\s+)?(?:samay|time)\\s+(?:kya\\s+hai|kya\\s+h|batao).*$",
            "what time is it"
        ),
        rule(
            "^(?:hey\\s+arc[,\\s]+)?(?:abhi\\s+)?(?:kitne\\s+baje\\s+hain|kitne\\s+baje\\s+hai).*$",
            "what time is it"
        ),
        rule(
            "^(?:hey\\s+arc[,\\s]+)?(?:aaj\\s+)?(?:ki\\s+)?(?:date|tareekh|tarikh)\\s+(?:kya\\s+hai|batao).*$",
            "what is today's date"
        ),
        rule(
            "^(?:hey\\s+arc[,\\s]+)?aaj\\s+kaun\\s+sa\\s+din\\s+hai.*$",
            "what is today's date"
        ),
        rule("\\bmeri\\s+notifications?\\s+(?:padho|sunao|batao)\\b", "read my notifications"),
        rule("\\bnotifications?\\s+(?:padho|sunao)\\b", "read my notifications"),
        rule("\\bvolume\\s+(?:badhao|upar\\s+karo|tez\\s+karo)\\b", "volume up"),
        rule("\\bvolume\\s+(?:kam\\s+karo|neeche\\s+karo|ghatao)\\b", "volume down"),
        rule("\\b(?:aawaz|awaaz)\\s+(?:badhao|tez\\s+karo)\\b", "volume up"),
        rule("\\b(?:aawaz|awaaz)\\s+(?:kam\\s+karo|ghatao)\\b", "volume down"),
        rule("\\bmute\\s+karo\\b", "mute"),
        rule("\\bunmute\\s+karo\\b", "unmute"),
        rule("\\b(?:torch|flashlight)\\s+(?:on|jalao)\\b", "turn flashlight on"),
        rule("\\b(?:torch|flashlight)\\s+(?:off|bujhao)\\b", "turn flashlight off"),
        rule("\\b(?:torch|flashlight)\\s+chalu\\s+karo\\b", "turn flashlight on"),
        rule("\\b(?:torch|flashlight)\\s+band\\s+karo\\b", "turn flashlight off"),
        rule("\\b(?:wifi|wi-fi)\\s+(?:kholo|on\\s+karo|chalu\\s+karo)\\b", "open wifi settings"),
        rule("\\bbluetooth\\s+(?:kholo|on\\s+karo|chalu\\s+karo)\\b", "open bluetooth settings"),
        rule("\\bsettings?\\s+kholo\\b", "open settings"),
        rule("\\bcamera\\s+(?:kholo|chalu\\s+karo|open\\s+karo)\\b", "open camera"),
        rule("\\bdo\\s+not\\s+disturb\\s+(?:on|chalu)\\s+karo\\b", "turn on do not disturb"),
        rule("\\bdo\\s+not\\s+disturb\\s+(?:off|band)\\s+karo\\b", "turn off do not disturb"),
        rule("\\bdnd\\s+(?:on|chalu)\\s+karo\\b", "turn on do not disturb"),
        rule("\\bdnd\\s+(?:off|band)\\s+karo\\b", "turn off do not disturb"),
        rule("\\bbrightness\\s+(?:full|max(?:imum)?)\\s+karo\\b", "brightness maximum"),
        rule("\\bbrightness\\s+(?:dim|min(?:imum)?|kam)\\s+karo\\b", "brightness minimum"),

        // Alarm and timer: put the action before the time words.
        rule("^(.+?)\\s+alarm\\s+(?:laga\\s+dena|laga\\s+do|lagao|set\\s+karo|set\\s+kar\\s+do)$", "set alarm $1"),
        rule("^(.+?)\\s+timer\\s+(?:laga\\s+dena|laga\\s+do|lagao|set\\s+karo|set\\s+kar\\s+do)$", "set timer $1"),
        rule("\\balarm\\s+(?:laga\\s+dena|laga\\s+do|lagao|set\\s+karo|set\\s+kar\\s+do)\\b", "set alarm"),
        rule("\\btimer\\s+(?:laga\\s+dena|laga\\s+do|lagao|set\\s+karo|set\\s+kar\\s+do)\\b", "set timer"),
        rule("^(?:hey\\s+arc[,\\s]+)?mujhe\\s+(?:yaad\\s+dilana|yaad\\s+dila\\s+do|yaad\\s+dilado)\\s+(?:ki\\s+|to\\s+)?(.+)$", "remind me to $1"),
        rule("^(?:hey\\s+arc[,\\s]+)?mujhe\\s+(.+?)\\s+(?:yaad\\s+dilana|yaad\\s+dila\\s+do|yaad\\s+dilado)$", "remind me to $1"),
        rule("\\b(?:yaad\\s+dilana|yaad\\s+dila\\s+do|yaad\\s+dilado)\\b", "remind me"),

        // Music: "play <query> on <app>" and Hindi word order.
        rule("\\b(?:mere|meri|mera)\\s+(?:favourite|favorite|pasandida)\\s+(?:song|songs|music|gaana|gana)\\b", "my favourite music"),
        rule(
            "^(.+?)\\s+(?:par|pe|mein)\\s+(youtube\\s+music|yt\\s+music|youtube|spotify)\\s+(?:chalao|bajao|sunao|play\\s+karo)$",
            "play $1 on $2"
        ),
        rule("^(?:mujhe\\s+)?(.+?)\\s+sunao$", "play $1"),
        rule("^(?:mujhe\\s+)?(.+?)\\s+(?:chalao|chala\\s+do|bajao|baja\\s+do|play\\s+karo)$", "play $1"),
        rule("\\b(?:kuch\\s+)?(?:music|gaana|gana|song)\\s+(?:chalao|bajao|sunao|play\\s+karo)\\b", "play my favourite music"),
        rule("^(?:mujhe\\s+)?(.+?)\\s+(?:ka\\s+)?(?:song|gaana|gana)\\s+sunao$", "play $1 song"),

        // App open.
        rule("^(.+?)\\s+(?:ko\\s+)?(?:kholo|khol\\s+do|khol\\s+dena|open\\s+karo|chalu\\s+karo|start\\s+karo)$", "open $1"),
        rule("^(?:kholo|khol\\s+do|open\\s+karo)\\s+(.+)$", "open $1"),

        // Calls and messages.
        rule("^(.+?)\\s+ko\\s+(?:call\\s+karo|phone\\s+karo|call\\s+kar\\s+do|phone\\s+kar\\s+do)$", "call $1"),
        rule("^(?:call\\s+karo|phone\\s+karo|call\\s+kar\\s+do)\\s+(.+)$", "call $1"),
        rule("^call\\s+(?:mere|meri|mera)\\s+", "call "),
        rule("^(.+?)\\s+ko\\s+(?:message|sms|text|msg)\\s+(?:bhejo|bhej\\s+do|karo)$", "send a message to $1"),
        rule("^(?:message|sms|text)\\s+bhejo\\s+(.+?)\\s+ko$", "send a message to $1"),

        // Search.
        rule("^(?:search\\s+karo|google\\s+karo|dhundo|dhundho)\\s+(.+)$", "search for $1"),
        rule("^(.+?)\\s+(?:ko\\s+)?(?:search\\s+karo|google\\s+karo|dhundo|dhundho)$", "search for $1"),

        // Navigation.
        rule("^(?:navigate\\s+karo|rasta\\s+batao|raasta\\s+batao)\\s+(.+)$", "navigate to $1"),
        rule("^(.+?)\\s+(?:ka\\s+)?(?:rasta|raasta)\\s+batao$", "navigate to $1"),

        // Devanagari command words.
        rule("^(.+?)\\s+खोलो$", "open $1"),
        rule("^(.+?)\\s+खोल\\s+दो$", "open $1"),
        rule("^(.+?)\\s+(?:चलाओ|बजाओ|सुनाओ)$", "play $1"),
        rule("^(.+?)\\s+(?:लगाओ|लगा\\s+दो)$", "set $1"),
        rule("^समय\\s+क्या\\s+है$", "what time is it"),
        rule("^कितने\\s+बजे\\s+हैं$", "what time is it"),
        rule("^(?:आज\\s+)?(?:की\\s+)?(?:तारीख|डेट)\\s+क्या\\s+है$", "what is today's date"),
        rule("\\bअलार्म\\s+लगाओ\\b", "set alarm"),
        rule("\\bटाइमर\\s+लगाओ\\b", "set timer"),
        rule("\\bफ्लैशलाइट\\s+चालू\\s+करो\\b", "turn flashlight on"),
        rule("\\bफ्लैशलाइट\\s+बंद\\s+करो\\b", "turn flashlight off"),
        rule("\\bकॉल\\s+करो\\b", "call"),
        rule("\\bमैसेज\\s+भेजो\\b", "send a message to"),
        rule("\\bखोलो\\b", "open")
    )

    fun normalize(transcript: String): String {
        var text = transcript.trim().replace(Regex("\\s+"), " ")
        for (rule in rules) {
            text = rule.pattern.replace(text, rule.replacement)
        }
        return text.replace(Regex("\\s+"), " ").trim()
    }
}
