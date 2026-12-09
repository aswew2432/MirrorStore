package com.mirrorstore.installer

import org.junit.Assert.assertEquals
import org.junit.Test

class SigningCheckTest {
    @Test fun verifiesCompleteSignerSets() {
        assertEquals(SigningCheck.MATCH, compareSigners(setOf("a", "b"), setOf("b", "a"), emptySet()))
        assertEquals(SigningCheck.MISMATCH, compareSigners(setOf("a", "b"), setOf("a"), setOf("a", "b")))
    }

    @Test fun reportsRotationWithoutApprovingTheInstall() {
        assertEquals(SigningCheck.ROTATION, compareSigners(setOf("a"), setOf("b"), setOf("a", "b")))
        assertEquals(SigningCheck.MISMATCH, compareSigners(setOf("b"), setOf("a"), setOf("a")))
        assertEquals(SigningCheck.UNKNOWN, compareSigners(setOf("a"), emptySet(), emptySet()))
    }
}
