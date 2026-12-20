package shiroikuma.sosa.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkUi
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** What of the cut's frame a finger holds: an edge, a corner (two edges), or the whole frame. */
private class Hold(val left: Boolean, val top: Boolean, val right: Boolean, val bottom: Boolean) {
    val all: Boolean get() = left && top && right && bottom
}

/**
 * The cut of a page, set by hand: the page's whole picture with the cut as a frame over it. Every edge and every corner
 * of the frame is dragged by the finger, the whole frame by its inside; while a finger holds it, a magnifier in a corner
 * away from the finger shows the place enlarged, so that an edge can be laid along a line of print.
 *
 * [picture] may be a reduced copy: [width] and [height] are the true size, in which [cut] counts (left, top, right,
 * bottom). The frame keeps inside [bounds] — the picture, and where the cut already reached past it, that far.
 */
@Composable
fun CutEditor(picture: ImageBitmap, width: Int, height: Int, cut: IntArray, bounds: IntArray, tilt: Float = 0f, lines: Boolean = false, onChange: (IntArray) -> Unit) {
    var space by remember { mutableStateOf(IntSize.Zero) }
    // the frame while it is dragged, in the picture's own points
    var frame by remember(picture) { mutableStateOf(floatArrayOf(cut[0].toFloat(), cut[1].toFloat(), cut[2].toFloat(), cut[3].toFloat())) }
    var held by remember { mutableStateOf<Hold?>(null) }
    var finger by remember { mutableStateOf(Offset.Zero) }
    val line = SkUi.color(SkRole.CUT_FRAME); val casing = SkUi.color(SkRole.CUT_CASING); val shade = SkUi.color(SkRole.CUT_SHADE).copy(alpha = 0.6f)
    val ground = SkUi.color(SkRole.SHOT_GROUND)
    val bw = (bounds[2] - bounds[0]).toFloat(); val bh = (bounds[3] - bounds[1]).toFloat()
    Canvas(
        Modifier.fillMaxSize().clipToBounds().onSizeChanged { space = it }
            .pointerInput(picture, bounds[0], bounds[1], bounds[2], bounds[3]) {
                val reach = 30.dp.toPx(); val pad = 36.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val fit = min((size.width - 2 * pad) / bw, (size.height - 2 * pad) / bh)
                    val ox = (size.width - bw * fit) / 2 - bounds[0] * fit; val oy = (size.height - bh * fit) / 2 - bounds[1] * fit
                    val f = frame
                    val l = ox + f[0] * fit; val t = oy + f[1] * fit; val r = ox + f[2] * fit; val b = oy + f[3] * fit
                    val p = down.position
                    val inX = p.x > l - reach && p.x < r + reach; val inY = p.y > t - reach && p.y < b + reach
                    // the nearer of two facing edges, where the frame is so small that both are in reach
                    val nearL = inY && abs(p.x - l) < reach && abs(p.x - l) <= abs(p.x - r)
                    val nearR = inY && abs(p.x - r) < reach && !nearL
                    val nearT = inX && abs(p.y - t) < reach && abs(p.y - t) <= abs(p.y - b)
                    val nearB = inX && abs(p.y - b) < reach && !nearT
                    val hold = when {
                        nearL || nearR || nearT || nearB -> Hold(nearL, nearT, nearR, nearB)
                        p.x in l..r && p.y in t..b -> Hold(true, true, true, true)
                        else -> null
                    }
                    if (hold != null) {
                        held = hold; finger = p
                        val least = 48f
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val d = change.positionChange() / fit
                            val n = frame.copyOf()
                            if (hold.all) {
                                val dx = d.x.coerceIn(bounds[0] - n[0], bounds[2] - n[2]); val dy = d.y.coerceIn(bounds[1] - n[1], bounds[3] - n[3])
                                n[0] += dx; n[2] += dx; n[1] += dy; n[3] += dy
                            } else {
                                if (hold.left) n[0] = (n[0] + d.x).coerceIn(bounds[0].toFloat(), n[2] - least)
                                if (hold.right) n[2] = (n[2] + d.x).coerceIn(n[0] + least, bounds[2].toFloat())
                                if (hold.top) n[1] = (n[1] + d.y).coerceIn(bounds[1].toFloat(), n[3] - least)
                                if (hold.bottom) n[3] = (n[3] + d.y).coerceIn(n[1] + least, bounds[3].toFloat())
                            }
                            frame = n; finger = change.position
                            change.consume()
                        } while (change.pressed)
                        held = null
                        onChange(IntArray(4) { Math.round(frame[it]) })
                    }
                }
            },
    ) {
        if (bw <= 0 || bh <= 0) return@Canvas
        val pad = 36.dp.toPx()
        val fit = min((size.width - 2 * pad) / bw, (size.height - 2 * pad) / bh)
        val ox = (size.width - bw * fit) / 2 - bounds[0] * fit; val oy = (size.height - bh * fit) / 2 - bounds[1] * fit
        val kx = picture.width.toFloat() / width; val ky = picture.height.toFloat() / height
        // the picture, and the frame over it, drawn where one point of the picture is [k] of the screen's and (0, 0) lies at [o]
        fun DrawScope.scene(o: Offset, k: Float, handles: Boolean) {
            // the picture lies under the frame turned by the fine turn, about its own middle; the frame stays upright
            withTransform({ translate(o.x, o.y); scale(k / kx, k / ky, Offset.Zero); rotate(tilt, Offset(picture.width / 2f, picture.height / 2f)) }) {
                drawImage(picture, dstOffset = IntOffset.Zero, filterQuality = if (k / kx >= 1f) FilterQuality.None else FilterQuality.Medium)
            }
            val f = frame
            val l = o.x + f[0] * k; val t = o.y + f[1] * k; val r = o.x + f[2] * k; val b = o.y + f[3] * k
            // what the cut leaves out is darkened
            val far = 100000f
            drawRect(shade, Offset(-far, -far), Size(2 * far, far + t)); drawRect(shade, Offset(-far, b), Size(2 * far, far))
            drawRect(shade, Offset(-far, t), Size(far + l, b - t)); drawRect(shade, Offset(r, t), Size(far, b - t))
            val thin = 2.dp.toPx(); val edge = 1.2.dp.toPx()
            drawRect(casing, Offset(l, t), Size(r - l, b - t), style = Stroke(thin + 2 * edge))
            drawRect(line, Offset(l, t), Size(r - l, b - t), style = Stroke(thin))
            // while the picture is turned, level lines across the frame: what should be level is laid along them
            if (lines && handles) for (i in 1..5) { val y = t + (b - t) * i / 6; drawLine(casing.copy(alpha = 0.7f), Offset(l, y), Offset(r, y), 2.4.dp.toPx()); drawLine(line.copy(alpha = 0.8f), Offset(l, y), Offset(r, y), 1.dp.toPx()) }
            if (!handles) return
            // the grips: a thick angle at every corner, a thick bar in the middle of every edge
            val thick = 5.dp.toPx(); val arm = min(22.dp.toPx(), min(r - l, b - t) / 3)
            fun grip(a: Offset, z: Offset) { drawLine(casing, a, z, thick + 2 * edge, StrokeCap.Round); drawLine(line, a, z, thick, StrokeCap.Round) }
            for ((x, sx) in listOf(l to 1f, r to -1f)) for ((y, sy) in listOf(t to 1f, b to -1f)) { grip(Offset(x, y), Offset(x + sx * arm, y)); grip(Offset(x, y), Offset(x, y + sy * arm)) }
            val mx = (l + r) / 2; val my = (t + b) / 2
            grip(Offset(mx - arm / 2, t), Offset(mx + arm / 2, t)); grip(Offset(mx - arm / 2, b), Offset(mx + arm / 2, b))
            grip(Offset(l, my - arm / 2), Offset(l, my + arm / 2)); grip(Offset(r, my - arm / 2), Offset(r, my + arm / 2))
        }
        scene(Offset(ox, oy), fit, true)
        // The magnifier: the place under the finger, in a corner away from it.
        val hold = held ?: return@Canvas
        if (hold.all) return@Canvas
        val f = frame
        val at = Offset(
            if (hold.left) f[0] else if (hold.right) f[2] else ((finger.x - ox) / fit).coerceIn(f[0], f[2]),
            if (hold.top) f[1] else if (hold.bottom) f[3] else ((finger.y - oy) / fit).coerceIn(f[1], f[3]),
        )
        val side = min(150.dp.toPx(), min(size.width, size.height) * 0.42f); val gap = 8.dp.toPx()
        val x = if (finger.x < size.width / 2) size.width - side - gap else gap
        val y = if (finger.y < size.height / 2) size.height - side - gap else gap
        val box = Rect(Offset(x, y), Size(side, side))
        // one point of the picture on at least one and a half of the screen's, and never less than three times the view around it
        val k = max(fit * 3f, 1.5f)
        clipRect(box.left, box.top, box.right, box.bottom) {
            drawRect(ground, box.topLeft, box.size)
            scene(Offset(box.center.x - at.x * k, box.center.y - at.y * k), k, false)
        }
        drawRect(casing, box.topLeft, box.size, style = Stroke(5.dp.toPx()))
        drawRect(line, box.topLeft, box.size, style = Stroke(2.5.dp.toPx()))
    }
}

