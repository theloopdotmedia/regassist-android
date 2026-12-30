package com.theloop.regassist.feature.documents.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Draws document pages as bitmaps, for thumbnails and the viewer. */
@Singleton
class DocumentRenderer @Inject constructor(private val files: DocumentFileStore) {

    /** The first page, small, cached in cacheDir; null if the file can't be read. */
    suspend fun thumbnail(document: Document): Bitmap? = withContext(Dispatchers.IO) {
        val cached = files.thumbnailFile(document.filePath)
        if (cached.exists()) BitmapFactory.decodeFile(cached.path)?.let { return@withContext it }
        val bitmap = render(document, 0, THUMBNAIL_WIDTH) ?: return@withContext null
        try {
            cached.parentFile?.mkdirs()
            FileOutputStream(cached).use { bitmap.compress(Bitmap.CompressFormat.JPEG, THUMBNAIL_QUALITY, it) }
        } catch (e: IOException) {
            // Only a cache; it's drawn again next time.
            Log.w(TAG, "Couldn't cache a thumbnail", e)
            cached.delete()
        }
        bitmap
    }

    /** Page [index], about [width] pixels wide; null if the file can't be read. */
    suspend fun page(document: Document, index: Int, width: Int): Bitmap? = withContext(Dispatchers.IO) {
        render(document, index, width)
    }

    private fun render(document: Document, index: Int, width: Int): Bitmap? = try {
        if (document.isPdf) renderPdfPage(File(document.filePath), index, width)
        else decodeImage(File(document.filePath), width)
    } catch (e: IOException) {
        Log.w(TAG, "Couldn't render a document", e)
        null
    } catch (e: SecurityException) {
        Log.w(TAG, "Couldn't render a document", e)
        null
    }

    private fun renderPdfPage(file: File, index: Int, width: Int): Bitmap = openPdf(file) { renderer ->
        renderer.openPage(index).use { page ->
            val height = (width.toFloat() * page.height / page.width).roundToInt().coerceAtLeast(1)
            // Pages are transparent where nothing is printed.
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                Canvas(it).drawColor(Color.WHITE)
                page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
        }
    }

    // Stored images are already JPEGs of at most 2000px, so sampling down is enough.
    private fun decodeImage(file: File, width: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (max(bounds.outWidth, 1) / (sample * 2) >= width) sample *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private companion object {
        const val TAG = "DocumentRenderer"
        const val THUMBNAIL_WIDTH = 360
        const val THUMBNAIL_QUALITY = 80
    }
}
