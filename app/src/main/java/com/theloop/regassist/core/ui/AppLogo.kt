package com.theloop.regassist.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.theloop.regassist.R

/**
 * The app's logo: the launcher icon's own layers, so the two always match, in a rounded square.
 * Decorative; the app's name is always shown or read out beside it.
 */
@Composable
fun AppLogo(modifier: Modifier = Modifier, size: Dp = 40.dp) {
    // Adaptive icon layers are 108dp with the visible icon in the middle 72dp.
    val layerSize = size * ADAPTIVE_LAYER_SCALE
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * CORNER_FRACTION)),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null, modifier = Modifier.requiredSize(layerSize))
        Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.requiredSize(layerSize))
    }
}

private const val ADAPTIVE_LAYER_SCALE = 108f / 72f
private const val CORNER_FRACTION = 0.28f

@ThemePreviews
@Composable
private fun AppLogoPreview() {
    PreviewSurface { AppLogo(size = 96.dp) }
}
