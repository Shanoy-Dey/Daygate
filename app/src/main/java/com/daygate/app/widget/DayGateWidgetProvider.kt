package com.daygate.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.daygate.app.MainActivity
import com.daygate.app.R
import com.daygate.app.data.LocalStore
import com.daygate.app.model.GateBadgeState

class DayGateWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            updateSingleWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, DayGateWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            ids.forEach { id -> updateSingleWidget(context, manager, id) }
        }

        private fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int
        ) {
            val store = LocalStore(context)
            val streaks = store.getStreaks()
            val members = store.getPodMembersWithSelf()

            val selfStatus = when {
                store.isMorningGateClearedToday() -> "Gate Cleared"
                store.isSnoozedNow() -> "Snoozed (${store.getSnoozeRemainingMinutes()}m)"
                else -> "Still Locked"
            }

            val podLine = members.filterNot { it.isCurrentUser }.joinToString(" • ") { m ->
                val shortState = when (m.gateState) {
                    GateBadgeState.CLEARED -> "Cleared"
                    GateBadgeState.SNOOZED -> "Snoozed"
                    GateBadgeState.LOCKED -> "Locked"
                }
                "${m.name} ($shortState)"
            }

            val views = RemoteViews(context.packageName, R.layout.widget_daygate)
            views.setTextViewText(R.id.widget_status_badge, selfStatus)
            views.setTextViewText(
                R.id.widget_streaks,
                "Gate Streak: ${streaks.gateStreak}d  |  Pod Combo: ${streaks.podCombo}d"
            )
            views.setTextViewText(R.id.widget_pod_summary, "Pod: $podLine")

            val openIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openIntent)

            manager.updateAppWidget(widgetId, views)
        }
    }
}
