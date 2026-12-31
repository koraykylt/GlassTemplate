@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package dev.supergooey.materialglass.diet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.supergooey.materialglass.components.GlassRadialMenuState
import dev.supergooey.materialglass.components.glassRadialMenuSource
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TodayScreen(store: DietStore, menu: GlassRadialMenuState, onSetup: () -> Unit) {
    val entries = store.forDay(store.today)
    // Sum exact floats, round once: rounding each line first drifts by a few kcal.
    val eaten = entries.sumOf { it.kcal.toDouble() }.roundToInt()
    val protein = entries.sumOf { it.p.toDouble() }.roundToInt()
    val carbs = entries.sumOf { it.c.toDouble() }.roundToInt()
    val fat = entries.sumOf { it.f.toDouble() }.roundToInt()
    val t = store.targets
    val greeting = when (LocalTime.now().hour) { in 4..11 -> "Günaydın"; in 12..17 -> "Tünaydın"; else -> "İyi akşamlar" }

    CollapsingScreen(
        title = greeting,
        subtitle = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("tr-TR"))),
    ) { listState, padding ->
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = padding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!store.profileSet) item("setup") { SetupCard(onSetup) }
            item("summary") {
                Surface(Modifier.padding(horizontal = 16.dp).fillMaxWidth().staggeredEntrance(0), shape = RoundedCornerShape(36.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        CalorieRing(eaten, t.kcal)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            Stat("Alınan", eaten)
                            Stat("Hedef", t.kcal)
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
                    }
                }
            }
            item("water") { WaterCard(store, Modifier.staggeredEntrance(1)) }

            for (meal in Meal.entries) {
                val mealEntries = entries.filter { it.meal == meal }
                item("h-$meal") {
                    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${meal.emoji}  ${meal.label}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("${mealEntries.sumOf { it.kcal.toDouble() }.roundToInt()} kcal", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (mealEntries.isEmpty()) {
                    item("e-$meal") {
                        Text("Henüz kayıt yok", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
                    }
                }
                items(mealEntries, key = { it.id }) { entry ->
                    EntryRow(
                        entry,
                        Modifier.animateItem().padding(horizontal = 16.dp).glassRadialMenuSource(menu, key = entry.id)
                            .graphicsLayer { alpha = if (menu.sourceKey == entry.id) 0f else 1f },
                    )
                }
            }
            item("hint") {
                Text(
                    "Hızlı işlemler için bir yemeğe basılı tut", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp).fillMaxWidth(),
                )
            }
        }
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
private fun WaterCard(store: DietStore, modifier: Modifier = Modifier) {
    val n = store.glasses()
    val haptics = rememberNourishHaptics()
    Surface(modifier.padding(horizontal = 16.dp).fillMaxWidth(), shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(Modifier.padding(start = 20.dp, top = 14.dp, bottom = 14.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Su", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(store.waterGoal) { i ->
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
                        Text("💧", Modifier.graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }, style = MaterialTheme.typography.titleMedium)
                    }
                }
                Text("$n / ${store.waterGoal} bardak", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            FilledTonalIconButton(onClick = { haptics.tick(); store.addWater(-1) }) { Icon(Icons.Rounded.Remove, "Bir bardak çıkar") }
            FilledTonalIconButton(onClick = { haptics.tick(); store.addWater(1) }) { Icon(Icons.Rounded.Add, "Bir bardak ekle") }
        }
    }
}
