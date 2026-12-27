package shiroikuma.sosa.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.CropPortrait
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.ShortText
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.FilterList
import shiroikuma.sosa.sk.FilterDragLayer
import shiroikuma.sosa.sk.FilterFoldUnder
import shiroikuma.sosa.sk.FilterGroup
import shiroikuma.sosa.sk.FilterHeadState
import shiroikuma.sosa.sk.FilterItem
import shiroikuma.sosa.sk.FilterRow
import shiroikuma.sosa.sk.FilterShareBar
import shiroikuma.sosa.sk.FilterState
import shiroikuma.sosa.sk.rememberFilterHead
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Rotate90DegreesCcw
import androidx.compose.material.icons.rounded.FilterBAndW
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.LibraryAddCheck
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.draw.alpha
import shiroikuma.sosa.process.Fix
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.FormatTextdirectionRToL
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shiroikuma.sosa.R
import shiroikuma.sosa.capture.ShotWriter
import shiroikuma.sosa.project.CaptureSize
import shiroikuma.sosa.project.Facing
import shiroikuma.sosa.project.Framing
import shiroikuma.sosa.project.Project
import shiroikuma.sosa.project.ProjectStore
import shiroikuma.sosa.project.Shot
import shiroikuma.sosa.sk.SkDialog
import shiroikuma.sosa.sk.SkMenu
import shiroikuma.sosa.sk.SkMenuDivider
import shiroikuma.sosa.sk.SkMenuItem
import shiroikuma.sosa.sk.SkMenuNote
import shiroikuma.sosa.sk.SkMenuToggle
import shiroikuma.sosa.sk.SkPill
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkSize
import shiroikuma.sosa.sk.SkToast
import shiroikuma.sosa.sk.SkUi
import shiroikuma.sosa.sk.skIconFrame
import shiroikuma.sosa.process.Cut
import shiroikuma.sosa.work.BookPage
import shiroikuma.sosa.work.Processor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One book: the way to the camera, and a plain grid of its shots as they were taken — each with
 * its number and its sharpness, the blurred ones framed in the warning's colour — enough to check
 * a capture — or, once pages are made from them, the grid of those. A tap on a shot shows it whole; a long press opens its menu (open, select, delete).
 * While shots are selected a tap selects, and the selected ones are deleted together.
 *
 * The grid of pages is the review: every page says how it was cut and carries its marks — its shot blurred, corrected by
 * hand, left out of the book. A tap shows the page, where its cut, its kind and whether it is left out are set; a long
 * press opens its menu, and pages picked out are set together. On a wide window — the half-open screen — the page stands
 * beside the grid ([page] is the one shown, [onPageAt] changes it); on the folded one it has a screen of its own ([onPage]).
 * [grid] says which grid shows: "shots", "pages", or empty for the pages wherever there are any.
 */
