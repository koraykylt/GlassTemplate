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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.supergooey.materialglass.ui.theme.Seeds
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun InsightsScreen(store: DietStore, contentPadding: PaddingValues) {
    val days = (store.today - 6..store.today).toList()
    val totals = days.map { store.kcal(it) }
    val goal = store.calorieGoal
    val logged = totals.filter { it > 0 }
    val avg = if (logged.isEmpty()) 0 else logged.average().toInt()
    val onTarget = totals.count { it in (goal * 0.9).toInt()..(goal * 1.1).toInt() }
    val avgProtein = days.map { d -> store.forDay(d).sumOf { it.p } }.filter { it > 0 }.let { if (it.isEmpty()) 0 else it.average().toInt() }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.padding(horizontal = 24.dp)) {
                Text("This week", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Insights", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
            }
        }
        item {
            Surface(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Calories per day", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    WeekChart(totals, goal)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        days.forEach { d ->
                            Text(
                                LocalDate.ofEpochDay(d).dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (d == store.today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (d == store.today) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
        item {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("Daily average", "$avg", "kcal", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f))
                StatCard("On target", "$onTarget/7", "days", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Modifier.weight(1f))
                StatCard("Protein", "$avgProtein", "g / day", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Modifier.weight(1f))
            }
        }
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
                Offset(i * slot + (slot - barW) / 2, size.height - h), Size(barW, h.coerceAtLeast(6.dp.toPx())),
                CornerRadius(barW / 2),
            )
        }
        val y = size.height * (1 - goal / max)
        drawLine(line, Offset(0f, y), Offset(size.width, y), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f)))
    }
}

@Composable
private fun StatCard(label: String, value: String, unit: String, container: androidx.compose.ui.graphics.Color, content: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Surface(modifier, shape = RoundedCornerShape(24.dp), color = container, contentColor = content) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(unit, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun ProfileScreen(store: DietStore, contentPadding: PaddingValues) {
    val accents = Seeds.filterNotNull()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.padding(horizontal = 24.dp)) {
                Text("Your plan", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Goals", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
            }
        }
        item {
            Card("Daily calories") {
                Text("${store.calorieGoal} kcal", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Slider(
                    value = store.calorieGoal.toFloat(), onValueChange = { store.calorieGoal = (it / 50).toInt() * 50 },
                    onValueChangeFinished = { store.save() }, valueRange = 1200f..3500f,
                )
                Text(
                    "Protein ${store.calorieGoal * 25 / 100 / 4} g · Carbs ${store.calorieGoal * 50 / 100 / 4} g · Fat ${store.calorieGoal * 25 / 100 / 9} g",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            Card("Water goal") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${store.waterGoal} glasses", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    FilledTonalIconButton({ store.waterGoal = (store.waterGoal - 1).coerceAtLeast(4); store.save() }) { Icon(Icons.Rounded.Remove, "Fewer") }
                    FilledTonalIconButton({ store.waterGoal = (store.waterGoal + 1).coerceAtMost(14); store.save() }) { Icon(Icons.Rounded.Add, "More") }
                }
            }
        }
        item {
            Card("Accent color") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    accents.forEachIndexed { i, c ->
                        val selected = i == store.seedIndex
                        Box(
                            Modifier.size(40.dp).background(c, CircleShape)
                                .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .clickable { store.seedIndex = i; store.save() },
                            contentAlignment = Alignment.Center,
                        ) { if (selected) Icon(Icons.Rounded.Check, "Selected", tint = androidx.compose.ui.graphics.Color.White) }
                    }
                }
            }
        }
        item {
            Card("Appearance") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Dark mode", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(store.dark, { store.dark = it; store.save() })
                }
            }
        }
    }
}

@Composable
private fun Card(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Surface(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}
