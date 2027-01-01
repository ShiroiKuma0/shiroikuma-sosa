package shiroikuma.sosa.sk

import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import shiroikuma.sosa.R
import shiroikuma.sosa.sk.m3.Slider

/** The colour picker of [role]. The colour is applied while a slider moves, so the page behind shows it at once; Cancel puts back what was there. */
@Composable
internal fun SkColorDialog(role: SkRole, onDismiss: () -> Unit) {
    val wasSet = remember { SkUi.isSet(role) }
    val before = remember { SkUi.argb(role) }
    SkColorPicker(
        stringResource(role.label), before, default = role.default,
        onChange = { SkUi.setColor(role, it) },
        onCancel = { if (wasSet) SkUi.setColor(role, before) else SkUi.resetColor(role); onDismiss() },
    ) { if (it == role.default) SkUi.resetColor(role); onDismiss() }
}

/**
 * Asks for a colour, beginning with [start]. At the top the [preview], which follows every movement and stays in sight; then
 * the [swatches], or the colours chosen before (one tap takes one); the sliders — red, green, blue and, with [alpha], how
 * solid it is —; and the colour as a number, to be read or written. All of them follow each other. With a [default] there is
 * a pill that goes back to it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SkColorPicker(title: String, start: Int, default: Int? = null, alpha: Boolean = true, swatches: List<Int>? = null, preview: @Composable (Int) -> Unit = { ColorSample(it) }, onChange: (Int) -> Unit = {}, onCancel: () -> Unit, onPicked: (Int) -> Unit) {
    var argb by remember { mutableIntStateOf(start) }
    fun apply(v: Int) { argb = v; onChange(v) }
    SkDialog(
        onDismiss = onCancel,
        title = title,
        icon = Icons.Rounded.Palette,
        wide = true,
        pinned = { preview(argb); Spacer(Modifier.height(12.dp)) },
        buttons = {
            if (default != null) SkPill(stringResource(R.string.sk_ui_reset_default), icon = Icons.Rounded.RestartAlt, iconTint = SkUi.color(SkRole.ICON_CALL)) { apply(default) }
            SkPill(stringResource(R.string.sk_cancel)) { onCancel() }
            SkPill(stringResource(R.string.sk_ok), main = true) { SkUi.rememberColor(argb); onPicked(argb) }
        },
    ) {
        // The colours chosen before, newest first; the two primaries stand in until there are some.
        val colours = stringResource(R.string.sk_share_color)
        val recent = swatches ?: SkUi.recentColors.ifEmpty { listOf(Sk.YELLOW, Sk.BLACK) }
        if (swatches == null) {
            Text(stringResource(R.string.sk_ui_color_recent), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSp())
            Spacer(Modifier.height(4.dp))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            recent.forEachIndexed { i, c -> SkSwatch(Color(c), 34.dp, Modifier.selectable(c == argb, role = Role.RadioButton) { apply(c) }.semantics { contentDescription = "$colours ${i + 1}" }, chosen = c == argb) }
        }
        Spacer(Modifier.height(8.dp))
        Channel(stringResource(R.string.sk_ui_color_red), (argb shr 16) and 0xFF) { apply((argb and 0xFF00FFFF.toInt()) or (it shl 16)) }
        Channel(stringResource(R.string.sk_ui_color_green), (argb shr 8) and 0xFF) { apply((argb and 0xFFFF00FF.toInt()) or (it shl 8)) }
        Channel(stringResource(R.string.sk_ui_color_blue), argb and 0xFF) { apply((argb and 0xFFFFFF00.toInt()) or it) }
        if (alpha) Channel(stringResource(R.string.sk_ui_color_alpha), (argb ushr 24) and 0xFF) { apply((argb and 0x00FFFFFF) or (it shl 24)) }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SkSwatch(Color(argb), 34.dp)
            Spacer(Modifier.width(8.dp))
            HexField(argb, alpha) { apply(it) }
        }
    }
}

/** The colour as a ground, as a frame and as text, on the page's ground. */
@Composable
private fun ColorSample(argb: Int) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(SkUi.color(SkRole.GROUND)).border(1.25.dp, SkUi.color(SkRole.DIALOG_FRAME), shape).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(56.dp, 40.dp).clip(RoundedCornerShape(8.dp)).background(Color(argb)))
        Box(Modifier.size(56.dp, 40.dp).clip(RoundedCornerShape(8.dp)).border(3.dp, Color(argb), RoundedCornerShape(8.dp)))
        Column {
            Text(stringResource(R.string.sk_ui_color_sample), color = Color(argb), fontSize = labelSp(), fontWeight = FontWeight.Bold)
            Text(skHex(argb), color = Color(argb), fontSize = noteSp(), fontFamily = FontFamily.Monospace)
        }
    }
}

