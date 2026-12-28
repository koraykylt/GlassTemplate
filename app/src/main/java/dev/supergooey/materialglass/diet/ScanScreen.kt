@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package dev.supergooey.materialglass.diet

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.supergooey.materialglass.components.GlassButtonGroup
import dev.supergooey.materialglass.components.GlassButtonSize
import dev.supergooey.materialglass.components.GlassIconButton
import dev.supergooey.materialglass.components.GlassSplitButton
import dev.supergooey.materialglass.glass.GlassScope
import kotlin.math.roundToInt

private sealed interface ScanState {
    data object Loading : ScanState
    data class Failed(val message: String) : ScanState
    data class Done(val notes: String) : ScanState
}

/**
 * The AI calorie scanner. Gemini names the foods and estimates their weight
 * and per-100 g nutrition; this screen does the arithmetic, and every weight
 * is editable because the weight is the part a photo can't know.
 */
@Composable
fun GlassScope.ScanScreen(store: DietStore, bitmap: Bitmap, jpeg: ByteArray, onClose: () -> Unit, onRetake: () -> Unit) {
    BackHandler(onBack = onClose)
    var state by remember { mutableStateOf<ScanState>(ScanState.Loading) }
    var attempt by remember { mutableIntStateOf(0) }
    val items = remember { mutableStateListOf<ScanItem>() }
    val grams = remember { mutableStateListOf<Float>() }
    var meal by remember { mutableStateOf(Meal.forNow()) }
    var moreOpen by remember { mutableStateOf(false) }

    LaunchedEffect(attempt) {
        state = ScanState.Loading
        try {
            val (found, notes) = GeminiClient(store.apiKey, store.model).analyzeMeal(jpeg)
            items.clear(); grams.clear()
            items.addAll(found); grams.addAll(found.map { it.grams })
            state = ScanState.Done(notes)
        } catch (e: GeminiException) {
            state = ScanState.Failed(e.message ?: "Something went wrong.")
        }
    }

    val total = items.indices.sumOf { (items[it].kcal100 * grams[it] / 100).toDouble() }.roundToInt()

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
                Text("Scan meal", style = Flex.style(700f, 28f))
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 280.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item("photo") {
                    Image(
                        bitmap.asImageBitmap(), "Your meal", contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(36.dp)),
                    )
                }
                when (val s = state) {
                    ScanState.Loading -> item("loading") {
                        Row(Modifier.fillMaxWidth().padding(24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            LoadingIndicator(Modifier.size(56.dp))
                            Text("Reading your meal…", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    is ScanState.Failed -> item("error") {
                        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.errorContainer) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(s.message, color = MaterialTheme.colorScheme.onErrorContainer)
                                FilledTonalButton({ attempt++ }) { Text("Try again") }
                            }
                        }
                    }
                    is ScanState.Done -> {
                        if (items.isEmpty()) item("none") {
                            Text("No food found in this photo. ${s.notes}", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        itemsIndexed(items) { i, it ->
                            ScanItemCard(it, grams[i], onGrams = { grams[i] = it }, onRemove = { items.removeAt(i); grams.removeAt(i) })
                        }
                        if (items.isNotEmpty()) item("note") {
                            Text(
                                (if (s.notes.isNotBlank()) s.notes + " " else "") +
                                    "AI estimates can be off by 20% or more. Adjust the grams to match what you actually ate.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                    }
                }
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (items.isNotEmpty() && moreOpen) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassIconButton({ onRetake() }, size = GlassButtonSize.Small) { Icon(Icons.Rounded.PhotoCamera, "Retake photo") }
                    GlassIconButton({ onClose() }, size = GlassButtonSize.Small) { Icon(Icons.Rounded.Close, "Discard") }
                }
            }
            if (items.isNotEmpty()) {
                GlassSplitButton(
                    onLeadingClick = {
                        items.forEachIndexed { i, it ->
                            store.addPortion(it.name, it.emoji, grams[i], it.kcal100, it.p100, it.c100, it.f100, meal, "ai")
                        }
                        onClose()
                    },
                    checked = moreOpen, onCheckedChange = { moreOpen = it },
                    trailingContentDescription = "More actions",
                ) { Text("Log $total kcal to ${meal.label}", style = MaterialTheme.typography.labelLarge) }
            }
            GlassButtonGroup(
                checked = Meal.entries.map { it == meal }, onCheckedChange = { i, c -> if (c) meal = Meal.entries[i] },
                role = Role.RadioButton, size = GlassButtonSize.Small, modifier = Modifier.fillMaxWidth(),
            ) { i -> Text(Meal.entries[i].label, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
        }
    }
}

@Composable
private fun ScanItemCard(item: ScanItem, grams: Float, onGrams: (Float) -> Unit, onRemove: () -> Unit) {
    val k = grams / 100f
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FoodBadge(item.emoji, seed = item.name.hashCode())
                Column(Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                    val conf = when { item.confidence >= 0.75f -> "High confidence"; item.confidence >= 0.45f -> "Medium confidence"; else -> "Low confidence, check this one" }
                    Text(conf, style = MaterialTheme.typography.labelMedium, color = if (item.confidence < 0.45f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${(item.kcal100 * k).roundToInt()}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("kcal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilledTonalIconButton(onRemove, Modifier.size(36.dp)) { Icon(Icons.Rounded.Close, "Remove ${item.name}", Modifier.size(18.dp)) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton({ onGrams((grams - 5f).coerceAtLeast(5f)) }, Modifier.size(36.dp)) { Icon(Icons.Rounded.Remove, "Less", Modifier.size(18.dp)) }
                Slider(grams.coerceAtMost(800f), { onGrams((it / 5).roundToInt() * 5f) }, valueRange = 5f..800f, modifier = Modifier.weight(1f).padding(horizontal = 4.dp))
                FilledTonalIconButton({ onGrams(grams + 5f) }, Modifier.size(36.dp)) { Icon(Icons.Rounded.Add, "More", Modifier.size(18.dp)) }
            }
            Text(
                "${grams.roundToInt()} g · P ${(item.p100 * k).roundToInt()}  C ${(item.c100 * k).roundToInt()}  F ${(item.f100 * k).roundToInt()}" +
                    if (item.kcalAdjusted) " · kcal recalculated from macros" else "",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
