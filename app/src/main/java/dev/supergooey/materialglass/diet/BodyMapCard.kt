@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package dev.supergooey.materialglass.diet

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.supergooey.materialglass.R
import kotlin.math.roundToInt

private data class CalloutZone(
    val zone: String,
    val shortLabel: String,
    /** Anchor point on the centered silhouette image (0..1 of image width/height). */
    val anchorX: Float,
    val anchorY: Float,
    /** True = pill on left edge; False = pill on right edge. */
    val isLeft: Boolean,
    /** Vertical position of the callout pill (0..1 of container height). */
    val pillY: Float,
)

private val FrontCallouts = listOf(
    CalloutZone("Omuz", "Omuz", 0.24f, 0.235f, isLeft = true, pillY = 0.16f),
    CalloutZone("Kol", "Kollar", 0.17f, 0.34f, isLeft = true, pillY = 0.33f),
    CalloutZone("Bel", "Bel / Yan", 0.32f, 0.43f, isLeft = true, pillY = 0.50f),
    CalloutZone("Göğüs", "Göğüs", 0.60f, 0.285f, isLeft = false, pillY = 0.23f),
    CalloutZone("Göbek / Karın", "Göbek / Karın", 0.50f, 0.40f, isLeft = false, pillY = 0.44f),
    CalloutZone("Bacak", "Bacaklar", 0.65f, 0.63f, isLeft = false, pillY = 0.68f),
)

private val BackCallouts = listOf(
    CalloutZone("Omuz", "Omuz", 0.24f, 0.235f, isLeft = true, pillY = 0.17f),
    CalloutZone("Kol", "Kollar", 0.17f, 0.34f, isLeft = true, pillY = 0.34f),
    CalloutZone("Bel", "Bel", 0.34f, 0.42f, isLeft = true, pillY = 0.50f),
    CalloutZone("Sırt", "Sırt", 0.56f, 0.30f, isLeft = false, pillY = 0.24f),
    CalloutZone("Kalça", "Kalça", 0.60f, 0.495f, isLeft = false, pillY = 0.48f),
    CalloutZone("Bacak", "Bacaklar", 0.65f, 0.66f, isLeft = false, pillY = 0.69f),
)

private fun goalAccent(goal: String?, primary: Color, fallback: Color): Color = when {
    goal == null -> fallback
    goal.contains("Yağ") -> Color(0xFFEF7D4F)
    goal.contains("İncelt") -> Color(0xFF2FA39A)
    goal.contains("Sıkı") -> Color(0xFF9C6ADE)
    goal.contains("Kas") || goal.contains("Geniş") -> primary
    else -> primary
}

private fun goalEmoji(goal: String?): String = when {
    goal == null -> ""
    goal.contains("Yağ") -> "🔥 "
    goal.contains("İncelt") -> "✨ "
    goal.contains("Sıkı") -> "🎯 "
    goal.contains("Kas") || goal.contains("Geniş") -> "💪 "
    else -> ""
}

private fun goalShort(goal: String): String = when {
    goal.contains("Yağ") -> "Yağ yakma"
    goal.contains("İncelt") -> "İnceltme"
    goal.contains("Sıkı") -> "Sıkılaşma"
    goal.contains("Kas") || goal.contains("Geniş") -> "Kas kazanımı"
    else -> goal
}

