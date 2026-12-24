package shiroikuma.sosa.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shiroikuma.sosa.R
import shiroikuma.sosa.sk.SkPill
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkSize
import shiroikuma.sosa.sk.SkUi
import shiroikuma.sosa.work.Texts

/**
 * The mark of a line, from [from] to [to]: a bar in two tones (白い熊, 2026-12-24) — a core in [core], the frame's yellow,
 * with a border in [colour] round it, which says what the mark is of. A bar in one colour blends into a page of that
 * colour: the red mark of a doubted line was not seen on a red cover. Of the two, one always stands out.
 */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.lineMark(colour: androidx.compose.ui.graphics.Color, core: androidx.compose.ui.graphics.Color, from: Offset, to: Offset) {
    val edge = 2.dp.toPx(); val way = to - from; val long = way.getDistance()
    val out = if (long > 0f) way / long * edge else Offset.Zero
    drawLine(colour, from - out, to + out, MARK_CORE.dp.toPx() + 2 * edge)
    drawLine(core, from, to, MARK_CORE.dp.toPx())
}
private const val MARK_CORE = 3
/** How far a line's mark stands from the line, from its middle: clear of the print by its border and a little more. */
internal const val MARK_OFF = 8

/**
 * The marks of a page's lines, over the page: a short bar before a line the reader doubted, and before one that was
 * corrected or taken out by hand — at its left end, or over its top where it runs downwards. [at] leads from a place in
 * the page, in shares, to the screen.
 */
@Composable
fun LineMarks(lines: List<Texts.Placed>, at: (Float, Float) -> Offset) {
    val doubt = SkUi.color(SkRole.SHOT_BLURRED); val hand = SkUi.color(SkRole.PAGE_HAND); val core = SkUi.color(SkRole.FIELD_FRAME)
    Canvas(Modifier.fillMaxSize()) {
        val off = MARK_OFF.dp.toPx()
        for (l in lines) {
            val colour = when { l.gone || l.laid || l.said.text != l.read -> hand; l.doubted -> doubt; else -> continue }
            val q = l.said.quad
            if (l.said.upright) { val a = at(q[0], q[1]); val b = at(q[2], q[3]); lineMark(colour, core, Offset(a.x, a.y - off), Offset(b.x, b.y - off)) }
            else { val a = at(q[0], q[1]); val b = at(q[6], q[7]); lineMark(colour, core, Offset(a.x - off, a.y), Offset(b.x - off, b.y)) }
        }
    }
}

/**
 * One finger carried from where it came down, taken at once — no way to go first — and from everything else: [onStart]
 * where it came down, [onDrag] every step, [onEnd] where it let go and how far it went in all.
 */
private fun Modifier.carried(key: Any?, onStart: (Offset) -> Unit, onDrag: (Offset) -> Unit, onEnd: (Offset) -> Unit): Modifier = pointerInput(key) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false); down.consume(); onStart(down.position)
        var went = Offset.Zero
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            val step = change.positionChange(); change.consume()
            if (!change.pressed) break
            if (step != Offset.Zero) { went += step; onDrag(step) }
        }
        onEnd(went)
    }
}

/**
 * What was read of the page, told by light and shade (白い熊, 2026-12-21: yellow frames on white paper were poorly seen):
 * a veil lies over the page except where a line was read, so that the lines stand white and whatever the reader missed is
 * print on grey; a line taken out lies under the veil too. The line picked ([main]) has its frame in yellow edged in black,
 * which shows on paper and on the ground alike.
 */
@Composable
fun LineFrames(lines: List<Texts.Placed>, at: (Float, Float) -> Offset, main: Texts.Placed?) {
    val frame = SkUi.color(SkRole.FIELD_FRAME); val ground = SkUi.color(SkRole.GROUND)
    Canvas(Modifier.fillMaxSize()) {
        fun quad(q: FloatArray) = Path().apply { val a = at(q[0], q[1]); moveTo(a.x, a.y); for (i in 1 until 4) { val b = at(q[2 * i], q[2 * i + 1]); lineTo(b.x, b.y) }; close() }
        val from = at(0f, 0f); val to = at(1f, 1f)
        drawIntoCanvas { canvas ->
            // the veil over the page, and the read lines taken out of it again
            canvas.saveLayer(androidx.compose.ui.geometry.Rect(from, to), androidx.compose.ui.graphics.Paint())
            drawRect(ground.copy(alpha = 0.5f), from, androidx.compose.ui.geometry.Size(to.x - from.x, to.y - from.y))
            for (l in lines) if (!l.gone || l.index == main?.index) drawPath(quad(if (l.index == main?.index) main.said.quad else l.said.quad), ground, blendMode = androidx.compose.ui.graphics.BlendMode.Clear)
            canvas.restore()
        }
        if (main != null) { val q = quad(main.said.quad); drawPath(q, ground, style = Stroke(5.5.dp.toPx())); drawPath(q, frame, style = Stroke(2.5.dp.toPx())) }
    }
}