@Composable
fun BookScreen(id: String, grid: String, page: Int, onGrid: (String) -> Unit, onBack: () -> Unit, onCapture: () -> Unit, onShot: (Int) -> Unit, onPage: (Int) -> Unit, onPageAt: (Int) -> Unit, onRetake: (String, String) -> Unit, onOpenUi: () -> Unit = {}) {
    // The room is measured, not asked for: folded, this phone still reports the width of its open screen.
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        BookBody(id, grid, page, roomy(maxWidth), onGrid, onBack, onCapture, onShot, onPage, onPageAt, onRetake, onOpenUi)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookBody(id: String, grid: String, page: Int, roomy: Boolean, onGrid: (String) -> Unit, onBack: () -> Unit, onCapture: () -> Unit, onShot: (Int) -> Unit, onPage: (Int) -> Unit, onPageAt: (Int) -> Unit, onRetake: (String, String) -> Unit, onOpenUi: () -> Unit) {
    val book = ProjectStore.get(id)
    BackHandler(onBack = onBack)
    if (book == null) { LaunchedEffect(Unit) { onBack() }; return }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    // the single pages of the whole book put together as left and right pages: asked about first
    var pairing by remember { mutableStateOf(false) }
    // the language of the text: asked for the book ("book") or for the picked pages ("pages")
    var language by remember { mutableStateOf("") }
    // The shots picked out, by file name; while any is, a tap picks and the bar of the selection shows.
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf<Set<String>?>(null) }
    val selecting = selected.isNotEmpty()
    // Shots that are being moved: the next tap on a shot puts them before it.
    var moving by remember { mutableStateOf<Set<String>?>(null) }
    BackHandler(enabled = moving != null) { moving = null }
    val insertNote = stringResource(R.string.shot_insert_note)
    // A shot that is held and carried: where it is, and the shot it lies over. Let go there, it takes that shot's place.
    val shotsState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    var carried by remember { mutableStateOf<String?>(null) }
    var carry by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var over by remember { mutableStateOf<String?>(null) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    fun under(file: String): String? {
        val items = shotsState.layoutInfo.visibleItemsInfo
        val me = items.firstOrNull { it.key == file } ?: return null
        val x = me.offset.x + me.size.width / 2f + carry.x; val y = me.offset.y + me.size.height / 2f + carry.y
        return items.firstOrNull { it.key != file && x >= it.offset.x && x < it.offset.x + it.size.width && y >= it.offset.y && y < it.offset.y + it.size.height }?.key as? String
    }
    fun drop(file: String) {
        val to = over
        carried = null; over = null; carry = androidx.compose.ui.geometry.Offset.Zero
        val names = ProjectStore.get(id)?.shots?.map { it.file } ?: return
        val from = names.indexOf(file); val at = names.indexOf(to)
        if (to == null || from < 0 || at < 0) return
        // carried forward it goes behind the shot it was let go over, carried back before it
        ProjectStore.move(id, setOf(file), if (at > from) names.getOrNull(at + 1) else to)
    }
    val context = LocalContext.current
    // Which of the two the grid shows: the shots as they were taken, or the pages made from them.
    val records = remember(book.pages, book.shots) { Processor.records(book) }
    val pages = remember(records, book.rightFirst, book.fixes) { Processor.pages(book, records) }
    // how many shots wait for their pages: the pill that makes them is there only while some do
    val owed = remember(book, records) { Processor.owed(book, records) }
    val showPages = if (grid.isEmpty()) records.isNotEmpty() else grid == "pages"
    // The pages picked out, by their keys; while any is, a tap picks, and what is set — from the menu — is set for all of them.
    var picked by remember { mutableStateOf(emptySet<String>()) }
    var pageMenu by remember { mutableStateOf<String?>(null) }
    // the pages that are to be deleted, by their keys: asked about first
    var removingPages by remember { mutableStateOf<Set<String>?>(null) }
    // the tones of all picked pages at once: the scales in a dialog
    var toning by remember { mutableStateOf(false) }
    val picking = picked.isNotEmpty() && showPages
    val wide = roomy && showPages && pages.isNotEmpty()
    val at = page.coerceIn(0, maxOf(0, pages.size - 1))
    // What the review is narrowed to: the places of the pages that pass, and the head that sets it.
    Review.of(id)
    val passing = remember(pages, book.shots, Review.kind, Review.only, SkUi.size(SkSize.BLUR_SHARE), SkUi.size(SkSize.BLUR_EDGE), Processor.read) { Review.passing(book, pages) }
    val head = rememberFilterHead("pages", listOf(Review.BLURRED, Review.BAD, Review.DOUBTED, Review.HAND, Review.OUT))
    /** Sets the same for every page in [keys], in one writing of the book. */
    fun setAll(keys: Set<String>, change: (BookPage, Fix) -> Fix) {
        val chosen = pages.filter { it.key in keys && it.page != null }
        ProjectStore.update(id) { b -> chosen.fold(b) { acc, pg -> acc.fixed(pg.shot.shot, pg.page!!.side) { change(pg, it) } } }
        Processor.fixed(context, id)
    }
    // Where pages lie in the open book, set by hand (白い熊, 2026-12-27): the side [to] for each page of [of], in one writing of
    // the book — null leaves a page as it is, and the side a page was found on is no correction. Nothing is made anew for it:
    // the sides only go into the exported file, for a reader to pair the pages by.
    fun face(of: List<BookPage>, to: List<String?>) {
        ProjectStore.update(id) { b -> of.indices.fold(b) { acc, i -> val pg = of[i]; val side = to.getOrNull(i); if (side == null || pg.page == null) acc else acc.fixed(pg.shot.shot, pg.page.side) { it.copy(face = if (side == pg.found) "" else side) } } }
    }
    /** A page as the pairing sees it: a page wider than high is a double page taken as one picture. */
    fun facing(pg: BookPage): Facing.Page {
        val c = pg.fix?.cut ?: pg.page?.cut ?: pg.page?.rect
        val across = c != null && c.size == 4 && ((c[2] - c[0] > c[3] - c[1]) != ((pg.fix?.turn ?: 0) % 2 == 1))
        return Facing.Page(pg.found, wide = across, out = pg.page == null || pg.out)
    }
    // How each page stands among those that face each other, as a reader of the exported file will pair them; and whether
    // the pages in no pair are shown up — a frame, nothing is narrowed (白い熊, 2026-12-27).
    val joined = remember(pages, book.rightFirst) { Facing.joined(pages.map { if (it.page == null || it.out) "" else it.face }, book.rightFirst) }
    val unpaired = joined.count { it == Facing.ALONE || it < 0 }
    var showUnpaired by remember(id) { mutableStateOf(false) }
    val pairsMade = stringResource(R.string.book_pair_done)
    /** Says how many pairs the book has once the sides [to] are set for its pages. */
    fun pairsToast(to: List<String?>) = SkToast.show(pairsMade.format(Facing.count(pages.indices.filter { pages[it].page != null && !pages[it].out }.map { to.getOrNull(it) ?: pages[it].face }, book.rightFirst)))
    // One page paired with the page beside it (白い熊, 2026-12-27): “Pair with…” in a page's menu makes that page wait, and
    // the next tap on a page in the grid names the other. Only two pages in a row can face each other; a tap on the
    // waiting page, or the way back, leaves it.
    var pairWith by remember(id) { mutableStateOf<String?>(null) }
    val pairPick = stringResource(R.string.page_pair_pick); val pairMade = stringResource(R.string.page_pair_made)
    val pairApart = stringResource(R.string.page_pair_apart); val pairLeft = stringResource(R.string.page_pair_left)
    fun pairTo(index: Int) {
        val from = pages.indexOfFirst { it.key == pairWith }
        if (from < 0 || from == index) { pairWith = null; SkToast.show(pairLeft); return }
        val to = Facing.pair(pages.map { if (it.page == null || it.out) "" else it.face }, from, index, book.rightFirst)
        if (to == null) { SkToast.show(pairApart.format(from + 1, index + 1)); return }
        face(pages, to); pairWith = null; SkToast.show(pairMade.format(from + 1, index + 1))
    }
    // What can be done with the picked pages, and with the picked shots: the menus behind “Actions” in the line of the
    // selection, and under a held page or shot. Each is handed the way to close itself.
    val pickedMenu: @Composable androidx.compose.foundation.layout.ColumnScope.(() -> Unit) -> Unit = { close ->
        SkMenuItem(stringResource(R.string.shots_select_all), { close(); picked = pages.map { it.key }.toSet() }, icon = Icons.Rounded.SelectAll, tint = SkRole.ICON_CONTACT)
        SkMenuItem(stringResource(R.string.shots_select_none), { close(); picked = emptySet() }, icon = Icons.Rounded.Close)
        SkMenuDivider()
        SkMenuItem(stringResource(R.string.pages_leave_out, picked.size), { close(); setAll(picked) { _, f -> f.copy(out = true) }; picked = emptySet() }, icon = Icons.Rounded.VisibilityOff, tint = SkRole.PAGE_OUT)
        SkMenuItem(stringResource(R.string.pages_take_in, picked.size), { close(); setAll(picked) { _, f -> f.copy(out = false) }; picked = emptySet() }, icon = Icons.Rounded.Visibility, tint = SkRole.PAGE_OUT)
        // the picked pages two by two as left and right pages, or each alone
        SkMenuItem(stringResource(R.string.pages_pair, picked.size), { close(); val of = pages.filter { it.key in picked && it.page != null }; face(of, Facing.pairs(of.size, book.rightFirst)); picked = emptySet() }, icon = Icons.AutoMirrored.Rounded.MenuBook, tint = SkRole.ICON_MESSAGE)
        SkMenuItem(stringResource(R.string.pages_alone, picked.size), { close(); val of = pages.filter { it.key in picked && it.page != null }; face(of, of.map { "S" }); picked = emptySet() }, icon = Icons.Rounded.CropPortrait, tint = SkRole.ICON_MESSAGE)
        SkMenuItem(stringResource(R.string.pages_language, picked.size), { close(); language = "pages" }, icon = Icons.Rounded.Translate, tint = SkRole.ICON_MESSAGE, opens = true)
        SkMenuItem(stringResource(R.string.pages_turn_left, picked.size), { setAll(picked) { _, f -> f.copy(turn = (f.turn + 3) % 4) } }, icon = Icons.Rounded.Rotate90DegreesCcw, tint = SkRole.PAGE_HAND)
        SkMenuItem(stringResource(R.string.pages_turn, picked.size), { setAll(picked) { _, f -> f.copy(turn = (f.turn + 1) % 4) } }, icon = Icons.Rounded.Rotate90DegreesCw, tint = SkRole.PAGE_HAND)
        SkMenuItem(stringResource(R.string.pages_tones, picked.size), { close(); toning = true }, icon = Icons.Rounded.Tune, tint = SkRole.PAGE_HAND, opens = true)
        SkMenuDivider()
        SkMenuItem(stringResource(R.string.page_as_colour), { close(); setAll(picked) { pg, f -> if (pg.page?.colour == true) (if (f.kind == Fix.GREY || pg.page.grey) f.copy(kind = Fix.COLOUR) else f) else f.copy(kind = Fix.COLOUR, cut = null, whole = false, tilt = 0) }; picked = emptySet() }, icon = Icons.Rounded.Palette, tint = SkRole.ICON_SHARE)
        SkMenuItem(stringResource(R.string.page_as_grey), { close(); setAll(picked) { pg, f -> if (pg.page?.colour == true) f.copy(kind = Fix.GREY) else f.copy(kind = Fix.GREY, cut = null, whole = false, tilt = 0) }; picked = emptySet() }, icon = Icons.Rounded.FilterBAndW, tint = SkRole.ICON_CONTACT)
        SkMenuItem(stringResource(R.string.page_as_text), { close(); setAll(picked) { pg, f -> if (pg.page?.colour == false) f else f.copy(kind = Fix.TEXT, cut = null, whole = false, tilt = 0) }; picked = emptySet() }, icon = Icons.Rounded.TextFields, tint = SkRole.ICON_MESSAGE)
        SkMenuItem(stringResource(R.string.page_auto), { close(); setAll(picked) { _, f -> f.copy(cut = null, whole = false, kind = "", erase = emptyList(), turn = 0, tilt = 0, dark = 0, bright = 0, contrast = 0, sat = 0, paper = 0) }; picked = emptySet() }, icon = Icons.Rounded.RestartAlt, tint = SkRole.ICON_CONTACT)
        SkMenuDivider()
        SkMenuItem(stringResource(R.string.shots_delete_selected, picked.size), { close(); removingPages = picked }, icon = Icons.Rounded.DeleteForever, opens = true, destructive = true)
    }
    val selectedMenu: @Composable androidx.compose.foundation.layout.ColumnScope.(() -> Unit) -> Unit = { close ->
        SkMenuItem(stringResource(R.string.shots_select_all), { close(); selected = book.shots.map { it.file }.toSet() }, icon = Icons.Rounded.SelectAll, tint = SkRole.ICON_CONTACT)
        SkMenuItem(stringResource(R.string.shots_select_none), { close(); selected = emptySet() }, icon = Icons.Rounded.Close)
        SkMenuItem(stringResource(R.string.shots_move, selected.size), { close(); moving = selected }, icon = Icons.Rounded.SwapVert, tint = SkRole.ICON_SHARE)
        SkMenuDivider()
        SkMenuItem(stringResource(R.string.shots_delete_selected, selected.size), { close(); removing = selected }, icon = Icons.Rounded.DeleteForever, destructive = true, opens = true)
    }
    val working = Processor.running == id
    BackHandler(enabled = selecting) { selected = emptySet() }
    BackHandler(enabled = picking) { picked = emptySet() }
    BackHandler(enabled = pairWith != null) { pairWith = null; SkToast.show(pairLeft) }
    // The page beside the grid may have the whole screen; without a page beside the grid nothing has.
    val full = Full.on && wide
    LaunchedEffect(wide) { if (!wide) Full.on = false }
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    // back from the whole screen, the grid shows the page that was looked at last
    LaunchedEffect(full) { val place = passing.indexOf(at); if (!full && wide && place >= 0 && gridState.layoutInfo.visibleItemsInfo.none { it.index == place }) gridState.scrollToItem(place) }
    // narrowed to pages the one beside the grid is not among: the first of them is shown
    LaunchedEffect(Review.kind, Review.only) { if (wide && passing.isNotEmpty() && at !in passing) onPageAt(passing.first()) }
    val median = book.medianSharpness
    val share = SkUi.size(SkSize.BLUR_SHARE)
    val edge = SkUi.size(SkSize.BLUR_EDGE)
    // Shots from before the edge measure get theirs now, behind the screen.
    LaunchedEffect(id) { ShotWriter.measureMissing(id) }
    // What is left to read of the book's text is read without being asked for.
    LaunchedEffect(id) { Processor.opened(context, id) }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(SkUi.color(SkRole.GROUND))) {
        if (!full) TopBar(book.name, onBack, note = book.author, onTitle = { details = true }) {
            Box {
                Icon(
                    Icons.Rounded.MoreVert, stringResource(R.string.book_more), tint = SkUi.color(SkRole.ICON_BUTTON),
                    // held, it leads to the UI page (白い熊, 2026-12-26), which then leads back here
                    modifier = Modifier.skIconFrame().clip(CircleShape).combinedClickable(onLongClick = { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); onOpenUi() }) { menu = true }.padding(10.dp).size(24.dp),
                )
                SkMenu(menu, { menu = false }) {
                    SkMenuToggle(stringResource(R.string.book_spread), book.framing == Framing.SPREAD, { on -> ProjectStore.update(id) { it.copy(framing = if (on) Framing.SPREAD else Framing.SINGLE) } },
                        icon = Icons.AutoMirrored.Rounded.MenuBook, tint = SkRole.ICON_MESSAGE)
                    SkMenuNote(stringResource(R.string.book_spread_note))
                    SkMenuToggle(stringResource(R.string.book_right_first), book.rightFirst, { on -> ProjectStore.update(id) { it.copy(rightFirst = on) } },
                        icon = Icons.Rounded.FormatTextdirectionRToL, tint = SkRole.ICON_CONTACT)
                    SkMenuNote(stringResource(R.string.book_right_first_note))
                    SkMenuToggle(stringResource(R.string.book_largest), book.captureSize == CaptureSize.LARGEST, { on -> ProjectStore.update(id) { it.copy(captureSize = if (on) CaptureSize.LARGEST else CaptureSize.STANDARD) } },
                        icon = Icons.Rounded.AspectRatio, tint = SkRole.ICON_SHARE)
                    SkMenuNote(stringResource(R.string.book_largest_note))
                    SkMenuToggle(stringResource(R.string.book_page_numbers), book.pageNumbers, { on -> ProjectStore.update(id) { it.copy(pageNumbers = on) }; if (records.isNotEmpty()) Processor.start(context, id, cutOnly = true) },
                        icon = Icons.Rounded.Pin, tint = SkRole.ICON_MESSAGE)
                    SkMenuNote(stringResource(R.string.book_page_numbers_note))
                    SkMenuItem(stringResource(R.string.book_language, languageName(book.language)), { menu = false; language = "book" }, icon = Icons.Rounded.Translate, tint = SkRole.ICON_MESSAGE, opens = true)
                    SkMenuDivider()
                    SkMenuItem(stringResource(R.string.book_remake), { menu = false; onGrid("pages"); Processor.remake(context, id) }, icon = Icons.Rounded.RestartAlt, tint = SkRole.ICON_SHARE, enabled = book.shots.isNotEmpty() && Processor.running == null)
                    // the pages there are, cut once more: nothing is made for it
                    SkMenuItem(stringResource(R.string.book_recut), { menu = false; onGrid("pages"); Processor.start(context, id, cutOnly = true) }, icon = Icons.Rounded.Crop, tint = SkRole.ICON_SHARE, enabled = records.isNotEmpty() && Processor.running == null)
                    // the pages taken one by one, or out of a PDF, as left and right pages: what a reader shows side by side
                    SkMenuItem(stringResource(R.string.book_pair), { menu = false; onGrid("pages"); pairing = true }, icon = Icons.AutoMirrored.Rounded.MenuBook, tint = SkRole.ICON_MESSAGE, opens = true, enabled = pages.any { it.page != null && it.found == "S" })
                    SkMenuItem(stringResource(R.string.book_rename), { menu = false; renaming = true }, icon = Icons.Rounded.Edit, tint = SkRole.ICON_CONTACT, opens = true)
                    SkMenuItem(stringResource(R.string.book_details), { menu = false; details = true }, icon = Icons.Rounded.Sell, tint = SkRole.ICON_CONTACT, opens = true)
                    SkMenuItem(stringResource(R.string.book_delete), { menu = false; deleting = true }, icon = Icons.Rounded.DeleteForever, destructive = true, opens = true)
                }
            }
        }
        Row(Modifier.fillMaxWidth().weight(1f)) {
        if (!full) Column(Modifier.weight(if (wide) 0.42f else 1f).fillMaxHeight()) {
        if (picking && !selecting) SelectionBar(stringResource(R.string.shots_selected, picked.size), { picked = emptySet() }) { close -> pickedMenu(close) }
        else if (selecting) SelectionBar(stringResource(R.string.shots_selected, selected.size), { selected = emptySet() }) { close -> selectedMenu(close) }
        else FlowRow(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SkPill(stringResource(R.string.book_capture), main = true, opens = true, icon = Icons.Rounded.PhotoCamera, iconTint = SkUi.color(SkRole.BOOK_CAPTURE_ICON), onClick = { ProjectStore.insertAfter.remove(id); onCapture() })
            // The pages are made behind the shots by themselves (白い熊, 2026-12-26): the pill that makes them is there only while
            // shots wait for it, and says how many; while the work runs it says how far that is, and leads to its dialog.
            if (working) SkPill(
                when (Processor.step) {
                    Processor.FINDING -> stringResource(R.string.process_finding, Processor.done, Processor.total)
                    Processor.MAKING -> stringResource(R.string.process_making, Processor.done, Processor.total)
                    Processor.READING -> stringResource(R.string.process_reading, Processor.done, Processor.total)
                    else -> stringResource(R.string.process_cutting)
                },
                opens = true, icon = Icons.Rounded.AutoFixHigh, iconTint = SkUi.color(SkRole.ICON_SHARE),
            ) { Processor.show() }
            else if (owed > 0) SkPill(stringResource(R.string.book_make, owed), icon = Icons.Rounded.AutoFixHigh, iconTint = SkUi.color(SkRole.ICON_SHARE), enabled = Processor.running == null) {
                Processor.start(context, id)
                onGrid("pages")
            }
            if (showPages) SkPill(stringResource(R.string.book_export), opens = true, icon = Icons.Rounded.PictureAsPdf, iconTint = SkUi.color(SkRole.ICON_SHARE), enabled = (!working || Processor.step == Processor.READING) && pages.any { it.file != null && !it.out }) { shiroikuma.sosa.work.Exporter.open(id) }
            SkPill(stringResource(R.string.book_details), opens = true, icon = Icons.Rounded.Sell, iconTint = SkUi.color(SkRole.ICON_CONTACT)) { details = true }
            // which of the two grids shows, and that there are two
            if (book.shots.isNotEmpty()) Segments(
                listOf(Segment(stringResource(R.string.book_grid_pages, pages.size)), Segment(stringResource(R.string.book_grid_shots, book.shots.size))), chosen = if (showPages) 0 else 1,
            ) { if (it == 0) onGrid("pages") else { picked = emptySet(); onGrid("shots") } }
        }
        val blurred = book.shots.count { book.blurred(it, share, median, edge) }
        // Over the pages stands the head that narrows them; it says how many there are, and of which kinds.
        val narrowing = showPages && pages.isNotEmpty() && book.shots.isNotEmpty()
        val summary = if (book.shots.isEmpty()) ""
        else if (showPages && pages.isEmpty()) stringResource(R.string.book_no_pages)
        else if (showPages) ""
        else stringResource(R.string.book_summary, book.shots.size, blurred)
        val writing = if (ShotWriter.pending > 0) stringResource(R.string.book_writing, ShotWriter.pending) else ""
        if (summary.isNotEmpty() || writing.isNotEmpty()) Text(
            listOf(summary, writing).filter { it.isNotEmpty() }.joinToString("  ·  "),
            color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        // a book without a shot says in three steps how it becomes one
        if (book.shots.isEmpty()) Text(stringResource(R.string.book_steps), color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        // what wants a look stands first: a tap narrows the grid to it, a second one takes that back
        if (narrowing) {
            val bad = remember(pages, book.shots, book.language, Processor.read) { pages.count { Review.has(it, Review.BAD, book) } }
            val soft = remember(pages, book.shots, share, edge) { pages.count { Review.has(it, Review.BLURRED, book) } }
            fun only(mark: String) { Review.kind = null; Review.only = if (Review.only == setOf(mark)) emptySet() else setOf(mark) }
            Attention(bad, soft, Modifier.padding(horizontal = 16.dp, vertical = 4.dp), badOn = Review.BAD in Review.only, blurredOn = Review.BLURRED in Review.only,
                // the pages in no pair, where the book has pages that face each other: shown up by a frame, the grid stays whole
                more = { if (joined.any { it == Facing.FIRST || it < 0 }) PairPill(unpaired, showUnpaired) { showUnpaired = !showUnpaired } },
                onBad = { only(Review.BAD) }, onBlurred = { only(Review.BLURRED) })
        }
        if (narrowing) PageFilters(book, pages, passing.size, head)
        if (narrowing && passing.isEmpty()) Text(stringResource(R.string.filter_nothing), color = SkUi.color(SkRole.TEXT_UNSET), fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
        if (showPages && !selecting) LazyVerticalGrid(
            GridCells.Adaptive(SkUi.dp(SkSize.SHOT_CELL)), Modifier.fillMaxSize(), state = gridState, contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(passing.size, key = { pages[passing[it]].key }) { place ->
                val index = passing[place]; val pg = pages[index]
                val shot = book.shots.getOrNull(pg.shotNumber - 1)
                PageCell(
                    pg, index + 1, blurred = shot != null && book.blurred(shot, share, median, edge), bad = remember(pg.key, Processor.read) { Review.has(pg, Review.BAD, book) }, picked = pg.key in picked, shown = wide && index == at,
                    onClick = { if (pairWith != null) pairTo(index) else if (picking) picked = if (pg.key in picked) picked - pg.key else picked + pg.key else if (wide) onPageAt(index) else onPage(index) },
                    onLongClick = { pageMenu = pg.key },
                    waits = pg.key == pairWith,
                    spine = joined.getOrElse(index) { Facing.OUT }, lone = showUnpaired && joined.getOrElse(index) { Facing.OUT }.let { it == Facing.ALONE || it < 0 },
                ) {
                    // The long-press menu of a page. While pages are picked out it acts on all of them.
                    SkMenu(pageMenu == pg.key, { pageMenu = null }) {
                        if (picking) pickedMenu { pageMenu = null }
                        else {
                            SkMenuItem(stringResource(R.string.shot_open), { pageMenu = null; if (wide) onPageAt(index) else onPage(index) }, icon = Icons.Rounded.Visibility, opens = true)
                            if (pg.page != null) {
                                val like = pages.filter { it.page != null && pageKind(it) == pageKind(pg) }
                                SkMenuItem(stringResource(R.string.shot_select), { pageMenu = null; picked = setOf(pg.key) }, icon = Icons.Rounded.CheckCircle, tint = SkRole.ICON_CONTACT)
                                SkMenuItem(stringResource(R.string.page_select_like, like.size), { pageMenu = null; picked = like.map { it.key }.toSet() }, icon = Icons.Rounded.LibraryAddCheck, tint = SkRole.ICON_CONTACT)
                                SkMenuDivider()
                                if (pg.out) SkMenuItem(stringResource(R.string.page_take_in), { pageMenu = null; setAll(setOf(pg.key)) { _, f -> f.copy(out = false) } }, icon = Icons.Rounded.Visibility, tint = SkRole.PAGE_OUT)
                                else SkMenuItem(stringResource(R.string.page_leave_out), { pageMenu = null; setAll(setOf(pg.key)) { _, f -> f.copy(out = true) } }, icon = Icons.Rounded.VisibilityOff, tint = SkRole.PAGE_OUT)
                                // this page and the one beside it, named by the next tap, as a left and a right page
                                if (!pg.out && !picking) SkMenuItem(stringResource(R.string.page_pair_with), { pageMenu = null; pairWith = pg.key; SkToast.show(pairPick.format(index + 1)) }, icon = Icons.AutoMirrored.Rounded.MenuBook, tint = SkRole.ICON_MESSAGE)
                                // a page taken by itself, and those behind it up to the next photographed spread, as left and right pages
                                if (pg.found == "S" && !pg.out) SkMenuItem(stringResource(R.string.page_pair_from), {
                                    pageMenu = null
                                    val to = Facing.run(pages.map { facing(it) }, index, whole = false, firstAlone = false, rightFirst = book.rightFirst)
                                    face(pages, to); pairsToast(to)
                                }, icon = Icons.AutoMirrored.Rounded.MenuBook, tint = SkRole.ICON_MESSAGE)
                            } else {
                                // a shot in which no book was found has no page to set anything for — it can be picked, and deleted
                                SkMenuItem(stringResource(R.string.shot_select), { pageMenu = null; picked = setOf(pg.key) }, icon = Icons.Rounded.CheckCircle, tint = SkRole.ICON_CONTACT)
                                SkMenuDivider()
                            }
                            SkMenuItem(stringResource(R.string.shot_delete), { pageMenu = null; removingPages = setOf(pg.key) }, icon = Icons.Rounded.DeleteForever, destructive = true, opens = true)
                        }
                    }
                }
            }
        }
        else Column(Modifier.fillMaxSize()) {
        moving?.let { going ->
            Text(stringResource(R.string.shots_move_hint, going.size), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SkPill(stringResource(R.string.sk_cancel), icon = Icons.Rounded.Close) { moving = null }
                SkPill(stringResource(R.string.shots_move_end), icon = Icons.Rounded.VerticalAlignBottom, iconTint = SkUi.color(SkRole.ICON_SHARE)) { ProjectStore.move(id, going, null); moving = null; selected = emptySet() }
            }
        }
        LazyVerticalGrid(
            GridCells.Adaptive(SkUi.dp(SkSize.SHOT_CELL)), Modifier.fillMaxSize(), state = shotsState, contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(book.shots, key = { _, shot -> shot.file }) { index, shot ->
                val click by androidx.compose.runtime.rememberUpdatedState {
                    val going = moving
                    if (going != null) { ProjectStore.move(id, going, shot.file); moving = null; selected = emptySet() }
                    else if (selecting) selected = if (shot.file in selected) selected - shot.file else selected + shot.file else onShot(index)
                }
                val free by androidx.compose.runtime.rememberUpdatedState(moving == null)
                // A tap opens the shot. Held and let go, it shows its menu; held and carried, it is moved — the phone ticks when it comes loose.
                Box(Modifier.zIndex(if (carried == shot.file) 1f else 0f).pointerInput(shot.file) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        var held = false; var up: androidx.compose.ui.input.pointer.PointerInputChange? = null
                        try { withTimeout(viewConfiguration.longPressTimeoutMillis) { up = waitForUpOrCancellation() } }
                        catch (e: androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException) { held = true }
                        if (!held) { up?.let { it.consume(); click() }; return@awaitEachGesture }
                        if (!free) return@awaitEachGesture
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        carried = shot.file; carry = androidx.compose.ui.geometry.Offset.Zero; over = null
                        var far = 0f
                        val ended = drag(down.id) { change ->
                            carry += change.positionChange(); far = maxOf(far, carry.getDistance()); over = under(shot.file)
                            change.consume()
                        }
                        if (ended && far >= viewConfiguration.touchSlop) drop(shot.file)
                        else { carried = null; over = null; carry = androidx.compose.ui.geometry.Offset.Zero; if (ended) menuFor = shot.file }
                    }
                }) {
                Box(Modifier.graphicsLayer { if (carried == shot.file) { translationX = carry.x; translationY = carry.y; scaleX = 1.06f; scaleY = 1.06f; alpha = 0.88f } }) {
                ShotCell(
                    id, shot, index + 1, book.blurred(shot, share, median, edge), picked = shot.file in selected || moving?.contains(shot.file) == true, into = over == shot.file,
                ) {
                    // The long-press menu of a shot. While shots are picked out it acts on all of them.
                    SkMenu(menuFor == shot.file, { menuFor = null }) {
                        if (selecting) selectedMenu { menuFor = null }
                        else {
                            SkMenuItem(stringResource(R.string.shot_open), { menuFor = null; onShot(index) }, icon = Icons.Rounded.Visibility, opens = true)
                            SkMenuItem(stringResource(R.string.shot_select), { menuFor = null; selected = setOf(shot.file) }, icon = Icons.Rounded.CheckCircle, tint = SkRole.ICON_CONTACT)
                            SkMenuItem(stringResource(R.string.shot_insert_after), { menuFor = null; ProjectStore.insertAfter[id] = shot.file; SkToast.show(insertNote.format(index + 1)); onCapture() }, icon = Icons.Rounded.AddAPhoto, tint = SkRole.BOOK_CAPTURE_ICON, opens = true)
                            SkMenuItem(stringResource(R.string.shot_move), { menuFor = null; moving = setOf(shot.file) }, icon = Icons.Rounded.SwapVert, tint = SkRole.ICON_SHARE)
                            SkMenuDivider()
                            SkMenuItem(stringResource(R.string.shot_delete), { menuFor = null; removing = setOf(shot.file) }, icon = Icons.Rounded.DeleteForever, destructive = true, opens = true)
                        }
                    }
                }
                }
                }
            }
        }
        }
        }
        // On a wide window the page stands beside the grid.
        if (wide) PagePane(id, at, Modifier.weight(if (full) 1f else 0.58f).fillMaxHeight(), onPageAt, onShot, onRetake)
        }
    }
    FilterDragLayer(head)
    }
    if (toning) {
        // the scales start where the first picked page stands
        var look by remember { mutableStateOf(pages.firstOrNull { it.key in picked }?.fix ?: Fix("", 0, "")) }
        SkDialog(
            onDismiss = { toning = false }, title = stringResource(R.string.pages_tones_title, picked.size), icon = Icons.Rounded.Tune, iconTint = SkUi.color(SkRole.PAGE_HAND),
            buttons = {
                SkPill(stringResource(R.string.sk_cancel)) { toning = false }
                SkPill(stringResource(R.string.page_cut_apply), main = true) {
                    val to = look
                    // the print's weight goes to the text pages, the tones to the colour and grey ones
                    setAll(picked) { pg, f -> if (pg.page?.colour == true) f.copy(bright = to.bright, contrast = to.contrast, sat = to.sat, paper = to.paper) else f.copy(dark = to.dark) }
                    toning = false; picked = emptySet()
                }
            },
        ) {
            Text(stringResource(R.string.pages_tones_note), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp)
            ToneScales(look, text = false, grey = false, all = true) { look = it }
        }
    }
    if (details) DetailsDialog(id) { details = false }
    if (renaming) {
        NameDialog(stringResource(R.string.book_rename), book.name, stringResource(R.string.book_rename_done), onDismiss = { renaming = false }) { name ->
            renaming = false
            if (name.isNotBlank()) ProjectStore.update(id) { it.copy(name = name.trim()) }
        }
    }
    removing?.let { files ->
        SkDialog(
            onDismiss = { removing = null }, title = stringResource(R.string.shots_delete_title), icon = Icons.Rounded.DeleteForever,
            iconTint = SkUi.color(SkRole.PILL_DESTRUCTIVE), warns = true,
            buttons = {
                SkPill(stringResource(R.string.sk_cancel)) { removing = null }
                SkPill(stringResource(R.string.book_delete_confirm), main = true, destructive = true) {
                    removing = null
                    selected = selected - files
                    ProjectStore.deleteShots(id, files)
                }
            },
        ) { Text(stringResource(R.string.shots_delete_ask, files.size)) }
    }
    // Pages go with the shots they were made from: a page out of a PDF is its own shot, a page of a spread shares one with the
    // page beside it. A page whose shot must stay — the page beside it is not picked — cannot go, and is left out of the book.
    removingPages?.let { keys ->
        // a shot in which no book was found stands in the grid as one place, and goes like a page that is its shot's only one
        val chosen = pages.filter { it.key in keys }
        val whole = chosen.map { it.shot.shot }.distinct().filter { shot -> pages.none { it.shot.shot == shot && it.key !in keys } }.toSet()
        val halves = chosen.filter { it.shot.shot !in whole }
        if (chosen.isEmpty()) removingPages = null
        else SkDialog(
            onDismiss = { removingPages = null }, title = stringResource(R.string.pages_delete_title), icon = Icons.Rounded.DeleteForever,
            iconTint = SkUi.color(SkRole.PILL_DESTRUCTIVE), warns = true,
            buttons = {
                SkPill(stringResource(R.string.sk_cancel)) { removingPages = null }
                SkPill(stringResource(if (whole.isEmpty()) R.string.page_leave_out else R.string.book_delete_confirm), main = true, destructive = true) {
                    removingPages = null; picked = emptySet()
                    if (halves.any { it.page != null }) setAll(halves.map { it.key }.toSet()) { _, f -> f.copy(out = true) }
                    if (whole.isNotEmpty()) { selected = selected - whole; ProjectStore.deleteShots(id, whole) }
                }
            },
        ) {
            if (whole.isNotEmpty()) Text(stringResource(R.string.pages_delete_ask, chosen.size - halves.size, whole.size))
            if (whole.isNotEmpty() && halves.isNotEmpty()) androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 8.dp))
            if (halves.isNotEmpty()) Text(stringResource(R.string.pages_delete_halves, halves.size))
        }
    }
    if (language == "book") LanguageDialog(stringResource(R.string.language_title_book), book.language, R.string.language_auto, stringResource(R.string.language_note_book), { language = "" }) { code ->
        language = ""
        if (code != book.language) { ProjectStore.update(id) { it.copy(language = code) }; Processor.fixed(context, id) }
    }
    if (language == "pages") LanguageDialog(stringResource(R.string.pages_language, picked.size), null, R.string.language_book, stringResource(R.string.language_note_page), { language = "" }) { code ->
        language = ""; setAll(picked) { _, f -> f.copy(language = code) }; picked = emptySet()
    }
    if (deleting) DeleteDialog(book, onDismiss = { deleting = false }) { deleting = false; onBack(); ProjectStore.delete(id) }
    // The single pages of the whole book, two by two (白い熊, 2026-12-27: "also for whole book at once"). Photographed spreads
    // stay as they are; "Undo the pairing" lets every single page stand alone again.
    if (pairing) {
        var firstAlone by remember { mutableStateOf(true) }
        SkDialog(
            onDismiss = { pairing = false }, title = stringResource(R.string.book_pair), icon = Icons.AutoMirrored.Rounded.MenuBook, iconTint = SkUi.color(SkRole.ICON_MESSAGE),
            buttons = {
                SkPill(stringResource(R.string.sk_cancel)) { pairing = false }
                SkPill(stringResource(R.string.book_pair_undo)) { pairing = false; val to = pages.map { if (it.found == "S") "S" else null }; face(pages, to); pairsToast(to) }
                SkPill(stringResource(R.string.book_pair_do), main = true) {
                    pairing = false
                    val to = Facing.run(pages.map { facing(it) }, 0, whole = true, firstAlone = firstAlone, rightFirst = book.rightFirst)
                    face(pages, to); pairsToast(to)
                }
            },
        ) {
            Text(stringResource(R.string.book_pair_text))
            Row(Modifier.fillMaxWidth().clickable { firstAlone = !firstAlone }.padding(top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.book_pair_first), modifier = Modifier.weight(1f))
                shiroikuma.sosa.sk.SkSwitch(firstAlone, { firstAlone = it }, small = true)
            }
        }
    }
}

