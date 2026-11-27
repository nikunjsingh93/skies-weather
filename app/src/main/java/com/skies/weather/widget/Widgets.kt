package com.skies.weather.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.skies.weather.R
import com.skies.weather.data.Codes
import com.skies.weather.data.Sky
import com.skies.weather.data.Store
import com.skies.weather.data.Weather
import com.skies.weather.ui.MainActivity
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

enum class WidgetKind(val layout: Int, val pill: Boolean) {
    W2x1(R.layout.widget_2x1, true), W2x2(R.layout.widget_2x2, false),
    W4x1(R.layout.widget_4x1, true), W4x2(R.layout.widget_4x2, false),
    Clock(R.layout.widget_clock, false),
}

abstract class BaseWidget(private val kind: WidgetKind) : AppWidgetProvider() {
    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, newOptions: android.os.Bundle?) {
        WidgetUpdater.render(ctx, kind, mgr, intArrayOf(id))
    }

    override fun onEnabled(ctx: Context) {
        RefreshJob.schedulePeriodic(ctx)
        RefreshJob.runSoon(ctx)
    }

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        Thread {
            try {
                WidgetUpdater.render(ctx, kind, mgr, ids)
                // Refresh data if the cache is older than 30 minutes, then redraw every widget.
                val store = Store(ctx)
                val place = store.places().firstOrNull()
                val cached = place?.let { store.cached(it) }
                if (place != null && (cached == null || System.currentTimeMillis() - cached.fetchedAt > 30 * 60_000)) {
                    runCatching { store.load(place) }
                    WidgetUpdater.updateAll(ctx)
                }
            } finally {
                pending.finish()
            }
        }.start()
    }
}

class Widget2x1 : BaseWidget(WidgetKind.W2x1)
class Widget2x2 : BaseWidget(WidgetKind.W2x2)
class Widget4x1 : BaseWidget(WidgetKind.W4x1)
class Widget4x2 : BaseWidget(WidgetKind.W4x2)
class WidgetClock : BaseWidget(WidgetKind.Clock)

object WidgetUpdater {
    private val providers = mapOf(
        WidgetKind.W2x1 to Widget2x1::class.java, WidgetKind.W2x2 to Widget2x2::class.java,
        WidgetKind.W4x1 to Widget4x1::class.java, WidgetKind.W4x2 to Widget4x2::class.java,
        WidgetKind.Clock to WidgetClock::class.java,
    )
    private val sunFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        providers.forEach { (kind, cls) ->
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, cls))
            if (ids.isNotEmpty()) render(ctx, kind, mgr, ids)
        }
    }

    fun render(ctx: Context, kind: WidgetKind, mgr: AppWidgetManager, ids: IntArray) {
        val store = Store(ctx)
        val place = store.places().firstOrNull()
        val w = place?.let { store.cached(it) }
        val rv = RemoteViews(ctx.packageName, kind.layout)
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        rv.setOnClickPendingIntent(R.id.root, open)
        if (place == null || w == null) {
            rv.setTextViewText(R.id.temp, "--°")
            rv.setTextViewText(R.id.loc, if (place == null) "Tap to add location" else place.name)
            if (kind != WidgetKind.W2x1) runCatching { rv.setTextViewText(R.id.sun, "Loading...") }
        } else {
            bind(rv, kind, w, place.name, store.useF)
        }
        ids.forEach { mgr.updateAppWidget(it, rv) }
    }

    private fun bind(rv: RemoteViews, kind: WidgetKind, w: Weather, name: String, useF: Boolean) {
        val bg = when (Codes.sky(w)) {
            Sky.ClearDay, Sky.Golden -> if (kind.pill) R.drawable.bg_w_pill_day else R.drawable.bg_w_day
            Sky.ClearNight, Sky.CloudyNight, Sky.RainNight -> if (kind.pill) R.drawable.bg_w_pill_night else R.drawable.bg_w_night
            Sky.CloudyDay, Sky.Snow -> if (kind.pill) R.drawable.bg_w_pill_cloudy else R.drawable.bg_w_cloudy
            Sky.RainDay, Sky.Storm -> if (kind.pill) R.drawable.bg_w_pill_rain else R.drawable.bg_w_rain
        }
        rv.setInt(R.id.root, "setBackgroundResource", bg)
        rv.setImageViewResource(R.id.icon, Codes.icon(w.current.code, w.current.isDay))
        rv.setTextViewText(R.id.temp, "${Codes.temp(w.current.tempC, useF)}°")
        rv.setTextViewText(R.id.loc, name)
        if (kind == WidgetKind.Clock) {
            rv.setTextViewText(
                R.id.sun,
                "${Codes.text(w.current.code, w.current.isDay)}  ↑${Codes.temp(w.today.maxC, useF)}° ↓${Codes.temp(w.today.minC, useF)}°",
            )
        } else if (kind != WidgetKind.W2x1) {
            val sun = Codes.nextSunEvent(w)
            rv.setTextViewText(
                R.id.sun,
                if (sun == null) Codes.text(w.current.code, w.current.isDay)
                else "${if (sun.first) "Sunrise" else "Sunset"} at ${sun.second.format(sunFmt).lowercase()}",
            )
        }
        if (kind == WidgetKind.W4x2) {
            val ids = listOf(
                intArrayOf(R.id.d0_name, R.id.d0_day, R.id.d0_night, R.id.d0_temps),
                intArrayOf(R.id.d1_name, R.id.d1_day, R.id.d1_night, R.id.d1_temps),
                intArrayOf(R.id.d2_name, R.id.d2_day, R.id.d2_night, R.id.d2_temps),
                intArrayOf(R.id.d3_name, R.id.d3_day, R.id.d3_night, R.id.d3_temps),
            )
            // Samsung shows the next four days (starting tomorrow).
            val days = w.upcomingDays.drop(1).take(4)
            days.forEachIndexed { i, d ->
                val r = ids[i]
                rv.setTextViewText(r[0], d.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US))
                rv.setImageViewResource(r[1], Codes.icon(d.code, true))
                rv.setImageViewResource(r[2], Codes.icon(if (d.code <= 1) 0 else d.code, false))
                rv.setTextViewText(r[3], "${Codes.temp(d.maxC, useF)}° ${Codes.temp(d.minC, useF)}°")
            }
        }
    }
}
