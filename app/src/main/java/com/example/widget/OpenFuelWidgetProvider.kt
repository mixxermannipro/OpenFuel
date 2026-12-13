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
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.local.UserProfileEntity
import com.example.data.repository.NutritionRepository
import com.example.domain.CalorieCalculator
import com.example.ui.i18n.getLocalizedString
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

class OpenFuelWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        updateWidgets(context, appWidgetManager, appWidgetIds) {
            pendingResult.finish()
        }
    }

    companion object {
        const val EXTRA_OPEN_ADD = "openfuel_open_add_menu"

        fun requestRefresh(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, OpenFuelWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                updateWidgets(context, mgr, ids, onDone = null)
            }
        }

        private fun updateWidgets(
            context: Context,
            mgr: AppWidgetManager,
            ids: IntArray,
            onDone: (() -> Unit)?
        ) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = AppDatabase.getInstance(context)
                    val settings = SettingsDataStore(context)
                    val prefs = settings.appPreferences.first()
                    val today = NutritionRepository.todayIso()
                    val profile = db.userProfileDao().getProfileOnce() ?: UserProfileEntity()
                    val entries = db.foodEntryDao().getEntriesForDateOnce(today)
                    val act = db.dailyActivityDao().getActivityOnce(today)
                    val activeKcal = when {
                        act == null -> 0
                        act.manualOverride -> act.activeCalories
                        act.healthConnectActiveCalories > 0 -> act.healthConnectActiveCalories
                        else -> act.activeCalories
                    }
                    val targets = CalorieCalculator.calculate(profile, activeKcal)
                    val eatenKcal = entries.sumOf { it.calories }.roundToInt()
                    val remaining = targets.targetKcal - eatenKcal
                    val knownProteins = entries.mapNotNull { it.knownProtein }
                    val eatenProtein = knownProteins.sum().roundToInt()
                    val proteinPct = if (profile.goalEnabled && knownProteins.isNotEmpty()) {
                        ((eatenProtein.toFloat() / targets.proteinTargetG.coerceAtLeast(1)) * 100f)
                            .roundToInt().coerceIn(0, 100)
                    } else 0

                    val openAppIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val openAppPi = PendingIntent.getActivity(
                        context,
                        201,
                        openAppIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    val quickAddIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(EXTRA_OPEN_ADD, true)
                    }
                    val quickAddPi = PendingIntent.getActivity(
                        context,
                        202,
                        quickAddIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    val kcalValueText = if (profile.goalEnabled) {
                        abs(remaining).toString()
                    } else {
                        eatenKcal.toString()
                    }
                    val kcalLabel = when {
                        !profile.goalEnabled -> "kcal · ${context.getLocalizedString(prefs.language, R.string.today_logged_summary_title)}"
                        remaining < 0 -> context.getLocalizedString(prefs.language, R.string.kcal_over)
                        else -> context.getLocalizedString(prefs.language, R.string.kcal_remaining)
                    }
                    val proteinLabel = context.getLocalizedString(prefs.language, R.string.macro_protein)
                    val proteinText = when {
                        profile.goalEnabled -> "$proteinLabel $eatenProtein / ${targets.proteinTargetG} g"
                        knownProteins.isEmpty() -> "$proteinLabel –"
                        else -> "$proteinLabel $eatenProtein g"
                    }

                    ids.forEach { appWidgetId ->
                        val views = RemoteViews(context.packageName, R.layout.widget_openfuel).apply {
                            setTextViewText(R.id.widget_kcal_value, kcalValueText)
                            setTextViewText(R.id.widget_kcal_label, kcalLabel)
                            setTextViewText(R.id.widget_protein_text, proteinText)
                            setProgressBar(R.id.widget_protein_progress, 100, proteinPct, false)
                            setOnClickPendingIntent(R.id.widget_root, openAppPi)
                            setOnClickPendingIntent(R.id.widget_plus_button, quickAddPi)
                        }
                        mgr.updateAppWidget(appWidgetId, views)
                    }
                } finally {
                    onDone?.invoke()
                }
            }
        }
    }
}
