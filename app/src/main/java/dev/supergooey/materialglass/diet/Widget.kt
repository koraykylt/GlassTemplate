package dev.supergooey.materialglass.diet

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import dev.supergooey.materialglass.MainActivity
import dev.supergooey.materialglass.R
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Nourish home-screen widget: shows today's remaining calories, macro totals,
 * water count, and a live "+1" button to log water right from the home screen.
 */
class NourishWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> renderWidget(context, appWidgetManager, id) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_WIDGET_WATER) {
            val prefs = context.getSharedPreferences("nourish", Context.MODE_PRIVATE)
            val todayKey = LocalDate.now().toEpochDay().toString()
            val waterObj = runCatching { JSONObject(prefs.getString("water", "{}") ?: "{}") }.getOrDefault(JSONObject())
            val next = (waterObj.optInt(todayKey, 0) + 1).coerceIn(0, 20)
            waterObj.put(todayKey, next)
            prefs.edit().putString("water", waterObj.toString()).apply()
            updateAll(context)
        }
    }

    companion object {
        const val ACTION_WIDGET_WATER = "app.nourish.diet.ACTION_WIDGET_WATER"

        fun updateAll(context: Context) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, NourishWidgetProvider::class.java))
                ids.forEach { id -> renderWidget(context, mgr, id) }
            }
        }

        private fun renderWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val prefs = context.getSharedPreferences("nourish", Context.MODE_PRIVATE)
            val todayEpoch = LocalDate.now().toEpochDay()

            val profile = Profile(
                sex = runCatching { Sex.valueOf(prefs.getString("sex", Sex.Male.name) ?: Sex.Male.name) }.getOrDefault(Sex.Male),
                age = prefs.getInt("age", 30),
                heightCm = prefs.getInt("height", 175),
                weightKg = prefs.getFloat("weight", 75f),
                targetKg = prefs.getFloat("target", 75f),
                activity = runCatching { Activity.valueOf(prefs.getString("activity", Activity.Moderate.name) ?: Activity.Moderate.name) }.getOrDefault(Activity.Moderate),
                goal = runCatching { GoalType.valueOf(prefs.getString("goalType", GoalType.Maintain.name) ?: GoalType.Maintain.name) }.getOrDefault(GoalType.Maintain),
                rateKgPerWeek = prefs.getFloat("rate", 0.5f),
            )
            val target = Nutrition.targets(profile)

            var eaten = 0.0
            var prot = 0.0
            var carb = 0.0
            var fat = 0.0
            runCatching {
                val arr = JSONArray(prefs.getString("entries2", "[]") ?: "[]")
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    if (o.optLong("day") == todayEpoch) {
                        eaten += o.optDouble("kcal", 0.0)
                        prot += o.optDouble("p", 0.0)
                        carb += o.optDouble("c", 0.0)
                        fat += o.optDouble("f", 0.0)
                    }
                }
            }
            val waterGoal = prefs.getInt("waterGoal", 8)
            val waterToday = runCatching {
                JSONObject(prefs.getString("water", "{}") ?: "{}").optInt(todayEpoch.toString(), 0)
            }.getOrDefault(0)

            val eatenInt = eaten.roundToInt()
            val left = target.kcal - eatenInt
            val leftText = if (left >= 0) "$left kcal kaldı" else "${-left} kcal fazla"

            val views = RemoteViews(context.packageName, R.layout.widget_nourish).apply {
                setTextViewText(R.id.widget_kcal_left, leftText)
                setTextViewText(R.id.widget_kcal_sub, "$eatenInt / ${target.kcal} kcal")
                setTextViewText(
                    R.id.widget_macros,
                    "P ${prot.roundToInt()}/${target.protein}g  ·  K ${carb.roundToInt()}/${target.carbs}g  ·  Y ${fat.roundToInt()}/${target.fat}g",
                )
                setTextViewText(R.id.widget_water, "💧 $waterToday / $waterGoal bardak")

                val openIntent = PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                setOnClickPendingIntent(R.id.widget_root, openIntent)

                val waterIntent = PendingIntent.getBroadcast(
                    context,
                    1,
                    Intent(context, NourishWidgetProvider::class.java).apply { action = ACTION_WIDGET_WATER },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                setOnClickPendingIntent(R.id.widget_water_btn, waterIntent)
            }
            mgr.updateAppWidget(widgetId, views)
        }
    }
}
