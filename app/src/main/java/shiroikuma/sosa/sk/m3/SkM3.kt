package shiroikuma.sosa.sk.m3

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shiroikuma.sosa.sk.SK_DISABLED
import shiroikuma.sosa.sk.SkDialog
import shiroikuma.sosa.sk.SkMenu
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkSize
import shiroikuma.sosa.sk.SkSwitch
import shiroikuma.sosa.sk.SkUi
import shiroikuma.sosa.sk.skPillFrame
import shiroikuma.sosa.sk.skPillShape

// The theme's widgets under Material's names and parameters. A screen imports these in place of
// androidx.compose.material3's, so that code written the Material way is drawn black and yellow
// without a filled button, a stock switch or a bare-text button slipping in.

/** Set inside a dialog's confirm slot: the button there is the main pill of its block. */
private val LocalSkMain = compositionLocalOf { false }

@Composable
private fun PillButton(onClick: () -> Unit, modifier: Modifier, enabled: Boolean, main: Boolean, content: @Composable RowScope.() -> Unit) {
    val shape = skPillShape()
    val ink = SkUi.color(SkRole.PILL_TEXT)
    Row(
        modifier.alpha(if (enabled) 1f else SK_DISABLED).clip(shape).background(SkUi.color(SkRole.PILL_GROUND))
            .skPillFrame(main, SkUi.color(SkRole.PILL_FRAME), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 38.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides ink,
            LocalTextStyle provides MaterialTheme.typography.labelLarge.copy(
                color = ink, fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, fontWeight = if (main) FontWeight.Bold else FontWeight.Normal,
            ),
        ) { content() }
    }
}

/** Material's filled button: here the main pill of its block (thick frame, bold), never filled. */
@Composable
fun Button(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    PillButton(onClick, modifier, enabled, main = true, content = content)

/** Material's outlined button: a regular pill. */
@Composable
fun OutlinedButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    PillButton(onClick, modifier, enabled, main = LocalSkMain.current, content = content)

/** Material's bare-text button: a regular pill, and the main one in a dialog's confirm slot. */
@Composable
fun TextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    PillButton(onClick, modifier, enabled, main = LocalSkMain.current, content = content)

@Composable
fun Switch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) =
    SkSwitch(checked, onCheckedChange, modifier, enabled)

/** A selection mark, not a switch: Material's check box, in its own roles and never filled. */
@Composable
fun Checkbox(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val on = SkUi.color(SkRole.MARK_ON)
    val off = SkUi.color(SkRole.MARK_OFF)
    androidx.compose.material3.Checkbox(
        checked = checked, onCheckedChange = onCheckedChange, modifier = modifier, enabled = enabled,
        colors = CheckboxDefaults.colors(
            checkedColor = Color.Transparent, uncheckedColor = off, checkmarkColor = on,
            disabledCheckedColor = Color.Transparent, disabledUncheckedColor = off.copy(alpha = SK_DISABLED),
        ).copy(checkedBorderColor = on, uncheckedBorderColor = off),
    )
}

/** A selection mark: Material's radio button, in its own roles. */
@Composable
fun RadioButton(selected: Boolean, onClick: (() -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val on = SkUi.color(SkRole.MARK_ON)
    val off = SkUi.color(SkRole.MARK_OFF)
    androidx.compose.material3.RadioButton(
        selected = selected, onClick = onClick, modifier = modifier, enabled = enabled,
        colors = RadioButtonDefaults.colors(
            selectedColor = on, unselectedColor = off,
            disabledSelectedColor = on.copy(alpha = SK_DISABLED), disabledUnselectedColor = off.copy(alpha = SK_DISABLED),
        ),
    )
}

/**
 * Material's filter chip: a selection control, not an action — an outlined pill, never filled.
 * Chosen: the thick frame and a bold label in its own role; not chosen: the thin frame and a
 * normal label in the dimmer one, so that the choice reads at a glance.
 */
@Composable
fun FilterChip(
    selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, leadingIcon: @Composable (() -> Unit)? = null,
) {
    val shape = skPillShape()
    val ink = SkUi.color(if (selected) SkRole.CHIP_ON else SkRole.CHIP_OFF)
    Row(
        modifier.alpha(if (enabled) 1f else SK_DISABLED).clip(shape).background(SkUi.color(SkRole.CHIP_GROUND))
            .skPillFrame(selected, ink, shape)
            .clickable(enabled = enabled, role = Role.Tab, onClick = onClick)
            .defaultMinSize(minHeight = 32.dp).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides ink,
            LocalTextStyle provides MaterialTheme.typography.labelLarge.copy(
                color = ink, fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            ),
        ) {
            if (leadingIcon != null) { leadingIcon(); Spacer(Modifier.width(6.dp)) }
            label()
        }
    }
}

