package io.github.fourteevee.muledump.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowWidthSizeClass

enum class FoldPosture { FLAT, BOOK, TABLETOP }

/** The window's fold, in the coordinates of the composable that asked for it. */
data class FoldLayout(
    val posture: FoldPosture,
    /** hinge bounds relative to the measuring composable, in px; null when flat */
    val hinge: Rect?,
    val wide: Boolean,
)

/**
 * Tracks the fold relative to this composable. Use [Modifier] from the returned pair on the
 * container whose coordinates the hinge should be reported in.
 */
@Composable
fun rememberFoldLayout(): Pair<FoldLayout, Modifier> {
    val info = currentWindowAdaptiveInfo()
    var origin by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val modifier = Modifier.onGloballyPositioned {
        origin = it.positionInWindow()
        size = it.size
    }
    //  a fold that's bent (half-opened) or that separates/hides content; a flat seamless fold is ignored
    val hinge = info.windowPosture.hingeList.firstOrNull { !it.isFlat || it.isSeparating }
    val local = hinge?.bounds?.translate(-origin.x, -origin.y)
    val inside = local != null && size.width > 0 &&
        local.right > 0 && local.left < size.width && local.bottom > 0 && local.top < size.height
    val posture = when {
        !inside || hinge == null -> FoldPosture.FLAT
        hinge.isVertical -> FoldPosture.BOOK
        else -> FoldPosture.TABLETOP
    }
    val wide = info.windowSizeClass.windowWidthSizeClass != WindowWidthSizeClass.COMPACT
    return FoldLayout(posture, if (posture == FoldPosture.FLAT) null else local, wide) to modifier
}

/**
 * A main pane plus a controls pane (search, filters, summary), placed for the window:
 *  - book posture: controls on the left half, main content on the right half, nothing on the hinge
 *  - tabletop: main content above the fold, controls below it (on the "keyboard" half)
 *  - wide flat window: controls in a side column
 *  - phone / cover screen: controls above the content
 */
@Composable
fun FoldAwareTwoPane(
    modifier: Modifier = Modifier,
    sideWidth: Dp = 340.dp,
    /** true when the controls get a pane of their own; false when they sit above the content */
    controls: @Composable (sidePane: Boolean) -> Unit,
    content: @Composable () -> Unit,
) {
    val (fold, measure) = rememberFoldLayout()
    val density = LocalDensity.current
    Box(modifier.fillMaxSize().then(measure)) {
        val hinge = fold.hinge
        when {
            fold.posture == FoldPosture.BOOK && hinge != null -> Row(Modifier.fillMaxSize()) {
                Box(Modifier.width(with(density) { hinge.left.coerceAtLeast(0f).toDp() }).fillMaxHeight()) { controls(true) }
                Spacer(Modifier.width(with(density) { hinge.width.toDp() }))
                Box(Modifier.weight(1f).fillMaxHeight()) { content() }
            }
            fold.posture == FoldPosture.TABLETOP && hinge != null -> Column(Modifier.fillMaxSize()) {
                Box(Modifier.height(with(density) { hinge.top.coerceAtLeast(0f).toDp() }).fillMaxWidth()) { content() }
                Spacer(Modifier.height(with(density) { hinge.height.toDp() }))
                Box(Modifier.weight(1f).fillMaxWidth()) { controls(true) }
            }
            fold.wide -> Row(Modifier.fillMaxSize()) {
                Box(Modifier.width(sideWidth).fillMaxHeight()) { controls(true) }
                VerticalDivider()
                Box(Modifier.weight(1f).fillMaxHeight()) { content() }
            }
            else -> Column(Modifier.fillMaxSize()) {
                controls(false)
                Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            }
        }
    }
}

/**
 * A modal card over the app, kept clear of the hinge: above the fold in tabletop, on the right
 * half in book posture, centered otherwise. Back dismisses it.
 */
@Composable
fun FoldAwareOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    BackHandler(enabled = visible, onBack = onDismiss)
    val (fold, measure) = rememberFoldLayout()
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize().then(measure)) {
        AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            ) {
                val hinge = fold.hinge
                //  the region the card may use, in dp
                val region: Modifier = with(density) {
                    when {
                        fold.posture == FoldPosture.TABLETOP && hinge != null ->
                            Modifier.fillMaxWidth().height(hinge.top.toDp())
                        fold.posture == FoldPosture.BOOK && hinge != null ->
                            Modifier.fillMaxHeight().fillMaxWidth().padding(start = hinge.right.toDp())
                        else -> Modifier.fillMaxSize()
                    }
                }
                Box(region.windowInsetsPadding(WindowInsets.safeDrawing).imePadding().padding(16.dp), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        tonalElevation = 6.dp,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            //  swallow taps so they don't reach the scrim
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                    ) {
                        Box(Modifier.heightIn(max = 900.dp), content = content)
                    }
                }
            }
        }
    }
}
