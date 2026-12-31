@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package dev.supergooey.materialglass.diet

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.supergooey.materialglass.ui.theme.Seeds
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun InsightsScreen(store: DietStore) {
    val days = (store.today - 6..store.today).toList()
    val totals = days.map { store.kcal(it) }
    val t = store.targets
    val logged = totals.filter { it > 0 }
    val avg = if (logged.isEmpty()) 0 else logged.average().roundToInt()
    val onTarget = totals.count { it in (t.kcal * 0.9).toInt()..(t.kcal * 1.1).toInt() }
    val avgProtein = days.map { d -> store.forDay(d).sumOf { it.p.toDouble() } }.filter { it > 0 }.let { if (it.isEmpty()) 0 else it.average().roundToInt() }
    var logWeight by remember { mutableStateOf(false) }

    CollapsingScreen(title = "Insights", subtitle = "This week") { state, padding ->
        LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card("Calories per day") {
                    WeekChart(totals, t.kcal)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        days.forEach { d ->
                            Text(
                                LocalDate.ofEpochDay(d).dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (d == store.today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (d == store.today) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("Daily average", "$avg", "kcal", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f))
                    StatCard("On target", "$onTarget/7", "days ±10%", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Modifier.weight(1f))
                    StatCard("Protein", "$avgProtein", "g/day of ${t.protein}", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Modifier.weight(1f))
                }
            }
            item {
                Card("Weight") {
                    val pts = store.weights.toSortedMap().entries.toList().takeLast(8)
                    val latest = pts.lastOrNull()?.value ?: store.profile.weightKg
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${"%.1f".format(latest)} kg", style = Flex.style(700f, 30f))
                            val diff = latest - store.profile.targetKg
                            Text(
                                if (kotlin.math.abs(diff) < 0.05f) "At your target" else "${"%.1f".format(kotlin.math.abs(diff))} kg ${if (diff > 0) "above" else "below"} your ${"%.1f".format(store.profile.targetKg)} kg target",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilledTonalButton({ logWeight = true }) { Text("Log weight") }
                    }
                    if (pts.size >= 2) WeightChart(pts.map { it.value })
                }
            }
            item {
                Card("Workouts") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            val burned = store.burnedKcal(store.today)
                            Text(
                                if (burned > 0) "$burned kcal burned today" else "No workouts logged today",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "${store.workoutMinutes(store.today)} active min · Open the Workout tab to log",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                val scope = rememberCoroutineScope()
                var analysis by remember { mutableStateOf<String?>(null) }
                var analyzing by remember { mutableStateOf(false) }
                var err by remember { mutableStateOf<String?>(null) }
                Card("AI grafik analizi") {
                    Text(
                        "Grafik artık tamamen senin girdiğin gerçek değerlere göre çizilir. AI son 7 günü inceleyip öneri verir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilledTonalButton(
                        enabled = !analyzing,
                        onClick = {
                            analyzing = true
                            err = null
                            scope.launch {
                                try {
                                    val ctx = coachContext(store)
                                    analysis = if (store.aiMode == 1 || (store.apiKey.isBlank() && store.aiMode == 0)) {
                                        NanoClient.chat(ctx, "Son 7 günlük grafiğimi analiz edip 2-3 net öneri ver.", emptyList())
                                    } else {
                                        GeminiClient(store.apiKey, store.model).analyzeGraph(ctx)
                                    }
                                } catch (e: Exception) {
                                    err = e.message ?: "Analiz alınamadı."
                                } finally {
                                    analyzing = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (analyzing) "İnceleniyor…" else "Grafiğimi AI ile analiz et")
                    }
                    err?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    analysis?.let {
                        Surface(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        ) {
                            Text(
                                it.replace("**", "").replace("## ", ""),
                                Modifier.padding(14.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }

    if (logWeight) {
        var text by remember { mutableStateOf("%.1f".format(store.profile.weightKg)) }
        val value = text.replace(',', '.').toFloatOrNull()
        AlertDialog(
            onDismissRequest = { logWeight = false },
            title = { Text("Log today's weight") },
            text = {
                OutlinedTextField(text, { text = it }, singleLine = true, suffix = { Text("kg") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            },
            confirmButton = { TextButton({ value?.let { store.logWeight(it.coerceIn(25f, 300f)); logWeight = false } }, enabled = value != null) { Text("Save") } },
            dismissButton = { TextButton({ logWeight = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun WeekChart(totals: List<Int>, goal: Int) {
    val max = maxOf(goal * 1.25f, (totals.maxOrNull() ?: 0).toFloat())
    val bar = MaterialTheme.colorScheme.primaryContainer
    val today = MaterialTheme.colorScheme.primary
    val line = MaterialTheme.colorScheme.outline
    val fractions = totals.map { animateFloatAsState(it / max, spring(dampingRatio = 0.7f, stiffness = 60f), label = "bar").value }
    Canvas(Modifier.fillMaxWidth().height(180.dp)) {
        val slot = size.width / totals.size
        val barW = slot * 0.58f
        fractions.forEachIndexed { i, f ->
            val h = size.height * f
            drawRoundRect(
                if (i == totals.lastIndex) today else bar,
                Offset(i * slot + (slot - barW) / 2, size.height - h.coerceAtLeast(6.dp.toPx())), Size(barW, h.coerceAtLeast(6.dp.toPx())),
                CornerRadius(barW / 2),
            )
        }
        val y = size.height * (1 - goal / max)
        drawLine(line, Offset(0f, y), Offset(size.width, y), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f)))
    }
}

@Composable
private fun WeightChart(values: List<Float>) {
    val color = MaterialTheme.colorScheme.primary
    val lo = values.min() - 0.5f
    val hi = values.max() + 0.5f
    val reveal = remember(values) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(values) { reveal.animateTo(1f, androidx.compose.animation.core.tween(650)) }
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        val pad = 8.dp.toPx()
        fun pt(i: Int) = Offset(pad + (size.width - 2 * pad) * i / (values.size - 1), pad + (size.height - 2 * pad) * (1 - (values[i] - lo) / (hi - lo)))
        val total = values.size - 1
        val maxIdx = (reveal.value * total)
        val path = Path().apply {
            moveTo(pt(0).x, pt(0).y)
            for (i in 1..total) {
                if (i <= maxIdx) {
                    lineTo(pt(i).x, pt(i).y)
                } else if (i - 1 < maxIdx) {
                    val f = maxIdx - (i - 1)
                    val a = pt(i - 1)
                    val b = pt(i)
                    lineTo(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)
                }
            }
        }
        drawPath(path, color, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
        values.indices.forEach { i ->
            if (i <= maxIdx + 0.05f) {
                drawCircle(color, 5.dp.toPx(), pt(i))
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, unit: String, container: Color, content: Color, modifier: Modifier) {
    Surface(modifier, shape = RoundedCornerShape(28.dp), color = container, contentColor = content) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = Flex.style(700f, 26f))
            Text(unit, style = MaterialTheme.typography.labelSmall)
        }
    }
}

// ---------------------------------------------------------------------------
// Goals
// ---------------------------------------------------------------------------

@Composable
fun GoalsScreen(store: DietStore) {
    val p = store.profile
    val t = store.targets
    val context = LocalContext.current
    val accents = Seeds.filterNotNull()
    val wallpaper = remember(context) { dynamicLightColorScheme(context).primary }

    CollapsingScreen(title = "Goals", subtitle = "Your plan") { state, padding ->
        LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Surface(Modifier.padding(horizontal = 16.dp).fillMaxWidth().staggeredEntrance(0), shape = RoundedCornerShape(36.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Daily target", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        AnimatedCounter(
                            value = t.kcal,
                            suffix = " kcal",
                            style = Flex.style(800f, 44f),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            "Protein ${t.protein} g · Carbs ${t.carbs} g · Fat ${t.fat} g",
                            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        val adj = if (t.adjustment == 0) "equal to" else if (t.adjustment < 0) "${-t.adjustment} kcal below" else "${t.adjustment} kcal above"
                        Text(
                            "Basal metabolism ${t.bmr} kcal. Maintenance with your activity is ${t.tdee} kcal, so this target is $adj maintenance. " +
                                "Calculated with the Mifflin–St Jeor equation.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
            item {
                Card("About you") {
                    Segmented(Sex.entries.map { it.label }, Sex.entries.indexOf(p.sex)) { store.updateProfile(p.copy(sex = Sex.entries[it])) }
                    Stepper("Age", "${p.age} years", { store.updateProfile(p.copy(age = (p.age - 1).coerceAtLeast(14))) }, { store.updateProfile(p.copy(age = (p.age + 1).coerceAtMost(90))) })
                    Stepper("Height", "${p.heightCm} cm", { store.updateProfile(p.copy(heightCm = (p.heightCm - 1).coerceAtLeast(120))) }, { store.updateProfile(p.copy(heightCm = (p.heightCm + 1).coerceAtMost(220))) })
                    Stepper("Weight", "${"%.1f".format(p.weightKg)} kg", { store.updateProfile(p.copy(weightKg = (p.weightKg - 0.1f).coerceAtLeast(30f))) }, { store.updateProfile(p.copy(weightKg = (p.weightKg + 0.1f).coerceAtMost(250f))) })
                    Stepper("Target weight", "${"%.1f".format(p.targetKg)} kg", { store.updateProfile(p.copy(targetKg = (p.targetKg - 0.5f).coerceAtLeast(30f))) }, { store.updateProfile(p.copy(targetKg = (p.targetKg + 0.5f).coerceAtMost(250f))) })
                }
            }
            item {
                Card("Activity") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Activity.entries.forEach { a ->
                            PillToggle(a.label, p.activity == a, { store.updateProfile(p.copy(activity = a)) })
                        }
                    }
                    Text(p.activity.hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Card("Goal") {
                    Segmented(GoalType.entries.map { it.label }, GoalType.entries.indexOf(p.goal)) { store.updateProfile(p.copy(goal = GoalType.entries[it])) }
                    if (p.goal != GoalType.Maintain) {
                        val rates = listOf(0.25f, 0.5f, 0.75f)
                        Segmented(rates.map { "$it kg/wk" }, rates.indexOf(p.rateKgPerWeek).coerceAtLeast(0)) { store.updateProfile(p.copy(rateKgPerWeek = rates[it])) }
                        Text(
                            if (p.goal == GoalType.Lose) "Slow and steady keeps muscle. Your deficit never goes below 75% of maintenance or ${if (p.sex == Sex.Male) 1500 else 1200} kcal."
                            else "A small surplus with enough protein builds muscle with less fat.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                Card("Water") {
                    Stepper("Daily goal", "${store.waterGoal} glasses", { store.waterGoal = (store.waterGoal - 1).coerceAtLeast(4); store.save() }, { store.waterGoal = (store.waterGoal + 1).coerceAtMost(14); store.save() })
                }
            }
            item {
                Card("Appearance") {
                    Segmented(listOf("System", "Light", "Dark"), store.themeMode) { store.themeMode = it; store.save() }
                    Text("Color", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        (listOf(-1 to wallpaper) + accents.mapIndexed { i, c -> i to c }).forEach { (i, c) ->
                            val selected = i == store.seedIndex
                            Box(
                                Modifier.size(38.dp).background(c, CircleShape)
                                    .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                    .clickable { store.seedIndex = i; store.save() },
                                contentAlignment = Alignment.Center,
                            ) { if (selected) Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(20.dp)) }
                        }
                    }
                    Text(
                        if (store.seedIndex == -1) "Material You: using your wallpaper's colors" else "Custom accent",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                val scope = rememberCoroutineScope()
                var nanoStatus by remember { mutableStateOf<NanoClient.Availability?>(null) }
                var nanoDetail by remember { mutableStateOf("") }
                var downloading by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    val (st, err) = NanoClient.statusDetailed()
                    nanoStatus = st
                    if (err != null) nanoDetail = err
                }

                Card("Gemini AI") {
                    Text("Engine mode", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Segmented(listOf("Hybrid", "Nano", "Cloud"), store.aiMode) { store.aiMode = it; store.save() }
                    Text(
                        when (store.aiMode) {
                            1 -> "Uses your phone's on-device NPU (Gemini Nano) exclusively. Private and works offline."
                            2 -> "Uses the Cloud Gemini API exclusively for the coach and meal scanner."
                            else -> "Uses Cloud Gemini when online with a key, and falls back to on-device Gemini Nano offline or if a request fails."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    val statusText = when {
                        nanoDetail.isNotBlank() -> nanoDetail
                        nanoStatus == null -> "Checking Gemini Nano…"
                        else -> nanoStatus!!.label
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("On-device Gemini Nano (NPU)", style = MaterialTheme.typography.labelLarge)
                            Text(statusText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (nanoStatus == NanoClient.Availability.Downloadable && !downloading) {
                            FilledTonalButton({
                                downloading = true
                                scope.launch {
                                    val ok = NanoClient.download { msg -> nanoDetail = msg }
                                    nanoStatus = if (ok) NanoClient.Availability.Available else NanoClient.status()
                                    downloading = false
                                }
                            }) { Text("Download") }
                        }
                    }

                    Text("Cloud API key (stored only on this device). Never share your key in chats or public repos.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    PillTextField(
                        value = store.apiKey,
                        onValueChange = { store.apiKey = it.trim(); store.save() },
                        label = "API key",
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                    PillTextField(
                        value = store.model,
                        onValueChange = { store.model = it.trim(); store.save() },
                        label = "Cloud model (default: gemini-4-hydrogen)",
                    )
                }
            }
            item {
                Card("Food preferences & allergies") {
                    Text(
                        "Used to flag matching foods when logging and to steer your AI coach and recipes safely.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DietaryOptions.forEach { opt ->
                            PillToggle(
                                label = opt,
                                selected = opt in store.allergies,
                                onClick = { store.toggleAllergy(opt) },
                            )
                        }
                    }
                    PillTextField(
                        value = store.likedFoods,
                        onValueChange = { store.likedFoods = it; store.save() },
                        label = "Foods & cuisines you like",
                        placeholder = "e.g. menemen, chicken, yogurt, Turkish dishes",
                    )
                    PillTextField(
                        value = store.dislikedFoods,
                        onValueChange = { store.dislikedFoods = it; store.save() },
                        label = "Foods you dislike / avoid",
                        placeholder = "e.g. eggplant, liver, okra",
                    )
                }
            }
            item {
                Card("Training & equipment") {
                    Text(
                        "Synced with the Workout tab so your Coach suggests matching exercises, sets and reps.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        EquipmentOptions.forEach { opt ->
                            PillToggle(
                                label = opt,
                                selected = opt in store.equipment,
                                onClick = { store.toggleEquipment(opt) },
                            )
                        }
                    }
                }
            }
            item {
                val ctx = LocalContext.current
                val notifLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
                ) {
                    ReminderScheduler.sync(ctx, store.mealReminders, store.waterReminders, store.motivationReminders, store.motivationHour)
                }
                fun syncReminders() {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                        androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED &&
                        (store.mealReminders || store.waterReminders || store.motivationReminders)
                    ) {
                        notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        ReminderScheduler.sync(ctx, store.mealReminders, store.waterReminders, store.motivationReminders, store.motivationHour)
                    }
                }
                Card("Reminders & motivation") {
                    Text(
                        "Daily notifications for meals, water, and motivation. Add the Nourish widget to your home screen for quick +1 water tracking.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Meal reminders (09:00 / 13:00 / 19:00)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(store.mealReminders, { store.mealReminders = it; store.save(); syncReminders() })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Water reminder (11:30)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(store.waterReminders, { store.waterReminders = it; store.save(); syncReminders() })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Daily motivation", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(store.motivationReminders, { store.motivationReminders = it; store.save(); syncReminders() })
                    }
                    if (store.motivationReminders) {
                        Stepper(
                            "Motivation hour",
                            "%02d:00".format(store.motivationHour),
                            { store.motivationHour = (store.motivationHour - 1).coerceAtLeast(7); store.save(); syncReminders() },
                            { store.motivationHour = (store.motivationHour + 1).coerceAtMost(23); store.save(); syncReminders() },
                        )
                    }
                }
            }
            item {
                var confirmClear by remember { mutableStateOf(false) }
                Card("Data") {
                    Text(
                        "New installs start completely blank (no demo data). If you upgraded from an older build, clear the sample week below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilledTonalButton({ confirmClear = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Clear logged meals & history")
                    }
                    if (confirmClear) {
                        AlertDialog(
                            onDismissRequest = { confirmClear = false },
                            title = { Text("Clear history?") },
                            text = { Text("All meals, water, weights, and workouts will be removed. Your profile, preferences, equipment, and API key stay safe.") },
                            confirmButton = { TextButton({ store.clearHistory(); confirmClear = false }) { Text("Clear") } },
                            dismissButton = { TextButton({ confirmClear = false }) { Text("Cancel") } },
                        )
                    }
                }
            }
            item {
                Text(
                    "Nourish v2.2 (build 15)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun Segmented(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        labels.forEachIndexed { i, label ->
            SegmentedButton(selected == i, { onSelect(i) }, SegmentedButtonDefaults.itemShape(i, labels.size)) { Text(label, maxLines = 1) }
        }
    }
}

@Composable
private fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
        FilledTonalIconButton(onMinus) { Icon(Icons.Rounded.Remove, "Less $label") }
        FilledTonalIconButton(onPlus) { Icon(Icons.Rounded.Add, "More $label") }
    }
}

@Composable
private fun Card(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}
