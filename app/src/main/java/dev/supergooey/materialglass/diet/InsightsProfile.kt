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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.runtime.mutableIntStateOf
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
    val band = Nutrition.onTargetBand(t.kcal)
    val completedDays = store.completedWeekDays()
    val avg = if (completedDays.isEmpty()) 0 else completedDays.map { it.second.sumOf { e -> e.kcal.toDouble() } }.average().roundToInt()
    val onTarget = totals.count { it in (t.kcal - band)..(t.kcal + band) }
    val avgProtein = if (completedDays.isEmpty()) 0 else completedDays.map { d -> d.second.sumOf { it.p.toDouble() } }.average().roundToInt()
    val budget = store.weeklyCalorieBudget()
    var logWeight by remember { mutableStateOf(false) }

    CollapsingScreen(title = "Analiz", subtitle = "Bu hafta") { state, padding ->
        LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card("Günlük kalori") {
                    WeekChart(totals, t.kcal)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        days.forEach { d ->
                            Text(
                                LocalDate.ofEpochDay(d).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.forLanguageTag("tr-TR")).take(3),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (d == store.today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (d == store.today) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            item {
                Row(
                    Modifier.padding(horizontal = 16.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatCard("Günlük ort.", "$avg", "kcal (≥500)", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f).fillMaxHeight())
                    StatCard("Hedefte", "$onTarget/7", "±$band kcal", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Modifier.weight(1f).fillMaxHeight())
                    StatCard("Protein", "$avgProtein", "g/gün (${t.protein})", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Modifier.weight(1f).fillMaxHeight())
                }
            }
            item {
                Card("Haftalık kalori bütçesi") {
                    val sign = if (budget > 0) "+" else ""
                    Text(
                        "$sign$budget kcal",
                        style = Flex.style(700f, 26f),
                        color = if (kotlin.math.abs(budget) <= band * 2) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        when {
                            budget > 0 -> "Son 7 günde (≥500 kcal) toplam $budget kcal alanın var."
                            budget < 0 -> "Son 7 günde (≥500 kcal) toplam ${-budget} kcal fazla alındı."
                            else -> "Haftalık hedefin tam üstündesin."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                Card("Kilo takibi") {
                    val pts = store.weights.toSortedMap().entries.toList().takeLast(14)
                    val latest = pts.lastOrNull()?.value ?: store.profile.weightKg
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${"%.1f".format(latest)} kg", style = Flex.style(700f, 30f))
                            val diff = latest - store.profile.targetKg
                            Text(
                                if (kotlin.math.abs(diff) < 0.05f) "Hedef kilodasın"
                                else "${"%.1f".format(store.profile.targetKg)} kg hedefinin ${"%.1f".format(kotlin.math.abs(diff))} kg ${if (diff > 0) "üstündesin" else "altındasın"}",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilledTonalButton({ logWeight = true }) { Text("Kilo gir") }
                    }
                    if (pts.size >= 2) {
                        WeightChart(pts.map { it.key to it.value })
                        Text(
                            "Düz çizgi: tartı · Kesikli çizgi: tarih ağırlıklı 7 günlük EMA",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                Card("Haftalık sapma özeti") {
                    Text(
                        store.weeklyDeviationSummary(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            item {
                Card("Antrenmanlar") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            val burned = store.burnedKcal(store.today)
                            Text(
                                if (burned > 0) "Bugün $burned kcal yakıldı" else "Bugün antrenman girilmedi",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "${store.workoutMinutes(store.today)} aktif dk · Kaydetmek için Antrenman sekmesini aç",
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
                        "Grafik tamamen senin girdiğin gerçek değerlere göre çizilir. AI son 7 günü inceleyip öneri verir.",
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
                                        NanoClient.chat(ctx, "Son 7 günlük grafiğimi analiz edip 2-3 net Türkçe öneri ver.", emptyList())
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
            title = { Text("Bugünkü kilonu gir") },
            text = {
                OutlinedTextField(text, { text = it }, singleLine = true, suffix = { Text("kg") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            },
            confirmButton = { TextButton({ value?.let { store.logWeight(it.coerceIn(25f, 300f)); logWeight = false } }, enabled = value != null) { Text("Kaydet") } },
            dismissButton = { TextButton({ logWeight = false }) { Text("İptal") } },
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
private fun WeightChart(points: List<Pair<Long, Float>>) {
    val color = MaterialTheme.colorScheme.primary
    val emaColor = MaterialTheme.colorScheme.tertiary
    val values = remember(points) { points.map { it.second } }
    val emaValues = remember(points) {
        val out = mutableListOf<Float>()
        points.forEachIndexed { i, (day, v) ->
            if (i == 0) out += v
            else {
                val dt = (day - points[i - 1].first).coerceAtLeast(1L).toDouble()
                val alpha = (1.0 - kotlin.math.exp(-dt / 7.0)).toFloat()
                out += v * alpha + out.last() * (1f - alpha)
            }
        }
        out
    }
    val lo = values.min() - 0.5f
    val hi = values.max() + 0.5f
    val reveal = remember(values) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(values) { reveal.animateTo(1f, androidx.compose.animation.core.tween(650)) }
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        val pad = 8.dp.toPx()
        fun pt(i: Int, v: Float) = Offset(pad + (size.width - 2 * pad) * i / (values.size - 1), pad + (size.height - 2 * pad) * (1 - (v - lo) / (hi - lo)))
        val total = values.size - 1
        val maxIdx = (reveal.value * total)
        val path = Path().apply {
            moveTo(pt(0, values[0]).x, pt(0, values[0]).y)
            for (i in 1..total) {
                if (i <= maxIdx) lineTo(pt(i, values[i]).x, pt(i, values[i]).y)
                else if (i - 1 < maxIdx) {
                    val f = maxIdx - (i - 1)
                    val a = pt(i - 1, values[i - 1]); val b = pt(i, values[i])
                    lineTo(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)
                }
            }
        }
        val emaPath = Path().apply {
            moveTo(pt(0, emaValues[0]).x, pt(0, emaValues[0]).y)
            for (i in 1..total) lineTo(pt(i, emaValues[i]).x, pt(i, emaValues[i]).y)
        }
        drawPath(emaPath, emaColor.copy(alpha = 0.85f), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))))
        drawPath(path, color, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
        values.indices.forEach { i ->
            if (i <= maxIdx + 0.05f) drawCircle(color, 5.dp.toPx(), pt(i, values[i]))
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
fun GoalsScreen(store: DietStore, onOpenOnboarding: () -> Unit = {}) {
    val p = store.profile
    val t = store.targets
    val context = LocalContext.current
    val accents = Seeds.filterNotNull()
    val wallpaper = remember(context) { dynamicLightColorScheme(context).primary }

    CollapsingScreen(title = "Hedefler", subtitle = "Planın") { state, padding ->
        LazyColumn(Modifier.fillMaxSize().imePadding(), state = state, contentPadding = padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Surface(Modifier.padding(horizontal = 16.dp).fillMaxWidth().staggeredEntrance(0), shape = RoundedCornerShape(36.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Günlük hedef", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        AnimatedCounter(
                            value = t.kcal,
                            suffix = " kcal",
                            style = Flex.style(800f, 44f),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            "Protein ${t.protein} g · Karb ${t.carbs} g · Yağ ${t.fat} g",
                            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        val adj = if (t.adjustment == 0) "idameye eşit" else if (t.adjustment < 0) "idameden ${-t.adjustment} kcal az" else "idameden ${t.adjustment} kcal fazla"
                        Text(
                            "Bazal metabolizma ${t.bmr} kcal. Hareketinle günlük ihtiyacın ${t.tdee} kcal; bu hedef $adj. " +
                                "Mifflin–St Jeor denklemi ile hesaplandı.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
            item {
                Card("Hakkında") {
                    Segmented(Sex.entries.map { it.label }, Sex.entries.indexOf(p.sex)) { store.updateProfile(p.copy(sex = Sex.entries[it])) }
                    Stepper("Yaş", "${p.age} yaş", { store.updateProfile(p.copy(age = (p.age - 1).coerceAtLeast(14))) }, { store.updateProfile(p.copy(age = (p.age + 1).coerceAtMost(90))) })
                    Stepper("Boy", "${p.heightCm} cm", { store.updateProfile(p.copy(heightCm = (p.heightCm - 1).coerceAtLeast(120))) }, { store.updateProfile(p.copy(heightCm = (p.heightCm + 1).coerceAtMost(220))) })
                    Stepper("Kilo", "${"%.1f".format(p.weightKg)} kg", { store.updateProfile(p.copy(weightKg = (p.weightKg - 0.1f).coerceAtLeast(30f))) }, { store.updateProfile(p.copy(weightKg = (p.weightKg + 0.1f).coerceAtMost(250f))) })
                    Stepper("Hedef kilo", "${"%.1f".format(p.targetKg)} kg", { store.updateProfile(p.copy(targetKg = (p.targetKg - 0.5f).coerceAtLeast(30f))) }, { store.updateProfile(p.copy(targetKg = (p.targetKg + 0.5f).coerceAtMost(250f))) })
                }
            }
            item {
                Card("Aktivite düzeyi") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Activity.entries.forEach { a ->
                            PillToggle(a.label, p.activity == a, { store.updateProfile(p.copy(activity = a)) })
                        }
                    }
                    Text(p.activity.hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Card("Hedef") {
                    Segmented(GoalType.entries.map { it.label }, GoalType.entries.indexOf(p.goal)) { store.updateProfile(p.copy(goal = GoalType.entries[it])) }
                    if (p.goal != GoalType.Maintain) {
                        val rates = listOf(0.25f, 0.5f, 0.75f)
                        Segmented(rates.map { "$it kg/hf" }, rates.indexOf(p.rateKgPerWeek).coerceAtLeast(0)) { store.updateProfile(p.copy(rateKgPerWeek = rates[it])) }
                        Text(
                            if (p.goal == GoalType.Lose) "Yavaş ve düzenli ilerlemek kas kaybını önler. Açık, günlük ihtiyacın %75'inin veya ${if (p.sex == Sex.Male) 1500 else 1200} kcal alt sınırının altına inmez."
                            else "Yeterli proteinle (%28 yağ, 1.85 g/kg protein) küçük bir kalori fazlası, minimum yağlanma ile kas kazandırır.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (p.goal == GoalType.Gain && p.rateKgPerWeek >= 0.70f) {
                            Text(
                                "⚠️ 0.75 kg/hf artış hızı yağlanmayı artırabilir. Daha temiz kaslanma için 0.25 veya 0.5 kg/hf önerilir.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    if ((p.goal == GoalType.Lose && p.targetKg > p.weightKg + 0.5f) ||
                        (p.goal == GoalType.Gain && p.targetKg < p.weightKg - 0.5f)
                    ) {
                        Surface(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                        ) {
                            Text(
                                "⚠️ Seçtiğin mod (${p.goal.label}) ile hedef kilon (${"%.1f".format(p.targetKg)} kg) ters yönde görünüyor.",
                                Modifier.padding(12.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Antrenman kalorisini hedefe ekle", style = MaterialTheme.typography.bodyMedium)
                            Text("Açıkken Bugün halkası yakılan net kaloriyi ekler", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(store.eatBackExercise, { store.eatBackExercise = it; store.save() })
                    }
                    if (store.eatBackExercise) {
                        if (p.activity != Activity.Sedentary) {
                            Surface(
                                Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                            ) {
                                Row(
                                    Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        "Aktivite (${p.activity.label}) sporu zaten içeriyor; çift sayımı önlemek için Hareketsiz (NEAT 1.20) seçebilirsin.",
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                    TextButton(onClick = { store.updateProfile(p.copy(activity = Activity.Sedentary)) }) {
                                        Text("NEAT seç")
                                    }
                                }
                            }
                        }
                        Text("Telafi oranı (muhafazakâr için %50–75 önerilir)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val pcts = listOf(50, 75, 100)
                        Segmented(pcts.map { "%$it" }, pcts.indexOf(store.exerciseCompensationPct).coerceAtLeast(1)) {
                            store.exerciseCompensationPct = pcts[it]; store.save()
                        }
                    }
                }
            }
            item {
                val scope = rememberCoroutineScope()
                var wish by remember(store.goalWish) { mutableStateOf(store.goalWish) }
                val months = store.goalMonths
                var planning by remember { mutableStateOf(false) }
                var planError by remember { mutableStateOf<String?>(null) }
                var plan by remember(store.activePlanJson) { mutableStateOf(GoalPlan.fromJson(store.activePlanJson)) }
                var planAppliedToast by remember { mutableStateOf(false) }

                val weightDiff = p.targetKg - p.weightKg
                val absDiff = kotlin.math.abs(weightDiff)
                val reqRatePerWeek = if (months > 0) absDiff / (months * 4.33f) else 0f
                val reqKcalDelta = (reqRatePerWeek * 7700f / 7f).roundToInt()

                Card("AI Hedef Planlayıcı") {
                    Text(
                        "Girdiğin tüm ölçüler, seçtiğin vücut bölgeleri (${store.bodyFocus.size} bölge), alerji, sağlık/ilaç ve ekipman tercihlerin birlikte kullanılarak sana özel diyet menüsü ve haftalık spor programı hazırlanır.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PillTextField(
                        value = wish,
                        onValueChange = { wish = it; store.goalWish = it; store.save() },
                        label = "Hedefin nedir?",
                        placeholder = "Örn: Kilo alıp kaslanmak istiyorum, öğrenciyim, evde dambıl var",
                        singleLine = false,
                    )
                    Text("İstenen süre", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3, 6, 12).forEach { m ->
                            PillToggle("$m ay", months == m, { store.goalMonths = m; store.save() })
                        }
                    }
                    if (absDiff >= 0.5f) {
                        val safe = reqRatePerWeek <= 1.0f
                        Surface(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = if (safe) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        ) {
                            Text(
                                if (safe) {
                                    "Hesap: ${"%.1f".format(absDiff)} kg ${if (weightDiff > 0) "almak" else "vermek"} için $months ayda haftada ~${"%.2f".format(reqRatePerWeek)} kg (günlük ≈${if (weightDiff > 0) "+" else "-"}$reqKcalDelta kcal) gerekir."
                                } else {
                                    "Uyarı: $months ayda ${"%.1f".format(absDiff)} kg haftada ${"%.2f".format(reqRatePerWeek)} kg demek; bu hızlı ve zorlayıcı olabilir. Daha uzun süre önerilir."
                                },
                                Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (safe) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                    FilledTonalButton(
                        enabled = !planning && wish.isNotBlank(),
                        onClick = {
                            if (store.apiKey.isBlank()) {
                                planError = "Önce aşağıdaki Gemini AI bölümünden API anahtarını ekle."
                                return@FilledTonalButton
                            }
                            planning = true
                            planAppliedToast = false
                            planError = null
                            store.goalWish = wish.trim()
                            store.goalMonths = months
                            store.save()
                            scope.launch {
                                try {
                                    val gp = GeminiClient(store.apiKey, store.model).planGoal(coachContext(store), wish.trim(), months)
                                    plan = gp
                                } catch (e: Exception) {
                                    planError = e.message ?: "Plan oluşturulamadı."
                                } finally {
                                    planning = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (planning) "Kişisel diyet ve spor planın hazırlanıyor…" else if (plan != null) "Planı yeniden oluştur" else "Planımı oluştur")
                    }
                    planError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    plan?.let { gp ->
                        Surface(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "Öneri: ${gp.goalType.label} · ${"%.2f".format(gp.weeklyRateKg)} kg/hf · ≈${"%.1f".format(gp.estimatedMonths)} ay",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                val tunedParams = buildList {
                                    gp.recommendedActivity?.let { add("Aktivite: ${it.label}") }
                                    gp.recommendedWaterGoal?.let { add("Su: $it bardak (${"%.1f".format(it * 0.25f)} L)") }
                                }
                                if (tunedParams.isNotEmpty()) {
                                    Text(
                                        tunedParams.joinToString(" · "),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                if (gp.feasibilityNote.isNotBlank()) Text(gp.feasibilityNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                if (gp.summary.isNotBlank()) Text(gp.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                if (gp.sampleMenu.isNotEmpty()) {
                                    Surface(
                                        Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    ) {
                                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("🍽️ Sana özel örnek günlük menü", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                            gp.sampleMenu.forEach { m ->
                                                Text("• $m", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                            }
                                        }
                                    }
                                }
                                if (gp.weeklyWorkoutPlan.isNotEmpty()) {
                                    Surface(
                                        Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    ) {
                                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("🏋️ Haftalık antrenman programı", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                            gp.weeklyWorkoutPlan.forEach { w ->
                                                Text("• $w", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                            }
                                        }
                                    }
                                }
                                if (gp.bodyZonePlan.isNotEmpty()) {
                                    Text("🎯 Vücut bölgesi planı", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    gp.bodyZonePlan.forEach { z ->
                                        Text("• $z", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                                if (gp.dailyAdvice.isNotBlank()) Text("Beslenme: ${gp.dailyAdvice}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (gp.workoutAdvice.isNotBlank()) Text("Antrenman: ${gp.workoutAdvice}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                FilledTonalButton(
                                    onClick = {
                                        val snappedRate = listOf(0.25f, 0.5f, 0.75f).minByOrNull { kotlin.math.abs(it - gp.weeklyRateKg) } ?: 0.5f
                                        val nextActivity = gp.recommendedActivity ?: p.activity
                                        gp.recommendedWaterGoal?.let { store.waterGoal = it.coerceIn(6, 14) }
                                        store.goalMonths = months
                                        store.activePlanJson = gp.toJson()
                                        store.activePlanSummary = buildString {
                                            append("${gp.goalType.label}, $snappedRate kg/hf, ≈${"%.1f".format(gp.estimatedMonths)} ay ($months ay seçili). ")
                                            if (gp.summary.isNotBlank()) append(gp.summary).append(" ")
                                            if (gp.sampleMenu.isNotEmpty()) append("Örnek menü: ").append(gp.sampleMenu.joinToString(" | ")).append(" ")
                                            if (gp.weeklyWorkoutPlan.isNotEmpty()) append("Antrenman: ").append(gp.weeklyWorkoutPlan.joinToString(" | ")).append(" ")
                                            if (gp.bodyZonePlan.isNotEmpty()) append("Bölgeler: ").append(gp.bodyZonePlan.joinToString(" | "))
                                        }.trim()
                                        store.updateProfile(p.copy(goal = gp.goalType, rateKgPerWeek = snappedRate, activity = nextActivity))
                                        planAppliedToast = true
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(if (planAppliedToast) "✓ Kaydedildi ve parametreler uygulandı" else "Tüm parametreleri uygula ve kaydet")
                                }
                            }
                        }
                    }
                }
            }
            item {
                Card("Su hedefi") {
                    Stepper("Günlük hedef", "${store.waterGoal} bardak", { store.waterGoal = (store.waterGoal - 1).coerceAtLeast(4); store.save() }, { store.waterGoal = (store.waterGoal + 1).coerceAtMost(14); store.save() })
                }
            }
            item {
                Card("Görünüm") {
                    Segmented(listOf("Sistem", "Açık", "Koyu"), store.themeMode) { store.themeMode = it; store.save() }
                    Text("Tema rengi", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        (listOf(-1 to wallpaper) + accents.mapIndexed { i, c -> i to c }).forEach { (i, c) ->
                            val selected = i == store.seedIndex
                            Box(
                                Modifier.size(38.dp).background(c, CircleShape)
                                    .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                    .clickable { store.seedIndex = i; store.save() },
                                contentAlignment = Alignment.Center,
                            ) { if (selected) Icon(Icons.Rounded.Check, "Seçili", tint = Color.White, modifier = Modifier.size(20.dp)) }
                        }
                        PillToggle("🎨 Özel renk", store.seedIndex == -2, { store.seedIndex = -2; store.save() })
                    }
                    if (store.seedIndex == -2) {
                        Row(Modifier.fillMaxWidth().height(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.weight(1f).height(12.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                            Box(Modifier.weight(1f).height(12.dp).background(MaterialTheme.colorScheme.secondary, CircleShape))
                            Box(Modifier.weight(1f).height(12.dp).background(MaterialTheme.colorScheme.tertiary, CircleShape))
                        }
                        Text("Ana renk (Ton): ${store.customHue.roundToInt()}°", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        androidx.compose.material3.Slider(
                            value = store.customHue,
                            onValueChange = { store.customHue = it },
                            onValueChangeFinished = { store.save() },
                            valueRange = 0f..359f,
                        )
                        Text("Canlılık (Doygunluk): %${(store.customSat * 100).roundToInt()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        androidx.compose.material3.Slider(
                            value = store.customSat,
                            onValueChange = { store.customSat = it },
                            onValueChangeFinished = { store.save() },
                            valueRange = 0.08f..1f,
                        )
                        Text("Alt ton / Shade stili", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Segmented(listOf("Yumuşak", "Canlı", "Ayrık", "Pastel"), store.paletteStyleIndex) {
                            store.paletteStyleIndex = it; store.save()
                        }
                    } else {
                        Text(
                            if (store.seedIndex == -1) "Material You: duvar kâğıdının renkleri kullanılıyor" else "Hazır vurgu rengi",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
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
                    Text("Çalışma modu", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Segmented(listOf("Hibrit", "Nano", "Bulut"), store.aiMode) { store.aiMode = it; store.save() }
                    Text(
                        when (store.aiMode) {
                            1 -> "Yalnızca cihaz içi NPU (Gemini Nano) kullanır. Gizlidir ve çevrimdışı çalışır."
                            2 -> "Koç, tarif ve tarama için yalnızca Bulut Gemini API kullanır."
                            else -> "Çevrimiçiyken Bulut Gemini kullanır; bağlantı yoksa veya hata olursa cihaz içi Nano'ya düşer."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    val statusText = when {
                        nanoDetail.isNotBlank() -> nanoDetail
                        nanoStatus == null -> "Gemini Nano kontrol ediliyor…"
                        else -> nanoStatus!!.label
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("Cihaz içi Gemini Nano (NPU)", style = MaterialTheme.typography.labelLarge)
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
                            }) { Text("İndir") }
                        }
                    }

                    Text("Bulut API anahtarı (yalnızca bu cihazda saklanır). Anahtarını asla sohbetlerde veya repolarda paylaşma.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    PillTextField(
                        value = store.apiKey,
                        onValueChange = { store.apiKey = it.trim(); store.save() },
                        label = "API anahtarı",
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                    Text("Model hızı", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "En Hızlı · 3.5 Flash-Lite" to "gemini-3.5-flash-lite",
                            "Ultra Hızlı · 3.1 Flash-Lite" to "gemini-3.1-flash-lite",
                            "Akıllı · Helium" to "gemini-helium",
                        ).forEach { (label, id) ->
                            PillToggle(label, store.model == id, { store.model = id; store.save() })
                        }
                    }
                    PillTextField(
                        value = store.model,
                        onValueChange = { store.model = it.trim(); store.save() },
                        label = "Bulut model (önerilen: gemini-3.5-flash-lite)",
                    )
                    PillTextField(
                        value = store.coachMemory,
                        onValueChange = { store.coachMemory = it; store.save() },
                        label = "AI hafıza / kalıcı notlar",
                        placeholder = "Örn: Shake'te lor yerine süzme peynir kullanıyorum",
                        singleLine = false,
                    )
                }
            }
            item {
                Card("Yemek tercihleri & alerjiler") {
                    Text(
                        "Kayıt sırasında uyarı göstermek ve AI koç ile tarifleri güvenle yönlendirmek için kullanılır.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DietaryOptions.forEach { opt ->
                            PillToggle(
                                label = dietaryLabel(opt),
                                selected = opt in store.allergies,
                                onClick = { store.toggleAllergy(opt) },
                            )
                        }
                    }
                    PillTextField(
                        value = store.likedFoods,
                        onValueChange = { store.likedFoods = it; store.save() },
                        label = "Sevdiğin yemekler & mutfak",
                        placeholder = "Örn: menemen, tavuk, yoğurt, Türk ev yemekleri",
                    )
                    PillTextField(
                        value = store.dislikedFoods,
                        onValueChange = { store.dislikedFoods = it; store.save() },
                        label = "Sevmediğin / kaçındığın yemekler",
                        placeholder = "Örn: patlıcan, ciğer, bamya",
                    )
                }
            }
            item {
                Card("Antrenman & ekipmanlar") {
                    Text(
                        "Antrenman sekmesiyle senkronizedir; Koç bu ekipmanlara uygun hareket, set ve tekrar önerir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        EquipmentOptions.forEach { opt ->
                            PillToggle(
                                label = equipmentLabel(opt),
                                selected = opt in store.equipment,
                                onClick = { store.toggleEquipment(opt) },
                            )
                        }
                    }
                    Text("Genel antrenman zamanı (Koç öğün zamanlamasını buna göre önerir)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Sabah", "Öğle", "Akşam", "Esnek").forEach { w ->
                            PillToggle(w, store.workoutTimeHint == w, { store.workoutTimeHint = w; store.save() })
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
                Card("Bildirimler & motivasyon") {
                    Text(
                        "Öğün, su ve motivasyon için günlük hatırlatmalar. Hızlı +1 su takibi için ana ekrana Nourish widget'ını ekleyebilirsin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Öğün hatırlatıcıları (09:00 / 13:00 / 19:00)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(store.mealReminders, { store.mealReminders = it; store.save(); syncReminders() })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Su hatırlatıcısı (11:30)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(store.waterReminders, { store.waterReminders = it; store.save(); syncReminders() })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Günlük motivasyon", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(store.motivationReminders, { store.motivationReminders = it; store.save(); syncReminders() })
                    }
                    if (store.motivationReminders) {
                        Stepper(
                            "Motivasyon saati",
                            "%02d:00".format(store.motivationHour),
                            { store.motivationHour = (store.motivationHour - 1).coerceAtLeast(7); store.save(); syncReminders() },
                            { store.motivationHour = (store.motivationHour + 1).coerceAtMost(23); store.save(); syncReminders() },
                        )
                    }
                }
            }
            item {
                val ctx = LocalContext.current
                var backupMsg by remember { mutableStateOf<String?>(null) }
                var confirmClear by remember { mutableStateOf(false) }

                val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
                ) { uri ->
                    if (uri != null) {
                        runCatching {
                            ctx.contentResolver.openOutputStream(uri)?.use { it.write(store.exportJson().toByteArray()) }
                            backupMsg = "Yedek başarıyla kaydedildi."
                        }.onFailure { backupMsg = "Kaydedilemedi: ${it.message}" }
                    }
                }
                val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
                ) { uri ->
                    if (uri != null) {
                        runCatching {
                            val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                            store.importJson(text).onSuccess { backupMsg = it }.onFailure { backupMsg = "Hata: ${it.message}" }
                        }.onFailure { backupMsg = "Okunamadı: ${it.message}" }
                    }
                }

                Card("Veriler & yedekleme") {
                    Text(
                        "Tüm öğün, özel yemek, su, kilo, antrenman ve koç geçmişini tek JSON dosyasında yedekleyip geri yükleyebilirsin (API anahtarı dahil edilmez).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { exportLauncher.launch("nourish-yedek-${LocalDate.now()}.json") },
                            modifier = Modifier.weight(1f),
                        ) { Text("Yedek al") }
                        FilledTonalButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f),
                        ) { Text("Yedek yükle") }
                    }
                    backupMsg?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                    FilledTonalButton({ confirmClear = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Öğün ve geçmiş kayıtları temizle")
                    }
                    if (confirmClear) {
                        AlertDialog(
                            onDismissRequest = { confirmClear = false },
                            title = { Text("Geçmiş temizlensin mi?") },
                            text = { Text("Tüm öğün, su, kilo ve antrenman kayıtları silinir. Profilin, tercihlerin, ekipmanların ve API anahtarın korunur.") },
                            confirmButton = { TextButton({ store.clearHistory(); confirmClear = false }) { Text("Temizle") } },
                            dismissButton = { TextButton({ confirmClear = false }) { Text("İptal") } },
                        )
                    }
                }
            }
            item {
                BodyMapCard(store)
            }
            item {
                Card("Sağlık, vitamin & döngü") {
                    if (store.userName.isNotBlank()) {
                        Text("Ad: ${store.userName}", style = MaterialTheme.typography.labelLarge)
                    }
                    Text("Özel durum / hastalık", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HealthConditionOptions.forEach { c ->
                            PillToggle(c, c in store.healthConditions, { store.toggleHealthCondition(c) })
                        }
                    }
                    PillTextField(
                        value = store.healthNotes,
                        onValueChange = { store.healthNotes = it; store.save() },
                        label = "İlaçlar / notlar",
                        placeholder = "Örn: demir ilacı, tiroid ilacı",
                        singleLine = false,
                    )
                    Text("Günlük takip edilen vitamin/takviyeler", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SupplementOptions.forEach { s ->
                            PillToggle(s, s in store.supplements, { store.toggleSupplementOption(s) })
                        }
                    }
                    if (p.sex == Sex.Female) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Regl döngüsü takibi", style = MaterialTheme.typography.bodyMedium)
                                val cy = store.cyclePhaseInfo(store.today)
                                Text(
                                    if (cy != null) "${cy.emoji} ${cy.phaseName} (${cy.dayOfCycle}. gün)"
                                    else if (store.cycleEnabled) "Başlangıç tarihi seçmek için sihirbazı aç"
                                    else "Kapalı",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(store.cycleEnabled, {
                                store.cycleEnabled = it
                                if (it && store.lastPeriodStartDay == 0L) store.lastPeriodStartDay = store.today
                                store.save()
                            })
                        }
                    }
                    FilledTonalButton(onClick = onOpenOnboarding, modifier = Modifier.fillMaxWidth()) {
                        Text("Kurulum sihirbazını tekrar aç")
                    }
                }
            }
            item {
                Text(
                    "Nourish v2.9.10 (build 32)",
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
        FilledTonalIconButton(onMinus) { Icon(Icons.Rounded.Remove, "Azalt $label") }
        FilledTonalIconButton(onPlus) { Icon(Icons.Rounded.Add, "Artır $label") }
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
