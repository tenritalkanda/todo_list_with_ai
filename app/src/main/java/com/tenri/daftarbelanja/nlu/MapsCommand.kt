package com.tenri.daftarbelanja.nlu

import java.net.URLEncoder

sealed interface MapsCommand {
    data class Directions(val destination: String) : MapsCommand

    data class Search(val query: String, val askedOpenNow: Boolean) : MapsCommand

    fun url(): String = when (this) {
        is Directions -> "https://www.google.com/maps/dir/?api=1&destination=${encode(destination)}&travelmode=driving"
        is Search -> "https://www.google.com/maps/search/?api=1&query=${encode(query)}"
    }
}

/**
 * Parsing perintah Maps pakai regex lokal, tanpa AI — jadi tetap jalan
 * walaupun API key belum diatur atau HP sedang offline.
 */
object MapsCommandParser {
    private val directionsPattern = Regex(
        """^(?:tolong\s+)?(?:arahkan|arahin|navigasi|rute|tujuan|antar|antarkan|anterin|antarin|bawa|arah)\s+(?:saya\s+)?(?:ke|menuju)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val showDirectionsPattern = Regex(
        """^(?:tolong\s+)?(?:tunjukkan|tunjukan|tunjukin|tampilkan|lihat|kasih\s+tahu|kasih\s+tau)\s+(?:jalan|rute|petunjuk\s+arah)\s+(?:ke|menuju)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val nounDirectionsPattern = Regex(
        """^petunjuk\s+arah\s+(?:ke|menuju)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val questionDirectionsPattern = Regex(
        """^(?:gimana|bagaimana)\s+(?:(?:cara(?:nya)?|jalan)\s+)?(?:ke|menuju)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val distanceDirectionsPattern = Regex(
        """^berapa\s+(?:kilometer|km|meter|jauh)\s+(?:ke|menuju)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val fastestDirectionsPattern = Regex(
        """^(?:jalan|rute)\s+tercepat\s+(?:ke|menuju)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val reverseWayDirectionsPattern = Regex(
        """^lewat\s+mana\s+(?:(?:jalan|rute|arah)\s+)?(?:ke|menuju)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val suffixDirectionQuestionPattern = Regex(
        """^(.+?)\s+ke\s+arah\s+mana$""",
        RegexOption.IGNORE_CASE,
    )
    private val prefixDirectionQuestionPattern = Regex(
        """^ke\s+arah\s+mana\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val durationDirectionsPattern = Regex(
        """^berapa\s+lama(?:\s+perjalanan)?\s+(?:ke|menuju)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val trafficDirectionsPattern = Regex(
        """^(?:gimana|bagaimana)\s+lalu\s+lintas\s+(?:ke|menuju)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val looseDirectionsPattern = Regex(
        """^(?:tolong\s+)?(?:ke|menuju)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val directionPatterns = listOf(
        directionsPattern,
        showDirectionsPattern,
        nounDirectionsPattern,
        questionDirectionsPattern,
        durationDirectionsPattern,
        trafficDirectionsPattern,
        distanceDirectionsPattern,
        fastestDirectionsPattern,
        reverseWayDirectionsPattern,
        suffixDirectionQuestionPattern,
        prefixDirectionQuestionPattern,
        // looseDirectionsPattern harus terakhir — kalau tidak, "ke arah mana monas" kebajak sebagai destination "arah mana monas".
        looseDirectionsPattern,
    )
    private val searchPattern = Regex(
        """^(?:tolong\s+)?(?:cari|carikan|cariin|temukan|dimana|di\s+mana)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val openNowQuestionPattern = Regex(
        """^(?:apa|apakah)\s+(.+?)\s+(?:masih\s+)?buka(?:\s+(?:saat\s+ini|sekarang))?$""",
        RegexOption.IGNORE_CASE,
    )
    private val reverseWhereSearchPattern = Regex(
        """^(.+?)\s+(?:letaknya\s+)?(?:ada\s+)?(?:di\s+mana|dimana)$""",
        RegexOption.IGNORE_CASE,
    )
    private val reverseSideSearchPattern = Regex(
        """^(.+?)\s+(?:sebelah|bagian|daerah)\s+mana$""",
        RegexOption.IGNORE_CASE,
    )
    private val reverseSearchPatterns = listOf(reverseWhereSearchPattern, reverseSideSearchPattern)
    private val openNowPattern = Regex(
        """\s+yang\s+(?:masih\s+)?buka(?:\s+(?:saat\s+ini|sekarang))?$""",
        RegexOption.IGNORE_CASE,
    )
    private val explicitOriginPattern = Regex("""\s+dari\s+\S""", RegexOption.IGNORE_CASE)
    private val fillerPrefixPattern = Regex(
        """^(?:permisi|maaf|mau\s+tanya|numpang\s+nanya|tau\s+(?:gak|nggak)|tahu\s+(?:tidak|nggak))\b[\s,]*""",
        RegexOption.IGNORE_CASE,
    )
    private val whitespacePattern = Regex("""\s+""")

    fun parse(raw: String): MapsCommand? {
        val text = prepare(raw)
        if (text.length < 4) return null

        parseDirections(text)?.let { return it }

        openNowQuestionPattern.matchEntire(text)?.let { match ->
            match.groupValues[1].trim().takeIf { it.isNotEmpty() }?.let { query ->
                return MapsCommand.Search(query, askedOpenNow = true)
            }
        }

        searchPattern.matchEntire(text)?.let { match ->
            searchCommand(match.groupValues[1].trim())?.let { return it }
        }

        for (pattern in reverseSearchPatterns) {
            val query = pattern.matchEntire(text)?.groupValues?.get(1)?.trim()
            if (!query.isNullOrEmpty()) {
                searchCommand(query)?.let { return it }
            }
        }

        return null
    }

    // Fallback hanya untuk tab Maps; parse strict dipakai tab belanja supaya command belanja tetap masuk NLU.
    fun parseWithSearchFallback(raw: String): MapsCommand? {
        parse(raw)?.let { return it }
        val text = prepare(raw)
        if (text.isEmpty()) return null
        return searchCommand(text)
    }

    private fun prepare(raw: String): String {
        var text = normalize(raw)
        while (true) {
            val stripped = fillerPrefixPattern.replaceFirst(text, "").trimStart()
            if (stripped == text) return text
            text = stripped
        }
    }

    private fun parseDirections(text: String): MapsCommand.Directions? {
        for (pattern in directionPatterns) {
            val destination = pattern.matchEntire(text)?.groupValues?.get(1)?.trim()
            if (!destination.isNullOrEmpty()) {
                // Origin eksplisit belum didukung — jangan kirim "Monas dari Bandara" sebagai destination.
                if (explicitOriginPattern.containsMatchIn(destination)) return null
                return MapsCommand.Directions(destination)
            }
        }
        return null
    }

    private fun searchCommand(captured: String): MapsCommand.Search? {
        val askedOpenNow = openNowPattern.containsMatchIn(captured)
        val query = if (askedOpenNow) captured.replace(openNowPattern, "").trim() else captured
        return query.takeIf { it.isNotEmpty() }?.let { MapsCommand.Search(it, askedOpenNow) }
    }

    private fun normalize(raw: String): String = raw.trim()
        .trimEnd('.', ',', '!', '?')
        .replace(whitespacePattern, " ")
        .trim()
}

private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
