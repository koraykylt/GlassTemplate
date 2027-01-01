@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package dev.supergooey.materialglass.diet

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import dev.supergooey.materialglass.glass.GlassScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val RecipeStyles = listOf(
    "Tümü",
    "Proteinli shake",
    "Öğrenci yemeği",
    "Türk ev yemeği",
    "Kahvaltı",
    "Spor sonrası",
    "Hafif akşam",
)

private data class BuiltInRecipe(val category: String, val recipe: MealRecipe)

private fun ing(name: String, emoji: String, measure: String, grams: Float, kcal100: Float, p100: Float, c100: Float, f100: Float): ParsedIngredient {
    val (v, adj) = Nutrition.reconcile(kcal100, p100, c100, f100)
    return ParsedIngredient(name, emoji, measure, grams, v[0], v[1], v[2], v[3], adj)
}

private val BuiltInRecipes: List<BuiltInRecipe> = listOf(
    BuiltInRecipe(
        "Proteinli shake",
        MealRecipe(
            title = "Kilo & Kas Shake",
            emoji = "🥤",
            prepMinutes = 3,
            summary = "Yüksek kalorili, öğrencilere uygun, mutfak tartısı gerektirmeyen pratik hacim shake'i.",
            ingredients = listOf(
                ing("Süt (yarım yağlı)", "🥛", "1,5 su bardağı", 300f, 46f, 3.3f, 4.8f, 1.5f),
                ing("Yulaf ezmesi", "🥣", "5 yemek kaşığı", 50f, 375f, 13f, 66f, 6.5f),
                ing("Muz", "🍌", "1 orta boy", 118f, 89f, 1.1f, 23f, 0.3f),
                ing("Fıstık ezmesi", "🥜", "1 yemek kaşığı", 18f, 588f, 25f, 20f, 50f),
                ing("Whey protein", "💪", "1 ölçek", 30f, 400f, 80f, 8f, 5f),
            ),
            steps = listOf(
                "Önce sütü blender haznesine ekle.",
                "Yulaf, muz, fıstık ezmesi ve protein tozunu ilave et.",
                "Pürüzsüz olana kadar 30–40 saniye çekip hemen iç.",
            ),
        ),
    ),
    BuiltInRecipe(
        "Proteinli shake",
        MealRecipe(
            title = "Hafif Kakao Protein Shake",
            emoji = "🍫",
            prepMinutes = 2,
            summary = "Düşük kalorili, tok tutan ve tatlı isteğini kesen fit shake.",
            ingredients = listOf(
                ing("Süt (yağsız)", "🥛", "1 su bardağı", 200f, 35f, 3.4f, 5.0f, 0.2f),
                ing("Süzme yoğurt", "🥣", "2 yemek kaşığı", 60f, 97f, 8.7f, 3.7f, 5.0f),
                ing("Muz", "🍌", "½ adet", 60f, 89f, 1.1f, 23f, 0.3f),
                ing("Ham kakao", "🍫", "1 tatlı kaşığı", 5f, 228f, 19.6f, 57.9f, 13.7f),
                ing("Whey protein", "💪", "1 ölçek", 30f, 400f, 80f, 8f, 5f),
            ),
            steps = listOf(
                "Tüm malzemeleri buz küpleriyle blendera al.",
                "Kıvam alana kadar 25 saniye karıştır.",
            ),
        ),
    ),
    BuiltInRecipe(
        "Kahvaltı",
        MealRecipe(
            title = "Lorlu & Yulaflı Fit Omlet",
            emoji = "🍳",
            prepMinutes = 8,
            summary = "Yüksek proteinli, doyurucu ve bütçe dostu kahvaltı.",
            ingredients = listOf(
                ing("Yumurta", "🍳", "3 adet", 165f, 143f, 12.6f, 1.1f, 9.5f),
                ing("Lor peyniri", "🧀", "3 yemek kaşığı", 60f, 100f, 13.5f, 3.0f, 3.5f),
                ing("Yulaf ezmesi", "🥣", "2 yemek kaşığı", 20f, 375f, 13f, 66f, 6.5f),
                ing("Zeytinyağı", "🫒", "1 tatlı kaşığı", 5f, 884f, 0f, 0f, 100f),
            ),
            steps = listOf(
                "Yumurta, lor ve yulafı bir kasede çatalla çırp.",
                "Zeytinyağını tavaya alıp ısıt, karışımı dök.",
                "Kısık ateşte iki tarafını 2–3 dakika pişir.",
            ),
        ),
    ),
    BuiltInRecipe(
        "Kahvaltı",
        MealRecipe(
            title = "Gece Yulafı (Süzme Yoğurtlu)",
            emoji = "🥣",
            prepMinutes = 5,
            summary = "Akşamdan hazırla, sabah derse yetişirken direkt al.",
            ingredients = listOf(
                ing("Yulaf ezmesi", "🥣", "5 yemek kaşığı", 50f, 375f, 13f, 66f, 6.5f),
                ing("Süzme yoğurt", "🥛", "1 kase (küçük)", 150f, 97f, 8.7f, 3.7f, 5.0f),
                ing("Süt (yarım yağlı)", "🥛", "½ su bardağı", 100f, 46f, 3.3f, 4.8f, 1.5f),
                ing("Muz", "🍌", "½ adet", 60f, 89f, 1.1f, 23f, 0.3f),
                ing("Bal", "🍯", "1 tatlı kaşığı", 7f, 304f, 0.3f, 82.4f, 0f),
            ),
            steps = listOf(
                "Yulaf, yoğurt, süt ve balı kavanozda karıştır.",
                "Üzerine muz dilimleri ekleyip buzdolabında beklet.",
            ),
        ),
    ),
    BuiltInRecipe(
        "Öğrenci yemeği",
        MealRecipe(
            title = "Ton Balıklı Bulgur Kasesi",
            emoji = "🐟",
            prepMinutes = 10,
            summary = "Tek tencere + konserve; ucuz, hızlı ve yüksek proteinli öğrenci öğünü.",
            ingredients = listOf(
                ing("Haşlanmış bulgur", "🍚", "1 su bardağı", 160f, 133f, 3.6f, 22f, 3.3f),
                ing("Ton balığı (suda)", "🐟", "1 küçük kutu", 100f, 116f, 26f, 0f, 1f),
                ing("Süzme yoğurt", "🥛", "2 yemek kaşığı", 50f, 97f, 8.7f, 3.7f, 5.0f),
                ing("Zeytinyağı", "🫒", "1 tatlı kaşığı", 5f, 884f, 0f, 0f, 100f),
                ing("Domates & salatalık", "🥗", "1 orta kase", 150f, 20f, 0.9f, 3.9f, 0.2f),
            ),
            steps = listOf(
                "Bulguru tabağa al, üzerine süzülmüş ton balığını koy.",
                "Doğranmış domates, salatalık ve yoğurdu ekle.",
                "Zeytinyağı ve limon gezdirip karıştır.",
            ),
        ),
    ),
    BuiltInRecipe(
        "Spor sonrası",
        MealRecipe(
            title = "Tavuklu Pirinç Kasesi",
            emoji = "🍗",
            prepMinutes = 18,
            summary = "Antrenman sonrası glikojen ve protein depolarını dolduran klasik ikili.",
            ingredients = listOf(
                ing("Izgara tavuk göğsü", "🍗", "1 orta parça", 150f, 165f, 31f, 0f, 3.6f),
                ing("Pirinç pilavı", "🍚", "1 su bardağı", 160f, 158f, 2.5f, 27f, 4.4f),
                ing("Sade yoğurt", "🥛", "3 yemek kaşığı", 75f, 61f, 3.5f, 4.7f, 3.3f),
                ing("Zeytinyağı", "🫒", "1 tatlı kaşığı", 5f, 884f, 0f, 0f, 100f),
            ),
            steps = listOf(
                "Tavuk göğsünü küp doğrayıp zeytinyağı ve baharatla tavada pişir.",
                "Sıcak pilavın üzerine alıp yanında yoğurtla servis et.",
            ),
        ),
    ),
    BuiltInRecipe(
        "Türk ev yemeği",
        MealRecipe(
            title = "Menemen & Tam Buğday",
            emoji = "🍅",
            prepMinutes = 12,
            summary = "Günün her saatine uyan klasik, pratik ve hesaplı Türk yemeği.",
            ingredients = listOf(
                ing("Yumurta", "🍳", "2 adet", 110f, 143f, 12.6f, 1.1f, 9.5f),
                ing("Domates", "🍅", "2 orta boy", 220f, 18f, 0.9f, 3.9f, 0.2f),
                ing("Yeşil biber", "🌶️", "2 adet", 40f, 20f, 0.9f, 4.6f, 0.2f),
                ing("Zeytinyağı", "🫒", "1 yemek kaşığı", 10f, 884f, 0f, 0f, 100f),
                ing("Tam buğday ekmeği", "🍞", "2 dilim", 60f, 247f, 10f, 43f, 3.3f),
            ),
            steps = listOf(
                "Biberi zeytinyağında 2 dakika sotele, rendelenmiş domatesi ekle.",
                "Suyunu biraz çekince yumurtaları kırıp karıştır.",
                "Yanında 2 dilim tam buğday ekmeğiyle servis et.",
            ),
        ),
    ),
    BuiltInRecipe(
        "Hafif akşam",
        MealRecipe(
            title = "Izgara Tavuklu Çoban Kase",
            emoji = "🥗",
            prepMinutes = 12,
            summary = "Düşük kalorili, yüksek proteinli ve ferah akşam öğünü.",
            ingredients = listOf(
                ing("Izgara tavuk göğsü", "🍗", "1 küçük parça", 120f, 165f, 31f, 0f, 3.6f),
                ing("Çoban salata", "🥗", "1 büyük kase", 250f, 38f, 1.0f, 4.8f, 1.8f),
                ing("Beyaz peynir", "🧀", "1 dilim", 30f, 263f, 17f, 2.7f, 20.7f),
                ing("Zeytinyağı", "🫒", "1 tatlı kaşığı", 5f, 884f, 0f, 0f, 100f),
            ),
            steps = listOf(
                "Tavukları dilimleyip tavanın içinde kızart.",
                "Çoban salatanın üstüne tavuk ve küp beyaz peyniri ekle.",
                "Zeytinyağı ve bol limonla tatlandır.",
            ),
        ),
    ),
)

