package dev.supergooey.materialglass.diet

import android.graphics.RenderEffect
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import dev.supergooey.materialglass.R
import kotlin.math.roundToInt

/**
 * Google Sans Flex at any weight. The font is variable, so every weight is the
 * same file with a different `wght` axis; families are cached by weight step
 * so scrolling doesn't rebuild a typeface every frame. `ROND` rounds the
 * letterforms to match the shapes.
 */
object Flex {
    private val cache = HashMap<Int, FontFamily>()

    fun family(weight: Int, opticalSize: Float): FontFamily = cache.getOrPut(weight * 1000 + opticalSize.toInt()) {
        FontFamily(
            Font(
                R.font.google_sans_flex, FontWeight(weight),
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(weight),
                    FontVariation.Setting("opsz", opticalSize.coerceIn(6f, 144f)),
                    FontVariation.Setting("ROND", 100f),
                ),
            ),
        )
    }

    fun style(weight: Float, size: Float): TextStyle {
        val w = ((weight / 20f).roundToInt() * 20).coerceIn(100, 1000)
        return TextStyle(fontFamily = family(w, size), fontWeight = FontWeight(w), fontSize = size.sp, lineHeight = (size * 1.1f).sp)
    }
}

private val ExpandedHeader = 124.dp
private val CollapsedHeader = 68.dp
private val BlurTail = 38.dp

/**
 * A screen with a big title that collapses as its list scrolls: the title
 * shrinks and its weight slides from bold to thin, and back again smoothly on
 * the way up. As content scrolls behind the header, a native progressive blur
 * softly melts the cards into the surface instead of a flat translucent box.
 */
@Composable
fun CollapsingScreen(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 112.dp,
    content: @Composable (state: LazyListState, padding: PaddingValues) -> Unit,
) {
    val state = rememberLazyListState()
    val density = LocalDensity.current
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val sidePad = when {
        config.screenWidthDp >= 960 -> ((config.screenWidthDp - 920) / 2).dp
        config.screenWidthDp >= 600 -> 20.dp
        else -> 0.dp
    }
    val top = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val bottom = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val collapsePx = with(density) { (ExpandedHeader - CollapsedHeader).toPx() }
    val progress by remember(state) {
        derivedStateOf { if (state.firstVisibleItemIndex > 0) 1f else (state.firstVisibleItemScrollOffset / collapsePx).coerceIn(0f, 1f) }
    }
    val surfaceColor = MaterialTheme.colorScheme.surface
    val contentLayer = rememberGraphicsLayer()
    val blurredLayer = rememberGraphicsLayer()

    Box(modifier.fillMaxSize()) {
        // Record scrolled content once so the header can sample and blur it cleanly.
        Box(
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    contentLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(contentLayer)
                },
        ) {
            content(state, PaddingValues(start = sidePad, end = sidePad, top = top + ExpandedHeader, bottom = bottom + bottomClearance))
        }

        val p = progress
        val headerHeight = top + lerp(ExpandedHeader, CollapsedHeader, p)
        val blurHeight = headerHeight + BlurTail

        // Progressive blur scrim: heavy silky blur behind status bar & title,
        // smoothly feathering out to crystal clear below the header.
        if (p > 0.01f) {
            val blurRadiusPx = with(density) { (26.dp * p).toPx() }.coerceAtLeast(1f)
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(blurHeight)
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
            ) {
                val w = size.width.roundToInt().coerceAtLeast(1)
                val h = size.height.roundToInt().coerceAtLeast(1)
                blurredLayer.record(size = IntSize(w, h)) {
                    drawRect(surfaceColor)
                    drawLayer(contentLayer)
                }
                blurredLayer.renderEffect = RenderEffect.createBlurEffect(
                    blurRadiusPx,
                    blurRadiusPx,
                    Shader.TileMode.CLAMP,
                ).asComposeRenderEffect()
                drawLayer(blurredLayer)

                // Soft surface tint so the title stays crisp over vibrant cards.
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to surfaceColor.copy(alpha = 0.58f * p),
                        0.55f to surfaceColor.copy(alpha = 0.24f * p),
                        1.0f to Color.Transparent,
                    ),
                    size = Size(size.width, size.height),
                )

                // Feathered vertical alpha mask for the progressive blur fade-out.
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.White,
                        0.48f to Color.White,
                        0.74f to Color.White.copy(alpha = 0.58f),
                        1.0f to Color.Transparent,
                    ),
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height),
                    blendMode = BlendMode.DstIn,
                )
            }
        }

        Box(Modifier.fillMaxWidth().height(headerHeight)) {
            Column(
                Modifier.align(Alignment.BottomStart).padding(start = 24.dp + sidePad, end = 24.dp + sidePad, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                Text(
                    subtitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer { alpha = (1f - p * 2.2f).coerceIn(0f, 1f) }.height(lerp(20.dp, 0.dp, p.coerceAtMost(0.5f) * 2f)),
                )
                Text(title, style = Flex.style(lerp(800f, 220f, p), lerp(44f, 26f, p)), color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
