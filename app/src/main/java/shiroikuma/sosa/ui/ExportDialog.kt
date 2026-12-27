package shiroikuma.sosa.ui

import android.graphics.Bitmap
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import shiroikuma.sosa.R
import shiroikuma.sosa.export.Export
import shiroikuma.sosa.project.ProjectStore
import shiroikuma.sosa.sk.ChoiceMark
import shiroikuma.sosa.sk.SkDialog
import shiroikuma.sosa.sk.SkPill
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkSize
import shiroikuma.sosa.sk.SkTextField
import shiroikuma.sosa.sk.SkUi
import shiroikuma.sosa.sk.skPillFrame
import shiroikuma.sosa.sk.skPillShape
import shiroikuma.sosa.work.Exporter
import shiroikuma.sosa.work.Processor
import kotlin.math.roundToInt

/**
 * A book written out as a PDF: first what is wanted — the author, the quality, with a look at a dense page and the size the
 * file comes to —, then the directory in the system's picker, then how far the writing is, and how it ended.
 */
@Composable
fun ExportDialog() {
    val id = Exporter.book ?: return
    val context = LocalContext.current
    val end = Exporter.outcome
    if (end != null) {
        val failed = end.error.isNotEmpty()
        SkDialog(
            onDismiss = { Exporter.close() }, wide = true, warns = failed,
            title = stringResource(if (failed) R.string.export_failed else if (end.stopped) R.string.process_stopped else R.string.process_finished),
            icon = if (failed) Icons.Rounded.ErrorOutline else if (end.stopped) Icons.Rounded.Stop else Icons.Rounded.CheckCircle,
            iconTint = if (failed || end.stopped) null else SkUi.color(SkRole.SHOT_SHARP),
            buttons = { SkPill(stringResource(R.string.sk_ok), main = true) { Exporter.close() } },
        ) {
            Text(end.name, fontWeight = FontWeight.Bold, fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(10.dp))
            when {
                failed -> Text(end.error, color = SkUi.color(SkRole.TEXT_UNSET), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp)
                end.stopped -> Text(stringResource(R.string.export_stopped))
                else -> {
                    Text(end.file)
                    if (end.text.isNotEmpty()) Text(end.text)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.export_result, end.pages, Formatter.formatShortFileSize(context, end.bytes)), fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }
    val book = ProjectStore.get(id)
    if (book == null) { androidx.compose.runtime.LaunchedEffect(Unit) { Exporter.close() }; return }
    if (Exporter.writing) {
        // the screen stays on while the file is written: the writing lives with the app
        val view = LocalView.current
        DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
        SkDialog(
            onDismiss = {}, wide = true, title = stringResource(R.string.export_writing_title), icon = Icons.Rounded.PictureAsPdf, iconTint = SkUi.color(SkRole.ICON_SHARE),
            buttons = { SkPill(stringResource(R.string.book_process_stop), icon = Icons.Rounded.Stop, destructive = true, enabled = !Exporter.stopping) { Exporter.stop() } },
        ) {
            Text(book.name, fontWeight = FontWeight.Bold, fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(12.dp))
            Bar(if (Exporter.total > 0) Exporter.done.toFloat() / Exporter.total else 0f, running = true, eased = false)
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.export_writing, minOf(Exporter.done + 1, Exporter.total), Exporter.total), fontWeight = FontWeight.Bold)
        }
        return
    }

    val pages = remember(book.pages, book.shots, book.fixes, book.rightFirst) { Exporter.pages(book) }
    val out = remember(book.pages, book.shots, book.fixes) { Exporter.leftOut(book) }
    val due = remember(book.pages, book.shots, book.fixes, book.outlines) { Processor.due(book) }
    var author by remember(id) { mutableStateOf(book.author) }
    val level = book.quality.coerceIn(0, Export.LEVELS.size - 1)
    fun keep() { if (author.trim() != book.author) ProjectStore.update(id) { it.copy(author = author.trim()) } }
    // The name the file is offered under, in the library's form (白い熊, 2026-12-27), and what was typed over it: an emptied
    // field offers the name again.
    val offered = remember(book.name, book.subtitle, author, book.tags, book.tongue, book.language, book.published) { Exporter.offered(context, book.copy(author = author.trim())) }
    var typed by remember(id) { mutableStateOf<String?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree -> if (tree != null) Exporter.start(context, id, tree, typed ?: offered) }
    // the size the file comes to, and the look of a dense page: worked out behind the screen, anew for every quality
    val size by produceState(-2L, id, level, pages.size) { value = -2; value = withContext(Dispatchers.Default) { Exporter.estimate(book, level) { isActive } } }
    val looks by produceState(emptyList<Bitmap>(), id, level, pages.size) { value = withContext(Dispatchers.Default) { Exporter.previews(book, level) } }
    SkDialog(
        onDismiss = { keep(); Exporter.close() }, wide = true, title = stringResource(R.string.export_title), icon = Icons.Rounded.PictureAsPdf, iconTint = SkUi.color(SkRole.ICON_SHARE),
        buttons = {
            SkPill(stringResource(R.string.sk_cancel)) { keep(); Exporter.close() }
            SkPill(stringResource(R.string.export_choose), main = true, opens = true, icon = Icons.Rounded.FolderOpen, enabled = pages.isNotEmpty()) { keep(); pick.launch(Exporter.last(context)) }
        },
    ) {
        Text(book.name, fontWeight = FontWeight.Bold, fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(
            if (pages.isEmpty()) stringResource(R.string.export_none) else if (out > 0) stringResource(R.string.export_pages_out, pages.size, out) else stringResource(R.string.export_pages, pages.size),
            color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp,
        )
        if (due) Text(stringResource(R.string.export_due), color = SkUi.color(SkRole.TEXT_UNSET), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp)
        Spacer(Modifier.height(10.dp))
        SkTextField(author, { author = it.take(200) }, singleLine = true, hint = stringResource(R.string.export_author))
        Text(stringResource(R.string.export_name), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
        SkTextField(typed ?: offered, { typed = it.replace('\n', ' ').take(400).takeIf { t -> t.isNotBlank() } }, hint = stringResource(R.string.export_name))
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.export_quality), fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        val names = listOf(R.string.export_level_0, R.string.export_level_1, R.string.export_level_2, R.string.export_level_3)
        Export.LEVELS.forEachIndexed { i, l ->
            val chosen = i == level
            Row(
                Modifier.fillMaxWidth().clip(skPillShape()).then(if (chosen) Modifier.skPillFrame(true, SkUi.color(SkRole.PILL_FRAME)) else Modifier)
                    .clickable { if (!chosen) ProjectStore.update(id) { it.copy(quality = i) } }.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChoiceMark(chosen)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(names[i]), fontWeight = if (chosen) FontWeight.Bold else null, modifier = Modifier.weight(1f))
                Text(
                    if (l.text <= 0 && l.picture <= 0) stringResource(R.string.export_level_how_none)
                    else if (l.text <= 0) stringResource(R.string.export_level_how_pictures, l.picture.roundToInt())
                    else stringResource(R.string.export_level_how, l.text.roundToInt(), l.picture.roundToInt()),
                    color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        // the text that was read of the pages: over them in the PDF, and beside it as a file
        var layer by remember { mutableStateOf(Exporter.layer(context)) }; var beside by remember { mutableStateOf(Exporter.textFile(context)) }
        val unread = remember(book.pages, book.shots, book.fixes, book.language, Processor.read) { Exporter.unread(book) }
        @Composable fun line(label: Int, on: Boolean, set: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().clickable { set(!on) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(label), modifier = Modifier.weight(1f))
            shiroikuma.sosa.sk.SkSwitch(on, { set(it) }, small = true)
        }
        line(R.string.export_text_layer, layer) { layer = it; Exporter.layer(context, it) }
        line(R.string.export_text_file, beside) { beside = it; Exporter.textFile(context, it) }
        if ((layer || beside) && unread > 0) Text(stringResource(R.string.export_text_unread, unread), color = SkUi.color(SkRole.TEXT_UNSET), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp)
        Spacer(Modifier.height(10.dp))
        // a part of the densest page, as the file will hold it — and of the heaviest colour page, where the book has both
        if (looks.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val shape = RoundedCornerShape(8.dp); val about = stringResource(R.string.export_preview)
            looks.forEach { b ->
                Image(
                    b.asImageBitmap(), about, contentScale = ContentScale.Crop, filterQuality = FilterQuality.None,
                    modifier = Modifier.weight(1f).aspectRatio(2f).clip(shape).border(1.25.dp, SkUi.color(SkRole.DIALOG_FRAME), shape),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            when {
                pages.isEmpty() -> " "
                size == -2L -> stringResource(R.string.export_size_wait)
                size < 0 -> " "
                else -> stringResource(R.string.export_size, Formatter.formatShortFileSize(context, size))
            },
            fontWeight = FontWeight.Bold, modifier = Modifier.alpha(if (size == -2L) 0.7f else 1f),
        )
    }
}
