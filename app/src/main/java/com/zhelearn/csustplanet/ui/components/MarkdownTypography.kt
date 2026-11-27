package com.zhelearn.csustplanet.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.MarkdownTypography

@Composable
internal fun appMarkdownTypography(): MarkdownTypography {
    val typography = MaterialTheme.typography
    return markdownTypography(
        h1 = typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        h2 = typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
        h3 = typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        h4 = typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        h5 = typography.titleMedium.copy(fontWeight = FontWeight.Medium),
        h6 = typography.titleMedium.copy(fontWeight = FontWeight.Normal),
    )
}
