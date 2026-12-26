package org.unishiasy.vehiclelog.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.math.BigInteger
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.VehicleLedgerApplication
import org.unishiasy.vehiclelog.data.calculateMonthlyReport
import org.unishiasy.vehiclelog.data.local.EntryEntity
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.CalendarMonth
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.Money
import org.unishiasy.vehiclelog.domain.toLocaleGroupedDigits
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

internal data class WidgetSummaryData(
    val vehicleLabel: String,
    val monthLabel: String,
    val monthlySpendText: String,
    val odometerText: String,
)

internal fun buildWidgetSummary(
    context: Context,
    vehicles: List<VehicleEntity>,
    selectedVehicleId: String?,
    entries: List<EntryEntity>,
    latestMileageKm: Long?,
    today: LocalDate,
    calendarSystem: CalendarSystem,
    language: AppLanguage,
): WidgetSummaryData {
    val selected = vehicles.firstOrNull { it.id == selectedVehicleId } ?: vehicles.firstOrNull()
    val month = AppCalendar.monthOf(today, calendarSystem)
    val monthLabel = month?.let { AppCalendar.formatMonth(it, calendarSystem, language) }.orEmpty()

    if (selected == null) {
        return WidgetSummaryData(
            vehicleLabel = context.getString(R.string.app_name),
            monthLabel = monthLabel,
            monthlySpendText = context.getString(R.string.widget_no_vehicle),
            odometerText = "",
        )
    }

    val report = calculateMonthlyReport(selected.id, entries, calendarSystem)
    val monthTotalRials = month?.toJalaliMonth()?.let { target ->
        report.months.firstOrNull { it.month == target }?.totals?.totalRials
    } ?: BigInteger.ZERO

    val spendText = context.getString(
        R.string.dashboard_toman,
        Money.formatTomanTotal(monthTotalRials, language),
    )
    val odometerText = if (latestMileageKm != null) {
        context.getString(
            R.string.ledger_kilometers,
            "\u2066${latestMileageKm.toLocaleGroupedDigits(language)}\u2069",
        )
    } else {
        context.getString(R.string.ledger_mileage_reference_empty)
    }

    return WidgetSummaryData(
        vehicleLabel = selected.displayLabel,
        monthLabel = monthLabel,
        monthlySpendText = spendText,
        odometerText = odometerText,
    )
}

class FarmoonSummaryWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val summary = loadSummary(context)
                for (widgetId in appWidgetIds) {
                    val views = buildRemoteViews(context, summary)
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun loadSummary(context: Context): WidgetSummaryData {
        val app = context.applicationContext as? VehicleLedgerApplication
            ?: return WidgetSummaryData(
                vehicleLabel = context.getString(R.string.app_name),
                monthLabel = "",
                monthlySpendText = context.getString(R.string.widget_no_vehicle),
                odometerText = "",
            )
        val container = app.container
        val language = container.appearancePreferences.appLanguage.value
        val calendarSystem = container.appearancePreferences.calendarSystem.value
        val today = JalaliDates.captureDefaultDate(Clock.systemUTC())
        val vehicles = runCatching { container.vehicleRepository.observeAll().first() }.getOrDefault(emptyList())
        val selectedId = container.selectedVehiclePreferences.getSelectedVehicleId()
        val selected = vehicles.firstOrNull { it.id == selectedId } ?: vehicles.firstOrNull()
        val entries = if (selected != null) {
            runCatching { container.ledgerRepository.observeForVehicle(selected.id).first() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val mileage = if (selected != null) {
            runCatching { container.ledgerRepository.observeCurrentMileage(selected.id).first() }.getOrNull()
        } else {
            null
        }
        return buildWidgetSummary(
            context = context,
            vehicles = vehicles,
            selectedVehicleId = selected?.id,
            entries = entries,
            latestMileageKm = mileage,
            today = today,
            calendarSystem = calendarSystem,
            language = language,
        )
    }

    private fun buildRemoteViews(context: Context, summary: WidgetSummaryData): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_farmoon_summary)
        views.setTextViewText(R.id.widget_vehicle_name, summary.vehicleLabel)
        views.setTextViewText(R.id.widget_month_label, summary.monthLabel)
        views.setTextViewText(R.id.widget_monthly_spend, summary.monthlySpendText)
        views.setTextViewText(R.id.widget_odometer, summary.odometerText)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            context,
            REQUEST_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, openAppPending)

        val quickFuelIntent = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_QUICK_LOG_FUEL
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val quickFuelPending = PendingIntent.getActivity(
            context,
            REQUEST_QUICK_FUEL,
            quickFuelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_quick_fuel_btn, quickFuelPending)
        return views
    }

    companion object {
        private const val REQUEST_OPEN_APP = 701
        private const val REQUEST_QUICK_FUEL = 702

        fun requestUpdate(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val component = ComponentName(appContext, FarmoonSummaryWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            val intent = Intent(appContext, FarmoonSummaryWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            appContext.sendBroadcast(intent)
        }
    }
}
