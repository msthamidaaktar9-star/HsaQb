package com.mindnest.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CsvCodecTest {
    @Test fun roundTripsCommasQuotesAndNewlines() {
        val rows = listOf(listOf("Name", "Notes"), listOf("Map", "Contains, comma"), listOf("Quote", "She said \"hello\""), listOf("Line", "first\nsecond"))
        assertEquals(rows, CsvCodec.parse(CsvCodec.encode(rows)))
    }

    @Test fun parsesCrLfAndEmptyCells() {
        assertEquals(listOf(listOf("a", "b", ""), listOf("1", "2", "3")), CsvCodec.parse("a,b,\r\n1,2,3"))
    }
    @Test(expected = IllegalArgumentException::class)
    fun rejectsAnUnclosedQuotedCell() {
        CsvCodec.parse("name,\"unfinished")
    }

}
