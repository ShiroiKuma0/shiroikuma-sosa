package shiroikuma.sosa.sk

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import shiroikuma.sosa.R
import java.io.File

// The three ways the app asks for a place on the disk: a file to save, a file to open, a directory. Each shows the app's own
// dialog ([SkFileDialog]) where the app may see all files, and Android's picker where that is refused. What is handed over is
// an address in the one or the other form ([SkFiles]). Nothing else in the app may open a picker.

/** The kinds of file the app opens. */
enum class SkFileKind(@StringRes val label: Int, val endings: Set<String>, val mimes: Array<String>) {
    PDF(R.string.sk_files_kind_pdf, setOf("pdf"), arrayOf("application/pdf")),
    BACKUP(R.string.sk_files_kind_backup, setOf("zip"), arrayOf("application/zip", "application/octet-stream")),
    ORG(R.string.sk_files_kind_org, setOf("org"), arrayOf("*/*")),
    PICTURE(R.string.sk_files_kind_picture, setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif"), arrayOf("image/*")),
    FONT(R.string.sk_files_kind_font, setOf("ttf", "otf", "ttc"), arrayOf("font/*", "application/x-font-ttf", "application/x-font-otf", "application/vnd.ms-opentype", "application/octet-stream", "*/*")),
}

/** Asks for a directory, from [start] on, else from where the dialog was used last; [what] says what it is for. */
@Composable
fun rememberDirectoryChoice(what: String, start: () -> Uri?, onPicked: (Uri) -> Unit): () -> Unit {
    var open by remember { mutableStateOf(false) }
    val system = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { if (it != null) onPicked(it) }
    val ask = rememberAccess(own = { open = true }, system = { runCatching { system.launch(SkFiles.begin(start())) } })
    if (open) SkFileDialog(SkFileMode.DIRECTORY, SkFiles.directory(start()), what = what, onDismiss = { open = false }) { dir, _, _ -> open = false; onPicked(Uri.fromFile(dir)) }
    return ask
}

/**
 * Asks where a file is saved, and under which name; [what] says what it is. Handed over are the directory, the name, and
 * whether what is there may be replaced: true only where that was asked and agreed to. [writes] names the files that come of
 * a name, as they will be called.
 */
@Composable
fun rememberSaveChoice(what: String, name: () -> String, start: () -> Uri?, writes: (String) -> List<String>, onPicked: (Uri, String, Boolean) -> Unit): () -> Unit {
    var open by remember { mutableStateOf(false) }
    // Android's picker is asked for the directory alone, since a file may be written beside the one that is saved.
    val system = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { if (it != null) onPicked(it, name(), false) }
    val ask = rememberAccess(own = { open = true }, system = { runCatching { system.launch(SkFiles.begin(start())) } })
    if (open) SkFileDialog(SkFileMode.SAVE, SkFiles.directory(start()), what = what, name = name(), writes = writes, onDismiss = { open = false }) { dir, n, replace -> open = false; onPicked(Uri.fromFile(dir), n.first(), replace) }
    return ask
}

/** Asks for one file of the [kind], from [start] on, else from where the dialog was used last. */
@Composable
fun rememberFileChoice(kind: SkFileKind, start: () -> Uri? = { null }, onPicked: (Uri) -> Unit): () -> Unit {
    var open by remember { mutableStateOf(false) }
    val system = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) onPicked(it) }
    val ask = rememberAccess(own = { open = true }, system = { runCatching { system.launch(kind.mimes) } })
    if (open) SkFileDialog(SkFileMode.OPEN, SkFiles.directory(start()), kind = kind, onDismiss = { open = false }) { dir, n, _ -> open = false; onPicked(Uri.fromFile(File(dir, n.first()))) }
    return ask
}

/**
 * The way to the app's own dialog ([own]). Without the access to all files it is asked for, with a word why; where it is
 * refused — here, or on the system's page — Android's picker comes instead ([system]), now and from then on, until the
 * access is given on the UI page.
 */
@Composable
private fun rememberAccess(own: () -> Unit, system: () -> Unit): () -> Unit {
    val context = LocalContext.current
    var asking by remember { mutableStateOf(false) }
    val toOwn by rememberUpdatedState(own); val toSystem by rememberUpdatedState(system)
    val back = rememberAccessPage { if (it) toOwn() else { SkUi.storeFilesRefused(true); toSystem() } }
    fun refuse() { asking = false; SkUi.storeFilesRefused(true); toSystem() }
    if (asking) SkDialog(
        onDismiss = { asking = false }, wide = true,
        title = stringResource(R.string.sk_files_access), icon = Icons.Rounded.Folder, iconTint = SkUi.color(SkRole.FILE_DIRECTORY),
        buttons = {
            SkPill(stringResource(R.string.sk_files_access_no)) { refuse() }
            SkPill(stringResource(R.string.sk_files_access_yes), main = true, opens = true) { asking = false; if (!back(context)) refuse() }
        },
    ) { Text(stringResource(R.string.sk_files_access_why)) }
    return {
        when {
            SkFiles.allowed -> toOwn()
            !SkFiles.askable || SkUi.filesRefused -> toSystem()
            else -> asking = true
        }
    }
}

/** Whether 白い熊 opened the app: not another app with a file, and not a screen that is only made [anew] while the app runs. */
internal fun startedByHand(anew: Boolean, firstInProcess: Boolean, action: String?): Boolean = if (anew) firstInProcess else action == android.content.Intent.ACTION_MAIN

/**
 * Asks for the access to all files when the app is [started] by hand and does not have it (白い熊, 2026-12-31, for all apps),
 * once a start and again at the next one. Refused, or put off, the app goes on with Android's picker.
 */
@Composable
internal fun SkAccessAtStart(started: Boolean) {
    val context = LocalContext.current
    var asking by remember { mutableStateOf(started && SkFiles.askable && !SkFiles.allowed) }
    val page = rememberAccessPage { SkUi.storeFilesRefused(!it) }
    fun later() { asking = false; SkUi.storeFilesRefused(true) }
    if (asking) SkDialog(
        onDismiss = { later() }, wide = true,
        title = stringResource(R.string.sk_files_access), icon = Icons.Rounded.Folder, iconTint = SkUi.color(SkRole.FILE_DIRECTORY),
        buttons = {
            SkPill(stringResource(R.string.sk_files_access_later)) { later() }
            SkPill(stringResource(R.string.sk_files_access_yes), main = true, opens = true) { asking = false; if (!page(context)) later() }
        },
    ) { Text(stringResource(R.string.sk_files_access_why)) }
}

/**
 * Opens the system's page of the access and tells, once the app is in front again, whether it was given. The page's own
 * answer is not waited for: it says nothing, and may come before the page is even seen.
 */
@Composable
internal fun rememberAccessPage(onBack: (Boolean) -> Unit): (Context) -> Boolean {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val tell by rememberUpdatedState(onBack)
    val away = remember { booleanArrayOf(false, false) } // the page was asked for; the app has left the front since
    DisposableEffect(lifecycle) {
        val watch = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && away[0]) away[1] = true
            if (event == Lifecycle.Event.ON_RESUME && away[0] && away[1]) { away.fill(false); tell(SkFiles.allowed) }
        }
        lifecycle.addObserver(watch)
        onDispose { lifecycle.removeObserver(watch) }
    }
    return { context -> away[0] = true; away[1] = false; SkFiles.openSettings(context).also { if (!it) away.fill(false) } }
}
