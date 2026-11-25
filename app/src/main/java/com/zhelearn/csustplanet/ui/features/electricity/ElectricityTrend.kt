package com.zhelearn.csustplanet.ui.features.electricity

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import com.zhelearn.csustkit.ElectricityRecord
import com.zhelearn.csustkit.defaultElectricityValueRangeOptions
import com.zhelearn.csustkit.downsample
import com.zhelearn.csustkit.valueRange
import com.zhelearn.csustplanet.data.electricity.Reading
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable internal fun ElectricityTrend(readings: List<Reading>) {
    val points = remember(readings) { downsample(readings.map { ElectricityRecord(Instant.ofEpochMilli(it.time), it.electricity) }, 150) }
    val range = remember(points) { valueRange(points, defaultElectricityValueRangeOptions()) }
    val model = remember(points) { CartesianChartModel(LineCartesianLayerModel.build {
        series(x = points.map { it.date.toEpochMilli().toDouble() / 86400000.0 }, y = points.map { it.electricity })
    }) }
    val axis = remember { CartesianValueFormatter { _, value, _ ->
        DateTimeFormatter.ofPattern("M/d").format(Instant.ofEpochMilli((value * 86400000.0).toLong()).atZone(ZoneId.systemDefault()))
    } }
    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
        Text("近三个月电量趋势", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 16.dp))
        ProvideVicoTheme(rememberM3VicoTheme()) {
            CartesianChartHost(chart = rememberCartesianChart(
                rememberLineCartesianLayer(rangeProvider = remember(range) { CartesianLayerRangeProvider.fixed(minY = range.start, maxY = range.end) }),
                startAxis = VerticalAxis.rememberStart(), bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = axis),
            ), model = model, chartAreaHeight = 220.dp, zoomState = rememberVicoZoomState(zoomEnabled = false), modifier = Modifier.fillMaxWidth())
        }
    } }
}