/**
 * Built-in Turkish/student-friendly meal & shake suggestions PLUS Gemini-powered
 * pantry recipes. Every ingredient's calories are verified in-app via Atwater math
 * and expressed in household measures (no kitchen scale required).
 */
@Composable
fun GlassScope.MealIdeasScreen(
    store: DietStore,
    onClose: () -> Unit,
    onOpenGoals: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val scope = rememberCoroutineScope()
    var style by remember { mutableStateOf(RecipeStyles.first()) }
    var pantry by remember { mutableStateOf("") }
    var meal by remember { mutableStateOf(Meal.forNow()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    val aiRecipes = remember { mutableStateListOf<MealRecipe>() }

    LaunchedEffect(toast) { if (toast != null) { delay(1800); toast = null } }

    val eaten = store.forDay(store.today).sumOf { it.kcal.toDouble() }.roundToInt()
    val remaining = (store.targets.kcal - eaten).coerceAtLeast(250)
    val readyRecipes = remember(style) {
        if (style == "Tümü") BuiltInRecipes else BuiltInRecipes.filter { it.category == style }
    }

    fun generate() {
        if (loading) return
        if (store.apiKey.isBlank()) {
            error = "Önce Hedefler → Gemini AI bölümünden API anahtarını ekle."
            return
        }
        loading = true
        error = null
        scope.launch {
            try {
                val target = if (style == "Proteinli shake") (remaining.coerceIn(280, 650)) else remaining.coerceIn(300, 850)
                val out = GeminiClient(store.apiKey, store.model).suggestRecipes(
                    context = coachContext(store),
                    style = if (style == "Tümü") "pratik Türk ev yemeği veya yüksek proteinli shake" else style,
                    pantry = pantry.trim(),
                    targetKcal = target,
                )
                aiRecipes.clear()
                aiRecipes.addAll(out)
                if (out.isEmpty()) error = "Tarif üretilemedi, tekrar dene."
            } catch (e: Exception) {
                error = e.message ?: "Tarifler alınamadı."
            } finally {
                loading = false
            }
        }
    }

    val surfaceColor = MaterialTheme.colorScheme.surface

    Box(Modifier.fillMaxSize().background(surfaceColor)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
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
                Text("Öğün & Shake Önerileri", style = Flex.style(700f, 24f))
            }

            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 140.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item("controls") {
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(32.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Kategori", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                RecipeStyles.forEach { s ->
                                    PillToggle(s, style == s, { style = s })
                                }
                            }
                            PillTextField(
                                value = pantry,
                                onValueChange = { pantry = it },
                                label = "Eldeki malzemeler (AI öneri için)",
                                placeholder = "Örn: yulaf, süt, muz, yumurta, tavuk, fıstık ezmesi",
                                singleLine = false,
                            )
                            Text(
                                "Her malzeme ev ölçüsüyle (kaşık/bardak/adet) verilir; toplam kalori ve makrolar uygulama içinde doğrulanır.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FilledTonalButton(::generate, Modifier.fillMaxWidth(), enabled = !loading) {
                                Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                                Text("  Gemini ile 3 yeni tarif üret", maxLines = 1)
                            }
                        }
                    }
                }

                if (loading) item("loading") {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LoadingIndicator(Modifier.size(48.dp))
                        Text("Malzemeler ve kaloriler hesaplanıyor…", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                error?.let { msg ->
                    item("err") {
                        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.errorContainer) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(msg, color = MaterialTheme.colorScheme.onErrorContainer)
                                if (store.apiKey.isBlank()) {
                                    FilledTonalButton({ onClose(); onOpenGoals() }) { Text("Hedefleri Aç") }
                                }
                            }
                        }
                    }
                }

                if (aiRecipes.isNotEmpty()) {
                    item("aiHeader") {
                        Text("Gemini önerileri", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp))
                    }
                    itemsIndexed(aiRecipes) { _, r ->
                        RecipeCard(r, "ai", meal, store) { toast = "${r.title} (${meal.label}) eklendi" }
                    }
                }

                item("readyHeader") {
                    Text("Hazır pratik tarifler", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp))
                }
                itemsIndexed(readyRecipes) { _, br ->
                    RecipeCard(br.recipe, "preset", meal, store) { toast = "${br.recipe.title} (${meal.label}) eklendi" }
                }
            }
        }

        toast?.let {
            Surface(
                Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 68.dp),
                shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            ) { Text(it, Modifier.padding(horizontal = 20.dp, vertical = 10.dp), style = MaterialTheme.typography.labelLarge) }
        }

        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, surfaceColor.copy(alpha = 0.94f), surfaceColor)))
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
    }
}

