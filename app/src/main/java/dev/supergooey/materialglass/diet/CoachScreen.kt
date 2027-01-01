@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package dev.supergooey.materialglass.diet

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.supergooey.materialglass.components.GlassButtonSize
import dev.supergooey.materialglass.components.GlassFloatingToolbarDefaults
import dev.supergooey.materialglass.components.GlassIconButton
import dev.supergooey.materialglass.components.GlassSplitButtonDefaults
import dev.supergooey.materialglass.glass.GlassScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class ChatMsg(val fromUser: Boolean, val text: String, val error: Boolean = false, val source: String? = null)

/** The coach conversation, kept above the tabs and persisted so it survives restarts. */
class CoachState {
    val messages = mutableStateListOf<ChatMsg>()
    var loading by mutableStateOf(false)
    private var previousId: String? = null
    private var loaded = false

    fun loadIfNeeded(store: DietStore) {
        if (loaded) return
        loaded = true
        val saved = store.loadCoachMessages()
        if (saved.isNotEmpty()) messages.addAll(saved)
    }

    fun reset(store: DietStore? = null) {
        messages.clear()
        previousId = null
        store?.saveCoachMessages(emptyList())
    }

    fun send(text: String, store: DietStore, scope: CoroutineScope) {
        val question = text.trim()
        if (loading || question.isEmpty()) return
        loadIfNeeded(store)
        val history = messages.toList()
        messages += ChatMsg(true, question)
        store.saveCoachMessages(messages)
        loading = true
        scope.launch {
            try {
                val context = coachContext(store)
                when (store.aiMode) {
                    1 -> {
                        val reply = NanoClient.chat(context, question, history)
                        messages += ChatMsg(false, reply, source = "Cihaz içi · Gemini Nano")
                    }
                    2 -> {
                        val (reply, id) = GeminiClient(store.apiKey, store.model).chat(context, question, previousId)
                        previousId = id ?: previousId
                        messages += ChatMsg(false, reply, source = "Bulut · ${store.model}")
                    }
                    else -> {
                        // Hybrid: Cloud first when a key is set, automatic on-device Nano fallback.
                        if (store.apiKey.isNotBlank()) {
                            try {
                                val (reply, id) = GeminiClient(store.apiKey, store.model).chat(context, question, previousId)
                                previousId = id ?: previousId
                                messages += ChatMsg(false, reply, source = "Bulut · ${store.model}")
                            } catch (cloudErr: Exception) {
                                if (cloudErr is CancellationException) throw cloudErr
                                if (NanoClient.status() == NanoClient.Availability.Available) {
                                    val reply = NanoClient.chat(context, question, history)
                                    messages += ChatMsg(false, reply, source = "Çevrimdışı yedek · Gemini Nano")
                                } else {
                                    throw cloudErr
                                }
                            }
                        } else {
                            val reply = NanoClient.chat(context, question, history)
                            messages += ChatMsg(false, reply, source = "Cihaz içi · Gemini Nano")
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val detail = e.message?.takeIf { it.isNotBlank() } ?: "${e::class.java.simpleName} (hata detayı yok)"
                messages += ChatMsg(false, detail, error = true)
            } finally {
                loading = false
                store.saveCoachMessages(messages)
            }
        }
    }
}

private val Suggestions = listOf(
    "Bir sonraki öğünde ne yemeliyim?",
    "Ekipmanlarıma göre antrenman & set öner",
    "Diyetime uygun akşam yemeği",
    "Hafif Türk kahvaltısı önerileri",
    "Yüksek proteinli ara öğün fikirleri",
    "Bu hafta nasıl gidiyorum?",
)

@Composable
fun GlassScope.CoachScreen(store: DietStore, coach: CoachState, onOpenGoals: () -> Unit) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { coach.loadIfNeeded(store) }

    CollapsingScreen(title = "Koç", subtitle = "Gemini'den senin sayılarına göre öneriler", bottomClearance = 210.dp) { listState, padding ->
        Box(Modifier.fillMaxSize()) {
            val count = coach.messages.size
            LaunchedEffect(count, coach.loading) {
                val last = listState.layoutInfo.totalItemsCount - 1
                if (count > 0 && last >= 0) listState.animateScrollToItem(last)
            }
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = padding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (store.apiKey.isBlank() && store.aiMode != 1) item("nokey") {
                    Surface(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Gemini'yi bağla", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                            Text("Koçunla sohbet etmek ve yemek taramak için Hedefler sekmesinden Gemini API anahtarını ekle.", color = MaterialTheme.colorScheme.onTertiaryContainer)
                            FilledTonalButton(onOpenGoals) { Text("Hedefleri aç") }
                        }
                    }
                }
                if (coach.messages.isEmpty()) item("intro") {
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Avatar()
                            Text("Selam! Hedeflerini, bugünkü öğünlerini ve haftanı görüyorum. İstediğini sorabilirsin.", style = MaterialTheme.typography.bodyLarge)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Suggestions.chunked(2).forEach { pair ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pair.forEach { s ->
                                        Surface(
                                            onClick = { coach.send(s, store, scope) },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(20.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        ) {
                                            Text(
                                                s,
                                                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                            )
                                        }
                                    }
                                    if (pair.size == 1) Box(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                itemsIndexed(coach.messages, key = { i, m -> "${i}_${m.fromUser}_${m.text.hashCode()}" }) { _, m ->
                    Box(Modifier.animateItem()) { Bubble(m) }
                }
                if (coach.loading) item("loading") {
                    Box(Modifier.animateItem()) { NeuralThinkingCard(isNano = store.aiMode == 1) }
                }
                if (coach.messages.isNotEmpty() && !coach.loading) item("reset") {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TextButton({ coach.reset(store) }) { Text("Yeni sohbet") } }
                }
            }
        }
    }
}

/**
 * Floating liquid-glass input bar rendered in NourishApp outside AnimatedContent
 * so it disappears immediately when switching away from the Coach tab.
 */
@Composable
internal fun GlassScope.CoachInputBar(
    store: DietStore,
    coach: CoachState,
    draft: String,
    onDraftChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val ime = with(density) { WindowInsets.ime.getBottom(density).toDp() }
    val nav = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val toolbarTop = nav + 16.dp + GlassFloatingToolbarDefaults.ContainerHeight + 4.dp
    val inputBottom = maxOf(ime + 8.dp, toolbarTop)
    val canSend = draft.isNotBlank() && !coach.loading

    Row(
        modifier
            .padding(start = 16.dp, end = 16.dp, bottom = inputBottom)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .weight(1f)
                .glass(
                    cornerRadius = 32.dp,
                    tint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
                    appearance = GlassSplitButtonDefaults.appearance(GlassButtonSize.Medium),
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            TextField(
                draft, onDraftChange,
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                placeholder = { Text("Koçuna sor") },
                maxLines = 3,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
        }
        GlassIconButton(
            onClick = { if (canSend) { coach.send(draft, store, scope); onDraftChange("") } },
            size = GlassButtonSize.Medium,
            containerColor = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            tintAlpha = if (canSend) 0.52f else 0.22f,
        ) {
            Icon(Icons.AutoMirrored.Rounded.Send, "Gönder")
        }
    }
}

@Composable
private fun Avatar() {
    Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.primary, MaterialShapes.Cookie9Sided.toShape()), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(22.dp))
    }
}

/**
 * Material You themed neural expressive thinking indicator: a gently rotating
 * Cookie9Sided avatar paired with a live synaptic constellation, traveling
 * signal pulses, and soft shimmer bars that follow the user's dynamic palette.
 */
@Composable
private fun NeuralThinkingCard(isNano: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val tertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val onSurface = MaterialTheme.colorScheme.onSurface

    val transition = rememberInfiniteTransition(label = "neural")
    val flow by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "flow",
    )
    val breathe by transition.animateFloat(
        initialValue = 0.93f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe",
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "spin",
    )
    val shimmer by transition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "shimmer",
    )

    val statuses = remember(isNano) {
        if (isNano) listOf("NPU üzerinde düşünülüyor…", "Makroların kontrol ediliyor…", "Tercihlerin kontrol ediliyor…", "Yanıtın hazırlanıyor…")
        else listOf("Gemini ile hesaplanıyor…", "Makroların kontrol ediliyor…", "Tercihlerin kontrol ediliyor…", "Öneriler hazırlanıyor…")
    }
    var statusIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(statuses) {
        while (true) {
            delay(1800)
            statusIndex = (statusIndex + 1) % statuses.size
        }
    }

    val bubbleShape = RoundedCornerShape(8.dp, 28.dp, 28.dp, 28.dp)
    val angleRad = (flow * 2.0 * PI).toFloat()

    Row(
        Modifier.padding(start = 16.dp, end = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        // Rotating & breathing M3E Cookie avatar with soft aura.
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(44.dp)
                    .graphicsLayer { scaleX = breathe * 1.12f; scaleY = breathe * 1.12f; alpha = 0.25f }
                    .background(tertiary, CircleShape),
            )
            Box(
                Modifier
                    .size(40.dp)
                    .graphicsLayer { rotationZ = spin; scaleX = breathe; scaleY = breathe }
                    .background(
                        Brush.sweepGradient(listOf(primary, tertiary, secondary, primary)),
                        MaterialShapes.Cookie9Sided.toShape(),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = -spin },
                )
            }
        }

        // Message box with the same smooth shifting Material You gradient effect as the avatar.
        Box(
            Modifier
                .widthIn(max = 300.dp)
                .fillMaxWidth()
                .clip(bubbleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            primary.copy(alpha = 0.55f),
                            tertiary.copy(alpha = 0.55f),
                            secondary.copy(alpha = 0.55f),
                            primary.copy(alpha = 0.55f),
                        ),
                        start = Offset(
                            x = 180f + 180f * cos(angleRad),
                            y = 80f + 80f * sin(angleRad),
                        ),
                        end = Offset(
                            x = 180f - 180f * cos(angleRad),
                            y = 80f - 80f * sin(angleRad),
                        ),
                    ),
                )
                .padding(1.5.dp)
                .clip(RoundedCornerShape(7.dp, 26.5.dp, 26.5.dp, 26.5.dp))
                .background(MaterialTheme.colorScheme.surface)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            primaryContainer.copy(alpha = 0.72f),
                            tertiaryContainer.copy(alpha = 0.72f),
                            secondaryContainer.copy(alpha = 0.68f),
                            primaryContainer.copy(alpha = 0.72f),
                        ),
                        start = Offset(
                            x = 240f + 240f * cos(angleRad),
                            y = 110f + 110f * sin(angleRad),
                        ),
                        end = Offset(
                            x = 240f - 240f * cos(angleRad),
                            y = 110f - 110f * sin(angleRad),
                        ),
                    ),
                ),
        ) {
            Column(
                Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                // Status line with smooth crossfade.
                Crossfade(targetState = statuses[statusIndex], label = "status") { text ->
                    Text(
                        text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = onSurface,
                    )
                }

                // Soft shimmering response skeleton lines.
                listOf(1.0f, 0.84f, 0.58f).forEachIndexed { i, fraction ->
                    val offset = shimmer - i * 0.14f
                    Canvas(Modifier.fillMaxWidth(fraction).height(9.dp)) {
                        val brush = Brush.horizontalGradient(
                            colors = listOf(
                                track.copy(alpha = 0.35f),
                                primary.copy(alpha = 0.42f),
                                tertiary.copy(alpha = 0.36f),
                                secondary.copy(alpha = 0.32f),
                                track.copy(alpha = 0.35f),
                            ),
                            startX = (offset - 0.5f) * size.width,
                            endX = (offset + 0.5f) * size.width,
                        )
                        drawRoundRect(
                            brush = brush,
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Bubble(m: ChatMsg) {
    if (m.fromUser) {
        Box(Modifier.fillMaxWidth().padding(start = 56.dp, end = 16.dp), contentAlignment = Alignment.CenterEnd) {
            Surface(shape = RoundedCornerShape(28.dp, 28.dp, 8.dp, 28.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Text(m.text, Modifier.padding(horizontal = 18.dp, vertical = 12.dp), color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
    } else {
        Row(Modifier.padding(start = 16.dp, end = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar()
            Surface(
                Modifier.widthIn(max = 520.dp), shape = RoundedCornerShape(8.dp, 28.dp, 28.dp, 28.dp),
                color = if (m.error) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Markdown(m.text, if (m.error) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface)
                    if (!m.source.isNullOrBlank()) {
                        Text(m.source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Just enough markdown for coach replies: headings, bullets, numbered steps and **bold**. */
@Composable
private fun Markdown(text: String, color: Color) {
    for (raw in text.lines()) {
        val line = raw.trimEnd()
        when {
            line.isBlank() -> {}
            line.startsWith("#") -> Text(line.trimStart('#').trim().replace("**", ""), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = color, modifier = Modifier.padding(top = 4.dp))
            line.trimStart().let { it.startsWith("- ") || it.startsWith("* ") || it.startsWith("• ") } ->
                Row(Modifier.padding(start = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("•", color = color); Text(bold(line.trimStart().drop(2)), color = color, modifier = Modifier.weight(1f))
                }
            else -> Text(bold(line), color = color)
        }
    }
}

private fun bold(s: String): AnnotatedString = buildAnnotatedString {
    s.split("**").forEachIndexed { i, part -> if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(part) } else append(part) }
}
