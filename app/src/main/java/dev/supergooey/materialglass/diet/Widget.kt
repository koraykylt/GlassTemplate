package dev.supergooey.materialglass.diet

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import dev.supergooey.materialglass.MainActivity
import dev.supergooey.materialglass.R
import dev.supergooey.materialglass.ui.theme.Seeds
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Nourish home-screen widget styled in the app's Material 3 Expressive × Liquid Glass
 * language. Dynamically tracks the user's Material You wallpaper palette (or chosen
 * Nourish accent) and Light/Dark setting, rendering a crisp calorie ring, pill-shaped
 * macro progress bars, and live +1 water / quick open pill buttons.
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
            NourishMiniWidgetProvider.updateAll(context)
        }
    }

    internal data class WidgetPalette(
        val isDark: Boolean,
        val surface: Int,
        val surfaceTop: Int,
        val primary: Int,
        val onPrimary: Int,
        val secondary: Int,
        val tertiary: Int,
        val track: Int,
        val onSurface: Int,
        val onSurfaceMuted: Int,
        val error: Int,
        val rimTop: Int,
        val rimBottom: Int,
        val btnBg: Int,
    )

    companion object {
        const val ACTION_WIDGET_WATER = "app.nourish.diet.ACTION_WIDGET_WATER"

        fun updateAll(context: Context) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, NourishWidgetProvider::class.java))
                ids.forEach { id -> renderWidget(context, mgr, id) }
            }
        }

        internal fun resolvePalette(context: Context, seedIndex: Int, themeMode: Int): WidgetPalette {
            val sysDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val dark = when (themeMode) { 1 -> false; 2 -> true; else -> sysDark }
            val chosenSeed = Seeds.filterNotNull().getOrNull(seedIndex)?.let {
                Color.argb(255, (it.red * 255).roundToInt(), (it.green * 255).roundToInt(), (it.blue * 255).roundToInt())
            }

            val basePrimary = when {
                chosenSeed != null -> chosenSeed
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> runCatching {
                    context.getColor(if (dark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)
                }.getOrDefault(if (dark) Color.parseColor("#A8D5BA") else Color.parseColor("#2E6A56"))
                else -> if (dark) Color.parseColor("#A8D5BA") else Color.parseColor("#2E6A56")
            }

            val primary = if (chosenSeed != null && dark) {
                ColorUtils.blendARGB(basePrimary, Color.WHITE, 0.34f)
            } else basePrimary

            val secondary = if (chosenSeed == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching { context.getColor(if (dark) android.R.color.system_accent2_200 else android.R.color.system_accent2_600) }
                    .getOrDefault(ColorUtils.blendARGB(primary, Color.GRAY, 0.28f))
            } else ColorUtils.blendARGB(primary, if (dark) Color.WHITE else Color.DKGRAY, 0.26f)

            val tertiary = if (chosenSeed == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching { context.getColor(if (dark) android.R.color.system_accent3_200 else android.R.color.system_accent3_600) }
                    .getOrDefault(shiftHue(primary, 38f))
            } else shiftHue(primary, 38f)

            val rawNeutral = if (chosenSeed == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching { context.getColor(if (dark) android.R.color.system_neutral1_900 else android.R.color.system_neutral1_50) }
                    .getOrDefault(if (dark) Color.parseColor("#161A18") else Color.parseColor("#F4F7F4"))
            } else if (dark) ColorUtils.blendARGB(Color.parseColor("#141715"), primary, 0.08f)
            else ColorUtils.blendARGB(Color.parseColor("#F8FAF8"), primary, 0.06f)

            val surface = ColorUtils.setAlphaComponent(rawNeutral, if (dark) 232 else 238)
            val surfaceTop = ColorUtils.setAlphaComponent(
                ColorUtils.blendARGB(rawNeutral, primary, if (dark) 0.16f else 0.09f),
                if (dark) 238 else 244,
            )
            val track = if (dark) ColorUtils.setAlphaComponent(Color.WHITE, 34) else ColorUtils.setAlphaComponent(primary, 34)
            val onSurface = if (dark) Color.parseColor("#ECF1EE") else Color.parseColor("#161C18")
            val onSurfaceMuted = ColorUtils.setAlphaComponent(onSurface, if (dark) 182 else 166)
            val onPrimary = if (ColorUtils.calculateLuminance(primary) > 0.45) Color.parseColor("#0D261D") else Color.WHITE
            val error = if (dark) Color.parseColor("#FFB4AB") else Color.parseColor("#BA1A1A")
            val rimTop = if (dark) ColorUtils.setAlphaComponent(Color.WHITE, 68) else ColorUtils.setAlphaComponent(Color.WHITE, 235)
            val rimBottom = if (dark) ColorUtils.setAlphaComponent(Color.WHITE, 12) else ColorUtils.setAlphaComponent(primary, 36)
            val btnBg = if (dark) ColorUtils.setAlphaComponent(primary, 46) else ColorUtils.setAlphaComponent(primary, 32)

            return WidgetPalette(dark, surface, surfaceTop, primary, onPrimary, secondary, tertiary, track, onSurface, onSurfaceMuted, error, rimTop, rimBottom, btnBg)
        }

        private fun shiftHue(color: Int, degrees: Float): Int {
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(color, hsl)
            hsl[0] = (hsl[0] + degrees + 360f) % 360f
            return ColorUtils.HSLToColor(hsl)
        }

        internal fun renderBackdrop(w: Int, h: Int, density: Float, pal: WidgetPalette): Bitmap {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val radius = 28f * density
            val rect = RectF(1f, 1f, w - 1f, h - 1f)

            // Soft tonal Material You gradient card
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, 0f, h.toFloat(), pal.surfaceTop, pal.surface, Shader.TileMode.CLAMP)
            }
            c.drawRoundRect(rect, radius, radius, bgPaint)

            // Subtle ambient glow behind the calorie ring
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    h * 0.48f, h * 0.5f, h * 0.65f,
                    ColorUtils.setAlphaComponent(pal.primary, if (pal.isDark) 44 else 30),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            }
            c.save()
            val clipPath = android.graphics.Path().apply { addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW) }
            c.clipPath(clipPath)
            c.drawRect(rect, glowPaint)
            c.restore()

            // Liquid-glass specular inner rim
            val rimStroke = 1.2f * density
            val rimRect = RectF(rimStroke, rimStroke, w - rimStroke, h - rimStroke)
            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = rimStroke
                shader = LinearGradient(0f, 0f, 0f, h.toFloat(), pal.rimTop, pal.rimBottom, Shader.TileMode.CLAMP)
            }
            c.drawRoundRect(rimRect, radius - rimStroke, radius - rimStroke, rimPaint)
            return bmp
        }

        internal fun renderRing(sizePx: Int, density: Float, eaten: Int, goal: Int, pal: WidgetPalette): Bitmap {
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val stroke = 11f * density
            val inset = stroke / 2f + 2f * density
            val arcRect = RectF(inset, inset, sizePx - inset, sizePx - inset)
            val over = eaten > goal
            val progress = (eaten.toFloat() / goal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            val activeColor = if (over) pal.error else pal.primary

            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                color = pal.track
            }
            c.drawArc(arcRect, 0f, 360f, false, trackPaint)

            if (progress > 0f) {
                val progPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = stroke
                    strokeCap = Paint.Cap.ROUND
                    color = activeColor
                }
                c.drawArc(arcRect, -90f, 360f * progress, false, progPaint)
            }

            val cx = sizePx / 2f
            val cy = sizePx / 2f
            val num = kotlin.math.abs(goal - eaten).toString()
            val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (over) pal.error else pal.onSurface
                textSize = (if (num.length >= 4) 22f else 25f) * density
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = pal.onSurfaceMuted
                textSize = 9.5f * density
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            c.drawText(num, cx, cy + 4f * density, numPaint)
            c.drawText(if (over) "kcal fazla" else "kcal kaldı", cx, cy + 17f * density, lblPaint)
            return bmp
        }

        private fun renderMacros(
            w: Int, h: Int, density: Float,
            p: Int, pT: Int,
            cb: Int, cbT: Int,
            f: Int, fT: Int,
            pal: WidgetPalette,
        ): Bitmap {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val items = listOf(
                Triple("P", p to pT, pal.primary),
                Triple("K", cb to cbT, pal.secondary),
                Triple("Y", f to fT, pal.tertiary),
            )
            val rowH = h / 3f
            val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = pal.onSurface
                textSize = 9.5f * density
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
            }
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = pal.onSurfaceMuted
                textSize = 9f * density
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pal.track }
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val barH = 5.5f * density
            val barLeft = 16f * density
            val barRight = w - 48f * density

            items.forEachIndexed { idx, (label, pair, color) ->
                val cy = rowH * idx + rowH / 2f
                c.drawText(label, 2f * density, cy + 3.2f * density, lblPaint)
                c.drawText("${pair.first}/${pair.second}g", w - 1f, cy + 3.0f * density, valPaint)

                val trackRect = RectF(barLeft, cy - barH / 2f, barRight, cy + barH / 2f)
                c.drawRoundRect(trackRect, barH / 2f, barH / 2f, trackPaint)

                val frac = (pair.first.toFloat() / pair.second.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                if (frac > 0f) {
                    val fillW = (barRight - barLeft) * frac
                    val fillRect = RectF(barLeft, cy - barH / 2f, barLeft + fillW.coerceAtLeast(barH), cy + barH / 2f)
                    barPaint.color = color
                    c.drawRoundRect(fillRect, barH / 2f, barH / 2f, barPaint)
                }
            }
            return bmp
        }

        private fun renderPill(w: Int, h: Int, bg: Int): Bitmap {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg }
            c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), h / 2f, h / 2f, p)
            return bmp
        }

        private fun renderWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val prefs = context.getSharedPreferences("nourish", Context.MODE_PRIVATE)
            val todayEpoch = LocalDate.now().toEpochDay()
            val seedIndex = runCatching { prefs.getInt("seed", -1) }.getOrDefault(-1)
            val themeMode = runCatching { prefs.getInt("themeMode", 0) }.getOrDefault(0)
            val pal = resolvePalette(context, seedIndex, themeMode)

            val profile = Profile(
                sex = runCatching { Sex.valueOf(prefs.getString("sex", Sex.Male.name) ?: Sex.Male.name) }.getOrDefault(Sex.Male),
                age = runCatching { prefs.getInt("age", 30) }.getOrDefault(30),
                heightCm = runCatching { prefs.getInt("height", 175) }.getOrDefault(175),
                weightKg = runCatching { prefs.getFloat("weight", 75f) }.getOrDefault(75f),
                targetKg = runCatching { prefs.getFloat("target", 75f) }.getOrDefault(75f),
                activity = runCatching { Activity.valueOf(prefs.getString("activity", Activity.Moderate.name) ?: Activity.Moderate.name) }.getOrDefault(Activity.Moderate),
                goal = runCatching { GoalType.valueOf(prefs.getString("goalType", GoalType.Maintain.name) ?: GoalType.Maintain.name) }.getOrDefault(GoalType.Maintain),
                rateKgPerWeek = runCatching { prefs.getFloat("rate", 0.5f) }.getOrDefault(0.5f),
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
            val waterGoal = runCatching { prefs.getInt("waterGoal", 8) }.getOrDefault(8)
            val waterToday = runCatching {
                JSONObject(prefs.getString("water", "{}") ?: "{}").optInt(todayEpoch.toString(), 0)
            }.getOrDefault(0)

            val density = context.resources.displayMetrics.density.coerceIn(1.5f, 3.5f)
            val eatenInt = eaten.roundToInt()

            val bgBmp = renderBackdrop((320 * density).roundToInt(), (132 * density).roundToInt(), density, pal)
            val ringBmp = renderRing((104 * density).roundToInt(), density, eatenInt, target.kcal, pal)
            val macrosBmp = renderMacros(
                (176 * density).roundToInt(), (44 * density).roundToInt(), density,
                prot.roundToInt(), target.protein,
                carb.roundToInt(), target.carbs,
                fat.roundToInt(), target.fat,
                pal,
            )

            val views = RemoteViews(context.packageName, R.layout.widget_nourish).apply {
                setImageViewBitmap(R.id.widget_bg_img, bgBmp)
                setImageViewBitmap(R.id.widget_ring_img, ringBmp)
                setImageViewBitmap(R.id.widget_macros_img, macrosBmp)

                setTextViewText(R.id.widget_brand, "Nourish")
                setTextColor(R.id.widget_brand, pal.onSurface)
                setTextViewText(R.id.widget_kcal_ratio, "$eatenInt / ${target.kcal}")
                setTextColor(R.id.widget_kcal_ratio, pal.onSurfaceMuted)

                setTextViewText(R.id.widget_water_btn, "💧 $waterToday/$waterGoal  +")
                setTextColor(R.id.widget_water_btn, pal.onSurface)

                setTextViewText(R.id.widget_add_btn, "+ Öğün")
                setTextColor(R.id.widget_add_btn, pal.onPrimary)

                // Tint the pill drawables cleanly via ColorStateList on API 31+
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setColorStateList(R.id.widget_water_btn, "setBackgroundTintList", android.content.res.ColorStateList.valueOf(pal.btnBg))
                    setColorStateList(R.id.widget_add_btn, "setBackgroundTintList", android.content.res.ColorStateList.valueOf(pal.primary))
                }

                val openIntent = PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                setOnClickPendingIntent(R.id.widget_root, openIntent)
                setOnClickPendingIntent(R.id.widget_add_btn, openIntent)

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

/**
 * Compact 2×2 Nourish home-screen widget displaying the calorie ring and a live
 * water +1 pill button, matching the app's dynamic Material You × Liquid Glass palette.
 */
class NourishMiniWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> renderMini(context, appWidgetManager, id) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_MINI_WIDGET_WATER) {
            val prefs = context.getSharedPreferences("nourish", Context.MODE_PRIVATE)
            val todayKey = LocalDate.now().toEpochDay().toString()
            val waterObj = runCatching { JSONObject(prefs.getString("water", "{}") ?: "{}") }.getOrDefault(JSONObject())
            val next = (waterObj.optInt(todayKey, 0) + 1).coerceIn(0, 20)
            waterObj.put(todayKey, next)
            prefs.edit().putString("water", waterObj.toString()).apply()
            updateAll(context)
            NourishWidgetProvider.updateAll(context)
        }
    }

    companion object {
        const val ACTION_MINI_WIDGET_WATER = "app.nourish.diet.ACTION_MINI_WIDGET_WATER"

        fun updateAll(context: Context) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, NourishMiniWidgetProvider::class.java))
                ids.forEach { id -> renderMini(context, mgr, id) }
            }
        }

        private fun renderMini(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val prefs = context.getSharedPreferences("nourish", Context.MODE_PRIVATE)
            val todayEpoch = LocalDate.now().toEpochDay()
            val seedIndex = runCatching { prefs.getInt("seed", -1) }.getOrDefault(-1)
            val themeMode = runCatching { prefs.getInt("themeMode", 0) }.getOrDefault(0)
            val pal = NourishWidgetProvider.resolvePalette(context, seedIndex, themeMode)

            val profile = Profile(
                sex = runCatching { Sex.valueOf(prefs.getString("sex", Sex.Male.name) ?: Sex.Male.name) }.getOrDefault(Sex.Male),
                age = runCatching { prefs.getInt("age", 30) }.getOrDefault(30),
                heightCm = runCatching { prefs.getInt("height", 175) }.getOrDefault(175),
                weightKg = runCatching { prefs.getFloat("weight", 75f) }.getOrDefault(75f),
                targetKg = runCatching { prefs.getFloat("target", 75f) }.getOrDefault(75f),
                activity = runCatching { Activity.valueOf(prefs.getString("activity", Activity.Moderate.name) ?: Activity.Moderate.name) }.getOrDefault(Activity.Moderate),
                goal = runCatching { GoalType.valueOf(prefs.getString("goalType", GoalType.Maintain.name) ?: GoalType.Maintain.name) }.getOrDefault(GoalType.Maintain),
                rateKgPerWeek = runCatching { prefs.getFloat("rate", 0.5f) }.getOrDefault(0.5f),
            )
            val target = Nutrition.targets(profile)

            var eaten = 0.0
            runCatching {
                val arr = JSONArray(prefs.getString("entries2", "[]") ?: "[]")
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    if (o.optLong("day") == todayEpoch) {
                        eaten += o.optDouble("kcal", 0.0)
                    }
                }
            }
            val waterGoal = runCatching { prefs.getInt("waterGoal", 8) }.getOrDefault(8)
            val waterToday = runCatching {
                JSONObject(prefs.getString("water", "{}") ?: "{}").optInt(todayEpoch.toString(), 0)
            }.getOrDefault(0)

            val density = context.resources.displayMetrics.density.coerceIn(1.5f, 3.5f)
            val bgBmp = NourishWidgetProvider.renderBackdrop((144 * density).roundToInt(), (144 * density).roundToInt(), density, pal)
            val ringBmp = NourishWidgetProvider.renderRing((96 * density).roundToInt(), density, eaten.roundToInt(), target.kcal, pal)

            val views = RemoteViews(context.packageName, R.layout.widget_nourish_mini).apply {
                setImageViewBitmap(R.id.mini_bg_img, bgBmp)
                setImageViewBitmap(R.id.mini_ring_img, ringBmp)
                setTextViewText(R.id.mini_water_btn, "💧 $waterToday/$waterGoal +")
                setTextColor(R.id.mini_water_btn, pal.onSurface)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setColorStateList(R.id.mini_water_btn, "setBackgroundTintList", android.content.res.ColorStateList.valueOf(pal.btnBg))
                }

                val openIntent = PendingIntent.getActivity(
                    context,
                    10,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                setOnClickPendingIntent(R.id.mini_root, openIntent)

                val waterIntent = PendingIntent.getBroadcast(
                    context,
                    11,
                    Intent(context, NourishMiniWidgetProvider::class.java).apply { action = ACTION_MINI_WIDGET_WATER },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                setOnClickPendingIntent(R.id.mini_water_btn, waterIntent)
            }
            mgr.updateAppWidget(widgetId, views)
        }
    }
}

