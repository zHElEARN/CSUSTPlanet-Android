package com.zhelearn.csustplanet.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Centers the page body. Apply this before padding that counts toward the width limit. */
internal fun Modifier.centeredContentWidth(): Modifier =
    fillMaxWidth()
        .wrapContentWidth()
        .widthIn(max = 700.dp)
        .fillMaxWidth()