@Composable
private fun ShotCell(
    bookId: String, shot: Shot, number: Int, blurred: Boolean, picked: Boolean, into: Boolean,
    menu: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(6.dp)
    val thumb = rememberThumb(remember(bookId, shot.file) { ProjectStore.thumb(bookId, shot) })
    val note = SkUi.size(SkSize.NOTE_SIZE).sp
    Box(
        Modifier.aspectRatio(1f).clip(shape).background(SkUi.color(if (picked) SkRole.SELECTED_GROUND else SkRole.SHOT_GROUND))
            // the shot a carried one lies over wears the frame of the place that is meant
            .border(if (into) 4.dp else if (blurred || picked) 2.5.dp else 1.dp, SkUi.color(if (into) SkRole.PAGE_AT else if (blurred) SkRole.SHOT_BLURRED else if (picked) SkRole.MARK_ON else SkRole.SHOT_FRAME), shape),
    ) {
        menu()
        if (picked) Icon(Icons.Rounded.CheckCircle, null, tint = SkUi.color(SkRole.MARK_ON), modifier = Modifier.align(Alignment.TopEnd).padding(3.dp).size(22.dp).clip(CircleShape).background(SkUi.color(SkRole.SHOT_GROUND)))
        if (thumb != null) Image(thumb, null, Modifier.fillMaxSize().padding(3.dp), contentScale = ContentScale.Fit)
        Text(
            number.toString(), color = SkUi.color(SkRole.SHOT_NUMBER), fontSize = note, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopStart).padding(3.dp).clip(RoundedCornerShape(4.dp)).background(SkUi.color(SkRole.SHOT_GROUND)).padding(horizontal = 4.dp),
        )
        Text(
            sharpnessText(shot), color = SkUi.color(if (blurred) SkRole.SHOT_BLURRED else SkRole.SHOT_SHARP), fontSize = note,
            modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp).clip(RoundedCornerShape(4.dp)).background(SkUi.color(SkRole.SHOT_GROUND)).padding(horizontal = 4.dp),
        )
        // A blurred shot says so in a word, across the foot of its cell: the frame alone is easily overlooked.
        if (blurred) Text(
            stringResource(R.string.shot_blurred_mark), color = SkUi.color(SkRole.SHOT_GROUND), fontSize = note, fontWeight = FontWeight.Black,
            modifier = Modifier.align(Alignment.BottomStart).padding(3.dp).clip(RoundedCornerShape(4.dp)).background(SkUi.color(SkRole.SHOT_BLURRED)).padding(horizontal = 5.dp),
        )
    }
}

