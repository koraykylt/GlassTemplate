package dev.supergooey.materialglass.diet

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.supergooey.materialglass.components.GlassButtonGroup
import dev.supergooey.materialglass.components.GlassButtonSize
import dev.supergooey.materialglass.components.GlassSplitButton
import dev.supergooey.materialglass.glass.GlassScope
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val Multipliers = listOf(0.5f, 1f, 1.5f, 2f)

private fun trimNum(f: Float): String = if (f == f.toInt().toFloat()) f.toInt().toString() else f.toString()

/**
 * Pick a food, and the floating glass controls do the rest: a button group
 * for the meal, and a split button whose chevron opens the portion sizes.
 */
@Composable
fun GlassScope.AddScreen(store: DietStore, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Food?>(null) }
    var meal by remember { mutableStateOf(Meal.forNow()) }
    var mult by remember { mutableFloatStateOf(1f) }
    var portionOpen by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(toast) { if (toast != null) { delay(1800); toast = null } }

    val foods = FoodDb.filter { it.name.contains(query, ignoreCase = true) }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.padding(start = 8.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilledTonalIconButton(onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Text("Add food", style = Flex.style(700f, 28f))
            }
            TextField(
                query, { query = it }, singleLine = true, shape = CircleShape,
                placeholder = { Text("Search foods") }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
                colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(foods, key = { it.name }) { food ->
                    val isSelected = selected == food
                    Surface(
                        Modifier.fillMaxWidth().clickable { selected = food; portionOpen = false; mult = 1f },
                        shape = RoundedCornerShape(28.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            FoodBadge(food.emoji, seed = food.name.hashCode())
                            Column(Modifier.weight(1f)) {
                                Text(food.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                Text("${food.servingLabel} · ${food.servingGrams.roundToInt()} g", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (isSelected) Icon(Icons.Rounded.Check, "Selected", tint = MaterialTheme.colorScheme.primary)
                            else Text("${(food.kcal100 * food.servingGrams / 100).roundToInt()} kcal", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        toast?.let {
            Surface(
                Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp),
                shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            ) { Text(it, Modifier.padding(horizontal = 20.dp, vertical = 10.dp), style = MaterialTheme.typography.labelLarge) }
        }

        // The floating glass layer: the portion, the add button, and the meal.
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val food = selected
            if (food != null && portionOpen) {
                GlassButtonGroup(
                    checked = Multipliers.map { it == mult }, onCheckedChange = { i, c -> if (c) mult = Multipliers[i] },
                    role = Role.RadioButton, size = GlassButtonSize.Small, modifier = Modifier.fillMaxWidth(),
                ) { i -> Text("${trimNum(Multipliers[i])}×", style = MaterialTheme.typography.labelLarge) }
            }
            if (food != null) {
                val grams = food.servingGrams * mult
                GlassSplitButton(
                    onLeadingClick = {
                        store.add(food, grams, meal)
                        toast = "Added ${food.name} to ${meal.label}"
                        selected = null; portionOpen = false; mult = 1f
                    },
                    checked = portionOpen, onCheckedChange = { portionOpen = it },
                    trailingContentDescription = "Portion size",
                ) { Text("Add ${grams.roundToInt()} g · ${(food.kcal100 * grams / 100).roundToInt()} kcal", style = MaterialTheme.typography.labelLarge) }
            }
            GlassButtonGroup(
                checked = Meal.entries.map { it == meal }, onCheckedChange = { i, c -> if (c) meal = Meal.entries[i] },
                role = Role.RadioButton, size = GlassButtonSize.Small, modifier = Modifier.fillMaxWidth(),
            ) { i -> Text(Meal.entries[i].label, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
        }
    }
}
