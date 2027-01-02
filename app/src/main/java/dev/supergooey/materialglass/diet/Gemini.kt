package dev.supergooey.materialglass.diet

import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

class GeminiException(message: String) : Exception(message)

/** Maps deprecated, removed, or blank model IDs to current fast Gemini models. */
fun normalizeGeminiModel(raw: String): String {
    val m = raw.trim()
    return when {
        m.isBlank() -> "gemini-3.5-flash-lite"
        m == "gemini-3.6-flash" || m == "gemini-4-hydrogen" -> "gemini-3.5-flash-lite"
        m.startsWith("gemini-2.") || m.startsWith("gemini-1.") -> "gemini-3.5-flash-lite"
        else -> m
    }
}

/** One food the model found in a photo, per 100 g, with its estimated weight. */
data class ScanItem(
    val name: String, val emoji: String, var grams: Float,
    val kcal100: Float, val p100: Float, val c100: Float, val f100: Float,
    val confidence: Float, val kcalAdjusted: Boolean,
)

/** One ingredient parsed from voice/text OR inside an AI meal recipe, always with a no-scale household measure. */
data class ParsedIngredient(
    val name: String,
    val emoji: String,
    val householdMeasure: String,
    val grams: Float,
    val kcal100: Float,
    val p100: Float,
    val c100: Float,
    val f100: Float,
    val adjusted: Boolean = false,
) {
    val kcal: Float get() = kcal100 * grams / 100f
    val p: Float get() = p100 * grams / 100f
    val c: Float get() = c100 * grams / 100f
    val f: Float get() = f100 * grams / 100f
}

/** A detailed meal or shake recipe whose totals are ALWAYS calculated in-app from its reconciled ingredients. */
data class MealRecipe(
    val title: String,
    val emoji: String,
    val prepMinutes: Int,
    val summary: String,
    val ingredients: List<ParsedIngredient>,
    val steps: List<String>,
) {
    val totalGrams: Float get() = ingredients.sumOf { it.grams.toDouble() }.toFloat()
    val totalKcal: Float get() = ingredients.sumOf { it.kcal.toDouble() }.toFloat()
    val totalP: Float get() = ingredients.sumOf { it.p.toDouble() }.toFloat()
    val totalC: Float get() = ingredients.sumOf { it.c.toDouble() }.toFloat()
    val totalF: Float get() = ingredients.sumOf { it.f.toDouble() }.toFloat()
}

/** Interactive AI goal plan returned by Gemini for the user's desired goal, profile, body focus zones & timeframe. */
data class GoalPlan(
    val goalType: GoalType,
    val weeklyRateKg: Float,
    val estimatedMonths: Float,
    val recommendedActivity: Activity? = null,
    val recommendedWaterGoal: Int? = null,
    val bodyZonePlan: List<String> = emptyList(),
    val sampleMenu: List<String> = emptyList(),
    val weeklyWorkoutPlan: List<String> = emptyList(),
    val feasibilityNote: String,
    val summary: String,
    val dailyAdvice: String,
    val workoutAdvice: String,
) {
    fun toJson(): String = JSONObject()
        .put("goal_type", goalType.name)
        .put("weekly_rate_kg", weeklyRateKg.toDouble())
        .put("estimated_months", estimatedMonths.toDouble())
        .put("recommended_activity", recommendedActivity?.name ?: "")
        .put("recommended_water_goal", recommendedWaterGoal ?: 0)
        .put("body_zone_plan", JSONArray(bodyZonePlan))
        .put("sample_menu", JSONArray(sampleMenu))
        .put("weekly_workout_plan", JSONArray(weeklyWorkoutPlan))
        .put("feasibility_note", feasibilityNote)
        .put("summary", summary)
        .put("daily_advice", dailyAdvice)
        .put("workout_advice", workoutAdvice)
        .toString()

    companion object {
        fun fromJson(raw: String): GoalPlan? = runCatching {
            if (raw.isBlank()) return null
            val o = JSONObject(raw)
            fun listOf(key: String): List<String> {
                val a = o.optJSONArray(key) ?: return emptyList()
                return (0 until a.length()).mapNotNull { a.optString(it).trim().takeIf { s -> s.isNotBlank() } }
            }
            GoalPlan(
                goalType = runCatching { GoalType.valueOf(o.optString("goal_type", GoalType.Maintain.name)) }.getOrDefault(GoalType.Maintain),
                weeklyRateKg = o.optDouble("weekly_rate_kg", 0.5).toFloat().coerceIn(0.25f, 1.0f),
                estimatedMonths = o.optDouble("estimated_months", 3.0).toFloat().coerceIn(0.5f, 36f),
                recommendedActivity = o.optString("recommended_activity", "").takeIf { it.isNotBlank() }?.let { runCatching { Activity.valueOf(it) }.getOrNull() },
                recommendedWaterGoal = o.optInt("recommended_water_goal", 0).takeIf { it in 6..14 },
                bodyZonePlan = listOf("body_zone_plan"),
                sampleMenu = listOf("sample_menu"),
                weeklyWorkoutPlan = listOf("weekly_workout_plan"),
                feasibilityNote = o.optString("feasibility_note"),
                summary = o.optString("summary"),
                dailyAdvice = o.optString("daily_advice"),
                workoutAdvice = o.optString("workout_advice"),
            )
        }.getOrNull()
    }
}

/** One structured meal suggestion (with exact reconciled ingredient math & recipe) for a specific Meal slot. */
data class DailyMealSuggestion(
    val meal: Meal,
    val recipe: MealRecipe,
)

