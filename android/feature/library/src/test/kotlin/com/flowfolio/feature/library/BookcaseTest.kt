package com.flowfolio.feature.library

import org.junit.Assert.assertEquals
import org.junit.Test

class BookcaseTest {
    @Test
    fun aSmallLibraryLeavesTheRestOfTheCaseEmpty() {
        assertEquals(3, emptyShelves(0))
        assertEquals(1, emptyShelves(2))
    }

    @Test
    fun aFullCaseHasNoEmptyShelves() {
        assertEquals(0, emptyShelves(3))
        assertEquals(0, emptyShelves(40))
    }
}
