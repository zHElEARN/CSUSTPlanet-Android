package com.zhelearn.csustplanet.ui.features.electricity

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zhelearn.csustkit.Campus
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.electricity.Dorm
import com.zhelearn.csustplanet.data.electricity.Reading
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.CenteredLoadingIndicator
import com.zhelearn.csustplanet.ui.components.EmptyState
import com.zhelearn.csustplanet.ui.components.LabelValueRow
import com.zhelearn.csustplanet.ui.components.LastUpdatedText
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import com.zhelearn.csustplanet.ui.components.centeredContentWidth
import com.zhelearn.csustplanet.ui.components.relativeDateText
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun amount(value: Double) = String.format(Locale.getDefault(), "%.2f", value)
private fun date(time: Long) = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()))
@Composable internal fun powerColor(value: Double): Color = when { value < 10 -> MaterialTheme.colorScheme.error; value < 30 -> Color(0xffbd6500); else -> Color(0xff238044) }
@Composable private fun ErrorHost(state: ElectricityState, model: ElectricityViewModel, host: SnackbarHostState) {
    SnackbarMessage(host, state.error, model::clearError)
}
@Composable private fun predictionText(readings: List<Reading>): String? {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
    return remember(readings, locale) {
        prediction(readings)?.let { target ->
            "预计${relativeDateText(target, Instant.now(), locale)}电量耗尽"
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun DormListScreen(state: ElectricityState, model: ElectricityViewModel, onBack: () -> Unit, onOpen: (Long) -> Unit) {
    var add by remember { mutableStateOf(false) }; var delete by remember { mutableStateOf<Dorm?>(null) }
    val snack = remember { SnackbarHostState() }; ErrorHost(state, model, snack)
    Scaffold(topBar = { PageTopAppBar("宿舍列表", onBack, "共${state.dorms.size}个宿舍") {
        IconButton(onClick = { model.openAdd(); add = true }) { Icon(Icons.Outlined.Add, "添加宿舍") }
    } }, snackbarHost = { if (!add) SnackbarHost(snack) }) { padding ->
        val contentModifier = Modifier.fillMaxSize().padding(padding).centeredContentWidth()
        if (state.loading) CenteredLoadingIndicator(contentModifier)
        else if (state.dorms.isEmpty()) EmptyState(
            title = stringResource(R.string.electricity_dorm_empty_title),
            description = stringResource(R.string.electricity_dorm_empty_description),
            icon = Icons.Outlined.Home,
            modifier = contentModifier,
        ) else LazyColumn(contentModifier, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(state.dorms, key = { it.id }) { dorm -> DormCard(dorm, dorm.id in state.querying, predictionText(readingsFor(dorm.id, state)),
                { onOpen(dorm.id) }, { model.query(dorm) }, { model.toggleFavorite(dorm.id) }, { delete = dorm }) }
        }
    }
    if (add) AddDormSheet(state, model, snack, { add = false })
    delete?.let { dorm -> AlertDialog(onDismissRequest = { delete = null }, title = { Text("删除宿舍") },
        text = { Text("确定要删除 ${dorm.building} ${dorm.room} 吗？") },
        confirmButton = { TextButton(onClick = { model.deleteDorm(dorm.id); delete = null }) { Text("删除") } },
        dismissButton = { TextButton(onClick = { delete = null }) { Text("取消") } }) }
}

@Composable private fun DormCard(dorm: Dorm, querying: Boolean, prediction: String?, onOpen: () -> Unit, onQuery: () -> Unit, onFavorite: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
    Card(modifier = Modifier.fillMaxWidth().combinedClickable(onClick = onOpen, onLongClickLabel = "宿舍操作", onLongClick = { menu = true }),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(16.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(dorm.room, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    if (dorm.favorite) Icon(Icons.Outlined.Star, "已收藏", Modifier.padding(start = 6.dp).size(18.dp), tint = Color(0xffbd8500))
                }
                if (dorm.electricity != null) Row(verticalAlignment = Alignment.Bottom) {
                    Text(amount(dorm.electricity), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = powerColor(dorm.electricity))
                    Text(" kWh", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else Text("暂无数据", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${campusName(dorm.campus)} · ${dorm.building}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(Modifier.fillMaxHeight().widthIn(max = 160.dp), horizontalAlignment = Alignment.End) {
                IconButton(onClick = onQuery, enabled = !querying) { if (querying) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Icon(Icons.Outlined.Refresh, "查询电量") }
                Spacer(Modifier.weight(1f))
                dorm.updatedAt?.let { LastUpdatedText(it) }
                prediction?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End) }
            }
        }
    }
    DropdownMenu(menu, { menu = false }) {
        DropdownMenuItem(text = { Text(if (dorm.favorite) "取消收藏" else "收藏宿舍") }, onClick = { menu = false; onFavorite() })
        DropdownMenuItem(text = { Text("查询电量") }, enabled = !querying, onClick = { menu = false; onQuery() })
        DropdownMenuItem(text = { Text("删除宿舍") }, onClick = { menu = false; onDelete() })
    }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun AddDormSheet(state: ElectricityState, model: ElectricityViewModel, snack: SnackbarHostState, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) { Box {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("添加宿舍", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = onDismiss) { Text("取消") }
                TextButton(onClick = { model.addDorm(); onDismiss() }, enabled = state.room != null) { Text("完成") }
            }
            Text("宿舍信息", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Selector("校区", state.campus.displayName(), Campus.entries.map { it to it.displayName() }, true, model::selectCampus)
            Selector("宿舍楼", state.building?.name ?: "请选择", state.buildings.map { it to it.name }, state.buildings.isNotEmpty(), model::selectBuilding)
            if (state.loadingBuildings) LinearProgressIndicator(Modifier.fillMaxWidth())
            Selector("宿舍", state.room?.name ?: "请选择", state.rooms.map { it to it.name }, state.rooms.isNotEmpty(), model::selectRoom)
            if (state.loadingRooms) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter))
    } }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun <T> Selector(label: String, value: String, options: List<Pair<T, String>>, enabled: Boolean, select: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded, { if (enabled) expanded = it }) {
        OutlinedTextField(value, {}, Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled),
            enabled = enabled, readOnly = true, singleLine = true, label = { Text(label) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) })
        ExposedDropdownMenu(expanded, { expanded = false }) { options.forEach { (item, text) -> DropdownMenuItem(text = { Text(text) }, onClick = { expanded = false; select(item) }) } }
    }
}