/** Persistent daily 4-meal plan displayed directly on the Today home screen. */
data class DailyMealPlan(
    val day: Long,
    val note: String,
    val meals: List<DailyMealSuggestion>,
) {
    val totalKcal: Float get() = meals.sumOf { it.recipe.totalKcal.toDouble() }.toFloat()
    val totalP: Float get() = meals.sumOf { it.recipe.totalP.toDouble() }.toFloat()

    fun toJson(): String = JSONObject()
        .put("day", day)
        .put("note", note)
        .put("meals", JSONArray().also { arr ->
            meals.forEach { ms ->
                val r = ms.recipe
                arr.put(
                    JSONObject()
                        .put("meal", ms.meal.name)
                        .put("title", r.title)
                        .put("emoji", r.emoji)
                        .put("prep_minutes", r.prepMinutes)
                        .put("summary", r.summary)
                        .put("steps", JSONArray(r.steps))
                        .put("ingredients", JSONArray().also { ia ->
                            r.ingredients.forEach { ing ->
                                ia.put(
                                    JSONObject()
                                        .put("name", ing.name)
                                        .put("emoji", ing.emoji)
                                        .put("household_measure", ing.householdMeasure)
                                        .put("grams", ing.grams.toDouble())
                                        .put("kcal100", ing.kcal100.toDouble())
                                        .put("p100", ing.p100.toDouble())
                                        .put("c100", ing.c100.toDouble())
                                        .put("f100", ing.f100.toDouble())
                                )
                            }
                        })
                )
            }
        })
        .toString()

    companion object {
        fun fromJson(raw: String): DailyMealPlan? = runCatching {
            if (raw.isBlank()) return null
            val o = JSONObject(raw)
            val day = o.optLong("day", 0L)
            val note = o.optString("note")
            val ma = o.optJSONArray("meals") ?: return null
            val list = (0 until ma.length()).mapNotNull { i ->
                val m = ma.optJSONObject(i) ?: return@mapNotNull null
                val meal = runCatching { Meal.valueOf(m.optString("meal", Meal.Snack.name)) }.getOrDefault(Meal.Snack)
                val ia = m.optJSONArray("ingredients") ?: JSONArray()
                val ings = (0 until ia.length()).mapNotNull { j ->
                    val x = ia.optJSONObject(j) ?: return@mapNotNull null
                    val name = x.optString("name").trim()
                    if (name.isBlank()) return@mapNotNull null
                    val (v, _) = Nutrition.reconcile(
                        x.optDouble("kcal100").toFloat(),
                        x.optDouble("p100").toFloat(),
                        x.optDouble("c100").toFloat(),
                        x.optDouble("f100").toFloat(),
                    )
                    ParsedIngredient(
                        name = name,
                        emoji = x.optString("emoji", "🍽️").ifBlank { "🍽️" },
                        householdMeasure = x.optString("household_measure", "1 porsiyon"),
                        grams = x.optDouble("grams", 50.0).toFloat().coerceIn(2f, 2000f),
                        kcal100 = v[0],
                        p100 = v[1],
                        c100 = v[2],
                        f100 = v[3],
                        adjusted = false,
                    )
                }
                val sa = m.optJSONArray("steps") ?: JSONArray()
                val steps = (0 until sa.length()).mapNotNull { sa.optString(it).trim().takeIf { s -> s.isNotBlank() } }
                DailyMealSuggestion(
                    meal = meal,
                    recipe = MealRecipe(
                        title = m.optString("title", "Öneri").trim(),
                        emoji = m.optString("emoji", meal.emoji).ifBlank { meal.emoji },
                        prepMinutes = m.optInt("prep_minutes", 10).coerceIn(1, 120),
                        summary = m.optString("summary"),
                        ingredients = ings,
                        steps = steps,
                    ),
                )
            }
            if (list.isEmpty()) null else DailyMealPlan(day = day, note = note, meals = list)
        }.getOrNull()
    }
}

fun formatRecipeNote(recipe: MealRecipe): String = buildString {
    if (recipe.ingredients.isNotEmpty()) {
        appendLine("Malzemeler:")
        recipe.ingredients.forEach { ing ->
            appendLine("• ${ing.householdMeasure} ${ing.name} (${ing.grams.toInt()} g)")
        }
    }
    if (recipe.steps.isNotEmpty()) {
        if (isNotEmpty()) appendLine()
        appendLine("Tarif (${recipe.prepMinutes} dk):")
        recipe.steps.forEachIndexed { idx, s -> appendLine("${idx + 1}. $s") }
    }
}.trim()

