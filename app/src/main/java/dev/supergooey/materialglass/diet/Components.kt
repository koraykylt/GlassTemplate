@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package dev.supergooey.materialglass.diet

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The Material 3 Expressive shapes the app cycles through for food badges, so no two neighbours match. */
@Composable
fun badgeShape(seed: Int): Shape {
    val polygon = listOf(
        MaterialShapes.Cookie9Sided, MaterialShapes.Flower, MaterialShapes.Sunny,
        MaterialShapes.Clover4Leaf, MaterialShapes.SoftBurst, MaterialShapes.Puffy,
    )[Math.floorMod(seed, 6)]
    return polygon.toShape()
}

/** The big calorie ring: eaten against the goal, with what's left in the middle. */
@Composable
fun CalorieRing(eaten: Int, goal: Int, modifier: Modifier = Modifier, diameter: Dp = 208.dp) {
    val progress by animateFloatAsState((eaten / goal.toFloat()).coerceIn(0f, 1f), spring(dampingRatio = 0.7f, stiffness = 60f), label = "ring")
    val over = eaten > goal
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(diameter)) {
            val stroke = 22.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            if (progress > 0f) drawArc(color, -90f, 360f * progress, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedCounter(
                value = kotlin.math.abs(goal - eaten),
                style = Flex.style(700f, 48f),
                color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                if (over) "kcal fazla" else "kcal kaldı",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun MacroBar(label: String, grams: Int, target: Int, color: Color, modifier: Modifier = Modifier) {
    val p by animateFloatAsState((grams / target.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f), spring(stiffness = 80f), label = "macro")
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LinearWavyProgressIndicator(
            progress = { p }, color = color, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.fillMaxWidth(),
        )
        Text("$grams / $target g", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

/** An emoji in a Material 3 Expressive shape, the food's "photo". */
@Composable
fun FoodBadge(emoji: String, seed: Int = 0, size: Dp = 48.dp) {
    Box(
        Modifier.size(size).background(MaterialTheme.colorScheme.primaryContainer, badgeShape(seed)),
        contentAlignment = Alignment.Center,
    ) { Text(emoji, style = MaterialTheme.typography.titleLarge) }
}

/** One diary line. Its corner and padding are the same wherever it's drawn, so the radial menu's lifted copy matches. */
@Composable
fun EntryRow(entry: Entry, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            FoodBadge(entry.emoji, seed = entry.name.hashCode())
            Column(Modifier.weight(1f)) {
                Text(entry.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                val ai = if (entry.source == "ai") " · AI" else ""
                Text("${entry.grams.toInt()} g · P ${entry.p.toInt()}  K ${entry.c.toInt()}  Y ${entry.f.toInt()}$ai", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${Math.round(entry.kcal)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("kcal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Soft, borderless pill toggle matching Nourish's liquid-glass & M3E language (replaces harsh outlined FilterChip). */
@Composable
fun PillToggle(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberNourishHaptics()
    val interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val bg by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
        animationSpec = NourishMotion.effects(),
        label = "pillBg",
    )
    val fg by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = NourishMotion.effects(),
        label = "pillFg",
    )
    Surface(
        onClick = { haptics.tick(); onClick() },
        interactionSource = interactionSource,
        modifier = modifier.pressBounce(interactionSource, pressedScale = 0.94f),
        shape = androidx.compose.foundation.shape.CircleShape,
        color = bg,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

/** Soft, borderless filled text field matching Nourish's rounded pill aesthetic (replaces harsh OutlinedTextField). */
@Composable
fun PillTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
) {
    androidx.compose.material3.TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        shape = RoundedCornerShape(24.dp),
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        colors = androidx.compose.material3.TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
        ),
    )
}
