@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package dev.supergooey.materialglass.diet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.launch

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
                if (store.apiKey.isBlank()) item("nokey") {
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
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LoadingIndicator(Modifier.size(44.dp)); Text("Thinking…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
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
