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
import com.example.ui.viewmodel.AppTab
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class TodoListWidgetProvider : AppWidgetProvider() {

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
        when (intent.action) {
            ACTION_TOGGLE_TODO -> {
                val todoId = intent.getStringExtra(EXTRA_TODO_ID).orEmpty()
                if (todoId.isNotBlank()) {
                    ScoreRepository(context).toggleTodoCompleted(todoId)
                    CampusWidgetUpdater.refreshAllWidgets(context)
                }
            }
            ACTION_REFRESH_TODO -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, TodoListWidgetProvider::class.java)
                )
                if (ids.isNotEmpty()) {
                    updateWidgets(context, manager, ids)
                }
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_TODO = "com.example.widget.ACTION_TOGGLE_TODO"
        const val ACTION_REFRESH_TODO = "com.example.widget.ACTION_REFRESH_TODO"
        const val EXTRA_TODO_ID = "extra_todo_id"

        private val ROW_IDS = intArrayOf(
            R.id.todo_row_1,
            R.id.todo_row_2,
            R.id.todo_row_3,
            R.id.todo_row_4,
            R.id.todo_row_5
        )
        private val CHECK_IDS = intArrayOf(
            R.id.todo_check_1,
            R.id.todo_check_2,
            R.id.todo_check_3,
            R.id.todo_check_4,
            R.id.todo_check_5
        )
        private val TITLE_IDS = intArrayOf(
            R.id.todo_title_1,
            R.id.todo_title_2,
            R.id.todo_title_3,
            R.id.todo_title_4,
            R.id.todo_title_5
        )
        private val META_IDS = intArrayOf(
            R.id.todo_meta_1,
            R.id.todo_meta_2,
            R.id.todo_meta_3,
            R.id.todo_meta_4,
            R.id.todo_meta_5
        )

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val repository = ScoreRepository(context)
            val dueFmt = SimpleDateFormat("MM/dd HH:mm", Locale.TAIWAN).apply {
                timeZone = TimeZone.getTimeZone("Asia/Taipei")
            }

            for (appWidgetId in appWidgetIds) {
                val options = try {
                    appWidgetManager.getAppWidgetOptions(appWidgetId)
                } catch (_: Exception) {
                    null
                }
                val minHeightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
                val ultraCompact = CampusWidgetUpdater.isUltraCompactHeight(minHeightDp)
                val maxRows = CampusWidgetUpdater.computeVisibleTodoLimit(minHeightDp)
                val model = CampusWidgetUpdater.buildTodoWidgetModel(repository, maxVisible = maxRows)

                val views = RemoteViews(context.packageName, R.layout.widget_todo_list)
                val badgeText = when {
                    model.overflowCount > 0 && minHeightDp < 145 ->
                        "${model.pendingCount} 項 (+${model.overflowCount})"
                    ultraCompact || minHeightDp in 1..144 ->
                        "${model.pendingCount} 項"
                    else -> "${model.pendingCount} 項未完成"
                }
                views.setTextViewText(R.id.widget_todo_badge, badgeText)

                val openTodayPending = CampusWidgetUpdater.createOpenAppPendingIntent(
                    context = context,
                    requestCode = 2001,
                    tab = AppTab.TODAY
                )
                views.setOnClickPendingIntent(R.id.widget_todo_root, openTodayPending)

                val refreshIntent = Intent(context, TodoListWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH_TODO
                }
                val refreshPending = PendingIntent.getBroadcast(
                    context,
                    2002,
                    refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_todo_refresh, refreshPending)

                if (model.visibleTodos.isEmpty()) {
                    views.setViewVisibility(R.id.widget_todo_empty, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_todo_rows_container, View.GONE)
                    views.setViewVisibility(R.id.widget_todo_more, View.GONE)
                } else {
                    views.setViewVisibility(R.id.widget_todo_empty, View.GONE)
                    views.setViewVisibility(R.id.widget_todo_rows_container, View.VISIBLE)

                    for (i in 0 until 5) {
                        val item = if (i < maxRows) model.visibleTodos.getOrNull(i) else null
                        if (item != null) {
                            views.setViewVisibility(ROW_IDS[i], View.VISIBLE)
                            views.setTextViewText(TITLE_IDS[i], item.title)

                            if (ultraCompact) {
                                views.setViewVisibility(META_IDS[i], View.GONE)
                            } else {
                                views.setViewVisibility(META_IDS[i], View.VISIBLE)
                                val metaParts = mutableListOf<String>()
                                metaParts.add(item.category.label)
                                if (item.subject.isNotBlank()) metaParts.add(item.subject)
                                item.dueTimestamp?.let { ts ->
                                    val prefix = if (ts < System.currentTimeMillis()) "已逾期 " else "截止 "
                                    metaParts.add("$prefix${dueFmt.format(Date(ts))}")
                                }
                                views.setTextViewText(META_IDS[i], metaParts.joinToString(" · "))
                            }

                            val toggleIntent = Intent(context, TodoListWidgetProvider::class.java).apply {
                                action = ACTION_TOGGLE_TODO
                                putExtra(EXTRA_TODO_ID, item.id)
                            }
                            val togglePending = PendingIntent.getBroadcast(
                                context,
                                2100 + i,
                                toggleIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            views.setOnClickPendingIntent(CHECK_IDS[i], togglePending)
                        } else {
                            views.setViewVisibility(ROW_IDS[i], View.GONE)
                        }
                    }

                    if (model.overflowCount > 0 && minHeightDp >= 145) {
                        views.setViewVisibility(R.id.widget_todo_more, View.VISIBLE)
                        views.setTextViewText(
                            R.id.widget_todo_more,
                            "還有 ${model.overflowCount} 項待辦 · 點擊管理全部"
                        )
                    } else {
                        views.setViewVisibility(R.id.widget_todo_more, View.GONE)
                    }
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
