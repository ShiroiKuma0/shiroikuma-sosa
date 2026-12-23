package shiroikuma.sosa.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropPortrait
import androidx.compose.material.icons.rounded.Polyline
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import shiroikuma.sosa.R
import shiroikuma.sosa.project.FocusMode
import shiroikuma.sosa.project.ProjectStore
import shiroikuma.sosa.sk.SkPill
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkSize
import shiroikuma.sosa.sk.SkToast
import shiroikuma.sosa.sk.SkUi


/** What a shot's screen is asked to open with: its outline tool, where a page sent the way there. */
object ShotAsk { var outline = false }

/**
 * One shot, whole, with the page's top up: swipe left for the next and right for the one before;
 * pinch to enlarge it up to twice its own points, drag to move it, tap twice for point by point
 * and back. Under it what was recorded with the shot.
 */
@Composable
fun ShotScreen(bookId: String, index: Int, onBack: () -> Unit, onIndex: (Int) -> Unit, onRetake: (String) -> Unit) {
    val book = ProjectStore.get(bookId)
    BackHandler(onBack = onBack)
    BackHandler(enabled = Full.on) { Full.on = false }
    val shot = book?.shots?.getOrNull(index)
    if (book == null || shot == null) { LaunchedEffect(Unit) { onBack() }; return }
    val file = remember(bookId, shot.file) { ProjectStore.original(bookId, shot) }
    // Up to 4096 points on the longer side: a twelve-megapixel shot is shown point by point.
    val picture by produceState<ImageBitmap?>(null, file?.path) {
        value = null
        value = if (file == null) null else withContext(Dispatchers.IO) { Pictures.whole(file, 4096)?.asImageBitmap() }
    }
    var missing by remember(shot.file) { mutableStateOf(false) }
    // The book's outline by hand: the upright shot with the four corners and the fold over it, until it is applied or given up.
    val context = androidx.compose.ui.platform.LocalContext.current
    var outlining by remember(shot.file) { mutableStateOf(false) }
    val upright by produceState<Triple<ImageBitmap, Int, Int>?>(null, outlining, file?.path) {
        value = if (!outlining || file == null) null else withContext(Dispatchers.IO) {
            val raw = Pictures.whole(file, 4096) ?: return@withContext null
            val turn = ((shot.uprightTurn % 360) + 360) % 360
            val turned = if (turn == 0) raw else android.graphics.Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, android.graphics.Matrix().apply { postRotate(turn.toFloat()) }, true)
            val (w, h) = Pictures.size(file)
            Triple(turned.asImageBitmap(), if (turn % 180 != 0) h else w, if (turn % 180 != 0) w else h).takeIf { w > 0 && h > 0 }
        }
    }
    val byHand = book.outline(shot.file)
    val record = remember(book.pages, shot.file) { shiroikuma.sosa.work.Processor.records(book).firstOrNull { it.shot == shot.file } }
    var quad by remember(shot.file, outlining) { mutableStateOf<FloatArray?>(null) }
    var fold by remember(shot.file, outlining) { mutableStateOf<Float?>(null) }
    LaunchedEffect(file?.path) { missing = file == null || !withContext(Dispatchers.IO) { file.isFile } }
    // The outline has the whole screen for its picture, whatever the view was before; it goes back to that.
    var wasFull by remember { mutableStateOf(false) }
    fun begin() { wasFull = Full.on; Full.on = true; outlining = true }
    fun end() { outlining = false; Full.on = wasFull }
    // asked for from a page: the outline opens at once
    LaunchedEffect(shot.file) { if (ShotAsk.outline) { ShotAsk.outline = false; if (!shot.given) begin() } }
    val full = Full.on && !outlining
    var drawer by remember { mutableStateOf(false) }
    var zoomed by remember(shot.file) { mutableStateOf(false) }
    BackHandler(enabled = full && drawer) { drawer = false }
    BackHandler(enabled = outlining) { end() }
    val hint = stringResource(R.string.shot_outline_hint)
    val view: @Composable (Modifier) -> Unit = { place ->
        Box(place.background(SkUi.color(SkRole.SHOT_GROUND)), contentAlignment = Alignment.Center) {
            val shown = picture
            when {
                missing -> Text(stringResource(R.string.shot_missing), color = SkUi.color(SkRole.TEXT_UNSET))
                outlining -> upright?.let { (bitmap, w, h) ->
                    // from what is set by hand, else from what the pipeline found, else a frame a little inside the picture
                    val q0 = quad ?: (byHand?.quad ?: record?.takeIf { it.found }?.quad)?.let { v -> FloatArray(8) { v[it].toFloat() } }
                        ?: floatArrayOf(w * .08f, h * .08f, w * .92f, h * .08f, w * .92f, h * .92f, w * .08f, h * .92f)
                    val f0 = fold ?: (byHand?.fold ?: record?.takeIf { it.found }?.let { if (it.pages.size == 2) shiroikuma.sosa.process.Spread.foldShare(it.fold, it.width) else -1.0 } ?: 0.5).toFloat()
                    if (quad == null) { quad = q0; fold = f0 }
                    OutlineEditor(bitmap, w, h, q0, f0) { nq, nf -> quad = nq; fold = nf }
                }
                shown != null -> Zoomable(shown, shot.uprightTurn, shot.file, onTap = { Full.on = !Full.on }, onZoomed = { zoomed = it }) { step -> (index + step).takeIf { it in book.shots.indices }?.let(onIndex) }
            }
            if (!outlining) FullButton(Modifier.align(Alignment.TopEnd))
        }
    }
    val commands: @Composable () -> Unit = {
        val mode = stringResource(when (shot.focusMode) {
            FocusMode.CONTINUOUS -> R.string.focus_name_continuous
            FocusMode.LOCKED -> R.string.focus_name_locked
            FocusMode.MANUAL -> R.string.focus_name_manual
        })
        val blurred = book.blurred(shot, SkUi.size(SkSize.BLUR_SHARE), edgePercent = SkUi.size(SkSize.BLUR_EDGE))
        Text(
            if (shot.given) stringResource(R.string.shot_info_given, shot.width, shot.height)
            else (if (blurred) stringResource(R.string.shot_blurred_mark) + " · " else "") + stringResource(R.string.shot_info, sharpnessText(shot), mode, shot.focusWaitMs, shot.width, shot.height),
            color = SkUi.color(if (blurred) SkRole.SHOT_BLURRED else SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp,
            fontWeight = if (blurred) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        // a page that came as it is has no outline to set: its picture is the page
        if (!shot.given) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            SkPill(stringResource(if (byHand != null) R.string.shot_outline_hand else R.string.shot_outline), icon = Icons.Rounded.Polyline, iconTint = SkUi.color(SkRole.PAGE_HAND), enabled = !missing) { begin(); SkToast.show(hint) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            SkPill(stringResource(R.string.shot_previous), icon = Icons.AutoMirrored.Rounded.ArrowBack, enabled = index > 0) { onIndex(index - 1) }
            // Taking the shot again is the main action where the shot is blurred.
            SkPill(stringResource(R.string.shot_retake), main = blurred, icon = Icons.Rounded.PhotoCamera, iconTint = SkUi.color(SkRole.BOOK_CAPTURE_ICON)) { onRetake(shot.file) }
            SkPill(stringResource(R.string.shot_next), icon = Icons.AutoMirrored.Rounded.ArrowForward, enabled = index < book.shots.size - 1) { onIndex(index + 1) }
        }
    }
    val controls: @Composable () -> Unit = {
        fun set(q: DoubleArray?, f: Double) { end(); ProjectStore.outline(bookId, shot.file, q, f); shiroikuma.sosa.work.Processor.fixed(context, bookId) }
        SkPill(stringResource(R.string.sk_cancel), icon = Icons.Rounded.Close) { end() }
        if (byHand != null) SkPill(stringResource(R.string.page_cut_auto), icon = Icons.Rounded.AutoFixHigh, iconTint = SkUi.color(SkRole.ICON_SHARE)) { set(null, -1.0) }
        val one = (fold ?: 0f) < 0f
        SkPill(stringResource(if (one) R.string.shot_outline_two else R.string.shot_outline_one), icon = if (one) Icons.Rounded.VerticalSplit else Icons.Rounded.CropPortrait, iconTint = SkUi.color(SkRole.ICON_CONTACT), enabled = quad != null) { fold = if (one) 0.5f else -1f }
        SkPill(stringResource(R.string.page_cut_apply), main = true, icon = Icons.Rounded.Check, enabled = quad != null) {
            val q = quad; val f = fold
            if (q != null && f != null) set(DoubleArray(8) { q[it].toDouble() }, f.toDouble())
        }
    }
    Column(Modifier.fillMaxSize().background(SkUi.color(SkRole.GROUND))) {
        if (!Full.on) TopBar(stringResource(R.string.shot_title, book.name, index + 1, book.shots.size), onBack)
        when {
            outlining -> ToolSpace(Modifier.fillMaxWidth().weight(1f), view, controls)
            // the shot alone on the whole screen: pulled up, it lays bare what can be done to it
            full -> PullUp(drawer, { drawer = it }, Modifier.fillMaxWidth().weight(1f), enabled = !zoomed, bottom = { Column(Modifier.fillMaxWidth().background(SkUi.color(SkRole.GROUND))) { commands() } }) { view(Modifier.fillMaxSize()) }
            else -> { view(Modifier.fillMaxWidth().weight(1f)); commands() }
        }
    }
}

/** [picture] turned clockwise by [turn] degrees, fitted into the space, enlarged and moved by the fingers. */
@Composable
internal fun Zoomable(
    picture: ImageBitmap, turn: Int, key: Any, onTap: (() -> Unit)? = null, onZoomed: ((Boolean) -> Unit)? = null,
    /** Told where in the picture a tap fell, as shares of its width and height (a picture not turned only); true where it took the tap. */
    onTapAt: ((Float, Float) -> Boolean)? = null,
    /** Told where in the picture a finger was held, as shares of its width and height (a picture not turned only). */
    onLongAt: ((Float, Float) -> Unit)? = null,
    /** Laid over the picture; it is given the way from a place in the picture, in shares, to the place on the screen. */
    over: (@Composable ((Float, Float) -> Offset) -> Unit)? = null,
    /** How far the picture is moved up, in points of the screen — out of the keyboard's way, without changing its size. */
    lift: Float = 0f,
    onSwipe: (Int) -> Unit,
) {
    val liftNow by androidx.compose.runtime.rememberUpdatedState(lift)
    val tapped by androidx.compose.runtime.rememberUpdatedState(onTap); val tappedAt by androidx.compose.runtime.rememberUpdatedState(onTapAt); val heldAt by androidx.compose.runtime.rememberUpdatedState(onLongAt)
    var space by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember(key) { mutableFloatStateOf(1f) }
    var offset by remember(key) { mutableStateOf(Offset.Zero) }
    // told whenever the picture becomes enlarged or whole again: enlarged, a drag moves it, and nothing else may take the drag
    LaunchedEffect(zoom > 1.01f) { onZoomed?.invoke(zoom > 1.01f) }
    val lying = turn % 180 != 0
    val wide = (if (lying) picture.height else picture.width).toFloat()
    val high = (if (lying) picture.width else picture.height).toFloat()
    val fit = if (space.width == 0 || space.height == 0) 1f else minOf(space.width / wide, space.height / high)
    // Enlarged at most until one point of the picture covers two of the screen.
    val most = maxOf(1f, 2f / fit)
    fun held(o: Offset, z: Float): Offset {
        val x = maxOf(0f, (wide * fit * z - space.width) / 2)
        val y = maxOf(0f, (high * fit * z - space.height) / 2)
        return Offset(o.x.coerceIn(-x, x), o.y.coerceIn(-y, y))
    }
    var pull by remember(key) { mutableFloatStateOf(0f) }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
    Canvas(
        Modifier.fillMaxSize().clipToBounds().onSizeChanged { space = it }
            .pointerInput(key, most) {
                val far = 56.dp.toPx()
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var several = false
                    var pulled = 0f
                    // Which way one finger goes is settled once, when it has left its place: only a finger that goes sideways
                    // pulls the picture sideways. One that goes up or down — the pull-up of the pills — moves it not a hair to the side.
                    var way = Offset.Zero
                    var sideways: Boolean? = null
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.count { it.pressed } > 1) several = true
                        val pan = event.calculatePan()
                        if (several || zoom > 1.01f) {
                            // Enlarged, or two fingers: the picture is enlarged and moved; what lies under the fingers stays under them.
                            val centroid = event.calculateCentroid(useCurrent = false)
                            val next = (zoom * event.calculateZoom()).coerceIn(1f, most)
                            val middle = Offset(size.width / 2f, size.height / 2f)
                            val scaled = if (centroid == Offset.Unspecified) offset else (offset - (centroid - middle)) * (next / zoom) + (centroid - middle)
                            zoom = next
                            offset = held(scaled + pan, next)
                            pulled = 0f
                            pull = 0f
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else {
                            // Whole, one finger: the picture is pulled sideways towards its neighbour.
                            way += pan
                            if (event.changes.any { it.isConsumed }) sideways = false   // the drag is somebody else's
                            if (sideways == null && way.getDistance() > slop) sideways = kotlin.math.abs(way.x) > kotlin.math.abs(way.y)
                            // A finger that goes sideways is the picture's own from there on: taken, it ends the hold that the
                            // taps below wait for. Left to them, a swipe of more than the hold's time was a hold (“Add a line
                            // here”), and the page did not turn (白い熊, 2026-12-23).
                            if (sideways == true) { pulled += pan.x; event.changes.forEach { if (it.positionChanged()) it.consume() } } else pulled = 0f
                            pull = pulled
                        }
                    } while (event.changes.any { it.pressed })
                    pull = 0f
                    if (!several && zoom <= 1.01f && kotlin.math.abs(pulled) > far) onSwipe(if (pulled < 0) 1 else -1)
                }
            }
            .pointerInput(key, most, fit, onLongAt != null) {
                detectTapGestures(onLongPress = if (onLongAt == null) null else { at ->
                    val k = fit * zoom
                    if (turn == 0 && k > 0) heldAt?.invoke((at.x - size.width / 2f - offset.x) / k / picture.width + 0.5f, (at.y + liftNow - size.height / 2f - offset.y) / k / picture.height + 0.5f)
                }, onTap = { at ->
                    val k = fit * zoom
                    val u = (at.x - size.width / 2f - offset.x) / k / picture.width + 0.5f; val v = (at.y + liftNow - size.height / 2f - offset.y) / k / picture.height + 0.5f
                    if (!(turn == 0 && k > 0 && tappedAt?.invoke(u, v) == true)) tapped?.invoke()
                }, onDoubleTap = { at ->
                    val point = (1f / fit).coerceIn(1f, most)
                    val middle = Offset(size.width / 2f, size.height / 2f)
                    if (zoom > 1.01f) { zoom = 1f; offset = Offset.Zero }
                    else { offset = held((offset - (at - middle)) * (point / zoom) + (at - middle), point); zoom = point }
                })
            },
    ) {
        withTransform({
            translate(size.width / 2 + offset.x + pull, size.height / 2 + offset.y - lift)
            scale(fit * zoom, fit * zoom, Offset.Zero)
            rotate(turn.toFloat(), Offset.Zero)
            translate(-picture.width / 2f, -picture.height / 2f)
        }) {
            drawImage(picture, dstOffset = IntOffset.Zero, filterQuality = if (fit * zoom >= 1f) FilterQuality.None else FilterQuality.Medium)
        }
    }
    over?.invoke { u, v -> Offset(space.width / 2f + offset.x + pull + (u - 0.5f) * picture.width * fit * zoom, space.height / 2f + offset.y - lift + (v - 0.5f) * picture.height * fit * zoom) }
    }
}
