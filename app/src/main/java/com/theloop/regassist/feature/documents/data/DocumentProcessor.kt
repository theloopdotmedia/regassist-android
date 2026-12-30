package com.theloop.regassist.feature.documents.data

import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Reads a document's text on the phone with ML Kit. The text is never logged. */
@Singleton
class DocumentProcessor @Inject constructor(private val renderer: DocumentRenderer) {

    // One document at a time: each page is a large bitmap.
    private val lock = Mutex()

    /**
     * The text of the first [Document.MAX_READ_PAGES] pages, each after a [pageMarker]. Null if
     * the file can't be opened; throws if recognition fails, which is worth retrying.
     */
    suspend fun read(document: Document): String? = lock.withLock {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val pages = (0 until minOf(document.pageCount, Document.MAX_READ_PAGES)).map { index ->
                // PDF pages are drawn about 2000px wide; images are stored at most that, so come as they are.
                val bitmap = renderer.page(document, index, PAGE_WIDTH) ?: return@withLock null
                try {
                    recognizer.process(InputImage.fromBitmap(bitmap, 0)).await().text
                } finally {
                    bitmap.recycle()
                }
            }
            pages.mapIndexed { index, text -> pageMarker(index + 1) + text }.joinToString("\n")
        } finally {
            recognizer.close()
        }
    }

    private companion object {
        const val PAGE_WIDTH = 2000

        fun pageMarker(page: Int) = "--- Page $page ---\n"
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { continuation.resume(it) }
    addOnFailureListener { continuation.resumeWithException(it) }
}
