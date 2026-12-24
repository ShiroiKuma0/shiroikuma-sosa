package shiroikuma.sosa.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkUi
import shiroikuma.sosa.work.Texts

/**
 * A page and what was read of it, one over the other, to be read against each other (白い熊, 2026-12-20): above, the
 * page's picture; below, its text laid out as the page is — every line where its print lies, drawn out to its print's
 * length. The two are one sheet seen twice: a finger on either moves and enlarges both, so the same lines always stand
 * over each other. The bar between them is carried up and down. A page of lines that run downwards has the two side by
 * side instead, the text on the left, and begins at its right edge. Nothing opens the keyboard until a line is tapped;
 * then the line is corrected where it stands in the text, as a field of its own — no box over it; emptied, the line is
 * taken out —, and the sheet moves so that the line stays in sight — it is never
 * made smaller for the keyboard.
 *
 * [open] is the place of the line being corrected (as [Texts.Placed.index] counts), below 0 for none; [onOpen] and
 * [onKeep] open a line and keep what its box says. [foot] stands under the two.
 */
@Composable
fun TextReview(
    picture: ImageBitmap, lines: List<Texts.Placed>, modifier: Modifier, open: Int, draft: String, out: Boolean,
    onOpen: (Texts.Placed) -> Unit, onKeep: () -> Unit, onDraft: (String) -> Unit, onOut: (Boolean) -> Unit, foot: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("shiroikuma_sosa", 0) }
    // A page of lines that run downwards is read from the right, column by column: there the two stand side by side, the text
    // on the left (白い熊, 2026-12-20), the sheet is as high as the space, and it is moved sideways.
    val across = lines.count { it.said.upright } * 2 > lines.size
    val key = if (across) "review_split_across" else "review_split"
    var split by remember(across) { mutableFloatStateOf(prefs.getFloat(key, 0.5f).coerceIn(0.15f, 0.85f)) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var off by remember { mutableStateOf(Offset.Zero) }
    var upper by remember { mutableStateOf(IntSize.Zero) }; var lower by remember { mutableStateOf(IntSize.Zero) }
    val pw = picture.width.toFloat(); val ph = picture.height.toFloat()
    val wide = maxOf(upper.width, lower.width).toFloat()
    val narrow = minOf(upper.width, lower.width).toFloat(); val low = minOf(upper.height, lower.height).toFloat()
    // one point of the page in points of the screen: whole, the page is as wide as the space — as high, where the two stand side by side
    val base = if (across) low / ph else wide / pw
    val s = if (base > 0) base * zoom else 1f
    /** Where the sheet may lie: no further than its edges — down to where its end stands at the foot of the lower of the two. */
    fun held(o: Offset, by: Float): Offset {
        val k = base * by
        return Offset(o.x.coerceIn(minOf(0f, (if (across) narrow else wide) - pw * k), 0f), o.y.coerceIn(minOf(0f, low - ph * k), 0f))
    }
    val at: (Float, Float) -> Offset = { u, v -> Offset(u * pw * s + off.x, v * ph * s + off.y) }
    fun hit(p: Offset): Texts.Placed? {
        val u = (p.x - off.x) / s / pw; val v = (p.y - off.y) / s / ph
        return lines.filter { l -> val q = l.said.quad; u >= minOf(q[0], q[2], q[4], q[6]) - 0.004f && u <= maxOf(q[0], q[2], q[4], q[6]) + 0.004f && v >= minOf(q[1], q[3], q[5], q[7]) - 0.003f && v <= maxOf(q[1], q[3], q[5], q[7]) + 0.003f }
            .minByOrNull { l -> val q = l.said.quad; (maxOf(q[0], q[2], q[4], q[6]) - minOf(q[0], q[2], q[4], q[6])) * (maxOf(q[1], q[3], q[5], q[7]) - minOf(q[1], q[3], q[5], q[7])) }
    }
    val openNow by rememberUpdatedState(open); val keep by rememberUpdatedState(onKeep); val opened by rememberUpdatedState(onOpen); val hitNow by rememberUpdatedState(::hit)
    /** The fingers on either half: they move and enlarge the sheet, and a tap opens the line under it — or keeps the one that is open. */
    fun Modifier.sheet(): Modifier = this
        .pointerInput(Unit) {
            detectTransformGestures { centre, pan, by, _ ->
                val next = (zoom * by).coerceIn(1f, 6f)
                off = held((off - centre) * (next / zoom) + centre + pan, next); zoom = next
            }
        }
        .pointerInput(Unit) { detectTapGestures { if (openNow >= 0) keep() } }
    val chosen = lines.firstOrNull { it.index == open }
    // Every line in sight is a place of its own that takes the tap, laid where the line is drawn: what is tapped is what
    // opens. Told from the tap's place on the half instead, a tap on the first line opened the second (0.5.0+003).
    val places: @Composable () -> Unit = {
        val density = androidx.compose.ui.platform.LocalDensity.current; val highest = maxOf(upper.height, lower.height); val widest = maxOf(upper.width, lower.width)
        for (l in lines) {
            if (l.index == open) continue
            val q = l.said.quad
            val left = minOf(q[0], q[2], q[4], q[6]) * pw * s + off.x; val right = maxOf(q[0], q[2], q[4], q[6]) * pw * s + off.x
            val top = minOf(q[1], q[3], q[5], q[7]) * ph * s + off.y; val bottom = maxOf(q[1], q[3], q[5], q[7]) * ph * s + off.y
            if (bottom < 0 || top > highest || right < 0 || left > widest || right <= left || bottom <= top) continue
            androidx.compose.runtime.key(l.index) {
                Box(Modifier.offset { IntOffset(left.toInt(), top.toInt()) }.size(with(density) { (right - left).toDp() }, with(density) { (bottom - top).toDp() })
                    .pointerInput(l.index) { detectTapGestures { lines.firstOrNull { it.index == l.index }?.let { opened(it) } } })
            }
        }
    }
    // read from the right: the sheet begins at its right edge
    LaunchedEffect(across, base > 0f, narrow) { if (across && base > 0f && zoom == 1f && open < 0) off = Offset(minOf(0f, narrow - pw * base), 0f) }
    // The line being corrected stays in sight below, with room for its box over it; the sheet moves, its size stays.
    val room = with(androidx.compose.ui.platform.LocalDensity.current) { 44.dp.toPx() }
    LaunchedEffect(open, lower.height, s) {
        val l = chosen ?: return@LaunchedEffect
        if (lower.height <= 0) return@LaunchedEffect
        val q = l.said.quad; val top = minOf(q[1], q[3], q[5], q[7]) * ph * s + off.y; val bottom = maxOf(q[1], q[3], q[5], q[7]) * ph * s + off.y
        val floor = lower.height - 8f
        var move = 0f
        if (l.said.upright) { if (top < 8f) move = 8f - top else if (top + room > floor) move = floor - room - top }
        else { if (bottom > floor) move = floor - bottom; if (top + move < minOf(room, floor - (bottom - top))) move = minOf(room, floor - (bottom - top)) - top }
        // beside each other, the line also comes to the left edge of the text, so that its box has room to its right
        var along = 0f
        if (across && lower.width > 0) { val left = minOf(q[0], q[2], q[4], q[6]) * pw * s + off.x; val right = maxOf(q[0], q[2], q[4], q[6]) * pw * s + off.x; if (left < 8f) along = 8f - left else if (right > lower.width - 8f) along = lower.width - 8f - right }
        if (move != 0f || along != 0f) off = Offset(off.x + along, off.y + move)
    }
    val ground = SkUi.color(SkRole.GROUND); val ink = SkUi.color(SkRole.FIELD_TEXT); val faint = SkUi.color(SkRole.TEXT_NOTE); val accent = SkUi.color(SkRole.ACCENT)
    val doubt = SkUi.color(SkRole.SHOT_BLURRED); val hand = SkUi.color(SkRole.PAGE_HAND); val frame = SkUi.color(SkRole.FIELD_FRAME)
    val measurer = rememberTextMeasurer(cacheSize = 256)

    val pageHalf: @Composable (Modifier) -> Unit = { place ->
        Box(place.clipToBounds().background(SkUi.color(SkRole.SHOT_GROUND)).onSizeChanged { upper = it }.sheet()) {
            Canvas(Modifier.fillMaxSize()) {
                val k = pw * s / picture.width
                withTransform({ translate(off.x, off.y); scale(k, k, Offset.Zero) }) { drawImage(picture, dstOffset = IntOffset.Zero, filterQuality = if (k >= 1f) FilterQuality.None else FilterQuality.Medium) }
                chosen?.let { l -> val q = l.said.quad; val a = at(minOf(q[0], q[2], q[4], q[6]), minOf(q[1], q[3], q[5], q[7])); val b = at(maxOf(q[0], q[2], q[4], q[6]), maxOf(q[1], q[3], q[5], q[7])); drawRect(frame, a, Size(b.x - a.x, b.y - a.y), style = Stroke(2.dp.toPx())) }
            }
            LineMarks(lines, at)
            places()
        }
    }
    // what was read of it, laid out as the page is
    val textHalf: @Composable (Modifier) -> Unit = { place ->
        Box(place.clipToBounds().onSizeChanged { lower = it }.sheet()) {
            Canvas(Modifier.fillMaxSize()) {
                for (l in lines) {
                    val q = l.said.quad
                    val left = minOf(q[0], q[2], q[4], q[6]) * pw * s + off.x; val right = maxOf(q[0], q[2], q[4], q[6]) * pw * s + off.x
                    val top = minOf(q[1], q[3], q[5], q[7]) * ph * s + off.y; val bottom = maxOf(q[1], q[3], q[5], q[7]) * ph * s + off.y
                    if (bottom < 0 || top > size.height || right < 0 || left > size.width || l.said.text.isEmpty() || l.index == open) continue
                    val colour = if (l.gone) faint else ink; val struck = if (l.gone) TextDecoration.LineThrough else null
                    val mark = when { l.gone || l.laid || l.said.text != l.read -> hand; l.doubted -> doubt; else -> null }
                    if (l.said.upright) {
                        // a line that runs downwards: its letters one under the other, over the line's whole length
                        val letters = l.said.text.length; val each = (bottom - top) / letters; val letter = minOf((right - left) * 0.72f, each * 0.95f).coerceAtLeast(3f)
                        val laid = measurer.measure(l.said.text.toList().joinToString("\n"), TextStyle(color = colour, fontSize = letter.toSp(), lineHeight = each.toSp(), textDecoration = struck))
                        drawText(laid, topLeft = Offset(left + ((right - left) - laid.size.width) / 2f, top))
                        if (mark != null) lineMark(mark, frame, Offset(left, top - MARK_OFF.dp.toPx()), Offset(right, top - MARK_OFF.dp.toPx()))
                    } else {
                        // a line that runs along: as high as its print, and drawn out or pressed to its print's length
                        val letter = ((bottom - top) * 0.6f).coerceAtLeast(3f)
                        val laid = measurer.measure(l.said.text, TextStyle(color = colour, fontSize = letter.toSp(), textDecoration = struck), softWrap = false, maxLines = 1)
                        val stretch = if (laid.size.width > 0) ((right - left) / laid.size.width).coerceIn(0.5f, 1.6f) else 1f
                        withTransform({ translate(left, top + ((bottom - top) - laid.size.height) / 2f); scale(stretch, 1f, Offset.Zero) }) { drawText(laid) }
                        if (mark != null) lineMark(mark, frame, Offset(left - MARK_OFF.dp.toPx(), top), Offset(left - MARK_OFF.dp.toPx(), bottom))
                    }
                }
            }
            places()
            // The open line is corrected where it stands, in the text itself (白い熊, 2026-12-20: no box over it here): the
            // line becomes a field of its own size at its own place. A line emptied is a line taken out.
            chosen?.let { l ->
                val q = l.said.quad; val density = androidx.compose.ui.platform.LocalDensity.current
                val left = minOf(q[0], q[2], q[4], q[6]) * pw * s + off.x; val right = maxOf(q[0], q[2], q[4], q[6]) * pw * s + off.x
                val top = minOf(q[1], q[3], q[5], q[7]) * ph * s + off.y; val bottom = maxOf(q[1], q[3], q[5], q[7]) * ph * s + off.y
                val focus = remember { FocusRequester() }
                LaunchedEffect(l.index) { runCatching { focus.requestFocus() } }
                val change: (String) -> Unit = { t -> val text = t.replace("\n", ""); onDraft(text); onOut(text.isBlank()) }
                val edge = with(density) { 3.dp.toPx() }
                // The arrows lead from line to line: up and down where the lines run along; left to the next column and right to
                // the one before where they run downwards. What the line says is kept on the way.
                val place = lines.indexOf(l)
                fun step(by: Int): Boolean { val next = lines.getOrNull(place + by) ?: return true; onOpen(next); return true }
                val arrows = Modifier.onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) when (e.key) { Key.DirectionUp, Key.DirectionDown -> !l.said.upright; Key.DirectionLeft, Key.DirectionRight -> false; else -> false }
                    else if (!l.said.upright) when (e.key) { Key.DirectionUp -> step(-1); Key.DirectionDown -> step(1); else -> false }
                    else when (e.key) { Key.DirectionLeft -> step(1); Key.DirectionRight -> step(-1); else -> false }
                }
                // “As read” beside the line while it says something else than was read (白い熊, 2026-12-21): over its beginning
                // where it runs along, beside its top where it runs downwards.
                val fieldX = left.coerceIn(0f, maxOf(0f, lower.width - (right - left) - 2 * edge))
                if (draft != l.read) shiroikuma.sosa.sk.SkPill(
                    androidx.compose.ui.res.stringResource(shiroikuma.sosa.R.string.text_as_read),
                    Modifier.layout { measurable, c ->
                        val pill = measurable.measure(androidx.compose.ui.unit.Constraints()); val gap = 4.dp.roundToPx()
                        val px = if (!l.said.upright) (fieldX - edge).toInt() else if (right + edge + gap + pill.width <= lower.width) (right + edge).toInt() + gap else (left - edge).toInt() - gap - pill.width
                        val py = if (l.said.upright) (top - edge).toInt() else (top - edge).toInt() - gap - pill.height
                        layout(c.maxWidth, c.maxHeight) { pill.place(px.coerceAtLeast(0), py.coerceAtLeast(0)) }
                    },
                    icon = androidx.compose.material.icons.Icons.AutoMirrored.Rounded.Undo, textSize = SkUi.size(shiroikuma.sosa.sk.SkSize.NOTE_SIZE).sp,
                ) { onDraft(l.read); onOut(l.read.isBlank()) }
                if (l.said.upright) {
                    // downwards: a field one letter wide, in which every letter takes a row of its own
                    val letters = maxOf(1, l.said.text.length); val each = (bottom - top) / letters; val letter = minOf((right - left) * 0.72f, each * 0.95f).coerceAtLeast(3f)
                    BasicTextField(
                        draft, change,
                        Modifier.offset { IntOffset((left - edge).toInt(), (top - edge).toInt()) }.width(with(density) { (right - left + 2 * edge).toDp() })
                            .background(ground).border(1.25.dp, frame).padding(with(density) { edge.toDp() }).focusRequester(focus).then(arrows),
                        textStyle = TextStyle(color = ink, fontSize = with(density) { letter.toSp() }, lineHeight = with(density) { each.toSp() }, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                        cursorBrush = SolidColor(SkUi.color(SkRole.FIELD_CURSOR)),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { onKeep() }),
                    )
                } else {
                    val letter = ((bottom - top) * 0.6f).coerceAtLeast(with(density) { 12.sp.toPx() })
                    val x = fieldX
                    BasicTextField(
                        draft, change,
                        Modifier.offset { IntOffset((x - edge).toInt(), (top - edge).toInt()) }
                            .widthIn(min = with(density) { (right - left + 2 * edge).toDp() }, max = with(density) { maxOf(right - left + 2 * edge, lower.width - x + edge).toDp() })
                            .background(ground).border(1.25.dp, frame).padding(with(density) { edge.toDp() }).focusRequester(focus).then(arrows),
                        textStyle = TextStyle(color = ink, fontSize = with(density) { letter.toSp() }), singleLine = true,
                        cursorBrush = SolidColor(SkUi.color(SkRole.FIELD_CURSOR)),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { onKeep() }),
                    )
                }
            }
        }
    }
    BoxWithConstraints(modifier.background(ground).statusBarsPadding().navigationBarsPadding().imePadding()) {
        val all = if (across) maxWidth else maxHeight
        // The bar between the two, as 白い熊 Jami has it between its panes: a thin line with a handle in its middle. It is carried.
        val bar: @Composable (Modifier) -> Unit = { place ->
            Box(
                place.pointerInput(all, across) {
                    detectDragGestures(onDragEnd = { prefs.edit().putFloat(key, split).apply() }) { change, drag -> change.consume(); split = (split + (if (across) drag.x else drag.y) / all.toPx()).coerceIn(0.15f, 0.85f) }
                },
                contentAlignment = Alignment.Center,
            ) {
                if (across) { Box(Modifier.fillMaxHeight().width(1.25.dp).background(accent)); Box(Modifier.width(6.dp).height(72.dp).background(accent, RoundedCornerShape(3.dp))) }
                else { Box(Modifier.fillMaxWidth().height(1.25.dp).background(accent)); Box(Modifier.width(72.dp).height(6.dp).background(accent, RoundedCornerShape(3.dp))) }
            }
        }
        Column(Modifier.fillMaxSize()) {
            if (across) Row(Modifier.fillMaxWidth().weight(1f)) {
                textHalf(Modifier.fillMaxHeight().weight(split)); bar(Modifier.fillMaxHeight().width(22.dp)); pageHalf(Modifier.fillMaxHeight().weight(1f - split))
            } else {
                pageHalf(Modifier.fillMaxWidth().weight(split)); bar(Modifier.fillMaxWidth().height(22.dp)); textHalf(Modifier.fillMaxWidth().weight(1f - split))
            }
            foot()
        }
    }
}
