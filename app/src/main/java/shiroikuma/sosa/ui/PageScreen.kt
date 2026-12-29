package shiroikuma.sosa.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.CropPortrait
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Polyline
import androidx.compose.material.icons.rounded.PostAdd
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Text
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Translate
import shiroikuma.sosa.work.Texts
import androidx.compose.material.icons.rounded.Rotate90DegreesCcw
import androidx.compose.material.icons.rounded.FilterBAndW
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import shiroikuma.sosa.R
import shiroikuma.sosa.process.Fix
import shiroikuma.sosa.project.ProjectStore
import shiroikuma.sosa.sk.SkPill
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkSize
import shiroikuma.sosa.sk.SkToast
import shiroikuma.sosa.sk.SkUi
import shiroikuma.sosa.work.Processor

/**
 * Whether a space of this width has room for the grid of pages and one page side by side: the half-open and the open screen
 * (840 dp and more), not the folded one (413 dp). The width is the one a layout was given — `Configuration.screenWidthDp`
 * is not to be asked: folded, this phone goes on reporting the width of the screen it was folded from.
 */
fun roomy(width: androidx.compose.ui.unit.Dp): Boolean = width >= 600.dp

/**
 * One page as it was made from its shot, on a screen of its own — the folded screen; on a wide one the page stands
 * beside the grid of its book, and this screen gives way to it.
 */
@Composable
fun PageScreen(bookId: String, index: Int, onBack: () -> Unit, onIndex: (Int) -> Unit, onShot: (Int) -> Unit, onRetake: (String, String) -> Unit) {
    val book = ProjectStore.get(bookId)
    val pages = remember(book?.pages, book?.shots, book?.rightFirst, book?.fixes) { book?.let { Processor.pages(it) }.orEmpty() }
    if (book == null || pages.getOrNull(index) == null) { LaunchedEffect(Unit) { onBack() }; return }
    BackHandler(onBack = onBack)
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        // unfolded while a page is shown: back to the book, where the page stands beside the grid
        if (roomy(maxWidth)) { LaunchedEffect(Unit) { onBack() }; return@BoxWithConstraints }
        Column(Modifier.fillMaxSize().background(SkUi.color(SkRole.GROUND))) {
            if (!Full.on) {
                TopBar(stringResource(R.string.page_of, index + 1, pages.size), onBack)
                // The pages that want a look, always in sight (白い熊, 2026-12-26): those that read badly first, those of a
                // blurred shot second. A tap leads to the next such page behind this one, and round to the first.
                val bad = remember(pages, book.shots, book.language, Processor.read) { pages.indices.filter { Review.has(pages[it], Review.BAD, book) } }
                val soft = remember(pages, book.shots, SkUi.size(SkSize.BLUR_SHARE), SkUi.size(SkSize.BLUR_EDGE)) { pages.indices.filter { Review.has(pages[it], Review.BLURRED, book) } }
                fun next(of: List<Int>) { (of.firstOrNull { it > index } ?: of.firstOrNull())?.let(onIndex) }
                Attention(bad.size, soft.size, Modifier.padding(horizontal = 12.dp, vertical = 2.dp), onBad = { next(bad) }, onBlurred = { next(soft) })
            }
            PagePane(bookId, index, Modifier.fillMaxWidth().weight(1f), onIndex, onShot, onRetake, alone = true)
        }
    }
}