/** A colour written as #RRGGBB, or with [alpha] also as #AARRGGBB; null while it is not one. */
internal fun skReadHex(text: String, alpha: Boolean): Int? {
    val digits = text.trim().removePrefix("#")
    if (digits.any { it !in '0'..'9' && it.lowercaseChar() !in 'a'..'f' }) return null
    return when (digits.length) { 6 -> digits.toLong(16).toInt() or 0xFF000000.toInt(); 8 -> if (alpha) digits.toLong(16).toInt() else null; else -> null }
}

/** The number of the colour. What is being typed stays as it is, and counts as soon as it is a colour; any other change is written into it. */
@Composable
private fun HexField(argb: Int, alpha: Boolean, onChange: (Int) -> Unit) {
    fun written(v: Int) = if (alpha) skHex(v) else "#" + skHex(v).takeLast(6)
    var text by remember { mutableStateOf(written(argb)) }
    LaunchedEffect(argb) { if (skReadHex(text, alpha) != argb) text = written(argb) }
    val hint = if (alpha) "#AARRGGBB" else "#RRGGBB"
    SkTextField(text, { typed -> text = typed.trim().take(9); skReadHex(text, alpha)?.takeIf { it != argb }?.let(onChange) }, singleLine = true, hint = hint)
}

@Composable
private fun Channel(name: String, value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, color = SkUi.color(SkRole.DIALOG_TEXT), fontSize = noteSp(), modifier = Modifier.width(64.dp), maxLines = 1)
        Slider(value = value.toFloat(), onValueChange = { onChange(Math.round(it).coerceIn(0, 255)) }, valueRange = 0f..255f, modifier = Modifier.weight(1f).height(34.dp))
        Text("$value", color = SkUi.color(SkRole.DIALOG_TEXT), fontSize = noteSp(), fontFamily = FontFamily.Monospace, modifier = Modifier.width(36.dp).padding(start = 6.dp))
    }
}

/** The mark of a single-choice row: a ring, with a dot and in the "on" colour on the chosen one. */
@Composable
fun ChoiceMark(selected: Boolean) {
    val color = SkUi.color(if (selected) SkRole.MARK_ON else SkRole.MARK_OFF)
    Box(Modifier.size(20.dp).border(2.dp, color, CircleShape), contentAlignment = Alignment.Center) {
        if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(color))
    }
}

/**
 * The font picker of [font]: every font's name and a sample line drawn in the font itself, the
 * fonts imported from files among them, and a pill that imports another one.
 */
@Composable
internal fun SkFontDialog(font: SkFont, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val revision = SkUi.fontRevision
    val fonts = remember(revision) { SkFonts.all(context) }
    val current = SkUi.font(font)
    // A failed import is said inside the dialog: a message of the page behind would be hidden by it.
    var failed by remember { mutableStateOf(false) }
    val import = rememberFileChoice(SkFileKind.FONT) { uri ->
        val id = SkFonts.import(context, uri)
        failed = id == null
        if (id != null) { SkUi.fontsChanged(); SkUi.setFont(font, id) }
    }
    SkDialog(
        onDismiss = onDismiss,
        title = stringResource(font.label),
        icon = Icons.Rounded.TextFields,
        wide = true,
        buttons = { SkPill(stringResource(R.string.sk_ui_close), main = true, onClick = onDismiss) },
    ) {
        SkPill(stringResource(R.string.sk_ui_font_import), opens = true, icon = Icons.Rounded.FileOpen, iconTint = SkUi.color(SkRole.ICON_SHARE)) {
            import()
        }
        Text(stringResource(R.string.sk_ui_font_import_note), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSp(), modifier = Modifier.padding(top = 3.dp, bottom = if (failed) 2.dp else 8.dp))
        if (failed) Text(stringResource(R.string.sk_ui_font_import_failed), color = SkUi.color(SkRole.TEXT_UNSET), fontSize = noteSp(), modifier = Modifier.padding(bottom = 8.dp))
        fonts.forEachIndexed { i, id ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(SkUi.color(SkRole.LIST_DIVIDER)))
            val family = remember(id, revision) { SkFonts.family(context, id) }
            Row(
                Modifier.fillMaxWidth().clickable { SkUi.setFont(font, id) }.padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChoiceMark(id == current)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(SkFonts.label(context, id), color = SkUi.color(SkRole.DIALOG_TEXT), fontSize = labelSp(), fontFamily = family,
                        fontWeight = if (id == current) FontWeight.Bold else null, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.sk_ui_font_sample), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSp(), fontFamily = family, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (SkFonts.isImported(id)) {
                    Icon(Icons.Rounded.Delete, stringResource(R.string.sk_ui_font_remove), tint = SkUi.color(SkRole.ICON_DELETE),
                        modifier = Modifier.skIconFrame().clip(CircleShape).clickable {
                            SkFont.entries.forEach { f -> if (SkUi.font(f) == id) SkUi.setFont(f, SkFonts.SYSTEM) }
                            SkFonts.delete(context, id); SkUi.fontsChanged()
                        }.padding(6.dp).size(22.dp))
                }
            }
        }
    }
}

