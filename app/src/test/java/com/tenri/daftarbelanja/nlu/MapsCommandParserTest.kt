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
    fun openNowQualifierIsStrippedFromQuery() {
        val command = MapsCommandParser.parse("carikan tempat makan yang masih buka saat ini")

        assertEquals(MapsCommand.Search("tempat makan", true), command)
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