/**
 * One page, whole: swipe left for the next and right for the one before; pinch to enlarge, drag to move, tap twice for
 * point by point and back. The picture has all the room but for a foot (白い熊, 2026-12-26): the way to the pages beside it
 * — [alone] on the screen as a row of small pictures, beside the grid as two arrows —, and the few things done most: the cut, the retake, the text. Everything
 * else that can be set for the page by hand lies under “More”, in a panel that is pulled up from the foot, under
 * headings; there, too, what is known of the page. Only what is wrong with it stays in sight. “Trim” lays the frame of the
 * cut over the page's whole picture ([CutEditor]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PagePane(bookId: String, index: Int, modifier: Modifier, onIndex: (Int) -> Unit, onShot: (Int) -> Unit, onRetake: (String, String) -> Unit, alone: Boolean = false) {
    val book = ProjectStore.get(bookId)
    val pages = remember(book?.pages, book?.shots, book?.rightFirst, book?.fixes) { book?.let { Processor.pages(it) }.orEmpty() }
    val page = pages.getOrNull(index)
    if (book == null || page == null) { Box(modifier); return }
    // Where the review is narrowed, the page's view steps from one page that passes to the next.
    val passing = remember(pages, book.shots, book.language, Review.kind, Review.only, Processor.read) { Review.passing(book, pages) }
    fun beside(step: Int): Int? = if (step > 0) passing.firstOrNull { it > index } else passing.lastOrNull { it < index }
    val context = LocalContext.current
    val file = page.file
    val p = page.page
    val picture by produceState<ImageBitmap?>(null, file?.path, file?.lastModified()) {
        value = if (file == null) null else withContext(Dispatchers.IO) { Pictures.whole(file, 4096)?.asImageBitmap() }
    }
    // The cut by hand: the page's whole picture with the frame over it, until it is applied or given up.
    var editing by remember(page.key) { mutableStateOf(false) }
    val whole = remember(bookId, page.key, p?.colour, p?.done, book.pages) { Processor.whole(bookId, page) }
    // “Erase to paper”: the same picture, on which regions are dragged out.
    var erasing by remember(page.key) { mutableStateOf(false) }
    var regions by remember(page.key, erasing) { mutableStateOf(page.fix?.erase.orEmpty()) }
    // “Tones”: the same picture again, shown with the look that the scales set.
    var toning by remember(page.key) { mutableStateOf(false) }
    // The text is corrected on the page itself (白い熊, 2026-12-20): a tap on a line opens it in a box above it — beside it where
    // the line runs downwards —, a tap elsewhere keeps what the box says. What is open is held apart from the page shown,
    // so that it is kept also when the page is left.
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val tag = Texts.tag(book, page.fix)
    val placed = remember(whole?.path, whole?.lastModified(), Processor.read, page.fix, p, tag) { if (whole != null && p != null && p.done) Texts.placed(whole, p, page.fix, tag) else emptyList() }
    var line by remember { mutableStateOf(-1) }
    var lineOf by remember { mutableStateOf<java.io.File?>(null) }
    var draft by remember { mutableStateOf("") }
    var out by remember { mutableStateOf(false) }
    var was by remember { mutableStateOf("" to false) }
    fun keep() {
        val at = line; val of = lineOf; val gone = out; val text = draft.replace("\n", " ").let { if (gone && it.isBlank()) was?.first ?: it else it }
        line = -1; lineOf = null
        // a line that says nothing is told too: one added by hand and left empty is gone with it
        if (at >= 0 && of != null && ((text to gone) != was || text.isBlank())) scope.launch { withContext(Dispatchers.IO) { Texts.set(of, at, text, gone) }; Processor.texts() }
    }
    fun open(l: Texts.Placed) { keep(); line = l.index; lineOf = whole; draft = l.said.text; out = l.gone; was = l.said.text to l.gone }
    LaunchedEffect(page.key, Full.on) { keep() }
    // A tap on a line picks it (白い熊, 2026-12-21): its frame, what it says above it, and the frames of all the page's
    // lines, faint — to see what was read without the keyboard. The pencil beside what it says opens the box.
    var picked by remember(page.key) { mutableStateOf(-1) }
    LaunchedEffect(Full.on) { if (!Full.on) picked = -1 }
    // the picked line's frame while an end of it is carried, until the page's text says the same
    var moved by remember(picked) { mutableStateOf<FloatArray?>(null) }
    LaunchedEffect(placed) { moved = null }
    /** The line at this place of the page, in shares: of several, the smallest. */
    fun lineAt(u: Float, v: Float): Texts.Placed? =
        placed.filter { l -> val q = l.said.quad; val xs = listOf(q[0], q[2], q[4], q[6]); val ys = listOf(q[1], q[3], q[5], q[7]); u >= xs.min() - 0.004f && u <= xs.max() + 0.004f && v >= ys.min() - 0.003f && v <= ys.max() + 0.003f }
            .minByOrNull { l -> val q = l.said.quad; (maxOf(q[0], q[2], q[4], q[6]) - minOf(q[0], q[2], q[4], q[6])) * (maxOf(q[1], q[3], q[5], q[7]) - minOf(q[1], q[3], q[5], q[7])) }
    // A line the reader missed: a finger held on a place without a line asks whether one is to be added there.
    var asked by remember(page.key) { mutableStateOf<Pair<Float, Float>?>(null) }
    val addFailed = stringResource(R.string.page_text_add_failed)
    /** Adds a line at this place: as high as the page's lines are, as long as the lines above and below it — a column, where the page's lines run downwards — and opens it. */
    fun addAt(u: Float, v: Float) {
        val of = whole ?: return; val record = p ?: return; val fix = page.fix
        fun xs(l: Texts.Placed) = (0 until 4).map { l.said.quad[2 * it] }
        fun ys(l: Texts.Placed) = (0 until 4).map { l.said.quad[2 * it + 1] }
        val downwards = placed.count { it.said.upright } * 2 > placed.size
        val like = placed.filter { it.said.upright == downwards && !it.gone }
        val quad = if (!downwards) {
            val high = like.map { ys(it).max() - ys(it).min() }.sorted().let { if (it.isEmpty()) 0.02f else it[it.size / 2] }.coerceIn(0.004f, 0.5f)
            val over = like.filter { u >= xs(it).min() && u <= xs(it).max() }
            val beside = listOfNotNull(over.filter { ys(it).max() <= v }.maxByOrNull { ys(it).max() }, over.filter { ys(it).min() >= v }.minByOrNull { ys(it).min() })
            val x0 = beside.minOfOrNull { xs(it).min() } ?: (u - 0.2f).coerceAtLeast(0.02f); val x1 = beside.maxOfOrNull { xs(it).max() } ?: (u + 0.2f).coerceAtMost(0.98f)
            val y0 = (v - high / 2).coerceIn(0f, 1f - high)
            floatArrayOf(x0, y0, x1, y0, x1, y0 + high, x0, y0 + high)
        } else {
            val wide = like.map { xs(it).max() - xs(it).min() }.sorted().let { if (it.isEmpty()) 0.03f else it[it.size / 2] }.coerceIn(0.004f, 0.5f)
            val over = like.filter { v >= ys(it).min() && v <= ys(it).max() }
            val beside = listOfNotNull(over.filter { xs(it).max() <= u }.maxByOrNull { xs(it).max() }, over.filter { xs(it).min() >= u }.minByOrNull { xs(it).min() })
            val y0 = beside.minOfOrNull { ys(it).min() } ?: (v - 0.2f).coerceAtLeast(0.02f); val y1 = beside.maxOfOrNull { ys(it).max() } ?: (v + 0.2f).coerceAtMost(0.98f)
            val x0 = (u - wide / 2).coerceIn(0f, 1f - wide)
            floatArrayOf(x0, y0, x0 + wide, y0, x0 + wide, y1, x0, y1)
        }
        keep()
        scope.launch {
            val i = withContext(Dispatchers.IO) { Texts.add(of, record, fix, quad, downwards) }
            if (i >= 0) { Processor.texts(); picked = i; line = i; lineOf = of; draft = ""; out = false; was = "" to false } else SkToast.show(addFailed)
        }
    }
    var forgetting by remember { mutableStateOf(false) }
    // “Review the text”: the page over what was read of it. It stays open from page to page.
    var reviewing by remember { mutableStateOf(false) }
    // How far the page is moved up while a line is open and the keyboard is out: the page keeps its size (白い熊, 2026-12-20).
    var lift by remember { mutableStateOf(0f) }
    var viewHigh by remember { mutableStateOf(0) }
    val keyboard = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current)
    val boxRoom = with(androidx.compose.ui.platform.LocalDensity.current) { 140.dp.toPx() }
    if (line < 0 && lift != 0f) lift = 0f
    var look by remember(page.key, toning) { mutableStateOf(page.fix ?: Fix(page.shot.shot, page.shot.time, p?.side ?: "")) }
    // the fine turn of the cut by hand, in tenths of a degree, and whether a finger is on its scale
    var tilt by remember(page.key, editing) { mutableStateOf(page.fix?.tilt ?: 0) }
    var tilting by remember { mutableStateOf(false) }
    val canvas by produceState<Triple<ImageBitmap, Int, Int>?>(null, editing || erasing || toning, whole?.path, whole?.lastModified()) {
        value = if (!(editing || erasing || toning) || whole == null) null else withContext(Dispatchers.IO) {
            val (w, h) = Pictures.size(whole)
            Pictures.whole(whole, 4096)?.takeIf { w > 0 && h > 0 }?.let { Triple(it.asImageBitmap(), w, h) }
        }
    }
    var frame by remember(page.key, editing) { mutableStateOf<IntArray?>(null) }
    // A tool — the cut, the erasing — has the whole screen for its picture, whatever the view was before; it goes back to that.
    val tool = editing || erasing || toning || reviewing
    var wasFull by remember { mutableStateOf(false) }
    // “More”: the panel under the foot, pulled up or opened by its pill
    var drawer by remember { mutableStateOf(false) }
    val panelScroll = androidx.compose.foundation.rememberScrollState()
    fun begin(which: Int) { picked = -1; drawer = false; wasFull = Full.on; Full.on = true; when (which) { 1 -> erasing = true; 2 -> toning = true; 3 -> reviewing = true; else -> editing = true } }
    fun end() { keep(); editing = false; erasing = false; toning = false; reviewing = false; Full.on = wasFull }
    // What the page is now: a text page, or a colour page kept in colour or in grey.
    val grey = p?.colour == true && (page.fix?.kind == Fix.GREY || (page.fix?.kind.isNullOrEmpty() && p.grey))
    // The look as the scales stand, on the page's whole picture: made behind the screen, a moment after the last move.
    val shownLook by produceState<ImageBitmap?>(null, toning, canvas, look) {
        val all = canvas
        if (!toning || all == null || p == null) { value = null; return@produceState }
        kotlinx.coroutines.delay(50)
        val by = look.copy(kind = if (grey) Fix.GREY else "")
        value = withContext(Dispatchers.Default) { Processor.preview(all.first.asAndroidBitmap(), !p.colour, by, all.first.width.toDouble() / all.second.coerceAtLeast(1))?.asImageBitmap() } ?: value
    }
    BackHandler(enabled = tool) { end() }
    // The picture alone, on the whole screen: pulled up, it lays bare what can be done to the page.
    val full = Full.on && !tool
    var zoomed by remember(page.key) { mutableStateOf(false) }
    BackHandler(enabled = full) { if (drawer) drawer = false else Full.on = false }
    BackHandler(enabled = drawer && !tool) { drawer = false }
    BackHandler(enabled = picked >= 0 && line < 0) { picked = -1 }
    // “Undo” (白い熊, 2026-12-21): the last thing done by hand to the page's text is taken back — a line corrected, taken
    // out, added or fitted. With the box open it first gives up what the box says.
    val steps = remember(whole?.path, whole?.lastModified(), Processor.read) { whole?.let { Texts.steps(it) } ?: 0 }
    fun undo() {
        val of = whole ?: return
        // a line just added and still empty is in the text already: giving it up takes it back too
        val fresh = line >= 0 && was == ("" to false)
        if (line >= 0) { line = -1; lineOf = null; if (!fresh) return }
        picked = -1
        scope.launch { withContext(Dispatchers.IO) { Texts.back(of) }; Processor.texts() }
    }
    // “Text is right” (白い熊, 2026-12-24): the readings looked at and found right lose the mark of a doubted line
    fun sure(readings: List<String>) {
        val of = whole ?: return
        if (readings.isEmpty()) return
        keep()
        scope.launch { withContext(Dispatchers.IO) { Texts.confirm(of, readings) }; Processor.texts() }
    }
    BackHandler(enabled = line >= 0) { keep() }
    if (forgetting && whole != null) shiroikuma.sosa.sk.SkDialog(
        onDismiss = { forgetting = false }, title = stringResource(R.string.text_read_again_title), icon = Icons.Rounded.RestartAlt, warns = true,
        buttons = {
            SkPill(stringResource(R.string.sk_cancel)) { forgetting = false }
            SkPill(stringResource(R.string.text_read_again), main = true, destructive = true) {
                forgetting = false; line = -1; lineOf = null
                scope.launch { withContext(Dispatchers.IO) { Texts.forget(whole) }; Processor.texts(); Processor.opened(context, bookId) }
            }
        },
    ) { Text(stringResource(R.string.text_read_again_ask)) }
    fun set(change: (Fix) -> Fix) {
        val side = p?.side ?: return
        ProjectStore.fix(bookId, page.shot.shot, side, change)
        Processor.fixed(context, bookId)
    }
    val wait = stringResource(R.string.page_cut_wait)
    // the language of this page's text, and what was read of it
    var asking by remember { mutableStateOf(false) }
    val said = remember(page.key, Processor.read, page.fix, book?.language) { Processor.whole(bookId, page)?.let { Texts.kept(it)?.takeIf { _ -> Texts.current(it, page.fix?.turn ?: 0, Texts.tag(book ?: return@let null, page.fix)) } } }
    if (asking) LanguageDialog(stringResource(R.string.language_title_page), page.fix?.language ?: "", R.string.language_book, stringResource(R.string.language_note_page), { asking = false }) { code ->
        asking = false; set { it.copy(language = code) }
    }
    val cutHint = stringResource(R.string.page_cut_hint); val eraseHint = stringResource(R.string.page_erase_hint); val tonesHint = stringResource(R.string.page_tones_hint)
    val view: @Composable (Modifier) -> Unit = { place ->
        // while a line is open the picture keeps clear of the keyboard, so that the line and its box stay in sight
        Box(place.background(SkUi.color(SkRole.SHOT_GROUND)).onSizeChanged { viewHigh = it.height }, contentAlignment = Alignment.Center) {
            val shown = picture; val all = canvas
            when {
                editing && all != null && p != null -> {
                    val (bitmap, w, h) = all
                    val start = (page.fix?.cut ?: p.cut ?: intArrayOf(0, 0, w, h)).let { c ->
                        // a colour page has nothing outside its picture; a text page's cut may reach past it, into paper
                        if (p.colour) intArrayOf(c[0].coerceIn(0, w - 1), c[1].coerceIn(0, h - 1), c[2].coerceIn(1, w), c[3].coerceIn(1, h)) else c
                    }
                    val bounds = intArrayOf(minOf(0, start[0]), minOf(0, start[1]), maxOf(w, start[2]), maxOf(h, start[3]))
                    CutEditor(bitmap, w, h, frame ?: start, bounds, tilt = tilt / 10f, lines = tilting) { frame = it }
                }
                erasing && all != null -> { val (bitmap, w, h) = all; EraseEditor(bitmap, w, h, regions) { regions = regions + it } }
                toning && all != null -> Zoomable(shownLook ?: all.first, 0, "tones" + page.key) { }
                tool -> Unit
                file == null -> Text(p?.error?.takeIf { it.isNotEmpty() } ?: page.shot.error.takeIf { it.isNotEmpty() } ?: stringResource(R.string.page_missing),
                    color = SkUi.color(SkRole.TEXT_UNSET), modifier = Modifier.padding(24.dp))
                shown != null -> Zoomable(
                    shown, 0, file.path, onTap = { if (line >= 0) keep() else Full.on = !Full.on }, onZoomed = { zoomed = it }, lift = lift,
                    // A line is opened only on the whole screen (白い熊, 2026-12-20): beside the grid a tap, wherever it falls, gives the page the whole screen.
                    onTapAt = if (!Full.on) null else { u, v ->
                        val hit = lineAt(u, v)
                        when {
                            hit != null -> { if (hit.index != line) { keep(); picked = hit.index }; true }
                            // beside the lines: what is picked is let go
                            picked >= 0 || line >= 0 -> { keep(); picked = -1; true }
                            else -> false
                        }
                    },
                    onLongAt = if (!Full.on || whole == null || said == null || tag == Texts.NONE) null else { u, v -> if (u in 0f..1f && v in 0f..1f && lineAt(u, v) == null) { keep(); asked = u to v } },
                    over = { at ->
                        LineMarks(placed, at)
                        val inBox = placed.firstOrNull { it.index == line && lineOf == whole }
                        // as an end of it is carried, the line stands where the finger has it
                        val chosen = placed.firstOrNull { it.index == picked }?.let { read -> moved?.let { q -> Texts.Placed(read.index, shiroikuma.sosa.export.Export.Said(q, read.said.upright, read.said.text), read.read, read.sure, read.gone, true) } ?: read }
                        if (Full.on && (chosen != null || inBox != null)) LineFrames(placed, at, chosen ?: inBox)
                        if (Full.on && chosen != null && inBox == null) {
                            if (p != null && whole != null) LineHandles(chosen.said.quad, chosen.said.upright, at, { moved = it }) {
                                val q = moved; val fix = page.fix; val index = chosen.index
                                if (q != null) scope.launch { withContext(Dispatchers.IO) { Texts.move(whole, p, fix, index, q) }; Processor.texts() }
                            }
                            LineLabel(chosen, at, onSure = if (chosen.doubted) { { sure(listOf(chosen.read)) } } else null) { open(chosen) }
                        }
                        inBox?.let { l ->
                            if (Full.on) {
                                // out of the keyboard's way: the line, and its box where that stands beside it
                                val q = l.said.quad; val floor = (viewHigh - keyboard).toFloat()
                                val top = (0 until 4).minOf { at(q[2 * it], q[2 * it + 1]).y } + lift; val bottom = (0 until 4).maxOf { at(q[2 * it], q[2 * it + 1]).y } + lift
                                val want = if (keyboard <= 0) 0f else maxOf(0f, (if (l.said.upright) top + boxRoom else bottom + 12f) - floor)
                                if (want != lift) androidx.compose.runtime.SideEffect { lift = want }
                                LineBox(l, at, draft, out, { draft = it }, { out = it }, floor = floor) { keep() }
                            }
                        }
                        asked?.let { (u, v) ->
                            val here = at(u, v)
                            Box(Modifier.offset { androidx.compose.ui.unit.IntOffset(here.x.toInt(), here.y.toInt()) }) {
                                shiroikuma.sosa.sk.SkMenu(true, { asked = null }) {
                                    shiroikuma.sosa.sk.SkMenuItem(stringResource(R.string.page_text_add), { asked = null; addAt(u, v) }, icon = Icons.Rounded.PostAdd, tint = SkRole.PAGE_HAND)
                                }
                            }
                        }
                    },
                ) { step -> keep(); beside(step)?.let(onIndex) }
            }
            if (!tool) FullButton(Modifier.align(Alignment.TopEnd))
            // “Undo” in words, at the lower right (白い熊, 2026-12-21: not an arrow at the top), on the ground's colour so that it reads over the paper
            if (full && (steps > 0 || line >= 0)) Box(Modifier.align(Alignment.BottomEnd).padding(12.dp).background(SkUi.color(SkRole.GROUND), androidx.compose.foundation.shape.RoundedCornerShape(50))) {
                SkPill(stringResource(R.string.text_undo), icon = Icons.AutoMirrored.Rounded.Undo) { undo() }
            }
            // on the whole screen the page still says which one it is
            if (full) Text(
                stringResource(R.string.page_pane_title, index + 1, pages.size) + " · " + pageName(page), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp).background(SkUi.color(SkRole.SHOT_GROUND)).padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
    // what the page is, and what can be done to it
    val baseSet = stringResource(R.string.page_base_set); val baseAuto = stringResource(R.string.page_base_auto_set)
    // What is wrong with the page stays in sight, in the warning's colour.
    val warn = buildList {
        if (file == null) add(pageHow(page))
        if (Review.has(page, Review.BLURRED, book)) add(stringResource(R.string.shot_blurred_mark))
        if (said != null && said.error.isEmpty() && said.bad) add(stringResource(R.string.page_bad_mark))
        if (page.out) add(stringResource(R.string.page_mark_out))
        // the page stays in view when it leaves what the review is narrowed to — a retake that reads well now —, and says so
        if (index !in passing) add(stringResource(R.string.page_not_passing))
        if (Processor.running == bookId && Processor.step != Processor.READING) add(stringResource(R.string.page_working))
    }.joinToString(" · ")
    // Everything else that is known of it: under “About this page” in the panel.
    val about = buildString {
        val shown = picture
        append(stringResource(R.string.page_pane_title, index + 1, pages.size)).append(" · ").append(stringResource(R.string.page_info, pageName(page), pageHow(page), shown?.width ?: 0, shown?.height ?: 0))
        if (page.fix?.shaped == true && p?.how != shiroikuma.sosa.process.Cut.HAND) append(" · ").append(stringResource(R.string.page_mark_hand))
        if (page.shot.given) append(" · ").append(stringResource(R.string.page_mark_given))
        // what was read of the page: its language and its lines
        if (tag == Texts.NONE) append(" · ").append(stringResource(R.string.language_none))
        else if (said != null && said.error.isEmpty()) append(" · ").append(if (said.lines == 0) stringResource(R.string.page_text_none) else stringResource(R.string.page_text, languageName(said.language), said.lines) + (if (said.hand > 0) " · " + stringResource(R.string.page_text_corrected, said.hand) else ""))
    }
    // The pills of the page and of its shot, by name: the foot shows three of them, the panel the others under its headings.
    val tools = LinkedHashMap<String, @Composable () -> Unit>()
    fun pill(key: String, content: @Composable () -> Unit) { tools[key] = content }
    if (p != null && p.done && p.error.isEmpty()) {
        pill("page_cut") { SkPill(stringResource(R.string.page_cut), icon = Icons.Rounded.Crop, iconTint = SkUi.color(SkRole.PAGE_HAND)) {
            // a colour page made before its whole picture was kept is made again first
            if (whole != null) { begin(0); SkToast.show(cutHint) } else { Processor.fixed(context, bookId); SkToast.show(wait) }
        } }
        // the size of this page for every text page of the book, and back to the size the pages say themselves (白い熊, 2026-12-24)
        val cut = p.cut; val area = p.page
        if (!p.colour && !page.shot.given && cut != null && area != null && area[3] > area[1]) pill("page_base") { SkPill(stringResource(R.string.page_base), icon = Icons.Rounded.AspectRatio, iconTint = SkUi.color(SkRole.PAGE_HAND)) {
            val high = (area[3] - area[1]).toDouble()
            keep(); ProjectStore.base(bookId, (cut[2] - cut[0]) / high, (cut[3] - cut[1]) / high); Processor.fixed(context, bookId); SkToast.show(baseSet)
        } }
        if (book.base != null) pill("page_base_auto") { SkPill(stringResource(R.string.page_base_auto), icon = Icons.Rounded.AutoFixHigh, iconTint = SkUi.color(SkRole.ICON_SHARE)) {
            keep(); ProjectStore.base(bookId, 0.0, 0.0); Processor.fixed(context, bookId); SkToast.show(baseAuto)
        } }
        pill("page_erase") { SkPill(stringResource(R.string.page_erase), icon = Icons.Rounded.Healing, iconTint = SkUi.color(SkRole.PAGE_HAND)) {
            if (whole != null) { begin(1); SkToast.show(eraseHint) } else { Processor.fixed(context, bookId); SkToast.show(wait) }
        } }
        pill("page_tones") { SkPill(stringResource(R.string.page_tones), icon = Icons.Rounded.Tune, iconTint = SkUi.color(SkRole.PAGE_HAND)) {
            if (whole != null) { begin(2); SkToast.show(tonesHint) } else { Processor.fixed(context, bookId); SkToast.show(wait) }
        } }
        // the two quarter turns, one pill of two halves
        pill("page_turns") { Segments(listOf(
            Segment(stringResource(R.string.page_turn_left), Icons.Rounded.Rotate90DegreesCcw, SkRole.PAGE_HAND), Segment(stringResource(R.string.page_turn), Icons.Rounded.Rotate90DegreesCw, SkRole.PAGE_HAND),
        )) { way -> set { it.copy(turn = (it.turn + (if (way == 0) 3 else 1)) % 4) } } }
        // What the page is, as a choice of the three kinds; between colour and grey its picture stays, and with it the cut.
        val kind = if (!p.colour) 0 else if (grey) 1 else 2
        pill("page_kind") { Segments(listOf(Segment(stringResource(R.string.kind_text)), Segment(stringResource(R.string.kind_grey)), Segment(stringResource(R.string.kind_colour))), chosen = kind) { to ->
            if (to != kind) set {
                val as_ = when (to) { 0 -> Fix.TEXT; 1 -> Fix.GREY; else -> Fix.COLOUR }
                if (p.colour && to != 0) it.copy(kind = as_) else it.copy(kind = as_, cut = null, whole = false, tilt = 0)
            }
        } }
        if (placed.isNotEmpty()) pill("page_text_review") { SkPill(stringResource(R.string.page_text_review), opens = true, icon = Icons.Rounded.TextFields, iconTint = SkUi.color(SkRole.PAGE_HAND)) { begin(3) } }
        if (placed.any { it.doubted }) pill("page_text_sure") { SkPill(stringResource(R.string.page_text_sure), icon = Icons.Rounded.DoneAll, iconTint = SkUi.color(SkRole.PAGE_HAND)) { sure(placed.filter { it.doubted }.map { it.read }) } }
        // a text set by hand, or come with a PDF, can be thrown away for the page to be read anew
        if (whole != null && remember(whole.path, Processor.read) { Texts.given(whole).isFile || Texts.sure(whole).isFile }) pill("page_text_again") { SkPill(stringResource(R.string.page_text_again), icon = Icons.Rounded.RestartAlt, iconTint = SkUi.color(SkRole.PAGE_HAND)) { forgetting = true } }
        pill("page_language") { SkPill(stringResource(R.string.page_language), opens = true, icon = Icons.Rounded.Translate, iconTint = SkUi.color(SkRole.ICON_MESSAGE)) { asking = true } }
        // Where the page lies in the open book (白い熊, 2026-12-27): what a reader pairs the pages by. A page of a photographed
        // spread says it itself; one taken by itself, or out of a PDF, stands alone until it is told otherwise.
        val faces = listOf("L", "R", "S")
        pill("page_face") { Segments(listOf(Segment(stringResource(R.string.page_face_left)), Segment(stringResource(R.string.page_face_right)), Segment(stringResource(R.string.page_face_alone))), chosen = faces.indexOf(page.face)) { to ->
            if (faces[to] != page.face) ProjectStore.fix(bookId, page.shot.shot, p.side) { it.copy(face = if (faces[to] == page.found) "" else faces[to]) }
        } }
        if (page.out) pill("page_out") { SkPill(stringResource(R.string.page_take_in), icon = Icons.Rounded.Visibility, iconTint = SkUi.color(SkRole.PAGE_OUT)) { set { it.copy(out = false) } } }
        else pill("page_out") { SkPill(stringResource(R.string.page_leave_out), icon = Icons.Rounded.VisibilityOff, iconTint = SkUi.color(SkRole.PAGE_OUT)) { set { it.copy(out = true) } } }
        if (page.fix?.shaped == true) pill("page_auto") { SkPill(stringResource(R.string.page_auto), icon = Icons.Rounded.RestartAlt, iconTint = SkUi.color(SkRole.ICON_CONTACT)) { set { it.copy(cut = null, whole = false, kind = "", erase = emptyList(), turn = 0, tilt = 0, dark = 0, bright = 0, contrast = 0, sat = 0, paper = 0) } } }
    }
    // Taking the page again (白い熊, 2026-12-23): a page of a spread by itself — the new shot gives this page, the old one keeps
    // the other — or both pages with the one shot. A page that is a shot by itself has the one way.
    run {
        val from = book.shots.getOrNull(page.shotNumber - 1)
        val side = p?.side ?: ""
        val spread = from != null && from.only.isEmpty() && (side == "L" || side == "R") && page.shot.pages.size == 2
        if (from != null) pill("shot_retake") { SkPill(stringResource(R.string.shot_retake), icon = Icons.Rounded.PhotoCamera, iconTint = SkUi.color(SkRole.BOOK_CAPTURE_ICON)) { keep(); onRetake(from.file, if (spread) side else "") } }
        // A page that stands askew — a flap, a page shot from the side — is set right by its four corners, which is the
        // outline of its shot (白い熊, 2026-12-23: "not in a perfect rectangle"): straight to that tool.
        if (from != null && !from.given) pill("shot_outline") { SkPill(stringResource(R.string.page_outline), opens = true, icon = Icons.Rounded.Polyline, iconTint = SkUi.color(SkRole.PAGE_HAND)) { keep(); ShotAsk.outline = true; onShot(page.shotNumber - 1) } }
        // Two pages that are one picture (白い熊, 2026-12-23): the shot's outline as it was found, without its fold — and back.
        val hand = from?.let { book.outline(it.file) }
        if (from != null && spread && page.shot.quad.size == 8) pill("shot_outline_one") { SkPill(stringResource(R.string.page_outline_one), icon = Icons.Rounded.CropPortrait, iconTint = SkUi.color(SkRole.ICON_CONTACT)) {
            keep(); ProjectStore.outline(bookId, from.file, hand?.quad ?: page.shot.quad, -1.0); Processor.fixed(context, bookId)
        } }
        if (from != null && from.only.isEmpty() && !from.given && side == "S" && hand != null && hand.fold < 0) pill("shot_outline_two") { SkPill(stringResource(R.string.page_outline_two), icon = Icons.Rounded.VerticalSplit, iconTint = SkUi.color(SkRole.ICON_CONTACT)) {
            keep(); ProjectStore.outline(bookId, from.file, hand.quad, 0.5); Processor.fixed(context, bookId)
        } }
        if (from != null && spread) pill("page_retake_both") { SkPill(stringResource(R.string.page_retake_both), icon = Icons.Rounded.PhotoCamera, iconTint = SkUi.color(SkRole.BOOK_CAPTURE_ICON)) { keep(); onRetake(from.file, "") } }
        if (from != null) pill("page_shot") { SkPill(stringResource(R.string.page_the_shot), opens = true, icon = Icons.Rounded.Image, iconTint = SkUi.color(SkRole.BOOK_CAPTURE_ICON)) { keep(); onShot(page.shotNumber - 1) } }
    }
    // The foot under the picture: what is wrong with the page, the way to the pages beside it, and the few things done most.
    val foot: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().background(SkUi.color(SkRole.GROUND))) {
            if (warn.isNotEmpty()) Text(warn, color = SkUi.color(SkRole.SHOT_BLURRED), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 3.dp))
            // Alone on the screen, the other pages as a row of small pictures, and nothing else (白い熊, 2026-12-26): a tap or a
            // swipe over the page leads on, the arrow at the head back to all of them. Beside the grid, which shows the pages, two arrows.
            if (alone) PageStrip(book, pages, passing, index, onIndex)
            else Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SignButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.shot_previous), enabled = beside(-1) != null) { beside(-1)?.let(onIndex) }
                Text(stringResource(R.string.page_pane_title, index + 1, pages.size), color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, fontWeight = FontWeight.Bold)
                SignButton(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.shot_next), enabled = beside(1) != null) { beside(1)?.let(onIndex) }
            }
            FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FOOT_PILLS.forEach { tools[it]?.invoke() }
                SkPill(stringResource(R.string.page_more), icon = if (drawer) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess) { drawer = !drawer }
            }
        }
    }
    // The panel under the foot: every other pill under its heading, and what is known of the page. No higher than [most]: it scrolls in itself.
    val panel: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { most ->
        @Composable fun heading(title: Int) = Text(
            stringResource(title), color = SkUi.color(SkRole.TEXT_HEADING), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
        )
        Column(Modifier.fillMaxWidth().heightIn(max = most).background(SkUi.color(SkRole.GROUND)).verticalScroll(panelScroll).padding(bottom = 10.dp)) {
            shiroikuma.sosa.sk.SkDivider()
            PANEL.forEach { (title, keys) ->
                val there = keys.mapNotNull { tools[it] }
                if (there.isNotEmpty()) {
                    heading(title)
                    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { there.forEach { it() } }
                }
            }
            heading(R.string.group_about)
            Text(about, color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, modifier = Modifier.padding(horizontal = 16.dp))
        }
    }
    // a tool's own buttons, and nothing else
    val controls: @Composable () -> Unit = {
        SkPill(stringResource(R.string.sk_cancel), icon = Icons.Rounded.Close) { end() }
        if (editing) {
            SkPill(stringResource(R.string.page_cut_auto), icon = Icons.Rounded.AutoFixHigh, iconTint = SkUi.color(SkRole.ICON_SHARE)) { end(); set { it.copy(cut = null, whole = false, tilt = 0) } }
            SkPill(stringResource(R.string.page_how_whole), icon = Icons.Rounded.CropFree, iconTint = SkUi.color(SkRole.ICON_CONTACT)) { val by = tilt; end(); set { it.copy(cut = null, whole = true, tilt = by) } }
            SkPill(stringResource(R.string.page_cut_apply), main = true, icon = Icons.Rounded.Check, enabled = canvas != null) {
                // the frame as it stands — untouched, the cut the page has — goes with the fine turn
                val by = tilt; val to = frame ?: page.fix?.cut ?: p?.cut
                end()
                if (to != null) set { it.copy(cut = to, whole = false, tilt = by) }
            }
        } else if (toning) {
            SkPill(stringResource(R.string.tone_reset), icon = Icons.Rounded.RestartAlt, iconTint = SkUi.color(SkRole.ICON_CONTACT), enabled = look.toned) { look = look.copy(dark = 0, bright = 0, contrast = 0, sat = 0, paper = 0) }
            SkPill(stringResource(R.string.page_cut_apply), main = true, icon = Icons.Rounded.Check, enabled = canvas != null) {
                val to = look
                end()
                set { it.copy(dark = to.dark, bright = to.bright, contrast = to.contrast, sat = to.sat, paper = to.paper) }
            }
        } else {
            SkPill(stringResource(R.string.page_erase_back), icon = Icons.AutoMirrored.Rounded.Undo, iconTint = SkUi.color(SkRole.ICON_CONTACT), enabled = regions.isNotEmpty()) { regions = regions.dropLast(1) }
            SkPill(stringResource(R.string.page_cut_apply), main = true, icon = Icons.Rounded.Check, enabled = canvas != null) {
                val to = regions
                end()
                set { it.copy(erase = to) }
            }
        }
    }
    when {
        // A tool: the picture as large as the screen lets it be, its buttons below it — or beside it, where the space is wider than high.
        // The cut has the scale of its fine turn under the picture, the tones their scales.
        editing -> ToolSpace(modifier, view, controls) { TiltScale(tilt, Fix.TILT_MOST, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), onHeld = { tilting = it }) { tilt = it } }
        reviewing -> {
            val shown = picture
            if (shown == null) Box(modifier.background(SkUi.color(SkRole.GROUND)))
            else Box(modifier) {
            TextReview(shown, placed.takeIf { lineOf == null || lineOf == whole } ?: emptyList(), Modifier.fillMaxSize(), if (lineOf == whole) line else -1, draft, out, { open(it) }, { keep() }, { draft = it }, { out = it }) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SkPill(stringResource(R.string.shot_previous), icon = Icons.AutoMirrored.Rounded.ArrowBack, enabled = beside(-1) != null) { keep(); beside(-1)?.let(onIndex) }
                    SkPill(stringResource(R.string.page_pane_title, index + 1, pages.size), main = true, icon = Icons.Rounded.Check) { end() }
                    SkPill(stringResource(R.string.shot_next), icon = Icons.AutoMirrored.Rounded.ArrowForward, enabled = beside(1) != null) { keep(); beside(1)?.let(onIndex) }
                }
            }
                // “Text is right” over the lower left corner, while a line of the page still carries the mark of a doubted reading
                if (line < 0 && placed.any { it.doubted }) Box(Modifier.align(Alignment.BottomStart).navigationBarsPadding().imePadding().padding(start = 12.dp, bottom = 60.dp).background(SkUi.color(SkRole.GROUND), androidx.compose.foundation.shape.RoundedCornerShape(50))) {
                    SkPill(stringResource(R.string.page_text_sure), icon = Icons.Rounded.DoneAll) { sure(placed.filter { it.doubted }.map { it.read }) }
                }
                // over the lower right corner of the text, above the row of the pages and clear of the keyboard
                if (steps > 0 || line >= 0) Box(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().imePadding().padding(end = 12.dp, bottom = 60.dp).background(SkUi.color(SkRole.GROUND), androidx.compose.foundation.shape.RoundedCornerShape(50))) {
                    SkPill(stringResource(R.string.text_undo), icon = Icons.AutoMirrored.Rounded.Undo) { undo() }
                }
            }
        }
        toning -> ToolSpace(modifier, view, controls) { ToneScales(look, text = p?.colour != true, grey = grey) { look = it } }
        tool -> ToolSpace(modifier, view, controls)
        // The picture over its foot, and the panel under both: pulled up — or opened by “More” — it is laid bare. On the whole
        // screen the picture is alone, and the foot comes up with the panel. While a line is picked or open the fingers are
        // the line's: nothing is pulled up.
        else -> androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
            val most = maxHeight * 0.6f
            PullUp(
                drawer, { drawer = it }, Modifier.fillMaxSize(), enabled = !zoomed && line < 0 && picked < 0, bar = full, scroll = panelScroll,
                bottom = { Column(Modifier.fillMaxWidth().background(SkUi.color(SkRole.GROUND))) { if (full) foot(); panel(most) } },
            ) {
                if (full) view(Modifier.fillMaxSize())
                else Column(Modifier.fillMaxSize().background(SkUi.color(SkRole.GROUND))) { view(Modifier.fillMaxWidth().weight(1f)); foot() }
            }
        }
    }
}