@Composable internal fun DormDetailScreen(id: Long, state: ElectricityState, model: ElectricityViewModel, onBack: () -> Unit, onHistory: () -> Unit) {
    val dorm = state.dorms.firstOrNull { it.id == id }; val records = readingsFor(id, state); var clear by remember { mutableStateOf(false) }
    val snack = remember { SnackbarHostState() }; ErrorHost(state, model, snack)
    Scaffold(topBar = { PageTopAppBar("宿舍详情", onBack, dorm?.let { "${it.building} ${it.room}" }) }, snackbarHost = { SnackbarHost(snack) }) { padding ->
        val contentModifier = Modifier.fillMaxSize().padding(padding).centeredContentWidth()
        if (dorm != null) Column(
            modifier = contentModifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth()) { Text("剩余电量", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant); dorm.updatedAt?.let { LastUpdatedText(it) } }
                    Text(dorm.electricity?.let { "${amount(it)} kWh" } ?: "--.--", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
                        color = dorm.electricity?.let { powerColor(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant)
                    predictionText(records)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { model.query(dorm) }, enabled = id !in state.querying, modifier = Modifier.weight(1f)) { Text(if (id in state.querying) "查询中…" else "刷新电量") }
                OutlinedButton(onClick = { model.toggleFavorite(id) }, modifier = Modifier.weight(1f)) { Text(if (dorm.favorite) "已收藏" else "收藏") }
            }
            if (records.isNotEmpty()) ElectricityTrend(records)
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("宿舍信息", style = MaterialTheme.typography.titleMedium)
                InfoRow("宿舍", dorm.room); InfoRow("楼栋", dorm.building); InfoRow("校区", campusName(dorm.campus))
            } }
            OutlinedButton(onClick = onHistory, modifier = Modifier.fillMaxWidth()) { Text("查看近三个月历史记录") }
            if (records.isNotEmpty()) TextButton(onClick = { clear = true }, modifier = Modifier.fillMaxWidth()) { Text("清除所有历史记录", color = MaterialTheme.colorScheme.error) }
        } else if (state.loading) CenteredLoadingIndicator(contentModifier)
        else EmptyState(
            title = stringResource(R.string.electricity_dorm_missing_title),
            description = stringResource(R.string.electricity_dorm_missing_description),
            modifier = contentModifier,
        )
    }
    if (clear) AlertDialog(onDismissRequest = { clear = false }, title = { Text("清除记录") }, text = { Text("此操作将删除该宿舍所有的历史电量记录且无法恢复，确定要继续吗？") },
        confirmButton = { TextButton(onClick = { model.clearHistory(id); clear = false }) { Text("确认清除") } }, dismissButton = { TextButton(onClick = { clear = false }) { Text("取消") } })
}
@Composable private fun InfoRow(label: String, value: String) {
    LabelValueRow(label, value, labelWeight = 1f, valueWeight = null)
}

@Composable internal fun DormHistoryScreen(id: Long, state: ElectricityState, model: ElectricityViewModel, onBack: () -> Unit) {
    val records = readingsFor(id, state).asReversed(); val snack = remember { SnackbarHostState() }; ErrorHost(state, model, snack)
    Scaffold(topBar = { PageTopAppBar("近三个月历史记录", onBack, "共${records.size}条记录") }, snackbarHost = { SnackbarHost(snack) }) { padding ->
        val contentModifier = Modifier.fillMaxSize().padding(padding).centeredContentWidth()
        if (records.isEmpty() && state.loading) CenteredLoadingIndicator(contentModifier)
        else if (records.isEmpty()) EmptyState(
            title = stringResource(R.string.electricity_history_empty_title),
            description = stringResource(R.string.electricity_history_empty_description),
            modifier = contentModifier,
        )
        else LazyColumn(contentModifier, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(records, key = { it.id }) { record -> Card(Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 12.dp)) { Text("${amount(record.electricity)} kWh", style = MaterialTheme.typography.titleMedium, color = powerColor(record.electricity)); Text(date(record.time), style = MaterialTheme.typography.bodySmall) }
                IconButton(onClick = { model.deleteRecord(id, record.id) }) { Icon(Icons.Outlined.Delete, "删除记录") }
            } } }
        }
    }
}
