package com.zhelearn.csustplanet.ui.features.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.*
import com.zhelearn.csustplanet.ui.components.*
import java.time.LocalDate
import java.time.ZoneId
import com.zhelearn.csustkit.isToday
import com.zhelearn.csustkit.SectionTime

internal typealias Occurrence = ScheduledOccurrence
private val weekdays = listOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")
private fun schoolToday() = LocalDate.now(ZoneId.of("Asia/Shanghai"))
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CourseScheduleScreen(state: ScheduleState, onBack: () -> Unit, onRefresh: () -> Unit,
    onOpenSemesters: () -> Unit, onLoadSemesters: () -> Unit, onChooseSemester: (String?) -> Unit, onApplySemester: () -> Unit,
    onWeek: (Int) -> Unit, onErrorShown: () -> Unit, onOpenSettings: () -> Unit) {
    var semesterSheet by remember(state.customScheduleId) { mutableStateOf(false) }
    var weekMenu by remember(state.customScheduleId) { mutableStateOf(false) }
    var selected by remember(state.customScheduleId) { mutableStateOf<Occurrence?>(null) }
    val snack = remember { SnackbarHostState() }
    SnackbarMessage(snack, state.error, onErrorShown)
    Scaffold(topBar = {
        val subtitle = if (state.isCustom) state.scheduleName else state.selectedSemester?.let {
            stringResource(R.string.course_schedule_semester_title, it)
        } ?: stringResource(R.string.overview_default_semester)
        PageTopAppBar(stringResource(R.string.feature_timetable), onBack, subtitle) {
            if (state.ready && !state.isCustom) {
                IconButton(onClick = onRefresh, enabled = !state.loading) {
                    if (state.loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Outlined.Refresh, stringResource(R.string.course_schedule_refresh))
                }
                IconButton(onClick = { semesterSheet = true; onOpenSemesters() }, enabled = !state.loading) {
                    Icon(Icons.Outlined.Tune, stringResource(R.string.course_schedule_choose_semester))
                }
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Outlined.Settings, stringResource(R.string.custom_schedule_settings))
            }
        }
    }, snackbarHost = { if (!semesterSheet) SnackbarHost(snack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("今日 ${schoolToday()}", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.weight(1f))
                Box {
                    TextButton(onClick = { weekMenu = true }) {
                        Text("第 ${state.week} 周")
                        Icon(if (weekMenu) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
                    }
                    DropdownMenu(expanded = weekMenu, onDismissRequest = { weekMenu = false }, modifier = Modifier.heightIn(max = 360.dp)) {
                        (1..state.weekCount).forEach { week -> DropdownMenuItem(text = { Text("第 ${week} 周") }, onClick = { onWeek(week); weekMenu = false }) }
                    }
                }
                TextButton(onClick = { state.currentWeek?.let(onWeek) }, enabled = state.currentWeek != null && state.currentWeek != state.week) { Text("本周") }
                CourseScheduleRemarks(state.schedule?.remarks.orEmpty())
            }
            when {
                state.schedule == null && (!state.ready || state.loading) -> CenteredLoadingIndicator(Modifier.weight(1f).fillMaxWidth())
                state.schedule == null -> EmptyState(R.string.course_schedule_empty, Modifier.fillMaxSize())
                else -> {
                    val schedule = state.schedule
                    key(state.customScheduleId, schedule.startDate, state.weekCount) {
                        val pager = rememberPagerState(initialPage = state.week - 1, pageCount = { state.weekCount })
                        LaunchedEffect(state.week) {
                            if (pager.currentPage != state.week - 1) pager.animateScrollToPage(state.week - 1)
                        }
                        LaunchedEffect(pager.settledPage) {
                            if (pager.settledPage + 1 != state.week) onWeek(pager.settledPage + 1)
                        }
                        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
                            ScheduleTable(schedule, state.calculations!!, state.sectionTimes, page + 1, onSelect = { selected = it })
                        }
                    }
                }
            }
        }
    }
    if (semesterSheet) {
        CourseScheduleSemesterSheet(state, snack, { semesterSheet = false }, onLoadSemesters, onChooseSemester) {
            semesterSheet = false
            onApplySemester()
        }
    }
    selected?.let { occurrence ->
        CourseScheduleDetailSheet(occurrence, onDismiss = { selected = null })
    }
}

@Composable
private fun ScheduleTable(schedule: CourseScheduleData, calculations: ScheduleCalculations, sectionTimes: List<SectionTime>, week: Int, onSelect: (Occurrence) -> Unit) {
    val dates = calculations.datesByWeek[week - 1]
    val occurrences = calculations.coursesByWeek[week].orEmpty().filter {
        it.session.start >= 1 && it.session.end >= it.session.start && it.session.end <= sectionTimes.size
    }
    val courseColors = remember(schedule.courses) {
        courseColors(schedule.courses)
    }
    val rowHeight = 60.dp
    Column(Modifier.fillMaxSize().padding(horizontal = 5.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(34.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${dates.first().monthValue}", style = MaterialTheme.typography.titleSmall)
                Text("月", style = MaterialTheme.typography.labelSmall)
            }
            (0..6).forEach { index ->
                val date = dates[index]
                val isToday = isToday(date.atStartOfDay(schoolZone).toInstant())
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(weekdays[index], style = MaterialTheme.typography.labelSmall,
                        color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Box(Modifier.size(26.dp).background(if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                        Text("${date.dayOfMonth}", style = MaterialTheme.typography.labelLarge,
                            color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
            Column(Modifier.width(34.dp)) {
                sectionTimes.forEachIndexed { index, times ->
                    Column(Modifier.height(rowHeight).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text("${index + 1}", style = MaterialTheme.typography.labelMedium)
                        Text(times.start, fontSize = 8.sp, lineHeight = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(times.end, fontSize = 8.sp, lineHeight = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            (0..6).forEach { day ->
                Box(Modifier.weight(1f).height(rowHeight * sectionTimes.size)) {
                    sectionTimes.indices.forEach { row ->
                        Box(Modifier.offset(y = rowHeight * row).fillMaxWidth().height(rowHeight).padding(1.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.extraSmall))
                    }
                    val groups = mutableListOf<MutableList<Occurrence>>()
                    occurrences.filter { it.session.day % 7 == day }
                        .sortedWith(compareBy({ it.session.start }, { it.session.end }, { it.course.name }))
                        .forEach { occurrence ->
                            val group = groups.lastOrNull()
                            if (group != null && occurrence.session.start <= group.maxOf { it.session.end }) group.add(occurrence)
                            else groups.add(mutableListOf(occurrence))
                        }
                    groups.forEach { group ->
                        val first = group.first()
                        val end = group.maxOf { it.session.end }
                        val modifier = Modifier.offset(y = rowHeight * (first.session.start - 1)).fillMaxWidth()
                            .height(rowHeight * (end - first.session.start + 1)).padding(1.dp)
                        if (group.size > 1) {
                            CourseScheduleConflictCard(group, onSelect, modifier)
                        } else {
                            val color = courseColors.getValue(first.course.name)
                            Column(modifier.background(color, MaterialTheme.shapes.small).clickable { onSelect(first) }.padding(3.dp)) {
                                Text(first.course.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 5, overflow = TextOverflow.Ellipsis)
                                first.session.classroom?.takeIf { it.isNotEmpty() }?.let { Text("@$it", color = Color.White, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                                first.course.teacher?.takeIf { it.isNotEmpty() }?.let { Text(it, color = Color.White, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                            }
                        }
                    }
                }
            }
        }
    }
}
