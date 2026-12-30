package com.theloop.regassist.feature.documents.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.CloseTopBar
import com.theloop.regassist.feature.documents.data.Document
import kotlin.math.roundToInt

private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f

// Sharp enough to read when zoomed in a little, without holding huge bitmaps for every page.
private const val RENDER_SCALE = 1.5f
private const val MAX_RENDER_WIDTH = 1600

/** Shows [item] full screen: pages side by side to swipe through, each pinch-zoomable. */
@Composable
fun DocumentViewer(
    item: DocumentItem,
    loadPage: suspend (Document, Int, Int) -> Bitmap?,
    onDismiss: () -> Unit,
) {
    val document = item.document
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val pager = rememberPagerState { document.pageCount }
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            ) {
                HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { index ->
                    Page(document, index, loadPage)
                }
                // Over the page, so zooming can use the whole screen.
                CloseTopBar(closeDescription = stringResource(R.string.cd_close_viewer), onClose = onDismiss) {
                    Column {
                        Text(
                            text = item.typeLabel ?: stringResource(R.string.document_detecting),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (document.pageCount > 1) {
                            Text(
                                text = stringResource(R.string.page_of, pager.currentPage + 1, document.pageCount),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Page(document: Document, index: Int, loadPage: suspend (Document, Int, Int) -> Bitmap?) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val width = with(LocalDensity.current) { (maxWidth.toPx() * RENDER_SCALE).roundToInt() }
            .coerceIn(1, MAX_RENDER_WIDTH)
        val page by produceState<PageState>(PageState.Loading, document.filePath, index) {
            value = loadPage(document, index, width)?.let { PageState.Loaded(it.asImageBitmap()) } ?: PageState.Failed
        }
        when (val state = page) {
            PageState.Loading -> CircularProgressIndicator(color = Color.White)
            PageState.Failed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(painterResource(R.drawable.ic_document), contentDescription = null)
                Text(stringResource(R.string.document_unreadable), style = MaterialTheme.typography.bodyMedium)
            }
            is PageState.Loaded -> ZoomableImage(
                bitmap = state.bitmap,
                contentDescription = stringResource(R.string.cd_document_page, index + 1, document.pageCount),
            )
        }
    }
}

private sealed interface PageState {
    data object Loading : PageState
    data object Failed : PageState
    data class Loaded(val bitmap: ImageBitmap) : PageState
}

/**
 * An image that zooms with a pinch and pans once zoomed. At normal size, one-finger drags are left
 * for the pager. Double tap zooms in, or back out.
 */
@Composable
private fun ZoomableImage(bitmap: ImageBitmap, contentDescription: String) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Image(
        bitmap = bitmap,
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        scale = if (scale > 1f) 1f else DOUBLE_TAP_ZOOM
                        offset = Offset.Zero
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers > 1 || scale > 1f) {
                            scale = (scale * event.calculateZoom()).coerceIn(1f, MAX_ZOOM)
                            // Keep the page covering the screen: no panning past its edges.
                            val maxX = size.width * (scale - 1) / 2
                            val maxY = size.height * (scale - 1) / 2
                            val moved = offset + event.calculatePan()
                            offset = Offset(moved.x.coerceIn(-maxX, maxX), moved.y.coerceIn(-maxY, maxY))
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            },
    )
}
