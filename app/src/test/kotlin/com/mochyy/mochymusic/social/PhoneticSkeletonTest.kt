package com.mochyy.mochymusic.social

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneticSkeletonTest {
    @Test
    fun `phonetic skeleton collapses vowels and double letters`() {
        assertEquals("rhn", PhoneticSkeleton.of("rohan"))
        assertEquals("rhn", PhoneticSkeleton.of("rohaan"))
        assertEquals("rhn", PhoneticSkeleton.of("rohhann"))
        assertEquals("rhn", PhoneticSkeleton.of("rohn"))
    }

    @Test
    fun `similarity scores typo variants high`() {
        assertTrue(PhoneticSkeleton.similarityScore("rohn", "rohan") >= 70)
        assertTrue(PhoneticSkeleton.similarityScore("rohan", "rohan") == 100)
        assertTrue(PhoneticSkeleton.similarityScore("paj", "pajya") >= 90)
    }
}
