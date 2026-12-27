package shiroikuma.sosa.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.Description
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.zIndex
import shiroikuma.sosa.sk.SkMenu
import shiroikuma.sosa.sk.SkMenuItem
import shiroikuma.sosa.work.Exporter
import shiroikuma.sosa.work.Processor
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asImageBitmap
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import shiroikuma.sosa.R
import shiroikuma.sosa.capture.ShotWriter
import shiroikuma.sosa.project.Project
import shiroikuma.sosa.project.ProjectStore
import shiroikuma.sosa.sk.SkDialog
import shiroikuma.sosa.sk.SkPill
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkSize
import shiroikuma.sosa.sk.SkTextField
import shiroikuma.sosa.sk.SkUi
import shiroikuma.sosa.sk.skCardFrame
import shiroikuma.sosa.sk.skIconSize

/**
 * The app's first screen: the books being scanned and the way to a new one. A new book comes in on top; held and carried, a
 * book takes another place; held and let go, it shows its menu. From the menu books are picked out; while any is, a tap picks,
 * and the menu deletes all of them.
 */
@Composable
fun BooksScreen(onOpen: (String) -> Unit, onOpenUi: () -> Unit) {
    var naming by remember { mutableStateOf(false) }
    val books = ProjectStore.all()
    // A book that is held and carried — up and down only —, and the book it lies over. Let go there, it takes that book's place.
    val list = rememberLazyListState()
    var carried by remember { mutableStateOf<String?>(null) }
    var carry by remember { mutableStateOf(0f) }
    var over by remember { mutableStateOf<String?>(null) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf<String?>(null) }
    var details by remember { mutableStateOf<String?>(null) }
    details?.let { d -> DetailsDialog(d) { details = null } }
    var deleting by remember { mutableStateOf<String?>(null) }
    // The books picked out, by their ids; while any is, a tap picks and the row of the selection shows.
    var selected by remember { mutableStateOf(emptySet<String>()) }
    val chosen = books.filter { it.id in selected }
    val selecting = chosen.isNotEmpty()
    var deletingMany by remember { mutableStateOf<Set<String>?>(null) }
    BackHandler(enabled = selecting) { selected = emptySet() }
    // a book whose pages are being made or written out is neither exported nor deleted meanwhile
    fun busy(book: Project) = Processor.running == book.id || (Exporter.writing && Exporter.book == book.id)
    // What can be done with the picked books: the menu behind “Actions” in the line of the selection, and under a held book.
    val selectedMenu: @Composable androidx.compose.foundation.layout.ColumnScope.(() -> Unit) -> Unit = { close ->
        SkMenuItem(stringResource(R.string.shots_select_all), { close(); selected = books.map { it.id }.toSet() }, icon = Icons.Rounded.SelectAll, tint = SkRole.ICON_CONTACT)
        SkMenuItem(stringResource(R.string.shots_select_none), { close(); selected = emptySet() }, icon = Icons.Rounded.Close)
        shiroikuma.sosa.sk.SkMenuDivider()
        SkMenuItem(stringResource(R.string.books_delete_selected, chosen.size), { close(); deletingMany = chosen.map { it.id }.toSet() }, icon = Icons.Rounded.DeleteForever, destructive = true, opens = true, enabled = chosen.none { busy(it) })
    }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val open by rememberUpdatedState(onOpen)
    fun under(id: String): String? {
        val rows = list.layoutInfo.visibleItemsInfo
        val me = rows.firstOrNull { it.key == id } ?: return null
        val y = me.offset + me.size / 2f + carry
        return rows.firstOrNull { it.key != id && y >= it.offset && y < it.offset + it.size }?.key as? String
    }
    fun drop(id: String) {
        val to = over
        carried = null; over = null; carry = 0f
        val ids = ProjectStore.all().map { it.id }; val from = ids.indexOf(id); val at = ids.indexOf(to)
        if (to == null || from < 0 || at < 0) return
        // carried down it goes behind the book it was let go over, carried up before it
        ProjectStore.place(id, if (at > from) ids.getOrNull(at + 1) else to)
    }
    Column(Modifier.fillMaxSize().background(SkUi.color(SkRole.GROUND))) {
        TopBar(stringResource(R.string.app_name), null, appIcon = true) {
            SkPill(stringResource(R.string.sk_ui_title), opens = true, icon = Icons.Rounded.Palette, iconTint = SkUi.color(SkRole.BOOK_UI_ICON), onClick = onOpenUi)
        }
        // A book begins empty, or with the pages of a PDF.
        val context = androidx.compose.ui.platform.LocalContext.current
        val busy = stringResource(R.string.import_busy)
        val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null && !shiroikuma.sosa.work.Importer.take(context, uri)) shiroikuma.sosa.sk.SkToast.show(busy)
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SkPill(stringResource(R.string.book_new), main = true, icon = Icons.Rounded.Add, iconTint = SkUi.color(SkRole.BOOK_NEW_ICON), enabled = ProjectStore.available) { naming = true }
            SkPill(stringResource(R.string.book_import), opens = true, icon = Icons.Rounded.PictureAsPdf, iconTint = SkUi.color(SkRole.ICON_SHARE), enabled = ProjectStore.available) { pick.launch(arrayOf("application/pdf")) }
        }
        val note = when {
            !ProjectStore.available -> stringResource(R.string.storage_missing)
            books.isEmpty() -> stringResource(R.string.books_empty)
            else -> null
        }
        if (books.isNotEmpty()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Fact(Icons.AutoMirrored.Rounded.MenuBook, SkRole.BOOK_ICON, stringResource(R.string.books_total, books.size, remember(books) { books.sumOf { Processor.count(it) } }), SkRole.TEXT_NOTE)
                // the room all books take together, once every one is measured
                if (books.all { it.id in ProjectStore.sizes }) {
                    Spacer(Modifier.width(14.dp))
                    Fact(Icons.Rounded.Storage, SkRole.BOOK_SIZE, shiroikuma.sosa.sk.SkBackup.humanSize(books.sumOf { ProjectStore.sizes[it.id] ?: 0L }), SkRole.TEXT_NOTE)
                }
            }
        }
        if (selecting) SelectionBar(stringResource(R.string.books_selected, chosen.size), { selected = emptySet() }) { close -> selectedMenu(close) }
        if (note != null) {
            Text(note, color = SkUi.color(if (ProjectStore.available) SkRole.TEXT_NOTE else SkRole.TEXT_UNSET), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        }
        LazyColumn(Modifier.fillMaxSize(), state = list, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            items(books, key = { it.id }) { book ->
                // A tap opens the book. Held and let go, it shows its menu; held and carried, it is moved — the phone ticks when it comes loose.
                Box(Modifier.zIndex(if (carried == book.id) 1f else 0f).pointerInput(book.id) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        var held = false; var up: androidx.compose.ui.input.pointer.PointerInputChange? = null
                        try { withTimeout(viewConfiguration.longPressTimeoutMillis) { up = waitForUpOrCancellation() } }
                        catch (e: androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException) { held = true }
                        if (!held) {
                            up?.let { it.consume(); if (selected.isNotEmpty()) selected = if (book.id in selected) selected - book.id else selected + book.id else open(book.id) }
                            return@awaitEachGesture
                        }
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        carried = book.id; carry = 0f; over = null
                        var far = 0f
                        val ended = drag(down.id) { change ->
                            carry += change.positionChange().y; far = maxOf(far, kotlin.math.abs(carry)); over = under(book.id)
                            change.consume()
                        }
                        if (ended && far >= viewConfiguration.touchSlop) drop(book.id)
                        else { carried = null; over = null; carry = 0f; if (ended) menuFor = book.id }
                    }
                }) {
                    Box(Modifier.graphicsLayer { if (carried == book.id) { translationY = carry; scaleX = 1.02f; scaleY = 1.02f; alpha = 0.88f } }) { BookRow(book, into = over == book.id, picked = book.id in selected) }
                    SkMenu(menuFor == book.id, { menuFor = null }) {
                        // While books are picked out the menu acts on all of them.
                        if (selecting) { selectedMenu { menuFor = null }; return@SkMenu }
                        val busy = busy(book)
                        val pages = remember(book.pages, book.shots, book.fixes) { Processor.pages(book).any { it.file != null && !it.out } }
                        SkMenuItem(stringResource(R.string.book_open), { menuFor = null; open(book.id) }, icon = Icons.Rounded.Visibility, opens = true)
                        SkMenuItem(stringResource(R.string.shot_select), { menuFor = null; selected = setOf(book.id) }, icon = Icons.Rounded.CheckCircle, tint = SkRole.ICON_CONTACT)
                        SkMenuItem(stringResource(R.string.book_rename), { menuFor = null; renaming = book.id }, icon = Icons.Rounded.Edit, tint = SkRole.ICON_CONTACT, opens = true)
                        SkMenuItem(stringResource(R.string.book_details), { menuFor = null; details = book.id }, icon = Icons.Rounded.Sell, tint = SkRole.ICON_CONTACT, opens = true)
                        SkMenuItem(stringResource(R.string.book_export), { menuFor = null; Exporter.open(book.id) }, icon = Icons.Rounded.PictureAsPdf, tint = SkRole.ICON_SHARE, opens = true, enabled = !busy && pages)
                        SkMenuItem(stringResource(R.string.book_to_top), { menuFor = null; ProjectStore.place(book.id, books.firstOrNull()?.id) }, icon = Icons.Rounded.VerticalAlignTop, tint = SkRole.ICON_SHARE, enabled = books.firstOrNull()?.id != book.id)
                        SkMenuItem(stringResource(R.string.book_to_end), { menuFor = null; ProjectStore.place(book.id, null) }, icon = Icons.Rounded.VerticalAlignBottom, tint = SkRole.ICON_SHARE, enabled = books.lastOrNull()?.id != book.id)
                        SkMenuItem(stringResource(R.string.book_delete), { menuFor = null; deleting = book.id }, icon = Icons.Rounded.DeleteForever, destructive = true, opens = true, enabled = !busy)
                    }
                }
            }
        }
    }
    renaming?.let { id ->
        val book = ProjectStore.get(id)
        if (book == null) renaming = null
        else NameDialog(stringResource(R.string.book_rename), book.name, stringResource(R.string.book_rename_done), onDismiss = { renaming = null }) { name ->
            renaming = null
            if (name.isNotBlank()) ProjectStore.update(id) { it.copy(name = name.trim()) }
        }
    }
    deleting?.let { id ->
        val book = ProjectStore.get(id)
        if (book == null) deleting = null else DeleteDialog(book, onDismiss = { deleting = null }) { deleting = null; ProjectStore.delete(id) }
    }
    deletingMany?.let { ids ->
        val going = books.filter { it.id in ids }
        if (going.isEmpty()) deletingMany = null
        else SkDialog(
            onDismiss = { deletingMany = null }, title = stringResource(R.string.books_delete_title), icon = Icons.Rounded.DeleteForever,
            iconTint = SkUi.color(SkRole.PILL_DESTRUCTIVE), warns = true,
            buttons = {
                SkPill(stringResource(R.string.sk_cancel)) { deletingMany = null }
                SkPill(stringResource(R.string.book_delete_confirm), main = true, destructive = true) {
                    deletingMany = null; selected = emptySet()
                    // a book that came into work since it was picked stays
                    going.filter { !busy(it) }.forEach { ProjectStore.delete(it.id) }
                }
            },
        ) {
            Text(stringResource(R.string.books_delete_ask, going.size, going.sumOf { it.shots.size }))
            Spacer(Modifier.height(8.dp))
            // the books by name, so that it is plain which ones go
            Text(going.joinToString("\n") { it.name }, color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, maxLines = 12, overflow = TextOverflow.Ellipsis)
        }
    }
    if (naming) {
        NameDialog(stringResource(R.string.book_new), "", stringResource(R.string.book_create), onDismiss = { naming = false }) { name ->
            naming = false
            ProjectStore.create(name)?.let { onOpen(it.id) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookRow(book: Project, into: Boolean, picked: Boolean) {
    val shape = RoundedCornerShape(SkUi.dp(SkSize.CARD_RADIUS))
    val label = SkUi.size(SkSize.LABEL_SIZE).sp
    val note = SkUi.size(SkSize.NOTE_SIZE).sp
    val blurred = remember(book.shots, SkUi.size(SkSize.BLUR_SHARE), SkUi.size(SkSize.BLUR_EDGE)) {
        val median = book.medianSharpness
        book.shots.count { book.blurred(it, SkUi.size(SkSize.BLUR_SHARE), median, SkUi.size(SkSize.BLUR_EDGE)) }
    }
    // The book's face is its first page as it stands now, with what was set for it by hand; while no page is made, its first
    // shot; a book without one shows the book icon.
    val first = book.shots.firstOrNull()
    val face = remember(book.pages, book.shots, book.fixes, book.rightFirst) { shiroikuma.sosa.work.Processor.pages(book).firstOrNull { it.file != null && !it.out }?.file }
    val made by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, face?.path, face?.lastModified(), book.pages) {
        value = face?.let { f -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Pictures.whole(f, 360)?.asImageBitmap() } }
    }
    // The room the book's data take: measured when the book comes into sight, and again when its shots or pages change or a run on it ends.
    val size = ProjectStore.sizes[book.id]
    androidx.compose.runtime.LaunchedEffect(book.id, book.shots, book.pages, shiroikuma.sosa.work.Processor.running == book.id, ShotWriter.written) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ProjectStore.measure(book.id) }
    }
    val cover = made ?: rememberThumb(first?.let { ProjectStore.thumb(book.id, it) }, ShotWriter.written)
    Row(
        // the book a carried one lies over wears the frame of the place that is meant
        Modifier.fillMaxWidth().clip(shape).background(SkUi.color(if (picked) SkRole.SELECTED_GROUND else SkRole.CARD_GROUND)).skCardFrame(shape)
            .then(if (into) Modifier.border(4.dp, SkUi.color(SkRole.PAGE_AT), shape) else if (picked) Modifier.border(2.5.dp, SkUi.color(SkRole.MARK_ON), shape) else Modifier).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            if (cover != null) {
                Image(cover, null, Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).border(1.5.dp, SkUi.color(SkRole.BOOK_COVER_FRAME), RoundedCornerShape(6.dp)).padding(2.dp), contentScale = ContentScale.Fit)
            } else Icon(Icons.AutoMirrored.Rounded.MenuBook, null, tint = SkUi.color(SkRole.BOOK_ICON), modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(book.name, color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = label, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Fact(Icons.Rounded.Event, SkRole.BOOK_DATE, SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(Date(book.created)), SkRole.LIST_SECONDARY)
                // a book is counted in pages, as the capture screen and the book's own screen count it (白い熊, 2026-12-26)
                Fact(Icons.Rounded.Description, SkRole.BOOK_SHOTS, stringResource(R.string.book_pages, remember(book.pages, book.shots) { shiroikuma.sosa.work.Processor.count(book) }), SkRole.LIST_SECONDARY)
                if (size != null) Fact(Icons.Rounded.Storage, SkRole.BOOK_SIZE, shiroikuma.sosa.sk.SkBackup.humanSize(size), SkRole.LIST_SECONDARY)
                if (blurred > 0) Fact(Icons.Rounded.BlurOn, SkRole.BOOK_BLURRED, stringResource(R.string.book_blurred, blurred), SkRole.BOOK_BLURRED)
            }
        }
        // a picked book wears the mark where the way in is otherwise shown
        if (picked) Icon(Icons.Rounded.CheckCircle, null, tint = SkUi.color(SkRole.MARK_ON), modifier = Modifier.size(skIconSize(label)))
        else Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = SkUi.color(SkRole.LIST_PRIMARY), modifier = Modifier.size(skIconSize(label)))
    }
}

/** One fact of a book: an icon in the colour of what it stands for, and the figure behind it. */
@Composable
private fun Fact(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: SkRole, text: String, ink: SkRole) {
    val note = SkUi.size(SkSize.NOTE_SIZE).sp
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = SkUi.color(tint), modifier = Modifier.size(skIconSize(note)))
        Spacer(Modifier.width(4.dp))
        Text(text, color = SkUi.color(ink), fontSize = note)
    }
}

/** A dialog that asks for a book's title. An empty title is allowed: the book is then named by its time. */
@Composable
fun NameDialog(title: String, initial: String, confirm: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    SkDialog(
        onDismiss = onDismiss, title = title, icon = Icons.AutoMirrored.Rounded.MenuBook,
        buttons = {
            SkPill(stringResource(R.string.sk_cancel), onClick = onDismiss)
            SkPill(confirm, main = true) { onDone(name) }
        },
    ) {
        SkTextField(name, { name = it }, singleLine = true, hint = stringResource(R.string.book_name_hint))
    }
}