/**
 * The language picker: 日本語 and English as two pills on top, which never scroll, and under them
 * a framed box that scrolls, with "System default" first and the other languages by their own name.
 */
@Composable
internal fun SkLanguageDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val current = remember { SkLanguage.tag(context) }
    val pinned = remember { SkLanguage.pinned(context) }
    val boxed = remember { SkLanguage.boxed(context) }
    fun choose(tag: String) {
        onDismiss()
        if (tag != current) (context as? Activity)?.let { SkLanguage.set(it, tag) }
    }
    SkDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.sk_ui_sec_language),
        icon = Icons.Rounded.Language,
        iconTint = SkUi.color(SkRole.SEC_WORDS),
        wide = true,
        pinned = {
            pinned.forEach { e ->
                LanguageLine(e, e.tag == current, framed = true) { choose(e.tag) }
                Spacer(Modifier.height(6.dp))
            }
        },
        buttons = { SkPill(stringResource(R.string.sk_cancel), onClick = onDismiss) },
    ) {
        val shape = RoundedCornerShape(12.dp)
        Column(
            Modifier.fillMaxWidth().heightIn(max = 300.dp).clip(shape).border(1.25.dp, SkUi.color(SkRole.DIALOG_FRAME), shape)
                .verticalScroll(rememberScrollState()).padding(6.dp),
        ) {
            val system = current.isEmpty()
            Row(
                Modifier.fillMaxWidth().clip(skPillShape()).then(if (system) Modifier.skPillFrame(true, SkUi.color(SkRole.PILL_FRAME)) else Modifier)
                    .clickable { choose("") }.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChoiceMark(system)
                Spacer(Modifier.width(10.dp))
                Image(painterResource(R.drawable.sk_flag_globe), null, Modifier.size(26.dp))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.sk_ui_lang_system), color = SkUi.color(SkRole.DIALOG_TEXT), fontSize = labelSp(), fontWeight = if (system) FontWeight.Bold else null)
            }
            boxed.forEachIndexed { i, e ->
                val selected = e.tag == current
                val previous = if (i == 0) system else boxed[i - 1].tag == current
                // No hairline directly above or below the pill of the current language.
                if (!selected && !previous) Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp).height(1.dp).background(SkUi.color(SkRole.LIST_DIVIDER)))
                LanguageLine(e, selected, framed = selected) { choose(e.tag) }
            }
        }
    }
}

/** One language: the mark, the flag, the name in its own language over its country, and the tag at the right. */
@Composable
private fun LanguageLine(e: SkLanguage.Entry, selected: Boolean, framed: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(skPillShape())
            .then(if (framed) Modifier.skPillFrame(selected, SkUi.color(SkRole.PILL_FRAME)) else Modifier)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChoiceMark(selected)
        Spacer(Modifier.width(10.dp))
        Image(painterResource(e.flag), null, Modifier.size(26.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(e.name, color = SkUi.color(SkRole.DIALOG_TEXT), fontSize = labelSp(), fontWeight = if (selected) FontWeight.Bold else null, maxLines = 1)
            if (e.country.isNotEmpty()) Text(e.country, color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSp(), maxLines = 1)
        }
        Text(e.shownTag, color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSp(), fontFamily = FontFamily.Monospace)
    }
}
