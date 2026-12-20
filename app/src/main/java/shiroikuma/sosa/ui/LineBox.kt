package shiroikuma.sosa.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shiroikuma.sosa.R
import shiroikuma.sosa.sk.SkPill
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkSize
import shiroikuma.sosa.sk.SkUi
import shiroikuma.sosa.work.Texts

/**
 * The marks of a page's lines, over the page: a short bar before a line the reader doubted, and before one that was
 * corrected or taken out by hand — at its left end, or over its top where it runs downwards. [at] leads from a place in
 * the page, in shares, to the screen.
 */
@Composable
fun LineMarks(lines: List<Texts.Placed>, at: (Float, Float) -> Offset) {
    val doubt = SkUi.color(SkRole.SHOT_BLURRED); val hand = SkUi.color(SkRole.PAGE_HAND)
    Canvas(Modifier.fillMaxSize()) {
        val off = 5.dp.toPx(); val thick = 3.dp.toPx()
        for (l in lines) {
            val colour = when { l.gone || l.said.text != l.read -> hand; l.sure < Texts.DOUBT -> doubt; else -> continue }
            val q = l.said.quad
            if (l.said.upright) { val a = at(q[0], q[1]); val b = at(q[2], q[3]); drawLine(colour, Offset(a.x, a.y - off), Offset(b.x, b.y - off), thick) }
            else { val a = at(q[0], q[1]); val b = at(q[6], q[7]); drawLine(colour, Offset(a.x - off, a.y), Offset(b.x - off, b.y), thick) }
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
        Modifier.layout { measurable, c ->
            val gap = 6.dp.roundToPx()
            val most = if (l.said.upright) maxOf(c.maxWidth - right.toInt() - 2 * gap, left.toInt() - 2 * gap).coerceIn(140.dp.roundToPx().coerceAtMost(c.maxWidth), 320.dp.roundToPx().coerceAtMost(c.maxWidth)) else c.maxWidth - 2 * gap
            val least = if (l.said.upright) 0 else (right - left).toInt().coerceIn(0, most)
            val box = measurable.measure(Constraints(minWidth = least, maxWidth = most.coerceAtLeast(least), maxHeight = c.maxHeight))
            val x = (if (!l.said.upright) left.toInt() else if (right.toInt() + gap + box.width <= c.maxWidth) right.toInt() + gap else left.toInt() - gap - box.width).coerceIn(0, maxOf(0, c.maxWidth - box.width))
            val y = (if (l.said.upright) top.toInt() else if (top.toInt() - gap - box.height >= 0) top.toInt() - gap - box.height else bottom.toInt() + gap).coerceIn(0, maxOf(0, minOf(c.maxHeight.toFloat(), floor).toInt() - box.height))
            layout(c.maxWidth, c.maxHeight) { box.place(x, y) }
        }.background(SkUi.color(SkRole.GROUND), shape).border(2.dp, frame, shape).padding(horizontal = 8.dp, vertical = 6.dp),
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
