@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package dev.supergooey.materialglass.diet

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.supergooey.materialglass.components.GlassButtonSize
import dev.supergooey.materialglass.components.GlassIconButton
import dev.supergooey.materialglass.components.GlassSplitButtonDefaults
import dev.supergooey.materialglass.glass.GlassScope
import dev.supergooey.materialglass.ui.theme.Seeds
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Interactive first-launch onboarding wizard in MaterialGlass style.
 * Collects goal/profile, allergies & food preferences, health conditions & daily vitamins,
 * optional menstrual cycle tracking (Female profiles only), and theme preference.
 */
@Composable
fun OnboardingScreen(
    store: DietStore,
    onFinish: () -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }
    var showDatePicker by remember { mutableStateOf(false) }
    val p = store.profile
    val activeSteps = if (p.sex == Sex.Female) listOf(0, 1, 2, 3, 4) else listOf(0, 1, 2, 4)
    val totalSteps = activeSteps.size
    val safeStepIndex = step.coerceIn(0, activeSteps.lastIndex)
    val currentStepId = activeSteps[safeStepIndex]
    val t = store.targets
    val tr = Locale.forLanguageTag("tr-TR")

    fun finishWizard() {
        store.onboardingDone = true
        store.profileSet = true
        store.save()
        onFinish()
    }

    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0

    GlassScope(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.fillMaxSize().widthIn(max = 680.dp)) {
                // Top bar: liquid glass back + progress pills + skip
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (safeStepIndex > 0) {
                        GlassIconButton(
                            onClick = { step = (safeStepIndex - 1).coerceAtLeast(0) },
                            size = GlassButtonSize.Small,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri")
                        }
                    } else {
                        Spacer(Modifier.size(40.dp))
                    }
                    Row(
                        Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        repeat(totalSteps) { i ->
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .background(
                                        if (i <= safeStepIndex) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                                        CircleShape,
                                    ),
                            )
                        }
                    }
                    TextButton(onClick = { finishWizard() }) {
                        Text("Atla")
                    }
                }

                // Content
                AnimatedContent(
                    targetState = currentStepId,
                    modifier = Modifier.weight(1f),
                label = "onboardingStep",
            ) { s ->
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (s) {
                        0 -> {
                            Text("Hoş geldin! 👋", style = Flex.style(700f, 34f))
                            Text(
                                "Hedef kilonu gir, istediğini kendi cümlelerinle anlat ve vücut şablonundan odaklanmak istediğin bölgeleri seç.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            PillTextField(
                                value = store.userName,
                                onValueChange = { store.userName = it; store.save() },
                                label = "Adın (isteğe bağlı)",
                                placeholder = "Örn: Sude",
                            )
                            Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ObSegmented(Sex.entries.map { it.label }, p.sex.ordinal) {
                                        store.updateProfile(p.copy(sex = Sex.entries[it]))
                                    }
                                    ObStepper("Yaş", "${p.age}", { store.updateProfile(p.copy(age = (p.age - 1).coerceAtLeast(14))) }, { store.updateProfile(p.copy(age = (p.age + 1).coerceAtMost(90))) })
                                    ObStepper("Boy", "${p.heightCm} cm", { store.updateProfile(p.copy(heightCm = (p.heightCm - 1).coerceAtLeast(120))) }, { store.updateProfile(p.copy(heightCm = (p.heightCm + 1).coerceAtMost(220))) })
                                    ObStepper("Güncel kilo", "${"%.1f".format(p.weightKg)} kg", { store.updateProfile(p.copy(weightKg = (p.weightKg - 0.5f).coerceAtLeast(30f))) }, { store.updateProfile(p.copy(weightKg = (p.weightKg + 0.5f).coerceAtMost(250f))) })
                                    ObStepper("Hedef kilo", "${"%.1f".format(p.targetKg)} kg", { store.updateProfile(p.copy(targetKg = (p.targetKg - 0.5f).coerceAtLeast(30f))) }, { store.updateProfile(p.copy(targetKg = (p.targetKg + 0.5f).coerceAtMost(250f))) })
                                }
                            }
                            Text("Hedefin", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            ObSegmented(GoalType.entries.map { it.label }, p.goal.ordinal) {
                                store.updateProfile(p.copy(goal = GoalType.entries[it]))
                            }
                            if (p.goal != GoalType.Maintain) {
                                val rates = listOf(0.25f, 0.5f, 0.75f)
                                ObSegmented(rates.map { "$it kg/hf" }, rates.indexOf(p.rateKgPerWeek).coerceAtLeast(0)) {
                                    store.updateProfile(p.copy(rateKgPerWeek = rates[it]))
                                }
                            }
                            Text("Günlük aktivite", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Activity.entries.forEach { a ->
                                    PillToggle(a.label, p.activity == a, { store.updateProfile(p.copy(activity = a)) })
                                }
                            }
                            Text("AI Hedef Planlayıcı — Ne istiyorsun?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            PillTextField(
                                value = store.goalWish,
                                onValueChange = { store.goalWish = it; store.save() },
                                label = "Hedefini ve süreni anlat",
                                placeholder = "Örn: 3 ayda göbek yağını azaltıp sıkılaşmak istiyorum, evde dambıl ve bant var",
                                singleLine = false,
                            )
                            Text(
                                "Buraya yazdıkların, girdiğin tüm ölçüler ve seçtiğin vücut bölgeleri AI Koç hafızasına kaydedilir; plan oluştururken hepsi birlikte kullanılır.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text("Vücut Hedef Şablonu", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            BodyMapCard(store = store, embedded = true)
                        }

                        1 -> {
                            Text("Beslenme & Alerjiler 🥗", style = Flex.style(700f, 30f))
                            Text(
                                "Gluten, laktoz veya alerjilerini işaretle; yemek arama ve AI Koç önerileri buna kesinlikle uysun.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                DietaryOptions.forEach { key ->
                                    PillToggle(dietaryLabel(key), key in store.allergies, { store.toggleAllergy(key) })
                                }
                            }
                            PillTextField(
                                value = store.likedFoods,
                                onValueChange = { store.likedFoods = it; store.save() },
                                label = "Sevdiğin yemekler / tarz",
                                placeholder = "Örn: menemen, tavuk, yulaf, çorba",
                                singleLine = false,
                            )
                            PillTextField(
                                value = store.dislikedFoods,
                                onValueChange = { store.dislikedFoods = it; store.save() },
                                label = "Sevmediğin / yemek istemediğin",
                                placeholder = "Örn: patlıcan, bamya, balık",
                                singleLine = false,
                            )
                        }

                        2 -> {
                            Text("Sağlık & Vitaminler 💊", style = Flex.style(700f, 30f))
                            Text(
                                "Bu bilgiler kalori hesabını tıbbi olarak değiştirmez; AI Koç'un sana daha güvenli ve bilinçli öneriler vermesini sağlar.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text("Özel durum / hassasiyet (varsa)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                HealthConditionOptions.forEach { c ->
                                    PillToggle(c, c in store.healthConditions, { store.toggleHealthCondition(c) })
                                }
                            }
                            PillTextField(
                                value = store.healthNotes,
                                onValueChange = { store.healthNotes = it; store.save() },
                                label = "İlaçlar veya diğer notlar",
                                placeholder = "Örn: demir ilacı kullanıyorum, reflüm var",
                                singleLine = false,
                            )
                            Text("Günlük takip etmek istediğin vitamin/takviyeler", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Seçtiklerin Bugün ekranında tek dokunuşluk onay kutusu olarak görünür.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SupplementOptions.forEach { sup ->
                                    PillToggle(sup, sup in store.supplements, { store.toggleSupplementOption(sup) })
                                }
                            }
                        }

                        3 -> {
                            Text("Döngü Takibi 🌙", style = Flex.style(700f, 30f))
                            Text(
                                "İsteğe bağlıdır. Regl öncesi ve regl günlerindeki ödem (+0.5–1.5 kg) ile iştah değişimlerini tartıda yanlış yorumlamamak için AI Koç'a ve Analiz ekranına bilgi verir.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text("Regl döngüsünü takip et", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                            Text("Luteal fazda +120 kcal esneklik notu gösterir", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Switch(
                                            checked = store.cycleEnabled,
                                            onCheckedChange = {
                                                store.cycleEnabled = it
                                                if (it && store.lastPeriodStartDay == 0L) store.lastPeriodStartDay = store.today
                                                store.save()
                                            },
                                        )
                                    }
                                    if (store.cycleEnabled) {
                                        val dateLabel = if (store.lastPeriodStartDay > 0L) {
                                            LocalDate.ofEpochDay(store.lastPeriodStartDay).format(DateTimeFormatter.ofPattern("d MMMM yyyy", tr))
                                        } else "Seçilmedi"
                                        FilledTonalButton(
                                            onClick = { showDatePicker = true },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Icon(Icons.Rounded.CalendarMonth, null)
                                            Spacer(Modifier.size(8.dp))
                                            Text("Son regl başlangıcı: $dateLabel")
                                        }
                                        ObStepper(
                                            "Ortalama döngü",
                                            "${store.cycleLengthDays} gün",
                                            { store.cycleLengthDays = (store.cycleLengthDays - 1).coerceAtLeast(21); store.save() },
                                            { store.cycleLengthDays = (store.cycleLengthDays + 1).coerceAtMost(40); store.save() },
                                        )
                                    }
                                }
                            }
                        }

                        else -> {
                            Text("Renkler & Planın ✨", style = Flex.style(700f, 30f))
                            Surface(shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        if (store.userName.isNotBlank()) "${store.userName.trim()} için günlük hedef" else "Günlük hedefin",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text("${t.kcal} kcal", style = Flex.style(700f, 40f), color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    Text(
                                        "Protein ${t.protein} g · Karb ${t.carbs} g · Yağ ${t.fat} g",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        "BMR ${t.bmr} kcal · Günlük ihtiyaç ${t.tdee} kcal",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    )
                                }
                            }
                            Text("Görünüm & Tema", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            ObSegmented(listOf("Sistem", "Açık", "Koyu"), store.themeMode) {
                                store.themeMode = it; store.save()
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Seeds.filterNotNull().forEachIndexed { i, c ->
                                    val sel = store.seedIndex == i
                                    Box(
                                        Modifier
                                            .size(38.dp)
                                            .background(c, CircleShape)
                                            .then(if (sel) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                            .clickable { store.seedIndex = i; store.save() },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (sel) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                }
                                PillToggle("🎨 Özel renk", store.seedIndex == -2, { store.seedIndex = -2; store.save() })
                            }
                            Text(
                                "Tüm ayarları istediğin zaman Hedefler sekmesinden değiştirebilirsin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }

                // Bottom Liquid Glass primary button (hidden while keyboard is open so fields stay visible)
                if (!imeVisible) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .glass(
                                    cornerRadius = 28.dp,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
                                    appearance = GlassSplitButtonDefaults.appearance(GlassButtonSize.Medium),
                                )
                                .clickable { if (safeStepIndex < totalSteps - 1) step = safeStepIndex + 1 else finishWizard() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (safeStepIndex < totalSteps - 1) "Devam et" else "Başlayalım",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val initDay = if (store.lastPeriodStartDay > 0L) store.lastPeriodStartDay else store.today
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(initDay).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        store.lastPeriodStartDay = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        store.save()
                    }
                    showDatePicker = false
                }) { Text("Seç") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("İptal") } },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun ObSegmented(labels: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { i, lbl ->
            val sel = i == selectedIndex
            Surface(
                onClick = { onSelect(i) },
                modifier = Modifier.weight(1f),
                shape = CircleShape,
                color = if (sel) MaterialTheme.colorScheme.primary else Color.Transparent,
            ) {
                Box(Modifier.padding(vertical = 10.dp, horizontal = 6.dp), contentAlignment = Alignment.Center) {
                    Text(
                        lbl,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ObStepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        FilledTonalIconButton(onClick = onMinus, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Rounded.Remove, "$label azalt")
        }
        FilledTonalIconButton(onClick = onPlus, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Rounded.Add, "$label artır")
        }
    }
}
