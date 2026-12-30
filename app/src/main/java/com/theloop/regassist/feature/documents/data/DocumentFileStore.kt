package com.theloop.regassist.feature.documents.data

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.theloop.regassist.feature.documents.domain.DocumentFiles
import com.theloop.regassist.feature.documents.domain.DocumentImportException
import com.theloop.regassist.feature.documents.domain.DocumentKind
import com.theloop.regassist.feature.documents.domain.ImportFailure
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A file to add: its name for messages, its type as reported, and a way to read it once. */
class DocumentSource(val name: String, val mimeType: String?, val open: () -> InputStream)

/** A document copied into the app's storage. */
data class StoredFile(val path: String, val mimeType: String, val pageCount: Int)

/**
 * Keeps documents in filesDir/applications/{applicationId}/documents/{uuid}.{ext}, which never
 * leaves the phone (see backup_rules.xml), and their thumbnails in cacheDir/thumbnails.
 *
 * Files are copied in as they're picked, never kept as content URIs, which stop working once the
 * permission that came with them lapses. Images are downscaled and saved as JPEG to keep storage small.
 */
@Singleton
class DocumentFileStore internal constructor(
    filesDir: File,
    cacheDir: File,
    private val resolveUri: (Uri) -> DocumentSource,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    // PdfRenderer needs a device; tests replace it.
    private val countPdfPages: (File) -> Int = { file -> openPdf(file) { it.pageCount } },
) {

    @Inject
    constructor(@ApplicationContext context: Context) :
        this(context.filesDir, context.cacheDir, { uri -> context.contentResolver.source(uri) })

    private val cacheDir = cacheDir.canonicalFile
    private val applicationsDir = File(filesDir, "applications")
    private val thumbnailsDir = File(cacheDir, "thumbnails")

    fun source(uri: Uri): DocumentSource = resolveUri(uri)

    /**
     * Copies [source] into [applicationId]'s folder. Throws [DocumentImportException] when it's
     * the wrong type, over [DocumentFiles.MAX_BYTES], can't be read, or can't be stored; nothing
     * is left behind then.
     */
    suspend fun import(applicationId: Long, source: DocumentSource): StoredFile = withContext(io) {
        val kind = DocumentFiles.kindOf(source.mimeType) ?: throw DocumentImportException(ImportFailure.Unsupported)
        val dir = documentsDir(applicationId)
        val id = UUID.randomUUID().toString()
        val temp = File(dir, "$id.tmp")
        val target = File(dir, if (kind == DocumentKind.Pdf) "$id.pdf" else "$id.jpg")
        try {
            if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Couldn't create $dir")
            try {
                source.open().use { input -> FileOutputStream(temp).use { DocumentFiles.copyLimited(input, it) } }
            } catch (e: SecurityException) {
                // The provider revoked or never granted access.
                throw DocumentImportException(ImportFailure.Unreadable, e)
            } catch (e: FileNotFoundException) {
                throw DocumentImportException(ImportFailure.Unreadable, e)
            }
            when (kind) {
                DocumentKind.Pdf -> {
                    if (!temp.renameTo(target)) throw IOException("Couldn't move $temp")
                    StoredFile(target.path, DocumentFiles.PDF, pdfPageCount(target))
                }
                DocumentKind.Image -> {
                    saveDownscaledJpeg(temp, target)
                    StoredFile(target.path, JPEG, 1)
                }
            }
        } catch (e: DocumentImportException) {
            target.delete()
            throw e
        } catch (e: IOException) {
            target.delete()
            throw DocumentImportException(ImportFailure.StorageFailed, e)
        } finally {
            temp.delete()
        }
    }

    /** Removes a document's file and its thumbnail. */
    suspend fun delete(path: String) = withContext(io) {
        File(path).delete()
        thumbnailFile(path).delete()
    }

    /** Removes everything stored for [applicationId]. */
    suspend fun deleteApplication(applicationId: Long) = withContext(io) {
        val dir = File(applicationsDir, applicationId.toString())
        documentsDir(applicationId).listFiles()?.forEach { thumbnailFile(it.path).delete() }
        dir.deleteRecursively()
    }

    /** Deletes the file at [uri] if it's in this app's cache, where the document scanner leaves its results. */
    suspend fun discardCached(uri: Uri) = withContext(io) {
        val path = uri.path?.takeIf { uri.scheme == ContentResolver.SCHEME_FILE } ?: return@withContext
        val file = File(path).canonicalFile
        if (file.path.startsWith(cacheDir.path + File.separator)) file.delete()
    }

    /** The applications that have a folder here. */
    suspend fun storedApplicationIds(): List<Long> = withContext(io) {
        applicationsDir.listFiles().orEmpty().mapNotNull { it.name.toLongOrNull() }
    }

    /** Where the thumbnail of the document at [path] is cached. */
    fun thumbnailFile(path: String): File = File(thumbnailsDir, File(path).nameWithoutExtension + ".jpg")

    private fun documentsDir(applicationId: Long) =
        File(File(applicationsDir, applicationId.toString()), "documents")

    private fun pdfPageCount(file: File): Int {
        val count = try {
            countPdfPages(file)
        } catch (e: IOException) {
            throw DocumentImportException(ImportFailure.Unreadable, e)
        } catch (e: SecurityException) {
            // Password-protected.
            throw DocumentImportException(ImportFailure.Unreadable, e)
        }
        if (count < 1) throw DocumentImportException(ImportFailure.Unreadable)
        return count
    }

    /**
     * Saves [source] as a JPEG at most [MAX_IMAGE_SIDE] on its long side, the right way up, on
     * white so transparent PNGs stay readable.
     */
    private fun saveDownscaledJpeg(source: File, target: File) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw DocumentImportException(ImportFailure.Unreadable)

        // Decode no larger than needed: halve while the result stays above the target size.
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_IMAGE_SIDE) sample *= 2
        val decoded = BitmapFactory.decodeFile(source.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: throw DocumentImportException(ImportFailure.Unreadable)

        val scale = minOf(1f, MAX_IMAGE_SIDE.toFloat() / max(decoded.width, decoded.height))
        val orientation = ExifInterface(source.path)
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        val swapsSides = orientation in SIDEWAYS
        val width = ((if (swapsSides) decoded.height else decoded.width) * scale).roundToInt().coerceAtLeast(1)
        val height = ((if (swapsSides) decoded.width else decoded.height) * scale).roundToInt().coerceAtLeast(1)

        // Turn about the centre, then scale and move into the output.
        val matrix = Matrix().apply {
            postTranslate(-decoded.width / 2f, -decoded.height / 2f)
            orient(orientation)
            postScale(scale, scale)
            postTranslate(width / 2f, height / 2f)
        }
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(output).apply {
            drawColor(Color.WHITE)
            drawBitmap(decoded, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        decoded.recycle()
        try {
            FileOutputStream(target).use { out ->
                if (!output.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) throw IOException("Couldn't encode")
            }
        } finally {
            output.recycle()
        }
    }

    internal companion object {
        const val MAX_IMAGE_SIDE = 2000
        const val JPEG_QUALITY = 85
        const val JPEG = "image/jpeg"

        private val SIDEWAYS = setOf(
            ExifInterface.ORIENTATION_ROTATE_90,
            ExifInterface.ORIENTATION_ROTATE_270,
            ExifInterface.ORIENTATION_TRANSPOSE,
            ExifInterface.ORIENTATION_TRANSVERSE,
        )
    }
}

/** Opens [file] with [PdfRenderer] for [block], closing both afterwards. */
internal fun <T> openPdf(file: File, block: (PdfRenderer) -> T): T =
    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
        val renderer = PdfRenderer(descriptor)
        try {
            block(renderer)
        } finally {
            renderer.close()
        }
    }

/** Applies the EXIF [orientation], so the image shows the way the camera was held. */
private fun Matrix.orient(orientation: Int) {
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(270f); postScale(-1f, 1f) }
    }
}

/** The display name and type the provider reports for [uri], the type guessed from the name if it doesn't say. */
private fun ContentResolver.source(uri: Uri): DocumentSource {
    val name = query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    } ?: uri.lastPathSegment ?: uri.toString()
    val type = getType(uri)?.takeUnless { it == "application/octet-stream" }
        ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
    return DocumentSource(name, type) { openInputStream(uri) ?: throw FileNotFoundException("Can't open $uri") }
}
