package shiroikuma.sosa.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shiroikuma.sosa.R
import shiroikuma.sosa.project.ProjectStore
import shiroikuma.sosa.sk.SkDialog
import shiroikuma.sosa.sk.SkPill
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkSize
import shiroikuma.sosa.sk.SkTextField
import shiroikuma.sosa.sk.SkUi
import shiroikuma.sosa.work.Exporter
import shiroikuma.sosa.work.Texts

/**
 * What a book says of itself in its file (白い熊, 2026-12-23): title, author, tags, language, when it was published,
 * the day it came into the library, its publisher — the fields Calibre keeps, written into the exported PDF and read
 * out of one that is taken in (`export.Tags`). The title is the book's name, the author the one the export asks for;
 * the subtitle stands beside the title in the name of the exported file, and behind it in the file's own title.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailsDialog(id: String, onDismiss: () -> Unit) {
    val book = ProjectStore.get(id) ?: run { onDismiss(); return }
    val now = remember(id) { Exporter.tags(book) }
    var title by remember(id) { mutableStateOf(book.name) }
    var subtitle by remember(id) { mutableStateOf(book.subtitle) }
    var author by remember(id) { mutableStateOf(now.author) }
    var tags by remember(id) { mutableStateOf(now.tags) }
    var language by remember(id) { mutableStateOf(now.language) }
    var published by remember(id) { mutableStateOf(now.published) }
    var date by remember(id) { mutableStateOf(now.date) }
    var publisher by remember(id) { mutableStateOf(now.publisher) }
    fun keep() {
        ProjectStore.update(id) {
            it.copy(
                name = title.trim().ifBlank { it.name }, subtitle = subtitle.trim(), author = author.trim(), tags = tags.split(',').map { t -> t.trim() }.filter { t -> t.isNotEmpty() }.joinToString(", "),
                // what only repeats the language the text is read in, or the day the book was begun, is not kept: it follows them
                tongue = language.trim().takeIf { l -> l != (it.language.takeIf { b -> b in Texts.LANGUAGES } ?: "") } ?: "",
                published = published.trim(), added = date.trim().takeIf { d -> d != Exporter.tags(it.copy(added = "")).date } ?: "", publisher = publisher.trim(),
            )
        }
        onDismiss()
    }
    SkDialog(
        onDismiss = onDismiss, wide = true, title = stringResource(R.string.details_title), icon = Icons.Rounded.Sell, iconTint = SkUi.color(SkRole.ICON_CONTACT),
        buttons = {
            SkPill(stringResource(R.string.sk_cancel), onClick = onDismiss)
            SkPill(stringResource(R.string.details_keep), main = true, icon = Icons.Rounded.Check) { keep() }
        },
    ) {
        @Composable fun field(label: Int, value: String, hint: String = "", set: (String) -> Unit) {
            Text(stringResource(label), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
            SkTextField(value, { set(it.take(400)) }, singleLine = true, hint = hint)
        }
        field(R.string.details_name, title, stringResource(R.string.book_name_hint)) { title = it }
        field(R.string.details_subtitle, subtitle, stringResource(R.string.details_subtitle_hint)) { subtitle = it }
        field(R.string.details_author, author, stringResource(R.string.details_author_hint)) { author = it }
        field(R.string.details_tags, tags, stringResource(R.string.details_tags_hint)) { tags = it }
        field(R.string.details_language, language, stringResource(R.string.details_language_hint)) { language = it.take(16) }
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Texts.LANGUAGES.forEach { code -> SkPill(languageName(code), main = language.trim() == code) { language = code } }
        }
        field(R.string.details_published, published, stringResource(R.string.details_day_hint)) { published = it.take(40) }
        field(R.string.details_date, date, stringResource(R.string.details_day_hint)) { date = it.take(40) }
        field(R.string.details_publisher, publisher) { publisher = it }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.details_note), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp)
    }
}
