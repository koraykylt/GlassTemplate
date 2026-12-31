package dev.supergooey.materialglass.diet

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private val Multipliers = listOf(0.5f, 1f, 1.5f, 2f)

private fun trimNum(f: Float): String = if (f == f.toInt().toFloat()) f.toInt().toString() else "%.1f".format(f)

private fun portionLabel(food: Food): String {
    val refGrams = (food.unitGrams * food.defaultCount).roundToInt()
    if (!food.countable || food.unitLabel == null) return "${food.servingLabel} · ${food.servingGrams.roundToInt()} g"
    return "${trimNum(food.defaultCount)} ${food.unitLabel} · $refGrams g"
}

/**
 * Pick a food (searchable in English and Turkish), then edit count/grams and
 * cooking fats (olive oil, butter, bread) in a dedicated clean view so list
 * rows never bleed through the floating glass controls.
 */
@Composable
fun GlassScope.AddScreen(store: DietStore, onClose: () -> Unit, initialMeal: Meal = Meal.forNow()) {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Food?>(null) }
    var meal by remember(initialMeal) { mutableStateOf(initialMeal) }
    var grams by remember { mutableFloatStateOf(100f) }
    var count by remember { mutableFloatStateOf(1f) }
    var portionOpen by remember { mutableStateOf(false) }
    var showCreateCustom by remember { mutableStateOf(false) }
    val extras = remember { mutableStateMapOf<String, Float>() }
    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(toast) { if (toast != null) { delay(1800); toast = null } }

    BackHandler {
        if (selected != null) {
            selected = null
            portionOpen = false
        } else {
            onClose()
        }
    }

    fun selectFood(food: Food) {
        selected = food
        portionOpen = false
        count = food.defaultCount
        grams = food.unitGrams * food.defaultCount
        extras.clear()
    }

    val foods = FoodDb.filter {
        query.isBlank() ||
            it.name.contains(query, ignoreCase = true) ||
            it.aliases.contains(query, ignoreCase = true)
    }
    val matchingCustom = store.customFoods.filter {
        query.isBlank() || it.name.contains(query, ignoreCase = true)
    }
    val recents = remember(store.entries.size) { store.recentFoods(8) }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val activeFood = selected

    Box(Modifier.fillMaxSize().background(surfaceColor)) {
        if (activeFood == null) {
            // --- Browse & Search view ---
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
                    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri") }
                    Text("Yemek ekle", style = Flex.style(700f, 28f), modifier = Modifier.weight(1f))
                    GlassIconButton(
                        onClick = { showCreateCustom = true },
                        size = GlassButtonSize.Small,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        tintAlpha = 0.35f,
                    ) { Icon(Icons.Rounded.Add, "Özel yemek oluştur") }
                }
                TextField(
                    query, { query = it }, singleLine = true, shape = CircleShape,
                    placeholder = { Text("Yemek ara (Türkçe veya İngilizce)") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                )
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 136.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (matchingCustom.isNotEmpty()) {
                        item("customFoods") {
                            QuickRowSection(
                                "🧩 Özel yemeklerim",
                                matchingCustom.map { FavoriteFood(it.name, it.emoji, it.servingGrams, it.kcal, it.p, it.c, it.f) },
                            ) { cf ->
                                store.addExact(cf.name, cf.emoji, cf.grams, cf.kcal, cf.p, cf.c, cf.f, meal, "custom")
                                toast = "${cf.name} → ${meal.label} eklendi"
                            }
                        }
                    }
                    if (query.isBlank() && store.favorites.isNotEmpty()) {
                        item("favs") {
                            QuickRowSection("⭐ Favoriler", store.favorites) { fav ->
                                store.addExact(fav.name, fav.emoji, fav.grams, fav.kcal, fav.p, fav.c, fav.f, meal, "db")
                                toast = "${fav.name} → ${meal.label} eklendi"
                            }
                        }
                    }
                    if (query.isBlank() && recents.isNotEmpty()) {
                        item("recents") {
                            QuickRowSection("🕒 Son eklenenler", recents) { rec ->
                                store.addExact(rec.name, rec.emoji, rec.grams, rec.kcal, rec.p, rec.c, rec.f, meal, "db")
                                toast = "${rec.name} → ${meal.label} eklendi"
                            }
                        }
                    }
                    items(foods, key = { it.name }) { food ->
                        val refGrams = food.unitGrams * food.defaultCount
                        val warnings = foodAllergenWarnings(food, store.allergies)
                        Surface(
                            Modifier.fillMaxWidth().clickable { selectFood(food) },
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                FoodBadge(food.emoji, seed = food.name.hashCode())
                                Column(Modifier.weight(1f)) {
                                    Text(food.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                    Text(portionLabel(food), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (warnings.isNotEmpty()) {
                                        Text(
                                            "İçerir: ${warnings.joinToString(", ")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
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

            // Soft fade under the floating meal selector so scrolling rows stay readable.
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(112.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, surfaceColor.copy(alpha = 0.92f), surfaceColor))),
            )

            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                GlassButtonGroup(
                    checked = Meal.entries.map { it == meal },
                    onCheckedChange = { i, c -> if (c) meal = Meal.entries[i] },
                    role = Role.RadioButton,
                    size = GlassButtonSize.Small,
                    modifier = Modifier.fillMaxWidth(),
                ) { i -> Text(Meal.entries[i].label, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
            }
        } else {
            // --- Dedicated Ingredient & Portion Editor view ---
            var totalGrams = grams
            var totalKcal = activeFood.kcal100 * grams / 100f
            var totalP = activeFood.p100 * grams / 100f
            var totalC = activeFood.c100 * grams / 100f
            var totalF = activeFood.f100 * grams / 100f
            val extraLabels = mutableListOf<String>()

            CookingExtras.forEach { opt ->
                val amount = extras[opt.id] ?: 0f
                if (amount > 0f) {
                    val extraGrams = if (opt.unit == "dilim") amount * 30f else amount
                    val k = extraGrams / 100f
                    totalGrams += extraGrams
                    totalKcal += opt.kcal100 * k
                    totalP += opt.p100 * k
                    totalC += opt.c100 * k
                    totalF += opt.f100 * k
                    val unitStr = if (opt.unit == "dilim") "${trimNum(amount)} dl" else "${amount.roundToInt()} g"
                    extraLabels += "${opt.label} $unitStr"
                }
            }

            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Row(
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassIconButton(
                        onClick = { selected = null; portionOpen = false },
                        size = GlassButtonSize.Small,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        tintAlpha = 0.25f,
                    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Yemeklere dön") }
                    Text("Porsiyonu düzenle", style = Flex.style(700f, 26f))
                }

                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Hero nutrition summary card.
                    Surface(
                        Modifier.fillMaxWidth().staggeredEntrance(0),
                        shape = RoundedCornerShape(32.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    ) {
                        Column(
                            Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                FoodBadge(activeFood.emoji, seed = activeFood.name.hashCode(), size = 56.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(activeFood.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                                    Text("Toplam ${totalGrams.roundToInt()} g", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    AnimatedCounter(
                                        value = totalKcal.roundToInt(),
                                        style = Flex.style(700f, 34f),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text("kcal", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MacroPill("Protein", "${totalP.roundToInt()} g", Modifier.weight(1f))
                                MacroPill("Karb", "${totalC.roundToInt()} g", Modifier.weight(1f))
                                MacroPill("Yağ", "${totalF.roundToInt()} g", Modifier.weight(1f))
                            }
                        }
                    }

                    // Portion card (count stepper + grams slider).
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Porsiyon", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            if (activeFood.countable && activeFood.unitLabel != null) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text("Adet", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                    GlassIconButton(
                                        onClick = {
                                            val next = (count - 1f).coerceAtLeast(0.5f)
                                            count = next
                                            grams = activeFood.unitGrams * next
                                        },
                                        size = GlassButtonSize.Small,
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    ) { Icon(Icons.Rounded.Remove, "Azalt") }
                                    Text(
                                        "${trimNum(count)} ${activeFood.unitLabel}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    GlassIconButton(
                                        onClick = {
                                            val next = (count + 1f).coerceAtMost(12f)
                                            count = next
                                            grams = activeFood.unitGrams * next
                                        },
                                        size = GlassButtonSize.Small,
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    ) { Icon(Icons.Rounded.Add, "Artır") }
                                }
                            }
                            val maxGrams = (activeFood.unitGrams * maxOf(activeFood.defaultCount * 3f, 4f)).coerceIn(100f, 800f)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Ağırlık", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${grams.roundToInt()} g", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                }
                                Slider(
                                    value = grams.coerceIn(5f, maxGrams),
                                    onValueChange = { g ->
                                        grams = g
                                        if (activeFood.countable) count = (g / activeFood.unitGrams).coerceAtLeast(0.5f)
                                    },
                                    valueRange = 5f..maxGrams,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    // Oil, butter & bread card with aligned rows.
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Yağ, tereyağı & yan ürünler", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            CookingExtras.forEach { opt ->
                                val chosen = extras[opt.id] ?: 0f
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        "${opt.emoji} ${opt.label}",
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.width(104.dp),
                                        maxLines = 1,
                                    )
                                    Row(
                                        Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        opt.steps.forEach { step ->
                                            val label = when {
                                                step == 0f -> "Yok"
                                                opt.unit == "dilim" -> "${trimNum(step)} dl"
                                                else -> "${step.roundToInt()} g"
                                            }
                                            FilterChip(
                                                selected = chosen == step,
                                                onClick = { extras[opt.id] = step },
                                                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(180.dp))
                }
            }

            // Bottom floating glass action bar on a clean surface (no list text behind it).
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
                if (portionOpen) {
                    GlassButtonGroup(
                        checked = Multipliers.map { abs(grams - (activeFood.unitGrams * activeFood.defaultCount * it)) < 1f },
                        onCheckedChange = { i, c ->
                            if (c) {
                                count = activeFood.defaultCount * Multipliers[i]
                                grams = activeFood.unitGrams * count
                            }
                        },
                        role = Role.RadioButton,
                        size = GlassButtonSize.Small,
                        modifier = Modifier.fillMaxWidth(),
                    ) { i -> Text("${trimNum(Multipliers[i])}×", style = MaterialTheme.typography.labelLarge) }
                }

                GlassSplitButton(
                    onLeadingClick = {
                        val baseLabel = if (activeFood.countable && activeFood.unitLabel != null) {
                            "${activeFood.name} (${trimNum(count)})"
                        } else {
                            activeFood.name
                        }
                        val fullName = if (extraLabels.isEmpty()) baseLabel else "$baseLabel + ${extraLabels.joinToString(", ")}"
                        store.addExact(fullName, activeFood.emoji, totalGrams, totalKcal, totalP, totalC, totalF, meal, "db")
                        toast = "${meal.label} öğününe eklendi"
                        selected = null
                        portionOpen = false
                        extras.clear()
                    },
                    checked = portionOpen,
                    onCheckedChange = { portionOpen = it },
                    trailingContentDescription = "Hızlı porsiyon çarpanları",
                ) { Text("Ekle: ${totalGrams.roundToInt()} g · ${totalKcal.roundToInt()} kcal", style = MaterialTheme.typography.labelLarge) }

                GlassButtonGroup(
                    checked = Meal.entries.map { it == meal },
                    onCheckedChange = { i, c -> if (c) meal = Meal.entries[i] },
                    role = Role.RadioButton,
                    size = GlassButtonSize.Small,
                    modifier = Modifier.fillMaxWidth(),
                ) { i -> Text(Meal.entries[i].label, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
            }
        }

        toast?.let {
            Surface(
                Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 68.dp),
                shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            ) { Text(it, Modifier.padding(horizontal = 20.dp, vertical = 10.dp), style = MaterialTheme.typography.labelLarge) }
        }

        if (showCreateCustom) {
            var cName by remember { mutableStateOf("") }
            var cEmoji by remember { mutableStateOf("🍽️") }
            var cGrams by remember { mutableStateOf("250") }
            var cKcal by remember { mutableStateOf("") }
            var cProt by remember { mutableStateOf("") }
            var cCarb by remember { mutableStateOf("") }
            var cFat by remember { mutableStateOf("") }
            val num = { s: String -> s.replace(',', '.').toFloatOrNull() ?: 0f }
            val valid = cName.isNotBlank() && num(cGrams) > 0f && (num(cKcal) > 0f || num(cProt) + num(cCarb) + num(cFat) > 0f)
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showCreateCustom = false },
                title = { Text("Özel yemek / şablon") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillTextField(cEmoji, { cEmoji = it.take(2) }, "İkon", Modifier.width(68.dp))
                            PillTextField(cName, { cName = it }, "Ad (örn: Sabit Shake)", Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillTextField(cGrams, { cGrams = it }, "Gram", Modifier.weight(1f), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
                            PillTextField(cKcal, { cKcal = it }, "kcal", Modifier.weight(1f), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillTextField(cProt, { cProt = it }, "P (g)", Modifier.weight(1f), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
                            PillTextField(cCarb, { cCarb = it }, "K (g)", Modifier.weight(1f), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
                            PillTextField(cFat, { cFat = it }, "Y (g)", Modifier.weight(1f), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
                        }
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(
                        enabled = valid,
                        onClick = {
                            store.addCustomFood(cName, cEmoji, num(cGrams), num(cKcal), num(cProt), num(cCarb), num(cFat))
                            toast = "${cName.trim()} kaydedildi"
                            showCreateCustom = false
                        },
                    ) { Text("Kaydet") }
                },
                dismissButton = { androidx.compose.material3.TextButton({ showCreateCustom = false }) { Text("İptal") } },
            )
        }
    }
}

@Composable
private fun MacroPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)) {
        Column(
            Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun QuickRowSection(
    title: String,
    items: List<FavoriteFood>,
    onPick: (FavoriteFood) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEach { item ->
                Surface(
                    onClick = { onPick(item) },
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(item.emoji, style = MaterialTheme.typography.titleMedium)
                        Column {
                            Text(item.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text("${item.grams.roundToInt()} g · ${item.kcal.roundToInt()} kcal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f))
                        }
                    }
                }
            }
        }
    }
}
