package shiroikuma.sosa.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkUi
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A drag straight up or down, seen before what lies under it sees anything: once the finger has moved more up or down
 * than sideways, the gesture is kept from the picture, so that it does not begin to turn to its neighbour; a swipe to the
 * side passes through untouched. [onDrag] gets every step in pixels, [onEnd] the speed the finger left with, in pixels a
 * second. [leave] is asked once, with the place the finger came down at and the way it goes (below 0: up): true leaves the
 * drag to what lies under the finger. Carried over from 白い熊 百万瞬間.
 */
fun Modifier.verticalDrag(enabled: Boolean, leave: (androidx.compose.ui.geometry.Offset, Float) -> Boolean = { _, _ -> false }, onDrag: (Float) -> Unit, onEnd: (Float) -> Unit): Modifier = pointerInput(enabled) {
    if (!enabled) return@pointerInput
    val slop = viewConfiguration.touchSlop * 0.8f
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val tracker = VelocityTracker()
        var vertical: Boolean? = null
        var last = down.position.y
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.size > 1) { if (vertical != true) vertical = false; break }
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            val dx = change.position.x - down.position.x
            val dy = change.position.y - down.position.y
            if (vertical == null && (abs(dx) > slop || abs(dy) > slop)) {
                vertical = abs(dy) > abs(dx) * 1.5f
                // what lies under the finger scrolls in itself that way: the drag is its own
                if (vertical == true && leave(down.position, dy)) vertical = false
                if (vertical == true) last = change.position.y
            }
            if (vertical == false) break
            if (vertical == true) {
                tracker.addPosition(change.uptimeMillis, change.position)
                onDrag(change.position.y - last)
                last = change.position.y
                change.consume()
            }
            if (!change.pressed) break
        }
        if (vertical == true) onEnd(tracker.calculateVelocity().y)
    }
}

/**
 * A picture that has the whole space, with what can be done to it underneath: [content] follows the finger — dragged up, it
 * lays [bottom] bare at the foot; dragged down again, it covers it. Let go, it settles: open when it was dragged a third of
 * the way or flicked, shut otherwise. With [bar], a short bar at the foot of the picture says that there is something to
 * pull up. Where [bottom] scrolls in itself ([scroll]), a drag that begins on it scrolls it as far as it goes that way, and
 * only then moves the picture.
 */
@Composable
fun PullUp(open: Boolean, onOpen: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, bar: Boolean = true, scroll: androidx.compose.foundation.ScrollState? = null, bottom: @Composable () -> Unit, content: @Composable () -> Unit) {
    var height by remember { mutableIntStateOf(0) }
    var whole by remember { mutableIntStateOf(0) }
    val inner by rememberUpdatedState(scroll)
    val now by rememberUpdatedState(open)
    val set by rememberUpdatedState(onOpen)
    val shift = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val flick = with(LocalDensity.current) { 500.dp.toPx() }
    LaunchedEffect(open, height) { shift.animateTo(if (open) -height.toFloat() else 0f, tween(220)) }
    Box(
        modifier.clipToBounds().background(SkUi.color(SkRole.GROUND)).onSizeChanged { whole = it.height }.verticalDrag(
            enabled,
            leave = { down, dy -> val s = inner; s != null && down.y > whole + shift.value && (if (dy < 0) s.canScrollForward else s.canScrollBackward) },
            onDrag = { step -> scope.launch { shift.snapTo((shift.value + step).coerceIn(-height.toFloat(), 0f)) } },
            onEnd = { speed ->
                val to = when {
                    speed < -flick -> true
                    speed > flick -> false
                    else -> -shift.value > height * (if (now) 0.67f else 0.33f)
                }
                set(to)
                scope.launch { shift.animateTo(if (to) -height.toFloat() else 0f, tween(200)) }
            },
        ),
    ) {
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { height = it.height }) { bottom() }
        // What lies over [bottom] takes every touch that falls on it: a tap into a gap between its parts must not reach a
        // button that lies hidden under it.
        Box(Modifier.fillMaxSize().offset { IntOffset(0, shift.value.roundToInt()) }.pointerInput(Unit) {}) {
            content()
            if (bar) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp).width(44.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(SkUi.color(SkRole.ICON_BUTTON).copy(alpha = 0.7f)))
        }
    }
}
