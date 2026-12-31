package dev.supergooey.materialglass.diet

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import dev.supergooey.materialglass.components.GlassButtonGroup
import dev.supergooey.materialglass.components.GlassButtonSize
import dev.supergooey.materialglass.components.GlassIconButton
import dev.supergooey.materialglass.components.GlassSplitButton
import dev.supergooey.materialglass.glass.GlassScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Barcode scanner powered by Play Services Code Scanner + OpenFoodFacts API.
 * Falls back cleanly to manual barcode input on devices without Google Play Services
 * (e.g. HarmonyOS 4.2.0 tablets).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GlassScope.BarcodeScreen(store: DietStore, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var codeInput by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var product by remember { mutableStateOf<BarcodeProduct?>(null) }
    var grams by remember { mutableFloatStateOf(100f) }
    var meal by remember { mutableStateOf(Meal.forNow()) }

    fun lookupCode(code: String) {
        if (loading) return
        codeInput = code
        loading = true
        error = null
        product = null
        scope.launch {
            try {
                val found = OpenFoodFactsClient.lookup(code)
                product = found
                grams = found.servingGrams
            } catch (e: Exception) {
                error = e.message ?: "Ürün sorgulanamadı."
            } finally {
                loading = false
            }
        }
    }

    fun launchCameraScanner() {
        error = null
        runCatching {
            val scanner = GmsBarcodeScanning.getClient(context)
            scanner.startScan()
                .addOnSuccessListener { barcode ->
                    val raw = barcode.rawValue
                    if (!raw.isNullOrBlank()) lookupCode(raw)
                    else error = "Barkod okunamadı."
                }
                .addOnFailureListener {
                    error = "Kamera tarayıcı bu cihazda açılamadı (Google Play Servisleri gerekebilir). Barkodu elle yazabilirsin."
                }
        }.onFailure {
            error = "Barkod tarayıcı bu cihazda desteklenmiyor; barkod numarasını aşağıya yazabilirsin."
        }
    }

    val surfaceColor = MaterialTheme.colorScheme.surface

    Box(Modifier.fillMaxSize().background(surfaceColor)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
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
                Text("Barkod Okuyucu", style = Flex.style(700f, 26f))
            }

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(32.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "Paketli market ürünlerini (BİM, A101, Migros vb.) OpenFoodFacts üzerinden ücretsiz tara.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FilledTonalButton(::launchCameraScanner, Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.QrCodeScanner, null, modifier = Modifier.size(20.dp))
                            Text("  Kamerayla barkod tara")
                        }
                        PillTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it.filter { c -> c.isDigit() } },
                            label = "Barkod numarası (manuel)",
                            placeholder = "Örn: 8690504015505",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                        FilledTonalButton({ lookupCode(codeInput) }, Modifier.fillMaxWidth(), enabled = codeInput.length >= 6 && !loading) {
                            Icon(Icons.Rounded.Search, null, modifier = Modifier.size(18.dp))
                            Text("  Ürünü bul")
                        }
                    }
                }

                if (loading) Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LoadingIndicator(Modifier.size(44.dp))
                    Text("Ürün bilgileri getiriliyor…")
                }

                error?.let { msg ->
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.errorContainer) {
                        Text(msg, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                product?.let { p ->
                    val k = grams / 100f
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(32.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                FoodBadge("📦", seed = p.barcode.hashCode(), size = 50.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(p.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text("Barkod: ${p.barcode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                AnimatedCounter(
                                    value = (p.kcal100 * k).roundToInt(),
                                    suffix = " kcal",
                                    style = Flex.style(700f, 24f),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(
                                "P ${(p.p100 * k).roundToInt()}g · K ${(p.c100 * k).roundToInt()}g · Y ${(p.f100 * k).roundToInt()}g" +
                                    if (p.adjusted) " (Atwater ile düzeltildi)" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Porsiyon", style = MaterialTheme.typography.labelLarge)
                                Text("${grams.roundToInt()} g", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            }
                            Slider(
                                value = grams.coerceIn(5f, 500f),
                                onValueChange = { grams = it },
                                valueRange = 5f..500f,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(170.dp))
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
            product?.let { p ->
                val kcal = (p.kcal100 * grams / 100f).roundToInt()
                GlassSplitButton(
                    onLeadingClick = {
                        store.addPortion(p.name, "📦", grams, p.kcal100, p.p100, p.c100, p.f100, meal, "barcode")
                        onClose()
                    },
                    checked = false,
                    onCheckedChange = {},
                    trailingContentDescription = "Öğüne ekle",
                ) { Text("Ekle ${grams.roundToInt()} g · $kcal kcal", style = MaterialTheme.typography.labelLarge) }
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
