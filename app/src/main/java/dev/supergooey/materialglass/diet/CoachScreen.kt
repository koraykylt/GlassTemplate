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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

data class ChatMsg(val fromUser: Boolean, val text: String, val error: Boolean = false)

/** The coach conversation, kept above the tabs so it survives switching away. */
class CoachState {
    val messages = mutableStateListOf<ChatMsg>()
    var loading by mutableStateOf(false)
    private var previousId: String? = null

    fun reset() { messages.clear(); previousId = null }

    fun send(text: String, store: DietStore, scope: CoroutineScope) {
        if (loading || text.isBlank()) return
        messages += ChatMsg(true, text.trim())
        loading = true
        scope.launch {
            try {
                val (reply, id) = GeminiClient(store.apiKey, store.model).chat(coachContext(store), text.trim(), previousId)
                previousId = id ?: previousId
                messages += ChatMsg(false, reply)
            } catch (e: GeminiException) {
                messages += ChatMsg(false, e.message ?: "Something went wrong.", error = true)
            } finally { loading = false }
        }
    }
}

private val Suggestions = listOf(
    "What should I eat next?",
    "Give me a recipe for what's left today",
    "How am I doing this week?",
    "High-protein snack ideas",
    "Why am I not losing weight?",
)

@Composable
fun CoachScreen(store: DietStore, coach: CoachState, onOpenGoals: () -> Unit) {
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    val density = LocalDensity.current
    val ime = with(density) { WindowInsets.ime.getBottom(density).toDp() }
    val nav = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val inputBottom = if (ime > 0.dp) ime + 8.dp else nav + 88.dp

    CollapsingScreen(title = "Coach", subtitle = "Advice from Gemini, built on your numbers", bottomClearance = 190.dp) { listState, padding ->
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
                            Text("Hi! I can see your targets, today's meals and your week. Ask me anything.", style = MaterialTheme.typography.bodyLarge)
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

            Surface(
                Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = inputBottom).fillMaxWidth(),
                shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 3.dp,
            ) {
                Row(Modifier.padding(start = 4.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextField(
                        draft, { draft = it }, Modifier.weight(1f), placeholder = { Text("Ask your coach") }, maxLines = 3,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                        ),
                    )
                    FilledIconButton({ coach.send(draft, store, scope); draft = "" }, enabled = draft.isNotBlank() && !coach.loading) {
                        Icon(Icons.AutoMirrored.Rounded.Send, "Send")
                    }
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