/** Where what belongs to a line stands: above it, or below it where there is no room above; beside a line that runs downwards, to its right, or to its left. */
private fun Modifier.byLine(upright: Boolean, left: Float, right: Float, top: Float, bottom: Float, floor: Float = Float.MAX_VALUE): Modifier = layout { measurable, c ->
    val gap = 6.dp.roundToPx()
    val most = if (upright) maxOf(c.maxWidth - right.toInt() - 2 * gap, left.toInt() - 2 * gap).coerceIn(140.dp.roundToPx().coerceAtMost(c.maxWidth), 320.dp.roundToPx().coerceAtMost(c.maxWidth)) else c.maxWidth - 2 * gap
    val least = if (upright) 0 else (right - left).toInt().coerceIn(0, most)
    val box = measurable.measure(Constraints(minWidth = least, maxWidth = most.coerceAtLeast(least), maxHeight = c.maxHeight))
    val x = (if (!upright) left.toInt() else if (right.toInt() + gap + box.width <= c.maxWidth) right.toInt() + gap else left.toInt() - gap - box.width).coerceIn(0, maxOf(0, c.maxWidth - box.width))
    val y = (if (upright) top.toInt() else if (top.toInt() - gap - box.height >= 0) top.toInt() - gap - box.height else bottom.toInt() + gap).coerceIn(0, maxOf(0, minOf(c.maxHeight.toFloat(), floor).toInt() - box.height))
    layout(c.maxWidth, c.maxHeight) { box.place(x, y) }
}

/**
 * The line [l] picked on the page: what it says, to be read against its print, in a label above it — beside it where it
 * runs downwards —, and a pencil that opens it for correcting ([onEdit]). A line the reader doubted has a tick as well,
 * which says that it reads right and takes its mark away ([onSure]). Nothing here calls the keyboard.
 */
@Composable
fun LineLabel(l: Texts.Placed, at: (Float, Float) -> Offset, onSure: (() -> Unit)? = null, onEdit: () -> Unit) {
    val q = l.said.quad; val corners = (0 until 4).map { at(q[2 * it], q[2 * it + 1]) }
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier.byLine(l.said.upright, corners.minOf { it.x }, corners.maxOf { it.x }, corners.minOf { it.y }, corners.maxOf { it.y })
            // a tap on the label is the label's: it does not pick the line that lies under it
            .pointerInput(Unit) { detectTapGestures { } }
            .background(SkUi.color(SkRole.GROUND), shape).border(2.dp, SkUi.color(SkRole.FIELD_FRAME), shape).padding(start = 10.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Text(
            l.said.text.ifBlank { "—" }, color = SkUi.color(if (l.gone) SkRole.TEXT_NOTE else SkRole.FIELD_TEXT), fontSize = SkUi.size(SkSize.LABEL_SIZE).sp,
            textDecoration = if (l.gone) TextDecoration.LineThrough else null, modifier = Modifier.weight(1f, fill = false),
        )
        if (onSure != null) RoundButton(Icons.Rounded.Check, stringResource(R.string.text_sure), onClick = onSure)
        RoundButton(Icons.Rounded.Edit, stringResource(R.string.text_correct), onClick = onEdit)
    }
}

/**
 * What a picked line is fitted to its print by (白い熊, 2026-12-21): a ring at each of its ends moves that end — the line
 * becomes longer or shorter, or leans. The line as a whole is not carried, and its place in the reading stays. [quad] is the line's four corners in the page, in
 * shares; [onMove] is told them as they are carried, [onEnd] when the finger lets go.
 */
