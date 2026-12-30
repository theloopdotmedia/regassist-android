package com.theloop.regassist.feature.documents.data

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import com.theloop.regassist.feature.documents.domain.DocumentFiles
import com.theloop.regassist.feature.documents.domain.DocumentImportException
import com.theloop.regassist.feature.documents.domain.ImportFailure
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Native graphics, so images are really decoded and encoded.
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DocumentFileStoreTest {

    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var filesDir: File
    private lateinit var cacheDir: File

    // PdfRenderer only runs on a device, so the page count comes from here.
    private var countPdfPages: (File) -> Int = { 3 }

    private val store by lazy {
        DocumentFileStore(filesDir, cacheDir, { error("No picker in tests") }, countPdfPages = { countPdfPages(it) })
    }

    @Before
    fun setUp() {
        filesDir = temp.newFolder("files")
        cacheDir = temp.newFolder("cache")
    }

    private fun documentsDir(applicationId: Long) = File(filesDir, "applications/$applicationId/documents")

    private fun source(bytes: ByteArray, mimeType: String?, name: String = "file") =
        DocumentSource(name, mimeType) { bytes.inputStream() }

    private fun png(width: Int, height: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        return temp.newFile().apply { outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } }.readBytes()
    }

    private fun bounds(path: String) = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
        BitmapFactory.decodeFile(path, this)
    }

    private suspend fun importFailure(source: DocumentSource): ImportFailure {
        try {
            store.import(1, source)
        } catch (e: DocumentImportException) {
            return e.reason
        }
        fail("Expected the import to fail")
        error("Unreachable")
    }

    @Test
    fun `a PDF is copied as it is into the application's folder, with its page count`() = runTest {
        val bytes = "%PDF-1.7 three pages".toByteArray()

        val stored = store.import(7, source(bytes, DocumentFiles.PDF))

        val file = File(stored.path)
        assertEquals(documentsDir(7), file.parentFile)
        assertTrue(file.name.matches(Regex("[0-9a-f-]{36}\\.pdf")))
        assertArrayEquals(bytes, file.readBytes())
        assertEquals(DocumentFiles.PDF, stored.mimeType)
        assertEquals(3, stored.pageCount)
    }

    @Test
    fun `each document gets its own file`() = runTest {
        val first = store.import(1, source(byteArrayOf(1), DocumentFiles.PDF))
        val second = store.import(1, source(byteArrayOf(1), DocumentFiles.PDF))

        assertTrue(first.path != second.path)
    }

    @Test
    fun `a PDF that can't be opened is rejected and not kept`() = runTest {
        countPdfPages = { throw IOException("Not a PDF") }

        assertEquals(ImportFailure.Unreadable, importFailure(source(byteArrayOf(1, 2), DocumentFiles.PDF)))
        assertTrue(documentsDir(1).listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `a password-protected PDF is rejected`() = runTest {
        countPdfPages = { throw SecurityException("Password required") }

        assertEquals(ImportFailure.Unreadable, importFailure(source(byteArrayOf(1), DocumentFiles.PDF)))
    }

    @Test
    fun `a big photo is downscaled to 2000px on its long side and saved as a one-page JPEG`() = runTest {
        val stored = store.import(1, source(png(4000, 3000), "image/png"))

        assertTrue(stored.path.endsWith(".jpg"))
        assertEquals("image/jpeg", stored.mimeType)
        assertEquals(1, stored.pageCount)
        val saved = bounds(stored.path)
        assertEquals("image/jpeg", saved.outMimeType)
        assertEquals(2000, saved.outWidth)
        assertEquals(1500, saved.outHeight)
    }

    @Test
    fun `a tall photo is limited by its height`() = runTest {
        val saved = bounds(store.import(1, source(png(1500, 6000), "image/png")).path)

        assertEquals(500, saved.outWidth)
        assertEquals(2000, saved.outHeight)
    }

    @Test
    fun `a small photo keeps its size`() = runTest {
        val saved = bounds(store.import(1, source(png(800, 600), "image/png")).path)

        assertEquals(800, saved.outWidth)
        assertEquals(600, saved.outHeight)
    }

    @Test
    fun `a photo taken sideways is turned upright`() = runTest {
        val jpeg = temp.newFile("sideways.jpg")
        jpeg.outputStream().use { Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        ExifInterface(jpeg.path).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            saveAttributes()
        }

        val saved = bounds(store.import(1, source(jpeg.readBytes(), "image/jpeg")).path)

        assertEquals(300, saved.outWidth)
        assertEquals(400, saved.outHeight)
    }

    @Test
    fun `a file over 20 MB is rejected and nothing of it is kept`() = runTest {
        val tooBig = DocumentSource("big.pdf", DocumentFiles.PDF) { ZeroStream(DocumentFiles.MAX_BYTES + 1) }

        assertEquals(ImportFailure.TooLarge, importFailure(tooBig))
        assertTrue(documentsDir(1).listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `a file of exactly 20 MB is accepted`() = runTest {
        val stored = store.import(1, DocumentSource("max.pdf", DocumentFiles.PDF) { ZeroStream(DocumentFiles.MAX_BYTES) })

        assertEquals(DocumentFiles.MAX_BYTES, File(stored.path).length())
    }

    @Test
    fun `an unsupported type is rejected without being read`() = runTest {
        val opened = mutableListOf<String?>()
        listOf("text/plain", "image/gif", null).forEach { type ->
            val source = DocumentSource("file", type) { opened += type; byteArrayOf(1).inputStream() }
            assertEquals(ImportFailure.Unsupported, importFailure(source))
        }
        assertTrue(opened.isEmpty())
    }

    @Test
    fun `an image that doesn't decode is rejected and not kept`() = runTest {
        assertEquals(ImportFailure.Unreadable, importFailure(source("not an image".toByteArray(), "image/jpeg")))
        assertTrue(documentsDir(1).listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `a file the provider won't open is unreadable`() = runTest {
        val revoked = DocumentSource("gone.pdf", DocumentFiles.PDF) { throw SecurityException("Permission revoked") }

        assertEquals(ImportFailure.Unreadable, importFailure(revoked))
    }

    @Test
    fun `deleting a document removes its file and thumbnail`() = runTest {
        val stored = store.import(1, source(byteArrayOf(1), DocumentFiles.PDF))
        val thumbnail = store.thumbnailFile(stored.path).apply { parentFile!!.mkdirs(); writeText("jpeg") }

        store.delete(stored.path)

        assertFalse(File(stored.path).exists())
        assertFalse(thumbnail.exists())
    }

    @Test
    fun `deleting an application removes its folder and thumbnails, not others'`() = runTest {
        val stored = store.import(1, source(byteArrayOf(1), DocumentFiles.PDF))
        val other = store.import(2, source(byteArrayOf(1), DocumentFiles.PDF))
        val thumbnail = store.thumbnailFile(stored.path).apply { parentFile!!.mkdirs(); writeText("jpeg") }

        store.deleteApplication(1)

        assertFalse(File(filesDir, "applications/1").exists())
        assertFalse(thumbnail.exists())
        assertTrue(File(other.path).exists())
        assertEquals(listOf(2L), store.storedApplicationIds())
    }

    @Test
    fun `a scan left in the cache is discarded, files elsewhere are kept`() = runTest {
        val scan = File(cacheDir, "mlkit_docscan/scan.pdf").apply { parentFile!!.mkdirs(); writeText("%PDF") }
        val elsewhere = temp.newFile("elsewhere.pdf")

        store.discardCached(Uri.fromFile(scan))
        store.discardCached(Uri.fromFile(elsewhere))

        assertFalse(scan.exists())
        assertTrue(elsewhere.exists())
    }
}

/** [size] zero bytes, without holding them in memory. */
private class ZeroStream(private var size: Long) : InputStream() {
    override fun read(): Int = if (size-- > 0) 0 else -1

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (size <= 0) return -1
        val n = minOf(len.toLong(), size).toInt()
        b.fill(0, off, off + n)
        size -= n
        return n
    }
}
