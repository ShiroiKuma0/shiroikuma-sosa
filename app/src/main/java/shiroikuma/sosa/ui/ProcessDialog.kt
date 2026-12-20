package shiroikuma.sosa.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import shiroikuma.sosa.R
import shiroikuma.sosa.project.ProjectStore
import shiroikuma.sosa.sk.SkDialog
import shiroikuma.sosa.sk.SkPill
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkSize
import shiroikuma.sosa.sk.SkUi
import shiroikuma.sosa.work.PagesService
import shiroikuma.sosa.work.Processor
import java.io.File

/**
 * The making of a book's pages, as a dialog: the pages as they come out, how far the work is, and how long it has
 * taken and will take. "Stop" ends the work after the shot in hand; "Hide" takes the dialog away while the work goes
 * on under its notification, which leads back here. At the end it says so and has one button.
 */
@Composable
fun ProcessDialog() {
    if (!Processor.shown) return
    val end = Processor.outcome
    val id = Processor.running ?: end?.book ?: return
    val context = LocalContext.current
    if (end != null) {
        LaunchedEffect(end) { PagesService.seen(context) }
        val failed = end.error.isNotEmpty()
        SkDialog(
            onDismiss = { Processor.acknowledge() }, wide = true, warns = failed,
            title = stringResource(if (failed) R.string.process_failed_title else if (end.stopped) R.string.process_stopped else R.string.process_finished),
            icon = if (failed) Icons.Rounded.ErrorOutline else if (end.stopped) Icons.Rounded.Stop else Icons.Rounded.CheckCircle,
            iconTint = if (failed || end.stopped) null else SkUi.color(SkRole.SHOT_SHARP),
            buttons = { SkPill(stringResource(R.string.sk_ok), main = true) { Processor.acknowledge() } },
        ) {
            Text(end.name, fontWeight = FontWeight.Bold, fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(12.dp))
            Strip(Processor.latest, running = false)
            Spacer(Modifier.height(12.dp))
            Bar(if (failed || end.stopped) Processor.fraction else 1f, running = false)
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.process_result, end.pages, end.notMade, PagesService.clock(end.seconds)))
            if (failed) { Spacer(Modifier.height(6.dp)); Text(end.error, color = SkUi.color(SkRole.TEXT_UNSET), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp) }
        }
        return
    }
    val name = ProjectStore.get(id)?.name ?: ""
    val seconds by produceState(0L, Processor.began) { while (true) { value = (System.currentTimeMillis() - Processor.began) / 1000; delay(500) } }
    SkDialog(
        onDismiss = { Processor.shown = false }, wide = true, title = stringResource(R.string.process_title), icon = Icons.Rounded.AutoFixHigh, iconTint = SkUi.color(SkRole.ICON_SHARE),
        buttons = {
            SkPill(stringResource(R.string.book_process_stop), icon = Icons.Rounded.Stop, destructive = true, enabled = !Processor.stopping) { Processor.stop() }
            SkPill(stringResource(R.string.process_hide), main = true, icon = Icons.Rounded.VisibilityOff) { Processor.shown = false }
        },
    ) {
        Text(name, fontWeight = FontWeight.Bold, fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(12.dp))
        Strip(Processor.latest, running = true)
        Spacer(Modifier.height(12.dp))
        Bar(Processor.fraction, running = true)
        Spacer(Modifier.height(10.dp))
        Text(
            if (Processor.stopping) stringResource(R.string.process_stopping) else when (Processor.step) {
                Processor.FINDING -> stringResource(R.string.process_finding, Processor.done, Processor.total)
                Processor.MAKING -> stringResource(R.string.process_making, Processor.done, Processor.total)
                Processor.READING -> stringResource(R.string.process_reading, Processor.done, Processor.total)
                else -> stringResource(R.string.process_cutting)
            },
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.process_made, Processor.made))
            Text(stringResource(R.string.process_elapsed, PagesService.clock(seconds)))
        }
        // How long is left is only said once enough is done to tell.
        val f = Processor.fraction
        Text(
            if (f >= 0.06f && seconds >= 5) stringResource(R.string.process_left, PagesService.clock((seconds * (1 - f) / f).toLong())) else " ",
            modifier = Modifier.fillMaxWidth().alpha(0.85f), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.process_hide_note), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, modifier = Modifier.alpha(0.75f))
    }
}

