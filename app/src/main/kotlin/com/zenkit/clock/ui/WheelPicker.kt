package com.zenkit.clock.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.clock.R
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Vertical scroll-wheel selector: the centered row is the selected value.
 * Three rows are visible (one above, the selection, one below) with a snapping fling,
 * a soft selection band, fading neighbours and a clock-tick haptic on every step.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WheelPicker(
    count: Int,
    initialIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    itemHeight: Dp = 52.dp,
    width: Dp = 76.dp,
    contentDescription: String? = null,
    format: (Int) -> String = { it.toString().padStart(2, '0') },
    selectedTextStyle: TextStyle = TextStyle(
        fontSize = 30.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    ),
    unselectedTextStyle: TextStyle = TextStyle(
        fontSize = 21.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = "tnum",
    ),
) {
    if (count <= 0) return
    val clampedInitial = initialIndex.coerceIn(0, count - 1)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = clampedInitial)
    val fling = rememberSnapFlingBehavior(lazyListState = state)
    val itemHeightPx = with(LocalDensity.current) { itemHeight.toPx() }
    val view = LocalView.current

    val selectedIndex by remember {
        derivedStateOf {
            val offset = state.firstVisibleItemScrollOffset
            var idx = state.firstVisibleItemIndex
            if (offset > itemHeightPx / 2f) idx += 1
            idx.coerceIn(0, count - 1)
        }
    }

    LaunchedEffect(state, count) {
        snapshotFlow { selectedIndex }.distinctUntilChanged().collect { onSelected(it) }
    }

    // Tick haptic whenever the wheel settles on a new value (skips the initial position).
    var hapticIndex by remember { mutableIntStateOf(clampedInitial) }
    LaunchedEffect(selectedIndex) {
        if (selectedIndex != hapticIndex) {
            hapticIndex = selectedIndex
            runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
        }
    }

    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val wheelLabel = contentDescription
    val increaseLabel = stringResource(R.string.a11y_increase)
    val decreaseLabel = stringResource(R.string.a11y_decrease)
    val currentValue = format(selectedIndex)
    val accessible = count > 1
    Box(
        modifier = modifier
            .height(itemHeight * 3)
            .width(width),
        contentAlignment = Alignment.Center,
    ) {
        // Selection band behind the centred row.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.primary.copy(alpha = 0.07f)),
        )
        LazyColumn(
            state = state,
            flingBehavior = fling,
            modifier = Modifier
                .height(itemHeight * 3)
                .width(width)
                .semantics {
                    if (wheelLabel != null) this.contentDescription = wheelLabel
                    stateDescription = currentValue
                    if (accessible) {
                        customActions = listOf(
                            CustomAccessibilityAction(increaseLabel) {
                                if (selectedIndex < count - 1) {
                                    scope.launch { state.animateScrollToItem(selectedIndex + 1) }
                                    true
                                } else {
                                    false
                                }
                            },
                            CustomAccessibilityAction(decreaseLabel) {
                                if (selectedIndex > 0) {
                                    scope.launch { state.animateScrollToItem(selectedIndex - 1) }
                                    true
                                } else {
                                    false
                                }
                            },
                        )
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "top_spacer") { Spacer(Modifier.height(itemHeight)) }
            items(count) { index ->
                val selected = index == selectedIndex
                val distance = abs(index - selectedIndex)
                val alpha by animateFloatAsState(
                    targetValue = when (distance) {
                        0 -> 1f
                        1 -> 0.36f
                        else -> 0.16f
                    },
                    animationSpec = tween(160),
                    label = "wheel-alpha",
                )
                Box(
                    modifier = Modifier
                        .height(itemHeight)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = format(index),
                        modifier = Modifier.graphicsLayer { this.alpha = alpha },
                        style = if (selected) selectedTextStyle else unselectedTextStyle,
                        color = colors.onSurface,
                        maxLines = 1,
                    )
                }
            }
            item(key = "bottom_spacer") { Spacer(Modifier.height(itemHeight)) }
        }
    }
}
