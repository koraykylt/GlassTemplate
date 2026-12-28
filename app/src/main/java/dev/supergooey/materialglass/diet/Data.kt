package dev.supergooey.materialglass.diet

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlin.random.Random

enum class Meal(val label: String, val emoji: String) {
    Breakfast("Breakfast", "🍳"), Lunch("Lunch", "🥗"), Dinner("Dinner", "🍝"), Snack("Snack", "🍎");

    companion object {
        /** The meal that fits the hour, to preselect when adding. */
        fun forNow(hour: Int = java.time.LocalTime.now().hour) = when (hour) {
            in 4..10 -> Breakfast
            in 11..15 -> Lunch
            in 16..21 -> Dinner
            else -> Snack
        }
    }
}

/** A food with its nutrition per 100 g, so any portion in grams is exact arithmetic. */
data class Food(
    val name: String, val emoji: String, val servingLabel: String, val servingGrams: Float,
    val kcal100: Float, val p100: Float, val c100: Float, val f100: Float,
)

/** One diary line: totals are for the whole portion and kept as floats; rounding happens only when shown. */
data class Entry(
    val id: Long, val day: Long, val meal: Meal, val name: String, val emoji: String, val grams: Float,
    val kcal: Float, val p: Float, val c: Float, val f: Float, val source: String = "db",
)

/** A serving's label values, turned into per-100 g. */
private fun food(name: String, emoji: String, label: String, grams: Float, kcal: Int, p: Int, c: Int, f: Int): Food {
    val k = 100f / grams
    return Food(name, emoji, label, grams, kcal * k, p * k, c * k, f * k)
}

val FoodDb = listOf(
    food("Oatmeal with berries", "🥣", "1 bowl", 240f, 310, 11, 52, 6),
    food("Scrambled eggs", "🍳", "2 eggs", 120f, 190, 13, 2, 14),
    food("Greek yogurt", "🥛", "170 g pot", 170f, 130, 17, 6, 4),
    food("Avocado toast", "🥑", "1 slice", 100f, 280, 7, 27, 17),
    food("Banana", "🍌", "1 medium", 118f, 105, 1, 27, 0),
    food("Apple", "🍎", "1 medium", 182f, 95, 0, 25, 0),
    food("Almonds", "🌰", "a handful", 28f, 165, 6, 6, 14),
    food("Protein shake", "🥤", "1 scoop", 35f, 150, 25, 6, 3),
    food("Chicken salad", "🥗", "1 plate", 300f, 420, 38, 18, 22),
    food("Grilled chicken breast", "🍗", "1 breast", 150f, 250, 47, 0, 5),
    food("Brown rice", "🍚", "1 cup", 195f, 215, 5, 45, 2),
    food("Salmon fillet", "🐟", "1 fillet", 150f, 310, 34, 0, 19),
    food("Pasta with tomato sauce", "🍝", "1 plate", 300f, 480, 15, 85, 9),
    food("Veggie burrito bowl", "🌯", "1 bowl", 400f, 540, 20, 78, 16),
    food("Sushi roll", "🍣", "6 pieces", 180f, 300, 12, 48, 6),
    food("Margherita pizza", "🍕", "2 slices", 220f, 540, 22, 66, 20),
    food("Cheeseburger", "🍔", "1 burger", 200f, 520, 28, 40, 28),
    food("Caesar salad", "🥬", "1 bowl", 250f, 330, 9, 14, 27),
    food("Tomato soup", "🍅", "1 bowl", 300f, 160, 4, 28, 4),
    food("Steamed broccoli", "🥦", "1 cup", 90f, 55, 4, 11, 1),
    food("Sweet potato", "🍠", "1 medium", 130f, 115, 2, 27, 0),
    food("Dark chocolate", "🍫", "3 squares", 30f, 170, 2, 13, 12),
    food("Ice cream", "🍨", "1 scoop", 66f, 140, 2, 16, 7),
    food("Latte", "☕", "350 ml", 350f, 150, 8, 13, 6),
    food("Orange juice", "🍊", "250 ml", 250f, 110, 2, 26, 0),
    food("Hummus & carrots", "🥕", "1 pack", 120f, 180, 6, 20, 9),
)