/**
 * “Erase to paper”, set by hand: the page's whole picture, over which a finger drags out the regions that are to become
 * paper. Those set already are shown darkened in their frames. [picture] may be a reduced copy: [width] and [height] are
 * the true size, in which the [regions] count (left, top, right, bottom).
 */
@Composable
fun EraseEditor(picture: ImageBitmap, width: Int, height: Int, regions: List<IntArray>, onAdd: (IntArray) -> Unit) {
    // the region being dragged out, in the picture's own points
    var drag by remember { mutableStateOf<Rect?>(null) }
    val line = SkUi.color(SkRole.CUT_FRAME); val casing = SkUi.color(SkRole.CUT_CASING); val shade = SkUi.color(SkRole.CUT_SHADE).copy(alpha = 0.6f)
    Canvas(
        Modifier.fillMaxSize().clipToBounds().pointerInput(picture, width, height) {
            val pad = 36.dp.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val fit = min((size.width - 2 * pad) / width, (size.height - 2 * pad) / height)
                val ox = (size.width - width * fit) / 2; val oy = (size.height - height * fit) / 2
                fun at(p: Offset) = Offset(((p.x - ox) / fit).coerceIn(0f, width.toFloat()), ((p.y - oy) / fit).coerceIn(0f, height.toFloat()))
                val from = at(down.position); var to = from
                do {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    to = at(change.position)
                    drag = Rect(min(from.x, to.x), min(from.y, to.y), max(from.x, to.x), max(from.y, to.y))
                    change.consume()
                } while (change.pressed)
                val r = drag; drag = null
                // a mere touch erases nothing
                if (r != null && r.width >= 12f && r.height >= 12f) onAdd(intArrayOf(Math.round(r.left), Math.round(r.top), Math.round(r.right), Math.round(r.bottom)))
            }
        },
    ) {
        if (width <= 0 || height <= 0) return@Canvas
        val pad = 36.dp.toPx()
        val fit = min((size.width - 2 * pad) / width, (size.height - 2 * pad) / height)
        val ox = (size.width - width * fit) / 2; val oy = (size.height - height * fit) / 2
        val kx = picture.width.toFloat() / width; val ky = picture.height.toFloat() / height
        withTransform({ translate(ox, oy); scale(fit / kx, fit / ky, Offset.Zero) }) {
            drawImage(picture, dstOffset = IntOffset.Zero, filterQuality = if (fit / kx >= 1f) FilterQuality.None else FilterQuality.Medium)
        }
        val thin = 2.dp.toPx(); val edge = 1.2.dp.toPx()
        fun frame(l: Float, t: Float, r: Float, b: Float, filled: Boolean) {
            val at = Offset(ox + l * fit, oy + t * fit); val of = Size((r - l) * fit, (b - t) * fit)
            if (filled) drawRect(shade, at, of)
            drawRect(casing, at, of, style = Stroke(thin + 2 * edge)); drawRect(line, at, of, style = Stroke(thin))
        }
        for (r in regions) frame(r[0].toFloat(), r[1].toFloat(), r[2].toFloat(), r[3].toFloat(), true)
        drag?.let { frame(it.left, it.top, it.right, it.bottom, false) }
    }
}

