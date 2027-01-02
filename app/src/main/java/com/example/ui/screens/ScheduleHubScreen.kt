package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.LessonItem
import com.example.ui.components.LiquidGlassSegmentedTabs
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.ScheduleSubTab

@Composable
fun ScheduleHubScreen(
    uiState: MainUiState,
    onSelectSubTab: (ScheduleSubTab) -> Unit,
    onSyncTimetable: () -> Unit,
    onSyncTimetableWithDate: (String) -> Unit = { onSyncTimetable() },
    onEditLesson: (LessonItem) -> Unit,
    onRestoreOriginalTimetable: () -> Unit,
    onDismissTimetableMessage: () -> Unit,
    onSyncICal: (String) -> Unit,
    onSaveAndSyncICalSubscription: (String?, String, String, Long, Boolean) -> Unit = { _, _, url, _, _ -> onSyncICal(url) },
    onSyncAllICalSubscriptions: () -> Unit = {},
    onSyncSingleICalSubscription: (String) -> Unit = {},
    onToggleICalSubscription: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteICalSubscription: (String) -> Unit = {},
    onClearICal: () -> Unit,
    onToggleCalendarAutoSync: (Boolean) -> Unit = {},
    onSetCalendarAutoSyncFrequencyHours: (Int) -> Unit = {},
    onDismissCalendarMessage: () -> Unit,
    onSelectCalendarDate: (String) -> Unit,
    onChangeCalendarMonth: (Int) -> Unit
) {
    val subTabs = listOf(ScheduleSubTab.TIMETABLE, ScheduleSubTab.CALENDAR)
    val labels = listOf("我的課表", "學校行事曆")
    val selectedIndex = subTabs.indexOf(uiState.scheduleSubTab).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            LiquidGlassSegmentedTabs(
                tabs = labels,
                selectedIndex = selectedIndex,
                onSelect = { idx -> onSelectSubTab(subTabs[idx]) }
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (uiState.scheduleSubTab) {
                ScheduleSubTab.TIMETABLE -> {
                    TimetableScreen(
                        uiState = uiState,
                        onSyncFromSchool = onSyncTimetable,
                        onSyncWithDate = onSyncTimetableWithDate,
                        onEditLesson = onEditLesson,
                        onRestoreOriginal = onRestoreOriginalTimetable,
                        onDismissMessage = onDismissTimetableMessage
                    )
                }
                ScheduleSubTab.CALENDAR -> {
                    CalendarScreen(
                        uiState = uiState,
                        onSyncICal = onSyncICal,
                        onSaveAndSyncSubscription = onSaveAndSyncICalSubscription,
                        onSyncAllSubscriptions = onSyncAllICalSubscriptions,
                        onSyncSingleSubscription = onSyncSingleICalSubscription,
                        onToggleSubscription = onToggleICalSubscription,
                        onDeleteSubscription = onDeleteICalSubscription,
                        onClearICal = onClearICal,
                        onToggleAutoSync = onToggleCalendarAutoSync,
                        onSetAutoSyncFrequencyHours = onSetCalendarAutoSyncFrequencyHours,
                        onDismissMessage = onDismissCalendarMessage,
                        onSelectDate = onSelectCalendarDate,
                        onChangeMonth = onChangeCalendarMonth
                    )
                }
            }
        }
    }
}