/** How a page was cut, in a word or two. */
@Composable
fun pageHow(page: BookPage): String {
    val p = page.page ?: return stringResource(R.string.page_no_book)
    if (p.error.isNotEmpty()) return stringResource(R.string.page_failed)
    if (!p.done || p.file.isEmpty()) return stringResource(R.string.page_not_made)
    val how = stringResource(when (p.how) {
        Cut.COLOUR -> if (p.grey) R.string.page_how_grey else R.string.page_how_colour
        Cut.USUAL -> R.string.page_how_usual
        Cut.SHORT -> R.string.page_how_short
        Cut.EMPTY -> R.string.page_how_empty
        Cut.WHOLE -> R.string.page_how_whole
        Cut.HAND -> R.string.page_how_hand
        else -> R.string.page_how_tight
    })
    return if (p.leftOut) how + " · " + stringResource(R.string.page_left_out) else how
}

/**
 * A page's place in the book as its cell names it: the number of its shot and the side it has in the open book — the side
 * of its spread, or the one set for it by hand —, nothing for a page that stands alone.
 */
fun pageName(page: BookPage): String = page.shotNumber.toString() + (if (page.page == null) "" else page.face.takeIf { it != "S" } ?: "")

/** A kind of page as the review's filters show it: its name, its colour, its sign, and what it means in a sentence. */
private class Kind(val key: String, val label: Int, val role: SkRole, val icon: androidx.compose.ui.graphics.vector.ImageVector, val note: Int)

