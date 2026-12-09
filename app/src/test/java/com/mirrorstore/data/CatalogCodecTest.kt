package com.mirrorstore.data

import com.mirrorstore.domain.model.CatalogEntryDto
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class CatalogCodecTest {
    private val codec = CatalogCodec(Json { prettyPrint = true; ignoreUnknownKeys = true })
    private val entry = CatalogEntryDto("Firefox", "org.mozilla.firefox", "https://www.apkmirror.com/apk/mozilla/firefox/", "Tools", true, "Notas")

    @Test fun exportRoundTripsEditableMetadata() {
        assertEquals(listOf(entry), codec.decode(codec.encode(listOf(entry)).inputStream()))
    }

    @Test fun badRowsAreRejectedBeforeAnyMerge() {
        fails(CatalogProblem.Kind.LINK) {
            val rows = listOf(entry, entry.copy(packageName = "dev.example.app", apkmirrorUrl = "https://not-apkmirror.example/"))
            codec.decode(codec.encode(rows).inputStream())
        }
        fails(CatalogProblem.Kind.DUPLICATE) {
            codec.decode(codec.encode(listOf(entry, entry.copy(notes = "duplicate"))).inputStream())
        }
    }

    @Test fun limitsInputAndExportSize() {
        fails(CatalogProblem.Kind.LIMIT) { codec.decode(ByteArray(1024 * 1024 + 1).inputStream()) }
        val rows = (0 until 350).map { entry.copy(packageName = "org.mozilla.app$it", notes = "a".repeat(4000)) }
        fails(CatalogProblem.Kind.LIMIT) { codec.encode(rows) }
    }

    private fun fails(kind: CatalogProblem.Kind, block: () -> Unit) {
        try { block(); fail("Expected $kind") }
        catch (problem: CatalogProblem) { assertEquals(kind, problem.kind) }
    }
}
