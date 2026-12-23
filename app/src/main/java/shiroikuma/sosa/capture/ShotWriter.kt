package shiroikuma.sosa.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.graphics.Matrix
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import shiroikuma.sosa.diag.Diag
import shiroikuma.sosa.process.Sharpness
import shiroikuma.sosa.project.FocusMode
import shiroikuma.sosa.project.Project
import shiroikuma.sosa.project.ProjectStore
import shiroikuma.sosa.project.Shot
import shiroikuma.sosa.project.uprightTurn

/**
 * The queue behind the shutter. A shot is handed over as the camera gave it and the shutter is
 * free again; one thread of low priority then writes it to "originals/", measures its sharpness on
 * a reduced copy, makes the small upright copy for the grid, and adds the shot to its project.
 * The queue belongs to the app, not to a screen: what is in it is written after the screen is left.
 */
object ShotWriter {
    /** As many shots may be on their way, from the press to the record, before the shutter waits. */
    const val MOST_PENDING = 6

    private val executor = Executors.newSingleThreadExecutor { Thread(it, "shot-writer").apply { priority = Thread.NORM_PRIORITY - 1 } }
    private val main = Handler(Looper.getMainLooper())
    private val reserved = HashMap<String, MutableSet<String>>()

    /** The shots on their way: pressed, but not yet in their project. */
    var pending by mutableIntStateOf(0)
        private set

    /** Bumped when a shot's small copy is written, so that what shows it looks again. */
    var written by mutableIntStateOf(0)
        private set

    /** The shot that came out blurred and waits to be taken again: its book and its file. Null when none does. */
    var blurred by mutableStateOf<Pair<String, String>?>(null)
        private set

    /** Whether the shot that waits in [blurred] is burnt out — too bright — rather than blurred. */
    var tooBright by mutableStateOf(false)
        private set

    /** Bumped with every burnt-out shot: the capture screen then has the exposure measured anew. */
    var burnt by mutableIntStateOf(0)
        private set

    /** The blurred shot is kept as it is, or the camera was left: nothing waits to be taken again. Main thread. */
    fun keep() { blurred = null; tooBright = false }

