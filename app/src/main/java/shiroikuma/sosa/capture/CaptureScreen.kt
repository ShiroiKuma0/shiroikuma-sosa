package shiroikuma.sosa.capture

import android.Manifest
import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Exposure
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.delay
import shiroikuma.sosa.R
import shiroikuma.sosa.diag.Diag
import shiroikuma.sosa.project.FocusMode
import shiroikuma.sosa.project.ProjectStore
import shiroikuma.sosa.project.nextArrow
import shiroikuma.sosa.sk.SkPill
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkSize
import shiroikuma.sosa.sk.SkSwitch
import shiroikuma.sosa.sk.SkToast
import shiroikuma.sosa.sk.SkUi
import shiroikuma.sosa.sk.m3.Slider
import shiroikuma.sosa.sk.skIconFrame
import shiroikuma.sosa.sk.skIconSize
import shiroikuma.sosa.sk.skPillFrame
import shiroikuma.sosa.sk.skPillShape
import shiroikuma.sosa.sk.skPillWidth
import shiroikuma.sosa.ui.rememberThumb

/**
 * The capture screen, held upright. The camera picture is as large as the screen lets it be in
 * every state of the fold; the way back, the controls and the shutter take what is left, under the
 * picture (folded, unfolded) or beside it (half open). The shutter is all of that rest but the
 * line of controls and says so loudly; in it lie the counter and the last shot (a tap opens the
 * book). The arrow that points to the top of the page (a tap turns it a quarter) stands among the
 * controls, outside the shutter. A press never starts a focus search; the shot goes to the
 * writer's queue and the shutter is free again at once.
 */
@OptIn(ExperimentalLayoutApi::class)