private val KINDS = listOf(
    Kind(Cut.USUAL, R.string.filter_kind_usual, SkRole.KIND_USUAL, Icons.AutoMirrored.Rounded.Article, R.string.page_how_usual),
    Kind(Cut.SHORT, R.string.filter_kind_short, SkRole.KIND_SHORT, Icons.AutoMirrored.Rounded.ShortText, R.string.page_how_short),
    Kind(Cut.EMPTY, R.string.filter_kind_empty, SkRole.KIND_EMPTY, Icons.Rounded.CheckBoxOutlineBlank, R.string.page_how_empty),
    Kind(Cut.COLOUR, R.string.filter_kind_colour, SkRole.KIND_COLOUR, Icons.Rounded.Palette, R.string.page_how_colour),
    Kind(Cut.TIGHT, R.string.filter_kind_tight, SkRole.KIND_TIGHT, Icons.Rounded.FitScreen, R.string.page_how_tight),
    Kind(Cut.WHOLE, R.string.filter_kind_whole, SkRole.KIND_WHOLE, Icons.Rounded.CropFree, R.string.page_how_whole),
    Kind(Cut.HAND, R.string.filter_kind_hand, SkRole.KIND_HAND, Icons.Rounded.Crop, R.string.page_how_hand),
    Kind("-", R.string.filter_kind_none, SkRole.KIND_NONE, Icons.Rounded.ErrorOutline, R.string.filter_note_none),
)