fun Bitmap.toJpeg(quality: Int = 85): ByteArray = ByteArrayOutputStream().also { compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()

/**
 * A small client for the Gemini Interactions API, over plain HTTPS so the app
 * needs no extra dependency. The key is the user's own, set in Goals.
 */
class GeminiClient(private val apiKey: String, private val model: String) {

    /** Photo in, a list of foods out. The app, not the model, does the arithmetic. */
    suspend fun analyzeMeal(jpeg: ByteArray): Pair<List<ScanItem>, String> {
        val schema = JSONObject("""
            {"type":"object","properties":{
              "notes":{"type":"string"},
              "items":{"type":"array","items":{"type":"object","properties":{
                "name":{"type":"string"},
                "emoji":{"type":"string"},
                "estimated_grams":{"type":"number"},
                "kcal_per_100g":{"type":"number"},
                "protein_g_per_100g":{"type":"number"},
                "carbs_g_per_100g":{"type":"number"},
                "fat_g_per_100g":{"type":"number"},
                "confidence":{"type":"number"}
              },"required":["name","emoji","estimated_grams","kcal_per_100g","protein_g_per_100g","carbs_g_per_100g","fat_g_per_100g","confidence"]}}
            },"required":["items","notes"]}
        """.trimIndent())
        val body = JSONObject()
            .put("model", model)
            .put("store", false)
            .put("system_instruction", SCAN_PROMPT)
            .put("generation_config", JSONObject().put("thinking_level", fastThinkingLevel()).put("max_output_tokens", 1000))
            .put("input", JSONArray()
                .put(JSONObject().put("type", "image").put("mime_type", "image/jpeg").put("data", Base64.encodeToString(jpeg, Base64.NO_WRAP)))
                .put(JSONObject().put("type", "text").put("text", "Bu fotoğraftaki tüm yiyecek ve içecekleri Türkçe olarak listele.")))
            .put("response_format", JSONObject().put("type", "text").put("mime_type", "application/json").put("schema", schema))
        val text = extractText(post(body))
        val json = try { JSONObject(text.trim().removePrefix("```json").removeSuffix("```").trim()) } catch (e: Exception) { throw GeminiException("Yapay zekâ yanıtı okunamadı. Tekrar dene.") }
        val arr = json.optJSONArray("items") ?: JSONArray()
        val items = (0 until arr.length()).map { arr.getJSONObject(it) }.mapNotNull { o ->
            val grams = o.optDouble("estimated_grams", 0.0).toFloat().coerceIn(5f, 2000f)
            if (o.optString("name").isBlank()) return@mapNotNull null
            val (v, adjusted) = Nutrition.reconcile(
                o.optDouble("kcal_per_100g").toFloat(), o.optDouble("protein_g_per_100g").toFloat(),
                o.optDouble("carbs_g_per_100g").toFloat(), o.optDouble("fat_g_per_100g").toFloat(),
            )
            ScanItem(
                o.getString("name"), o.optString("emoji", "🍽️").ifBlank { "🍽️" }.take(4), grams,
                v[0], v[1], v[2], v[3], o.optDouble("confidence", 0.5).toFloat().coerceIn(0f, 1f), adjusted,
            )
        }
        return items to json.optString("notes")
    }

    private fun fastThinkingLevel(targetModel: String = model): String =
        if (targetModel.contains("flash-lite") || targetModel.contains("helium") || targetModel.contains("flash")) "minimal" else "low"

    /** One coach turn. The interaction id carries the conversation; the context is re-sent each turn. */
    suspend fun chat(context: String, message: String, previousId: String?): Pair<String, String?> {
        val body = JSONObject()
            .put("model", model)
            .put("store", true)
            .put("system_instruction", COACH_PROMPT + "\n\n" + context)
            .put("generation_config", JSONObject().put("thinking_level", fastThinkingLevel()).put("max_output_tokens", 550))
            .put("input", message)
        if (previousId != null) body.put("previous_interaction_id", previousId)
        val res = post(body)
        return extractText(res).trim() to res.optString("id").takeIf { it.isNotBlank() }
    }

    /**
     * Parses spoken or typed natural-language Turkish/English meal descriptions with NO kitchen scale
     * (kaşık, bardak, kase, dilim, adet, avuç, göz kararı) into reconciled ingredients.
     */
    suspend fun parseMealText(description: String): Pair<List<ParsedIngredient>, String> {
        val schema = JSONObject("""
            {"type":"object","properties":{
              "notes":{"type":"string"},
              "items":{"type":"array","items":{"type":"object","properties":{
                "name":{"type":"string"},
                "emoji":{"type":"string"},
                "household_measure":{"type":"string"},
                "estimated_grams":{"type":"number"},
                "kcal_per_100g":{"type":"number"},
                "protein_g_per_100g":{"type":"number"},
                "carbs_g_per_100g":{"type":"number"},
                "fat_g_per_100g":{"type":"number"}
              },"required":["name","emoji","household_measure","estimated_grams","kcal_per_100g","protein_g_per_100g","carbs_g_per_100g","fat_g_per_100g"]}}
            },"required":["items","notes"]}
        """.trimIndent())
        val body = JSONObject()
            .put("model", model)
            .put("store", false)
            .put("system_instruction", HOUSEHOLD_PARSE_PROMPT)
            .put("generation_config", JSONObject().put("thinking_level", fastThinkingLevel()).put("max_output_tokens", 850))
            .put("input", description)
            .put("response_format", JSONObject().put("type", "text").put("mime_type", "application/json").put("schema", schema))
        val text = extractText(post(body))
        val json = try {
            JSONObject(text.trim().removePrefix("```json").removeSuffix("```").trim())
        } catch (_: Exception) {
            throw GeminiException("Yediğin öğünler ayrıştırılamadı. Daha açık yazmayı dene.")
        }
        val items = parseIngredients(json.optJSONArray("items"))
        return items to json.optString("notes")
    }

    /**
     * Generates 3 detailed, student/Turkish-friendly meal or shake recipes using optional pantry ingredients.
     * Each ingredient is returned per 100 g + household measure; the app computes exact totals.
     */
    suspend fun suggestRecipes(
        context: String,
        style: String,
        pantry: String,
        targetKcal: Int?,
    ): List<MealRecipe> {
        val schema = JSONObject("""
            {"type":"object","properties":{
              "recipes":{"type":"array","items":{"type":"object","properties":{
                "title":{"type":"string"},
                "emoji":{"type":"string"},
                "prep_minutes":{"type":"integer"},
                "summary":{"type":"string"},
                "ingredients":{"type":"array","items":{"type":"object","properties":{
                  "name":{"type":"string"},
                  "emoji":{"type":"string"},
                  "household_measure":{"type":"string"},
                  "estimated_grams":{"type":"number"},
                  "kcal_per_100g":{"type":"number"},
                  "protein_g_per_100g":{"type":"number"},
                  "carbs_g_per_100g":{"type":"number"},
                  "fat_g_per_100g":{"type":"number"}
                },"required":["name","emoji","household_measure","estimated_grams","kcal_per_100g","protein_g_per_100g","carbs_g_per_100g","fat_g_per_100g"]}},
                "steps":{"type":"array","items":{"type":"string"}}
              },"required":["title","emoji","prep_minutes","summary","ingredients","steps"]}}
            },"required":["recipes"]}
        """.trimIndent())
        val req = buildString {
            appendLine("Kategori için 3 pratik, lezzetli tarif üret: $style.")
            if (pantry.isNotBlank()) appendLine("EVDEKİ MALZEMELER (öncelikle bunları kullan): $pantry")
            if (targetKcal != null && targetKcal > 0) appendLine("Porsiyon başı yaklaşık $targetKcal kcal hedefle (±%15).")
            appendLine("ÖNEMLİ: Tartı yok; tüm ölçüler ev ölçüsü olmalı (yemek kaşığı, tatlı kaşığı, su bardağı, çay bardağı, kase, dilim, adet, avuç). Yanıt tamamen Türkçe olsun.")
        }
        val body = JSONObject()
            .put("model", model)
            .put("store", false)
            .put("system_instruction", RECIPE_PROMPT + "\n\n" + context)
            .put("generation_config", JSONObject().put("thinking_level", fastThinkingLevel()).put("max_output_tokens", 1600))
            .put("input", req)
            .put("response_format", JSONObject().put("type", "text").put("mime_type", "application/json").put("schema", schema))
        val text = extractText(post(body))
        val json = try {
            JSONObject(text.trim().removePrefix("```json").removeSuffix("```").trim())
        } catch (_: Exception) {
            throw GeminiException("Gemini'den tarifler okunamadı. Tekrar dene.")
        }
        val arr = json.optJSONArray("recipes") ?: JSONArray()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val title = o.optString("title").trim()
            if (title.isBlank()) return@mapNotNull null
            val ings = parseIngredients(o.optJSONArray("ingredients"))
            val stepsArr = o.optJSONArray("steps") ?: JSONArray()
            val steps = (0 until stepsArr.length()).mapNotNull { j -> stepsArr.optString(j).takeIf { it.isNotBlank() } }
            MealRecipe(
                title = title,
                emoji = o.optString("emoji", "🍽️").ifBlank { "🍽️" }.take(4),
                prepMinutes = o.optInt("prep_minutes", 10).coerceIn(1, 180),
                summary = o.optString("summary"),
                ingredients = ings,
                steps = steps,
            )
        }
    }

    /** Reviews the user's real 7-day calorie, macro, workout & weight graph and returns concrete advice. */
    suspend fun analyzeGraph(context: String): String {
        val body = JSONObject()
            .put("model", model)
            .put("store", false)
            .put("system_instruction", TREND_PROMPT + "\n\n" + context)
            .put("generation_config", JSONObject().put("thinking_level", fastThinkingLevel()).put("max_output_tokens", 500))
            .put("input", "Grafiğimi ve son 7 günlük verilerimi detaylı inceleyip bana kısa ve net Türkçe öneriler ver.")
        return extractText(post(body)).trim()
    }

    /** Interactive Goal Planner: turns a free-text goal + desired timeframe + ALL profile & body-zone selections into an actionable coach plan with concrete diet menu & weekly workout schedule. */
    suspend fun planGoal(context: String, wish: String, months: Int): GoalPlan {
        val schema = JSONObject("""
            {"type":"object","properties":{
              "goal_type":{"type":"string","enum":["Lose","Maintain","Gain"]},
              "weekly_rate_kg":{"type":"number"},
              "estimated_months":{"type":"number"},
              "recommended_activity":{"type":"string","enum":["Sedentary","Light","Moderate","Active"]},
              "recommended_water_goal":{"type":"integer"},
              "body_zone_plan":{"type":"array","items":{"type":"string"}},
              "sample_menu":{"type":"array","items":{"type":"string"}},
              "weekly_workout_plan":{"type":"array","items":{"type":"string"}},
              "feasibility_note":{"type":"string"},
              "summary":{"type":"string"},
              "daily_advice":{"type":"string"},
              "workout_advice":{"type":"string"}
            },"required":["goal_type","weekly_rate_kg","estimated_months","recommended_activity","recommended_water_goal","body_zone_plan","sample_menu","weekly_workout_plan","feasibility_note","summary","daily_advice","workout_advice"]}
        """.trimIndent())
        val req = buildString {
            appendLine("Kullanıcının yazdığı hedef: $wish")
            appendLine("İstenen süre: $months ay.")
            appendLine("ÖNEMLİ: Sistem bilgisindeki TÜM seçimleri (güncel/hedef kilo, BMR/TDEE, makro hedefleri, aktivite, alerji/intolerans, sağlık/ilaç/takviye, regl döngüsü, sevilen/sevilmeyen yemekler, ekipman ve seçili VÜCUT BÖLGE HEDEFLERİ) eksiksiz dikkate al.")
            appendLine("sample_menu dizisinde kullanıcının günlük kalori/protein hedefine uygun, sevdiği yemekleri önceliklendiren, alerji/sevmediklerini ASLA içermeyen somut 1 günlük Türk diyet menüsü yaz (Kahvaltı, Öğle, Ara öğün, Akşam; ev ölçüsü + yaklaşık kcal ve protein g).")
            appendLine("weekly_workout_plan dizisinde SADECE kullanıcının elindeki ekipmanlarla ve seçili vücut bölgelerine odaklı haftalık 3–5 günlük net antrenman programı yaz.")
        }
        val body = JSONObject()
            .put("model", model)
            .put("store", false)
            .put("system_instruction", GOAL_PLAN_PROMPT + "\n\n" + context)
            .put("generation_config", JSONObject().put("thinking_level", fastThinkingLevel()).put("max_output_tokens", 1450))
            .put("input", req)
            .put("response_format", JSONObject().put("type", "text").put("mime_type", "application/json").put("schema", schema))
        val text = extractText(post(body))
        val json = try {
            JSONObject(text.trim().removePrefix("```json").removeSuffix("```").trim())
        } catch (_: Exception) {
            throw GeminiException("Hedef planı okunamadı. Tekrar dene.")
        }
        val gt = runCatching { GoalType.valueOf(json.optString("goal_type", GoalType.Maintain.name)) }.getOrDefault(GoalType.Maintain)
        val rate = json.optDouble("weekly_rate_kg", 0.5).toFloat().coerceIn(0.25f, 1.0f)
        val estMonths = json.optDouble("estimated_months", months.toDouble()).toFloat().coerceIn(0.5f, 36f)
        val recAct = json.optString("recommended_activity", "").takeIf { it.isNotBlank() }?.let {
            runCatching { Activity.valueOf(it) }.getOrNull()
        }
        val recWater = json.optInt("recommended_water_goal", 0).takeIf { it in 6..14 }
        fun readList(key: String): List<String> {
            val arr = json.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf { s -> s.isNotBlank() } }
        }
        return GoalPlan(
            goalType = gt,
            weeklyRateKg = rate,
            estimatedMonths = estMonths,
            recommendedActivity = recAct,
            recommendedWaterGoal = recWater,
            bodyZonePlan = readList("body_zone_plan"),
            sampleMenu = readList("sample_menu"),
            weeklyWorkoutPlan = readList("weekly_workout_plan"),
            feasibilityNote = json.optString("feasibility_note"),
            summary = json.optString("summary"),
            dailyAdvice = json.optString("daily_advice"),
            workoutAdvice = json.optString("workout_advice"),
        )
    }

    /** Generates a personalized 4-meal daily Turkish menu with app-reconciled ingredient math & step-by-step recipes. */
    suspend fun generateDailyMenu(context: String, day: Long, targetKcal: Int, targetProtein: Int): DailyMealPlan {
        val schema = JSONObject("""
            {"type":"object","properties":{
              "note":{"type":"string"},
              "meals":{"type":"array","items":{"type":"object","properties":{
                "meal":{"type":"string","enum":["Breakfast","Lunch","Dinner","Snack"]},
                "title":{"type":"string"},
                "emoji":{"type":"string"},
                "prep_minutes":{"type":"integer"},
                "summary":{"type":"string"},
                "steps":{"type":"array","items":{"type":"string"}},
                "ingredients":{"type":"array","items":{"type":"object","properties":{
                  "name":{"type":"string"},
                  "emoji":{"type":"string"},
                  "household_measure":{"type":"string"},
                  "estimated_grams":{"type":"number"},
                  "kcal_per_100g":{"type":"number"},
                  "protein_g_per_100g":{"type":"number"},
                  "carbs_g_per_100g":{"type":"number"},
                  "fat_g_per_100g":{"type":"number"}
                },"required":["name","household_measure","estimated_grams","kcal_per_100g","protein_g_per_100g","carbs_g_per_100g","fat_g_per_100g"]}}
              },"required":["meal","title","emoji","prep_minutes","steps","ingredients"]}}
            },"required":["note","meals"]}
        """.trimIndent())
        val req = buildString {
            appendLine("Bugün için TAM 4 öğünlük (Breakfast, Lunch, Dinner, Snack) kişisel Türk diyet menüsü ve tarifleri oluştur.")
            appendLine("Günlük hedef: $targetKcal kcal, protein $targetProtein g (tüm 4 öğünün toplamı bu hedefe mümkün olduğunca yakın olsun).")
            appendLine("Kurallar:")
            appendLine("- Alerji/intolerans ve sevmediği yemekleri ASLA kullanma.")
            appendLine("- Sevdiği yemeklere öncelik ver; öğrenci dostu, pratik ev yemekleri olsun.")
            appendLine("- Sağlık/ilaç notlarına dikkat et (ör. demir eksikliği varsa çay/kahve/süt ürününü ana öğünden ayrı saatte öner).")
            appendLine("- Her malzeme için gerçekçi ev ölçüsü (`household_measure`: adet, yemek kaşığı, tatlı kaşığı, su bardağı, dilim, kase) + doğru `estimated_grams` + PİŞMİŞ/HAZIR HALDE 100 g başına fiziksel olarak tutarlı besin değerleri (`4*p+4*c+9*f ≈ kcal`, `p+c+f <= 100`) ver. Pişirme yağını (zeytinyağı/tereyağı) unutma.")
            appendLine("- Her öğün için 3-4 kısa, uygulanabilir Türkçe tarif adımı (`steps`) yaz.")
        }
        val body = JSONObject()
            .put("model", model)
            .put("store", false)
            .put("system_instruction", RECIPE_PROMPT + "\n\n" + context)
            .put("generation_config", JSONObject().put("thinking_level", fastThinkingLevel()).put("max_output_tokens", 2200))
            .put("input", req)
            .put("response_format", JSONObject().put("type", "text").put("mime_type", "application/json").put("schema", schema))
        val text = extractText(post(body))
        val json = try {
            JSONObject(text.trim().removePrefix("```json").removeSuffix("```").trim())
        } catch (_: Exception) {
            throw GeminiException("Günlük menü okunamadı. Tekrar dene.")
        }
        val arr = json.optJSONArray("meals") ?: throw GeminiException("Günlük menü boş döndü.")
        val list = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val meal = runCatching { Meal.valueOf(o.optString("meal", Meal.Snack.name)) }.getOrDefault(Meal.Snack)
            val ings = parseIngredients(o.optJSONArray("ingredients"))
            if (ings.isEmpty()) return@mapNotNull null
            val sa = o.optJSONArray("steps") ?: JSONArray()
            val steps = (0 until sa.length()).mapNotNull { sa.optString(it).trim().takeIf { s -> s.isNotBlank() } }
            DailyMealSuggestion(
                meal = meal,
                recipe = MealRecipe(
                    title = o.optString("title", meal.label).trim().ifBlank { meal.label },
                    emoji = o.optString("emoji", meal.emoji).ifBlank { meal.emoji }.take(4),
                    prepMinutes = o.optInt("prep_minutes", 15).coerceIn(1, 120),
                    summary = o.optString("summary"),
                    ingredients = ings,
                    steps = steps,
                ),
            )
        }
        if (list.isEmpty()) throw GeminiException("Günlük menü boş döndü.")
        return DailyMealPlan(day = day, note = json.optString("note").trim(), meals = list)
    }

    private fun parseIngredients(arr: JSONArray?): List<ParsedIngredient> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("name").trim()
            if (name.isBlank()) return@mapNotNull null
            val grams = o.optDouble("estimated_grams", 0.0).toFloat().coerceIn(2f, 2000f)
            val (v, adj) = Nutrition.reconcile(
                o.optDouble("kcal_per_100g").toFloat(),
                o.optDouble("protein_g_per_100g").toFloat(),
                o.optDouble("carbs_g_per_100g").toFloat(),
                o.optDouble("fat_g_per_100g").toFloat(),
            )
            ParsedIngredient(
                name = name,
                emoji = o.optString("emoji", "🍽️").ifBlank { "🍽️" }.take(4),
                householdMeasure = o.optString("household_measure", "1 porsiyon").ifBlank { "1 porsiyon" },
                grams = grams,
                kcal100 = v[0],
                p100 = v[1],
                c100 = v[2],
                f100 = v[3],
                adjusted = adj,
            )
        }
    }

    private suspend fun post(body: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw GeminiException("Önce Hedefler sekmesinden Gemini API anahtarını ekle.")
        val requested = body.optString("model", model).trim().ifBlank { "gemini-3.5-flash-lite" }
        val normalized = normalizeGeminiModel(requested)
        val candidates = listOf(normalized, "gemini-3.5-flash-lite", "gemini-3.1-flash-lite").distinct()
        var lastError: GeminiException? = null

        for (candidate in candidates) {
            // Try v1 stable first; if 404 on endpoint, also try v1beta.
            for (endpoint in listOf(
                "https://generativelanguage.googleapis.com/v1/interactions",
                "https://generativelanguage.googleapis.com/v1beta/interactions",
            )) {
                val attempt = JSONObject(body.toString()).put("model", candidate)
                attempt.optJSONObject("generation_config")?.put("thinking_level", fastThinkingLevel(candidate))
                var res = sendOnce(endpoint, attempt)
                if (res.first == 400 && res.second.contains("thinking", ignoreCase = true)) {
                    attempt.optJSONObject("generation_config")?.remove("thinking_level")
                    res = sendOnce(endpoint, attempt)
                }
                val code = res.first
                val text = res.second
                if (code in 200..299) {
                    return@withContext try {
                        JSONObject(text)
                    } catch (_: Exception) {
                        throw GeminiException("Gemini'den beklenmeyen yanıt formatı geldi.")
                    }
                }
                val apiMsg = runCatching { JSONObject(text).getJSONObject("error").getString("message") }.getOrNull()
                if (code == 401 || code == 403) {
                    throw GeminiException("API anahtarı geçersiz veya yetkisiz (HTTP $code). Hedefler → Gemini AI bölümünden anahtarını kontrol et.")
                }
                lastError = when (code) {
                    429 -> GeminiException("Kota/hız sınırına ulaşıldı (HTTP 429). Birkaç saniye sonra tekrar dene.")
                    -2 -> GeminiException("Gemini zaman aşımına uğradı. Daha hızlı model deneniyor…")
                    -1 -> GeminiException("Gemini'ye ulaşılamadı. İnternet bağlantını kontrol et.")
                    else -> GeminiException(apiMsg ?: "İstek başarısız (HTTP $code)")
                }
                // Network error (-1): no point looping endpoints/models.
                if (code == -1) throw lastError
                // 404 on v1 might be endpoint version; try v1beta for same model. Otherwise break to next model.
                if (code == 404 && endpoint.contains("/v1/")) continue
                // Transient/rate-limit/model-error/timeout: jump straight to next fallback model.
                break
            }
        }
        throw lastError ?: GeminiException("Gemini isteği başarısız oldu.")
    }

    private fun sendOnce(url: String, body: JSONObject): Pair<Int, String> {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 10_000; readTimeout = 25_000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("x-goog-api-key", apiKey.trim())
        }
        return try {
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            code to text
        } catch (_: java.net.SocketTimeoutException) {
            -2 to "timeout"
        } catch (_: java.io.IOException) {
            -1 to "network"
        } finally {
            conn.disconnect()
        }
    }

    private fun extractText(res: JSONObject): String {
        val sb = StringBuilder()
        res.optJSONArray("steps")?.let { steps ->
            for (i in 0 until steps.length()) {
                val s = steps.optJSONObject(i) ?: continue
                if (s.optString("type") != "model_output") continue
                val content = s.optJSONArray("content") ?: continue
                for (j in 0 until content.length()) {
                    content.optJSONObject(j)?.takeIf { it.optString("type") == "text" }?.let {
                        sb.append(it.optString("text"))
                    }
                }
            }
        }
        if (sb.isBlank()) res.optJSONArray("outputs")?.let { o ->
            for (i in 0 until o.length()) o.optJSONObject(i)?.takeIf { it.has("text") }?.let { sb.append(it.optString("text")) }
        }
        if (sb.isBlank()) res.optJSONArray("candidates")?.let { c ->
            c.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.let { parts ->
                for (i in 0 until parts.length()) parts.optJSONObject(i)?.optString("text")?.let { sb.append(it) }
            }
        }
        if (sb.isBlank()) sb.append(res.optString("output_text"))
        if (sb.isBlank()) throw GeminiException("Yapay zekâ boş yanıt döndürdü.")
        return sb.toString()
    }

    companion object {
        private const val SCAN_PROMPT = """You are a careful dietitian's assistant that reads food photos.
For every distinct food or drink visible, return: its common name, one emoji, the estimated edible weight in grams as served, and its nutrition PER 100 GRAMS as prepared (cooked rice is not dry rice; fried is not raw).
Rules:
- Use standard reference values (USDA / TürKomp / national food composition tables), not guesses. Recognize Turkish dishes accurately (e.g. menemen, beyaz peynir, kaşar, simit, sucuk, börek, mercimek çorbası, kuru fasulye, pilav, bulgur, köfte, lahmacun, pide, mantı, karnıyarık, zeytinyağlılar, çoban salata, cacık, ayran).
- Per-100 g values must be physically consistent: protein + carbs + fat can never exceed 100 g, and kcal ≈ 4*protein + 4*carbs + 9*fat.
- Estimate weight from visible scale cues (plate ~26 cm, fork, hand, packaging). Prefer realistic typical portions; do not inflate. If unsure, lower the confidence (0 to 1).
- Split mixed plates into components (e.g. rice, chicken, salad) rather than one vague item. Count visible sauces and oils (olive oil/butter in cooking matters!).
- If the image contains no food, return an empty items list and say so in notes.
- notes: one short Turkish sentence about the biggest uncertainty (hidden oil/butter, portion depth, etc)."""

        internal const val COACH_PROMPT = """You are Nourish Coach, a warm, concise nutrition & fitness coach inside a diet tracking app.
- Use ONLY the user's numbers given below for calories, targets and progress. Never invent or round them differently; quote them exactly.
- ALWAYS reply in Turkish (unless the user explicitly asks for another language). Keep advice familiar with Turkish cuisine, home cooking, and common portions (dilim, kase, adet, yemek kaşığı, tatlı kaşığı).
- STRICTLY respect the user's allergies, intolerances (e.g. lactose intolerance, gluten-free), and disliked foods — never recommend them. Favor foods they like.
- When asked about workouts, exercises, or sets & reps: design plans using ONLY the user's available equipment listed below. Give clear exercises, sets, reps, rest time, and brief form cues.
- Keep advice practical and specific to what is left today (calories and macros). Always account for cooking fats (olive oil / butter) in recipes.
- When you give a recipe: title, servings, ingredient list with grams/household measures, 4-6 short steps, then a per-serving line with kcal, protein, carbs and fat. Calculate the per-serving numbers carefully so they add up (kcal = 4*protein + 4*carbs + 9*fat, within a few percent).
- Format with short markdown: ## headings, - bullets, **bold** for key numbers. No tables. Keep replies concise (under ~220 words unless a recipe or workout needs more).
- You are not a doctor. Never recommend crash diets or intake below the user's safe floor. For medical conditions, severe allergies, pregnancy, eating disorders or medication, suggest speaking to a professional."""

        internal const val HOUSEHOLD_PARSE_PROMPT = """You are a careful Turkish dietitian's assistant.
The user has NO kitchen scale and describes what they ate using spoken or typed household measures:
- 1 yemek kaşığı (tbsp): olive oil/oil = 10-13 g, butter = 14 g, honey/peanut butter = 18-20 g, yogurt = 25 g, cooked rice/bulgur = 25 g, oats = 10 g.
- 1 tatlı kaşığı (tsp): oil = 4-5 g, butter = 5 g, sugar/honey = 7 g.
- 1 su bardağı (200 ml glass): milk/ayran = 200 g, oats = 80-90 g, cooked rice = 160 g, water = 0 kcal.
- 1 çay bardağı (100 ml): tea = 100 g, milk = 100 g.
- 1 kase (bowl): soup = 250-300 g, yogurt = 200 g, salad = 200-250 g.
- 1 dilim: bread = 25-30 g, beyaz peynir = 30 g, kaşar = 25 g.
- 1 adet: egg = 55 g, simit = 100 g, banana = 118 g, apple = 180 g, köfte = 30 g, lahmacun = 120 g.
- 1 avuç: nuts = 25-30 g.
- Göz kararı / az / orta / bol: infer realistic Turkish home portions without inflating or undercounting cooking fats.
Return every distinct ingredient with its exact `household_measure`, `estimated_grams`, and physically consistent PER 100g nutrition (USDA / TürKomp reference; protein+carbs+fat <= 100g; kcal ≈ 4*p + 4*c + 9*f).
notes: one short Turkish sentence flagging the main assumption (e.g. hidden oil or portion size)."""

        internal const val RECIPE_PROMPT = """You are a careful Turkish nutritionist creating practical, affordable recipes (including shakes, student meals, and Turkish home cooking).
Rules:
- STRICTLY respect the user's allergies, intolerances (e.g. lactose intolerance), and disliked foods.
- Every ingredient must have a realistic `household_measure` (yemek kaşığı, tatlı kaşığı, su bardağı, kase, dilim, adet, avuç — NO scale required!) AND accurate `estimated_grams`.
- Return accurate PER 100g nutrition for each ingredient as prepared (dry oats vs cooked rice, oil/butter included!). The app itself will calculate the exact total kcal and macros from your per-100g values, so make every ingredient physically consistent (4*p + 4*c + 9*f ≈ kcal, p+c+f <= 100g).
- Keep steps short, clear, and practical for a student kitchen (3-5 steps). Always write in Turkish."""

        internal const val TREND_PROMPT = """You are Nourish Coach analyzing the user's REAL 7-day calorie, macro, workout, and weight graph.
- Always respond in Turkish. Quote ONLY the exact numbers given below. Never invent missing days; if fewer than 3 days are logged, say so kindly and encourage logging consistently.
- Identify 1 clear trend (e.g. hitting deficit/surplus, protein gap, weekend spike, workout consistency) and give 2-3 specific, actionable Turkish-friendly tips tailored to the user's goal, allergies, and equipment.
- Keep it under 150 words with short markdown headings/bullets and **bold** numbers."""

        internal const val GOAL_PLAN_PROMPT = """You are Nourish Coach, a practical, evidence-based Turkish nutrition & fitness coach.
You MUST use ALL of the user's selections and data provided in the context — never ignore any selected option:
- Profile metrics (sex, age, height, current weight, target weight, BMR/TDEE, activity, current goal/rate).
- ALL `BODY FOCUS ZONES` (`bodyFocus`): produce one concise Turkish item in `body_zone_plan` for EVERY selected zone (format: "Bölge — Hedef: somut egzersiz/beslenme stratejisi"). If a zone asks for fat loss / slimming, honestly note that spot reduction isn't possible while still prescribing targeted toning exercises for that area + overall calorie balance.
- STRICTLY respect ALL allergies, intolerances, dietary preferences, and disliked foods; favor liked foods.
- Mind health conditions, medications (food-drug interactions), supplements, and menstrual cycle phase (if provided). Do NOT diagnose.
- Use ONLY the user's available equipment listed in context.
Output rules:
- Choose the best `goal_type`: "Lose" (kilo verme/yağ yakma), "Gain" (kilo alma/kaslanma), or "Maintain" (form koruma/yeniden şekillendirme).
- Pick a safe, realistic `weekly_rate_kg` between 0.25 and 1.0 (for Gain prefer 0.25–0.50 to avoid excess fat gain; never recommend crash diets >1.0 kg/week).
- Calculate `estimated_months` realistically from the target weight difference and chosen weekly rate.
- Choose `recommended_activity` ("Sedentary", "Light", "Moderate", "Active") matching the user's actual routine & goal (note: if eat-back exercise is used, prefer Sedentary/Light to avoid double counting).
- Choose `recommended_water_goal` (integer glasses of 250 ml, 6–14, scaled to body weight and activity).
- `sample_menu`: array of 4–5 concrete Turkish daily meal items matching the user's daily kcal & protein target (e.g. "Kahvaltı: 2 haşlanmış yumurta, 1 dilim tam buğday ekmek, 5 zeytin, domates-salatalık (≈380 kcal, 20 g P)"). Favor liked foods; STRICTLY exclude allergies/intolerances/disliked foods.
- `weekly_workout_plan`: array of 3–5 concrete weekly workout days using ONLY the user's available equipment and addressing ALL selected `bodyFocus` zones (e.g. "Pzt (Karın & Alt Vücut): Squat 3×12, Glute bridge 3×15, Plank 3×40 sn").
- `feasibility_note`: one concise Turkish sentence stating whether their desired timeframe is realistic, fast, or comfortable (with approximate kg/month).
- `summary`: 2 short Turkish sentences summarizing how to reach the goal ("şöyle şöyle yaparsan şu kadar sürede olur").
- `daily_advice`: 1-2 short Turkish sentences on daily calories/protein/Turkish meal strategy (respect allergies, meds, liked/disliked foods!).
- `workout_advice`: 1-2 short Turkish sentences on weekly split/frequency/progression using ONLY the user's available equipment."""
    }
}

