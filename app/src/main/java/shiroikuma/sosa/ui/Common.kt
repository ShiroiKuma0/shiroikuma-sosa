package shiroikuma.sosa.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.runtime.setValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import shiroikuma.sosa.R
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkSize
import shiroikuma.sosa.sk.SkUi
import shiroikuma.sosa.sk.skIconFrame
import shiroikuma.sosa.sk.ChoiceMark
import shiroikuma.sosa.sk.SkDialog
import shiroikuma.sosa.sk.SkPill
import shiroikuma.sosa.sk.skPillFrame
import shiroikuma.sosa.sk.skPillShape
import shiroikuma.sosa.work.Texts

/** The title bar of a screen: a round back button where there is a way back, the title, and what the screen adds at the right. */
@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, appIcon: Boolean = false, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().background(SkUi.color(SkRole.BAR_TOP_GROUND)).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.sk_back), tint = SkUi.color(SkRole.ICON_BUTTON),
                modifier = Modifier.skIconFrame().clip(CircleShape).clickable(onClick = onBack).padding(10.dp).size(24.dp),
            )
            Spacer(Modifier.width(6.dp))
        } else Spacer(Modifier.width(8.dp))
        // The app's own launcher icon, in its own colours, read from the installed package.
        if (appIcon) {
            val context = LocalContext.current
            val mark = remember { runCatching { context.packageManager.getApplicationIcon(context.packageName).toBitmap(96, 96).asImageBitmap() }.getOrNull() }
            if (mark != null) {
                Image(mark, null, Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)))
                Spacer(Modifier.width(8.dp))
            }
        }
        Text(
            title, color = SkUi.color(SkRole.BAR_TOP_TITLE), fontSize = (SkUi.size(SkSize.HEADING_SIZE) + 2).sp,
            fontWeight = FontWeight(SkUi.size(SkSize.HEADING_WEIGHT)), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        actions()
    }
}

/**
 * Whether a picture — a page or a shot — has the whole screen: nothing but the picture, the bars of the system hidden too.
 * A tap on the picture, or the round button in its corner, switches it; the way back leaves it first.
 */
object Full {
    var on by androidx.compose.runtime.mutableStateOf(false)
}

/** The round button in the corner of a picture that gives it the whole screen, or takes it back. */
@Composable
fun FullButton(modifier: Modifier = Modifier) {
    Icon(
        if (Full.on) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, stringResource(if (Full.on) R.string.page_full_exit else R.string.page_full), tint = SkUi.color(SkRole.ICON_BUTTON),
        modifier = modifier.padding(8.dp).clip(CircleShape).background(SkUi.color(SkRole.SHOT_GROUND)).skIconFrame().clip(CircleShape).clickable { Full.on = !Full.on }.padding(8.dp).size(24.dp),
    )
}

/** A round button on a picture, as [FullButton] is one: [icon], said as [label]; [on] shows it at work. */
@Composable
fun RoundButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier = Modifier, on: Boolean = false, onClick: () -> Unit) {
    Icon(
        icon, label, tint = SkUi.color(if (on) SkRole.PAGE_HAND else SkRole.ICON_BUTTON),
        modifier = modifier.padding(8.dp).clip(CircleShape).background(SkUi.color(SkRole.SHOT_GROUND)).skIconFrame().clip(CircleShape).clickable(onClick = onClick).padding(8.dp).size(24.dp),
    )
}

/** The small upright copies of the shots, kept in memory up to a fixed size. */
object Pictures {
    private val thumbs = object : LruCache<String, Bitmap>(32 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    /** The small copy in [file]; null while it is not written. Not for the main thread. */
    fun thumb(file: File): Bitmap? {
        if (!file.isFile) return null
        val key = file.path + "@" + file.lastModified()
        thumbs.get(key)?.let { return it }
        return runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull()?.also { thumbs.put(key, it) }
    }

    /** The width and height of the picture in [file], read from its head; 0 × 0 where it cannot be read. */
    fun size(file: File): Pair<Int, Int> {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeFile(file.path, bounds) }
        return maxOf(bounds.outWidth, 0) to maxOf(bounds.outHeight, 0)
    }

