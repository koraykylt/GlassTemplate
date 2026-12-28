package dev.supergooey.materialglass

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.supergooey.materialglass.components.GlassHorizontalFloatingToolbar
import dev.supergooey.materialglass.components.GlassMediaControls
import dev.supergooey.materialglass.components.GlassToolbarItem
import dev.supergooey.materialglass.glass.GlassScope
import dev.supergooey.materialglass.ui.theme.MaterialGlassTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialGlassTheme { TemplateScreen() } }
    }
}

private val Palette = listOf(
    Color(0xFFFF6B6B), Color(0xFFFFB86B), Color(0xFF6BCB77),
    Color(0xFF4D96FF), Color(0xFF9B5DE5), Color(0xFFF15BB5),
)

/**
 * Starter screen. Everything inside [GlassScope] is the backdrop the glass
 * refracts, so put your real content in the `LazyColumn` and keep the glass
 * components floating on top.
 */
@Composable
private fun TemplateScreen() {
    GlassScope(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().statusBarsPadding(),
                contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 220.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(Palette + Palette) { color ->
                    Box(
                        Modifier.fillMaxWidth().height(120.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.4f)))),
                    ) {
                        Text(
                            "Card", color = Color.White,
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.padding(20.dp),
                        )
                    }
                }
            }

            var playing by remember { mutableStateOf(false) }
            GlassMediaControls(
                playing = playing,
                onPlayingChange = { playing = it },
                onReplay = {},
                onForward = {},
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 88.dp),
            )

            var tab by remember { mutableIntStateOf(0) }
            var showFab by remember { mutableStateOf(true) }
            GlassHorizontalFloatingToolbar(
                showFab = showFab,
                onFabClick = { showFab = !showFab },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp),
            ) {
                listOf(Icons.Default.Home, Icons.Default.Search, Icons.Default.Person).forEachIndexed { i, icon ->
                    GlassToolbarItem(selected = tab == i, onClick = { tab = i }) {
                        Icon(icon, contentDescription = null)
                    }
                }
            }
        }
    }
}