/**
 * The head over the grid of pages: the share bar of the kinds of page, the row with what is on — or the pinned filters —,
 * how many pages pass ([found]), and the fold-under with every kind and every mark. What is chosen lives in [Review].
 */
@Composable
private fun PageFilters(book: shiroikuma.sosa.project.Project, pages: List<BookPage>, found: Int, head: FilterHeadState) {
    val byKind = remember(pages) { pages.groupingBy { pageKind(it) }.eachCount() }
    val kind = Review.kind; val only = Review.only
    val states = KINDS.map { FilterState(it.key, stringResource(it.label), SkUi.color(it.role), it.icon, byKind[it.key] ?: 0) }
    val kinds = listOf(FilterItem("all", stringResource(R.string.filter_all), SkUi.color(SkRole.FILTER_ON), count = pages.size, on = kind == null, fixed = true, note = stringResource(R.string.filter_note_all)) { Review.kind = null }) +
        KINDS.filter { (byKind[it.key] ?: 0) > 0 || it.key == kind }.map { k ->
            FilterItem("kind:" + k.key, stringResource(k.label), SkUi.color(k.role), k.icon, byKind[k.key] ?: 0, on = kind == k.key, note = stringResource(k.note)) { Review.kind = if (Review.kind == k.key) null else k.key }
        }
    val marks = listOf(
        Triple(Review.BLURRED, R.string.filter_only_blurred to R.string.filter_note_blurred, SkRole.SHOT_BLURRED to Icons.Rounded.BlurOn),
        Triple(Review.BAD, R.string.filter_only_bad to R.string.filter_note_bad, SkRole.SHOT_BLURRED to Icons.Rounded.ErrorOutline),
        Triple(Review.DOUBTED, R.string.filter_only_doubted to R.string.filter_note_doubted, SkRole.SHOT_BLURRED to Icons.Rounded.QuestionMark),
        Triple(Review.HAND, R.string.filter_only_hand to R.string.filter_note_hand, SkRole.PAGE_HAND to Icons.Rounded.TouchApp),
        Triple(Review.OUT, R.string.filter_only_out to R.string.filter_note_out, SkRole.PAGE_OUT to Icons.Rounded.VisibilityOff),
    ).map { (key, words, look) ->
        val count = remember(pages, book.shots, book.language, key, Processor.read) { pages.count { Review.has(it, key, book) } }
        FilterItem(key, stringResource(words.first), SkUi.color(look.first), look.second, count, on = key in only, note = stringResource(words.second)) { Review.only = if (key in Review.only) Review.only - key else Review.only + key }
    }
    val groups = listOf(
        FilterGroup("kind", stringResource(R.string.filter_group_kind), SkUi.color(SkRole.KIND_USUAL), Icons.Rounded.Category, kinds),
        FilterGroup("only", stringResource(R.string.filter_group_only), SkUi.color(SkRole.PAGE_HAND), Icons.Rounded.FilterList, marks),
    )
    val tokens = kinds.filter { it.on && !it.fixed } + marks.filter { it.on }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        FilterRow(head, tokens, groups, found, pages.size, onClear = { Review.clear() })
        // the bar of the kinds' shares says nothing by itself: it shows with the filters that explain it
        if (head.open) FilterShareBar(states, kind, { Review.kind = it })
        if (head.open) FilterFoldUnder(head, groups, onClear = { Review.clear() }, modifier = Modifier.padding(bottom = 6.dp))
    }
}