/** Diary, profile and settings: in memory, saved to SharedPreferences on every change. */
class DietStore(context: Context) {
    private val prefs = context.getSharedPreferences("nourish", Context.MODE_PRIVATE)

    val entries = mutableStateListOf<Entry>()
    val water = mutableStateMapOf<Long, Int>()
    val weights = mutableStateMapOf<Long, Float>()
    var profile by mutableStateOf(Profile())
    var profileSet by mutableStateOf(false)
    var waterGoal by mutableIntStateOf(8)

    /** -1 = Material You (the wallpaper's colors); otherwise an index into the fixed accents. */
    var seedIndex by mutableIntStateOf(-1)
    /** 0 = follow the system, 1 = light, 2 = dark. */
    var themeMode by mutableIntStateOf(0)

    var apiKey by mutableStateOf("")
    var model by mutableStateOf("gemini-helium")

    val targets: Targets get() = Nutrition.targets(profile)
    val today: Long get() = LocalDate.now().toEpochDay()

    init {
        val raw = prefs.getString("entries2", null)
        loadSettings()
        if (raw == null) seed() else load(raw)
    }

    fun addPortion(name: String, emoji: String, grams: Float, kcal100: Float, p100: Float, c100: Float, f100: Float, meal: Meal, source: String) {
        val k = grams / 100f
        entries += Entry(System.nanoTime(), today, meal, name, emoji, grams, kcal100 * k, p100 * k, c100 * k, f100 * k, source)
        save()
    }

    fun add(food: Food, grams: Float, meal: Meal) = addPortion(food.name, food.emoji, grams, food.kcal100, food.p100, food.c100, food.f100, meal, "db")

    fun remove(id: Long) { entries.removeAll { it.id == id }; save() }

    fun duplicate(id: Long) {
        val i = entries.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return
        entries.add(i + 1, entries[i].copy(id = System.nanoTime())); save()
    }

    fun doublePortion(id: Long) {
        val i = entries.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return
        val e = entries[i]
        entries[i] = e.copy(grams = e.grams * 2, kcal = e.kcal * 2, p = e.p * 2, c = e.c * 2, f = e.f * 2); save()
    }

    fun glasses(day: Long = today) = water[day] ?: 0
    fun addWater(delta: Int) { water[today] = (glasses() + delta).coerceIn(0, 20); save() }

    fun logWeight(kg: Float) {
        weights[today] = kg
        profile = profile.copy(weightKg = kg)
        save()
    }

    fun forDay(day: Long) = entries.filter { it.day == day }
    fun kcal(day: Long) = forDay(day).sumOf { it.kcal.toDouble() }.roundToInt()

    fun updateProfile(p: Profile) { profile = p; profileSet = true; save() }

    fun save() {
        prefs.edit()
            .putString("entries2", JSONArray().also { a ->
                entries.forEach { e ->
                    a.put(JSONObject().put("id", e.id).put("day", e.day).put("meal", e.meal.name).put("name", e.name)
                        .put("emoji", e.emoji).put("grams", e.grams.toDouble()).put("kcal", e.kcal.toDouble())
                        .put("p", e.p.toDouble()).put("c", e.c.toDouble()).put("f", e.f.toDouble()).put("source", e.source))
                }
            }.toString())
            .putString("water", JSONObject().also { o -> water.forEach { (d, n) -> o.put(d.toString(), n) } }.toString())
            .putString("weights", JSONObject().also { o -> weights.forEach { (d, w) -> o.put(d.toString(), w.toDouble()) } }.toString())
            .putString("sex", profile.sex.name).putInt("age", profile.age).putInt("height", profile.heightCm)
            .putFloat("weight", profile.weightKg).putFloat("target", profile.targetKg)
            .putString("activity", profile.activity.name).putString("goalType", profile.goal.name).putFloat("rate", profile.rateKgPerWeek)
            .putBoolean("profileSet", profileSet).putInt("waterGoal", waterGoal)
            .putInt("seed", seedIndex).putInt("themeMode", themeMode)
            .putString("apiKey", apiKey).putString("model", model)
            .apply()
    }

