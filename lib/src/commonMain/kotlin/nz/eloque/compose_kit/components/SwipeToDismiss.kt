package nz.eloque.compose_kit.components

import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val MinFlingVelocity = 1000.dp

private enum class SwipePosition { Left, Settled, Right }

/** Triggers an action once [content] is dragged past half its width or flung at [MinFlingVelocity] per second. */
@Composable
fun SwipeToDismiss(
    onRightSwipe: () -> Unit,
    onLeftSwipe: () -> Unit,
    modifier: Modifier = Modifier,
    allowRightSwipe: Boolean = true,
    allowLeftSwipe: Boolean = true,
    leftSwipeBackground: @Composable () -> Unit,
    rightSwipeBackground: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val swipeState = remember { AnchoredDraggableState(SwipePosition.Settled) }
    val currentOnRightSwipe by rememberUpdatedState(onRightSwipe)
    val currentOnLeftSwipe by rememberUpdatedState(onLeftSwipe)
    var width by remember { mutableIntStateOf(0) }

    LaunchedEffect(width, allowRightSwipe, allowLeftSwipe) {
        if (width == 0) return@LaunchedEffect
        swipeState.updateAnchors(
            DraggableAnchors {
                SwipePosition.Settled at 0f
                if (allowRightSwipe) SwipePosition.Right at width.toFloat()
                if (allowLeftSwipe) SwipePosition.Left at -width.toFloat()
            },
        )
    }

    LaunchedEffect(swipeState.settledValue) {
        when (swipeState.settledValue) {
            SwipePosition.Settled -> return@LaunchedEffect
            SwipePosition.Right -> currentOnRightSwipe()
            SwipePosition.Left -> currentOnLeftSwipe()
        }
        coroutineScope.launch { swipeState.animateTo(SwipePosition.Settled) }
        hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd)
    }

    Box(
        propagateMinConstraints = true,
        modifier =
            modifier.anchoredDraggable(
                state = swipeState,
                orientation = Orientation.Horizontal,
                enabled = (allowRightSwipe || allowLeftSwipe) && swipeState.settledValue == SwipePosition.Settled,
                flingBehavior = deliberateFlingBehavior(swipeState),
            ),
    ) {
        val offset = swipeState.offset
        if (!offset.isNaN() && offset != 0f) {
            Box(
                contentAlignment = if (offset > 0f) Alignment.CenterStart else Alignment.CenterEnd,
                modifier = Modifier.matchParentSize().padding(8.dp).alpha(0.25f),
            ) {
                if (offset > 0f) rightSwipeBackground() else leftSwipeBackground()
            }
        }
        Box(
            modifier =
                Modifier
                    .onSizeChanged { width = it.width }
                    .offset { IntOffset(swipeState.offset.takeUnless(Float::isNaN)?.roundToInt() ?: 0, 0) },
        ) {
            content()
        }
    }
}

@Composable
private fun <T> deliberateFlingBehavior(state: AnchoredDraggableState<T>): FlingBehavior {
    val snap = AnchoredDraggableDefaults.flingBehavior(state)
    val minFlingVelocity = with(LocalDensity.current) { MinFlingVelocity.toPx() }
    return remember(snap, minFlingVelocity) {
        object : FlingBehavior {
            // The snap ignores the dragged distance for any velocity above 125 dp/s, so slower flings must be passed as 0.
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float =
                with(snap) { performFling(if (abs(initialVelocity) >= minFlingVelocity) initialVelocity else 0f) }
        }
    }
}
