package com.tenri.daftarbelanja.nlu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapsCommandParserTest {
    @Test
    fun directionCommandsParseDestination() {
        assertEquals(
            MapsCommand.Directions("Monas"),
            MapsCommandParser.parse("arahkan ke Monas"),
        )
        assertEquals(
            MapsCommand.Directions("Bandara Soekarno-Hatta"),
            MapsCommandParser.parse("tolong navigasi menuju Bandara Soekarno-Hatta"),
        )
        assertEquals(
            MapsCommand.Directions("kantor"),
            MapsCommandParser.parse("rute ke kantor."),
        )
    }

    @Test
    fun colloquialDirectionCommandsParseDestination() {
        assertEquals(
            MapsCommand.Directions("mcdonald"),
            MapsCommandParser.parse("tunjukin jalan ke mcdonald"),
        )
        assertEquals(
            MapsCommand.Directions("mcdonald"),
            MapsCommandParser.parse("tunjukkan jalan ke mcdonald"),
        )
        assertEquals(
            MapsCommand.Directions("pom bensin terdekat"),
            MapsCommandParser.parse("arahin ke pom bensin terdekat"),
        )
        assertEquals(
            MapsCommand.Directions("mcdonald"),
            MapsCommandParser.parse("anterin ke mcdonald"),
        )
        assertEquals(
            MapsCommand.Directions("mcdonald"),
            MapsCommandParser.parse("antarin ke mcdonald"),
        )
        assertEquals(
            MapsCommand.Directions("mcdonald"),
            MapsCommandParser.parse("antarkan ke mcdonald"),
        )
        assertEquals(
            MapsCommand.Directions("mcdonald"),
            MapsCommandParser.parse("tunjukan jalan ke mcdonald"),
        )
        assertEquals(
            MapsCommand.Directions("mcdonald"),
            MapsCommandParser.parse("kasih tau jalan ke mcdonald"),
        )
        assertEquals(
            MapsCommand.Directions("mcdonald"),
            MapsCommandParser.parse("kasih tahu jalan ke mcdonald"),
        )
        assertEquals(
            MapsCommand.Directions("mcdonald"),
            MapsCommandParser.parse("tampilkan rute ke mcdonald"),
        )
        assertEquals(
            MapsCommand.Directions("mcdonald"),
            MapsCommandParser.parse("lihat rute ke mcdonald"),
        )
    }

    @Test
    fun looseDirectionCommandsParseDestination() {
        assertEquals(
            MapsCommand.Directions("Monas"),
            MapsCommandParser.parse("ke Monas"),
        )
        assertEquals(
            MapsCommand.Directions("Monas"),
            MapsCommandParser.parse("menuju Monas"),
        )
    }

    @Test
    fun directionNounPhraseParsesDestination() {
        assertEquals(
            MapsCommand.Directions("mcdonald"),
            MapsCommandParser.parse("petunjuk arah ke mcdonald"),
        )
    }

    @Test
    fun directionQuestionsParseDestination() {
        assertEquals(
            MapsCommand.Directions("mcdonald"),
            MapsCommandParser.parse("gimana cara ke mcdonald"),
        )
        assertEquals(
            MapsCommand.Directions("monas"),
            MapsCommandParser.parse("bagaimana cara menuju monas"),
        )
        assertEquals(
            MapsCommand.Directions("mcdonald"),
            MapsCommandParser.parse("gimana jalan ke mcdonald"),
        )
    }

    @Test
    fun etaAndTrafficQuestionsParseDirections() {
        assertEquals(
            MapsCommand.Directions("Sentral Senayan"),
            MapsCommandParser.parse("berapa lama perjalanan ke Sentral Senayan"),
        )
        assertEquals(
            MapsCommand.Directions("mcdonald"),
            MapsCommandParser.parse("berapa lama ke mcdonald"),
        )
        assertEquals(
            MapsCommand.Directions("kantor"),
            MapsCommandParser.parse("bagaimana lalu lintas ke kantor"),
        )
        assertEquals(
            MapsCommand.Directions("kantor"),
            MapsCommandParser.parse("gimana lalu lintas menuju kantor"),
        )
    }

    @Test
    fun explicitOriginIsNotTreatedAsDestination() {
        assertNull(MapsCommandParser.parse("arahkan ke Monas dari Bandara"))
        assertNull(MapsCommandParser.parse("bagaimana cara menuju Kota Tua dari Bandara"))
        assertEquals(
            MapsCommand.Search("arahkan ke Monas dari Bandara", false),
            MapsCommandParser.parseWithSearchFallback("arahkan ke Monas dari Bandara"),
        )
    }

    @Test
    fun searchCommandsParseQuery() {
        assertEquals(
            MapsCommand.Search("spbu terdekat", false),
            MapsCommandParser.parse("cari spbu terdekat"),
        )
        assertEquals(
            MapsCommand.Search("indomaret terdekat", false),
            MapsCommandParser.parse("di mana indomaret terdekat"),
        )
    }

    @Test
    fun openNowQuestionsParseSearchQuery() {
        assertEquals(
            MapsCommand.Search("Kimia Farma", true),
            MapsCommandParser.parse("apa Kimia Farma masih buka"),
        )
        assertEquals(
            MapsCommand.Search("mcdonald", true),
            MapsCommandParser.parse("apakah mcdonald buka sekarang"),
        )
    }

    @Test
    fun openNowQualifierIsStrippedFromQuery() {
        val command = MapsCommandParser.parse("carikan tempat makan yang masih buka saat ini")

        assertEquals(MapsCommand.Search("tempat makan", true), command)
    }

    @Test
    fun caranyaVariantParsesDestination() {
        assertEquals(
            MapsCommand.Directions("monas"),
            MapsCommandParser.parse("gimana caranya ke monas"),
        )
        assertEquals(
            MapsCommand.Directions("monas"),
            MapsCommandParser.parse("bagaimana caranya menuju monas"),
        )
    }

    @Test
    fun arahVerbParsesDestination() {
        assertEquals(
            MapsCommand.Directions("monas"),
            MapsCommandParser.parse("arah ke monas"),
        )
    }

    @Test
    fun distanceQuestionsParseDirections() {
        assertEquals(
            MapsCommand.Directions("monas"),
            MapsCommandParser.parse("berapa kilometer ke monas"),
        )
        assertEquals(
            MapsCommand.Directions("monas"),
            MapsCommandParser.parse("berapa meter ke monas"),
        )
        assertEquals(
            MapsCommand.Directions("monas"),
            MapsCommandParser.parse("berapa jauh ke monas"),
        )
    }

    @Test
    fun fastestRouteParsesDirections() {
        assertEquals(
            MapsCommand.Directions("monas"),
            MapsCommandParser.parse("rute tercepat ke monas"),
        )
        assertEquals(
            MapsCommand.Directions("monas"),
            MapsCommandParser.parse("jalan tercepat menuju monas"),
        )
    }

    @Test
    fun reverseWhereQuestionsParseSearchQuery() {
        assertEquals(
            MapsCommand.Search("monas", false),
            MapsCommandParser.parse("monas ada di mana"),
        )
        assertEquals(
            MapsCommand.Search("apotek terdekat", false),
            MapsCommandParser.parse("apotek terdekat ada di mana"),
        )
        assertEquals(
            MapsCommand.Search("monas", false),
            MapsCommandParser.parse("monas di mana"),
        )
        assertEquals(
            MapsCommand.Search("monas", false),
            MapsCommandParser.parse("monas letaknya di mana"),
        )
        assertEquals(
            MapsCommand.Search("monas", false),
            MapsCommandParser.parse("monas ada dimana"),
        )
    }

    @Test
    fun reverseSideQuestionsParseSearchQuery() {
        assertEquals(
            MapsCommand.Search("apotek", false),
            MapsCommandParser.parse("apotek sebelah mana"),
        )
        assertEquals(
            MapsCommand.Search("stasiun", false),
            MapsCommandParser.parse("stasiun daerah mana"),
        )
    }

    @Test
    fun reverseDirectionQuestionsParseDestination() {
        assertEquals(
            MapsCommand.Directions("monas"),
            MapsCommandParser.parse("lewat mana ke monas"),
        )
        assertEquals(
            MapsCommand.Directions("monas"),
            MapsCommandParser.parse("lewat mana jalan ke monas"),
        )
        assertEquals(
            MapsCommand.Directions("monas"),
            MapsCommandParser.parse("monas ke arah mana"),
        )
        assertEquals(
            MapsCommand.Directions("monas"),
            MapsCommandParser.parse("ke arah mana monas"),
        )
    }

    @Test
    fun fillerPrefixesAreStrippedBeforeParsing() {
        assertEquals(
            MapsCommand.Directions("monas"),
            MapsCommandParser.parse("maaf, arahkan ke monas"),
        )
        assertEquals(
            MapsCommand.Search("apotek terdekat", false),
            MapsCommandParser.parse("permisi, mau tanya di mana apotek terdekat"),
        )
        assertEquals(
            MapsCommand.Directions("monas"),
            MapsCommandParser.parse("numpang nanya berapa lama ke monas"),
        )
        assertEquals(
            MapsCommand.Directions("mcdonald"),
            MapsCommandParser.parse("tau gak tunjukin jalan ke mcdonald"),
        )
        assertEquals(
            MapsCommand.Search("nasi padang enak", false),
            MapsCommandParser.parseWithSearchFallback("permisi, mau tanya nasi padang enak"),
        )
    }

    @Test
    fun nonMapsCommandsReturnNull() {
        assertNull(MapsCommandParser.parse("tambah beras 2 kg"))
        assertNull(MapsCommandParser.parse("cari"))
        assertNull(MapsCommandParser.parse(""))
    }

    @Test
    fun directionsUrlEncodesDestination() {
        val url = MapsCommand.Directions("Bandara Soekarno-Hatta").url()

        assertTrue(url.startsWith("https://www.google.com/maps/dir/?api=1&destination="))
        assertTrue(url.contains("travelmode=driving"))
    }

    @Test
    fun searchUrlEncodesQuery() {
        val url = MapsCommand.Search("spbu terdekat", false).url()

        assertEquals("https://www.google.com/maps/search/?api=1&query=spbu+terdekat", url)
    }
}
