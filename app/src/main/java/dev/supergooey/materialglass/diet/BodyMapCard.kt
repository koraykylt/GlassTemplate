@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package dev.supergooey.materialglass.diet

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.supergooey.materialglass.R

private data class ZoneHotspot(
    val zone: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
)

private val FrontHotspots = listOf(
    ZoneHotspot("Omuz", 0.24f, 0.21f, 0.52f, 0.06f),
    ZoneHotspot("Göğüs", 0.27f, 0.27f, 0.46f, 0.08f),
    ZoneHotspot("Kol", 0.08f, 0.26f, 0.16f, 0.24f),
    ZoneHotspot("Kol", 0.76f, 0.26f, 0.16f, 0.24f),
    ZoneHotspot("Göbek / Karın", 0.32f, 0.355f, 0.36f, 0.095f),
    ZoneHotspot("Bel", 0.26f, 0.415f, 0.48f, 0.055f),
    ZoneHotspot("Bacak", 0.25f, 0.52f, 0.50f, 0.36f),
)

private val BackHotspots = listOf(
    ZoneHotspot("Omuz", 0.24f, 0.21f, 0.52f, 0.06f),
    ZoneHotspot("Sırt", 0.28f, 0.27f, 0.44f, 0.13f),
    ZoneHotspot("Kol", 0.08f, 0.26f, 0.16f, 0.24f),
    ZoneHotspot("Kol", 0.76f, 0.26f, 0.16f, 0.24f),
    ZoneHotspot("Bel", 0.28f, 0.405f, 0.44f, 0.05f),
    ZoneHotspot("Kalça", 0.24f, 0.455f, 0.52f, 0.09f),
    ZoneHotspot("Bacak", 0.25f, 0.55f, 0.50f, 0.34f),
)

/**
 * Interactive body silhouette card using the real anatomical front/back illustrations,
 * with a compact top-right Ön/Arka flip button and per-zone goal assignment.
 */
@Composable
fun BodyMapCard(
    store: DietStore,
    embedded: Boolean = false,
) {
    val isFemale = store.profile.sex == Sex.Female
    var isBack by remember { mutableStateOf(false) }
    var selectedZone by remember { mutableStateOf<String?>(null) }

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val hotspots = if (isBack) BackHotspots else FrontHotspots
    val visibleZones = remember(isBack) {
        if (isBack) listOf("Omuz", "Sırt", "Kol", "Bel", "Kalça", "Bacak")
        else listOf("Omuz", "Göğüs", "Kol", "Göbek / Karın", "Bel", "Bacak")
    }

    val drawableRes = when {
        isFemale && !isBack -> R.drawable.body_female_front
        isFemale && isBack -> R.drawable.body_female_back
        !isFemale && !isBack -> R.drawable.body_male_front
        else -> R.drawable.body_male_back
    }

    fun goalColor(goal: String?): Color = when {
        goal == null -> Color.Transparent
        goal.contains("Kas") || goal.contains("Geniş") -> primary.copy(alpha = 0.42f)
        goal.contains("Sıkı") -> secondary.copy(alpha = 0.42f)
        else -> tertiary.copy(alpha = 0.46f)
    }

    val innerContent: @Composable () -> Unit = {
        Column(
            Modifier.padding(if (embedded) 14.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!embedded) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Vücut hedef şablonu",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Bölgelere dokunarak hedefini belirle. Ön / Arka geçişiyle her iki tarafı ayrı seçebilirsin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Silhouette frame with small top-right Ön/Arka flip button
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = drawableRes,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "bodySide",
                    ) { resId ->
                        Box(
                            Modifier
                                .width(178.dp)
                                .height(390.dp)
                                .pointerInput(isBack) {
                                    detectTapGestures { offset ->
                                        val nx = offset.x / size.width
                                        val ny = offset.y / size.height
                                        val hit = hotspots.firstOrNull { z ->
                                            nx in z.x..(z.x + z.w) && ny in z.y..(z.y + z.h)
                                        }
                                        selectedZone = hit?.zone
                                    }
                                },
                        ) {
                            Image(
                                painter = painterResource(resId),
                                contentDescription = if (isBack) "Vücut arka görünüm" else "Vücut ön görünüm",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Canvas(Modifier.fillMaxSize()) {
                                val cw = size.width
                                val ch = size.height
                                hotspots.forEach { spot ->
                                    val goal = store.bodyFocus[spot.zone]
                                    val isSel = selectedZone == spot.zone
                                    if (goal != null || isSel) {
                                        val tl = Offset(cw * spot.x, ch * spot.y)
                                        val sz = Size(cw * spot.w, ch * spot.h)
                                        val rad = CornerRadius(sz.minDimension * 0.45f, sz.minDimension * 0.45f)
                                        if (goal != null) {
                                            drawRoundRect(goalColor(goal), tl, sz, rad)
                                        }
                                        if (isSel) {
                                            drawRoundRect(primary, tl, sz, rad, style = Stroke(4f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Small Ön / Arka toggle button in top-right corner of the box
                    Surface(
                        onClick = { isBack = !isBack; selectedZone = null },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 12.dp),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Rounded.FlipCameraAndroid,
                                contentDescription = "Ön / Arka değiştir",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                if (isBack) "Arka" else "Ön",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }

                    // Subtle side label in top-left corner
                    Text(
                        if (isBack) "Arka görünüm" else "Ön görünüm",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 14.dp, top = 6.dp),
                    )
                }
            }

            // Quick zone chips for current side
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                visibleZones.forEach { zone ->
                    val goal = store.bodyFocus[zone]
                    val sel = selectedZone == zone
                    Surface(
                        shape = CircleShape,
                        color = when {
                            sel -> MaterialTheme.colorScheme.primary
                            goal != null -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.clickable { selectedZone = if (sel) null else zone },
                    ) {
                        Text(
                            if (goal != null) "$zone · ${goal.substringBefore(" /")}" else zone,
                            Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (sel || goal != null) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Goal picker for selected zone
            selectedZone?.let { zone ->
                val cur = store.bodyFocus[zone]
                Surface(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "$zone için hedef",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            if (cur != null) {
                                TextButton(onClick = { store.setBodyFocus(zone, null) }) {
                                    Text("Temizle")
                                }
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BodyGoalOptions.forEach { g ->
                                PillToggle(g, cur == g, { store.setBodyFocus(zone, if (cur == g) null else g) })
                            }
                        }
                    }
                }
            }

            // Compact summary of all assigned zones (both front & back)
            if (store.bodyFocus.isNotEmpty()) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Seçili hedefler", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    store.bodyFocus.forEach { (z, g) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(z, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(g, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    if (embedded) {
        Surface(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            content = innerContent,
        )
    } else {
        Surface(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            content = innerContent,
        )
    }
}
