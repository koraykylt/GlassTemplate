package dev.supergooey.materialglass.diet

import kotlin.math.roundToInt

enum class WorkoutIntensity(val label: String, val factor: Float) {
    Light("Light", 0.82f),
    Moderate("Moderate", 1.0f),
    Vigorous("Vigorous", 1.25f),
}

enum class ExerciseCategory(val label: String) {
    Strength("Strength"),
    Cardio("Cardio"),
    Sport("Sport"),
    Mobility("Mobility"),
}

/**
 * Standard MET values from the Compendium of Physical Activities (2024).
 * Net kcal = (MET - 1) × weightKg × (minutes / 60) avoids double-counting BMR
 * that is already inside your daily calorie target.
 */
data class ExerciseType(
    val id: String,
    val name: String,
    val emoji: String,
    val category: ExerciseCategory,
    val met: Float,
    val isStrength: Boolean = false,
    val equipment: Set<String> = emptySet(),
    val defaultMinutes: Int = 35,
    val defaultSets: Int = 3,
    val defaultReps: Int = 10,
)

val ExerciseCatalog = listOf(
    ExerciseType("strength_bw", "Bodyweight training", "💪", ExerciseCategory.Strength, 3.8f, isStrength = true, equipment = setOf("Bodyweight"), defaultMinutes = 30),
    ExerciseType("strength_db", "Dumbbell workout", "🏋️", ExerciseCategory.Strength, 5.0f, isStrength = true, equipment = setOf("Dumbbells", "Bench", "Full gym"), defaultMinutes = 40),
    ExerciseType("strength_bb", "Barbell / heavy lifting", "🏋️‍♂️", ExerciseCategory.Strength, 6.0f, isStrength = true, equipment = setOf("Barbell & rack", "Bench", "Full gym"), defaultMinutes = 45, defaultSets = 4, defaultReps = 8),
    ExerciseType("kettlebell", "Kettlebell circuit", "🔔", ExerciseCategory.Strength, 6.5f, isStrength = true, equipment = setOf("Kettlebell"), defaultMinutes = 30),
    ExerciseType("bands", "Resistance bands", "〰️", ExerciseCategory.Strength, 3.5f, isStrength = true, equipment = setOf("Resistance bands"), defaultMinutes = 30),
    ExerciseType("pullups", "Pull-ups & calisthenics", "🤸", ExerciseCategory.Strength, 5.0f, isStrength = true, equipment = setOf("Pull-up bar", "Bodyweight"), defaultMinutes = 25),
    ExerciseType("hiit", "HIIT / Circuit", "🔥", ExerciseCategory.Cardio, 8.0f, defaultMinutes = 25),
    ExerciseType("walk_easy", "Walking (casual)", "🚶", ExerciseCategory.Cardio, 3.0f, equipment = setOf("Running / Walking", "Bodyweight"), defaultMinutes = 40),
    ExerciseType("walk_brisk", "Brisk walking", "🚶‍♂️", ExerciseCategory.Cardio, 4.3f, equipment = setOf("Running / Walking", "Bodyweight"), defaultMinutes = 40),
    ExerciseType("run_jog", "Running / jogging", "🏃", ExerciseCategory.Cardio, 9.8f, equipment = setOf("Running / Walking", "Full gym"), defaultMinutes = 30),
    ExerciseType("cycling", "Cycling / bike", "🚴", ExerciseCategory.Cardio, 7.5f, equipment = setOf("Bike", "Full gym"), defaultMinutes = 35),
    ExerciseType("jump_rope", "Jump rope", "🪢", ExerciseCategory.Cardio, 11.8f, defaultMinutes = 15),
    ExerciseType("stairs", "Stair climber", "🪜", ExerciseCategory.Cardio, 9.0f, equipment = setOf("Full gym"), defaultMinutes = 25),
    ExerciseType("elliptical", "Elliptical", "⚡", ExerciseCategory.Cardio, 5.0f, equipment = setOf("Full gym"), defaultMinutes = 30),
    ExerciseType("rowing", "Rowing machine", "🚣", ExerciseCategory.Cardio, 7.0f, equipment = setOf("Full gym"), defaultMinutes = 25),
    ExerciseType("swimming", "Swimming", "🏊", ExerciseCategory.Cardio, 6.0f, defaultMinutes = 30),
    ExerciseType("football", "Football / soccer", "⚽", ExerciseCategory.Sport, 7.0f, defaultMinutes = 60),
    ExerciseType("basketball", "Basketball", "🏀", ExerciseCategory.Sport, 6.5f, defaultMinutes = 45),
    ExerciseType("pilates", "Pilates", "🧘", ExerciseCategory.Mobility, 3.0f, equipment = setOf("Bodyweight"), defaultMinutes = 40),
    ExerciseType("yoga", "Yoga", "🧘‍♀️", ExerciseCategory.Mobility, 2.5f, equipment = setOf("Bodyweight"), defaultMinutes = 35),
    ExerciseType("stretching", "Stretching & mobility", "🌿", ExerciseCategory.Mobility, 2.3f, equipment = setOf("Bodyweight"), defaultMinutes = 20),
)

data class WorkoutEstimate(
    val effectiveMet: Float,
    val netKcal: Float,
    val grossKcal: Float,
    val volumeKg: Float,
    val proteinAfterG: Int,
    val extraWaterMl: Int,
)

object WorkoutCalc {
    fun estimate(
        exercise: ExerciseType,
        weightKg: Float,
        minutes: Int,
        intensity: WorkoutIntensity,
        sets: Int = 0,
        reps: Int = 0,
        loadKg: Float = 0f,
    ): WorkoutEstimate {
        val safeWeight = weightKg.coerceIn(30f, 250f)
        val safeMin = minutes.coerceIn(1, 360)
        val effMet = (exercise.met * intensity.factor).coerceIn(1.5f, 16f)
        val hours = safeMin / 60f
        val gross = effMet * safeWeight * hours
        val net = (effMet - 1f).coerceAtLeast(0.5f) * safeWeight * hours
        val volume = if (exercise.isStrength && sets > 0 && reps > 0 && loadKg > 0f) {
            sets * reps * loadKg
        } else 0f
        val protein = (safeWeight * if (exercise.isStrength) 0.35f else 0.22f).roundToInt().coerceIn(15, 45)
        val waterMl = ((safeMin / 15f) * 180f * intensity.factor).roundToInt().coerceIn(100, 1500)
        return WorkoutEstimate(effMet, net, gross, volume, protein, waterMl)
    }
}
