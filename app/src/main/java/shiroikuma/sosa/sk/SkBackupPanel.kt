package shiroikuma.sosa.sk

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import shiroikuma.sosa.R

/** The result of an export or an import, as the dialog over the panel shows it. */
private class Outcome(val title: String, val message: String, val success: Boolean, val restart: Boolean = false)

/** A line of the import's end — "\n" and [head] — with [names] under it, the first twelve; nothing without a name. */
private fun named(head: String, names: List<String>): String =
    if (names.isEmpty()) "" else "\n\n" + head + names.take(12).joinToString("") { "\n· $it" } + if (names.size > 12) "\n· …" else ""

/** The newest backup in the set directory, looked up again whenever [again] changes. */
@Composable
internal fun newestBackup(again: Int = 0): Pair<String, Long>? {
    val context = LocalContext.current
    var newest by remember { mutableStateOf<Pair<String, Long>?>(null) }
    val dir = SkUi.exportDir
    LaunchedEffect(dir, again) {
        newest = if (dir.isBlank()) null else withContext(Dispatchers.IO) { SkBackup.newest(context, Uri.parse(dir)) }
    }
    return newest
}

/** Opens the system's directory picker and keeps the directory chosen there. */
@Composable
internal fun rememberDirectoryPicker(): () -> Unit {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) runCatching { SkBackup.keep(context, uri) }
    }
    return { runCatching { picker.launch(SkUi.exportDir.takeIf { it.isNotBlank() }?.let(Uri::parse)) } }
}

/**
 * The backup directory as its own tappable box: its frame and its words in the warning's red
 * until a directory is set, in the theme's colours once one is.
 */
