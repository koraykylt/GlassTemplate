package dev.supergooey.materialglass.diet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.supergooey.materialglass.components.GlassRadialMenuState
import dev.supergooey.materialglass.components.glassRadialMenuSource
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TodayScreen(store: DietStore, menu: GlassRadialMenuState, contentPadding: PaddingValues) {
    val entries = store.forDay(store.today)
    val eaten = entries.sumOf { it.kcal }
    val goal = store.calorieGoal
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item("header") {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp)) {
                Text(
                    LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val greeting = when (LocalTime.now().hour) { in 4..11 -> "Good morning"; in 12..17 -> "Good afternoon"; else -> "Good evening" }
                Text(greeting, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
            }
        }
        item("summary") {
            Surface(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    CalorieRing(eaten, goal)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Stat("Eaten", "$eaten")
                        Stat("Goal", "$goal")
                        Stat("Meals", "${entries.map { it.meal }.distinct().size}/4")
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        MacroBar("Protein", entries.sumOf { it.p }, goal * 25 / 100 / 4, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        MacroBar("Carbs", entries.sumOf { it.c }, goal * 50 / 100 / 4, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                        MacroBar("Fat", entries.sumOf { it.f }, goal * 25 / 100 / 9, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                    }
                }
            }
        }
        item("water") { WaterCard(store) }

        for (meal in Meal.entries) {
            val mealEntries = entries.filter { it.meal == meal }
            item("h-$meal") {
                Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${meal.emoji}  ${meal.label}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("${mealEntries.sumOf { it.kcal }} kcal", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (mealEntries.isEmpty()) {
                item("e-$meal") {
                    Text(
                        "Nothing logged yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    )
                }
            }
            items(mealEntries, key = { it.id }) { entry ->
                EntryRow(
                    entry,
                    Modifier
                        .padding(horizontal = 16.dp)
                        .glassRadialMenuSource(menu, key = entry.id)
                        .graphicsLayer { alpha = if (menu.sourceKey == entry.id) 0f else 1f },
                )
            }
        }
        item("hint") {
            Text(
                "Press and hold a food for quick actions", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WaterCard(store: DietStore) {
    val n = store.glasses()
    Surface(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(Modifier.padding(start = 20.dp, top = 14.dp, bottom = 14.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Water", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(store.waterGoal) { i ->
                        Text("💧", Modifier.graphicsLayer { alpha = if (i < n) 1f else 0.25f }, style = MaterialTheme.typography.titleMedium)
                    }
                }
                Text("$n of ${store.waterGoal} glasses", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            FilledTonalIconButton(onClick = { store.addWater(-1) }) { Icon(Icons.Rounded.Remove, "Remove a glass") }
            FilledTonalIconButton(onClick = { store.addWater(1) }) { Icon(Icons.Rounded.Add, "Add a glass") }
        }
    }
}
