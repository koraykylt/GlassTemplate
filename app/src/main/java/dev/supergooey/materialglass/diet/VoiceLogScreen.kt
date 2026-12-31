@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package dev.supergooey.materialglass.diet

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import dev.supergooey.materialglass.components.GlassSplitButton
import dev.supergooey.materialglass.glass.GlassScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Natural spoken or typed meal logger designed for no-scale kitchens:
 * speak or write "2 yumurta, 1 yemek kaşığı zeytinyağı, 1 dilim beyaz peynir"
 * and Gemini converts household measures into reconciled grams & macros.
 */
@Composable
fun GlassScope.VoiceLogScreen(
    store: DietStore,
    onClose: () -> Unit,
    onOpenGoals: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val scope = rememberCoroutineScope()
    var transcript by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var meal by remember { mutableStateOf(Meal.forNow()) }
    val items = remember { mutableStateListOf<ParsedIngredient>() }
    val gramsList = remember { mutableStateListOf<Float>() }

    fun analyze() {
        val text = transcript.trim()
        if (text.isEmpty() || loading) return
        if (store.apiKey.isBlank()) {
            error = "Önce Hedefler → Gemini AI bölümünden API anahtarını ekle."
            return
        }
        loading = true
        error = null
        scope.launch {
            try {
                val (parsed, note) = GeminiClient(store.apiKey, store.model).parseMealText(text)
                items.clear()
                gramsList.clear()
                items.addAll(parsed)
                gramsList.addAll(parsed.map { it.grams })
                notes = note
                if (parsed.isEmpty()) error = "Besin algılanamadı. Örn: '2 haşlanmış yumurta, 1 dilim peynir, 1 çay bardağı çay'"
            } catch (e: Exception) {
                error = e.message ?: "Analiz sırasında hata oluştu."
            } finally {
                loading = false
            }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                transcript = if (transcript.isBlank()) spoken else "$transcript, $spoken"
                analyze()
            }
        }
    }

    fun startSpeech() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Ne yediğini söyle (ör. 2 yumurta, 1 kaşık yağ)")
        }
        runCatching { speechLauncher.launch(intent) }.onFailure {
            error = "Bu cihazda ses tanıma açılamadı; aşağıya yazarak ekleyebilirsin."
        }
    }

    val totalKcal = items.indices.sumOf { (items[it].kcal100 * gramsList[it] / 100f).toDouble() }.roundToInt()
    val totalP = items.indices.sumOf { (items[it].p100 * gramsList[it] / 100f).toDouble() }.roundToInt()
    val totalC = items.indices.sumOf { (items[it].c100 * gramsList[it] / 100f).toDouble() }.roundToInt()
    val totalF = items.indices.sumOf { (items[it].f100 * gramsList[it] / 100f).toDouble() }.roundToInt()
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
                Text("Sesli / Hızlı Kayıt", style = Flex.style(700f, 26f))
            }

            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 210.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item("input") {
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(32.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                "Tartı yok sorun değil: kaşık, bardak, kase, dilim, adet veya göz kararı söyle/yaz.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            PillTextField(
                                value = transcript,
                                onValueChange = { transcript = it },
                                label = "Ne yedin?",
                                placeholder = "Örn: 2 yumurta, 1 tatlı kaşığı tereyağı, 2 dilim ekmek",
                                singleLine = false,
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(::startSpeech, Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.Mic, null, modifier = Modifier.size(18.dp))
                                    Text("  Konuş", maxLines = 1)
                                }
                                FilledTonalButton(::analyze, Modifier.weight(1f), enabled = transcript.isNotBlank() && !loading) {
                                    Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                                    Text("  Hesapla", maxLines = 1)
                                }
                            }
                        }
                    }
                }

                if (loading) item("loading") {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LoadingIndicator(Modifier.size(44.dp))
                        Text("Ev ölçüleri grama ve kaloriye çevriliyor…", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                error?.let { msg ->
                    item("err") {
                        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.errorContainer) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(msg, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                                if (store.apiKey.isBlank()) {
                                    FilledTonalButton({ onClose(); onOpenGoals() }) { Text("Hedefleri Aç") }
                                }
                            }
                        }
                    }
                }

                if (notes.isNotBlank() && items.isNotEmpty()) item("notes") {
                    Text(notes, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp))
                }

                if (items.isNotEmpty()) item("totals") {
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Doğrulanmış toplam", style = MaterialTheme.typography.labelLarge)
                                Text("P ${totalP}g · K ${totalC}g · Y ${totalF}g", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            AnimatedCounter(value = totalKcal, suffix = " kcal", style = Flex.style(700f, 26f), color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                itemsIndexed(items) { idx, item ->
                    val g = gramsList[idx]
                    val k = g / 100f
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                FoodBadge(item.emoji, seed = item.name.hashCode(), size = 44.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                    Text(
                                        "${item.householdMeasure} · ≈ ${g.roundToInt()} g · P ${(item.p100 * k).roundToInt()} K ${(item.c100 * k).roundToInt()} Y ${(item.f100 * k).roundToInt()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text("${(item.kcal100 * k).roundToInt()} kcal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                IconButton({
                                    items.removeAt(idx)
                                    gramsList.removeAt(idx)
                                }) { Icon(Icons.Rounded.Close, "Kaldır") }
                            }
                            val maxG = (item.grams * 3f).coerceIn(60f, 600f)
                            Slider(
                                value = g.coerceIn(5f, maxG),
                                onValueChange = { gramsList[idx] = it },
                                valueRange = 5f..maxG,
                            )
                        }
                    }
                }
            }
        }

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
            if (items.isNotEmpty()) {
                GlassSplitButton(
                    onLeadingClick = {
                        items.forEachIndexed { idx, it ->
                            store.addPortion(
                                name = "${it.name} (${it.householdMeasure})",
                                emoji = it.emoji,
                                grams = gramsList[idx],
                                kcal100 = it.kcal100,
                                p100 = it.p100,
                                c100 = it.c100,
                                f100 = it.f100,
                                meal = meal,
                                source = "ai",
                            )
                        }
                        onClose()
                    },
                    checked = false,
                    onCheckedChange = {},
                    trailingContentDescription = "Öğüne ekle",
                ) { Text("Tümünü ekle · $totalKcal kcal", style = MaterialTheme.typography.labelLarge) }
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