@Composable
fun Slider(
    value: Float, onValueChange: (Float) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f, steps: Int = 0, onValueChangeFinished: (() -> Unit)? = null,
) {
    val active = SkUi.color(SkRole.SLIDER_ACTIVE)
    val track = SkUi.color(SkRole.SLIDER_TRACK)
    androidx.compose.material3.Slider(
        value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled,
        valueRange = valueRange, steps = steps, onValueChangeFinished = onValueChangeFinished,
        colors = SliderDefaults.colors(
            thumbColor = active, activeTrackColor = active, inactiveTrackColor = track,
            activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent,
        ),
    )
}

/** Material's alert dialog: the theme's panel, with every button a pill and the confirm one the main. */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
) {
    SkDialog(
        onDismiss = onDismissRequest,
        buttons = {
            dismissButton?.invoke()
            CompositionLocalProvider(LocalSkMain provides true) { confirmButton() }
        },
    ) {
        if (icon != null || title != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    CompositionLocalProvider(LocalContentColor provides SkUi.color(SkRole.DIALOG_TITLE)) { icon() }
                    Spacer(Modifier.width(10.dp))
                }
                if (title != null) CompositionLocalProvider(
                    LocalContentColor provides SkUi.color(SkRole.DIALOG_TITLE),
                    LocalTextStyle provides MaterialTheme.typography.titleLarge.copy(
                        color = SkUi.color(SkRole.DIALOG_TITLE), fontSize = SkUi.size(SkSize.HEADING_SIZE).sp,
                        fontWeight = FontWeight(SkUi.size(SkSize.HEADING_WEIGHT)),
                    ),
                ) { title() }
            }
            Spacer(Modifier.height(12.dp))
        }
        text?.invoke()
    }
}

/** Material's drop-down menu, in the menu's roles. */
@Composable
fun DropdownMenu(expanded: Boolean, onDismissRequest: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    SkMenu(expanded, onDismissRequest, modifier, content)

/**
 * A row of a menu with Material's slots: a full-width outlined pill with its leading icon inside,
 * 8 dp from the menu's sides and 3 dp from its neighbours. Every pill of a menu is a regular one.
 * Where the row is a label and an icon, SkMenuItem colours the icon by what the row does.
 */
@Composable
fun DropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    val shape = skPillShape()
    val label = SkUi.color(SkRole.MENU_LABEL)
    val width = SkUi.dp(SkSize.MENU_FRAME)
    Box(modifier.fillMaxWidth().background(SkUi.color(SkRole.MENU_GROUND)).padding(horizontal = 8.dp, vertical = 3.dp)) {
        androidx.compose.material3.DropdownMenuItem(
            text = { CompositionLocalProvider(LocalContentColor provides label, LocalTextStyle provides LocalTextStyle.current.copy(color = label)) { text() } },
            onClick = onClick,
            modifier = Modifier.alpha(if (enabled) 1f else SK_DISABLED).clip(shape)
                .then(if (width.value > 0f) Modifier.border(width, SkUi.color(SkRole.MENU_FRAME), shape) else Modifier),
            leadingIcon = leadingIcon, trailingIcon = trailingIcon, enabled = enabled,
            contentPadding = PaddingValues(horizontal = 14.dp),
            colors = MenuDefaults.itemColors(textColor = label, leadingIconColor = label, trailingIconColor = label),
        )
    }
}
