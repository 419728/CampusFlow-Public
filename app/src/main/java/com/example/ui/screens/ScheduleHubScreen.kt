package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.LessonItem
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
    Column(modifier = Modifier.fillMaxSize()) {
        // Unigent-style segmented pill switcher
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                SegmentedButton(
                    selected = uiState.scheduleSubTab == ScheduleSubTab.TIMETABLE,
                    onClick = { onSelectSubTab(ScheduleSubTab.TIMETABLE) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2, baseShape = RoundedCornerShape(14.dp)),
                    icon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("schedule_subtab_timetable")
                ) {
                    Text("我的課表", fontWeight = FontWeight.SemiBold)
                }

                SegmentedButton(
                    selected = uiState.scheduleSubTab == ScheduleSubTab.CALENDAR,
                    onClick = { onSelectSubTab(ScheduleSubTab.CALENDAR) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2, baseShape = RoundedCornerShape(14.dp)),
                    icon = { Icon(Icons.Outlined.EventNote, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("schedule_subtab_calendar")
                ) {
                    Text("學校行事曆", fontWeight = FontWeight.SemiBold)
                }
            }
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
