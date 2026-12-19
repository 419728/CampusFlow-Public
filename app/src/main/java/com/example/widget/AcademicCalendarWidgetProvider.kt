package com.example.widget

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
import com.example.ui.viewmodel.AcademicsSubTab
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.ScheduleSubTab

class AcademicCalendarWidgetProvider : AppWidgetProvider() {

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
        if (intent.action == ACTION_REFRESH_ACADEMIC_CALENDAR) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, AcademicCalendarWidgetProvider::class.java)
            )
            if (ids.isNotEmpty()) {
                updateWidgets(context, manager, ids)
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_ACADEMIC_CALENDAR = "com.example.widget.ACTION_REFRESH_ACADEMIC_CALENDAR"

        private val CAL_ROW_IDS = intArrayOf(
            R.id.cal_row_1,
            R.id.cal_row_2,
            R.id.cal_row_3
        )
        private val CAL_DATE_IDS = intArrayOf(
            R.id.cal_date_1,
            R.id.cal_date_2,
            R.id.cal_date_3
        )
        private val CAL_TITLE_IDS = intArrayOf(
            R.id.cal_title_1,
            R.id.cal_title_2,
            R.id.cal_title_3
        )
        private val CAL_TAG_IDS = intArrayOf(
            R.id.cal_tag_1,
            R.id.cal_tag_2,
            R.id.cal_tag_3
        )

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val repository = ScoreRepository(context)
            val model = CampusWidgetUpdater.buildAcademicCalendarWidgetModel(repository)

            for (appWidgetId in appWidgetIds) {
                val options = try {
                    appWidgetManager.getAppWidgetOptions(appWidgetId)
                } catch (_: Exception) {
                    null
                }
                val minHeightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
                val calLimit = CampusWidgetUpdater.computeVisibleCalendarLimit(minHeightDp)

                val views = RemoteViews(context.packageName, R.layout.widget_academic_calendar)
                views.setTextViewText(R.id.widget_exam_name, model.examTitle)
                views.setTextViewText(R.id.widget_exam_average, model.formattedAverage)
                views.setTextViewText(R.id.widget_exam_rank, model.rankText)

                // Deep-link: Score card opens Academics -> Exams; Calendar section opens Schedule -> Calendar
                val openAcademicsPending = CampusWidgetUpdater.createOpenAppPendingIntent(
                    context = context,
                    requestCode = 3001,
                    tab = AppTab.ACADEMICS,
                    academicsSubTab = AcademicsSubTab.EXAMS
                )
                val openCalendarPending = CampusWidgetUpdater.createOpenAppPendingIntent(
                    context = context,
                    requestCode = 3002,
                    tab = AppTab.SCHEDULE,
                    scheduleSubTab = ScheduleSubTab.CALENDAR
                )
                views.setOnClickPendingIntent(R.id.widget_academic_root, openAcademicsPending)
                views.setOnClickPendingIntent(R.id.widget_score_card, openAcademicsPending)
                views.setOnClickPendingIntent(R.id.widget_calendar_section, openCalendarPending)

                val refreshIntent = Intent(context, AcademicCalendarWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH_ACADEMIC_CALENDAR
                }
                val refreshPending = PendingIntent.getBroadcast(
                    context,
                    3003,
                    refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_academic_refresh, refreshPending)

                if (calLimit == 0) {
                    views.setViewVisibility(R.id.widget_calendar_section, View.GONE)
                } else {
                    views.setViewVisibility(R.id.widget_calendar_section, View.VISIBLE)
                    views.setViewVisibility(
                        R.id.widget_calendar_section_header,
                        if (minHeightDp == 0 || minHeightDp < 135) View.GONE else View.VISIBLE
                    )

                    if (model.upcomingItems.isEmpty()) {
                        views.setViewVisibility(R.id.widget_calendar_empty, View.VISIBLE)
                        for (i in 0 until 3) {
                            views.setViewVisibility(CAL_ROW_IDS[i], View.GONE)
                        }
                    } else {
                        views.setViewVisibility(R.id.widget_calendar_empty, View.GONE)
                        for (i in 0 until 3) {
                            val ev = if (i < calLimit) model.upcomingItems.getOrNull(i) else null
                            if (ev != null) {
                                views.setViewVisibility(CAL_ROW_IDS[i], View.VISIBLE)
                                views.setTextViewText(CAL_DATE_IDS[i], ev.dateLabel)
                                views.setTextViewText(CAL_TITLE_IDS[i], ev.title)
                                views.setTextViewText(CAL_TAG_IDS[i], ev.tag)
                                views.setInt(
                                    CAL_DATE_IDS[i],
                                    "setBackgroundResource",
                                    if (ev.isHoliday) R.drawable.widget_accent_pill_bg else R.drawable.widget_pill_bg
                                )
                            } else {
                                views.setViewVisibility(CAL_ROW_IDS[i], View.GONE)
                            }
                        }
                    }
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
