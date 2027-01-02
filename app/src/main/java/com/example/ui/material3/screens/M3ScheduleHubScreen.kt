package com.example.ui.material3.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.LessonItem
import com.example.ui.material3.components.M3SegmentedTabBar
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.ScheduleSubTab

/**
 * Brand-new standalone Google Material 3 Schedule Hub using M3 SingleChoiceSegmentedButtonRow.
 */
@Composable
fun M3ScheduleHubScreen(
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            M3SegmentedTabBar(
                tabs = labels,
                selectedIndex = selectedIndex,
                onSelect = { idx -> onSelectSubTab(subTabs[idx]) }
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (uiState.scheduleSubTab) {
                ScheduleSubTab.TIMETABLE -> {
                    M3TimetableScreen(
                        uiState = uiState,
                        onSyncFromSchool = onSyncTimetable,
                        onSyncWithDate = onSyncTimetableWithDate,
                        onEditLesson = onEditLesson,
                        onRestoreOriginal = onRestoreOriginalTimetable,
                        onDismissMessage = onDismissTimetableMessage
                    )
                }
                ScheduleSubTab.CALENDAR -> {
                    M3CalendarScreen(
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
