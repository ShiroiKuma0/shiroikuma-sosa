package shiroikuma.sosa.ui

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.animation.core.VectorConverter
import kotlinx.coroutines.launch

/** One pill of a set that can be put in order by hand: what names it in the kept order, and the pill itself. */
class PillItem(val key: String, val content: @Composable () -> Unit)

/** Whether a pill is being carried: what else would take the finger's way up or down — the pull-up under a picture — rests meanwhile. */
object PillCarry { @Volatile var on = false }

/**
 * Where a carried pill stands among [keys] while its middle is at [at], the other pills lying at [bounds]: it goes past
 * a pill once its middle has crossed that pill's — so that the pill it has just passed, lying under it still, does not
 * send it back —, and to the end of a row when it is carried beyond the row's last pill. [keys] itself where nothing moves.
 */
internal fun dropped(keys: List<String>, carried: String, at: Offset, bounds: Map<String, Rect>): List<String> {
    val mine = keys.indexOf(carried); if (mine < 0) return keys
    fun put(index: Int): List<String> { val rest = keys.filter { it != carried }.toMutableList(); rest.add(index.coerceIn(0, rest.size), carried); return rest }
    val others = keys.filter { it != carried && bounds[it] != null }
    others.firstOrNull { bounds.getValue(it).contains(at) }?.let { on ->
        val i = keys.indexOf(on); val middle = bounds.getValue(on).center.x
        return if (i > mine && at.x > middle) put(i) else if (i < mine && at.x < middle) put(i) else keys
    }
    // beside the pills: in a row's height, beyond its last pill or before its first
    val row = others.filter { val r = bounds.getValue(it); at.y >= r.top && at.y <= r.bottom }
    if (row.isEmpty()) return keys
    val last = row.maxBy { bounds.getValue(it).right }; val first = row.minBy { bounds.getValue(it).left }
    val rest = keys.filter { it != carried }
    return if (at.x > bounds.getValue(last).right) put(rest.indexOf(last) + 1) else if (at.x < bounds.getValue(first).left) put(rest.indexOf(first)) else keys
}

/** The order kept for the set [name], laid over [all]: the kept keys that still are, then what came since. */
internal fun pillOrder(kept: String, all: List<String>): List<String> {
    val known = kept.split(',').filter { it in all }.distinct()
    return known + all.filter { it !in known }
}

/**
 * Pills that flow in rows and are put in order by hand (白い熊, 2026-12-23): a pill held and carried is dropped where it
 * is to stand. The order is the set's own — [name] — for every page and book, kept in the app's preferences, with which
 * it travels in the export. [all] names every pill the set can have, in the order they stand in before any is moved;
 * [items] are those there are now.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrderedPills(name: String, all: List<String>, items: List<PillItem>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("shiroikuma_sosa", 0) }
    var order by remember(name) { mutableStateOf(pillOrder(prefs.getString("pills_$name", "") ?: "", all)) }
    val bounds = remember { androidx.compose.runtime.mutableStateMapOf<String, Rect>() }
    var carried by remember { mutableStateOf<String?>(null) }
    var by by remember { mutableStateOf(Offset.Zero) }
    var from by remember { mutableStateOf(Rect.Zero) }
    // the pills in sight as they stand while one is carried: the others make room for it as it goes (白い熊, 2026-12-23)
    var live by remember { mutableStateOf<List<String>?>(null) }
    val haptic = LocalHapticFeedback.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val kept = items.sortedBy { order.indexOf(it.key).let { i -> if (i < 0) Int.MAX_VALUE else i } }
    // The gesture of a pill lives on from the moment the pill first stood there, and with it what it was given then: the
    // order as it is now is asked for through this. 0.10.0+001 compared a drop with the order of that first moment — a
    // pill carried back to where it once stood was taken for not moved, and jumped back (白い熊, 2026-12-23).
    val standing = androidx.compose.runtime.rememberUpdatedState(kept.map { it.key })
    val shown = live?.let { l -> kept.sortedBy { l.indexOf(it.key).let { i -> if (i < 0) Int.MAX_VALUE else i } } } ?: kept
    fun end(keep: Boolean) {
        val now = live; val keys = standing.value
        if (keep && now != null && now != keys && now.toSet() == keys.toSet()) {
            // the pills in sight take their new places among all the set's pills, the others stay where they were
            val places = order.withIndex().filter { it.value in keys }.map { it.index }
            val next = order.toMutableList(); places.forEachIndexed { i, at -> next[at] = now[i] }
            order = next; prefs.edit().putString("pills_$name", next.joinToString(",")).apply()
        }
        carried = null; by = Offset.Zero; live = null; PillCarry.on = false
    }
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        shown.forEach { item ->
            androidx.compose.runtime.key(item.key) {
                val mine = carried == item.key
                // a pill that is given another place glides there
                val glide = remember { androidx.compose.animation.core.Animatable(Offset.Zero, Offset.VectorConverter) }
                Box(
                    Modifier.zIndex(if (mine) 1f else 0f)
                        .onGloballyPositioned {
                            val now = it.boundsInRoot(); val before = bounds[item.key]
                            if (before != now) {
                                bounds[item.key] = now
                                if (before != null && carried != null && carried != item.key && before.size == now.size)
                                    scope.launch { glide.snapTo(glide.value + (before.topLeft - now.topLeft)); glide.animateTo(Offset.Zero, androidx.compose.animation.core.tween(160)) }
                            }
                        }
                        .pointerInput(item.key) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { from = bounds[item.key] ?: Rect.Zero; by = Offset.Zero; live = standing.value; carried = item.key; PillCarry.on = true; haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                                onDrag = { change, amount ->
                                    change.consume(); by += amount
                                    live?.let { l -> val next = dropped(l, item.key, from.center + by, bounds); if (next != l) live = next }
                                },
                                onDragEnd = { end(true) },
                                onDragCancel = { end(false) },
                            )
                        },
                ) {
                    Box(Modifier.graphicsLayer {
                        if (mine) {
                            // under the finger, wherever its own place among the pills has gone meanwhile
                            val place = bounds[item.key]?.topLeft ?: from.topLeft
                            translationX = from.left + by.x - place.x; translationY = from.top + by.y - place.y; scaleX = 1.06f; scaleY = 1.06f; alpha = 0.85f
                        } else { translationX = glide.value.x; translationY = glide.value.y }
                    }) { item.content() }
                }
            }
        }
    }
}
