package org.codeforgelabs.pdfworkspace.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.util.UUID

/**
 * Unit tests validating DocumentId value class invariants and identity semantics.
 */
class DocumentIdTest {

    @Test
    fun testStableIdentityEquality() {
        val rawUuid = UUID.randomUUID()
        val id1 = DocumentId(rawUuid)
        val id2 = DocumentId(rawUuid)

        assertEquals("Identical UUID values must produce identical DocumentId", id1, id2)
        assertEquals("Identical DocumentId must produce identical hashCode", id1.hashCode(), id2.hashCode())
    }

    @Test
    fun testDistinctIdentityInequality() {
        val id1 = DocumentId.random()
        val id2 = DocumentId.random()

        assertNotEquals("Distinct random DocumentIds must not be equal", id1, id2)
    }

    @Test
    fun testStringConversionRoundTrip() {
        val original = DocumentId.random()
        val serialized = original.value.toString()
        val deserialized = DocumentId.fromString(serialized)

        assertEquals("Round-trip serialization through UUID string must be lossless", original, deserialized)
    }
}

