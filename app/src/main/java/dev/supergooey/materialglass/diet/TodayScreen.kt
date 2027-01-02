@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package dev.supergooey.materialglass.diet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.supergooey.materialglass.components.GlassRadialMenuState
import dev.supergooey.materialglass.components.glassRadialMenuSource
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    store: DietStore,
    menu: GlassRadialMenuState,
    onSetup: () -> Unit,
    onQuickAddMeal: (Meal) -> Unit,
    onEditEntry: (Entry) -> Unit,
    onAskCoach: (String) -> Unit = {},
    onSuggestDailyMenu: () -> Unit = {},
) {
    val activeDay = store.selectedDay
    val dailyMenu = store.dailyMenuOf(activeDay)
    val isTablet = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 700
    val isToday = activeDay == store.today
    val entries = store.forDay(activeDay)
    val eaten = entries.sumOf { it.kcal.toDouble() }.roundToInt()
    val protein = entries.sumOf { it.p.toDouble() }.roundToInt()
    val carbs = entries.sumOf { it.c.toDouble() }.roundToInt()
    val fat = entries.sumOf { it.f.toDouble() }.roundToInt()
    val t = store.targets
    val goalKcal = store.effectiveTargetKcal(activeDay)
    val burned = store.burnedKcal(activeDay)
    val streak = store.streak()
    val cycleInfo = store.cyclePhaseInfo(activeDay)
    val tr = Locale.forLanguageTag("tr-TR")
    val activeDate = LocalDate.ofEpochDay(activeDay)
    var showCalendar by remember { mutableStateOf(false) }
    var showHunger by remember { mutableStateOf(false) }

    val baseGreet = when (LocalTime.now().hour) { in 4..11 -> "Günaydın"; in 12..17 -> "Tünaydın"; else -> "İyi akşamlar" }
    val title = when {
        isToday -> if (store.userName.isNotBlank()) "$baseGreet, ${store.userName.trim()}" else baseGreet
        activeDay == store.today - 1 -> "Dün"
        else -> activeDate.format(DateTimeFormatter.ofPattern("d MMMM", tr))
    }
    val subtitle = activeDate.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", tr))

    CollapsingScreen(
        title = title,
        subtitle = subtitle,
    ) { listState, padding ->
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = padding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item("daystrip") {
                DayStrip(
                    today = store.today,
                    selectedDay = activeDay,
                    onSelect = { store.selectedDay = it },
                    onOpenCalendar = { showCalendar = true },
                )
            }
            if (!store.profileSet) item("setup") { SetupCard(onSetup) }
            if (isTablet) {
                item("summary_tablet_row") {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Surface(Modifier.weight(1.15f).staggeredEntrance(0), shape = RoundedCornerShape(36.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                if (streak > 0 || burned > 0 || cycleInfo != null) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if (streak > 0) InfoBadge("🔥 $streak gün seri", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                                        if (burned > 0) {
                                            val bonus = (burned * store.exerciseCompensationPct / 100f).roundToInt()
                                            val sportText = if (store.eatBackExercise) "💪 +$bonus kcal (%${store.exerciseCompensationPct} spor)" else "💪 -$burned kcal spor"
                                            InfoBadge(sportText, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                                        }
                                        if (cycleInfo != null) InfoBadge("${cycleInfo.emoji} ${cycleInfo.phaseName} (${cycleInfo.dayOfCycle}. gün)", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                    }
                                }
                                CalorieRing(eaten, goalKcal)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    Stat("Alınan", eaten)
                                    Stat("Hedef", goalKcal)
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("${entries.map { it.meal }.distinct().size}/4", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                                        Text("Öğün", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    MacroBar("Protein", protein, t.protein, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                                    MacroBar("Karb", carbs, t.carbs, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                                    MacroBar("Yağ", fat, t.fat, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(onClick = onSuggestDailyMenu, shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                                        Text(
                                            if (store.dailyMenuLoading) "⏳ Menü hazırlanıyor…" else "✨ Günlük öğün öner",
                                            Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                    Surface(
                                        onClick = { showHunger = true },
                                        shape = CircleShape,
                                        color = if (goalKcal - eaten <= 250) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        Text(
                                            "🍽️ Açım — öneri al",
                                            Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (goalKcal - eaten <= 250) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                        Column(Modifier.weight(0.85f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            WaterCard(store, activeDay, Modifier.staggeredEntrance(1))
                            RoutineCard(store, activeDay)
                        }
                    }
                }
            } else {
                item("summary") {
                    Surface(Modifier.padding(horizontal = 16.dp).fillMaxWidth().staggeredEntrance(0), shape = RoundedCornerShape(36.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            if (streak > 0 || burned > 0 || cycleInfo != null) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (streak > 0) {
                                        InfoBadge("🔥 $streak gün seri", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                                    }
                                    if (burned > 0) {
                                        val bonus = (burned * store.exerciseCompensationPct / 100f).roundToInt()
                                        val sportText = if (store.eatBackExercise) "💪 +$bonus kcal (%${store.exerciseCompensationPct} spor)" else "💪 -$burned kcal spor"
                                        InfoBadge(sportText, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                                    }
                                    if (cycleInfo != null) {
                                        InfoBadge("${cycleInfo.emoji} ${cycleInfo.phaseName} (${cycleInfo.dayOfCycle}. gün)", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                    }
                                }
                            }
                            CalorieRing(eaten, goalKcal)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                Stat("Alınan", eaten)
                                Stat("Hedef", goalKcal)
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${entries.map { it.meal }.distinct().size}/4", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                                    Text("Öğün", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                MacroBar("Protein", protein, t.protein, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                                MacroBar("Karb", carbs, t.carbs, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                                MacroBar("Yağ", fat, t.fat, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    onClick = onSuggestDailyMenu,
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        if (store.dailyMenuLoading) "⏳ Menü hazırlanıyor…" else "✨ Günlük öğün öner",
                                        Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                Surface(
                                    onClick = { showHunger = true },
                                    shape = CircleShape,
                                    color = if (goalKcal - eaten <= 250) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                ) {
                                    Text(
                                        "🍽️ Açım — öneri al",
                                        Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (goalKcal - eaten <= 250) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (store.dailyMenuLoading || store.dailyMenuError != null || dailyMenu != null) {
                item("daily_menu") {
                    DailyMenuCard(
                        store = store,
                        day = activeDay,
                        plan = dailyMenu,
                        loading = store.dailyMenuLoading,
                        error = store.dailyMenuError,
                        onRefresh = onSuggestDailyMenu,
                        onDismissError = { store.dailyMenuError = null },
                    )
                }
            }
            if (showHunger) {
                item("hunger_dialog_holder") {
                    HungerHelperDialog(
                        store = store,
                        day = activeDay,
                        remaining = goalKcal - eaten,
                        cycleInfo = cycleInfo,
                        onDismiss = { showHunger = false },
                        onAskCoach = { q -> showHunger = false; onAskCoach(q) },
                    )
                }
            }
            if (!isTablet) {
                item("water") { WaterCard(store, activeDay, Modifier.staggeredEntrance(1)) }
                item("routine") { RoutineCard(store, activeDay) }
            }

            for (meal in Meal.entries) {
                val mealEntries = entries.filter { it.meal == meal }
                val hasYesterday = store.hasYesterdayMeal(meal, activeDay)
                val mealSuggestion = dailyMenu?.meals?.firstOrNull { it.meal == meal }
                item("h-$meal") {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("${meal.emoji}  ${meal.label}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("${mealEntries.sumOf { it.kcal.toDouble() }.roundToInt()} kcal", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FilledTonalIconButton(
                            onClick = { onQuickAddMeal(meal) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.Rounded.Add, "${meal.label} ekle", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                if (mealEntries.isEmpty()) {
                    item("e-$meal") {
                        Surface(
                            Modifier
                                .padding(horizontal = 16.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .clickable { onQuickAddMeal(meal) },
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f),
                        ) {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        "+ ${meal.label} ekle",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (hasYesterday) {
                                        TextButton(onClick = { store.repeatYesterdayMeal(meal, activeDay) }) {
                                            Icon(Icons.Rounded.Replay, null, modifier = Modifier.size(16.dp))
                                            Text("  Dünkünü tekrarla", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                                if (mealSuggestion != null) {
                                    val r = mealSuggestion.recipe
                                    Surface(
                                        onClick = {
                                            store.addExact(
                                                meal = meal,
                                                name = r.title,
                                                emoji = r.emoji,
                                                grams = r.totalGrams,
                                                kcal = r.totalKcal,
                                                p = r.totalP,
                                                c = r.totalC,
                                                f = r.totalF,
                                                source = "ai",
                                                day = activeDay,
                                                recipeNote = formatRecipeNote(r),
                                            )
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                "✨ ${r.emoji} ${r.title} (${r.totalKcal.roundToInt()} kcal)",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                "Ekle",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                items(mealEntries, key = { it.id }) { entry ->
                    EntryRow(
                        entry,
                        Modifier
                            .animateItem()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .clickable { onEditEntry(entry) }
                            .glassRadialMenuSource(menu, key = entry.id)
                            .graphicsLayer { alpha = if (menu.sourceKey == entry.id) 0f else 1f },
                    )
                }
            }
            item("hint") {
                Text(
                    "Düzenlemek için dokun · Hızlı menü için basılı tut",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp).fillMaxWidth(),
                )
            }
        }
    }

    if (showCalendar) {
        val initialMillis = LocalDate.ofEpochDay(activeDay).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showCalendar = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        store.selectedDay = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    showCalendar = false
                }) { Text("Seç") }
            },
            dismissButton = { TextButton(onClick = { showCalendar = false }) { Text("İptal") } },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun DayStrip(
    today: Long,
    selectedDay: Long,
    onSelect: (Long) -> Unit,
    onOpenCalendar: () -> Unit,
) {
    val tr = Locale.forLanguageTag("tr-TR")
    val haptics = rememberNourishHaptics()
    val days = (today - 6..today).toList()

    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton(onClick = onOpenCalendar, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Rounded.CalendarMonth, "Tarih seç", modifier = Modifier.size(20.dp))
            }
            days.forEach { d ->
                val date = LocalDate.ofEpochDay(d)
                val selected = d == selectedDay
                val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow
                val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                Surface(
                    onClick = { haptics.tick(); onSelect(d) },
                    shape = RoundedCornerShape(20.dp),
                    color = bg,
                ) {
                    Column(
                        Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            date.dayOfWeek.getDisplayName(TextStyle.SHORT, tr).take(3),
                            style = MaterialTheme.typography.labelSmall,
                            color = fg.copy(alpha = if (selected) 0.9f else 0.7f),
                        )
                        Text(
                            "${date.dayOfMonth}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = fg,
                        )
                    }
                }
            }
        }
        if (selectedDay != today) {
            Box(Modifier.padding(horizontal = 20.dp)) {
                Surface(
                    onClick = { haptics.tick(); onSelect(today) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        "Bugüne dön",
                        Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun RoutineCard(store: DietStore, day: Long) {
    val haptics = rememberNourishHaptics()
    val cups = store.caffeine(day)
    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (store.supplements.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                store.supplements.forEach { sup ->
                    val taken = store.hasSupplement(sup, day)
                    Surface(
                        onClick = { haptics.tick(); store.toggleSupplement(sup, day) },
                        shape = CircleShape,
                        color = if (taken) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (taken) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                            else Text("💊", style = MaterialTheme.typography.labelLarge)
                            Text(sup, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Row(
                Modifier.padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("☕ Kafein", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text("$cups fincan", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                FilledTonalIconButton(onClick = { haptics.tick(); store.addCaffeine(-1, day) }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Remove, "Kafein azalt", modifier = Modifier.size(16.dp))
                }
                FilledTonalIconButton(onClick = { haptics.tick(); store.addCaffeine(1, day) }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Add, "Kafein artır", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun HungerHelperDialog(
    store: DietStore,
    day: Long,
    remaining: Int,
    cycleInfo: CyclePhaseInfo?,
    onDismiss: () -> Unit,
    onAskCoach: (String) -> Unit,
) {
    val budget = store.weeklyCalorieBudget()
    val restricts = store.allergies
    val options = remember(restricts) {
        HungerRescueFoods.filter { f ->
            val noDairy = ("Lactose intolerant" in restricts || "Dairy-free" in restricts) && f.tags.contains("lactose")
            val noEgg = "Egg allergy" in restricts && f.tags.contains("egg")
            !noDairy && !noEgg
        }
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Açlık / Doymama Yardımcısı") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val advice = buildString {
                    if (remaining > 0) append("Bugün hâlâ $remaining kcal alanın var. ")
                    else append("Bugünkü hedefin doldu (${-remaining} kcal üstündesin). ")
                    when {
                        budget > 150 -> append("Haftalık bütçende +$budget kcal boşluk var; istersen ~150 kcal esneyebilirsin.")
                        budget < -150 -> append("Haftalık bütçe sıkışık ($budget kcal); sıfır veya çok düşük kalorili hacimli seçenekler daha iyi.")
                        else -> append("Haftalık dengen güzel; yüksek hacimli, düşük kalorili kurtarıcılara yönelebilirsin.")
                    }
                    if (cycleInfo != null && cycleInfo.extraKcalHint > 0) {
                        append("\n\n${cycleInfo.emoji} ${cycleInfo.phaseName}: +${cycleInfo.extraKcalHint} kcal hormonal esneklik tamamen normal.")
                    }
                }
                Text(advice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                options.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(item.emoji, style = MaterialTheme.typography.titleMedium)
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    Text("${item.kcal.roundToInt()} kcal · ${item.grams.roundToInt()} g", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                TextButton(onClick = {
                                    val note = buildString {
                                        if (item.ingredients.isNotBlank()) append("Malzemeler: ${item.ingredients}")
                                        if (item.recipe.isNotBlank()) {
                                            if (isNotEmpty()) append("\n\n")
                                            append("Tarif: ${item.recipe}")
                                        }
                                    }
                                    store.addExact(item.name, item.emoji, item.grams, item.kcal, item.p, item.c, item.f, Meal.Snack, "rescue", day, note)
                                    onDismiss()
                                }) { Text("+ Ekle") }
                            }
                            if (item.ingredients.isNotBlank()) {
                                Text(
                                    "Malzemeler: ${item.ingredients}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            if (item.recipe.isNotBlank()) {
                                Text(
                                    "Tarif: ${item.recipe}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onAskCoach("Bugün kalorim doldu (kalan $remaining kcal) ama hâlâ açım/doymadım. Alerjilerime ve evdeki imkanlara göre tok tutan en mantıklı çözüm ne?")
            }) { Text("AI Koç'a sor") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Kapat") } },
    )
}

@Composable
private fun InfoBadge(text: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color) {
    Surface(shape = CircleShape, color = bg) {
        Text(
            text,
            Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = fg,
        )
    }
}

@Composable
private fun SetupCard(onSetup: () -> Unit) {
    Surface(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(32.dp)).clickable(onClick = onSetup),
        shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.tertiaryContainer,
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(52.dp).background(MaterialTheme.colorScheme.tertiary, MaterialShapes.Cookie9Sided.toShape()), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.onTertiary)
            }
            Column(Modifier.weight(1f)) {
                Text("Planını oluştur", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                Text("Kalori ve makro hedeflerin boyuna, kilona ve hedefine göre hesaplanır. Ayarlamak için dokun.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedCounter(value = value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WaterCard(store: DietStore, day: Long, modifier: Modifier = Modifier) {
    val ml = store.waterMlOf(day)
    val n = store.glasses(day)
    val extra = store.extraWaterGlasses(day)
    val goal = store.effectiveWaterGoal(day)
    val goalMl = goal * 250
    val haptics = rememberNourishHaptics()
    Surface(modifier.padding(horizontal = 16.dp).fillMaxWidth(), shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)) {
        Column(Modifier.padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Su", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(goal.coerceAtMost(12)) { i ->
                            val filled = i < n
                            val scale by androidx.compose.animation.core.animateFloatAsState(
                                targetValue = if (filled) 1f else 0.78f,
                                animationSpec = NourishMotion.bouncyPop(),
                                label = "dropScale",
                            )
                            val alpha by androidx.compose.animation.core.animateFloatAsState(
                                targetValue = if (filled) 1f else 0.25f,
                                animationSpec = NourishMotion.effects(),
                                label = "dropAlpha",
                            )
                            Text("💧", Modifier.graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    Text(
                        "$ml / $goalMl ml (${"%.2f".format(ml / 1000f).replace('.', ',')} L)" + if (extra > 0) " · +${extra * 250} ml spor" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                FilledTonalIconButton(onClick = { haptics.tick(); store.addWaterMl(-250, day) }) { Icon(Icons.Rounded.Remove, "250 ml çıkar") }
                FilledTonalIconButton(onClick = { haptics.tick(); store.addWaterMl(250, day) }) { Icon(Icons.Rounded.Add, "250 ml ekle") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(250 to "+250 ml", 500 to "+0.5 L", 1000 to "+1 L", 1500 to "+1.5 L").forEach { (amt, lbl) ->
                    Surface(
                        onClick = { haptics.tick(); store.addWaterMl(amt, day) },
                        modifier = Modifier.weight(1f),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    ) {
                        Box(Modifier.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                            Text(lbl, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyMenuCard(
    store: DietStore,
    day: Long,
    plan: DailyMealPlan?,
    loading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onDismissError: () -> Unit,
) {
    var expandedMeal by remember { mutableStateOf<Meal?>(null) }
    val haptics = rememberNourishHaptics()
    Surface(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "✨ Bugünün AI Öğün Planı",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    if (plan != null) {
                        Text(
                            "Toplam: ${plan.totalKcal.roundToInt()} kcal · ${plan.totalP.roundToInt()} g protein",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                }
                TextButton(enabled = !loading, onClick = onRefresh) {
                    Text(if (loading) "…" else "Yenile")
                }
            }
            if (loading) {
                Text(
                    "Sana özel 4 öğünlük diyet menün, ev ölçülü malzemeler ve tarifler hesaplanıyor…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (error != null) {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.errorContainer) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
                        TextButton(onClick = onDismissError) { Text("Tamam") }
                    }
                }
            }
            if (plan != null) {
                if (plan.note.isNotBlank()) {
                    Text(plan.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                plan.meals.forEach { ms ->
                    val r = ms.recipe
                    val isExp = expandedMeal == ms.meal
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${ms.meal.label} · ${r.prepMinutes} dk",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        "${r.emoji} ${r.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        "${r.totalKcal.roundToInt()} kcal · P ${r.totalP.roundToInt()}g · K ${r.totalC.roundToInt()}g · Y ${r.totalF.roundToInt()}g",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(onClick = { expandedMeal = if (isExp) null else ms.meal }) {
                                    Text(if (isExp) "Gizle" else "Tarif")
                                }
                                Surface(
                                    onClick = {
                                        haptics.tick()
                                        store.addExact(
                                            meal = ms.meal,
                                            name = r.title,
                                            emoji = r.emoji,
                                            grams = r.totalGrams,
                                            kcal = r.totalKcal,
                                            p = r.totalP,
                                            c = r.totalC,
                                            f = r.totalF,
                                            source = "ai",
                                            day = day,
                                            recipeNote = formatRecipeNote(r),
                                        )
                                    },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                ) {
                                    Text(
                                        "Ekle",
                                        Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                }
                            }
                            if (isExp) {
                                Text("Malzemeler", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                r.ingredients.forEach { ing ->
                                    Text(
                                        "• ${ing.householdMeasure} ${ing.name} (${ing.grams.toInt()} g · ${ing.kcal.roundToInt()} kcal)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (r.steps.isNotEmpty()) {
                                    Text("Hazırlanışı", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    r.steps.forEachIndexed { idx, s ->
                                        Text("${idx + 1}. $s", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }
                }
                TextButton(
                    onClick = {
                        haptics.tick()
                        plan.meals.forEach { ms ->
                            val r = ms.recipe
                            store.addExact(
                                meal = ms.meal,
                                name = r.title,
                                emoji = r.emoji,
                                grams = r.totalGrams,
                                kcal = r.totalKcal,
                                p = r.totalP,
                                c = r.totalC,
                                f = r.totalF,
                                source = "ai",
                                day = day,
                                recipeNote = formatRecipeNote(r),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("4 öğünün tamamını bugüne ekle")
                }
            }
        }
    }
}

