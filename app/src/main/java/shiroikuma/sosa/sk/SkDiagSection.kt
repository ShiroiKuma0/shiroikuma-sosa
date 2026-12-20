package shiroikuma.sosa.sk

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import shiroikuma.sosa.R
import shiroikuma.sosa.diag.Diag

/** What the UI page's search finds in "Diagnostics": every row of [DiagSection]. */
internal val diagRows = listOf(
    skRow(R.string.sk_diag_capture, R.string.sk_diag_capture_note),
    skRow(R.string.sk_diag_stored),
    skRow(R.string.sk_diag_keep),
    skRow(R.string.sk_diag_export, R.string.sk_diag_export_note),
    skRow(R.string.sk_diag_share, R.string.sk_diag_share_note),
    skRow(R.string.sk_diag_purge, R.string.sk_diag_purge_note),
)

/**
 * Diagnostics: what the app records, what it has recorded, and what is done with it. Every
 * recording has a switch of its own, off by default, in a sub-section by theme above "Recorded
 * data". While one is on, a notice says so and offers "Mark" and "Turn all off".
 */
@Composable
internal fun DiagSection() {
    val context = LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()
    var again by remember { mutableIntStateOf(0) }
    var inventory by remember { mutableStateOf<Diag.Inventory?>(null) }
    var confirmPurge by remember { mutableStateOf(false) }
    LaunchedEffect(again) { inventory = withContext(Dispatchers.IO) { Diag.inventory(app) } }
    // What is past its days goes when the page is left, as it does at every start.
    DisposableEffect(Unit) { onDispose { val days = SkUi.diagKeepDays; thread { Diag.cleanUp(app, days) } } }

    val nothing = stringResource(R.string.sk_diag_nothing)
    val exportFailed = stringResource(R.string.sk_diag_export_failed)
    val noShare = stringResource(R.string.sk_diag_no_share)
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { Diag.exportTo(app, tree) } }.getOrNull()
            SkToast.show(result?.let { context.getString(R.string.sk_diag_exported, it.second, it.first) } ?: exportFailed, long = true)
        }
    }

    // From Android 13 on the notice that goes with a recording has to be allowed.
    val noticePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { shiroikuma.sosa.diag.DiagNotice.update(app) }
    SubHeader(stringResource(R.string.sk_diag_sub_capture))
    ToggleRow(stringResource(R.string.sk_diag_capture), Diag.captureOn, description = stringResource(R.string.sk_diag_capture_note), level = 2, icon = Icons.Rounded.Speed, tint = SkRole.ICON_VIEW) {
        Diag.storeCaptureOn(app, it); again++
        if (it && android.os.Build.VERSION.SDK_INT >= 33 && !shiroikuma.sosa.diag.DiagNotice.allowed(app)) noticePermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    if (Diag.anyOn && !shiroikuma.sosa.diag.DiagNotice.allowed(app)) {
        again.let { }
        Text(stringResource(R.string.sk_diag_notice_refused), color = SkUi.color(SkRole.TEXT_UNSET), fontSize = noteSp(), modifier = Modifier.padding(start = 28.dp, end = 12.dp, bottom = 6.dp))
    }
    SubHeader(stringResource(R.string.sk_diag_sub_data))
    val found = inventory
    val has = found != null && found.files > 0
    ValueRow(
        stringResource(R.string.sk_diag_stored),
        when {
            found == null -> "…"
            !has -> nothing
            else -> stringResource(R.string.sk_diag_stored_value, found.files, SkBackup.humanSize(found.bytes), found.firstDay, found.lastDay)
        },
        level = 2, icon = Icons.Rounded.Storage,
    )
    val everything = stringResource(R.string.sk_diag_keep_all)
    val daysText = stringResource(R.string.sk_diag_keep_days_value)
    NumberRow(
        stringResource(R.string.sk_diag_keep), SkUi.diagKeepDays, 0, 0, SkUi.DIAG_KEEP_MAX, 1,
        text = { if (it == 0) everything else String.format(daysText, it) }, level = 2, icon = Icons.Rounded.Event,
        onReset = { SkUi.storeDiagKeepDays(0) },
    ) { SkUi.storeDiagKeepDays(it) }
    ActionRow(stringResource(R.string.sk_diag_export), Icons.Rounded.SaveAlt, SkRole.ICON_SHARE, description = stringResource(R.string.sk_diag_export_note),
        level = 2, main = true, opens = true, enabled = has) { runCatching { exportPicker.launch(Diag.exportStart()) } }
    ActionRow(stringResource(R.string.sk_diag_share), Icons.Rounded.Share, SkRole.ICON_SHARE, description = stringResource(R.string.sk_diag_share_note),
        level = 2, opens = true, enabled = has) {
        val send = Diag.shareIntent(app)
        if (send == null || runCatching { context.startActivity(Intent.createChooser(send, null)) }.isFailure) SkToast.show(noShare, long = true)
    }
    ActionRow(stringResource(R.string.sk_diag_purge), Icons.Rounded.DeleteForever, description = stringResource(R.string.sk_diag_purge_note),
        level = 2, destructive = true, enabled = has) { confirmPurge = true }

    if (confirmPurge && found != null) {
        SkDialog(
            onDismiss = { confirmPurge = false },
            title = stringResource(R.string.sk_diag_purge),
            icon = Icons.Rounded.DeleteForever, iconTint = SkUi.color(SkRole.PILL_DESTRUCTIVE),
            warns = true,
            buttons = {
                SkPill(stringResource(R.string.sk_cancel)) { confirmPurge = false }
                SkPill(stringResource(R.string.sk_diag_purge_confirm), main = true, destructive = true) {
                    confirmPurge = false
                    scope.launch { withContext(Dispatchers.IO) { Diag.purge(app) }; again++ }
                }
            },
        ) {
            Text(stringResource(R.string.sk_diag_purge_ask, found.files, SkBackup.humanSize(found.bytes)))
            val weekday = java.time.format.DateTimeFormatter.ofPattern("EEE", context.resources.configuration.locales[0])
            found.kinds.forEach { k ->
                val label = stringResource(when (k.kind) { "capture" -> R.string.sk_diag_kind_capture; else -> R.string.sk_diag_kind_other })
                Text(stringResource(R.string.sk_diag_purge_kind, label, k.files, SkBackup.humanSize(k.bytes), k.firstDay, k.lastDay),
                    color = SkUi.color(SkRole.DIALOG_TEXT), fontSize = noteSp(), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                // Every day of the kind with the hours it was written in.
                found.entries.filter { it.kind == k.kind }.forEach { e ->
                    val day = runCatching { java.time.LocalDate.parse(e.day).format(weekday) + " " }.getOrDefault("")
                    Text(day + e.day + "  " + e.span + "  ·  " + SkBackup.humanSize(e.file.length()), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSp(), modifier = Modifier.padding(start = 12.dp))
                }
            }
        }
    }
}
