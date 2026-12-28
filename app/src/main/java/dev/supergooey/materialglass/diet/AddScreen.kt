package dev.supergooey.materialglass.diet

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import dev.supergooey.materialglass.components.GlassIconButton
import dev.supergooey.materialglass.components.GlassSplitButton
import dev.supergooey.materialglass.glass.GlassScope
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val Multipliers = listOf(0.5f, 1f, 1.5f, 2f)

private fun trimNum(f: Float): String = if (f == f.toInt().toFloat()) f.toInt().toString() else "%.1f".format(f)

/**
 * Pick a food (searchable in English and Turkish), edit count or grams,
 * add cooking oil/butter/bread, and log with exact floating-point math.
 */
@Composable
fun GlassScope.AddScreen(store: DietStore, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Food?>(null) }
    var meal by remember { mutableStateOf(Meal.forNow()) }
    var grams by remember { mutableFloatStateOf(100f) }
    var count by remember { mutableFloatStateOf(1f) }
    var portionOpen by remember { mutableStateOf(false) }
    var extrasOpen by remember { mutableStateOf(false) }
    val extras = remember { mutableStateMapOf<String, Float>() }
    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(toast) { if (toast != null) { delay(1800); toast = null } }

    fun selectFood(food: Food) {
        selected = food
        portionOpen = false
        count = food.defaultCount
        grams = food.unitGrams * food.defaultCount
        extras.clear()
        extrasOpen = food.supportsFat
    }

    val foods = FoodDb.filter {
        query.isBlank() ||
            it.name.contains(query, ignoreCase = true) ||
            it.aliases.contains(query, ignoreCase = true)
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassIconButton(
                    onClick = onClose,
                    size = GlassButtonSize.Small,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tintAlpha = 0.25f,
                ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Text("Add food", style = Flex.style(700f, 28f))
            }
            TextField(
                query, { query = it }, singleLine = true, shape = CircleShape,
                placeholder = { Text("Search foods (English or Turkish)") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = if (selected != null) 440.dp else 140.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(foods, key = { it.name }) { food ->
                    val isSelected = selected == food
                    Surface(
                        Modifier.fillMaxWidth().clickable { selectFood(food) },
                        shape = RoundedCornerShape(28.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            FoodBadge(food.emoji, seed = food.name.hashCode())
                            Column(Modifier.weight(1f)) {
                                Text(food.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                val portionHint = if (food.countable && food.unitLabel != null) {
                                    "${trimNum(food.defaultCount)} ${food.unitLabel}${if (food.defaultCount > 1f && !food.unitLabel.endsWith("s") && food.unitLabel != "köfte" && food.unitLabel != "simit" && food.unitLabel != "lahmacun") "s" else ""} · ${(food.unitGrams * food.defaultCount).roundToInt()} g"
                                } else {
                                    "${food.servingLabel} · ${food.servingGrams.roundToInt()} g"
                                }
                                Text(portionHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (isSelected) {
                                Icon(Icons.Rounded.Check, "Selected", tint = MaterialTheme.colorScheme.primary)
                            } else {
                                val refGrams = food.unitGrams * food.defaultCount
                                Text(
                                    "${(food.kcal100 * refGrams / 100f).roundToInt()} kcal",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        toast?.let {
            Surface(
                Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 68.dp),
                shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            ) { Text(it, Modifier.padding(horizontal = 20.dp, vertical = 10.dp), style = MaterialTheme.typography.labelLarge) }
        }

        // Bottom editor + floating glass layer.
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val food = selected
            if (food != null) {
                // Calculate exact float totals for base food + selected cooking fats/extras.
                var totalGrams = grams
                var totalKcal = food.kcal100 * grams / 100f
                var totalP = food.p100 * grams / 100f
                var totalC = food.c100 * grams / 100f
                var totalF = food.f100 * grams / 100f
                val extraLabels = mutableListOf<String>()

                CookingExtras.forEach { opt ->
                    val amount = extras[opt.id] ?: 0f
                    if (amount > 0f) {
                        val extraGrams = if (opt.unit == "slice") amount * 30f else amount
                        val k = extraGrams / 100f
                        totalGrams += extraGrams
                        totalKcal += opt.kcal100 * k
                        totalP += opt.p100 * k
                        totalC += opt.c100 * k
                        totalF += opt.f100 * k
                        val unitStr = if (opt.unit == "slice") "${trimNum(amount)} sl" else "${amount.roundToInt()} g"
                        extraLabels += "${opt.label} $unitStr"
                    }
                }

                // Inline portion & cooking-ingredient editor card.
                Surface(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 2.dp,
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(food.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(
                                    "${totalGrams.roundToInt()} g · P ${totalP.roundToInt()}  C ${totalC.roundToInt()}  F ${totalF.roundToInt()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                "${totalKcal.roundToInt()} kcal",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        // Count stepper for eggs, köfte, simit, bread slices, etc.
                        if (food.countable && food.unitLabel != null) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Count", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.weight(1f))
                                GlassIconButton(
                                    onClick = {
                                        val next = (count - 1f).coerceAtLeast(0.5f)
                                        count = next
                                        grams = food.unitGrams * next
                                    },
                                    size = GlassButtonSize.ExtraSmall,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ) { Icon(Icons.Rounded.Remove, "Less") }
                                Text(
                                    "${trimNum(count)} ${food.unitLabel}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                GlassIconButton(
                                    onClick = {
                                        val next = (count + 1f).coerceAtMost(12f)
                                        count = next
                                        grams = food.unitGrams * next
                                    },
                                    size = GlassButtonSize.ExtraSmall,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ) { Icon(Icons.Rounded.Add, "More") }
                            }
                        }

                        // Fine-grained grams slider for any food.
                        val maxGrams = (food.unitGrams * maxOf(food.defaultCount * 3f, 4f)).coerceIn(100f, 800f)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${grams.roundToInt()} g", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                            Slider(
                                value = grams.coerceIn(5f, maxGrams),
                                onValueChange = { g ->
                                    grams = g
                                    if (food.countable) count = (g / food.unitGrams).coerceAtLeast(0.5f)
                                },
                                valueRange = 5f..maxGrams,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Oil, butter & sides", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            TextButton({ extrasOpen = !extrasOpen }) {
                                Text(if (extrasOpen) "Hide" else "Edit")
                            }
                        }

                        AnimatedVisibility(visible = extrasOpen) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                CookingExtras.forEach { opt ->
                                    val chosen = extras[opt.id] ?: 0f
                                    Row(
                                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text("${opt.emoji} ${opt.label}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(end = 4.dp))
                                        opt.steps.forEach { step ->
                                            val label = when {
                                                step == 0f -> "None"
                                                opt.unit == "slice" -> "${trimNum(step)} sl"
                                                else -> "${step.roundToInt()} g"
                                            }
                                            FilterChip(
                                                selected = chosen == step,
                                                onClick = { extras[opt.id] = step },
                                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (portionOpen) {
                    GlassButtonGroup(
                        checked = Multipliers.map { kotlin.math.abs(grams - (food.unitGrams * food.defaultCount * it)) < 1f },
                        onCheckedChange = { i, c ->
                            if (c) {
                                count = food.defaultCount * Multipliers[i]
                                grams = food.unitGrams * count
                            }
                        },
                        role = Role.RadioButton,
                        size = GlassButtonSize.Small,
                        modifier = Modifier.fillMaxWidth(),
                    ) { i -> Text("${trimNum(Multipliers[i])}×", style = MaterialTheme.typography.labelLarge) }
                }

                GlassSplitButton(
                    onLeadingClick = {
                        val baseLabel = if (food.countable && food.unitLabel != null) {
                            "${food.name} (${trimNum(count)})"
                        } else {
                            food.name
                        }
                        val fullName = if (extraLabels.isEmpty()) baseLabel else "$baseLabel + ${extraLabels.joinToString(", ")}"
                        store.addExact(fullName, food.emoji, totalGrams, totalKcal, totalP, totalC, totalF, meal, "db")
                        toast = "Added to ${meal.label}"
                        selected = null
                        portionOpen = false
                        extras.clear()
                    },
                    checked = portionOpen,
                    onCheckedChange = { portionOpen = it },
                    trailingContentDescription = "Quick portion multipliers",
                ) { Text("Add ${totalGrams.roundToInt()} g · ${totalKcal.roundToInt()} kcal", style = MaterialTheme.typography.labelLarge) }
            }

            GlassButtonGroup(
                checked = Meal.entries.map { it == meal },
                onCheckedChange = { i, c -> if (c) meal = Meal.entries[i] },
                role = Role.RadioButton,
                size = GlassButtonSize.Small,
                modifier = Modifier.fillMaxWidth(),
            ) { i -> Text(Meal.entries[i].label, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
        }
    }
}
