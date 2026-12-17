package com.zhelearn.csustplanet.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.data.contributors.Contributor
import com.zhelearn.csustplanet.data.contributors.ContributorsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class ContributorsViewModel(repository: ContributorsRepository) : ViewModel() {
    private val mutableContributors = MutableStateFlow<List<Contributor>>(emptyList())
    val contributors = mutableContributors.asStateFlow()

    init {
        viewModelScope.launch {
            mutableContributors.value = repository.load()
        }
    }
}
