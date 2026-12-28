package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Staggered smooth fade + subtle upward slide entrance when a UI element mounts.
 */
fun Modifier.animatedEntrance(
    index: Int = 0,
    delayStepMs: Int = 48,
    slideOffsetDp: Dp = 14.dp,
    durationMs: Int = 340
): Modifier = composed {
    val density = LocalDensity.current
    val initialOffsetPx = remember(density, slideOffsetDp) { with(density) { slideOffsetDp.toPx() } }
    val alpha = remember { Animatable(0f) }
    val offsetY = remember { Animatable(initialOffsetPx) }
    val scale = remember { Animatable(0.97f) }

    LaunchedEffect(Unit) {
        val waitMs = (index.coerceIn(0, 10) * delayStepMs).toLong()
        if (waitMs > 0L) delay(waitMs)
        launch {
            alpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
            )
        }
        launch {
            offsetY.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.80f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    this.graphicsLayer {
        this.alpha = alpha.value
        this.translationY = offsetY.value
        this.scaleX = scale.value
        this.scaleY = scale.value
    }
}

/**
 * Gentle continuous vertical breathing float for hero buttons or focal badges.
 */
fun Modifier.gentleFloat(
    amplitudeDp: Float = 2.6f,
    durationMs: Int = 2600
): Modifier = composed {
    val density = LocalDensity.current
    val ampPx = remember(density, amplitudeDp) { with(density) { amplitudeDp.dp.toPx() } }
    val transition = rememberInfiniteTransition(label = "gentle_float")
    val shift by transition.animateFloat(
        initialValue = -ampPx,
        targetValue = ampPx,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_y"
    )
    this.graphicsLayer {
        translationY = shift
    }
}

/**
 * Subtle continuous glow-scale pulse for primary calls to action.
 */
fun Modifier.subtleBreath(
    minScale: Float = 0.992f,
    maxScale: Float = 1.012f,
    durationMs: Int = 2200
): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "subtle_breath")
    val s by transition.animateFloat(
        initialValue = minScale,
        targetValue = maxScale,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath_scale"
    )
    this.graphicsLayer {
        scaleX = s
        scaleY = s
    }
}

/**
 * Tactile spring press scale using an interaction source.
 */
fun Modifier.pressBounceScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale = remember { Animatable(1f) }
    LaunchedEffect(pressed) {
        scale.animateTo(
            targetValue = if (pressed) pressedScale else 1f,
            animationSpec = spring(
                dampingRatio = 0.60f,
                stiffness = Spring.StiffnessMedium
            )
        )
    }
    this.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/**
 * Smooth pop-in entrance wrapper for dialogs, pause sheets, and game-over cards.
 */
@Composable
fun AnimatedPopDialogCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(0.88f) }
    val density = LocalDensity.current
    val initialShift = remember(density) { with(density) { 18.dp.toPx() } }
    val translationY = remember { Animatable(initialShift) }

    LaunchedEffect(Unit) {
        launch {
            alpha.animateTo(1f, animationSpec = tween(220, easing = FastOutSlowInEasing))
        }
        launch {
            scale.animateTo(
                1f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
            )
        }
        launch {
            translationY.animateTo(
                0f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha.value
            this.scaleX = scale.value
            this.scaleY = scale.value
            this.translationY = translationY.value
        }
    ) {
        content()
    }
}

/**
 * Smooth numeric pop animation whenever a HUD counter value changes (e.g. score or length).
 */
@Composable
fun AnimatedCounterText(
    valueKey: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val popScale = remember { Animatable(1f) }
    LaunchedEffect(valueKey) {
        if (valueKey > 0) {
            popScale.snapTo(1.22f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.52f,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }
    Box(
        modifier = modifier.graphicsLayer {
            scaleX = popScale.value
            scaleY = popScale.value
        }
    ) {
        content()
    }
}

/**
 * Soft horizontal slide + fade + scale screen transition for top-level navigation.
 */
fun snakeScreenTransition(forward: Boolean = true): ContentTransform {
    val dir = if (forward) 1 else -1
    val enter = fadeIn(animationSpec = tween(250, easing = FastOutSlowInEasing)) +
        scaleIn(initialScale = 0.965f, animationSpec = tween(280, easing = FastOutSlowInEasing)) +
        slideInHorizontally(
            initialOffsetX = { fullWidth -> (fullWidth * 0.08f * dir).toInt() },
            animationSpec = tween(280, easing = FastOutSlowInEasing)
        )
    val exit = fadeOut(animationSpec = tween(190, easing = LinearEasing)) +
        scaleOut(targetScale = 0.98f, animationSpec = tween(210, easing = FastOutSlowInEasing)) +
        slideOutHorizontally(
            targetOffsetX = { fullWidth -> (-fullWidth * 0.05f * dir).toInt() },
            animationSpec = tween(220, easing = FastOutSlowInEasing)
        )
    return enter togetherWith exit
}
