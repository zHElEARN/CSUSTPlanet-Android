package com.zhelearn.csustplanet.ui.features.mooc

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.icu.text.Collator
import android.icu.text.StringSearch
import com.zhelearn.csustplanet.data.mooc.CourseRecord
import com.zhelearn.csustplanet.data.mooc.MoocAssignmentRecord
import com.zhelearn.csustplanet.data.cache.Cached
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

internal data class MoocState<T>(val data: T? = null, val cachedAt: Long? = null, val loading: Boolean = false, val error: String? = null, val searchText: String = "")

internal fun MoocState<List<CourseRecord>>.filteredCourses(): List<CourseRecord> {
    if (searchText.isEmpty()) return data.orEmpty()
    val collator = Collator.getInstance(Locale.getDefault()) as android.icu.text.RuleBasedCollator
    collator.strength = Collator.SECONDARY
    return data.orEmpty().filter { course ->
        listOfNotNull(course.name, course.teacher, course.department).any { value ->
            value.isNotEmpty() && StringSearch(searchText, java.text.StringCharacterIterator(value), collator).first() != StringSearch.DONE
        }
    }
}
internal data class AssignmentPresentation(
    val all: List<MoocAssignmentRecord>,
    val submittable: List<MoocAssignmentRecord>,
)

internal fun assignmentPresentation(assignments: List<MoocAssignmentRecord>, now: Long) =
    AssignmentPresentation(assignments, assignments.filter { it.isSubmittable(now) })

internal class MoocViewModel<T>(private val load: suspend () -> T, cached: Flow<Cached<T>?>? = null) : ViewModel() {
    private val mutable = MutableStateFlow(MoocState<T>())
    val state = mutable.asStateFlow()
    private val usesCache = cached != null
    private val cacheReady = CompletableDeferred<Unit>()
    init {
        if (cached == null) cacheReady.complete(Unit)
        else viewModelScope.launch {
            try {
                cached.collect { value ->
                    mutable.update { it.copy(data = value?.value, cachedAt = value?.cachedAt) }
                    cacheReady.complete(Unit)
                }
            } finally { cacheReady.complete(Unit) }
        }
    }
    init { refresh() }
    fun refresh() {
        if (mutable.value.loading) return
        mutable.update { it.copy(loading = true) }
        viewModelScope.launch {
            try {
                cacheReady.await()
                val data = load()
                if (!usesCache) mutable.update { it.copy(data = data) }
            }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.update { it.copy(error = e.localizedMessage ?: e.toString()) } }
            finally { mutable.update { it.copy(loading = false) } }
        }
    }
    fun setSearchText(text: String) = mutable.update { it.copy(searchText = text) }
    fun clearError() = mutable.update { it.copy(error = null) }
}