/**
 * Clean interactive body silhouette with floating leader-line callout pills
 * and glowing anchor dots (no blocky rectangles overlapping the artwork!).
 * Includes a small top-right Ön / Arka flip toggle.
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
    val mutedTeal = Color(0xFF3E8C88)
    val callouts = if (isBack) BackCallouts else FrontCallouts

    val drawableRes = when {
        isFemale && !isBack -> R.drawable.body_female_front
        isFemale && isBack -> R.drawable.body_female_back
        !isFemale && !isBack -> R.drawable.body_male_front
        else -> R.drawable.body_male_back
    }

    val cardBg = MaterialTheme.colorScheme.surfaceContainerLowest
    val pillSurface = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)

    val innerContent: @Composable () -> Unit = {
        Column(
            Modifier.padding(if (embedded) 14.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!embedded) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Vücut hedef şablonu",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Bölge etiketine veya vücut üzerindeki noktaya dokunup hedefini seç.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Main diagram box with soft subtle backdrop + top-right Ön/Arka toggle
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = cardBg,
            ) {
                BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    val boxW = constraints.maxWidth.toFloat()
                    val boxH = constraints.maxHeight.toFloat()
                    val imgW = boxW * 0.44f
                    val imgLeft = (boxW - imgW) / 2f
                    val imgTop = boxH * 0.04f
                    val imgH = boxH * 0.94f

                    // Subtle side label
                    Text(
                        if (isBack) "Arka görünüm" else "Ön görünüm",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 8.dp, top = 4.dp),
                    )

                    // Small Ön / Arka toggle button in top-right corner
                    Surface(
                        onClick = { isBack = !isBack; selectedZone = null },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 4.dp),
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

                    // Clean anatomical silhouette centered
                    AnimatedContent(
                        targetState = drawableRes,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "bodySideImg",
                        modifier = Modifier.align(Alignment.Center),
                    ) { resId ->
                        Image(
                            painter = painterResource(resId),
                            contentDescription = if (isBack) "Vücut arka" else "Vücut ön",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth(0.44f)
                                .height(320.dp),
                        )
                    }

                    // Crisp leader lines & soft glowing anchor dots
                    Canvas(Modifier.fillMaxSize()) {
                        callouts.forEach { c ->
                            val goal = store.bodyFocus[c.zone]
                            val isSel = selectedZone == c.zone
                            val accent = goalAccent(goal, primary, mutedTeal)
                            val dot = Offset(imgLeft + imgW * c.anchorX, imgTop + imgH * c.anchorY)
                            val pillEdgeX = if (c.isLeft) boxW * 0.255f else boxW * 0.745f
                            val pillCenterY = boxH * c.pillY + 34f

                            drawLine(
                                color = if (isSel || goal != null) accent.copy(alpha = 0.9f) else accent.copy(alpha = 0.55f),
                                start = Offset(pillEdgeX, pillCenterY),
                                end = dot,
                                strokeWidth = if (isSel) 4.2f else 2.6f,
                                cap = StrokeCap.Round,
                            )

                            // Soft halo glow when assigned or selected
                            if (isSel || goal != null) {
                                val r = if (isSel) 34f else 24f
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(accent.copy(alpha = 0.48f), accent.copy(alpha = 0f)),
                                        center = dot,
                                        radius = r,
                                    ),
                                    radius = r,
                                    center = dot,
                                )
                            }
                            drawCircle(color = accent, radius = if (isSel) 9.5f else 6.8f, center = dot)
                            drawCircle(color = Color.White, radius = if (isSel) 3.6f else 2.4f, center = dot)
                        }
                    }

                    // Tappable callout pills positioned cleanly on left & right
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    callouts.forEach { c ->
                        val goal = store.bodyFocus[c.zone]
                        val isSel = selectedZone == c.zone
                        val accent = goalAccent(goal, primary, mutedTeal)
                        val yDp = with(density) { (boxH * c.pillY).roundToInt() }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSel) accent.copy(alpha = 0.14f) else pillSurface,
                            tonalElevation = if (isSel) 4.dp else 1.dp,
                            shadowElevation = if (isSel) 3.dp else 1.dp,
                            modifier = Modifier
                                .align(if (c.isLeft) Alignment.TopStart else Alignment.TopEnd)
                                .offset { IntOffset(0, yDp) }
                                .width(102.dp)
                                .border(
                                    width = if (isSel) 2.dp else 1.2.dp,
                                    color = if (isSel || goal != null) accent.copy(alpha = if (isSel) 1f else 0.72f) else accent.copy(alpha = 0.42f),
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clickable { selectedZone = if (isSel) null else c.zone },
                        ) {
                            Column(
                                Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    c.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (goal != null) {
                                    Text(
                                        "${goalEmoji(goal)}${goalShort(goal)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sleek inline goal picker when a zone is selected
            selectedZone?.let { zone ->
                val cur = store.bodyFocus[zone]
                val accent = goalAccent(cur, primary, mutedTeal)
                Surface(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "$zone → hedef seç",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (cur != null) accent else MaterialTheme.colorScheme.onSurface,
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
                                PillToggle(
                                    "${goalEmoji(g)}$g",
                                    cur == g,
                                    { store.setBodyFocus(zone, if (cur == g) null else g) },
                                )
                            }
                        }
                    }
                }
            } ?: run {
                Text(
                    if (store.bodyFocus.isEmpty()) "Henüz bölge seçilmedi. Bir etikete dokunup hedef ekle."
                    else store.bodyFocus.entries.joinToString(" · ") { "${it.key}: ${goalShort(it.value)}" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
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
