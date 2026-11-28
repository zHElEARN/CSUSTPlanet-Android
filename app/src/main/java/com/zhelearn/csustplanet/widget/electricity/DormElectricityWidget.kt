package com.zhelearn.csustplanet.widget.electricity

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.zhelearn.csustplanet.CSUSTPlanetApplication
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.electricity.Dorm
import com.zhelearn.csustplanet.ui.features.electricity.campusName
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException

internal val widgetDormIdKey = longPreferencesKey("dorm_id")
internal val widgetRevisionKey = longPreferencesKey("revision")

private val compactSize = DpSize(140.dp, 120.dp)
private val wideSize = DpSize(244.dp, compactSize.height)
private val updatedFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm")
private val widgetBackground = ColorProvider(Color(0xFFEFF5FF), Color(0xFF18263C))
private val refreshBackground = ColorProvider(Color(0xFFD6E6FF), Color(0xFF30496E))
private val widgetAccent = ColorProvider(Color(0xFF21569C), Color(0xFFABCFFF))
private val warningBalance = ColorProvider(Color(0xFF9C4A00), Color(0xFFFFB77C))
private val normalBalance = ColorProvider(Color(0xFF166A49), Color(0xFF89DBAD))

internal object DormElectricityWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Responsive(setOf(compactSize, wideSize))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = getAppWidgetState(context, stateDefinition, id)
        val initialDorm = loadDorm(context, initial[widgetDormIdKey]).getOrNull()
        provideContent {
            val preferences = currentState<Preferences>()
            val dormId = preferences[widgetDormIdKey]
            val revision = preferences[widgetRevisionKey]
            key(dormId) {
                val dorm by produceState(initialDorm.takeIf { dormId == initial[widgetDormIdKey] }, revision) {
                    if (dormId != initial[widgetDormIdKey] || revision != initial[widgetRevisionKey]) {
                        loadDorm(context, dormId).onSuccess { value = it }
                    }
                }
                GlanceTheme {
                    DormElectricityContent(context, dormId, dorm)
                }
            }
        }
    }
}

class DormElectricityWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DormElectricityWidget
}

private suspend fun loadDorm(context: Context, dormId: Long?): Result<Dorm?> {
    if (dormId == null) return Result.success(null)
    val app = context.applicationContext as CSUSTPlanetApplication
    return try {
        Result.success(app.electricityRepository.dao.dorm(dormId))
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.w("DormElectricityWidget", "Could not read electricity data", error)
        Result.failure(error)
    }
}

@Composable
private fun DormElectricityContent(context: Context, dormId: Long?, dorm: Dorm?) {
    val colors = GlanceTheme.colors
    val openApp = actionStartActivity(dormWidgetIntent(context, dorm?.id))
    Column(
        modifier = GlanceModifier.fillMaxSize().background(widgetBackground).appWidgetBackground()
            .cornerRadius(24.dp).padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (dorm == null) {
            val message = if (dormId == null) R.string.dorm_widget_no_dorm_selected else R.string.dorm_widget_empty
            Box(GlanceModifier.fillMaxSize().clickable(openApp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(context.getString(message), style = TextStyle(color = colors.onSurface, fontWeight = FontWeight.Bold))
                    if (dormId == null) {
                        Spacer(GlanceModifier.height(4.dp))
                        Text(context.getString(R.string.dorm_widget_choose_dorm_hint),
                            style = TextStyle(color = colors.onSurfaceVariant, fontSize = 11.sp, textAlign = TextAlign.Center))
                    }
                }
            }
        } else {
            val wide = LocalSize.current.width >= wideSize.width
            DormWidgetHeader(context, dorm, wide, openApp)
            Box(GlanceModifier.fillMaxWidth().defaultWeight().clickable(openApp), contentAlignment = Alignment.Center) {
                DormWidgetBalance(context, dorm.electricity, if (wide) 28.sp else 24.sp)
            }
            dorm.updatedAt?.let { DormWidgetUpdatedAt(context, it, openApp) }
        }
    }
}

@Composable
private fun DormWidgetHeader(context: Context, dorm: Dorm, wide: Boolean, openApp: Action) {
    val colors = GlanceTheme.colors
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(
            modifier = GlanceModifier.defaultWeight().height(40.dp).clickable(openApp).padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val location = if (wide) "${campusName(dorm.campus)} ${dorm.building}" else dorm.building
            Text(dorm.room, style = TextStyle(color = widgetAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            Text(location, style = TextStyle(color = colors.onSurfaceVariant, fontSize = 11.sp), maxLines = 1)
        }
        Box(
            modifier = GlanceModifier.size(36.dp).background(refreshBackground).cornerRadius(12.dp)
                .clickable(actionRunCallback<RefreshDormElectricityAction>()),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.dorm_electricity_widget_refresh),
                contentDescription = context.getString(R.string.overview_dorm_refresh),
                modifier = GlanceModifier.size(18.dp),
                colorFilter = ColorFilter.tint(widgetAccent),
            )
        }
    }
}

@Composable
private fun DormWidgetBalance(context: Context, electricity: Double?, amountSize: TextUnit) {
    val colors = GlanceTheme.colors
    if (electricity == null) {
        Text(context.getString(R.string.dorm_widget_empty), style = TextStyle(color = colors.onSurfaceVariant, fontSize = 12.sp))
        return
    }
    val amountColor = when {
        electricity < 10 -> colors.error
        electricity < 30 -> warningBalance
        else -> normalBalance
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(context.getString(R.string.dorm_widget_balance),
            style = TextStyle(color = colors.onSurfaceVariant, fontSize = 11.sp), maxLines = 1)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(context.getString(R.string.grades_statistics_decimal_value, electricity),
                style = TextStyle(color = amountColor, fontSize = amountSize, fontWeight = FontWeight.Bold), maxLines = 1)
            Text(context.getString(R.string.dorm_widget_unit), GlanceModifier.padding(start = 4.dp, bottom = 3.dp),
                style = TextStyle(color = colors.onSurfaceVariant, fontSize = 12.sp), maxLines = 1)
        }
    }
}

@Composable
private fun DormWidgetUpdatedAt(context: Context, updatedAt: Long, openApp: Action) {
    val updated = updatedFormat.format(Instant.ofEpochMilli(updatedAt).atZone(ZoneId.systemDefault()))
    Text(
        context.getString(R.string.dorm_widget_updated, updated),
        GlanceModifier.fillMaxWidth().clickable(openApp),
        maxLines = 1,
        style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 10.sp, textAlign = TextAlign.Center),
    )
}