/**
 * The book's outline in a shot, set by hand: the upright shot with the outline over it. Each of the four corners is dragged
 * onto a corner of the book — a magnifier in a corner of the view shows the place enlarged meanwhile —, and the line across
 * onto the fold. [quad] holds the corners in the picture's true points ([width] by [height]; upper left, upper right, lower
 * right, lower left), [fold] where the fold crosses, as a share of the way from the left to the right edge; below 0 there
 * is none, and the shot is one page.
 */
@Composable
fun OutlineEditor(picture: ImageBitmap, width: Int, height: Int, quad: FloatArray, fold: Float, onChange: (FloatArray, Float) -> Unit) {
    var q by remember(picture) { mutableStateOf(quad.copyOf()) }
    var t by remember(picture) { mutableStateOf(fold) }
    if (fold < 0f != t < 0f) t = fold      // one page or two is switched outside
    var held by remember { mutableStateOf(-1) }      // a corner 0…3, 4 for the fold, or an edge 5…8: the one from corner 0, 1, 2, 3 to the next
    var finger by remember { mutableStateOf(Offset.Zero) }
    val line = SkUi.color(SkRole.CUT_FRAME); val casing = SkUi.color(SkRole.CUT_CASING); val shade = SkUi.color(SkRole.CUT_SHADE).copy(alpha = 0.5f)
    val ground = SkUi.color(SkRole.SHOT_GROUND)
    fun top(v: FloatArray, s: Float) = Offset(v[0] + s * (v[2] - v[0]), v[1] + s * (v[3] - v[1]))
    fun foot(v: FloatArray, s: Float) = Offset(v[6] + s * (v[4] - v[6]), v[7] + s * (v[5] - v[7]))
    Canvas(
        Modifier.fillMaxSize().clipToBounds().pointerInput(picture, width, height) {
            val reach = 36.dp.toPx(); val pad = 36.dp.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val fit = min((size.width - 2 * pad) / width, (size.height - 2 * pad) / height)
                val ox = (size.width - width * fit) / 2; val oy = (size.height - height * fit) / 2
                fun there(p: Offset) = Offset((p.x - ox) / fit, (p.y - oy) / fit)
                val p = there(down.position)
                val corner = (0..3).minByOrNull { (Offset(q[2 * it], q[2 * it + 1]) - p).getDistance() }!!
                fun middle(i: Int) = Offset((q[2 * i] + q[2 * ((i + 1) % 4)]) / 2, (q[2 * i + 1] + q[2 * ((i + 1) % 4) + 1]) / 2)
                val edge = (0..3).minByOrNull { (middle(it) - p).getDistance() }!!
                val hold = when {
                    (Offset(q[2 * corner], q[2 * corner + 1]) - p).getDistance() * fit < reach -> corner
                    // the grip in the middle of an edge moves the whole edge
                    (middle(edge) - p).getDistance() * fit < reach -> 5 + edge
                    t >= 0f -> {
                        // how far the finger is from the fold's line
                        val a = top(q, t); val b = foot(q, t); val along = b - a; val len = along.getDistance().coerceAtLeast(1f)
                        if (abs(along.x * (p.y - a.y) - along.y * (p.x - a.x)) / len * fit < reach) 4 else -1
                    }
                    else -> -1
                }
                if (hold >= 0) {
                    held = hold; finger = down.position
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val at = there(change.position)
                        if (hold < 4) {
                            val d = change.positionChange() / fit
                            q = q.copyOf().also { it[2 * hold] = (it[2 * hold] + d.x).coerceIn(0f, width.toFloat()); it[2 * hold + 1] = (it[2 * hold + 1] + d.y).coerceIn(0f, height.toFloat()) }
                        } else if (hold >= 5) {
                            // both ends of the edge go the same way, as far as the picture lets both
                            val a = hold - 5; val z = (a + 1) % 4
                            val d = change.positionChange() / fit
                            val dx = d.x.coerceIn(-minOf(q[2 * a], q[2 * z]), width - maxOf(q[2 * a], q[2 * z])); val dy = d.y.coerceIn(-minOf(q[2 * a + 1], q[2 * z + 1]), height - maxOf(q[2 * a + 1], q[2 * z + 1]))
                            q = q.copyOf().also { it[2 * a] += dx; it[2 * z] += dx; it[2 * a + 1] += dy; it[2 * z + 1] += dy }
                        } else {
                            // the share at which the fold's line runs through the finger
                            var lo = 0.05f; var hi = 0.95f
                            repeat(20) { val m = (lo + hi) / 2; val a = top(q, m); val b = foot(q, m); if ((b.x - a.x) * (at.y - a.y) - (b.y - a.y) * (at.x - a.x) < 0) lo = m else hi = m }
                            t = (lo + hi) / 2
                        }
                        finger = change.position
                        change.consume()
                    } while (change.pressed)
                    held = -1
                    onChange(q.copyOf(), t)
                }
            }
        },
    ) {
        if (width <= 0 || height <= 0) return@Canvas
        val pad = 36.dp.toPx()
        val fit = min((size.width - 2 * pad) / width, (size.height - 2 * pad) / height)
        val ox = (size.width - width * fit) / 2; val oy = (size.height - height * fit) / 2
        val kx = picture.width.toFloat() / width; val ky = picture.height.toFloat() / height
        fun DrawScope.scene(o: Offset, k: Float, grips: Boolean) {
            withTransform({ translate(o.x, o.y); scale(k / kx, k / ky, Offset.Zero) }) {
                drawImage(picture, dstOffset = IntOffset.Zero, filterQuality = if (k / kx >= 1f) FilterQuality.None else FilterQuality.Medium)
            }
            fun at(p: Offset) = Offset(o.x + p.x * k, o.y + p.y * k)
            val c = List(4) { at(Offset(q[2 * it], q[2 * it + 1])) }
            // what lies outside the outline is darkened
            val far = 100000f
            val outside = androidx.compose.ui.graphics.Path().apply {
                fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                addRect(Rect(-far, -far, far, far)); moveTo(c[0].x, c[0].y); for (i in 1..3) lineTo(c[i].x, c[i].y); close()
            }
            drawPath(outside, shade)
            val thin = 2.dp.toPx(); val edge = 1.2.dp.toPx()
            fun stroke(a: Offset, z: Offset, w: Float) { drawLine(casing, a, z, w + 2 * edge, StrokeCap.Round); drawLine(line, a, z, w, StrokeCap.Round) }
            for (i in 0..3) stroke(c[i], c[(i + 1) % 4], thin)
            if (t >= 0f) stroke(at(top(q, t)), at(foot(q, t)), thin)
            if (!grips) return
            for (p in c) { drawCircle(casing, 11.dp.toPx(), p); drawCircle(line, 11.dp.toPx() - edge, p, style = Stroke(3.dp.toPx())) }
            // a thick bar in the middle of every edge: the grip of the whole edge
            for (i in 0..3) { val a = c[i]; val z = c[(i + 1) % 4]; val m = (a + z) / 2f; val along = (z - a).let { v -> v / v.getDistance().coerceAtLeast(1f) } * 13.dp.toPx(); stroke(m - along, m + along, 6.dp.toPx()) }
            if (t >= 0f) { val m = (at(top(q, t)) + at(foot(q, t))) / 2f; val arm = 16.dp.toPx(); stroke(m - Offset(0f, arm), m + Offset(0f, arm), 6.dp.toPx()) }
        }
        scene(Offset(ox, oy), fit, true)
        // The magnifier: the corner that is held, in a corner of the view away from the finger.
        val h = held
        if (h !in 0..3 && h < 5) return@Canvas
        val at = if (h < 4) Offset(q[2 * h], q[2 * h + 1]) else Offset((q[2 * (h - 5)] + q[2 * ((h - 4) % 4)]) / 2, (q[2 * (h - 5) + 1] + q[2 * ((h - 4) % 4) + 1]) / 2)
        val side = min(150.dp.toPx(), min(size.width, size.height) * 0.42f); val gap = 8.dp.toPx()
        val x = if (finger.x < size.width / 2) size.width - side - gap else gap
        val y = if (finger.y < size.height / 2) size.height - side - gap else gap
        val box = Rect(Offset(x, y), Size(side, side))
        val k = max(fit * 3f, 1f)
        clipRect(box.left, box.top, box.right, box.bottom) {
            drawRect(ground, box.topLeft, box.size)
            scene(Offset(box.center.x - at.x * k, box.center.y - at.y * k), k, false)
        }
        drawRect(casing, box.topLeft, box.size, style = Stroke(5.dp.toPx()))
        drawRect(line, box.topLeft, box.size, style = Stroke(2.5.dp.toPx()))
    }
}