    private fun intPref(key: String, default: Int) = runCatching { prefs.getInt(key, default) }.getOrDefault(default)
    private fun floatPref(key: String, default: Float) = runCatching { prefs.getFloat(key, default) }.getOrDefault(default)
    private fun boolPref(key: String, default: Boolean) = runCatching { prefs.getBoolean(key, default) }.getOrDefault(default)
    private fun stringPref(key: String, default: String) = runCatching { prefs.getString(key, default) ?: default }.getOrDefault(default)

    private fun loadSettings() {
        profile = Profile(
            sex = runCatching { Sex.valueOf(stringPref("sex", Sex.Male.name)) }.getOrDefault(Sex.Male),
            age = intPref("age", 30),
            heightCm = intPref("height", 175),
            weightKg = floatPref("weight", 75f),
            targetKg = floatPref("target", 75f),
            activity = runCatching { Activity.valueOf(stringPref("activity", Activity.Moderate.name)) }.getOrDefault(Activity.Moderate),
            goal = runCatching { GoalType.valueOf(stringPref("goalType", GoalType.Maintain.name)) }.getOrDefault(GoalType.Maintain),
            rateKgPerWeek = floatPref("rate", 0.5f),
        )
        profileSet = boolPref("profileSet", false)
        waterGoal = intPref("waterGoal", 8)
        seedIndex = intPref("seed", -1)
        themeMode = intPref("themeMode", 0)
        apiKey = stringPref("apiKey", "")
        model = stringPref("model", "gemini-helium")
    }

    private fun load(raw: String) {
        runCatching {
            JSONArray(raw).let { a ->
                for (i in 0 until a.length()) a.getJSONObject(i).run {
                    entries += Entry(
                        getLong("id"), getLong("day"), Meal.valueOf(getString("meal")), getString("name"), getString("emoji"),
                        getDouble("grams").toFloat(), getDouble("kcal").toFloat(), getDouble("p").toFloat(), getDouble("c").toFloat(),
                        getDouble("f").toFloat(), optString("source", "db"),
                    )
                }
            }
        }
        runCatching {
            JSONObject(stringPref("water", "{}")).let { o -> o.keys().forEach { water[it.toLong()] = o.getInt(it) } }
        }
        runCatching {
            JSONObject(stringPref("weights", "{}")).let { o -> o.keys().forEach { weights[it.toLong()] = o.getDouble(it).toFloat() } }
        }
    }

    /** First launch: a week of plausible history so Insights isn't empty, and a start on today. */
    private fun seed() {
        val rnd = Random(7)
        for (back in 6 downTo 0) {
            val day = today - back
            val meals = if (back == 0) listOf(Meal.Breakfast to 2) else Meal.entries.map { it to (1 + rnd.nextInt(2)) }
            for ((meal, n) in meals) repeat(n) {
                val pool = when (meal) {
                    Meal.Breakfast -> FoodDb.subList(0, 5)
                    Meal.Lunch -> FoodDb.subList(8, 15)
                    Meal.Dinner -> FoodDb.subList(9, 18)
                    Meal.Snack -> FoodDb.subList(4, 8) + FoodDb.subList(21, 26)
                }
                val f = pool.random(rnd)
                val g = f.servingGrams
                entries += Entry(System.nanoTime() + entries.size, day, meal, f.name, f.emoji, g, f.kcal100 * g / 100, f.p100 * g / 100, f.c100 * g / 100, f.f100 * g / 100)
            }
            if (back > 0) water[day] = 4 + rnd.nextInt(5)
        }
        water[today] = 3
        for ((i, w) in listOf(75.6f, 75.3f, 75.1f, 74.8f).withIndex()) weights[today - 21 + i * 7] = w
        save()
    }
}
