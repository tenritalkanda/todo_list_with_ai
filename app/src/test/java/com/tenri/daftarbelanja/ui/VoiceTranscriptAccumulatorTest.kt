package com.tenri.daftarbelanja.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceTranscriptAccumulatorTest {
    private val accumulator = VoiceTranscriptAccumulator()

    @Test
    fun livePartialShowsAfterCommittedSegments() {
        accumulator.onFinal("beli apel")
        accumulator.onPartial("dan susu")

        assertEquals("beli apel", accumulator.committed())
        assertEquals("dan susu", accumulator.partial())
        assertEquals("beli apel dan susu", accumulator.text())
    }

    @Test
    fun finalReplacesItsOwnPartial() {
        accumulator.onPartial("beli ap")
        accumulator.onFinal("beli apel")

        assertEquals("beli apel", accumulator.text())
        assertEquals("", accumulator.partial())
    }

    @Test
    fun joinsSegmentsWithSingleSpace() {
        accumulator.onFinal("beli apel")
        accumulator.onFinal("dan susu")

        assertEquals("beli apel dan susu", accumulator.text())
    }

    @Test
    fun ignoresBlankResults() {
        accumulator.onFinal("  ")
        accumulator.onPartial("")

        assertEquals("", accumulator.text())
        assertEquals("", accumulator.committed())
    }

    @Test
    fun ignoresDuplicateConsecutiveFinal() {
        accumulator.onFinal("beli apel")
        accumulator.onFinal("beli apel")

        assertEquals("beli apel", accumulator.text())
    }

    @Test
    fun resetClearsCommittedAndPartial() {
        accumulator.onFinal("beli apel")
        accumulator.onPartial("dan")
        accumulator.reset()

        assertEquals("", accumulator.text())
        assertEquals("", accumulator.committed())
        assertEquals("", accumulator.partial())
    }
}