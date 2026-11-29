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
        """^(?:tolong\s+)?(?:arahkan|navigasi|rute|tujuan|antar|bawa)\s+(?:saya\s+)?(?:ke|menuju)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val searchPattern = Regex(
        """^(?:tolong\s+)?(?:cari|carikan|cariin|temukan|dimana|di\s+mana)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val openNowPattern = Regex(
        """\s+yang\s+(?:masih\s+)?buka(?:\s+(?:saat\s+ini|sekarang))?$""",
        RegexOption.IGNORE_CASE,
    )
    private val whitespacePattern = Regex("""\s+""")

    fun parse(raw: String): MapsCommand? {
        val text = raw.trim()
            .trimEnd('.', ',', '!', '?')
            .replace(whitespacePattern, " ")
            .trim()
        if (text.length < 4) return null

        directionsPattern.matchEntire(text)?.let { match ->
            match.groupValues[1].trim().takeIf { it.isNotEmpty() }?.let { destination ->
                return MapsCommand.Directions(destination)
            }
        }

        searchPattern.matchEntire(text)?.let { match ->
            val captured = match.groupValues[1].trim()
            val askedOpenNow = openNowPattern.containsMatchIn(captured)
            val query = if (askedOpenNow) captured.replace(openNowPattern, "").trim() else captured
            if (query.isNotEmpty()) return MapsCommand.Search(query, askedOpenNow)
        }

        return null
    }
}

private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
