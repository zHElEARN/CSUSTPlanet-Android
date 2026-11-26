package com.zhelearn.csustplanet.ui.features.overview

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.CampusCardException
import com.zhelearn.csustkit.ElectricityRecord
import com.zhelearn.csustkit.SsoException
import com.zhelearn.csustkit.defaultElectricityValueRangeOptions
import com.zhelearn.csustkit.downsample
import com.zhelearn.csustkit.predictExhaustionDate
import com.zhelearn.csustkit.valueRange
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.electricity.Dorm
import com.zhelearn.csustplanet.data.electricity.ElectricityRepository
import java.time.Instant
import java.time.ZonedDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class DormOverviewState(
    val dorm: Dorm? = null,
    val chartRecords: List<ElectricityRecord> = emptyList(),
    val chartMinimum: Double = 0.0,
    val chartMaximum: Double = 2.0,
    val exhaustionDate: Instant? = null,
    val loading: Boolean = true,
    val querying: Boolean = false,
    @get:StringRes val error: Int? = null,
)

internal class DormOverviewViewModel(private val repository: ElectricityRepository) : ViewModel() {
    private val mutable = MutableStateFlow(DormOverviewState())
    val state = mutable.asStateFlow()

    init {
        val since = ZonedDateTime.now().minusMonths(3).toInstant().toEpochMilli()
        viewModelScope.launch {
            combine(repository.dao.observeDorms(), repository.dao.observeRecent(since)) { dorms, readings ->
                val dorm = dorms.filter { it.favorite }.minByOrNull { it.id } ?: dorms.minByOrNull { it.id }
                val cutoff = ZonedDateTime.now().minusMonths(3).toInstant().toEpochMilli()
                val records = readings.filter { it.dormId == dorm?.id && it.time >= cutoff }
                    .map { ElectricityRecord(Instant.ofEpochMilli(it.time), it.electricity) }
                val sampled = downsample(records, 80)
                val range = valueRange(sampled, defaultElectricityValueRangeOptions())
                DormOverviewState(
                    dorm = dorm,
                    chartRecords = sampled,
                    chartMinimum = range.start,
                    chartMaximum = range.end,
                    exhaustionDate = predictExhaustionDate(records)?.takeIf { it.isAfter(Instant.now()) },
                    loading = false,
                )
            }
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    if (error is CancellationException) throw error
                    mutable.update { it.copy(dorm = null, chartRecords = emptyList(), chartMinimum = 0.0,
                        chartMaximum = 2.0, exhaustionDate = null, loading = false, error = R.string.overview_dorm_read_error) }
                }
                .collect { overview ->
                    mutable.update { it.copy(dorm = overview.dorm, chartRecords = overview.chartRecords,
                        chartMinimum = overview.chartMinimum, chartMaximum = overview.chartMaximum,
                        exhaustionDate = overview.exhaustionDate, loading = false) }
                }
        }
    }

    fun refresh() {
        val dorm = mutable.value.dorm ?: return
        if (mutable.value.querying) return
        mutable.update { it.copy(querying = true, error = null) }
        viewModelScope.launch {
            try {
                repository.query(dorm)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val message = when (error) {
                    is CampusCardException.NotLoggedIn, is SsoException.NotLoggedIn -> R.string.overview_dorm_sign_in_required
                    else -> R.string.overview_dorm_query_error
                }
                mutable.update { it.copy(error = message) }
            } finally {
                mutable.update { it.copy(querying = false) }
            }
        }
    }

    fun clearError() = mutable.update { it.copy(error = null) }
}
