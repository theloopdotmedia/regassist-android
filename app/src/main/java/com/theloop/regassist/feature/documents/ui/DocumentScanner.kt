package com.theloop.regassist.feature.documents.ui

import android.app.Activity
import android.net.Uri
import android.util.Log
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult

private const val TAG = "DocumentScanner"

/**
 * Returns a function that opens ML Kit's document scanner: several pages, photos from the gallery
 * allowed, saved as one PDF that's passed to [onScanned]. The scanner comes with Google Play
 * services; [onUnavailable] runs when it can't start, say on a phone without them.
 */
@Composable
fun rememberDocumentScanner(onScanned: (Uri) -> Unit, onUnavailable: () -> Unit): () -> Unit {
    val activity = LocalActivity.current
    val currentOnScanned by rememberUpdatedState(onScanned)
    val currentOnUnavailable by rememberUpdatedState(onUnavailable)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.pdf?.uri?.let { currentOnScanned(it) }
    }
    val client = remember {
        GmsDocumentScanning.getClient(
            GmsDocumentScannerOptions.Builder()
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                .setGalleryImportAllowed(true)
                .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
                .build(),
        )
    }
    return remember(activity) {
        {
            if (activity == null) {
                currentOnUnavailable()
            } else {
                client.getStartScanIntent(activity)
                    .addOnSuccessListener { launcher.launch(IntentSenderRequest.Builder(it).build()) }
                    .addOnFailureListener {
                        Log.w(TAG, "The document scanner couldn't start", it)
                        currentOnUnavailable()
                    }
            }
        }
    }
}
