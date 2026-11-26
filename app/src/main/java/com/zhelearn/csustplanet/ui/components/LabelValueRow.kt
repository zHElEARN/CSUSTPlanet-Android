package com.zhelearn.csustplanet.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Shared label/value layout for read-only details. Callers own row padding and dividers. */
@Composable
internal fun LabelValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    labelStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    valueStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    labelWeight: Float? = null,
    valueWeight: Float? = 1f,
    valueTextAlign: TextAlign = TextAlign.End,
    horizontalGap: Int = 16,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(horizontalGap.dp),
        verticalAlignment = verticalAlignment,
    ) {
        Text(
            text = label,
            modifier = labelWeight?.let { Modifier.weight(it) } ?: Modifier,
            color = labelColor,
            style = labelStyle,
        )
        Text(
            text = value,
            modifier = valueWeight?.let { Modifier.weight(it) } ?: Modifier,
            color = valueColor,
            style = valueStyle,
            textAlign = valueTextAlign,
        )
    }
}
