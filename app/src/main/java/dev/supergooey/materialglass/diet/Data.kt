package dev.supergooey.materialglass.diet

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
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

data class Food(val name: String, val emoji: String, val serving: String, val kcal: Int, val p: Int, val c: Int, val f: Int)

/** What one entry in the diary holds: totals already scaled by [servings]. */
data class Entry(
    val id: Long, val day: Long, val meal: Meal, val name: String, val emoji: String,
    val serving: String, val servings: Float, val kcal: Int, val p: Int, val c: Int, val f: Int,
)

val FoodDb = listOf(
    Food("Oatmeal with berries", "🥣", "1 bowl", 310, 11, 52, 6),
    Food("Scrambled eggs", "🍳", "2 eggs", 190, 13, 2, 14),
    Food("Greek yogurt", "🥛", "170 g", 130, 17, 6, 4),
    Food("Avocado toast", "🥑", "1 slice", 280, 7, 27, 17),
    Food("Banana", "🍌", "1 medium", 105, 1, 27, 0),
    Food("Apple", "🍎", "1 medium", 95, 0, 25, 0),
    Food("Almonds", "🌰", "28 g", 165, 6, 6, 14),
    Food("Protein shake", "🥤", "1 scoop", 150, 25, 6, 3),
    Food("Chicken salad", "🥗", "1 plate", 420, 38, 18, 22),
    Food("Grilled chicken breast", "🍗", "150 g", 250, 47, 0, 5),
    Food("Brown rice", "🍚", "1 cup", 215, 5, 45, 2),
    Food("Salmon fillet", "🐟", "150 g", 310, 34, 0, 19),
    Food("Pasta with tomato sauce", "🍝", "1 plate", 480, 15, 85, 9),
    Food("Veggie burrito bowl", "🌯", "1 bowl", 540, 20, 78, 16),
    Food("Sushi roll", "🍣", "6 pieces", 300, 12, 48, 6),
    Food("Margherita pizza", "🍕", "2 slices", 540, 22, 66, 20),
    Food("Cheeseburger", "🍔", "1 burger", 520, 28, 40, 28),
    Food("Caesar salad", "🥬", "1 bowl", 330, 9, 14, 27),
    Food("Tomato soup", "🍅", "1 bowl", 160, 4, 28, 4),
    Food("Steamed broccoli", "🥦", "1 cup", 55, 4, 11, 1),
    Food("Sweet potato", "🍠", "1 medium", 115, 2, 27, 0),
    Food("Dark chocolate", "🍫", "30 g", 170, 2, 13, 12),
    Food("Ice cream", "🍨", "1 scoop", 140, 2, 16, 7),
    Food("Latte", "☕", "350 ml", 150, 8, 13, 6),
    Food("Orange juice", "🍊", "250 ml", 110, 2, 26, 0),
    Food("Hummus & carrots", "🥕", "1 snack pack", 180, 6, 20, 9),
)

/** Diary state, kept in memory and saved to SharedPreferences on every change. */
class DietStore(context: Context) {
    private val prefs = context.getSharedPreferences("nourish", Context.MODE_PRIVATE)

    val entries = mutableStateListOf<Entry>()
    val water = mutableStateMapOf<Long, Int>()
    var calorieGoal by mutableIntStateOf(2100)
    var waterGoal by mutableIntStateOf(8)
    var seedIndex by mutableIntStateOf(2)
    var dark by androidx.compose.runtime.mutableStateOf(false)

    val today: Long get() = LocalDate.now().toEpochDay()

    init {
        val raw = prefs.getString("entries", null)
        if (raw == null) seed() else load(raw)
    }

    fun add(food: Food, meal: Meal, servings: Float) {
        entries += Entry(
            System.nanoTime(), today, meal, food.name, food.emoji, food.serving, servings,
            (food.kcal * servings).toInt(), (food.p * servings).toInt(), (food.c * servings).toInt(), (food.f * servings).toInt(),
        )
        save()
    }

    fun remove(id: Long) { entries.removeAll { it.id == id }; save() }

    fun duplicate(id: Long) {
        val i = entries.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return
        entries.add(i + 1, entries[i].copy(id = System.nanoTime())); save()
    }

    fun doublePortion(id: Long) {
        val i = entries.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return
        val e = entries[i]
        entries[i] = e.copy(servings = e.servings * 2, kcal = e.kcal * 2, p = e.p * 2, c = e.c * 2, f = e.f * 2); save()
    }

    fun glasses(day: Long = today) = water[day] ?: 0
    fun addWater(delta: Int) { water[today] = (glasses() + delta).coerceIn(0, 20); save() }

    fun forDay(day: Long) = entries.filter { it.day == day }
    fun kcal(day: Long) = forDay(day).sumOf { it.kcal }

    fun save() {
        prefs.edit()
            .putString("entries", JSONArray().also { a ->
                entries.forEach { e ->
                    a.put(JSONObject().put("id", e.id).put("day", e.day).put("meal", e.meal.name).put("name", e.name)
                        .put("emoji", e.emoji).put("serving", e.serving).put("servings", e.servings.toDouble())
                        .put("kcal", e.kcal).put("p", e.p).put("c", e.c).put("f", e.f))
                }
            }.toString())
            .putString("water", JSONObject().also { o -> water.forEach { (d, n) -> o.put(d.toString(), n) } }.toString())
            .putInt("goal", calorieGoal).putInt("waterGoal", waterGoal)
            .putInt("seed", seedIndex).putBoolean("dark", dark)
            .apply()
    }

    private fun load(raw: String) {
        JSONArray(raw).let { a ->
            for (i in 0 until a.length()) a.getJSONObject(i).run {
                entries += Entry(
                    getLong("id"), getLong("day"), Meal.valueOf(getString("meal")), getString("name"), getString("emoji"),
                    getString("serving"), getDouble("servings").toFloat(), getInt("kcal"), getInt("p"), getInt("c"), getInt("f"),
                )
            }
        }
        JSONObject(prefs.getString("water", "{}")!!).let { o -> o.keys().forEach { water[it.toLong()] = o.getInt(it) } }
        calorieGoal = prefs.getInt("goal", 2100); waterGoal = prefs.getInt("waterGoal", 8)
        seedIndex = prefs.getInt("seed", 2); dark = prefs.getBoolean("dark", false)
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
                entries += Entry(System.nanoTime() + entries.size, day, meal, f.name, f.emoji, f.serving, 1f, f.kcal, f.p, f.c, f.f)
            }
            if (back > 0) water[day] = 4 + rnd.nextInt(5)
        }
        water[today] = 3
        save()
    }
}
