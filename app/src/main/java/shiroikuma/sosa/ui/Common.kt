package shiroikuma.sosa.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.automirrored.rounded.MenuBook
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.alpha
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

/**
 * The title bar of a screen: a round back button where there is a way back, the title — with [note] under it, smaller, and
 * [onTitle] for a tap on the two —, and what the screen adds at the right.
 */
@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, appIcon: Boolean = false, note: String = "", onTitle: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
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
        // under the title what belongs to it — a book's author —, and a tap on the two leads to where they are set
        androidx.compose.foundation.layout.Column(Modifier.weight(1f).then(if (onTitle != null) Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onTitle) else Modifier)) {
            Text(
                title, color = SkUi.color(SkRole.BAR_TOP_TITLE), fontSize = (SkUi.size(SkSize.HEADING_SIZE) + 2).sp,
                fontWeight = FontWeight(SkUi.size(SkSize.HEADING_WEIGHT)), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (note.isNotEmpty()) Text(note, color = SkUi.color(SkRole.BAR_TOP_TITLE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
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

/** A round button with an arrow or another sign, as the title bar's way back is one; dim and without effect while not [enabled]. */
@Composable
fun SignButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Icon(
        icon, label, tint = SkUi.color(SkRole.ICON_BUTTON),
        modifier = Modifier.alpha(if (enabled) 1f else 0.35f).skIconFrame().clip(CircleShape).clickable(enabled = enabled, onClick = onClick).padding(10.dp).size(24.dp),
    )
}

/**
 * The pages of a book that want a look (白い熊, 2026-12-26): those that read badly first, those of a blurred shot second.
 * The two are always there, and in the warning's colour, bold and thickly framed, while there is such a page; with none
 * they stand dim and do nothing. [badOn] and [blurredOn] say that the pages are narrowed to them: a ✕ then takes that off.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun Attention(bad: Int, blurred: Int, modifier: Modifier = Modifier, badOn: Boolean = false, blurredOn: Boolean = false, more: @Composable () -> Unit = {}, onBad: () -> Unit, onBlurred: () -> Unit) {
    // small enough to stand side by side on the folded screen (白い熊, 2026-12-26): in two rows they took the picture's room
    androidx.compose.foundation.layout.FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        WarnPill(stringResource(R.string.attention_bad, bad), androidx.compose.material.icons.Icons.Rounded.ErrorOutline, bad > 0, badOn, onBad)
        WarnPill(stringResource(R.string.attention_blurred, blurred), androidx.compose.material.icons.Icons.Rounded.BlurOn, blurred > 0, blurredOn, onBlurred)
        // what else stands in this row: the pill of the pages in no pair
        more()
    }
}

/** One pill of [Attention]: outlined as every pill, in the warning's colour while there is [any] page of its kind. */
@Composable
private fun WarnPill(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, any: Boolean, on: Boolean, onClick: () -> Unit) {
    val shape = skPillShape()
    val ink = SkUi.color(if (any || on) SkRole.SHOT_BLURRED else SkRole.TEXT_NOTE)
    val size = (SkUi.size(SkSize.LABEL_SIZE) - 4).sp
    Row(
        Modifier.alpha(if (any || on) 1f else 0.6f).clip(shape).background(SkUi.color(SkRole.PILL_GROUND)).skPillFrame(any || on, ink, shape)
            .clickable(enabled = any || on, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(shiroikuma.sosa.sk.skIconSize(size)))
        Spacer(Modifier.width(5.dp))
        Text(label, color = ink, fontSize = size, fontWeight = if (any || on) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
        if (on) {
            Spacer(Modifier.width(6.dp))
            Icon(androidx.compose.material.icons.Icons.Rounded.Close, stringResource(R.string.filter_switch_off), tint = ink, modifier = Modifier.size(shiroikuma.sosa.sk.skIconSize(size)))
        }
    }
}

/**
 * How a page stands among the pages that face each other ([shiroikuma.sosa.project.Facing.joined]), drawn into its cell:
 * a bar on the edge where the other page of its pair lies, so that the two cells join at the spine. A left or right page
 * without the other wears the bar in the warning's colour. Nothing for a page that stands alone.
 */
@Composable
fun androidx.compose.foundation.layout.BoxScope.Spine(state: Int, thick: androidx.compose.ui.unit.Dp = 5.dp) {
    val F = shiroikuma.sosa.project.Facing
    if (state != F.FIRST && state != F.SECOND && state != F.WAITS && state != F.LATE) return
    val end = state == F.FIRST || state == F.WAITS
    Box(Modifier.align(if (end) Alignment.CenterEnd else Alignment.CenterStart).fillMaxHeight().width(thick).background(SkUi.color(if (state > 0) SkRole.PAGE_PAIR else SkRole.SHOT_BLURRED)))
}

/**
 * The pages that are in no pair (白い熊, 2026-12-27): how many there are, and — pressed — a bold frame around each, in the
 * grid as it stands: the pages around them are what such a page is judged by, so nothing is narrowed.
 */
@Composable
fun PairPill(count: Int, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = skPillShape()
    val ink = SkUi.color(SkRole.PAGE_PAIR)
    val size = (SkUi.size(SkSize.LABEL_SIZE) - 4).sp
    Row(
        modifier.clip(shape).background(SkUi.color(SkRole.PILL_GROUND)).skPillFrame(on, ink, shape)
            .clickable(role = androidx.compose.ui.semantics.Role.Switch, onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(androidx.compose.material.icons.Icons.AutoMirrored.Rounded.MenuBook, null, tint = ink, modifier = Modifier.size(shiroikuma.sosa.sk.skIconSize(size)))
        Spacer(Modifier.width(5.dp))
        Text(stringResource(R.string.attention_unpaired, count), color = ink, fontSize = size, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
    }
}

/** One part of [Segments]: what it says, and a sign before it. */
class Segment(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector? = null, val tint: SkRole? = null)

/**
 * One outlined pill of several parts side by side. With [chosen] it is a choice that says every way it can stand — the part
 * that is chosen bold and in a frame of its own, the others dim; without, each part is a button of its own. Never filled.
 */
@Composable
fun Segments(parts: List<Segment>, modifier: Modifier = Modifier, chosen: Int = -1, onChoose: (Int) -> Unit) {
    val shape = skPillShape()
    val size = SkUi.size(SkSize.LABEL_SIZE).sp
    Row(
        modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min).clip(shape).background(SkUi.color(SkRole.PILL_GROUND)).skPillFrame(false, SkUi.color(SkRole.PILL_FRAME), shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        parts.forEachIndexed { i, part ->
            val mine = i == chosen
            // between two parts of which neither is the chosen one, a line
            if (i > 0 && chosen != i && chosen != i - 1) Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 8.dp).background(SkUi.color(SkRole.PILL_FRAME)))
            Row(
                Modifier.weight(1f, fill = false).clip(shape).then(if (mine) Modifier.skPillFrame(true, SkUi.color(SkRole.PILL_FRAME), shape) else Modifier)
                    .clickable(role = androidx.compose.ui.semantics.Role.Button) { onChoose(i) }.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (part.icon != null) {
                    Icon(part.icon, null, tint = SkUi.color(part.tint ?: SkRole.PILL_TEXT), modifier = Modifier.size(shiroikuma.sosa.sk.skIconSize(size)))
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    part.label, color = SkUi.color(if (chosen < 0 || mine) SkRole.PILL_TEXT else SkRole.TEXT_NOTE), fontSize = size,
                    fontWeight = if (mine) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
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

    /** The picture in [file] as a small copy with a longer side of at most [longSide], kept for the next asking. Not for the main thread. */
    fun small(file: File, longSide: Int): Bitmap? {
        if (!file.isFile) return null
        val key = file.path + "@" + file.lastModified() + "@" + longSide
        thumbs.get(key)?.let { return it }
        return whole(file, longSide)?.also { thumbs.put(key, it) }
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
