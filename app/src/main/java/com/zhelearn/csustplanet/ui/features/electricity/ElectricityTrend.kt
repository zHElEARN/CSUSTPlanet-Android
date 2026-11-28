package com.zhelearn.csustplanet.ui.features.electricity

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import com.zhelearn.csustkit.ElectricityRecord
import com.zhelearn.csustkit.defaultElectricityValueRangeOptions
import com.zhelearn.csustkit.downsample
import com.zhelearn.csustkit.valueRange
import com.zhelearn.csustplanet.data.electricity.Reading
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun ElectricityTrend(readings: List<Reading>) {
    val points = remember(readings) {
        downsample(readings.map { ElectricityRecord(Instant.ofEpochMilli(it.time), it.electricity) }, 150)
    }
    val range = remember(points) { valueRange(points, defaultElectricityValueRangeOptions()) }
    val firstTime = points.first().date.toEpochMilli()
    val elapsedTimes = remember(points) { points.map { it.date.toEpochMilli() - firstTime } }
    val timeSpan = elapsedTimes.last()
    val singleTime = timeSpan == 0L
    val model = remember(points, elapsedTimes) {
        CartesianChartModel(LineCartesianLayerModel.build { series(x = elapsedTimes, y = points.map { it.electricity }) })
    }
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
    val axis = remember(firstTime, timeSpan, locale) {
        val pattern = when {
            singleTime -> "M/d HH:mm"
            timeSpan < 3_000L -> "M/d HH:mm:ss.SSS"
            timeSpan < 180_000L -> "M/d HH:mm:ss"
            timeSpan < 4 * 86_400_000L -> "M/d HH:mm"
            else -> "M/d"
        }
        val formatter = DateTimeFormatter.ofPattern(pattern, locale)
        CartesianValueFormatter { _, value, _ ->
            val offset = value.coerceIn(0.0, timeSpan.toDouble()).toLong()
            formatter.format(Instant.ofEpochMilli(firstTime + offset).atZone(ZoneId.systemDefault()))
        }
    }
    val chartRange = remember(range, singleTime) {
        if (singleTime) CartesianLayerRangeProvider.fixed(minX = -3_600_000.0, maxX = 3_600_000.0, minY = range.start, maxY = range.end)
        else CartesianLayerRangeProvider.fixed(minY = range.start, maxY = range.end)
    }
    val color = MaterialTheme.colorScheme.primary
    val point = if (points.size < 15) LineCartesianLayer.Point(rememberShapeComponent(Fill(color), CircleShape), size = 8.dp) else null
    val line = remember(color, point) {
        LineCartesianLayer.Line(
            fill = LineCartesianLayer.LineFill.single(Fill(color)),
            pointProvider = point?.let { LineCartesianLayer.PointProvider.single(it) },
        )
    }
    val horizontalTicks = remember(singleTime) {
        if (singleTime) {
            // The single timestamp is the middle tick of the padded x-axis range.
            HorizontalAxis.ItemPlacer.aligned(spacing = { 2 }, offset = { 1 })
        } else {
            HorizontalAxis.ItemPlacer.extremes()
        }
    }
    val verticalTicks = remember { VerticalAxis.ItemPlacer.count(count = { 4 }) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("近三个月电量趋势", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 16.dp))
            ProvideVicoTheme(rememberM3VicoTheme()) {
                val layer = rememberLineCartesianLayer(lineProvider = LineCartesianLayer.LineProvider.series(line), rangeProvider = chartRange)
                val xStep = remember(singleTime) {
                    { _: CartesianChartModel, minX: Double, maxX: Double ->
                        (maxX - minX) / if (singleTime) 2.0 else 3.0
                    }
                }
                CartesianChartHost(
                    chart = rememberCartesianChart(
                        layer,
                        startAxis = VerticalAxis.rememberStart(itemPlacer = verticalTicks),
                        bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = axis, itemPlacer = horizontalTicks),
                        getXStep = xStep,
                    ),
                    model = model,
                    chartAreaHeight = 220.dp,
                    scrollState = rememberVicoScrollState(scrollEnabled = false),
                    zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content, minZoom = Zoom.Content),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
