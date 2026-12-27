package app.formkit.core.ui.theme

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.delay

/**
 * How things move. Two springs: one that overshoots a little, for small things answering a touch, and
 * one that doesn't, for anything big enough that a wobble would feel loose. Compose drops all of it
 * when the phone's "Remove animations" setting is on.
 */
object Motion {
    fun <T> bouncy(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.58f, stiffness = 420f)
    fun <T> settle(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.9f, stiffness = 420f)
}

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransition = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** The screen being entered or left. Null in previews and tests, where nothing is shared. */
val LocalScreen = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** Two things on different screens with the same [key] turn into each other: a card grows into its tool, the side with [isScreen]. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.growsInto(key: String, shape: Shape, isScreen: Boolean = false): Modifier {
    val transition = LocalSharedTransition.current ?: return this
    val screen = LocalScreen.current ?: return this
    return with(transition) {
        this@growsInto.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = screen,
            // The screen is solid at once and leaves last, so what's behind never shows through the card.
            enter = if (isScreen) EnterTransition.None else fadeIn(tween(200)),
            exit = if (isScreen) fadeOut(tween(120, delayMillis = 160)) else fadeOut(tween(200)),
            boundsTransform = { _, _ -> Motion.settle() },
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopCenter),
            // The card fades out on top of the solid screen.
            zIndexInOverlay = if (isScreen) 0f else 1f,
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}

/** Gives a little under the finger and springs back. */
@Composable
fun Modifier.pressable(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, Motion.bouncy(), label = "press")
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Springs up to full size once, when a result first appears. Not again after a rotation. */
@Composable
fun Modifier.popsIn(from: Float = 0.8f, delayMillis: Long = 0): Modifier {
    var shown by rememberSaveable { mutableStateOf(false) }
    val scale = remember { Animatable(if (shown) 1f else from) }
    LaunchedEffect(Unit) {
        if (!shown) {
            shown = true
            delay(delayMillis)
            scale.animateTo(1f, Motion.bouncy())
        }
        scale.snapTo(1f)
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}
