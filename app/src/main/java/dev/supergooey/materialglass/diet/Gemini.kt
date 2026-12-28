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

/** One food the model found in a photo, per 100 g, with its estimated weight. */
data class ScanItem(
    val name: String, val emoji: String, var grams: Float,
    val kcal100: Float, val p100: Float, val c100: Float, val f100: Float,
    val confidence: Float, val kcalAdjusted: Boolean,
)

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
            .put("generation_config", JSONObject().put("thinking_level", "low"))
            .put("input", JSONArray()
                .put(JSONObject().put("type", "image").put("mime_type", "image/jpeg").put("data", Base64.encodeToString(jpeg, Base64.NO_WRAP)))
                .put(JSONObject().put("type", "text").put("text", "List every food and drink in this photo.")))
            .put("response_format", JSONObject().put("type", "text").put("mime_type", "application/json").put("schema", schema))
        val text = extractText(post(body))
        val json = try { JSONObject(text.trim().removePrefix("```json").removeSuffix("```").trim()) } catch (e: Exception) { throw GeminiException("The AI's answer wasn't readable. Try again.") }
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

    /** One coach turn. The interaction id carries the conversation; the context is re-sent each turn. */
    suspend fun chat(context: String, message: String, previousId: String?): Pair<String, String?> {
        val body = JSONObject()
            .put("model", model)
            .put("store", true)
            .put("system_instruction", COACH_PROMPT + "\n\n" + context)
            .put("generation_config", JSONObject().put("thinking_level", "low").put("max_output_tokens", 900))
            .put("input", message)
        if (previousId != null) body.put("previous_interaction_id", previousId)
        val res = post(body)
        return extractText(res).trim() to res.optString("id").takeIf { it.isNotBlank() }
    }

    private suspend fun post(body: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw GeminiException("Add your Gemini API key in Goals first.")
        val conn = (URL("https://generativelanguage.googleapis.com/v1beta/interactions").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 15_000; readTimeout = 45_000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Api-Revision", "2026-05-20")
            setRequestProperty("x-goog-api-key", apiKey.trim())
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(text).getJSONObject("error").getString("message") }.getOrNull()
                throw GeminiException(msg ?: "Request failed (HTTP $code)")
            }
            try { JSONObject(text) } catch (_: Exception) {
                throw GeminiException("Unexpected response format from Gemini.")
            }
        } catch (e: GeminiException) { throw e
        } catch (_: java.net.SocketTimeoutException) { throw GeminiException("Gemini timed out. Check your connection or switch to Gemini Nano.")
        } catch (_: java.io.IOException) { throw GeminiException("Couldn't reach Gemini. Check your connection.")
        } finally { conn.disconnect() }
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
        if (sb.isBlank()) throw GeminiException("The AI returned an empty answer.")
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
- notes: one short sentence about the biggest uncertainty (hidden oil/butter, portion depth, etc)."""

        internal const val COACH_PROMPT = """You are Nourish Coach, a warm, concise nutrition & fitness coach inside a diet tracking app.
- Use ONLY the user's numbers given below for calories, targets and progress. Never invent or round them differently; quote them exactly.
- Reply in the same language the user writes in (English or Turkish). Keep advice familiar with Turkish cuisine, home cooking, and common portions (dilim, kase, adet, yemek kaşığı, tatlı kaşığı), while remaining globally helpful.
- STRICTLY respect the user's allergies, intolerances (e.g. lactose intolerance, gluten-free), and disliked foods — never recommend them. Favor foods they like.
- When asked about workouts, exercises, or sets & reps: design plans using ONLY the user's available equipment listed below. Give clear exercises, sets, reps, rest time, and brief form cues.
- Keep advice practical and specific to what is left today (calories and macros). Always account for cooking fats (olive oil / butter) in recipes.
- When you give a recipe: title, servings, ingredient list with grams, 4-6 short steps, then a per-serving line with kcal, protein, carbs and fat. Calculate the per-serving numbers carefully so they add up (kcal = 4*protein + 4*carbs + 9*fat, within a few percent).
- Format with short markdown: ## headings, - bullets, **bold** for key numbers. No tables. Keep replies under about 250 words unless a recipe or workout needs more.
- You are not a doctor. Never recommend crash diets or intake below the user's safe floor. For medical conditions, severe allergies, pregnancy, eating disorders or medication, suggest speaking to a professional."""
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
    sb.appendLine("- ${p.sex.label}, ${p.age} y, ${p.heightCm} cm, ${"%.1f".format(p.weightKg)} kg, target ${"%.1f".format(p.targetKg)} kg, activity: ${p.activity.label}")
    sb.appendLine("- Goal: ${p.goal.label}${if (p.goal != GoalType.Maintain) " at ${p.rateKgPerWeek} kg/week" else ""}")
    sb.appendLine("- BMR ${t.bmr} kcal, TDEE ${t.tdee} kcal, daily target ${t.kcal} kcal (protein ${t.protein} g, carbs ${t.carbs} g, fat ${t.fat} g)")
    if (store.allergies.isNotEmpty()) sb.appendLine("- ALLERGIES / INTOLERANCES / DIET (MUST RESPECT): ${store.allergies.joinToString(", ")}")
    if (store.likedFoods.isNotBlank()) sb.appendLine("- LIKED FOODS / CUISINE: ${store.likedFoods.trim()}")
    if (store.dislikedFoods.isNotBlank()) sb.appendLine("- DISLIKED FOODS (AVOID): ${store.dislikedFoods.trim()}")
    if (store.equipment.isNotEmpty()) sb.appendLine("- AVAILABLE SPORTS EQUIPMENT: ${store.equipment.joinToString(", ")}")
    sb.appendLine("TODAY (${LocalDate.now()}): eaten $eaten kcal, protein $pr g, carbs $ca g, fat $fa g, workout burned ${store.burnedKcal(store.today)} kcal")
    sb.appendLine("- REMAINING: ${t.kcal - eaten} kcal, protein ${t.protein - pr} g, carbs ${t.carbs - ca} g, fat ${t.fat - fa} g. Water ${store.glasses()}/${store.waterGoal} glasses.")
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