    /** Two short pulses in the hand: the shot just taken is blurred. */
    private fun warn(context: Context) {
        runCatching {
            val v = context.getSystemService(android.os.Vibrator::class.java) ?: return
            v.vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0, 130, 110, 130), -1))
        }
    }

    /** Gives the next shot of [project] its file name, in the order of the presses. Main thread. */
    fun reserve(project: Project): String {
        val taken = reserved.getOrPut(project.id) { HashSet() }
        val name = project.nextFile(taken)
        taken += name
        pending++
        return name
    }

    /** Takes [file], the name of a shot there is, for the shot that is taken in its place. Main thread. */
    fun reserveAs(projectId: String, file: String) {
        reserved.getOrPut(projectId) { HashSet() } += file
        pending++
    }

    /** Gives a reserved name back: the camera gave nothing for it. Any thread. */
    fun release(projectId: String, file: String) {
        main.post { reserved[projectId]?.remove(file); pending = (pending - 1).coerceAtLeast(0) }
    }

    /**
     * Queues [captured] to be written as [file] of the project. Any thread. With [replaces] the file is a
     * shot there is: the new picture is written beside it and takes its place only when it is whole.
     */
    fun write(
        context: Context, projectId: String, file: String, captured: Captured,
        arrow: Int, mode: FocusMode, lamp: Boolean, sincePreviousPressMs: Long, replaces: Boolean = false,
        /** One page of a spread taken again: the shot whose page the new shot gives anew, and the side ("L" or "R"). */
        page: Pair<String, String>? = null,
    ) {
        val app = context.applicationContext
        executor.execute {
            val start = SystemClock.elapsedRealtime()
            val target = ProjectStore.originals(projectId)?.let { File(it, file) }
            val ok = target != null && runCatching {
                if (replaces) {
                    val beside = File(target.parentFile, "$file.new")
                    beside.writeBytes(captured.bytes)
                    check(beside.renameTo(target)) { "the new shot could not take the place of $file" }
                } else target.writeBytes(captured.bytes)
            }.isSuccess
            val wrote = SystemClock.elapsedRealtime()
            var sharpness = -1.0
            var edge = -1.0
            var bright = 0.0
            if (ok) {
                runCatching { edge = edgeOf(captured.bytes) }
                runCatching {
                    val reduced = decodeReduced(captured.bytes, maxOf(captured.width, captured.height), 1000)
                    if (reduced != null) {
                        val pixels = IntArray(reduced.width * reduced.height)
                        reduced.getPixels(pixels, 0, reduced.width, 0, 0, reduced.width, reduced.height)
                        bright = Sharpness.burnt(pixels, reduced.width, reduced.height)
                        sharpness = Sharpness.laplacianVariance(Sharpness.luma(pixels), reduced.width, reduced.height)
                        ProjectStore.thumbs(projectId)?.let { writeThumb(reduced, uprightTurn(captured.rotation, arrow), File(it, file)) }
                        reduced.recycle()
                    }
                }
            }
            val measured = SystemClock.elapsedRealtime()
            val wait = (captured.fireAt - captured.pressAt).toInt()
            if (ok) {
                // a shot taken again goes on giving the side it gave
                val was = ProjectStore.get(projectId)?.shots?.firstOrNull { it.file == file }
                val shot = Shot(
                    only = was?.only ?: "", mate = was?.mate ?: "",
                    file = file, arrow = arrow, rotation = captured.rotation, time = System.currentTimeMillis(), focusMode = mode,
                    sharpness = sharpness, edge = edge, edgeBy = Sharpness.EDGE_BY, width = captured.width, height = captured.height,
                    focusDioptres = captured.dioptres, focusWaitMs = wait, lamp = lamp,
                )
                // behind the shot it is to follow, where shots are being put in; a shot taken again keeps its place
                val after = ProjectStore.insertAfter[projectId]
                val new = ProjectStore.get(projectId)?.shots?.none { it.file == file } == true
                // a shot taken again: the text that came with the page it replaces is not its own
                ProjectStore.texts(projectId)?.listFiles()?.filter { it.name.startsWith(shot.file.substringBeforeLast('.') + "_") }?.forEach { it.delete() }
                if (page != null && new) ProjectStore.update(projectId) { p -> p.retaken(shot, page.first, page.second) }
                else {
                    ProjectStore.update(projectId) { p -> p.with(shot, after) }
                    if (after != null && new) ProjectStore.insertAfter[projectId] = file
                }
                // its pages are made at once, behind the camera
                shiroikuma.sosa.work.Processor.kick(app, projectId)
            }
            Diag.shot(
                app, projectId, if (ok) file else "$file (not written)", mode.key,
                CameraSession.afName(captured.afAtPress), CameraSession.afName(captured.afAtFire),
                wait, captured.doneAt - captured.fireAt, start - captured.doneAt, wrote - start, measured - wrote,
                sincePreviousPressMs, captured.bytes.size, captured.width, captured.height,
                String.format(Locale.ROOT, "%.1f", sharpness) + "/" + String.format(Locale.ROOT, "%.3f", edge), String.format(Locale.ROOT, "%.3f", captured.dioptres),
                if (lamp) 1 else 0, arrow, captured.rotation,
            )
            // The verdict comes while the page is still open: a blurred shot is felt in the hand at once.
            val soft = ok && edge >= 0 && edge * 100 < shiroikuma.sosa.sk.SkUi.size(shiroikuma.sosa.sk.SkSize.BLUR_EDGE)
            // So does a burnt-out one: its exposure was measured on something darker than the page.
            val glare = ok && bright >= Sharpness.BURNT
            if (glare) Diag.note(app, "shot $file burnt out: ${String.format(Locale.ROOT, "%.2f", bright)} of its middle at the limit; the exposure is measured again")
            if (soft || glare) warn(app)
            main.post {
                if (glare) burnt++
                reserved[projectId]?.remove(file)
                pending = (pending - 1).coerceAtLeast(0)
                written++
                // It waits to be taken again only while it is the newest: after a later press the book is at another page.
                if ((soft || glare) && pending == 0) { blurred = projectId to file; tooBright = glare }
                else if (blurred == projectId to file) { blurred = null; tooBright = false }
            }
        }
    }

    /**
     * Measures the shots of the project that have no edge figure yet — those taken before there was one — and those
     * whose figure is of an older measure (`Sharpness.EDGE_BY`), behind whatever is being written. A page out of a PDF
     * is no shot and has none. Any thread.
     */
    fun measureMissing(projectId: String) {
        fun due(s: Shot) = !s.given && (s.edge == -1.0 || s.edgeBy < Sharpness.EDGE_BY)
        val missing = ProjectStore.get(projectId)?.shots?.filter { due(it) }?.map { it.file } ?: return
        if (missing.isEmpty()) return
        executor.execute {
            val found = HashMap<String, Double>()
            val originals = ProjectStore.originals(projectId) ?: return@execute
            for (file in missing) runCatching { found[file] = edgeOf(File(originals, file).readBytes()) }
            if (found.isNotEmpty()) {
                ProjectStore.update(projectId) { p -> p.copy(shots = p.shots.map { s -> found[s.file]?.takeIf { due(s) }?.let { s.copy(edge = it, edgeBy = Sharpness.EDGE_BY) } ?: s }) }
                main.post { written++ }
            }
        }
    }

    /** The edge figure of a stored shot: measured on its middle (three fifths of each side) at about half the resolution of a twelve-megapixel shot. */
    @Suppress("DEPRECATION")
    private fun edgeOf(bytes: ByteArray): Double {
        val decoder = BitmapRegionDecoder.newInstance(bytes, 0, bytes.size, false) ?: return -1.0
        val middle = try {
            val w = decoder.width
            val h = decoder.height
            val options = BitmapFactory.Options().apply { inSampleSize = Integer.highestOneBit(maxOf(1, maxOf(w, h) / 2000)) }
            decoder.decodeRegion(Rect(w / 5, h / 5, w - w / 5, h - h / 5), options)
        } finally { decoder.recycle() } ?: return -1.0
        val pixels = IntArray(middle.width * middle.height)
        middle.getPixels(pixels, 0, middle.width, 0, 0, middle.width, middle.height)
        val edge = Sharpness.edge(Sharpness.luma(pixels), middle.width, middle.height)
        middle.recycle()
        return edge
    }

    /** The picture at a power of two smaller, so that its longer side comes near [longSide]. */
    fun decodeReduced(bytes: ByteArray, sourceLongSide: Int, longSide: Int): Bitmap? {
        val options = BitmapFactory.Options().apply { inSampleSize = Integer.highestOneBit(maxOf(1, sourceLongSide / longSide)) }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    private const val THUMB_SIDE = 360

    /** The small copy for the grid: turned so that the page's top is up, so the grid has nothing to turn. */
    private fun writeThumb(reduced: Bitmap, turn: Int, target: File) {
        val scale = THUMB_SIDE.toFloat() / maxOf(reduced.width, reduced.height)
        val matrix = Matrix().apply { postScale(scale, scale); postRotate(turn.toFloat()) }
        val thumb = Bitmap.createBitmap(reduced, 0, 0, reduced.width, reduced.height, matrix, true)
        target.outputStream().use { thumb.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        if (thumb !== reduced) thumb.recycle()
    }
}
