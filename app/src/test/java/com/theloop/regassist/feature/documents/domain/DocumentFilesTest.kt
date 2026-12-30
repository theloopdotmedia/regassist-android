package com.theloop.regassist.feature.documents.domain

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

class DocumentFilesTest {

    @Test
    fun `PDFs and common photo types can be added`() {
        assertEquals(DocumentKind.Pdf, DocumentFiles.kindOf("application/pdf"))
        listOf("image/jpeg", "image/png", "image/webp", "image/heic", "image/heif", "IMAGE/JPEG").forEach {
            assertEquals(it, DocumentKind.Image, DocumentFiles.kindOf(it))
        }
    }

    @Test
    fun `other types, or none, can't be added`() {
        listOf("text/plain", "image/svg+xml", "image/gif", "application/zip", "application/octet-stream", null).forEach {
            assertNull(it, DocumentFiles.kindOf(it))
        }
    }

    @Test
    fun `the limit is 20 MB`() {
        assertEquals(20L * 1024 * 1024, DocumentFiles.MAX_BYTES)
    }

    @Test
    fun `a file at the limit is copied whole`() {
        val bytes = ByteArray(100) { it.toByte() }
        val out = ByteArrayOutputStream()

        val copied = DocumentFiles.copyLimited(ByteArrayInputStream(bytes), out, limit = 100)

        assertEquals(100, copied)
        assertArrayEquals(bytes, out.toByteArray())
    }

    @Test
    fun `a file over the limit fails as too large`() {
        try {
            DocumentFiles.copyLimited(ByteArrayInputStream(ByteArray(101)), ByteArrayOutputStream(), limit = 100)
            fail("Expected the copy to fail")
        } catch (e: DocumentImportException) {
            assertEquals(ImportFailure.TooLarge, e.reason)
        }
    }
}
