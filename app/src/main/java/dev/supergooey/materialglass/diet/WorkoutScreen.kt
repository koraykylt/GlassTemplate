@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package dev.supergooey.materialglass.diet

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.supergooey.materialglass.components.GlassButtonGroup
import dev.supergooey.materialglass.components.GlassButtonSize
import dev.supergooey.materialglass.components.GlassIconButton
import dev.supergooey.materialglass.components.GlassSplitButton
import dev.supergooey.materialglass.glass.GlassScope
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Dedicated Workout tab: MET-based calorie burn summary, borderless equipment
 * selector pills, equipment-matched quick starts, and recent workout logs.
 */
@Composable
fun GlassScope.WorkoutScreen(
    store: DietStore,
    onLogWorkout: (ExerciseType?) -> Unit,
) {
    val todayBurned = store.burnedKcal(store.today)
    val todayMin = store.workoutMinutes(store.today)
    val todayCount = store.workouts.count { it.day == store.today }
    val todayVolume = store.workouts.filter { it.day == store.today }.sumOf { it.volumeKg.toDouble() }.roundToInt()

    val recommended = remember(store.equipment) {
        if ("Full gym" in store.equipment) ExerciseCatalog.take(6)
        else ExerciseCatalog.filter { it.equipment.isEmpty() || it.equipment.any { eq -> eq in store.equipment } }.take(6)
    }

    CollapsingScreen(
        title = "Antrenman",
        subtitle = "MET kalibreli yakım · ${"%.1f".format(store.profile.weightKg)} kg vücut ağırlığı",
        bottomClearance = 132.dp,
    ) { listState, padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item("summary") {
                Surface(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().staggeredEntrance(0),
                    shape = RoundedCornerShape(36.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(
                        Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AnimatedCounter(
                                value = todayBurned,
                                style = Flex.style(700f, 50f),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                "bugün yakılan aktif kcal",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            WorkoutStat("Dakika", "$todayMin")
                            WorkoutStat("Seans", "$todayCount")
                            WorkoutStat("Hacim", if (todayVolume > 0) "$todayVolume kg" else "—")
                        }
                        Text(
                            "Net yakım = (MET − 1) × kilo × saat (bazal metabolizma çift sayılmaz).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Surface(
                            onClick = { onLogWorkout(null) },
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                Modifier.padding(vertical = 14.dp, horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.onPrimary)
                                Spacer(Modifier.padding(start = 6.dp))
                                Text(
                                    "Antrenman ekle",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                        }
                    }
                }
            }

            item("equipment") {
                Surface(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(32.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Ekipmanların", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            EquipmentOptions.forEach { eq ->
                                PillToggle(
                                    label = equipmentLabel(eq),
                                    selected = eq in store.equipment,
                                    onClick = { store.toggleEquipment(eq) },
                                )
                            }
                        }
                    }
                }
            }

            item("templates_header") {
                Text(
                    "Hazır kısa rutinler",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 6.dp),
                )
            }

            item("templates") {
                val routines = listOf(
                    Triple("🏋️ Dambıl Üst Vücut", "35 dk · 4×10", "strength_db"),
                    Triple("〰️ Direnç Bandı Full", "30 dk · 3×12", "bands"),
                    Triple("🔥 Core & HIIT", "20 dk · Devre", "hiit"),
                    Triple("🧘 Esneme & Mobilite", "20 dk · Rahatlama", "stretching"),
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    routines.forEach { (title, sub, exId) ->
                        val ex = ExerciseCatalog.firstOrNull { it.id == exId }
                        Surface(
                            onClick = { onLogWorkout(ex) },
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        ) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f))
                            }
                        }
                    }
                }
            }

            item("quick_header") {
                Text(
                    "Ekipmanlarına uygun öneriler",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 6.dp),
                )
            }

            items(recommended, key = { "rec-${it.id}" }) { ex ->
                val est = WorkoutCalc.estimate(ex, store.profile.weightKg, ex.defaultMinutes, WorkoutIntensity.Moderate)
                val pr = store.exerciseStats(ex.name)
                Surface(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clickable { onLogWorkout(ex) },
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(
                        Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        FoodBadge(ex.emoji, seed = ex.id.hashCode())
                        Column(Modifier.weight(1f)) {
                            Text(ex.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text(
                                "${ex.defaultMinutes} dk · MET ${"%.1f".format(ex.met)} · ${ex.category.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (pr != null) {
                                val prText = buildList {
                                    if (pr.bestVolumeKg > 0f) add("PR: ${pr.bestVolumeKg.roundToInt()} kg hacim")
                                    if (pr.lastSetsReps.isNotBlank()) add("Son: ${pr.lastSetsReps}")
                                    add("${pr.sessionCount}×")
                                }.joinToString(" · ")
                                Text(prText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${est.netKcal.roundToInt()}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("kcal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item("recent_header") {
                Text(
                    "Son antrenmanlar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 10.dp),
                )
            }

            if (store.workouts.isEmpty()) {
                item("empty") {
                    Text(
                        "Henüz antrenman girilmedi. Antrenman ekle butonuna dokun veya yukarıdan bir aktivite seç.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            } else {
                items(store.workouts, key = { it.id }) { w ->
                    Surface(
                        Modifier.animateItem().padding(horizontal = 16.dp).fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Row(
                            Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            FoodBadge(w.emoji, seed = w.name.hashCode())
                            Column(Modifier.weight(1f)) {
                                Text(w.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                val details = buildList {
                                    if (w.day != store.today) add(LocalDate.ofEpochDay(w.day).toString())
                                    add("${w.minutes} dk")
                                    if (w.setsReps.isNotBlank()) add(w.setsReps)
                                    if (w.volumeKg > 0f) add("${w.volumeKg.roundToInt()} kg hacim")
                                    if (w.met > 0f) add("MET ${"%.1f".format(w.met)}")
                                }.joinToString(" · ")
                                Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${w.kcalBurned}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("kcal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton({ store.removeWorkout(w.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, "Antrenmanı sil", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Full-screen liquid-glass MET workout calculator & logger (replaces the old boxy AlertDialog).
 */
@Composable
fun GlassScope.LogWorkoutScreen(
    store: DietStore,
    initialExercise: ExerciseType?,
    onClose: () -> Unit,
) {
    var selected by remember { mutableStateOf(initialExercise) }
    var category by remember { mutableStateOf<ExerciseCategory?>(null) }
    var minutes by remember { mutableIntStateOf(initialExercise?.defaultMinutes ?: 35) }
    var intensity by remember { mutableStateOf(WorkoutIntensity.Moderate) }
    var sets by remember { mutableIntStateOf(initialExercise?.defaultSets ?: 3) }
    var reps by remember { mutableIntStateOf(initialExercise?.defaultReps ?: 10) }
    var loadKg by remember { mutableFloatStateOf(0f) }
    var customName by remember { mutableStateOf("") }
    var useGross by remember { mutableStateOf(false) }

    BackHandler {
        if (selected != null && initialExercise == null) {
            selected = null
        } else {
            onClose()
        }
    }

    fun pick(ex: ExerciseType) {
        selected = ex
        minutes = ex.defaultMinutes
        sets = ex.defaultSets
        reps = ex.defaultReps
        loadKg = 0f
        customName = ""
    }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val active = selected

    Box(Modifier.fillMaxSize().background(surfaceColor)) {
        if (active == null) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Row(
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassIconButton(
                        onClick = onClose,
                        size = GlassButtonSize.Small,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        tintAlpha = 0.25f,
                    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri") }
                    Text("Antrenman ekle", style = Flex.style(700f, 28f))
                }

                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PillToggle("Tümü", category == null, { category = null })
                    ExerciseCategory.entries.forEach { cat ->
                        PillToggle(cat.label, category == cat, { category = cat })
                    }
                }

                val list = ExerciseCatalog.filter { category == null || it.category == category }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(list, key = { it.id }) { ex ->
                        val est = WorkoutCalc.estimate(ex, store.profile.weightKg, ex.defaultMinutes, WorkoutIntensity.Moderate)
                        Surface(
                            Modifier.fillMaxWidth().clickable { pick(ex) },
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                FoodBadge(ex.emoji, seed = ex.id.hashCode())
                                Column(Modifier.weight(1f)) {
                                    Text(ex.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                    Text(
                                        "MET ${"%.1f".format(ex.met)} · ${ex.defaultMinutes} dk · ${ex.category.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("${est.netKcal.roundToInt()}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text("net kcal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val est = WorkoutCalc.estimate(
                exercise = active,
                weightKg = store.profile.weightKg,
                minutes = minutes,
                intensity = intensity,
                sets = sets,
                reps = reps,
                loadKg = loadKg,
            )
            val chosenKcal = (if (useGross) est.grossKcal else est.netKcal).roundToInt()

            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Row(
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassIconButton(
                        onClick = { if (initialExercise == null) selected = null else onClose() },
                        size = GlassButtonSize.Small,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        tintAlpha = 0.25f,
                    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri") }
                    Text("Antrenman hesaplayıcı", style = Flex.style(700f, 24f))
                }

                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Hero calculation card.
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(32.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                FoodBadge(active.emoji, seed = active.id.hashCode(), size = 56.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(active.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "MET ${"%.2f".format(est.effectiveMet)} · ${"%.1f".format(store.profile.weightKg)} kg",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("$chosenKcal", style = Flex.style(700f, 34f), color = MaterialTheme.colorScheme.primary)
                                    Text(if (useGross) "brüt kcal" else "aktif kcal", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CalcPill("Aktif", "${est.netKcal.roundToInt()} kcal", Modifier.weight(1f))
                                CalcPill("Brüt", "${est.grossKcal.roundToInt()} kcal", Modifier.weight(1f))
                                CalcPill("Öğün P", "${est.proteinAfterG} g", Modifier.weight(1f))
                                CalcPill("Su+", "${est.extraWaterMl} ml", Modifier.weight(1f))
                            }
                            Text(
                                "Öğün P: antrenman sonrası öğün önerisidir (günlük protein hedefin içindedir).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Duration & Intensity card.
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Süre", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                GlassIconButton(
                                    onClick = { minutes = (minutes - 5).coerceAtLeast(5) },
                                    size = GlassButtonSize.Small,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ) { Icon(Icons.Rounded.Remove, "5 dakika azalt") }
                                Text("$minutes dk", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                GlassIconButton(
                                    onClick = { minutes = (minutes + 5).coerceAtMost(240) },
                                    size = GlassButtonSize.Small,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ) { Icon(Icons.Rounded.Add, "5 dakika artır") }
                            }
                            Slider(
                                value = minutes.toFloat(),
                                onValueChange = { minutes = it.roundToInt().coerceIn(5, 240) },
                                valueRange = 5f..180f,
                            )
                            Text("Yoğunluk", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                WorkoutIntensity.entries.forEach { level ->
                                    PillToggle(level.label, intensity == level, { intensity = level })
                                }
                            }
                        }
                    }

                    // Strength sets, reps & load card.
                    if (active.isStrength) {
                        Surface(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text("Set, tekrar & ağırlık", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    if (est.volumeKg > 0f) {
                                        Text("${est.volumeKg.roundToInt()} kg hacim", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                StepRow("Set", "$sets", { sets = (sets - 1).coerceAtLeast(1) }, { sets = (sets + 1).coerceAtMost(20) })
                                StepRow("Set başı tekrar", "$reps", { reps = (reps - 1).coerceAtLeast(1) }, { reps = (reps + 1).coerceAtMost(50) })
                                StepRow(
                                    "Ağırlık (opsiyonel)",
                                    if (loadKg <= 0f) "VA" else "${"%.1f".format(loadKg)} kg",
                                    { loadKg = (loadKg - 2.5f).coerceAtLeast(0f) },
                                    { loadKg = (loadKg + 2.5f).coerceAtMost(250f) },
                                )
                            }
                        }
                    }

                    PillTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = "Özel seans adı (opsiyonel)",
                        placeholder = active.name,
                    )

                    Spacer(Modifier.height(170.dp))
                }
            }

            // Floating liquid-glass bottom action bar over clean surface fade.
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, surfaceColor.copy(alpha = 0.94f), surfaceColor)))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlassButtonGroup(
                    checked = listOf(!useGross, useGross),
                    onCheckedChange = { i, c -> if (c) useGross = (i == 1) },
                    role = Role.RadioButton,
                    size = GlassButtonSize.Small,
                    modifier = Modifier.fillMaxWidth(),
                ) { i -> Text(if (i == 0) "Net yakım (önerilen)" else "Brüt toplam", style = MaterialTheme.typography.labelMedium, maxLines = 1) }

                GlassSplitButton(
                    onLeadingClick = {
                        val setsStr = if (active.isStrength) {
                            "${sets}×$reps" + (if (loadKg > 0f) " @ ${"%.1f".format(loadKg)} kg" else "")
                        } else ""
                        store.addWorkout(
                            name = customName.ifBlank { active.name },
                            minutes = minutes,
                            setsReps = setsStr,
                            kcalBurned = chosenKcal,
                            emoji = active.emoji,
                            grossKcal = est.grossKcal.roundToInt(),
                            met = est.effectiveMet,
                            volumeKg = est.volumeKg,
                        )
                        onClose()
                    },
                    checked = false,
                    onCheckedChange = { useGross = !useGross },
                    trailingContentDescription = "Net veya brüt kalori değiştir",
                ) { Text("Kaydet · $chosenKcal kcal", style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

@Composable
private fun GlassScope.StepRow(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        GlassIconButton(
            onClick = onMinus,
            size = GlassButtonSize.ExtraSmall,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) { Icon(Icons.Rounded.Remove, "Azalt $label") }
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        GlassIconButton(
            onClick = onPlus,
            size = GlassButtonSize.ExtraSmall,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) { Icon(Icons.Rounded.Add, "Artır $label") }
    }
}

@Composable
private fun CalcPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)) {
        Column(
            Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
