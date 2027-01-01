package dev.supergooey.materialglass.diet

import kotlin.math.roundToInt

enum class Sex(val label: String) { Male("Erkek"), Female("Kadın") }

enum class Activity(val label: String, val factor: Double, val hint: String) {
    Sedentary("Hareketsiz", 1.2, "Masa başı, az egzersiz"),
    Light("Hafif", 1.375, "Haftada 1–3 gün egzersiz"),
    Moderate("Orta", 1.55, "Haftada 3–5 gün egzersiz"),
    Active("Çok aktif", 1.725, "Haftada 6–7 gün yoğun antrenman"),
    Athlete("Sporcu", 1.9, "Fiziksel iş + düzenli antrenman"),
}

enum class GoalType(val label: String) { Lose("Kilo ver"), Maintain("Koru"), Gain("Kilo al / Kaslan") }

data class Profile(
    val sex: Sex = Sex.Male,
    val age: Int = 30,
    val heightCm: Int = 175,
    val weightKg: Float = 75f,
    val targetKg: Float = 75f,
    val activity: Activity = Activity.Moderate,
    val goal: GoalType = GoalType.Maintain,
    /** kg per week to lose or gain; ignored when maintaining. */
    val rateKgPerWeek: Float = 0.5f,
)

data class Targets(val kcal: Int, val protein: Int, val carbs: Int, val fat: Int, val bmr: Int, val tdee: Int, val adjustment: Int)

/**
 * The numbers behind every goal, in one place.
 *
 * - BMR: Mifflin–St Jeor, the most validated equation for healthy adults.
 * - TDEE: BMR times an activity factor.
 * - Weight change: about 7,700 kcal per kg of body weight, spread over 7 days.
 * - Safety: a deficit never takes you under 75% of TDEE or a 1,200 (women) / 1,500 (men) kcal floor.
 * - Protein by body weight (2.0 / 1.6 / 1.8 g per kg when losing / maintaining / gaining),
 *   fat at least 25% of calories and 0.6 g per kg, carbohydrate fills the rest.
 */
object Nutrition {
    const val KCAL_PER_KG = 7700.0

    fun targets(p: Profile): Targets {
        val bmr = 10.0 * p.weightKg + 6.25 * p.heightCm - 5.0 * p.age + if (p.sex == Sex.Male) 5 else -161
        val tdee = bmr * p.activity.factor
        val delta = p.rateKgPerWeek * KCAL_PER_KG / 7.0
        val floor = if (p.sex == Sex.Male) 1500.0 else 1200.0
        val raw = when (p.goal) {
            GoalType.Lose -> maxOf(tdee - delta, floor, tdee * 0.75)
            GoalType.Maintain -> tdee
            GoalType.Gain -> tdee + delta
        }
        val kcal = ((raw / 10.0).roundToInt() * 10)
        val perKg = when (p.goal) { GoalType.Lose -> 2.0; GoalType.Maintain -> 1.6; GoalType.Gain -> 1.85 }
        val protein = minOf(p.weightKg * perKg, kcal * 0.40 / 4.0).roundToInt()
        val fatPct = if (p.goal == GoalType.Gain) 0.28 else 0.25
        val fatFloorPerKg = when {
            p.goal == GoalType.Lose && p.sex == Sex.Female -> 0.75
            p.goal == GoalType.Gain -> 0.70
            else -> 0.60
        }
        val fat = maxOf(kcal * fatPct / 9.0, p.weightKg * fatFloorPerKg).roundToInt()
        val carbs = maxOf(0.0, (kcal - 4.0 * protein - 9.0 * fat) / 4.0).roundToInt()
        return Targets(kcal, protein, carbs, fat, bmr.roundToInt(), tdee.roundToInt(), kcal - tdee.roundToInt())
    }

    /** Tighter "on target" tolerance band: min(8% of goal, 150 kcal). */
    fun onTargetBand(kcal: Int): Int = minOf((kcal * 0.08).roundToInt(), 150).coerceAtLeast(50)

    /** Energy from macros (Atwater factors): 4 kcal per g protein and carbs, 9 per g fat. */
    fun atwater(p: Float, c: Float, f: Float) = 4f * p + 4f * c + 9f * f

    /**
     * Cleans a per-100 g nutrition estimate so it can't contradict itself:
     * macros can't add to more than 100 g. For AI estimates (trustLabelKcal = false),
     * if stated kcal is >20% off Atwater, the macro-based figure wins.
     * For barcode/packaged labels (trustLabelKcal = true), valid label calories
     * (0 < kcal <= 900) are preserved so alcohol, fiber, and sweeteners stay accurate.
     */
    fun reconcile(kcal: Float, p: Float, c: Float, f: Float, trustLabelKcal: Boolean = false): Pair<FloatArray, Boolean> {
        var (pp, cc, ff) = Triple(p.coerceAtLeast(0f), c.coerceAtLeast(0f), f.coerceAtLeast(0f))
        val sum = pp + cc + ff
        if (sum > 100f) { val s = 100f / sum; pp *= s; cc *= s; ff *= s }
        val a = atwater(pp, cc, ff)
        val keepLabel = trustLabelKcal && kcal > 0f && kcal <= 900f
        val adjusted = !keepLabel && (kcal <= 0f || kotlin.math.abs(kcal - a) > 0.2f * maxOf(a, 20f))
        return floatArrayOf(if (adjusted) a else kcal, pp, cc, ff) to adjusted
    }
}