/**
 * The fine turn of a page, set on a scale that is drawn past a mark: dragged to the right, the picture turns to the right.
 * [tenths] of a degree, within [most] either way; a line of the scale is half a degree, a taller one a whole, and the
 * longest stands at none. A tap on the number sets it back to none. [onHeld] says while a finger is on the scale.
 */
@Composable
fun TiltScale(tenths: Int, most: Int, modifier: Modifier = Modifier, onHeld: (Boolean) -> Unit = {}, onChange: (Int) -> Unit) {
    val now by androidx.compose.runtime.rememberUpdatedState(tenths)
    val line = SkUi.color(SkRole.CUT_FRAME); val dim = SkUi.color(SkRole.TEXT_NOTE)
    androidx.compose.foundation.layout.Column(modifier, horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
        androidx.compose.material3.Text(
            androidx.compose.ui.res.stringResource(shiroikuma.sosa.R.string.page_tilt, (if (tenths > 0) "+" else if (tenths < 0) "−" else "") + "%.1f".format(abs(tenths) / 10f)),
            color = if (tenths == 0) dim else line, fontSize = SkUi.size(shiroikuma.sosa.sk.SkSize.NOTE_SIZE).sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).clickable { onChange(0) }.padding(horizontal = 12.dp, vertical = 3.dp),
        )
        Canvas(
            Modifier.fillMaxWidth().height(36.dp).clipToBounds().pointerInput(most) {
                val step = 3.dp.toPx()      // the way of the finger for a tenth of a degree
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    onHeld(true)
                    var from = now; var way = 0f
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        way += change.positionChange().x
                        val to = (from + (way / step).toInt()).coerceIn(-most, most)
                        if (to != now) onChange(to)
                        change.consume()
                    } while (change.pressed)
                    onHeld(false)
                }
            },
        ) {
            val step = 3.dp.toPx(); val mid = size.width / 2
            var v = -most
            while (v <= most) {
                // the scale goes with the finger: the line of none stands to the right of the mark when the picture is turned to the right
                val x = mid + (tenths - v) * step
                if (x > -step && x < size.width + step) {
                    val tall = if (v == 0) size.height * 0.95f else if (v % 10 == 0) size.height * 0.62f else size.height * 0.36f
                    drawLine(if (v == 0) line else dim, Offset(x, size.height - tall), Offset(x, size.height), if (v == 0) 3.dp.toPx() else 1.5.dp.toPx())
                }
                v += 5
            }
            drawLine(line, Offset(mid, 0f), Offset(mid, size.height), 2.5.dp.toPx())
        }
    }
}
