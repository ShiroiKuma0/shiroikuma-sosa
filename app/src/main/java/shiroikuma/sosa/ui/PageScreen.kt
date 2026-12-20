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
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Text
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Rotate90DegreesCcw
import androidx.compose.material.icons.rounded.FilterBAndW
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.runtime.Composable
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
fun PageScreen(bookId: String, index: Int, onBack: () -> Unit, onIndex: (Int) -> Unit, onShot: (Int) -> Unit) {
    val book = ProjectStore.get(bookId)
    val pages = remember(book?.pages, book?.shots, book?.rightFirst, book?.fixes) { book?.let { Processor.pages(it) }.orEmpty() }
    if (book == null || pages.getOrNull(index) == null) { LaunchedEffect(Unit) { onBack() }; return }
    BackHandler(onBack = onBack)
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        // unfolded while a page is shown: back to the book, where the page stands beside the grid
        if (roomy(maxWidth)) { LaunchedEffect(Unit) { onBack() }; return@BoxWithConstraints }
        Column(Modifier.fillMaxSize().background(SkUi.color(SkRole.GROUND))) {
            if (!Full.on) TopBar(stringResource(R.string.page_title, book.name, index + 1, pages.size), onBack)
            PagePane(bookId, index, Modifier.fillMaxWidth().weight(1f), onIndex, onShot)
        }
    }
}