@Composable
private fun RecipeCard(
    r: MealRecipe,
    source: String,
    meal: Meal,
    store: DietStore,
    onAdded: () -> Unit,
) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FoodBadge(r.emoji, seed = r.title.hashCode(), size = 48.dp)
                Column(Modifier.weight(1f)) {
                    Text(r.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${r.prepMinutes} dk · P ${r.totalP.roundToInt()}g · K ${r.totalC.roundToInt()}g · Y ${r.totalF.roundToInt()}g",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "${r.totalKcal.roundToInt()} kcal",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (r.summary.isNotBlank()) {
                Text(r.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Malzemeler", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            r.ingredients.forEach { ing ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "${ing.emoji} ${ing.name} · ${ing.householdMeasure} (≈${ing.grams.roundToInt()}g)",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                    )
                    Text("${ing.kcal.roundToInt()} kcal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (r.steps.isNotEmpty()) {
                Text("Hazırlanışı", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                r.steps.forEachIndexed { idx, step ->
                    Text("${idx + 1}. $step", style = MaterialTheme.typography.bodySmall)
                }
            }
            FilledTonalButton(
                onClick = {
                    val note = buildString {
                        if (r.ingredients.isNotEmpty()) {
                            append("Malzemeler:\n")
                            r.ingredients.forEach { ing ->
                                append("• ${ing.emoji} ${ing.name}: ${ing.householdMeasure} (≈${ing.grams.roundToInt()} g)\n")
                            }
                        }
                        if (r.steps.isNotEmpty()) {
                            append("\nHazırlanışı:\n")
                            r.steps.forEachIndexed { idx, step ->
                                append("${idx + 1}. $step\n")
                            }
                        }
                    }.trim()
                    store.addExact(
                        name = r.title,
                        emoji = r.emoji,
                        grams = r.totalGrams,
                        kcal = r.totalKcal,
                        p = r.totalP,
                        c = r.totalC,
                        f = r.totalF,
                        meal = meal,
                        source = source,
                        recipeNote = note,
                    )
                    onAdded()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                Text("  ${meal.label} olarak ekle (${r.totalKcal.roundToInt()} kcal)")
            }
        }
    }
}