@Composable
fun CaptureScreen(bookId: String, retake: String? = null, side: String = "", onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val book = ProjectStore.get(bookId)
    BackHandler(onBack = onBack)
    if (book == null) { LaunchedEffect(Unit) { onBack() }; return }

    var granted by remember { mutableStateOf(context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }

    // The making of the pages gives way to the camera while it is open, and finishes when it closes.
    DisposableEffect(bookId) {
        shiroikuma.sosa.work.Processor.capture(context, bookId, true)
        onDispose { shiroikuma.sosa.work.Processor.capture(context, bookId, false) }
    }

    // Upright and awake while the camera is open: a phone held flat over a book has no "up" of its own.
    DisposableEffect(Unit) {
        val before = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.requestedOrientation = before
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val session = remember { CameraSession(context.applicationContext) }
    DisposableEffect(granted, book.captureSize) {
        if (granted && activity is LifecycleOwner) {
            session.bind(activity, book.captureSize, CaptureStore.focusMode, CaptureStore.manualDioptres, CaptureStore.lamp) {
                Diag.note(context, "session: book $bookId, ${it.facts}, focus ${CaptureStore.focusMode.key}, wait limit ${SkUi.size(SkSize.FOCUS_WAIT)} ms")
            }
        }
        onDispose { session.unbind() }
    }
    DisposableEffect(Unit) { onDispose { session.release() } }

    var lastPress by remember { mutableLongStateOf(0L) }
    var pressed by remember { mutableLongStateOf(0L) }
    val busyText = stringResource(R.string.capture_busy)
    val failedText = stringResource(R.string.capture_shot_failed)
    // A retake is one shot: it takes the place of the shot [retake], and the screen closes when it is written.
    var retaken by remember { mutableStateOf(false) }
    // A retake that came out blurred or burnt out stays open, as any shot's does (白い熊, 2026-12-23: 0.8.0+000 closed with the
    // blurred shot in the old one's place, unsaid): the next press takes it again, "Keep it" leaves with it as it is.
    // A retake leaves as an ordinary shot goes on (白い熊, 2026-12-23): sharp, the screen closes at once, and the page is made
    // and read behind it. 0.9.0+000 held the screen until the page was read — 10 to 20 s.
    LaunchedEffect(retaken, ShotWriter.pending) {
        if (retaken && ShotWriter.pending == 0) { if (ShotWriter.blurred?.first == bookId) retaken = false else onBack() }
    }
    // The shot just taken came out blurred: the next press takes it again, in its place, unless "Keep it" is tapped.
    val armed = ShotWriter.blurred?.takeIf { it.first == bookId }?.second?.takeIf { f -> book.shots.any { it.file == f } }
    DisposableEffect(bookId) { ShotWriter.keep(); onDispose { ShotWriter.keep() } }
    // A burnt-out shot: the exposure it was taken with is wrong for this page, and is measured anew.
    val burntAtOpen = remember { ShotWriter.burnt }
    LaunchedEffect(ShotWriter.burnt) { if (ShotWriter.burnt != burntAtOpen) session.measureExposure() }
    val free = session.ready && ShotWriter.pending < ShotWriter.MOST_PENDING && !retaken
    val shoot = shoot@{
        val now = ProjectStore.get(bookId) ?: return@shoot
        if (!session.ready || retaken) return@shoot
        if (ShotWriter.pending >= ShotWriter.MOST_PENDING) { SkToast.show(busyText); return@shoot }
        val press = SystemClock.elapsedRealtime()
        val since = if (lastPress == 0L) 0L else press - lastPress
        lastPress = press
        pressed = press
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        // one page of a spread taken again is a shot of its own, beside the one it was in
        // — its first press, that is: taken again because it was blurred, it is that new shot which is replaced
        val onePage = retake != null && side.isNotEmpty() && armed == null
        val again = if (onePage) null else armed ?: retake
        if (retake != null) retaken = true
        val file = if (again != null) { ShotWriter.reserveAs(bookId, again); ShotWriter.keep(); again } else ShotWriter.reserve(now)
        val arrow = now.arrow
        val mode = CaptureStore.focusMode
        val lamp = CaptureStore.lamp
        val app = context.applicationContext
        session.shoot(SkUi.size(SkSize.FOCUS_WAIT)) { captured ->
            if (captured == null) {
                ShotWriter.release(bookId, file)
                Diag.note(app, "shot $file: the camera gave no picture")
                view.post { SkToast.show(failedText) }
            } else { ShotWriter.write(app, bookId, file, captured, arrow, mode, lamp, since, replaces = again != null, page = if (onePage) retake!! to side else null) }
        }
    }
    // The frame of the shutter is heavy for a moment after a press: the eye's answer to the tap.
    var struck by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) { if (pressed != 0L) { struck = true; delay(140); struck = false } }

    val text = SkUi.color(SkRole.CAPTURE_TEXT)
    val note = SkUi.size(SkSize.NOTE_SIZE).sp
    val focusColour = SkUi.color(
        when (CaptureStore.focusMode) {
            FocusMode.CONTINUOUS -> if (CameraSession.focused(session.afState)) SkRole.CAPTURE_FOCUSED else SkRole.CAPTURE_SEARCHING
            FocusMode.LOCKED -> if (!session.focusing && session.lockFound) SkRole.CAPTURE_FOCUSED else SkRole.CAPTURE_SEARCHING
            FocusMode.MANUAL -> SkRole.CAPTURE_FOCUSED
        },
    )
    // The camera picture: 3:4 upright. A tap focuses again in the held mode.
    val picture: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier, contentAlignment = Alignment.Center) {
            val request = session.surfaceRequest
            val failure = session.failure
            when {
                !granted -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(24.dp)) {
                    Text(stringResource(R.string.capture_permission), color = SkUi.color(SkRole.TEXT_UNSET), textAlign = TextAlign.Center)
                    SkPill(stringResource(R.string.capture_allow), main = true, icon = Icons.Rounded.PhotoCamera) { ask.launch(Manifest.permission.CAMERA) }
                }
                failure != null -> Text(stringResource(R.string.capture_failed, failure), color = SkUi.color(SkRole.TEXT_UNSET), textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp))
                request != null -> Box(
                    Modifier.fillMaxSize().border(if (armed != null) 5.dp else 1.dp, SkUi.color(if (armed != null) SkRole.SHOT_BLURRED else SkRole.CAPTURE_PREVIEW_FRAME))
                        .clickable(enabled = CaptureStore.focusMode == FocusMode.LOCKED) { session.focusOnce() },
                ) {
                    CameraXViewfinder(request, Modifier.fillMaxSize())
                    // Where the focus is taken, in the colour of its state: nearly the whole picture
                    // in the continuous mode, the middle half for the one search of the held mode.
                    Canvas(Modifier.fillMaxSize()) {
                        val edge = if (CaptureStore.focusMode == FocusMode.LOCKED) 0.25f else 0.1f
                        drawRoundRect(
                            focusColour, topLeft = Offset(size.width * edge, size.height * edge), size = Size(size.width * (1 - 2 * edge), size.height * (1 - 2 * edge)),
                            cornerRadius = CornerRadius(10.dp.toPx()), style = Stroke(1.5.dp.toPx()), alpha = 0.85f,
                        )
                    }
                }
            }
        }
    }

    // Everything else, in what the picture leaves: the way back, the controls, and the shutter in the rest.
    val panel: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier) {
            // Back, focus mode (a tap goes to the next), lamp, exposure (a tap measures again).
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.sk_back), tint = SkUi.color(SkRole.ICON_BUTTON),
                    modifier = Modifier.skIconFrame().clip(CircleShape).clickable(onClick = onBack).padding(8.dp).size(22.dp),
                )
                val unavailable = stringResource(R.string.capture_manual_unavailable)
                SkPill(
                    stringResource(when (CaptureStore.focusMode) {
                        FocusMode.CONTINUOUS -> R.string.capture_focus_continuous
                        FocusMode.LOCKED -> R.string.capture_focus_locked
                        FocusMode.MANUAL -> R.string.capture_focus_manual
                    }),
                    icon = Icons.Rounded.CenterFocusStrong, iconTint = focusColour, textSize = note, enabled = session.ready,
                ) {
                    var next = FocusMode.entries[(CaptureStore.focusMode.ordinal + 1) % FocusMode.entries.size]
                    if (next == FocusMode.MANUAL && !session.manualAvailable) { SkToast.show(unavailable); next = FocusMode.CONTINUOUS }
                    CaptureStore.storeFocusMode(next)
                    val set = session.setFocus(next, CaptureStore.manualDioptres)
                    if (next == FocusMode.MANUAL) CaptureStore.storeManualDioptres(set)
                    Diag.note(context, "focus mode ${next.key}" + if (next == FocusMode.MANUAL) ", $set dioptres" else "")
                }
                Row(
                    Modifier.clip(RoundedCornerShape(50)).clickable(enabled = session.ready, role = Role.Switch) {
                        val on = !CaptureStore.lamp
                        CaptureStore.storeLamp(on); session.setLamp(on); Diag.note(context, "lamp " + if (on) "on" else "off")
                    }.padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.FlashlightOn, null, tint = SkUi.color(SkRole.ICON_VIEW), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.capture_lamp), color = text, fontSize = note)
                    Spacer(Modifier.width(6.dp))
                    SkSwitch(CaptureStore.lamp, null, small = true)
                }
                SkPill(
                    stringResource(if (session.exposureLocked) R.string.capture_exposure_locked else R.string.capture_exposure_measuring),
                    icon = Icons.Rounded.Exposure, textSize = note, enabled = session.ready,
                ) { session.measureExposure(); Diag.note(context, "exposure measured again") }
                // The arrow to the top of the page: a tap turns it a quarter; its direction goes with every shot.
                Row(
                    Modifier.clip(skPillShape()).skPillFrame(false, SkUi.color(SkRole.CAPTURE_ARROW))
                        .clickable(onClickLabel = stringResource(R.string.capture_arrow_turn)) {
                            ProjectStore.update(bookId) { it.copy(arrow = nextArrow(it.arrow)) }
                        }.padding(horizontal = 12.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.ArrowUpward, stringResource(R.string.capture_arrow_turn), tint = SkUi.color(SkRole.CAPTURE_ARROW), modifier = Modifier.size(SkUi.dp(SkSize.CAPTURE_ARROW_SIZE)).rotate(book.arrow.toFloat()))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.capture_arrow), color = SkUi.color(SkRole.CAPTURE_ARROW), fontSize = note)
                }
            }

            // The distance by hand: from far (left) to the nearest the lens reaches (right).
            if (CaptureStore.focusMode == FocusMode.MANUAL && session.manualAvailable) {
                val d = CaptureStore.manualDioptres
                val distance = if (d <= 0.01f) stringResource(R.string.capture_distance_far) else stringResource(R.string.capture_distance_cm, Math.round(100f / d))
                Text(stringResource(R.string.capture_distance, distance), color = text, fontSize = note, modifier = Modifier.padding(horizontal = 10.dp))
                Slider(
                    d, { CaptureStore.storeManualDioptres(it); session.setManual(it) }, Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    valueRange = 0f..session.nearestDioptres.coerceAtLeast(0.1f),
                    onValueChangeFinished = { Diag.note(context, "focus by hand ${CaptureStore.manualDioptres} dioptres") },
                )
            }

            // The shutter: all the rest.
            val shape = RoundedCornerShape(24.dp)
            BoxWithConstraints(
                Modifier.fillMaxWidth().weight(1f).padding(horizontal = 6.dp, vertical = 6.dp).clip(shape)
                    .background(SkUi.color(SkRole.CAPTURE_SHUTTER_GROUND))
                    .border(skPillWidth(true) * (if (struck) 2.5f else 1f), SkUi.color(if (armed != null) SkRole.SHOT_BLURRED else if (free) SkRole.CAPTURE_SHUTTER_FRAME else SkRole.CAPTURE_SHUTTER_BUSY), shape)
                    .clickable(enabled = session.ready, role = Role.Button, onClickLabel = stringResource(R.string.capture_shutter), onClick = shoot),
            ) {
                // In a narrow shutter its parts stand under one another; in a wide one the last shot moves to the left.
                val narrow = maxWidth < 240.dp
                val low = maxHeight < 190.dp
                val counter: @Composable () -> Unit = {
                    // What this area is, loudly: the word, with the camera before it.
                    val loud = (SkUi.size(SkSize.HEADING_SIZE) * (if (low || narrow) 1.5f else 2.2f)).sp
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val word = if (armed != null) SkUi.color(SkRole.SHOT_BLURRED) else text
                        Icon(Icons.Rounded.PhotoCamera, null, tint = word, modifier = Modifier.size(skIconSize(loud)))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (armed != null) stringResource(R.string.capture_retake_n, book.shots.indexOfFirst { it.file == armed } + 1) else stringResource(R.string.capture_scan),
                            color = word, fontSize = loud, fontWeight = FontWeight.Black,
                        )
                    }
                    // How far the book is, in pages (白い熊, 2026-12-23: the number of shots alone misleads): the pages made so far, and
                    // for a shot whose pages are not made yet as many as a shot of this book gives. Under it, smaller, the shots.
                    val shotsNow = book.shots.size + ShotWriter.pending
                    val pagesNow = remember(book.pages, book.shots, ShotWriter.pending) {
                        val made = shiroikuma.sosa.work.Processor.records(book).map { it.shot }.toSet()
                        shiroikuma.sosa.work.Processor.pages(book).size + (book.shots.count { it.file !in made } + ShotWriter.pending) * (if (book.framing == shiroikuma.sosa.project.Framing.SINGLE) 1 else 2)
                    }
                    // a retake names the page as the grid does: its place in the book, and the shot and side it comes from
                    val retaking = retake?.let { r ->
                        val shotNo = book.shots.indexOfFirst { it.file == r } + 1
                        val pagesOf = remember(book.pages, book.shots, book.rightFirst) { shiroikuma.sosa.work.Processor.pages(book) }
                        val at = pagesOf.indexOfFirst { it.shot.shot == r && (side.isEmpty() || it.page?.side == side) }
                        if (side.isNotEmpty() && at >= 0) stringResource(R.string.capture_retaking_page, at + 1, "$shotNo$side") else stringResource(R.string.capture_retaking, shotNo)
                    }
                    Text(
                        retaking ?: stringResource(R.string.capture_pages, pagesNow), color = text, textAlign = TextAlign.Center,
                        fontSize = (SkUi.size(SkSize.HEADING_SIZE) * (if (retaking != null) 1.0f else if (low) 1.1f else 1.4f)).sp, lineHeight = (SkUi.size(SkSize.HEADING_SIZE) * 1.5f).sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    if (retake == null) Text(stringResource(R.string.capture_shots, shotsNow), color = text, fontSize = note)
                    if (armed != null) Text(
                        stringResource(if (ShotWriter.tooBright) R.string.capture_burnt else R.string.capture_blurred), color = SkUi.color(SkRole.SHOT_BLURRED), fontSize = note, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 10.dp),
                    )
                    else Text(
                        stringResource(when (CaptureStore.focusMode) {
                            FocusMode.CONTINUOUS -> when {
                                CameraSession.focused(session.afState) -> R.string.capture_state_focused
                                CameraSession.searching(session.afState) -> R.string.capture_state_searching
                                else -> R.string.capture_state_unfocused
                            }
                            FocusMode.LOCKED -> when {
                                session.focusing -> R.string.capture_state_focusing
                                session.held -> R.string.capture_state_held
                                session.lockFound -> R.string.capture_state_first
                                else -> R.string.capture_state_not_found
                            }
                            FocusMode.MANUAL -> R.string.capture_focus_manual
                        }),
                        color = focusColour, fontSize = note, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 10.dp),
                    )
                }
                // The last shot, upright: a tap opens the book's grid.
                val last = book.shots.lastOrNull()
                val thumb = rememberThumb(last?.let { ProjectStore.thumb(bookId, it) }, ShotWriter.written)
                val lastShot: @Composable (Modifier) -> Unit = { m ->
                    Box(
                        m.size(if (low) 56.dp else 72.dp).clip(RoundedCornerShape(8.dp))
                            .border(1.dp, SkUi.color(SkRole.SHOT_FRAME), RoundedCornerShape(8.dp))
                            .clickable(onClickLabel = stringResource(R.string.capture_last), onClick = onBack),
                    ) {
                        if (thumb != null) Image(thumb, stringResource(R.string.capture_last), Modifier.fillMaxSize().padding(2.dp), contentScale = ContentScale.Fit)
                    }
                }
                if (narrow) {
                    Column(Modifier.align(Alignment.TopCenter).padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) { counter() }
                    lastShot(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp))
                } else {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) { counter() }
                    lastShot(Modifier.align(Alignment.BottomStart).padding(12.dp))
                }
                // The blurred shot is good enough: it stays, and the shutter scans on.
                if (armed != null) SkPill(stringResource(R.string.capture_keep), Modifier.align(if (narrow) Alignment.CenterEnd else Alignment.BottomEnd).padding(10.dp), icon = Icons.Rounded.Check) { ShotWriter.keep(); if (retake != null) onBack() }
            }
        }
    }

    // The picture is as large as the screen lets it be in every state of the fold; everything else
    // takes what is left — under the picture or beside it, whichever leaves the picture larger.
    BoxWithConstraints(Modifier.fillMaxSize().background(SkUi.color(SkRole.GROUND))) {
        val under = pictureUnder(maxWidth.value, maxHeight.value)
        val beside = pictureBeside(maxWidth.value, maxHeight.value)
        if (under >= beside) {
            // [under] is the picture's height; its width follows.
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                picture(Modifier.size((under * 3 / 4).dp, under.dp))
                panel(Modifier.fillMaxWidth().weight(1f))
            }
        } else {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                picture(Modifier.size((beside * 3 / 4).dp, beside.dp))
                panel(Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

/** What the controls and the shutter need at the least: a strip this high under the picture, or this wide beside it. */
const val PANEL_UNDER_DP = 200f
const val PANEL_BESIDE_DP = 150f

/** The height of the 3:4 picture, in dp, when the rest lies under it in a space of [width] × [height]. */
fun pictureUnder(width: Float, height: Float): Float = minOf(width * 4 / 3, height - PANEL_UNDER_DP).coerceAtLeast(0f)

/** The height of the 3:4 picture, in dp, when the rest lies beside it. */
fun pictureBeside(width: Float, height: Float): Float = minOf(height, (width - PANEL_BESIDE_DP) * 4 / 3).coerceAtLeast(0f)