/** A tool's picture ([view]) with its buttons ([controls]): below it, or beside it where the space is wider than it is high. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolSpace(modifier: Modifier, view: @Composable (Modifier) -> Unit, controls: @Composable () -> Unit, scales: (@Composable () -> Unit)? = null) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.background(SkUi.color(SkRole.GROUND))) {
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize()) {
            view(Modifier.weight(1f).fillMaxHeight())
            Column((if (scales != null) Modifier.width(300.dp) else Modifier).fillMaxHeight().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.End) { scales?.invoke(); controls() }
        } else Column(Modifier.fillMaxSize()) {
            view(Modifier.fillMaxWidth().weight(1f))
            scales?.invoke()
            FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalArrangement = Arrangement.spacedBy(6.dp)) { controls() }
        }
    }
}

/** One scale of a look: its name, the scale, and its number — a tap on the number sets it back to none. */
@Composable
private fun ToneScale(name: String, value: Int, least: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, modifier = Modifier.width(104.dp), maxLines = 2)
        androidx.compose.material3.Slider(value = value.toFloat(), onValueChange = { onChange(Math.round(it).coerceIn(least, 100)) }, valueRange = least.toFloat()..100f, modifier = Modifier.weight(1f).height(34.dp))
        Text(
            (if (value > 0 && least < 0) "+" else if (value < 0) "−" else "") + kotlin.math.abs(value), color = SkUi.color(if (value == 0) SkRole.TEXT_NOTE else SkRole.PAGE_HAND),
            fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.width(46.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).clickable { onChange(0) }.padding(vertical = 6.dp, horizontal = 4.dp),
        )
    }
}

