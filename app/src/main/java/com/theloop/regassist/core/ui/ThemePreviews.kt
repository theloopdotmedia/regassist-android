package com.theloop.regassist.core.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.theloop.regassist.core.ui.theme.RegiSureTheme
import com.theloop.regassist.core.ui.theme.Spacing

/** Renders a preview in both light and dark mode. */
@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
annotation class ThemePreviews

/** Wraps preview content in the app theme on the screen background. */
@Composable
internal fun PreviewSurface(content: @Composable () -> Unit) {
    RegiSureTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Box(Modifier.padding(Spacing.md)) { content() }
        }
    }
}
