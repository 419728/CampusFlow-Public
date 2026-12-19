package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.data.repository.ScoreRepository
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.ScheduleSubTab

class TodayTimetableWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateWidgets(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_TIMETABLE || intent.action == ACTION_AUTO_TIME_UPDATE) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, TodayTimetableWidgetProvider::class.java)
            )
            if (ids.isNotEmpty()) {
                updateWidgets(context, manager, ids)
            }
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelBoundaryRefreshAlarm(context)
    }

    companion object {
        const val ACTION_REFRESH_TIMETABLE = "com.example.widget.ACTION_REFRESH_TIMETABLE"
        const val ACTION_AUTO_TIME_UPDATE = "com.example.widget.ACTION_AUTO_TIME_UPDATE"

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val repository = ScoreRepository(context)
            val model = CampusWidgetUpdater.buildTimetableWidgetModel(repository)

            for (appWidgetId in appWidgetIds) {
                val options = try {
                    appWidgetManager.getAppWidgetOptions(appWidgetId)
                } catch (_: Exception) {
                    null
                }
                val minHeightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
                val ultraCompact = CampusWidgetUpdater.isUltraCompactHeight(minHeightDp)

                val views = RemoteViews(context.packageName, R.layout.widget_today_timetable)
                views.setTextViewText(R.id.widget_timetable_subtitle, model.subtitle)
                views.setViewVisibility(
                    R.id.widget_timetable_subtitle,
                    if (ultraCompact) View.GONE else View.VISIBLE
                )

                val openTimetablePending = CampusWidgetUpdater.createOpenAppPendingIntent(
                    context = context,
                    requestCode = 1001,
                    tab = AppTab.SCHEDULE,
                    scheduleSubTab = ScheduleSubTab.TIMETABLE
                )
                views.setOnClickPendingIntent(R.id.widget_timetable_root, openTimetablePending)

                val refreshIntent = Intent(context, TodayTimetableWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH_TIMETABLE
                }
                val refreshPending = PendingIntent.getBroadcast(
                    context,
                    1002,
                    refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_timetable_refresh, refreshPending)

                when (model.phase) {
                    TimetableWidgetPhase.HOLIDAY,
                    TimetableWidgetPhase.NO_DATA,
                    TimetableWidgetPhase.NO_CLASSES_TODAY -> {
                        views.setViewVisibility(R.id.widget_timetable_empty, View.VISIBLE)
                        views.setViewVisibility(R.id.widget_timetable_focus_container, View.GONE)
                        views.setTextViewText(R.id.widget_timetable_empty_title, model.currentTitle)
                        views.setTextViewText(R.id.widget_timetable_empty_desc, model.currentDetail)
                        views.setViewVisibility(
                            R.id.widget_timetable_empty_desc,
                            if (ultraCompact) View.GONE else View.VISIBLE
                        )
                    }

                    else -> {
                        views.setViewVisibility(R.id.widget_timetable_empty, View.GONE)
                        views.setViewVisibility(R.id.widget_timetable_focus_container, View.VISIBLE)

                        // Card 1: Current status / lesson
                        views.setTextViewText(R.id.widget_current_badge, model.currentStatusBadge)
                        views.setTextViewText(R.id.widget_current_period, model.currentPeriodLabel)
                        views.setTextViewText(R.id.widget_current_subject, model.currentTitle)
                        views.setTextViewText(R.id.widget_current_detail, model.currentDetail)
                        views.setViewVisibility(
                            R.id.widget_current_detail,
                            if (ultraCompact) View.GONE else View.VISIBLE
                        )

                        // Card 2: Next lesson (or end-of-day summary)
                        val next = model.nextLesson
                        if (next != null) {
                            views.setViewVisibility(R.id.widget_next_card, View.VISIBLE)
                            views.setTextViewText(R.id.widget_next_badge, "下一節")
                            views.setTextViewText(
                                R.id.widget_next_period,
                                "${next.periodLabel} · ${next.timeRange}"
                            )
                            views.setTextViewText(R.id.widget_next_subject, next.lesson.subjectName)
                            views.setTextViewText(R.id.widget_next_detail, model.nextDetail)
                        } else {
                            views.setViewVisibility(R.id.widget_next_card, View.VISIBLE)
                            views.setTextViewText(R.id.widget_next_badge, "今日完結")
                            views.setTextViewText(R.id.widget_next_period, "無後續排課")
                            views.setTextViewText(R.id.widget_next_subject, "今日已無下一節課")
                            views.setTextViewText(R.id.widget_next_detail, model.nextDetail)
                        }
                        views.setViewVisibility(
                            R.id.widget_next_detail,
                            if (ultraCompact) View.GONE else View.VISIBLE
                        )
                    }
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }

            if (appWidgetIds.isNotEmpty() && model.nextBoundaryMillis != null) {
                scheduleBoundaryRefreshAlarm(context, model.nextBoundaryMillis + 2_000L)
            }
        }

        private fun scheduleBoundaryRefreshAlarm(context: Context, triggerAtMillis: Long) {
            try {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val intent = Intent(context, TodayTimetableWidgetProvider::class.java).apply {
                    action = ACTION_AUTO_TIME_UPDATE
                }
                val pending = PendingIntent.getBroadcast(
                    context,
                    1003,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.set(AlarmManager.RTC, triggerAtMillis, pending)
            } catch (_: Exception) {
                // Safe no-op on restricted hosts or tests
            }
        }

        private fun cancelBoundaryRefreshAlarm(context: Context) {
            try {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val intent = Intent(context, TodayTimetableWidgetProvider::class.java).apply {
                    action = ACTION_AUTO_TIME_UPDATE
                }
                val pending = PendingIntent.getBroadcast(
                    context,
                    1003,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.cancel(pending)
            } catch (_: Exception) {}
        }
    }
}