/** What kind of page it is, for picking out all of a kind: how it was cut, or that it was not made. */
fun pageKind(page: BookPage): String = page.page?.let { if (it.error.isNotEmpty() || it.file.isEmpty()) "-" else it.how } ?: "-"

/**
 * One page in the grid of pages: its picture, the shot it came from, and how it was cut. Framed in the warning's colour where
 * it was not made or its shot is blurred; dimmed and struck where it is left out of the book; marked where it was corrected by hand.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PageCell(page: BookPage, number: Int, blurred: Boolean, bad: Boolean, picked: Boolean, shown: Boolean, onClick: () -> Unit, onLongClick: () -> Unit, spine: Int = Facing.OUT, lone: Boolean = false, waits: Boolean = false, menu: @Composable () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    val file = page.file
    val picture by produceState<ImageBitmap?>(null, file?.path, file?.lastModified()) {
        value = if (file == null) null else withContext(Dispatchers.IO) { Pictures.whole(file, 360)?.asImageBitmap() }
    }
    val failed = file == null
    val warn = failed || blurred || bad
    val note = SkUi.size(SkSize.NOTE_SIZE).sp
    Box(
        Modifier.aspectRatio(0.72f).clip(shape).background(SkUi.color(if (picked) SkRole.SELECTED_GROUND else SkRole.SHOT_GROUND))
            // a page that waits for the page it is paired with wears the pair's colour over everything else
            .border(if (waits) 5.dp else if (lone && !picked && !shown) 4.dp else if (warn || picked || shown) 2.5.dp else 1.dp, SkUi.color(if (waits) SkRole.PAGE_PAIR else if (picked) SkRole.MARK_ON else if (shown) SkRole.PAGE_AT else if (lone) SkRole.PAGE_PAIR else if (warn) SkRole.SHOT_BLURRED else SkRole.SHOT_FRAME), shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        menu()
        picture?.let { Image(it, null, Modifier.fillMaxSize().padding(3.dp).alpha(if (page.out) 0.3f else 1f), contentScale = ContentScale.Fit) }
        // the bar at the spine: where the other page of its pair lies
        Spine(spine)
        if (page.out) Icon(Icons.Rounded.Block, stringResource(R.string.page_mark_out), tint = SkUi.color(SkRole.PAGE_OUT), modifier = Modifier.align(Alignment.Center).fillMaxSize(0.5f))
        if (picked) Icon(Icons.Rounded.CheckCircle, null, tint = SkUi.color(SkRole.MARK_ON), modifier = Modifier.align(if (blurred || bad) Alignment.BottomStart else Alignment.TopEnd).padding(3.dp).size(22.dp).clip(CircleShape).background(SkUi.color(SkRole.SHOT_GROUND)))
        else if (page.fix?.shaped == true) Icon(Icons.Rounded.Crop, stringResource(R.string.page_mark_hand), tint = SkUi.color(SkRole.PAGE_HAND),
            modifier = Modifier.align(if (blurred || bad) Alignment.BottomStart else Alignment.TopEnd).padding(3.dp).size(22.dp).clip(RoundedCornerShape(4.dp)).background(SkUi.color(SkRole.SHOT_GROUND)).padding(2.dp))
        // a page cut as the book's pages usually are says nothing of it: the words would lie over its foot on nearly every cell
        val usual = page.page?.let { it.done && it.error.isEmpty() && it.file.isNotEmpty() && it.how == Cut.USUAL && !it.leftOut } == true
        if (!usual) Text(
            pageHow(page), color = SkUi.color(if (failed) SkRole.SHOT_BLURRED else SkRole.SHOT_SHARP), fontSize = note,
            modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp).clip(RoundedCornerShape(4.dp)).background(SkUi.color(SkRole.SHOT_GROUND)).padding(horizontal = 4.dp),
        )
        // A page of a blurred shot says so, as its shot does in the grid of shots; so does a page that reads badly.
        if (blurred || bad) Text(
            stringResource(if (blurred) R.string.shot_blurred_mark else R.string.page_bad_mark), color = SkUi.color(SkRole.SHOT_GROUND), fontSize = note, fontWeight = FontWeight.Black,
            modifier = Modifier.align(Alignment.TopCenter).padding(3.dp).clip(RoundedCornerShape(4.dp)).background(SkUi.color(SkRole.SHOT_BLURRED)).padding(horizontal = 5.dp),
        )
        // the page's place in the book, and under it, smaller, the shot and the side it came from (白い熊, 2026-12-23)
        // — over the warning's banner, at its right, where there is one: the banner hid it (白い熊, 2026-12-23)
        Column(Modifier.align(if (blurred || bad) Alignment.TopEnd else Alignment.TopStart).padding(3.dp).clip(RoundedCornerShape(4.dp)).background(SkUi.color(SkRole.SHOT_GROUND)).padding(horizontal = 4.dp)) {
            // the two lines stand close, and the box ends clear of the second (白い熊, 2026-12-23: +000 had it small and on the box's edge)
            Text(number.toString(), color = SkUi.color(SkRole.SHOT_NUMBER), fontSize = note, lineHeight = note * 1.1f, fontWeight = FontWeight.Bold)
            Text(pageName(page), color = SkUi.color(SkRole.SHOT_NUMBER), fontSize = note * 0.85f, lineHeight = note * 1.0f, modifier = Modifier.padding(bottom = 3.dp))
        }
    }
}

/** The warning before a book goes: what goes with it, and that it is for ever. */
@Composable
internal fun DeleteDialog(book: Project, onDismiss: () -> Unit, onDelete: () -> Unit) {
    SkDialog(
        onDismiss = onDismiss, title = stringResource(R.string.book_delete), icon = Icons.Rounded.DeleteForever,
        iconTint = SkUi.color(SkRole.PILL_DESTRUCTIVE), warns = true,
        buttons = {
            SkPill(stringResource(R.string.sk_cancel), onClick = onDismiss)
            SkPill(stringResource(R.string.book_delete_confirm), main = true, destructive = true, onClick = onDelete)
        },
    ) {
        Text(stringResource(R.string.book_delete_ask, book.name, book.shots.size))
    }
}
