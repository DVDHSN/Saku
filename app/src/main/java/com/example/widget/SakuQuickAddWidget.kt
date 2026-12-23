package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.SakuDatabase
import com.example.data.local.TransactionType
import com.example.data.local.UserPreferencesRepository
import com.example.domain.DateHelpers
import com.example.domain.FinanceCalculators
import com.example.domain.MoneyFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SakuQuickAddWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgets(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_QUICK_ADD_TYPE = "com.example.extra.QUICK_ADD_TYPE"

        fun refreshAll(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, SakuQuickAddWidget::class.java))
                if (ids.isNotEmpty()) {
                    updateWidgets(context, manager, ids)
                }
            }
        }

        private suspend fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val prefs = UserPreferencesRepository(context).prefsFlow.first()
            val dao = SakuDatabase.getInstance(context).sakuDao()
            val accounts = dao.getAllAccounts()
            val transactions = dao.getAllTransactions()
            val summaries = FinanceCalculators.calculateAccountBalances(
                accounts,
                transactions,
                DateHelpers.currentMonthKey()
            )
            val totalBalanceSen = summaries.sumOf { it.currentBalanceSen }
            val balanceText = if (prefs.vaultLockEnabled) {
                "Locked"
            } else {
                MoneyFormatter.format(totalBalanceSen, prefs.currencyCode)
            }

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_saku_quick_add)
                views.setTextViewText(R.id.widget_balance, balanceText)

                views.setOnClickPendingIntent(
                    R.id.widget_root,
                    createLaunchIntent(context, null, requestCode = 100 + widgetId)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_expense,
                    createLaunchIntent(context, TransactionType.EXPENSE, requestCode = 200 + widgetId)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_income,
                    createLaunchIntent(context, TransactionType.INCOME, requestCode = 300 + widgetId)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_transfer,
                    createLaunchIntent(context, TransactionType.TRANSFER, requestCode = 400 + widgetId)
                )

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }

        private fun createLaunchIntent(
            context: Context,
            txType: String?,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (txType != null) {
                    putExtra(EXTRA_QUICK_ADD_TYPE, txType)
                }
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