/** The newest pages, the newest largest at the left: each new one slides in and pushes the others along. */
@Composable
private fun Strip(files: List<File>, running: Boolean) {
    val newest = files.lastOrNull()
    Row(Modifier.fillMaxWidth().height(190.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        AnimatedContent(
            newest, Modifier.weight(1.35f).fillMaxHeight(), label = "newest page",
            transitionSpec = { (slideInHorizontally(tween(420)) { -it / 2 } + fadeIn(tween(420)) + scaleIn(tween(420), initialScale = 0.85f)) togetherWith (slideOutHorizontally(tween(420)) { it / 2 } + fadeOut(tween(300))) },
        ) { file -> Leaf(file, waiting = running && file == null, strong = true) }
        // the three before it, each a little fainter
        for (back in 1..3) {
            val file = files.getOrNull(files.size - 1 - back)
            AnimatedContent(file, Modifier.weight(0.75f).fillMaxHeight(0.62f).alpha(1f - 0.2f * back), label = "page before",
                transitionSpec = { (slideInHorizontally(tween(420)) { -it } + fadeIn(tween(420))) togetherWith fadeOut(tween(300)) }) { f -> Leaf(f, waiting = false, strong = false) }
        }
    }
}

/** One page of the strip in its frame; an empty place while there is none, with the wand turning while the first is awaited. */
@Composable
private fun Leaf(file: File?, waiting: Boolean, strong: Boolean) {
    val picture by produceState<ImageBitmap?>(null, file?.path) {
        value = if (file == null) null else withContext(Dispatchers.IO) { Pictures.whole(file, 520)?.asImageBitmap() }
    }
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.fillMaxSize().clip(shape).background(SkUi.color(SkRole.SHOT_GROUND))
            .border(if (strong) 2.5.dp else 1.dp, SkUi.color(if (strong) SkRole.DIALOG_FRAME else SkRole.SHOT_FRAME), shape),
        contentAlignment = Alignment.Center,
    ) {
        picture?.let { Image(it, null, Modifier.fillMaxSize().padding(5.dp), contentScale = ContentScale.Fit) }
        if (waiting) {
            val pulse by rememberInfiniteTransition(label = "waiting").animateFloat(0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse")
            Icon(Icons.Rounded.AutoFixHigh, null, tint = SkUi.color(SkRole.ICON_SHARE), modifier = Modifier.size(44.dp).alpha(pulse))
        }
    }
}

/** How far the work is: an outlined track with a solid bar inside it, a light running along the bar while the work goes on, and the share in figures. */
@Composable
internal fun Bar(fraction: Float, running: Boolean, eased: Boolean = true) {
    // Eased, the bar glides from one step to the next — right where a step takes seconds. Where the steps come many a second
    // ([eased] off: the export), every step would start the glide anew and the bar would never catch up (+027 ended at a quarter).
    val shown = if (eased) animateFloatAsState(fraction.coerceIn(0f, 1f), tween(700), label = "progress").value else fraction.coerceIn(0f, 1f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        BoxWithConstraints(
            Modifier.weight(1f).height(18.dp).clip(CircleShape).border(2.dp, SkUi.color(SkRole.DIALOG_FRAME), CircleShape).padding(4.dp),
        ) {
            val full = maxWidth
            Box(Modifier.fillMaxHeight().width(full * shown).clip(CircleShape).background(SkUi.color(SkRole.MARK_ON)))
            if (running && shown > 0.02f) {
                val run by rememberInfiniteTransition(label = "light").animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "run")
                Box(Modifier.offset(x = (full * shown - 26.dp) * run).fillMaxHeight().width(26.dp).clip(CircleShape).alpha(0.55f).background(SkUi.color(SkRole.DIALOG_GROUND)))
            }
        }
        Spacer(Modifier.width(10.dp))
        Text("%d %%".format((shown * 100).toInt()), fontWeight = FontWeight.Bold)
    }
}
