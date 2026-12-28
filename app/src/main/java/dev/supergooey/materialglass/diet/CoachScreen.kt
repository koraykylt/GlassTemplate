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

/** The coach conversation, kept above the tabs so it survives switching away. */
class CoachState {
    val messages = mutableStateListOf<ChatMsg>()
    var loading by mutableStateOf(false)
    private var previousId: String? = null

    fun reset() { messages.clear(); previousId = null }

    fun send(text: String, store: DietStore, scope: CoroutineScope) {
        val question = text.trim()
        if (loading || question.isEmpty()) return
        val history = messages.toList()
        messages += ChatMsg(true, question)
        loading = true
        scope.launch {
            try {
                val context = coachContext(store)
                when (store.aiMode) {
                    1 -> {
                        val reply = NanoClient.chat(context, question, history)
                        messages += ChatMsg(false, reply, source = "On-device · Gemini Nano")
                    }
                    2 -> {
                        val (reply, id) = GeminiClient(store.apiKey, store.model).chat(context, question, previousId)
                        previousId = id ?: previousId
                        messages += ChatMsg(false, reply, source = "Cloud · ${store.model}")
                    }
                    else -> {
                        // Hybrid: Cloud first when a key is set, automatic on-device Nano fallback.
                        if (store.apiKey.isNotBlank()) {
                            try {
                                val (reply, id) = GeminiClient(store.apiKey, store.model).chat(context, question, previousId)
                                previousId = id ?: previousId
                                messages += ChatMsg(false, reply, source = "Cloud · ${store.model}")
                            } catch (cloudErr: Exception) {
                                if (cloudErr is CancellationException) throw cloudErr
                                if (NanoClient.status() == NanoClient.Availability.Available) {
                                    val reply = NanoClient.chat(context, question, history)
                                    messages += ChatMsg(false, reply, source = "Offline fallback · Gemini Nano")
                                } else {
                                    throw cloudErr
                                }
                            }
                        } else {
                            val reply = NanoClient.chat(context, question, history)
                            messages += ChatMsg(false, reply, source = "On-device · Gemini Nano")
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val detail = e.message?.takeIf { it.isNotBlank() } ?: "${e::class.java.simpleName} (no message)"
                messages += ChatMsg(false, detail, error = true)
            } finally {
                loading = false
            }
        }
    }
}

private val Suggestions = listOf(
    "What should I eat next?",
    "Workout & sets with my equipment",
    "Turkish dinner safe for my diet",
    "Lighter Turkish breakfast options",
    "High-protein snack ideas",
    "How am I doing this week?",
)

@Composable
fun GlassScope.CoachScreen(store: DietStore, coach: CoachState, onOpenGoals: () -> Unit) {
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    val density = LocalDensity.current
    val ime = with(density) { WindowInsets.ime.getBottom(density).toDp() }
    val nav = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    // Floating toolbar sits at nav + 16.dp with ContainerHeight (80.dp) -> top is nav + 96.dp.
    // Using maxOf keeps the bar smoothly riding down with the keyboard and resting cleanly
    // above the toolbar without ever dropping behind it.
    val toolbarTop = nav + 16.dp + GlassFloatingToolbarDefaults.ContainerHeight + 4.dp
    val inputBottom = maxOf(ime + 8.dp, toolbarTop)
    val canSend = draft.isNotBlank() && !coach.loading

    CollapsingScreen(title = "Coach", subtitle = "Advice from Gemini, built on your numbers", bottomClearance = 210.dp) { listState, padding ->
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
                            Text("Connect Gemini", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                            Text("Add your own Gemini API key in Goals to chat with your coach and scan meals.", color = MaterialTheme.colorScheme.onTertiaryContainer)
                            FilledTonalButton(onOpenGoals) { Text("Open Goals") }
                        }
                    }
                }
                if (coach.messages.isEmpty()) item("intro") {
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Avatar()
                            Text("Hi! I can see your targets, today's meals and your week. Ask in English or Turkish.", style = MaterialTheme.typography.bodyLarge)
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            Suggestions.forEach { s -> AssistChip({ coach.send(s, store, scope) }, { Text(s) }) }
                        }
                    }
                }
                itemsIndexed(coach.messages) { _, m -> Bubble(m) }
                if (coach.loading) item("loading") {
                    NeuralThinkingCard(isNano = store.aiMode == 1)
                }
                if (coach.messages.isNotEmpty() && !coach.loading) item("reset") {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TextButton({ coach.reset() }) { Text("New chat") } }
                }
            }

            // Floating liquid-glass input bar + matching glass send button.
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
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
                        draft, { draft = it },
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        placeholder = { Text("Ask your coach") },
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
                    onClick = { if (canSend) { coach.send(draft, store, scope); draft = "" } },
                    size = GlassButtonSize.Medium,
                    containerColor = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    tintAlpha = if (canSend) 0.52f else 0.22f,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, "Send")
                }
            }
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
    val container = MaterialTheme.colorScheme.surfaceContainer
    val track = MaterialTheme.colorScheme.surfaceContainerHighest

    val transition = rememberInfiniteTransition(label = "neural")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    val breathe by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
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
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "shimmer",
    )

    val statuses = remember(isNano) {
        if (isNano) listOf("Thinking on your NPU…", "Checking your macros…", "Checking preferences…", "Building your reply…")
        else listOf("Reasoning with Gemini…", "Checking your macros…", "Checking preferences…", "Crafting ideas…")
    }
    var statusIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(statuses) {
        while (true) {
            delay(1700)
            statusIndex = (statusIndex + 1) % statuses.size
        }
    }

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

        Surface(
            Modifier.widthIn(max = 320.dp).fillMaxWidth(),
            shape = RoundedCornerShape(8.dp, 28.dp, 28.dp, 28.dp),
            color = container,
        ) {
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Status line with smooth crossfade.
                Crossfade(targetState = statuses[statusIndex], label = "status") { text ->
                    Text(
                        text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = primary,
                    )
                }

                // Live neural constellation canvas with traveling signal pulses.
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(track.copy(alpha = 0.45f)),
                ) {
                    val w = size.width
                    val h = size.height
                    val tau = (2.0 * PI).toFloat()

                    val baseNodes = listOf(
                        Offset(0.10f, 0.28f), Offset(0.10f, 0.72f),
                        Offset(0.36f, 0.20f), Offset(0.38f, 0.50f), Offset(0.35f, 0.80f),
                        Offset(0.64f, 0.24f), Offset(0.66f, 0.54f), Offset(0.63f, 0.80f),
                        Offset(0.90f, 0.36f), Offset(0.90f, 0.66f),
                    )
                    val nodes = baseNodes.mapIndexed { i, n ->
                        val angle = phase * tau + i * 0.9f
                        Offset(
                            x = (n.x + 0.015f * cos(angle)) * w,
                            y = (n.y + 0.05f * sin(angle * 1.1f)) * h,
                        )
                    }
                    val edges = listOf(
                        0 to 2, 0 to 3, 1 to 3, 1 to 4,
                        2 to 5, 2 to 6, 3 to 5, 3 to 6, 3 to 7, 4 to 6, 4 to 7,
                        5 to 8, 6 to 8, 6 to 9, 7 to 9,
                    )

                    edges.forEachIndexed { idx, (a, b) ->
                        val start = nodes[a]
                        val end = nodes[b]
                        val edgeColor = when (idx % 3) { 0 -> primary; 1 -> secondary; else -> tertiary }
                        val wave = (phase + idx * 0.07f) % 1f
                        drawLine(
                            color = edgeColor.copy(alpha = 0.22f + 0.16f * sin(wave * tau)),
                            start = start,
                            end = end,
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        // Traveling glowing impulse along each synapse.
                        val pulsePos = Offset(
                            x = start.x + (end.x - start.x) * wave,
                            y = start.y + (end.y - start.y) * wave,
                        )
                        drawCircle(
                            color = edgeColor.copy(alpha = (1f - kotlin.math.abs(wave - 0.5f) * 2f).coerceIn(0f, 0.9f)),
                            radius = 2.6.dp.toPx(),
                            center = pulsePos,
                        )
                    }

                    nodes.forEachIndexed { i, pt ->
                        val nodeColor = when (i % 3) { 0 -> primary; 1 -> secondary; else -> tertiary }
                        val pulse = 0.5f + 0.5f * sin((phase * 2f + i * 0.35f) * tau)
                        drawCircle(
                            color = nodeColor.copy(alpha = 0.18f + 0.22f * pulse),
                            radius = (5.5f + 2.5f * pulse).dp.toPx(),
                            center = pt,
                        )
                        drawCircle(
                            color = nodeColor,
                            radius = (2.8f + 0.9f * pulse).dp.toPx(),
                            center = pt,
                        )
                    }
                }

                // Soft shimmering response skeleton lines.
                listOf(1.0f, 0.86f, 0.62f).forEachIndexed { i, fraction ->
                    val offset = shimmer - i * 0.14f
                    Canvas(Modifier.fillMaxWidth(fraction).height(8.dp)) {
                        val brush = Brush.horizontalGradient(
                            colors = listOf(
                                track.copy(alpha = 0.45f),
                                primary.copy(alpha = 0.38f),
                                tertiary.copy(alpha = 0.32f),
                                track.copy(alpha = 0.45f),
                            ),
                            startX = (offset - 0.45f) * size.width,
                            endX = (offset + 0.45f) * size.width,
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
