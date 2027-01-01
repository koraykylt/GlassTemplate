@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package dev.supergooey.materialglass.diet

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Interactive minimalist female/male body silhouette divided into tappable zones.
 * Lets the user assign goals per zone (e.g. "Bel -> İnceltme", "Omuz -> Kas kazanımı / Genişletme").
 */
@Composable
fun BodyMapCard(store: DietStore) {
    val isFemale = store.profile.sex == Sex.Female
    var selectedZone by remember { mutableStateOf<String?>(null) }

    val baseColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val strokeColor = MaterialTheme.colorScheme.outlineVariant
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    fun goalColor(goal: String?): Color = when {
        goal == null -> Color.Transparent
        goal.contains("Kas") || goal.contains("Geniş") -> primary.copy(alpha = 0.72f)
        goal.contains("Sıkı") -> secondary.copy(alpha = 0.72f)
        else -> tertiary.copy(alpha = 0.76f)
    }

    Surface(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Vücut hedef şablonu",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Silüet üzerindeki bölgelere veya alttaki etiketlere dokunarak hedefini seç (${if (isFemale) "Kadın" else "Erkek"} silüeti). AI Koç antrenman önerilerini buna göre şekillendirir.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Box(
                Modifier
                    .width(190.dp)
                    .height(310.dp)
                    .pointerInput(isFemale) {
                        detectTapGestures { offset ->
                            val nx = offset.x / size.width
                            val ny = offset.y / size.height
                            selectedZone = hitTestZone(nx, ny, isFemale)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxWidth().height(310.dp)) {
                    val w = size.width
                    val h = size.height

                    // Head
                    drawCircle(baseColor, radius = w * 0.115f, center = Offset(w * 0.5f, h * 0.095f))
                    drawCircle(strokeColor, radius = w * 0.115f, center = Offset(w * 0.5f, h * 0.095f), style = Stroke(2f))

                    // Neck
                    drawRoundRect(
                        color = baseColor,
                        topLeft = Offset(w * 0.445f, h * 0.16f),
                        size = Size(w * 0.11f, h * 0.045f),
                        cornerRadius = CornerRadius(10f, 10f),
                    )

                    // Torso silhouette (female hourglass vs male broader shoulders)
                    val shW = if (isFemale) 0.23f else 0.27f
                    val waistW = if (isFemale) 0.145f else 0.195f
                    val hipW = if (isFemale) 0.23f else 0.195f
                    val torsoPath = Path().apply {
                        moveTo(w * (0.5f - shW), h * 0.205f)
                        lineTo(w * (0.5f + shW), h * 0.205f)
                        cubicTo(
                            w * (0.5f + shW * 0.92f), h * 0.34f,
                            w * (0.5f + waistW), h * 0.40f,
                            w * (0.5f + waistW), h * 0.445f,
                        )
                        cubicTo(
                            w * (0.5f + hipW * 1.04f), h * 0.50f,
                            w * (0.5f + hipW), h * 0.56f,
                            w * (0.5f + hipW * 0.90f), h * 0.60f,
                        )
                        lineTo(w * (0.5f - hipW * 0.90f), h * 0.60f)
                        cubicTo(
                            w * (0.5f - hipW), h * 0.56f,
                            w * (0.5f - hipW * 1.04f), h * 0.50f,
                            w * (0.5f - waistW), h * 0.445f,
                        )
                        cubicTo(
                            w * (0.5f - waistW), h * 0.40f,
                            w * (0.5f - shW * 0.92f), h * 0.34f,
                            w * (0.5f - shW), h * 0.205f,
                        )
                        close()
                    }
                    drawPath(torsoPath, baseColor, style = Fill)
                    drawPath(torsoPath, strokeColor, style = Stroke(2f))

                    // Arms
                    val armTopX = if (isFemale) 0.20f else 0.155f
                    val armW = if (isFemale) 0.08f else 0.095f
                    listOf(armTopX, 1f - armTopX - armW).forEach { ax ->
                        drawRoundRect(
                            color = baseColor,
                            topLeft = Offset(w * ax, h * 0.215f),
                            size = Size(w * armW, h * 0.33f),
                            cornerRadius = CornerRadius(w * 0.045f, w * 0.045f),
                        )
                        drawRoundRect(
                            color = strokeColor,
                            topLeft = Offset(w * ax, h * 0.215f),
                            size = Size(w * armW, h * 0.33f),
                            cornerRadius = CornerRadius(w * 0.045f, w * 0.045f),
                            style = Stroke(2f),
                        )
                    }

                    // Legs
                    val legW = if (isFemale) 0.155f else 0.155f
                    listOf(0.5f - legW - 0.015f, 0.515f).forEach { lx ->
                        drawRoundRect(
                            color = baseColor,
                            topLeft = Offset(w * lx, h * 0.585f),
                            size = Size(w * legW, h * 0.365f),
                            cornerRadius = CornerRadius(w * 0.065f, w * 0.065f),
                        )
                        drawRoundRect(
                            color = strokeColor,
                            topLeft = Offset(w * lx, h * 0.585f),
                            size = Size(w * legW, h * 0.365f),
                            cornerRadius = CornerRadius(w * 0.065f, w * 0.065f),
                            style = Stroke(2f),
                        )
                    }

                    // Interactive Zone Overlays
                    fun drawZone(zone: String, rectTopLeft: Offset, rectSize: Size, radius: Float = 22f) {
                        val goal = store.bodyFocus[zone]
                        val isSel = selectedZone == zone
                        if (goal != null) {
                            drawRoundRect(goalColor(goal), rectTopLeft, rectSize, CornerRadius(radius, radius))
                        }
                        if (isSel) {
                            drawRoundRect(primary, rectTopLeft, rectSize, CornerRadius(radius, radius), style = Stroke(4.5f))
                        }
                    }

                    // Shoulders (Omuz)
                    drawZone("Omuz", Offset(w * (0.5f - shW), h * 0.205f), Size(w * shW * 2, h * 0.055f))
                    // Chest (Göğüs)
                    drawZone("Göğüs", Offset(w * (0.5f - shW * 0.80f), h * 0.26f), Size(w * shW * 1.60f, h * 0.085f))
                    // Arms (Kol)
                    drawZone("Kol", Offset(w * armTopX, h * 0.255f), Size(w * armW, h * 0.21f))
                    drawZone("Kol", Offset(w * (1f - armTopX - armW), h * 0.255f), Size(w * armW, h * 0.21f))
                    // Back indicator dot on upper torso edge (Sırt)
                    drawZone("Sırt", Offset(w * 0.43f, h * 0.275f), Size(w * 0.14f, h * 0.055f))
                    // Belly / Abs (Göbek / Karın)
                    drawZone("Göbek / Karın", Offset(w * (0.5f - waistW * 0.88f), h * 0.35f), Size(w * waistW * 1.76f, h * 0.085f))
                    // Waist (Bel)
                    drawZone("Bel", Offset(w * (0.5f - waistW * 1.05f), h * 0.435f), Size(w * waistW * 2.10f, h * 0.055f))
                    // Hips / Glutes (Kalça)
                    drawZone("Kalça", Offset(w * (0.5f - hipW * 0.96f), h * 0.495f), Size(w * hipW * 1.92f, h * 0.095f))
                    // Legs (Bacak)
                    drawZone("Bacak", Offset(w * (0.5f - legW - 0.015f), h * 0.595f), Size(w * legW, h * 0.34f))
                    drawZone("Bacak", Offset(w * 0.515f, h * 0.595f), Size(w * legW, h * 0.34f))
                }
            }

            // Quick zone chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BodyZoneOptions.forEach { zone ->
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

            // Goal picker for active zone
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

            // Active summary list
            if (store.bodyFocus.isNotEmpty()) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
}

private fun hitTestZone(nx: Float, ny: Float, isFemale: Boolean): String? {
    val armTopX = if (isFemale) 0.28f else 0.25f
    return when {
        ny in 0.20f..0.26f && nx in 0.22f..0.78f -> "Omuz"
        ny in 0.26f..0.35f && nx in armTopX..(1f - armTopX) -> "Göğüs"
        ny in 0.25f..0.52f && (nx < armTopX || nx > 1f - armTopX) -> "Kol"
        ny in 0.35f..0.435f && nx in 0.30f..0.70f -> "Göbek / Karın"
        ny in 0.435f..0.495f && nx in 0.28f..0.72f -> "Bel"
        ny in 0.495f..0.595f && nx in 0.26f..0.74f -> "Kalça"
        ny in 0.595f..0.95f && nx in 0.28f..0.72f -> "Bacak"
        else -> null
    }
}
