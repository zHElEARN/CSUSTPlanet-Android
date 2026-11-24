package com.zhelearn.csustplanet.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

@Composable
internal fun RelativeDateBadge(
    text: String,
    style: RelativeDateStyle,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val (contentColor, containerColor) = when (style) {
        RelativeDateStyle.Secondary -> scheme.onSurfaceVariant to scheme.surfaceContainerHighest
        RelativeDateStyle.Overdue, RelativeDateStyle.Today -> scheme.onErrorContainer to scheme.errorContainer
        RelativeDateStyle.Tomorrow -> scheme.onTertiaryFixedVariant to scheme.tertiaryFixed
        RelativeDateStyle.DayAfterTomorrow -> if (dark) {
            Color(0xFFA0D6AB) to Color(0xFF1E3826)
        } else {
            Color(0xFF245331) to Color(0xFFD3ECD7)
        }
        RelativeDateStyle.Upcoming -> if (dark) {
            Color(0xFFBCD8FF) to Color(0xFF203951)
        } else {
            Color(0xFF234D7C) to Color(0xFFDAE8FC)
        }
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}
