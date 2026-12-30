package dev.supergooey.materialglass.diet

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay

/**
 * Shared Material 3 Expressive motion language for Nourish (balanced expressive feel).
 * Keep all motion transform/alpha-based so animations stay smooth at 90–120 fps.
 */
object NourishMotion {
    fun <T> spatial() = spring<T>(dampingRatio = 0.80f, stiffness = 360f)
    fun <T> spatialSnappy() = spring<T>(dampingRatio = 0.82f, stiffness = 520f)
    fun <T> bouncyPop() = spring<T>(dampingRatio = 0.62f, stiffness = 420f)
    fun <T> effects() = tween<T>(durationMillis = 220)
    fun <T> counterSpring() = spring<T>(dampingRatio = 0.86f, stiffness = 460f)
}

/** Odometer-style animated integer counter that slides up on increase and down on decrease. */
@Composable
fun AnimatedCounter(
    value: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    prefix: String = "",
    suffix: String = "",
) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            val goingUp = targetState >= initialState
            val enter = slideInVertically(NourishMotion.counterSpring()) { if (goingUp) it / 2 else -it / 2 } +
                fadeIn(tween(150)) +
                scaleIn(NourishMotion.counterSpring(), initialScale = 0.92f)
            val exit = slideOutVertically(NourishMotion.counterSpring()) { if (goingUp) -it / 2 else it / 2 } +
                fadeOut(tween(110))
            enter togetherWith exit
        },
        modifier = modifier,
        label = "counter",
    ) { target ->
        Text(
            text = "$prefix$target$suffix",
            style = style,
            color = color,
            fontWeight = fontWeight,
            maxLines = 1,
        )
    }
}

/** Gentle staggered fade + upward drift when a card enters the screen. */
@Composable
fun Modifier.staggeredEntrance(index: Int, maxDelayIndex: Int = 5): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay((index.coerceAtMost(maxDelayIndex) * 40L))
        progress.animateTo(1f, NourishMotion.spatial())
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 28f
    }
}

/** Subtle spring squish when pressing a non-glass surface or pill. */
@Composable
fun Modifier.pressBounce(interactionSource: InteractionSource, pressedScale: Float = 0.96f): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = NourishMotion.spatialSnappy(),
        label = "pressBounce",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

class NourishHaptics(private val raw: HapticFeedback) {
    fun tick() = runCatching { raw.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    fun confirm() = runCatching { raw.performHapticFeedback(HapticFeedbackType.LongPress) }
}

@Composable
fun rememberNourishHaptics(): NourishHaptics {
    val h = LocalHapticFeedback.current
    return remember(h) { NourishHaptics(h) }
}
