package com.zhelearn.csustplanet.ui.features.grades

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.ColumnCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayerPadding
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import com.zhelearn.csustplanet.R
import kotlin.math.abs

internal data class GradeChartPoint(
    val label: String,
    val value: Double,
    val displayValue: String,
    val color: Color,
)

internal data class GradeChartTick(val value: Double, val label: String)

@Composable
internal fun GradeTrendChart(points: List<GradeChartPoint>, ticks: List<GradeChartTick>) {
    val model = remember(points) {
        CartesianChartModel(LineCartesianLayerModel.build { series(y = points.map { it.value }) })
    }
    val pointStyles = points.map {
        LineCartesianLayer.Point(rememberShapeComponent(Fill(it.color), CircleShape), size = 7.dp)
    }
    val pointProvider = remember(pointStyles) {
        object : LineCartesianLayer.PointProvider {
            override fun getPoint(entry: LineCartesianLayerModel.Entry, extraStore: ExtraStore) =
                pointStyles[entry.x.toInt()]

            override fun getLargestPoint(extraStore: ExtraStore) = pointStyles.first()
        }
    }
    val lineFill = remember(points) {
        val stops = points.distinctBy { it.value }
        if (stops.size == 1) {
            LineCartesianLayer.LineFill.single(Fill(stops.single().color))
        } else {
            LineCartesianLayer.LineFill.colorScale { stops.forEach { it.color at it.value } }
        }
    }
    val dataLabel = rememberGradeChartLabel()
    val formatter = rememberGradeValueFormatter(points)
    val line = remember(lineFill, pointProvider, dataLabel, formatter) {
        LineCartesianLayer.Line(
            fill = lineFill,
            pointProvider = pointProvider,
            dataLabel = dataLabel,
            dataLabelValueFormatter = formatter,
        )
    }
    GradeChart(points, ticks, model) { range ->
        rememberLineCartesianLayer(
            lineProvider = LineCartesianLayer.LineProvider.series(line),
            pointSpacing = 78.dp,
            rangeProvider = range,
        )
    }
}

@Composable
internal fun GradeDistributionChart(points: List<GradeChartPoint>, ticks: List<GradeChartTick>) {
    val model = remember(points) {
        CartesianChartModel(ColumnCartesianLayerModel.build { series(y = points.map { it.value }) })
    }
    val columnWidth = 20.dp
    val labelStyle = gradeChartLabelStyle()
    val textMeasurer = rememberTextMeasurer()
    val labelWidth = with(LocalDensity.current) {
        points.maxOf { point ->
            textMeasurer.measure(point.label, style = labelStyle, softWrap = false, maxLines = 1).size.width
        }.toDp()
    }
    val columnSpacing = maxOf(18.dp, labelWidth + 4.dp - columnWidth)
    val columns = points.map {
        rememberLineComponent(fill = Fill(it.color), thickness = columnWidth, shape = RoundedCornerShape(4.dp))
    }
    val columnProvider = remember(columns) {
        object : ColumnCartesianLayer.ColumnProvider {
            override fun getColumn(entry: ColumnCartesianLayerModel.Entry, extraStore: ExtraStore) =
                columns[entry.x.toInt()]

            override fun getWidestSeriesColumn(seriesKey: Any, seriesIndex: Int, extraStore: ExtraStore) =
                columns.first()
        }
    }
    val dataLabel = rememberGradeChartLabel()
    val formatter = rememberGradeValueFormatter(points)
    // Vico's automatic edge padding also skips ticks when the labels are wider than the spacing.
    val itemPlacer = remember { HorizontalAxis.ItemPlacer.aligned(addExtremeLabelPadding = false) }
    // The column layer already reserves half a column at each end. Complete the first and last slots.
    val edgePadding = columnSpacing / 2
    GradeChart(
        points = points,
        ticks = ticks,
        model = model,
        bottomItemPlacer = itemPlacer,
        layerPadding = CartesianLayerPadding(scalableStart = edgePadding, scalableEnd = edgePadding),
    ) { range ->
        rememberColumnCartesianLayer(
            columnProvider = columnProvider,
            columnCollectionSpacing = columnSpacing,
            dataLabel = dataLabel,
            dataLabelValueFormatter = formatter,
            rangeProvider = range,
        )
    }
}

@Composable
private fun GradeChart(
    points: List<GradeChartPoint>,
    ticks: List<GradeChartTick>,
    model: CartesianChartModel,
    bottomItemPlacer: HorizontalAxis.ItemPlacer = remember { HorizontalAxis.ItemPlacer.aligned() },
    layerPadding: CartesianLayerPadding = CartesianLayerPadding(),
    layer: @Composable (CartesianLayerRangeProvider) -> CartesianLayer<*>,
) {
    val horizontalLabels = remember(points) {
        CartesianValueFormatter { _, position, _ -> points.getOrNull(position.toInt())?.label.orEmpty() }
    }
    val verticalLabels = remember(ticks) {
        CartesianValueFormatter { _, value, _ ->
            ticks.firstOrNull { abs(it.value - value) < 0.00001 }?.label ?: value.toString()
        }
    }
    val range = remember(ticks) { CartesianLayerRangeProvider.fixed(minY = ticks.first().value, maxY = ticks.last().value) }
    val tickSpacing = ticks[1].value - ticks[0].value
    val tickPlacer = remember(tickSpacing) { VerticalAxis.ItemPlacer.step(step = { tickSpacing }) }
    val accessibilityLabels = points.map { stringResource(R.string.grades_analysis_chart_value, it.label, it.displayValue) }
        .joinToString("；")

    ProvideVicoTheme(rememberM3VicoTheme()) {
        val axisLabel = rememberGradeChartLabel()
        CartesianChartHost(
            chart = rememberCartesianChart(
                layer(range),
                startAxis = VerticalAxis.rememberStart(label = axisLabel, valueFormatter = verticalLabels, itemPlacer = tickPlacer),
                bottomAxis = HorizontalAxis.rememberBottom(
                    label = axisLabel,
                    valueFormatter = horizontalLabels,
                    guideline = null,
                    itemPlacer = bottomItemPlacer,
                ),
                layerPadding = remember(layerPadding) { { layerPadding } },
            ),
            model = model,
            chartAreaHeight = 164.dp,
            zoomState = rememberVicoZoomState(zoomEnabled = false),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = accessibilityLabels },
        )
    }
}

@Composable
private fun gradeChartLabelStyle() = MaterialTheme.typography.labelSmall.copy(
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontFeatureSettings = "tnum",
)

@Composable
private fun rememberGradeChartLabel() = rememberTextComponent(style = gradeChartLabelStyle())

@Composable
private fun rememberGradeValueFormatter(points: List<GradeChartPoint>) = remember(points) {
    CartesianValueFormatter { _, value, _ ->
        points.firstOrNull { abs(it.value - value) < 0.00001 }?.displayValue ?: value.toString()
    }
}