    /** The whole picture in [file], reduced by a power of two until its longer side is at most [longSide]. Not for the main thread. */
    fun whole(file: File, longSide: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > longSide) sample *= 2
        BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()
}

/** The small copy in [file] once it is read; [again] makes it look again. */
@Composable
fun rememberThumb(file: File?, again: Any? = null): ImageBitmap? {
    val bitmap by produceState<ImageBitmap?>(null, file?.path, again) {
        value = if (file == null) null else withContext(Dispatchers.IO) { Pictures.thumb(file)?.asImageBitmap() }
    }
    return bitmap
}

/** A sharpness figure as it is shown: whole numbers, "–" while it is not measured. */
fun sharpnessText(value: Double): String = if (value < 0) "–" else Math.round(value).toString()

/** The sharpness of [shot] as it is shown: the steepness of its print's edges in hundredths, or the older figure for a shot from before that measure. */
fun sharpnessText(shot: shiroikuma.sosa.project.Shot): String = when {
    shot.edge >= 0 -> Math.round(shot.edge * 100).toString()
    shot.edge < -1.5 -> "–"
    else -> sharpnessText(shot.sharpness)
}

/**
 * The line above a grid or a list while something is picked out: how many ([count]), the way out of the selection, and
 * “Actions” — the menu of what can be done with all of them, the same one a held item shows ([menu]; it is handed the way
 * to close itself). One line, whatever can be done: a row of a dozen pills in this place took the grid's whole room on
 * the half-open screen (白い熊, 2026-12-20).
 */
@Composable
internal fun SelectionBar(count: String, onClear: () -> Unit, menu: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(count, color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
        Icon(
            androidx.compose.material.icons.Icons.Rounded.Close, androidx.compose.ui.res.stringResource(shiroikuma.sosa.R.string.shots_select_none), tint = SkUi.color(SkRole.ICON_BUTTON),
            modifier = Modifier.skIconFrame().clip(CircleShape).clickable(onClick = onClear).padding(10.dp).size(24.dp),
        )
        Box {
            shiroikuma.sosa.sk.SkPill(androidx.compose.ui.res.stringResource(shiroikuma.sosa.R.string.selection_actions), main = true, opens = true, icon = androidx.compose.material.icons.Icons.Rounded.MoreVert) { open = true }
            shiroikuma.sosa.sk.SkMenu(open, { open = false }) { menu { open = false } }
        }
    }
}

/** The name of a language of the pages' text, by its code in [Texts]; the empty code is named by [unset]. */
@Composable
fun languageName(code: String, unset: Int = R.string.language_auto): String = stringResource(when (code) {
    "ja" -> R.string.language_ja; "en" -> R.string.language_en; "cs" -> R.string.language_cs; "ru" -> R.string.language_ru; "de" -> R.string.language_de
    Texts.NONE -> R.string.language_none
    else -> unset
})

/**
 * The language of a book's text, or of single pages: what the pages say themselves ([unset] names that choice — "Automatic"
 * for a book, "As the book" for a page), one of the languages, or "No text" for what is not read at all. [note] says under
 * the title what the choice is for.
 */
@Composable
internal fun LanguageDialog(title: String, current: String?, unset: Int, note: String, onDismiss: () -> Unit, onChoose: (String) -> Unit) {
    SkDialog(
        onDismiss = onDismiss, title = title, icon = androidx.compose.material.icons.Icons.Rounded.Translate, iconTint = SkUi.color(SkRole.ICON_MESSAGE),
        buttons = { SkPill(stringResource(R.string.sk_cancel), onClick = onDismiss) },
    ) {
        Text(note, color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp)
        Spacer(Modifier.size(8.dp))
        (listOf("") + Texts.LANGUAGES + Texts.NONE).forEach { code ->
            val chosen = code == current
            Row(
                Modifier.fillMaxWidth().clip(skPillShape()).then(if (chosen) Modifier.skPillFrame(true, SkUi.color(SkRole.PILL_FRAME)) else Modifier)
                    .clickable { onChoose(code) }.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChoiceMark(chosen)
                Spacer(Modifier.width(10.dp))
                Text(languageName(code, unset), fontWeight = if (chosen) FontWeight.Bold else null)
            }
        }
    }
}
