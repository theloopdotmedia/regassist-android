package com.theloop.regassist.feature.documents.domain

import java.io.InputStream
import java.io.OutputStream

/** Why a file couldn't be added to an application. */
enum class ImportFailure { TooLarge, Unsupported, Unreadable, StorageFailed }

class DocumentImportException(val reason: ImportFailure, cause: Throwable? = null) : Exception(reason.name, cause)

enum class DocumentKind { Pdf, Image }

/** Which files can be added, and how big. */
object DocumentFiles {

    const val MAX_BYTES = 20L * 1024 * 1024

    const val PDF = "application/pdf"

    /** Images BitmapFactory can decode. HEIC needs Android 9, which most phones in use have. */
    private val imageTypes = setOf("image/jpeg", "image/jpg", "image/png", "image/webp", "image/heic", "image/heif")

    /** What [mimeType] is stored as, or null when it can't be added. */
    fun kindOf(mimeType: String?): DocumentKind? = when (mimeType?.lowercase()) {
        PDF -> DocumentKind.Pdf
        in imageTypes -> DocumentKind.Image
        else -> null
    }

    /**
     * Copies [input] to [output] and returns the bytes copied, throwing [ImportFailure.TooLarge] as
     * soon as more than [limit] arrive. Providers don't always report a size, so it's counted here.
     */
    fun copyLimited(input: InputStream, output: OutputStream, limit: Long = MAX_BYTES): Long {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) return total
            total += read
            if (total > limit) throw DocumentImportException(ImportFailure.TooLarge)
            output.write(buffer, 0, read)
        }
    }
}