@Composable
fun LineHandles(quad: FloatArray, upright: Boolean, at: (Float, Float) -> Offset, onMove: (FloatArray) -> Unit, onEnd: () -> Unit) {
    val now by rememberUpdatedState(quad); val way by rememberUpdatedState(at); val move by rememberUpdatedState(onMove); val end by rememberUpdatedState(onEnd)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val frame = SkUi.color(SkRole.FIELD_FRAME); val ground = SkUi.color(SkRole.GROUND)
    val c = (0 until 4).map { at(quad[2 * it], quad[2 * it + 1]) }
    /** Carries the corners [which] with the finger. */
    fun Modifier.carries(vararg which: Int): Modifier {
        var held = FloatArray(8)
        return carried(which.toList(), { held = now.copyOf() }, { drag ->
            val o = way(0f, 0f); val e = way(1f, 1f)
            if (e.x - o.x > 0f && e.y - o.y > 0f) { for (k in which) { held[2 * k] += drag.x / (e.x - o.x); held[2 * k + 1] += drag.y / (e.y - o.y) }; move(held.copyOf()) }
        }) { went -> if (went != Offset.Zero) end() }
    }
    val left = c.minOf { it.x }; val right = c.maxOf { it.x }; val top = c.minOf { it.y }; val bottom = c.maxOf { it.y }
    // its two ends: where it begins and where it ends, a little outside the print
    val ends = if (upright) listOf(intArrayOf(0, 1), intArrayOf(2, 3)) else listOf(intArrayOf(0, 3), intArrayOf(1, 2))
    val middle = Offset((left + right) / 2, (top + bottom) / 2)
    val touch = with(density) { 40.dp.toPx() }; val off = with(density) { 16.dp.toPx() }
    for (which in ends) {
        val m = Offset((c[which[0]].x + c[which[1]].x) / 2, (c[which[0]].y + c[which[1]].y) / 2)
        val d = m - middle; val n = d.getDistance().coerceAtLeast(1f); val p = m + d / n * off
        androidx.compose.runtime.key(which[0], which[1]) {
            Canvas(Modifier.offset { IntOffset((p.x - touch / 2).toInt(), (p.y - touch / 2).toInt()) }.size(40.dp).carries(*which)) {
                // a yellow ring on a black disc: seen on paper and on the ground alike
                drawCircle(ground, 11.dp.toPx()); drawCircle(frame, 7.5.dp.toPx(), style = Stroke(2.5.dp.toPx()))
            }
        }
    }
}

/**
 * The line [l] open on the page: a frame around it, and a box with what it says, to be corrected — above the line, or
 * below it where there is no room above; beside a line that runs downwards, to its right, or to its left where the
 * right has no room. The box says [draft]; [out] is whether the line is taken out of the text. [onDone] is “OK” and
 * the keyboard's own end; a tap outside the box keeps what it says just the same.
 */
@Composable
fun LineBox(l: Texts.Placed, at: (Float, Float) -> Offset, draft: String, out: Boolean, onDraft: (String) -> Unit, onOut: (Boolean) -> Unit, floor: Float = Float.MAX_VALUE, onDone: () -> Unit) {
    val q = l.said.quad; val corners = (0 until 4).map { at(q[2 * it], q[2 * it + 1]) }
    val left = corners.minOf { it.x }; val right = corners.maxOf { it.x }; val top = corners.minOf { it.y }; val bottom = corners.maxOf { it.y }
    val frame = SkUi.color(SkRole.FIELD_FRAME); val shape = RoundedCornerShape(8.dp)
    val focus = remember { FocusRequester() }
    LaunchedEffect(l.index) { runCatching { focus.requestFocus() } }
    Canvas(Modifier.fillMaxSize()) {
        drawPath(Path().apply { moveTo(corners[0].x, corners[0].y); for (i in 1 until 4) lineTo(corners[i].x, corners[i].y); close() }, frame, style = Stroke(2.dp.toPx()))
    }
    Column(
        Modifier.byLine(l.said.upright, left, right, top, bottom, floor).background(SkUi.color(SkRole.GROUND), shape).border(2.dp, frame, shape).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        BasicTextField(
            draft, { onDraft(it.replace("\n", "")) }, Modifier.focusRequester(focus),
            textStyle = TextStyle(color = SkUi.color(if (out) SkRole.TEXT_NOTE else SkRole.FIELD_TEXT), fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, textDecoration = if (out) TextDecoration.LineThrough else null),
            cursorBrush = SolidColor(SkUi.color(SkRole.FIELD_CURSOR)),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { onDone() }),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val small = SkUi.size(SkSize.NOTE_SIZE).sp
            SkPill(stringResource(R.string.text_as_read), icon = Icons.AutoMirrored.Rounded.Undo, enabled = draft != l.read, textSize = small) { onDraft(l.read) }
            if (out) SkPill(stringResource(R.string.text_put_back), icon = Icons.Rounded.Visibility, textSize = small) { onOut(false) }
            else SkPill(stringResource(R.string.text_remove), icon = Icons.Rounded.VisibilityOff, destructive = true, textSize = small) { onOut(true) }
            SkPill(stringResource(R.string.sk_ok), main = true, icon = Icons.Rounded.Check, textSize = small) { onDone() }
        }
    }
}