@Composable
internal fun DirectoryBox(modifier: Modifier = Modifier, onPick: () -> Unit) {
    val unset = SkUi.exportDir.isBlank()
    val shape = RoundedCornerShape(SkUi.dp(SkSize.CARD_RADIUS).coerceAtMost(16.dp))
    val edge = SkUi.color(if (unset) SkRole.TEXT_UNSET else SkRole.PILL_FRAME)
    Row(
        modifier.fillMaxWidth().clip(shape).border(2.dp, edge, shape).clickable(role = Role.Button, onClick = onPick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(Icons.Rounded.Storage, edge)
        Column {
            Text(stringResource(R.string.sk_backup_dir_label), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSp())
            Text(
                if (unset) stringResource(R.string.sk_backup_dir_unset) else SkBackup.directoryName(SkUi.exportDir),
                color = SkUi.color(if (unset) SkRole.TEXT_UNSET else SkRole.TEXT_BODY),
                fontSize = labelSp(), fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
internal fun NewestBackupNote(newest: Pair<String, Long>?, modifier: Modifier = Modifier) {
    if (SkUi.exportDir.isBlank()) return
    Text(
        newest?.let { stringResource(R.string.sk_backup_newest, it.first, SkBackup.stamp(it.second)) } ?: stringResource(R.string.sk_backup_none_yet),
        color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSp(), modifier = modifier,
    )
}

/**
 * The Export / Import panel: the backup directory, the newest backup found there, what to take,
 * and Cancel, Import, Export. The result is acknowledged in a dialog over the panel: a success
 * closes the panel with it ([onFinished]), a failure leaves the panel open to be corrected.
 */
@Composable
fun SkBackupPanel(onDismiss: () -> Unit, onFinished: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ticked = remember { mutableStateMapOf<SkBackup.Cat, Boolean>().apply { SkBackup.Cat.entries.forEach { put(it, it.onByDefault) } } }
    var outcome by remember { mutableStateOf<Outcome?>(null) }
    var busy by remember { mutableStateOf(false) }
    // Whether an import takes a book that is here already in beside it, as a copy; otherwise such a book is left out.
    var copies by remember { mutableStateOf(false) }
    var written by remember { mutableStateOf(0) }
    val newest = newestBackup(written)
    val pickDirectory = rememberDirectoryPicker()
    fun selected() = ticked.filterValues { it }.keys.toSet()
    // What the parts that are files hold, so that it is plain what a backup with the books weighs.
    val sizes = remember { mutableStateMapOf<SkBackup.Cat, Long>() }
    LaunchedEffect(written) {
        SkBackup.Cat.entries.filter { it.files }.forEach { cat -> sizes[cat] = withContext(Dispatchers.IO) { SkBackup.size(context, cat) } }
    }
    // A book whose shots are being written, whose pages are being made, or that is written out or taken in, is not carried meanwhile.
    fun booksBusy() = shiroikuma.sosa.work.Processor.running != null || shiroikuma.sosa.work.Exporter.writing ||
        shiroikuma.sosa.work.Importer.reading || shiroikuma.sosa.work.Importer.writing
    fun withBooks(take: Set<SkBackup.Cat>) = SkBackup.Cat.BOOKS in take || SkBackup.Cat.MADE in take
    if (busy) {
        val view = androidx.compose.ui.platform.LocalView.current
        androidx.compose.runtime.DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
    }
    fun failed(title: Int, message: String) { outcome = Outcome(context.getString(title), message, success = false) }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val take = selected()
        busy = true
        scope.launch {
            val restored = runCatching {
                val pending = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)!!.use { SkBackup.read(context, it, take, copies) } }
                pending.apply(context)
            }.onFailure { shiroikuma.sosa.diag.Diag.note(context, "import of a backup failed: $it") }.getOrNull()
            busy = false
            outcome = when {
                restored == null -> Outcome(context.getString(R.string.sk_backup_import_failed), context.getString(R.string.sk_backup_not_readable), success = false)
                restored.categories == 0 -> Outcome(context.getString(R.string.sk_backup_import_failed), context.getString(R.string.sk_backup_nothing_in_file), success = false)
                else -> Outcome(
                    context.getString(R.string.sk_backup_import_finished),
                    context.getString(R.string.sk_backup_import_message, restored.categories) +
                        // the books by their titles: which came in, and which are here already and were left
                        named(context.getString(R.string.sk_backup_books_added, restored.added.size), restored.added) +
                        named(context.getString(R.string.sk_backup_books_left, restored.left.size), restored.left) +
                        "\n\n" + context.getString(R.string.sk_backup_restart_note),
                    success = true, restart = true,
                )
            }
        }
    }

    SkDialog(
        onDismiss = { if (!busy) onDismiss() },
        title = stringResource(R.string.sk_ui_sec_backup),
        icon = Icons.Rounded.ImportExport, iconTint = SkUi.color(SkRole.SEC_REACH),
        wide = true,
        buttons = {
            SkPill(stringResource(R.string.sk_cancel), enabled = !busy, onClick = onDismiss)
            SkPill(stringResource(R.string.sk_backup_import), enabled = !busy) {
                if (selected().isEmpty()) failed(R.string.sk_backup_import_failed, context.getString(R.string.sk_backup_no_categories))
                else if (withBooks(selected()) && booksBusy()) failed(R.string.sk_backup_import_failed, context.getString(R.string.sk_backup_books_busy))
                else runCatching { importPicker.launch(arrayOf("application/zip", "application/octet-stream")) }
            }
            SkPill(stringResource(R.string.sk_backup_export), main = true, enabled = !busy) {
                val take = selected()
                val dir = SkUi.exportDir
                when {
                    take.isEmpty() -> failed(R.string.sk_backup_export_failed, context.getString(R.string.sk_backup_no_categories))
                    dir.isBlank() -> failed(R.string.sk_backup_export_failed, context.getString(R.string.sk_backup_no_dir))
                    withBooks(take) && booksBusy() -> failed(R.string.sk_backup_export_failed, context.getString(R.string.sk_backup_books_busy))
                    else -> {
                        busy = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { runCatching { SkBackup.exportToTree(context, Uri.parse(dir), take) }.onFailure { shiroikuma.sosa.diag.Diag.note(context, "export of a backup failed: $it") } }
                            busy = false
                            written++
                            outcome = result.getOrNull()?.let {
                                Outcome(
                                    context.getString(R.string.sk_backup_export_finished),
                                    it.name + "\n" + context.getString(R.string.sk_backup_export_message, SkBackup.humanSize(it.bytes), it.categories),
                                    success = true,
                                )
                            } ?: Outcome(context.getString(R.string.sk_backup_export_failed), context.getString(R.string.sk_backup_dir_not_writable), success = false)
                        }
                    }
                }
            }
        },
    ) {
        Text(stringResource(R.string.sk_backup_intro), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSp())
        Spacer(Modifier.height(8.dp))
        DirectoryBox(onPick = pickDirectory)
        NewestBackupNote(newest, Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(8.dp))
        SkDivider()
        SkBackup.Cat.entries.forEach { cat ->
            val on = ticked[cat] == true
            Row(
                Modifier.fillMaxWidth().toggleable(on, enabled = !busy, role = Role.Checkbox, onValueChange = {
                    ticked[cat] = it
                    // the made pages only ever go with their books
                    if (cat == SkBackup.Cat.MADE && it) ticked[SkBackup.Cat.BOOKS] = true
                    if (cat == SkBackup.Cat.BOOKS && !it) ticked[SkBackup.Cat.MADE] = false
                }).padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (cat) {
                    SkBackup.Cat.UI -> RowIcon(Icons.Rounded.Palette, SkUi.color(SkRole.SEC_BASE))
                    SkBackup.Cat.APP -> RowIcon(Icons.Rounded.Schedule, SkUi.color(SkRole.ICON_VIEW))
                    SkBackup.Cat.FONTS -> RowIcon(Icons.Rounded.FontDownload, SkUi.color(SkRole.SEC_WORDS))
                    SkBackup.Cat.BOOKS -> RowIcon(Icons.AutoMirrored.Rounded.MenuBook, SkUi.color(SkRole.BOOK_ICON))
                    SkBackup.Cat.MADE -> RowIcon(Icons.Rounded.Description, SkUi.color(SkRole.ICON_SHARE))
                }
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(stringResource(cat.label), color = SkUi.color(SkRole.DIALOG_TEXT), fontSize = labelSp())
                    sizes[cat]?.let { Text(SkBackup.humanSize(it), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSp()) }
                }
                // A list to pick several from carries selection marks, not switches.
                shiroikuma.sosa.sk.m3.Checkbox(on, null)
            }
        }
        SkDivider()
        if (ticked[SkBackup.Cat.BOOKS] == true) {
            Row(
                Modifier.fillMaxWidth().toggleable(copies, enabled = !busy, role = Role.Switch, onValueChange = { copies = it }).padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RowIcon(Icons.Rounded.ContentCopy, SkUi.color(SkRole.ICON_CONTACT))
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(stringResource(R.string.sk_backup_copies), color = SkUi.color(SkRole.DIALOG_TEXT), fontSize = labelSp())
                    Text(stringResource(R.string.sk_backup_copies_note), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSp())
                }
                SkSwitch(copies, null)
            }
            SkDivider()
        }
        // how far a backup with books has come
        if (busy && SkBackup.done > 0) Text(
            SkBackup.humanSize(SkBackup.done) + if (SkBackup.total > 0) " / " + SkBackup.humanSize(SkBackup.total) else "",
            color = SkUi.color(SkRole.DIALOG_TEXT), fontSize = labelSp(), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp),
        )
        Text(stringResource(R.string.sk_backup_left_out), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSp(), modifier = Modifier.padding(top = 6.dp))
    }

    outcome?.let { o ->
        val acknowledge = { outcome = null; if (o.success) onFinished() }
        SkDialog(
            onDismiss = acknowledge,
            title = o.title,
            icon = if (o.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            iconTint = SkUi.color(if (o.success) SkRole.ICON_CALL else SkRole.TEXT_UNSET),
            warns = !o.success,
            buttons = {
                if (o.restart) {
                    SkPill(stringResource(R.string.sk_backup_later), onClick = acknowledge)
                    SkPill(stringResource(R.string.sk_backup_restart_now), main = true) { SkBackup.restart(context) }
                } else {
                    SkPill(stringResource(R.string.sk_ok), main = true, onClick = acknowledge)
                }
            },
        ) { Text(o.message) }
    }
}