/**
 * The scales of a page's look ([Fix]): for a [text] page the weight of its print; for a colour page its brightness, its
 * contrast, the strength of its colours — not for a [grey] one — and how far its paper is lifted towards white. With [all],
 * every scale: what is set then goes to many pages of either kind.
 */
@Composable
fun ToneScales(look: Fix, text: Boolean, grey: Boolean, all: Boolean = false, onChange: (Fix) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        if (text || all) ToneScale(stringResource(R.string.tone_dark), look.dark, -100) { onChange(look.copy(dark = it)) }
        if (!text || all) {
            ToneScale(stringResource(R.string.tone_bright), look.bright, -100) { onChange(look.copy(bright = it)) }
            ToneScale(stringResource(R.string.tone_contrast), look.contrast, -100) { onChange(look.copy(contrast = it)) }
            if (!grey || all) ToneScale(stringResource(R.string.tone_sat), look.sat, -100) { onChange(look.copy(sat = it)) }
            ToneScale(stringResource(R.string.tone_paper), look.paper, 0) { onChange(look.copy(paper = it)) }
        }
    }
}

/** The pills of a page that stand in the foot under its picture, always in sight. */
/**
 * The pages of a book as a row of small pictures that is pushed sideways (白い熊, 2026-12-26), under the page shown: those
 * that pass the review, and the page shown among them wherever it stands. The page shown wears the frame of its place and
 * is brought to the middle; a page that wants a look — not made, blurred, read badly — wears the warning's. A tap goes there.
 */
