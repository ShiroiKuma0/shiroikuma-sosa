package shiroikuma.sosa.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shiroikuma.sosa.R
import shiroikuma.sosa.sk.SkDialog
import shiroikuma.sosa.sk.SkPill
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkSize
import shiroikuma.sosa.sk.SkTextField
import shiroikuma.sosa.sk.SkUi
import shiroikuma.sosa.work.Importer
import shiroikuma.sosa.work.Processor

/**
 * A PDF taken in as a new book: the file is read, then what it is — its name, its pages — is shown with the title and the
 * author the book is to have; then the pages are taken in, one by one; then the book is opened.
 */
@Composable
fun ImportDialog() {
    val context = LocalContext.current
    val end = Importer.outcome
    if (end != null) {
        val failed = end.error.isNotEmpty()
        // the new book is opened; nothing is left to run in it
        fun leave() { val book = end.book; Importer.close(context); if (book != null) Processor.openBook = book }
        SkDialog(
            onDismiss = { leave() }, wide = true, warns = failed,
            title = stringResource(if (failed) R.string.import_failed else if (end.stopped) R.string.process_stopped else R.string.process_finished),
            icon = if (failed) Icons.Rounded.ErrorOutline else if (end.stopped) Icons.Rounded.Stop else Icons.Rounded.CheckCircle,
            iconTint = if (failed || end.stopped) null else SkUi.color(SkRole.SHOT_SHARP),
            buttons = { SkPill(stringResource(R.string.sk_ok), main = true) { leave() } },
        ) {
            if (end.name.isNotEmpty()) { Text(end.name, fontWeight = FontWeight.Bold, fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, maxLines = 2, overflow = TextOverflow.Ellipsis); Spacer(Modifier.height(10.dp)) }
            when {
                end.error == Importer.LOCKED -> Text(stringResource(R.string.import_locked))
                end.error == Importer.UNREADABLE -> Text(stringResource(R.string.import_unreadable))
                failed -> Text(end.error, color = SkUi.color(SkRole.TEXT_UNSET), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp)
                end.stopped -> Text(stringResource(R.string.import_stopped))
                // whether the book is the file's own pictures, or pages drawn from it
                end.drawn == 0 -> Text(stringResource(R.string.import_result_exact, end.pages), fontWeight = FontWeight.Bold)
                else -> Text(stringResource(R.string.import_result_drawn, end.pages, end.pages - end.drawn, end.drawn), fontWeight = FontWeight.Bold)
            }
            // the text that came with the pages is kept, and nothing of it is read again
            if (!failed && !end.stopped && end.texts > 0) Text(stringResource(R.string.import_result_text, end.texts))
        }
        return
    }
    if (Importer.reading) {
        SkDialog(
            onDismiss = {}, title = stringResource(R.string.book_import), icon = Icons.Rounded.PictureAsPdf, iconTint = SkUi.color(SkRole.ICON_SHARE),
            buttons = { SkPill(stringResource(R.string.sk_cancel), enabled = !Importer.stopping) { Importer.stop() } },
        ) { Text(stringResource(R.string.import_reading)) }
        return
    }
    if (Importer.writing) {
        // the screen stays on while the pages are taken in: the work lives with the app
        val view = LocalView.current
        DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
        SkDialog(
            onDismiss = {}, wide = true, title = stringResource(R.string.import_writing_title), icon = Icons.Rounded.PictureAsPdf, iconTint = SkUi.color(SkRole.ICON_SHARE),
            buttons = { SkPill(stringResource(R.string.book_process_stop), icon = Icons.Rounded.Stop, destructive = true, enabled = !Importer.stopping) { Importer.stop() } },
        ) {
            // the pages take most of the way; putting the book together, the rest
            val pages = if (Importer.total > 0) Importer.done.toFloat() / Importer.total else 0f
            Bar(if (Importer.finishing) 0.85f + 0.15f * Processor.fraction else 0.85f * pages, running = true, eased = false)
            Spacer(Modifier.height(10.dp))
            Text(
                if (Importer.finishing) stringResource(R.string.import_finishing) else stringResource(R.string.export_writing, minOf(Importer.done + 1, Importer.total), Importer.total),
                fontWeight = FontWeight.Bold,
            )
        }
        return
    }
    val offer = Importer.offer ?: return
    var title by remember(offer) { mutableStateOf(offer.title) }
    var author by remember(offer) { mutableStateOf(offer.author) }
    SkDialog(
        onDismiss = { Importer.close(context) }, wide = true, title = stringResource(R.string.book_import), icon = Icons.Rounded.PictureAsPdf, iconTint = SkUi.color(SkRole.ICON_SHARE),
        buttons = {
            SkPill(stringResource(R.string.sk_cancel)) { Importer.close(context) }
            SkPill(stringResource(R.string.import_start), main = true) { Importer.start(context, title, author) }
        },
    ) {
        Text(offer.name, fontWeight = FontWeight.Bold, fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(stringResource(R.string.export_pages, offer.pages), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp)
        Spacer(Modifier.height(10.dp))
        SkTextField(title, { title = it.take(200) }, singleLine = true, hint = stringResource(R.string.book_name_hint))
        Spacer(Modifier.height(8.dp))
        SkTextField(author, { author = it.take(200) }, singleLine = true, hint = stringResource(R.string.export_author))
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.import_note), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp)
    }
}
