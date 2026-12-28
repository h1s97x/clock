package com.zenkit.clock.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Vertical scroll-wheel selector: the centered row is the selected value.
 * Three rows are visible (one above, the selection, one below) with a snapping fling.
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

    val colors = MaterialTheme.colorScheme
    LazyColumn(
        state = state,
        flingBehavior = fling,
        modifier = modifier
            .height(itemHeight * 3)
            .width(width),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "top_spacer") { Spacer(Modifier.height(itemHeight)) }
        items(count) { index ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .height(itemHeight)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = format(index),
                    style = if (selected) selectedTextStyle else unselectedTextStyle,
                    color = if (selected) colors.onSurface else colors.onSurface.copy(alpha = 0.30f),
                    maxLines = 1,
                )
            }
        }
        item(key = "bottom_spacer") { Spacer(Modifier.height(itemHeight)) }
    }
}