@Composable
private fun PageStrip(book: shiroikuma.sosa.project.Project, pages: List<shiroikuma.sosa.work.BookPage>, passing: List<Int>, index: Int, onIndex: (Int) -> Unit) {
    val among = remember(passing, index) { if (index in passing) passing else (passing + index).sorted() }
    val at = among.indexOf(index)
    val high = 76.dp; val wide = high * 0.72f; val edge = 12.dp
    val state = androidx.compose.foundation.lazy.rememberLazyListState()
    val note = SkUi.size(SkSize.NOTE_SIZE).sp * 0.85f
    // which pages face each other: a bar at the spine, as in the grid
    val joined = remember(pages, book.rightFirst) { shiroikuma.sosa.project.Facing.joined(pages.map { if (it.page == null || it.out) "" else it.face }, book.rightFirst) }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        val aside = with(androidx.compose.ui.platform.LocalDensity.current) { ((maxWidth - wide) / 2 - edge).roundToPx() }
        var placed by remember { mutableStateOf(false) }
        LaunchedEffect(at, aside) {
            if (at < 0) return@LaunchedEffect
            if (placed) state.animateScrollToItem(at, -aside) else { state.scrollToItem(at, -aside); placed = true }
        }
        androidx.compose.foundation.lazy.LazyRow(
            state = state, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = edge), horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(among.size, key = { pages[among[it]].key }) { n ->
                val i = among[n]; val page = pages[i]; val file = page.file
                val picture by produceState<ImageBitmap?>(null, file?.path, file?.lastModified()) {
                    value = if (file == null) null else withContext(Dispatchers.IO) { Pictures.small(file, 200)?.asImageBitmap() }
                }
                val warn = remember(page.key, page.shot.time, book.shots, Processor.read) { file == null || Review.has(page, Review.BLURRED, book) || Review.has(page, Review.BAD, book) }
                val here = i == index
                val shape = androidx.compose.foundation.shape.RoundedCornerShape(5.dp)
                Box(
                    Modifier.height(high).width(wide).clip(shape).background(SkUi.color(SkRole.SHOT_GROUND))
                        .border(if (here) 3.dp else if (warn) 2.dp else 1.dp, SkUi.color(if (here) SkRole.PAGE_AT else if (warn) SkRole.SHOT_BLURRED else SkRole.SHOT_FRAME), shape)
                        .clickable(enabled = !here) { onIndex(i) },
                ) {
                    picture?.let { androidx.compose.foundation.Image(it, null, Modifier.fillMaxSize().padding(3.dp).alpha(if (page.out) 0.3f else 1f), contentScale = androidx.compose.ui.layout.ContentScale.Fit) }
                    Spine(joined.getOrElse(i) { shiroikuma.sosa.project.Facing.OUT }, 3.dp)
                    Text(
                        (i + 1).toString(), color = SkUi.color(SkRole.SHOT_NUMBER), fontSize = note, lineHeight = note * 1.1f, fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp)).background(SkUi.color(SkRole.SHOT_GROUND)).padding(horizontal = 3.dp),
                    )
                }
            }
        }
    }
}

// The retake of both pages stands beside the retake of the one (白い熊, 2026-12-29); only a page of a spread has it.
private val FOOT_PILLS = listOf("page_cut", "shot_retake", "page_retake_both", "page_text_review")

/** The panel behind “More”: its headings, and under each the pills of the page that belong there, where there are such. */
private val PANEL = listOf(
    R.string.group_picture to listOf("page_erase", "page_tones", "page_turns"),
    R.string.group_kind to listOf("page_kind"),
    R.string.group_text to listOf("page_text_sure", "page_text_again", "page_language"),
    R.string.group_shape to listOf("shot_outline", "shot_outline_one", "shot_outline_two", "page_base", "page_base_auto"),
    R.string.group_book to listOf("page_face", "page_out", "page_shot", "page_auto"),
)
