package shiroikuma.sosa.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shiroikuma.sosa.R
import shiroikuma.sosa.export.BookName
import shiroikuma.sosa.sk.ActionRow
import shiroikuma.sosa.sk.SkDialog
import shiroikuma.sosa.sk.SkPill
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkSize
import shiroikuma.sosa.sk.SkTextField
import shiroikuma.sosa.sk.SkUi
import shiroikuma.sosa.work.Exporter

/** A name as the rules [r] give it, for the book 白い熊 gave as the example of the form. */
private fun example(r: BookName.Rules) = BookName.of("Antická atletika", "Zrození sportu", "Jean-Manuel Roubineau", "cs", "2026", "スポーツ", r)

/**
 * The section of the UI page that says how an exported file is named (白い熊, 2026-12-27): what stands in every name, what
 * stands between a title and its subtitle, and the numbers of the languages — each can be changed, and languages added.
 * Kept with the app's settings, so it travels in Export / Import.
 */
@Composable
fun FileNameSection() {
    val context = LocalContext.current
    var rules by remember { mutableStateOf(Exporter.rules(context)) }
    var editing by remember { mutableStateOf(false) }
    ActionRow(stringResource(R.string.name_rules_row), Icons.Rounded.DriveFileRenameOutline, SkRole.SEC_WORDS,
        description = stringResource(R.string.name_rules_note) + "\n" + stringResource(R.string.name_rules_example, example(rules)), main = true, opens = true) { editing = true }
    if (editing) FileNameDialog(rules, { editing = false }) { rules = it; Exporter.rules(context, it); editing = false }
}

@Composable
private fun FileNameDialog(now: BookName.Rules, onDismiss: () -> Unit, onKeep: (BookName.Rules) -> Unit) {
    var always by remember { mutableStateOf(now.always) }
    var between by remember { mutableStateOf(now.between) }
    var rows by remember { mutableStateOf(now.numbers.map { it.key to it.value }) }
    fun rules() = BookName.Rules(always.trim(), between, linkedMapOf<String, String>().apply { rows.forEach { (code, n) -> if (code.isNotBlank() && n.isNotBlank()) put(code.trim().lowercase(), n.trim()) } })
    SkDialog(
        onDismiss = onDismiss, wide = true, title = stringResource(R.string.sk_ui_sec_filename), icon = Icons.Rounded.DriveFileRenameOutline, iconTint = SkUi.color(SkRole.SEC_WORDS),
        buttons = {
            SkPill(stringResource(R.string.sk_cancel), onClick = onDismiss)
            SkPill(stringResource(R.string.name_rules_defaults)) { always = BookName.ALWAYS; between = BookName.BETWEEN; rows = BookName.NUMBERS.map { it.key to it.value } }
            SkPill(stringResource(R.string.details_keep), main = true, icon = Icons.Rounded.Check) { onKeep(rules()) }
        },
    ) {
        @Composable fun label(text: Int) = Text(stringResource(text), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
        label(R.string.name_rules_always)
        SkTextField(always, { always = it.take(60) }, singleLine = true)
        label(R.string.name_rules_between)
        SkTextField(between, { between = it.take(8) }, singleLine = true)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.name_rules_languages), fontWeight = FontWeight.Bold)
        rows.forEachIndexed { i, (code, number) ->
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                SkTextField(code, { v -> rows = rows.toMutableList().also { it[i] = v.take(16) to number } }, Modifier.weight(1f), singleLine = true, hint = stringResource(R.string.name_rules_code))
                Spacer(Modifier.width(6.dp))
                SkTextField(number, { v -> rows = rows.toMutableList().also { it[i] = code to v.take(16) } }, Modifier.weight(1f), singleLine = true, hint = stringResource(R.string.name_rules_number))
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.Close, stringResource(R.string.name_rules_remove), tint = SkUi.color(SkRole.ICON_BUTTON),
                    modifier = Modifier.clip(CircleShape).clickable { rows = rows.filterIndexed { k, _ -> k != i } }.padding(8.dp).size(22.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        SkPill(stringResource(R.string.name_rules_add), icon = Icons.Rounded.Add) { rows = rows + ("" to "") }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.name_rules_example, example(rules())), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp)
    }
}