/**
 * One page, whole: swipe left for the next and right for the one before; pinch to enlarge, drag to move, tap twice for
 * point by point and back. Under it the shot it came from and how it was cut, and what can be set for it by hand: its
 * cut, whether it is a text or a colour page, and whether it is left out of the book. “Cut” lays the frame of the cut
 * over the page's whole picture ([CutEditor]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PagePane(bookId: String, index: Int, modifier: Modifier, onIndex: (Int) -> Unit, onShot: (Int) -> Unit) {
    val book = ProjectStore.get(bookId)
    val pages = remember(book?.pages, book?.shots, book?.rightFirst, book?.fixes) { book?.let { Processor.pages(it) }.orEmpty() }
    val page = pages.getOrNull(index)
    if (book == null || page == null) { Box(modifier); return }
    // Where the review is narrowed, the page's view steps from one page that passes to the next.
    val passing = remember(pages, book.shots, Review.kind, Review.only) { Review.passing(book, pages) }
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
    val tool = editing || erasing || toning
    var wasFull by remember { mutableStateOf(false) }
    fun begin(which: Int) { wasFull = Full.on; Full.on = true; when (which) { 1 -> erasing = true; 2 -> toning = true; else -> editing = true } }
    fun end() { editing = false; erasing = false; toning = false; Full.on = wasFull }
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
    var drawer by remember { mutableStateOf(false) }
    var zoomed by remember(page.key) { mutableStateOf(false) }
    BackHandler(enabled = full) { if (drawer) drawer = false else Full.on = false }
    fun set(change: (Fix) -> Fix) {
        val side = p?.side ?: return
        ProjectStore.fix(bookId, page.shot.shot, side, change)
        Processor.fixed(context, bookId)
    }
    val wait = stringResource(R.string.page_cut_wait)
    val cutHint = stringResource(R.string.page_cut_hint); val eraseHint = stringResource(R.string.page_erase_hint); val tonesHint = stringResource(R.string.page_tones_hint)
    val view: @Composable (Modifier) -> Unit = { place ->
        Box(place.background(SkUi.color(SkRole.SHOT_GROUND)), contentAlignment = Alignment.Center) {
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
                shown != null -> Zoomable(shown, 0, file.path, onTap = { Full.on = !Full.on }, onZoomed = { zoomed = it }) { step -> beside(step)?.let(onIndex) }
            }
            if (!tool) FullButton(Modifier.align(Alignment.TopEnd))
            // on the whole screen the page still says which one it is
            if (full) Text(
                stringResource(R.string.page_pane_title, index + 1, pages.size) + " · " + pageName(page), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp).background(SkUi.color(SkRole.SHOT_GROUND)).padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
    // what the page is, and what can be done to it
    val commands: @Composable () -> Unit = {
        val shown = picture
        val marks = buildString {
            if (page.fix?.shaped == true && p?.how != shiroikuma.sosa.process.Cut.HAND) append(" · ").append(stringResource(R.string.page_mark_hand))
            if (page.shot.given) append(" · ").append(stringResource(R.string.page_mark_given))
            if (page.out) append(" · ").append(stringResource(R.string.page_mark_out))
            if (Processor.running == bookId) append(" · ").append(stringResource(R.string.page_working))
        }
        Text(
            stringResource(R.string.page_pane_title, index + 1, pages.size) + " · " + stringResource(R.string.page_info, pageName(page), pageHow(page), shown?.width ?: 0, shown?.height ?: 0) + marks,
            color = SkUi.color(if (file == null) SkRole.SHOT_BLURRED else SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp,
            fontWeight = if (page.out) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        if (p != null && p.done && p.error.isEmpty()) FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SkPill(stringResource(R.string.page_cut), icon = Icons.Rounded.Crop, iconTint = SkUi.color(SkRole.PAGE_HAND)) {
                // a colour page made before its whole picture was kept is made again first
                if (whole != null) { begin(0); SkToast.show(cutHint) } else { Processor.fixed(context, bookId); SkToast.show(wait) }
            }
            SkPill(stringResource(R.string.page_erase), icon = Icons.Rounded.Healing, iconTint = SkUi.color(SkRole.PAGE_HAND)) {
                if (whole != null) { begin(1); SkToast.show(eraseHint) } else { Processor.fixed(context, bookId); SkToast.show(wait) }
            }
            SkPill(stringResource(R.string.page_tones), icon = Icons.Rounded.Tune, iconTint = SkUi.color(SkRole.PAGE_HAND)) {
                if (whole != null) { begin(2); SkToast.show(tonesHint) } else { Processor.fixed(context, bookId); SkToast.show(wait) }
            }
            SkPill(stringResource(R.string.page_turn_left), icon = Icons.Rounded.Rotate90DegreesCcw, iconTint = SkUi.color(SkRole.PAGE_HAND)) { set { it.copy(turn = (it.turn + 3) % 4) } }
            SkPill(stringResource(R.string.page_turn), icon = Icons.Rounded.Rotate90DegreesCw, iconTint = SkUi.color(SkRole.PAGE_HAND)) { set { it.copy(turn = (it.turn + 1) % 4) } }
            // the two kinds the page is not: between colour and grey its picture stays, and with it the cut
            if (p.colour) SkPill(stringResource(R.string.page_as_text), icon = Icons.Rounded.TextFields, iconTint = SkUi.color(SkRole.ICON_MESSAGE)) { set { it.copy(kind = Fix.TEXT, cut = null, whole = false, tilt = 0) } }
            if (!p.colour || !grey) SkPill(stringResource(R.string.page_as_grey), icon = Icons.Rounded.FilterBAndW, iconTint = SkUi.color(SkRole.ICON_CONTACT)) { set { if (p.colour) it.copy(kind = Fix.GREY) else it.copy(kind = Fix.GREY, cut = null, whole = false, tilt = 0) } }
            if (!p.colour || grey) SkPill(stringResource(R.string.page_as_colour), icon = Icons.Rounded.Palette, iconTint = SkUi.color(SkRole.ICON_SHARE)) { set { if (p.colour) it.copy(kind = Fix.COLOUR) else it.copy(kind = Fix.COLOUR, cut = null, whole = false, tilt = 0) } }
            if (page.out) SkPill(stringResource(R.string.page_take_in), icon = Icons.Rounded.Visibility, iconTint = SkUi.color(SkRole.PAGE_OUT)) { set { it.copy(out = false) } }
            else SkPill(stringResource(R.string.page_leave_out), icon = Icons.Rounded.VisibilityOff, iconTint = SkUi.color(SkRole.PAGE_OUT)) { set { it.copy(out = true) } }
            if (page.fix?.shaped == true) SkPill(stringResource(R.string.page_auto), icon = Icons.Rounded.RestartAlt, iconTint = SkUi.color(SkRole.ICON_CONTACT)) { set { it.copy(cut = null, whole = false, kind = "", erase = emptyList(), turn = 0, tilt = 0, dark = 0, bright = 0, contrast = 0, sat = 0, paper = 0) } }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            SkPill(stringResource(R.string.shot_previous), icon = Icons.AutoMirrored.Rounded.ArrowBack, enabled = beside(-1) != null) { beside(-1)?.let(onIndex) }
            SkPill(stringResource(R.string.page_the_shot), opens = true, icon = Icons.Rounded.Image, iconTint = SkUi.color(SkRole.BOOK_CAPTURE_ICON)) { onShot(page.shotNumber - 1) }
            SkPill(stringResource(R.string.shot_next), icon = Icons.AutoMirrored.Rounded.ArrowForward, enabled = beside(1) != null) { beside(1)?.let(onIndex) }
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
        toning -> ToolSpace(modifier, view, controls) { ToneScales(look, text = p?.colour != true, grey = grey) { look = it } }
        tool -> ToolSpace(modifier, view, controls)
        full -> PullUp(drawer, { drawer = it }, modifier, enabled = !zoomed, bottom = { Column(Modifier.fillMaxWidth().background(SkUi.color(SkRole.GROUND))) { commands() } }) { view(Modifier.fillMaxSize()) }
        else -> Column(modifier.background(SkUi.color(SkRole.GROUND))) { view(Modifier.fillMaxWidth().weight(1f)); commands() }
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
