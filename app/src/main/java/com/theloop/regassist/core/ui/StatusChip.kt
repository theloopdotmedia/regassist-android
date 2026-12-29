package com.theloop.regassist.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.theloop.regassist.core.ui.theme.Spacing
import com.theloop.regassist.core.ui.theme.statusColors

enum class StatusTone { Neutral, Info, Success, Warning, Error }

/** Small, non-interactive pill that labels a status. */
@Composable
fun StatusChip(
    text: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
) {
    val (container, content) = toneColors(tone)
    Surface(modifier = modifier, shape = CircleShape, color = container, contentColor = content) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = Spacing.xs),
        )
    }
}

@Composable
private fun toneColors(tone: StatusTone): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    val status = MaterialTheme.statusColors
    return when (tone) {
        StatusTone.Neutral -> scheme.secondaryContainer to scheme.onSecondaryContainer
        StatusTone.Info -> scheme.primaryContainer to scheme.onPrimaryContainer
        StatusTone.Success -> status.successContainer to status.onSuccessContainer
        StatusTone.Warning -> status.warningContainer to status.onWarningContainer
        StatusTone.Error -> scheme.errorContainer to scheme.onErrorContainer
    }
}

@ThemePreviews
@Composable
private fun StatusChipPreview() {
    PreviewSurface {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            StatusChip(text = "Draft", tone = StatusTone.Neutral)
            StatusChip(text = "Ready", tone = StatusTone.Info)
            StatusChip(text = "Done", tone = StatusTone.Success)
            StatusChip(text = "2 warnings", tone = StatusTone.Warning)
            StatusChip(text = "3 errors", tone = StatusTone.Error)
        }
    }
}
