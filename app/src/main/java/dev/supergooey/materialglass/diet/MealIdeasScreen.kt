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
    "High-protein shake",
    "Student meal",
    "Turkish home meal",
    "Breakfast",
    "Post-workout",
    "Light dinner",
)

/**
 * Detailed Gemini-powered meal & shake suggestions using ingredients on hand,
 * with every single ingredient's calories verified in-app via Atwater math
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
    val recipes = remember { mutableStateListOf<MealRecipe>() }

    LaunchedEffect(toast) { if (toast != null) { delay(1800); toast = null } }

    val eaten = store.forDay(store.today).sumOf { it.kcal.toDouble() }.roundToInt()
    val remaining = (store.targets.kcal - eaten).coerceAtLeast(250)

    fun generate() {
        if (loading) return
        if (store.apiKey.isBlank()) {
            error = "Önce Goals → Gemini AI bölümünden API anahtarını ekle."
            return
        }
        loading = true
        error = null
        scope.launch {
            try {
                val target = if (style == "High-protein shake") (remaining.coerceIn(280, 650)) else remaining.coerceIn(300, 850)
                val out = GeminiClient(store.apiKey, store.model).suggestRecipes(
                    context = coachContext(store),
                    style = style,
                    pantry = pantry.trim(),
                    targetKcal = target,
                )
                recipes.clear()
                recipes.addAll(out)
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
                ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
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
                                label = "Eldeki malzemeler (opsiyonel)",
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
                                Text("  3 tarif öner", maxLines = 1)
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
                                    FilledTonalButton({ onClose(); onOpenGoals() }) { Text("Goals'u Aç") }
                                }
                            }
                        }
                    }
                }

                itemsIndexed(recipes) { _, r ->
                    Surface(
                        Modifier.animateItem().fillMaxWidth(),
                        shape = RoundedCornerShape(32.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                FoodBadge(r.emoji, seed = r.title.hashCode(), size = 48.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(r.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text("${r.prepMinutes} dk · P ${r.totalP.roundToInt()}g · K ${r.totalC.roundToInt()}g · Y ${r.totalF.roundToInt()}g", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("${r.totalKcal.roundToInt()} kcal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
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
                                    store.addExact(
                                        name = r.title,
                                        emoji = r.emoji,
                                        grams = r.totalGrams,
                                        kcal = r.totalKcal,
                                        p = r.totalP,
                                        c = r.totalC,
                                        f = r.totalF,
                                        meal = meal,
                                        source = "ai",
                                    )
                                    toast = "${r.title} (${meal.label}) eklendi"
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                                Text("  ${meal.label} olarak ekle (${r.totalKcal.roundToInt()} kcal)")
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
