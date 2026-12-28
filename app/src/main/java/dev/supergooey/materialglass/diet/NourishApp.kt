package dev.supergooey.materialglass.diet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.supergooey.materialglass.components.GlassHorizontalFloatingToolbar
import dev.supergooey.materialglass.components.GlassRadialMenu
import dev.supergooey.materialglass.components.GlassRadialMenuItem
import dev.supergooey.materialglass.components.GlassRadialMenuState
import dev.supergooey.materialglass.components.GlassToolbarItem
import dev.supergooey.materialglass.glass.GlassScope
import dev.supergooey.materialglass.ui.theme.SharedTheme
import dev.supergooey.materialglass.ui.theme.Seeds
import dev.supergooey.materialglass.ui.theme.ThemeSettings
import kotlin.math.roundToInt

private enum class Tab(val label: String) { Today("Today"), Insights("Insights"), Goals("Goals") }

/** Space under the content for the floating toolbar, so the last row scrolls clear of it. */
private val ToolbarClearance = 112.dp

@Composable
fun NourishApp(store: DietStore) {
    // The theme reads ThemeSettings; the store is the saved copy of it.
    SideEffect {
        ThemeSettings.seed = Seeds.filterNotNull()[store.seedIndex]
        ThemeSettings.dark = store.dark
    }
    SharedTheme {
        GlassScope(Modifier.fillMaxSize()) {
            var tab by remember { mutableStateOf(Tab.Today) }
            var adding by remember { mutableStateOf(false) }
            val menu = remember { GlassRadialMenuState() }

            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                val top = WindowInsets.statusBars.let { with(LocalDensity.current) { it.getTop(this).toDp() } }
                val bottom = WindowInsets.navigationBars.let { with(LocalDensity.current) { it.getBottom(this).toDp() } }
                val padding = PaddingValues(top = top + 20.dp, bottom = bottom + ToolbarClearance)

                when (tab) {
                    Tab.Today -> TodayScreen(store, menu, padding)
                    Tab.Insights -> InsightsScreen(store, padding)
                    Tab.Goals -> ProfileScreen(store, padding)
                }

                GlassRadialMenu(
                    state = menu,
                    items = listOf(
                        GlassRadialMenuItem(rememberVectorPainter(Icons.Rounded.Delete), "Delete") { (menu.sourceKey as? Long)?.let(store::remove) },
                        GlassRadialMenuItem(rememberVectorPainter(Icons.Rounded.ContentCopy), "Duplicate") { (menu.sourceKey as? Long)?.let(store::duplicate) },
                        GlassRadialMenuItem(rememberVectorPainter(Icons.Rounded.Layers), "Double portion") { (menu.sourceKey as? Long)?.let(store::doublePortion) },
                    ),
                ) { key ->
                    store.entries.firstOrNull { it.id == key }?.let { EntryRow(it) }
                }

                if (adding) {
                    AddScreen(store, onClose = { adding = false })
                } else {
                    val exit = with(LocalDensity.current) { 140.dp.toPx() }
                    GlassHorizontalFloatingToolbar(
                        // The FAB tucks away on the pages where adding food makes no sense.
                        showFab = tab == Tab.Today,
                        onFabClick = { adding = true },
                        fabIcon = { Icon(Icons.Rounded.Add, "Add food", Modifier.fillMaxSize()) },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            // Slides off while the radial menu is open: glass draws above the scrim.
                            .offset { IntOffset(0, (menu.progress.value.coerceAtLeast(0f) * exit).roundToInt()) }
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(bottom = 16.dp),
                    ) {
                        listOf(Tab.Today to Icons.Rounded.Restaurant, Tab.Insights to Icons.Rounded.AutoGraph, Tab.Goals to Icons.Rounded.Person)
                            .forEach { (t, icon) ->
                                GlassToolbarItem(selected = tab == t, onClick = { tab = t }) { Icon(icon, t.label) }
                            }
                    }
                }
            }
        }
    }
}