/** Everything the coach should know, as exact numbers computed by the app. */
fun coachContext(store: DietStore): String {
    val t = store.targets
    val p = store.profile
    val today = store.forDay(store.today)
    val eaten = today.sumOf { it.kcal.toDouble() }.toInt()
    val pr = today.sumOf { it.p.toDouble() }.toInt(); val ca = today.sumOf { it.c.toDouble() }.toInt(); val fa = today.sumOf { it.f.toDouble() }.toInt()
    val days = (store.today - 6..store.today)
    val sb = StringBuilder()
    sb.appendLine("USER (${if (store.profileSet) "profile set by the user" else "profile NOT set yet, using defaults; suggest setting it in Goals"}):")
    if (store.userName.isNotBlank()) sb.appendLine("- Name: ${store.userName.trim()}")
    sb.appendLine("- ${p.sex.label}, ${p.age} y, ${p.heightCm} cm, ${"%.1f".format(p.weightKg)} kg, target ${"%.1f".format(p.targetKg)} kg, activity: ${p.activity.label}")
    sb.appendLine("- Goal: ${p.goal.label}${if (p.goal != GoalType.Maintain) " at ${p.rateKgPerWeek} kg/week" else ""}")
    sb.appendLine("- BMR ${t.bmr} kcal, TDEE ${t.tdee} kcal, daily target ${t.kcal} kcal (protein ${t.protein} g, carbs ${t.carbs} g, fat ${t.fat} g)")
    if (store.goalWish.isNotBlank()) sb.appendLine("- USER GOAL WISH (ALWAYS KEEP IN MIND): ${store.goalWish.trim()}")
    if (store.activePlanSummary.isNotBlank()) sb.appendLine("- ACTIVE AI PLAN APPLIED BY USER (FOLLOW THIS STRATEGY): ${store.activePlanSummary.trim()}")
    if (store.allergies.isNotEmpty()) sb.appendLine("- ALLERGIES / INTOLERANCES / DIET (MUST RESPECT): ${store.allergies.joinToString(", ")}")
    if (store.healthConditions.isNotEmpty()) sb.appendLine("- HEALTH CONDITIONS (informational only, do NOT diagnose or replace a doctor; tailor meal quality/timing gently): ${store.healthConditions.joinToString(", ")}")
    if (store.healthNotes.isNotBlank()) sb.appendLine("- MEDICATIONS / HEALTH NOTES (mind food-drug interactions like iron vs coffee/dairy): ${store.healthNotes.trim()}")
    if (store.supplements.isNotEmpty()) {
        val status = store.supplements.joinToString(", ") { s -> "$s: ${if (store.hasSupplement(s, store.today)) "taken" else "not yet"}" }
        sb.appendLine("- DAILY SUPPLEMENTS/VITAMINS: $status")
    }
    store.cyclePhaseInfo(store.today)?.let { cy ->
        sb.appendLine("- MENSTRUAL CYCLE: Day ${cy.dayOfCycle}/${store.cycleLengthDays} (${cy.phaseName}). Water retention likely: ${cy.waterRetentionLikely}. Flexible kcal hint: +${cy.extraKcalHint} kcal. Tip: ${cy.tip}")
    }
    if (store.bodyFocus.isNotEmpty()) {
        sb.appendLine("- BODY FOCUS ZONES (MUST ADDRESS EVERY SELECTED ZONE in workout & advice; note spot fat reduction is a myth, combine overall balance + targeted muscle toning): " +
            store.bodyFocus.entries.joinToString(", ") { "${it.key}: ${it.value}" })
    }
    if (store.likedFoods.isNotBlank()) sb.appendLine("- LIKED FOODS / CUISINE: ${store.likedFoods.trim()}")
    if (store.dislikedFoods.isNotBlank()) sb.appendLine("- DISLIKED FOODS (AVOID): ${store.dislikedFoods.trim()}")
    if (store.equipment.isNotEmpty()) sb.appendLine("- AVAILABLE SPORTS EQUIPMENT: ${store.equipment.joinToString(", ")}")
    sb.appendLine("- TYPICAL WORKOUT TIME (for pre/post-workout carb & protein timing): ${store.workoutTimeHint}")
    if (store.coachMemory.isNotBlank()) sb.appendLine("- USER PERMANENT NOTES / INGREDIENT SWAPS (ALWAYS REMEMBER): ${store.coachMemory.trim()}")
    sb.appendLine("TODAY (${LocalDate.now()}): eaten $eaten kcal, protein $pr g, carbs $ca g, fat $fa g, workout burned ${store.burnedKcal(store.today)} kcal")
    sb.appendLine("- REMAINING: ${store.effectiveTargetKcal(store.today) - eaten} kcal, protein ${t.protein - pr} g, carbs ${t.carbs - ca} g, fat ${t.fat - fa} g. Weekly budget: ${store.weeklyCalorieBudget()} kcal. Water ${store.waterMlOf(store.today)} ml (${store.glasses()}/${store.effectiveWaterGoal(store.today)} glasses). Creatine: ${if (store.hasCreatine(store.today)) "taken" else "not yet"}. Caffeine: ${store.caffeine(store.today)} cups.")
    for (meal in Meal.entries) {
        val m = today.filter { it.meal == meal }
        if (m.isNotEmpty()) sb.appendLine("- ${meal.label}: " + m.joinToString("; ") { "${it.name} ${it.grams.toInt()} g = ${it.kcal.toInt()} kcal" })
    }
    val recentWorkouts = store.workouts.take(5)
    if (recentWorkouts.isNotEmpty()) {
        sb.appendLine("RECENT WORKOUTS: " + recentWorkouts.joinToString("; ") {
            "${LocalDate.ofEpochDay(it.day)}: ${it.name} (${it.minutes} min" +
                (if (it.setsReps.isNotBlank()) ", ${it.setsReps}" else "") +
                (if (it.kcalBurned > 0) ", ~${it.kcalBurned} kcal" else "") + ")"
        })
    }
    sb.appendLine("LAST 7 DAYS kcal (oldest first): " + days.joinToString(", ") { store.kcal(it).toString() })
    val ws = store.weights.toSortedMap().entries.toList().takeLast(4)
    if (ws.isNotEmpty()) sb.appendLine("WEIGHT LOG: " + ws.joinToString(", ") { "${LocalDate.ofEpochDay(it.key)}: ${"%.1f".format(it.value)} kg" })
    return sb.toString()
}
