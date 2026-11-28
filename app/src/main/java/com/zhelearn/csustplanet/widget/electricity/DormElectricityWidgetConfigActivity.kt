package com.zhelearn.csustplanet.widget.electricity

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.ListItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.zhelearn.csustplanet.CSUSTPlanetApplication
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.CenteredLoadingIndicator
import com.zhelearn.csustplanet.ui.components.EmptyState
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import com.zhelearn.csustplanet.ui.components.centeredContentWidth
import com.zhelearn.csustplanet.ui.features.electricity.campusName
import com.zhelearn.csustplanet.ui.theme.CSUSTPlanetTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class DormElectricityWidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val resultIntent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(RESULT_CANCELED, resultIntent)

        val manager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, DormElectricityWidgetReceiver::class.java)
        if (manager.getAppWidgetInfo(appWidgetId)?.provider != provider) {
            finish()
            return
        }

        val app = application as CSUSTPlanetApplication
        val widgetManager = GlanceAppWidgetManager(this)
        val glanceId = widgetManager.getGlanceIdBy(appWidgetId)
        val dormsFlow = app.electricityRepository.dao.observeDorms()
            .map { Result.success(it) }.catch { emit(Result.failure(it)) }

        enableEdgeToEdge()
        setContent {
            val dormsResult by dormsFlow.collectAsStateWithLifecycle(initialValue = null)
            val dorms = dormsResult?.getOrNull().orEmpty()
            val savedDormId by produceState<Long?>(null) {
                value = getAppWidgetState(app, DormElectricityWidget.stateDefinition, glanceId)[widgetDormIdKey]
            }
            var chosenDormId by rememberSaveable { mutableLongStateOf(0) }
            val selectedDorm = dorms.firstOrNull { it.id == chosenDormId }
                ?: dorms.firstOrNull { it.id == savedDormId } ?: dorms.firstOrNull()
            var saving by remember { mutableStateOf(false) }
            var saveFailed by remember { mutableStateOf(false) }
            val snackbar = remember { SnackbarHostState() }
            SnackbarMessage(snackbar, R.string.dorm_widget_config_save_error.takeIf { saveFailed }) { saveFailed = false }

            CSUSTPlanetTheme(isSystemInDarkTheme()) {
                Scaffold(
                    topBar = { PageTopAppBar(stringResource(R.string.dorm_widget_config_title), ::finish) },
                    snackbarHost = { SnackbarHost(snackbar) },
                    bottomBar = {
                        if (selectedDorm != null) {
                            Box(
                                Modifier.centeredContentWidth().navigationBarsPadding().padding(16.dp),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Button(enabled = !saving, onClick = {
                                    saving = true
                                    lifecycleScope.launch {
                                        try {
                                            updateAppWidgetState(app, glanceId) { prefs ->
                                                prefs[widgetDormIdKey] = selectedDorm.id
                                                prefs[widgetRevisionKey] = (prefs[widgetRevisionKey] ?: 0) + 1
                                            }
                                            DormElectricityWidget.update(app, glanceId)
                                            setResult(RESULT_OK, resultIntent)
                                            finish()
                                        } catch (error: CancellationException) {
                                            throw error
                                        } catch (_: Exception) {
                                            saveFailed = true
                                        } finally {
                                            saving = false
                                        }
                                    }
                                }) { Text(stringResource(R.string.dorm_widget_config_save)) }
                            }
                        }
                    },
                ) { padding ->
                    val content = Modifier.fillMaxSize().padding(padding).centeredContentWidth()
                    when {
                        dormsResult == null -> CenteredLoadingIndicator(content)
                        dormsResult?.isFailure == true -> EmptyState(R.string.overview_dorm_read_error, content)
                        dorms.isEmpty() -> EmptyState(R.string.electricity_dorm_empty_title, content)
                        else -> LazyColumn(content.selectableGroup(), contentPadding = PaddingValues(vertical = 8.dp)) {
                            items(dorms, key = { it.id }) { dorm ->
                                val selected = dorm.id == selectedDorm?.id
                                ListItem(
                                    supportingContent = { Text("${campusName(dorm.campus)} ${dorm.building}") },
                                    leadingContent = { RadioButton(selected, onClick = null, enabled = !saving) },
                                    modifier = Modifier.selectable(selected, enabled = !saving, role = Role.RadioButton) {
                                        chosenDormId = dorm.id
                                    },
                                ) { Text(dorm.room) }
                            }
                        }
                    }
                }
            }
        }
    }
}
