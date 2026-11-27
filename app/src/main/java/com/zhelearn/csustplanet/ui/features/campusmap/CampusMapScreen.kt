package com.zhelearn.csustplanet.ui.features.campusmap

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.EmptyState
import com.zhelearn.csustplanet.ui.components.PageTopAppBar

@Composable
internal fun CampusMapScreen(onBack: () -> Unit) {
    Scaffold(topBar = { PageTopAppBar(stringResource(R.string.feature_campus_map), onBack) }) { padding ->
        EmptyState(R.string.feature_campus_map_unavailable, Modifier.fillMaxSize().padding(padding))
    }
}
