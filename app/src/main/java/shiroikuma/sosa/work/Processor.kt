package shiroikuma.sosa.work

import android.content.Context
import android.os.Process
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.opencv.android.OpenCVLoader
import shiroikuma.sosa.diag.Diag
import shiroikuma.sosa.process.Steps
import shiroikuma.sosa.process.PageRecord
import shiroikuma.sosa.process.Pipeline
import shiroikuma.sosa.process.RecordsJson
import shiroikuma.sosa.process.Segmenter
import shiroikuma.sosa.process.ShotRecord
import shiroikuma.sosa.project.Framing
import shiroikuma.sosa.project.Project
import shiroikuma.sosa.project.ProjectStore
import java.io.File
import kotlin.concurrent.thread

/** One page of a book as the review shows it: the shot it came from (counted from 1), its record, its picture. */
class BookPage(val shotNumber: Int, val shot: ShotRecord, val page: PageRecord?, val file: File?, val fix: shiroikuma.sosa.process.Fix? = null,
    /** The side its shot stands for where the shot gives one page of a spread (`Shot.only`). */ val only: String = "") {
    /** The side of the open book the page was found on: `L` or `R` for a page of a spread, `S` for a page taken by itself or out of a PDF. */
    val found: String get() = only.ifEmpty { page?.side ?: "S" }.let { if (it == "L" || it == "R") it else "S" }
    /** Where the page lies in the open book: as set by hand ([shiroikuma.sosa.process.Fix.face]), else as found. The export says it to a reader. */
    val face: String get() = fix?.face?.takeIf { it.isNotEmpty() } ?: found
    /** What names the page among the pages of its book. */
    val key: String get() = shiroikuma.sosa.process.Fix.key(shot.shot, page?.side ?: "")
    /** Whether the page is left out of the book that is exported. */
    val out: Boolean get() = fix?.out == true
}

/**
 * Makes the pages of a book from its shots, behind the screen, on one thread of low priority: one book at a time.
 * It starts by itself as soon as a shot is stored, and gives way to the camera; “Process the pages” starts it by hand.
 * What is done is written into the book after every shot, so that leaving the app, or stopping, loses at most the shot
 * in work; the next run goes on from there. The originals are only read.
 */
object Processor {
    /** The steps of a run, as the book's screen names them. */
    const val FINDING = 1; const val MAKING = 2; const val CUTTING = 3
    /** The last step: the text of the pages is read. The book is whole by then — it can be looked at, corrected and exported meanwhile. */
    const val READING = 4
    /** Rises with every page whose text was read. */
    var read by mutableStateOf(0); private set
    /** A page's text was changed by hand: the screens look again. For the main thread. */
    fun texts() { read++ }

    /** The book in work; null while none is. */
    var running by mutableStateOf<String?>(null); private set
    var step by mutableStateOf(0); private set
    var done by mutableStateOf(0); private set
    var total by mutableStateOf(0); private set
    /** Why the last run stopped by itself, with the book it was for; empty when it did not. */
    var failure by mutableStateOf("" to ""); private set

    /** How far the run is, 0…1; the pages it has made so far, and the pictures of the newest of them (the newest last). */
    var fraction by mutableStateOf(0f); private set
    var made by mutableStateOf(0); private set
    var latest by mutableStateOf(emptyList<File>()); private set
    /** When the run began, in the clock's milliseconds. */
    var began by mutableStateOf(0L); private set
    /** Whether "Stop" was asked for and the shot in work is being finished. */
    var stopping by mutableStateOf(false); private set

    /** How a run ended: the book, its pages made and not made, how long it took, and whether it was stopped or failed (then with the reason). */
    class Outcome(val book: String, val name: String, val pages: Int, val notMade: Int, val seconds: Long, val stopped: Boolean, val error: String)
    /** The end of the last run, until it is acknowledged. */
    var outcome by mutableStateOf<Outcome?>(null); private set
    /** Whether the progress is shown as a dialog; "Hide" takes it away, the notification brings it back. */
    var shown by mutableStateOf(false)
    /** The book the notification asks the window to go to; taken by the window. */
    var openBook by mutableStateOf<String?>(null)

    fun acknowledge() { outcome = null; shown = false }

    /** The notification was tapped: back to the book and its dialog. */
    fun open(id: String) { openBook = id; show() }

    @Volatile private var stop = false
    private var segmenter: Segmenter? = null

    fun stop() { stop = true; if (running != null) stopping = true }

    /** The records of a book's shots that still stand: the shot is there and is the same one. */
    fun records(book: Project): List<ShotRecord> {
        val times = book.shots.associate { it.file to it.time }
        return RecordsJson.decode(runCatching { JSONArray(book.pages) }.getOrNull()).filter { times[it.shot] == it.time }
    }

    /** The pages of a book in reading order, with a place for every shot in which no book was found. Of a shot that gives one side only, that page alone. */
    fun pages(book: Project, records: List<ShotRecord> = records(book)): List<BookPage> {
        val by = records.associateBy { it.shot }; val dir = ProjectStore.pages(book.id)
        return book.shots.flatMapIndexed { i, shot ->
            val r = by[shot.file] ?: return@flatMapIndexed emptyList()
            if (!r.found) return@flatMapIndexed listOf(BookPage(i + 1, r, null, null))
            // a shot that gives one side only (`Shot.only`): that side, or the single page it shows
            val kept = if (shot.only.isEmpty()) r.pages else r.pages.filter { it.side == shot.only }.ifEmpty { r.pages.filter { it.side == "S" } }.ifEmpty { r.pages }
            kept.sortedBy { if (it.side == "S") 0 else if ((it.side == "R") == book.rightFirst) 0 else 1 }
                .map { p -> BookPage(i + 1, r, p, p.file.takeIf { it.isNotEmpty() }?.let { f -> dir?.let { File(it, f) } }, book.fix(r.shot, p.side), shot.only) }
        }
    }

    /** How many pages a book has: those made, and for a shot whose pages are not made yet as many as a shot of this book gives. */
    fun count(book: Project): Int {
        val records = records(book); val made = records.map { it.shot }.toSet()
        return pages(book, records).size + book.shots.count { it.file !in made } * (if (book.framing == shiroikuma.sosa.project.Framing.SINGLE) 1 else 2)
    }

    /** Whether a shot's record still stands: made by the way of finding the book that is in use, and from the outline that is set for it by hand, or from none. */
    private fun current(book: Project, r: ShotRecord): Boolean {
        val shot = book.shots.firstOrNull { it.file == r.shot }
        return r.foundBy == Pipeline.FOUND_BY && (r.given || r.hand == (book.outline(r.shot)?.sign ?: "")) && r.given == (shot?.given == true) && (r.given || shot == null || r.only == shot.only)
    }

    /** Whether a record was made before the grey tones or the paper of its pages were measured: they are measured by themselves, and only a page that holds a picture is made anew. */
    private fun untold(r: ShotRecord): Boolean = r.found && !r.given && r.pages.any { it.tones < 0 || it.paper == null }

    /**
     * An older record with the grey tones of its pages measured. A page of print on which something was done by hand that lies
     * on its picture as it is — a cut, a fine turn, an erased region, a corrected line of its text — stays a page of print.
     */
    private fun told(id: String, r: ShotRecord, fixes: Map<String, shiroikuma.sosa.process.Fix>, measured: ShotRecord?): ShotRecord {
        val texts = ProjectStore.work(id)?.parentFile?.let { File(it, "texts") }
        return r.copy(pages = r.pages.mapIndexed { i, p ->
            val fix = fixes[shiroikuma.sosa.process.Fix.key(r.shot, p.side)]?.takeIf { it.time == r.time }
            val held = p.done && !p.colour && ((fix != null && fix.kind.isEmpty() && (fix.cut != null || fix.whole || fix.erase.isNotEmpty() || fix.tilt != 0 || fix.dark != 0)) || (texts != null && File(texts, "${r.name}_${p.side}.json").isFile))
            p.copy(tones = if (held) 0.0 else measured?.pages?.getOrNull(i)?.tones?.coerceAtLeast(0.0) ?: 0.0, paper = if (held) IntArray(3) else measured?.pages?.getOrNull(i)?.paper ?: IntArray(3))
        })
    }

    /** Whether a run would have anything to make: a shot without its pages, or pages made under another decision of the book. */
    fun due(book: Project): Boolean {
        val records = records(book).filter { current(book, it) }
        if (book.shots.any { shot -> records.none { it.shot == shot.file } }) return true
        val found = records.filter { it.found }
        if (found.any { untold(it) }) return true
        val (kinds, colourBook) = Pipeline.decide(found, fixes(book))
        return found.withIndex().any { (i, r) -> r.pages.withIndex().any { (j, p) -> !Pipeline.made(p, kinds[i][j], !colourBook) } }
    }

    /** How many shots a run would make pages of: those without their pages, and those whose pages were made under another decision of the book. */
    fun owed(book: Project, all: List<ShotRecord> = records(book)): Int {
        val records = all.filter { current(book, it) }
        val missing = book.shots.count { shot -> records.none { it.shot == shot.file } }
        val found = records.filter { it.found }
        val (kinds, colourBook) = Pipeline.decide(found, fixes(book))
        return missing + found.withIndex().count { (i, r) -> untold(r) || r.pages.withIndex().any { (j, p) -> !Pipeline.made(p, kinds[i][j], !colourBook) } }
    }

    /** Whether the book's text pages were cut by an older way of cutting. */
    fun uncut(book: Project): Boolean = records(book).any { r -> r.found && !r.given && r.cutBy != Pipeline.CUT_BY && r.pages.any { it.done && !it.colour } }

    /** Whether a page of the book has its text still to be read — after a new build that reads another way, or a reading that was interrupted. */
    fun unread(book: Project): Boolean = pages(book).any { pg -> !pg.out && whole(book.id, pg)?.let { w -> !Texts.current(w, pg.fix?.turn ?: 0, Texts.tag(book, pg.fix)) } == true }

    /** A book was opened: what is left to read of it is read, behind the screen. Not for the main thread's first frame — it looks at files. */
    fun opened(context: Context, id: String) {
        val app = context.applicationContext
        thread(name = "pages-look") {
            val book = ProjectStore.get(id) ?: return@thread
            if (running != null || capturing) return@thread
            // pages a new build makes another way are made anew now, not behind the first retake — where the whole book then
            // went into work, and its list of pages that read badly was empty meanwhile (白い熊, 2026-12-23)
            if (due(book)) post { if (running == null && !capturing) start(app, id, quiet = true) }
            // a book cut by an older way is only cut anew: its pages are there
            else if (uncut(book) || unread(book)) post { if (running == null && !capturing) start(app, id, cutOnly = true) }
        }
    }

    /** A page's whole picture, of which its result is a cut: what the cut by hand is set on. Null where the page was not made, or was made before that picture was kept. */
    fun whole(id: String, page: BookPage): File? {
        val p = page.page?.takeIf { it.done && it.error.isEmpty() } ?: return null
        val dir = ProjectStore.work(id) ?: return null
        return File(dir, "${page.shot.name}_${p.side}" + if (p.colour) ".colour.jpg" else ".bw.png").takeIf { it.isFile }
    }

    /** The corrections of a book's pages, by [shiroikuma.sosa.process.Fix.key]. */
    fun fixes(book: Project): Map<String, shiroikuma.sosa.process.Fix> = book.fixes.associateBy { shiroikuma.sosa.process.Fix.key(it.shot, it.side) }

    /** The book whose corrections changed while a run was in work: it is looked over again when that run ends. */
    @Volatile private var again: String? = null

    /**
     * A correction of a page was set or taken back: the page is made or cut anew, behind the screen and without a dialog.
     * A new kind takes the seconds of making the page; a new cut is a matter of a moment.
     */
    fun fixed(context: Context, id: String) {
        if (running != null) { again = id; return }
        val book = ProjectStore.get(id) ?: return
        if (due(book)) start(context, id, quiet = true) else if (records(book).isNotEmpty()) start(context, id, cutOnly = true)
    }

    /** Whether the camera is open: the work then keeps to one thread, waits while a shot is being written, and leaves the cut for later. */
    @Volatile private var capturing = false
    private var quiet = false
    private var watched = false

    /**
     * OpenCV, loaded once, and kept for good to the thread that calls it. Its own pool must never be set again while pictures
     * are in work: setting it tears the pool down under the threads that are inside it, and the app falls — +020 did, on
     * 2026-12-20, in `resize`, with six shots in work and the number set anew before every shot. Several shots at a time are
     * what makes the work fast; the pool added nothing to that (three threads: 2.43 s a shot with it, 2.35 s without).
     */
    internal val opencv: Boolean by lazy { OpenCVLoader.initLocal().also { if (it) runCatching { org.opencv.core.Core.setNumThreads(1) } } }

    /**
     * The look set by hand ([fix]: the weight of the print of a [text] page, or the tones and the grey of a colour page) on a
     * copy of a page's whole picture, [scale] of its true size: what the review shows while the scales are moved. The same
     * functions as the third pass. Not for the main thread.
     */
    fun preview(picture: android.graphics.Bitmap, text: Boolean, fix: shiroikuma.sosa.process.Fix, scale: Double): android.graphics.Bitmap? = runCatching {
        if (!opencv) return null
        val held = ArrayList<org.opencv.core.Mat>()
        fun mat() = org.opencv.core.Mat().also { held += it }
        try {
            val src = mat(); org.opencv.android.Utils.bitmapToMat(picture, src)
            val out = if (text) {
                val grey = mat(); org.opencv.imgproc.Imgproc.cvtColor(src, grey, org.opencv.imgproc.Imgproc.COLOR_RGBA2GRAY)
                shiroikuma.sosa.process.Look.text(grey, fix.dark, scale).also { held += it }
            } else {
                val bgr = mat(); org.opencv.imgproc.Imgproc.cvtColor(src, bgr, org.opencv.imgproc.Imgproc.COLOR_RGBA2BGR)
                val look = shiroikuma.sosa.process.Look.colour(bgr, fix.bright, fix.contrast, fix.sat, fix.paper, fix.kind == shiroikuma.sosa.process.Fix.GREY).also { held += it }
                if (look.channels() == 3) mat().also { org.opencv.imgproc.Imgproc.cvtColor(look, it, org.opencv.imgproc.Imgproc.COLOR_BGR2RGBA) } else look
            }
            android.graphics.Bitmap.createBitmap(out.cols(), out.rows(), android.graphics.Bitmap.Config.ARGB_8888).also { org.opencv.android.Utils.matToBitmap(out, it) }
        } finally { held.distinct().forEach { it.release() } }
    }.getOrNull()

    /** Makes every page of a book again from its shots, the book's outline in every shot included. What was set by hand stays. */
    fun remake(context: Context, id: String) {
        if (running != null) return
        ProjectStore.update(id) { it.copy(pages = "[]") }
        start(context, id)
    }

    /** Shows the dialog of the run in work. */
    fun show() { if (running != null || outcome != null) { shown = true; watched = true } }

    /** The camera of a book opens or closes. When it closes, what is left is made and the pages are cut. */
    fun capture(context: Context, id: String, open: Boolean) {
        capturing = open
        if (open || running != null) return
        val book = ProjectStore.get(id) ?: return
        if (due(book)) start(context, id, quiet = true) else if (records(book).isNotEmpty()) start(context, id, cutOnly = true)
    }

    /** A shot was stored: its pages are made at once, behind the camera, without a dialog. Any thread. */
    fun kick(context: Context, id: String) {
        val app = context.applicationContext
        post { val book = ProjectStore.get(id); if (running == null && book != null && due(book)) start(app, id, quiet = true) }
    }

    /**
     * Starts the work on a book; nothing happens while one is in work. With [cutOnly] nothing new is made: the pages there
     * are cut again. A [quiet] run shows no dialog and reports no end, unless its dialog is asked for on the way.
     */
    fun start(context: Context, id: String, cutOnly: Boolean = false, quiet: Boolean = false) {
        if (running != null) return
        val app = context.applicationContext
        running = id; step = if (cutOnly) CUTTING else FINDING; done = 0; total = 0; stop = false; stopping = false; failure = "" to ""
        fraction = 0f; made = 0; latest = emptyList(); began = System.currentTimeMillis(); outcome = null
        this.quiet = quiet || cutOnly; shown = !this.quiet; watched = shown
        // The notice of a service keeps the work alive while the app is out of sight.
        if (!cutOnly) runCatching { app.startForegroundService(android.content.Intent(app, PagesService::class.java)) }
        thread(name = "pages") {
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            val error = runCatching { run(app, id, cutOnly) }.exceptionOrNull()
            if (error != null) Diag.note(app, "pages\tfailed\t$error")
            post {
                failure = if (error == null) "" to "" else id to error.toString().take(200)
                val book = ProjectStore.get(id)
                if (watched && book != null) {
                    val all = pages(book)
                    outcome = Outcome(id, book.name, all.count { it.file != null }, all.count { it.file == null }, (System.currentTimeMillis() - began) / 1000, stop && error == null, error?.toString()?.take(200) ?: "")
                } else shown = false
                if (error == null && !stop) fraction = 1f
                val stopped = stop
                stopping = false; running = null
                // a shot that came in as the run ended
                if (!stopped && error == null && outcome == null) kick(app, id)
                // a correction set while the run was in work
                again?.let { wanted -> again = null; if (!stopped && running == null && !capturing) fixed(app, wanted) }
            }
        }
    }

    init {
        // Inside a shot's work too, at every step: while a picture is on its way from the press to its file, the work waits.
        shiroikuma.sosa.process.Breath.hook = { while (capturing && !stop && shiroikuma.sosa.capture.ShotWriter.pending > 0) Thread.sleep(15) }
    }

    /**
     * The thread's place in the queue for the processor. Behind the camera, and with the app out of sight, it is a background thread —
     * which this phone keeps to its small cores: two such threads made a shot's pages in 8.7 s each, one in 4.5 s (trace of
     * 2026-12-20). With the book on the screen and the camera closed nothing has to be spared, and the work takes an ordinary place.
     */
    /**
     * How many shots are in work at a time with the camera closed. A shot's pages took 2.4 s with three, 1.7 s with four, about 1.4 s
     * with five and 1.5 to 1.7 s with six (trace of 2026-12-20, +020, six shots per count — a thin measure; the measuring run
     * now gives each count a quarter of the book).
     */
    private const val THREADS = 5

    /** The reader of the pages' text, made at the first page that is read and kept: its networks take seconds to load. */
    private var reader: shiroikuma.sosa.ocr.Reader? = null

    private fun pace() {
        runCatching { Process.setThreadPriority(if (capturing || !shiroikuma.sosa.MainActivity.inFront) Process.THREAD_PRIORITY_BACKGROUND else 4) }
    }

    private fun post(block: () -> Unit) { android.os.Handler(android.os.Looper.getMainLooper()).post(block) }

    /** Before each piece of work: the camera comes first. While it is open nothing starts as long as a shot is being written. */
    private fun giveWay() {
        while (capturing && !stop && shiroikuma.sosa.capture.ShotWriter.pending > 0) Thread.sleep(40)
        pace()
    }

    private fun run(context: Context, id: String, cutOnly: Boolean) {
        val work = ProjectStore.work(id) ?: error("no storage"); val pages = ProjectStore.pages(id) ?: error("no storage")
        check(opencv) { "OpenCV did not load" }
        val seg = segmenter ?: Segmenter(context.assets.open("fairscan-segmentation-model.onnx").use { it.readBytes() }).also { segmenter = it }
        val pipe = Pipeline(seg, work, pages)
        val began = System.currentTimeMillis()
        var book = ProjectStore.get(id) ?: return
        // With the capture's trace on, every step of a shot's work is timed, and the trace says what the work has to run on.
        Steps.on = Diag.captureOn
        if (Steps.on) {
            Steps.cpu = { android.os.SystemClock.currentThreadTimeMillis() }
            Steps.core = { runCatching { File("/proc/thread-self/stat").readText().substringAfterLast(')').trim().split(' ')[36].toInt() }.getOrDefault(-1) }
            val cores = (0 until Runtime.getRuntime().availableProcessors()).joinToString(" ") { n -> runCatching { File("/sys/devices/system/cpu/cpu$n/cpufreq/cpuinfo_max_freq").readText().trim().toLong() / 1000 }.getOrDefault(-1).toString() }
            Diag.note(context, "pages\trun\tcores MHz $cores\topencv threads ${runCatching { org.opencv.core.Core.getNumThreads() }.getOrDefault(-1)}\tcamera open $capturing\tin front ${shiroikuma.sosa.MainActivity.inFront}")
        }
        // a record made by an older way of finding the book is not kept: its shot is done again
        val records = HashMap<String, ShotRecord>(); records(book).forEach { if (current(book, it) || cutOnly) records[it.shot] = it }
        fun ordered() = book.shots.mapNotNull { records[it.file] }
        fun save() { val text = RecordsJson.encode(ordered()).toString(); ProjectStore.update(id) { it.copy(pages = text) } }
        fun picture(shot: shiroikuma.sosa.project.Shot) = ProjectStore.original(id, shot)?.let { Pipeline.upright(it, shot.uprightTurn) } ?: error("the shot cannot be read")
        /**
         * The text of every page that is not read as it stands. The pages are there and stay as they are: the reading makes room
         * as soon as something else is asked for — a new shot ([behind] the camera also the camera's closing, after which the cut
         * comes first), a correction by hand, "Stop". False where it ended for a new shot.
         */
        fun reading(behind: Boolean): Boolean {
            val now = ProjectStore.get(id) ?: return true
            class Due(val whole: File, val turn: Int, val tag: String)
            val todo = pages(now).mapNotNull<BookPage, Due> { pg ->
                if (pg.out) return@mapNotNull null
                val w = whole(id, pg) ?: return@mapNotNull null
                val turn = pg.fix?.turn ?: 0; val tag = Texts.tag(now, pg.fix)
                if (Texts.current(w, turn, tag)) null else Due(w, turn, tag)
            }
                // first the pages whose last reading was bad: after a remake of the whole book the list 白い熊 was working
                // on is back within the first minute, not when the reading reaches each of them (2026-12-23)
                .let { all -> val bad = all.filter { runCatching { Texts.kept(it.whole)?.bad == true }.getOrDefault(false) }.toSet(); all.sortedBy { if (it in bad) 0 else 1 } }
                .toMutableList()
            if (todo.isEmpty()) return true
            fun shots(): Boolean = ProjectStore.get(id)?.shots?.any { records[it.file]?.time != it.time } ?: true
            fun room(): Boolean = stop || again != null || (behind && !capturing) || shots()
            if (room()) return !shots()
            fun bytes(name: String) = context.assets.open("ocr/$name").use { it.readBytes() }
            fun maker(threads: Int = 1, latin: String = "latin.onnx") = shiroikuma.sosa.ocr.Reader({ bytes(it) }, { bytes(it).toString(Charsets.UTF_8) }, threads, latinNet = latin)
            val plain = reader ?: maker().also { reader = it }
            val began2 = System.currentTimeMillis()
            post { step = READING; done = 0; total = todo.size; fraction = 0f }
            val finished = java.util.concurrent.atomic.AtomicInteger(0)
            /** One way of reading: its name for the trace, its reader, the pages at a time, and whether its threads take an ordinary place. */
            class Way(val name: String, val reader: shiroikuma.sosa.ocr.Reader, val atATime: Int, val ordinary: Boolean = false, val own: Boolean = false)
            // One page at a time: on this phone more of them only share the same core (0.1.0+002: 15 s a page alone, 30 s
            // each with two, 45 s each with five). With the trace on and enough to read, the run is a measurement: a third
            // of the pages each a different way.
            // ONNX Runtime's XNNPACK engine is not among them: 0.1.0+003 fell with a SIGSEGV inside it at the first line.
            // Five pages at a time at an ordinary priority is the fastest way measured (0.1.0+004: 6.5 s a page of text;
            // four threads inside one page 12 s, two pages with four threads each 9 s).
            val ways = listOf(Way("plain", plain, THREADS, ordinary = true))
            for ((w, way) in ways.withIndex()) {
                val part = todo.subList(w * todo.size / ways.size, (w + 1) * todo.size / ways.size)
                val next = java.util.concurrent.atomic.AtomicInteger(0); val t0 = System.currentTimeMillis(); val before = finished.get()
                fun worker(k: Int) {
                    while (!room()) {
                        val at = part.getOrNull(next.getAndIncrement()) ?: return
                        giveWay()
                        if (way.ordinary) runCatching { Process.setThreadPriority(0) }
                        Steps.begin()
                        val kept = try { Texts.read(way.reader, at.whole, at.turn, at.tag) { shiroikuma.sosa.process.Breath.take(); if (room()) throw Texts.Yield() } } catch (e: Texts.Yield) { return }
                        Diag.note(context, "pages\ttext\t${at.whole.name}\t${kept.ms} ms\t${kept.language}\t${kept.lines} lines\t${Thread.currentThread().name}\t${way.name}\t${Steps.take()}\t${kept.error}")
                        val n = finished.incrementAndGet()
                        post { done = n; fraction = n.toFloat() / todo.size; read++ }
                    }
                }
                val others = (1 until way.atATime).map { k -> thread(name = "pages-${k + 1}") { runCatching { worker(k) } } }
                runCatching { worker(0) }; others.forEach { it.join() }
                if (way.own) runCatching { way.reader.close() }
                Diag.note(context, "pages\ttexts\t${way.name}\t${finished.get() - before} of ${part.size} pages\t${System.currentTimeMillis() - t0} ms\tat a time ${way.atATime}\tcamera open $capturing")
                if (room()) break
            }
            Diag.note(context, "pages\ttexts\tall\t${finished.get()} of ${todo.size} pages\t${System.currentTimeMillis() - began2} ms")
            return !shots()
        }
        // Shots may come in while the work runs: it goes round until none is left.
        while (!cutOnly) {
            book = ProjectStore.get(id) ?: return
            val times = book.shots.associate { it.file to it.time }
            records.keys.retainAll { times[it] == records[it]?.time }       // a shot deleted or taken again
            // 1. the book in every shot that has no record yet
            //    — and the older records whose pages' grey tones were never measured, which are only measured
            val fresh = book.shots.filter { s -> records[s.file]?.let { untold(it) } ?: true }
            // A shot's pages take about four times as long as finding the book in it.
            var planned = fresh.count { it.file !in records } + records.values.count { r -> r.found && r.pages.any { !it.done } }
            var first = 0
            fun far(second: Int) { val f = (first + 4f * second) / maxOf(1f, fresh.size + 4f * planned) * 0.97f; post { fraction = f.coerceIn(0f, 0.97f) } }
            post { step = FINDING; done = 0; total = fresh.size }
            // With the camera closed several shots are looked at at a time, as in the second pass; with it open, one.
            val nextFresh = java.util.concurrent.atomic.AtomicInteger(0); val foundSoFar = java.util.concurrent.atomic.AtomicInteger(0)
            val start = book
            fun finder(k: Int) {
                if (k > 0) pace()
                while (!stop && !(k > 0 && capturing)) {
                    val shot = fresh.getOrNull(nextFresh.getAndIncrement()) ?: return
                    giveWay()
                    if (stop) return
                    val t = System.currentTimeMillis()
                    val old = synchronized(records) { records[shot.file] }
                    val rec = if (old != null) told(id, old, fixes(start), runCatching { val p = picture(shot); try { pipe.tones(old, p) } finally { p.release() } }.getOrNull())
                    else try { val p = picture(shot); try { if (shot.given) pipe.given(shot.file, shot.time, p) else pipe.first(shot.file, shot.time, p, start.framing == Framing.SINGLE, start.outline(shot.file), shot.only) } finally { p.release() } }
                    catch (e: Throwable) { ShotRecord(shot.file, shot.time, false, error = e.toString().take(200), foundBy = Pipeline.FOUND_BY) }
                    Diag.note(context, "pages\tfirst\t${shot.file}\t${System.currentTimeMillis() - t} ms")
                    synchronized(records) { records[shot.file] = rec; save() }
                    val n = foundSoFar.incrementAndGet()
                    first = n; far(0); post { done = n }
                }
            }
            val finders = if (!capturing && fresh.size > 1) (1 until THREADS).map { k -> thread(name = "pages-find-${k + 1}") { runCatching { finder(k) } } } else emptyList()
            finder(0); finders.forEach { it.join() }
            if (stop) return
            // 2. the pages, by what the book as a whole says so far of which of them are colour pages
            val found = ordered().filter { it.found }
            val (kinds, colourBook) = Pipeline.decide(found, fixes(book))
            val due = found.withIndex().filter { (i, r) -> r.pages.withIndex().any { (j, p) -> !Pipeline.made(p, kinds[i][j], !colourBook) } }
            // Behind the camera, with every page made, their text is read — until a new shot comes in.
            if (fresh.isEmpty() && due.isEmpty()) { if (capturing && !reading(true)) continue; break }
            planned = due.size; far(0)
            post { step = MAKING; done = 0; total = due.size }
            // With the camera closed [THREADS] shots are in work at a time; with it open, one.
            val next = java.util.concurrent.atomic.AtomicInteger(0); val finished = java.util.concurrent.atomic.AtomicInteger(0)
            val now = book
            // With the trace on and enough to make, the run is a measurement as well: the first six shots by three threads, the next
            // six by four, six more by five, and the rest by six.
            val trial = Steps.on && !capturing && due.size >= 24
            // the measuring run: a quarter of the book each with three, four, five and six shots in work at a time
            fun phase(n: Int): Int = if (!trial) -1 else (n * 4 / due.size).coerceIn(0, 3)
            fun workers(phase: Int): Int = if (phase < 0) THREADS else 3 + phase
            var noted = -1
            fun worker(k: Int) {
                if (k > 0) pace()
                while (!stop && !(k > 0 && capturing)) {
                    // a thread the phase has no use for yet waits its turn
                    while (true) { val n = next.get(); if (n >= due.size || stop) return; if (k < workers(phase(n))) break; Thread.sleep(50) }
                    val place = next.getAndIncrement()
                    val at = due.getOrNull(place) ?: return
                    if (trial) synchronized(finished) {
                        val ph = phase(place)
                        if (ph != noted) { noted = ph; Diag.note(context, "pages\tphase\t$ph\tthreads ${workers(ph)}\topencv single\tfrom shot ${at.value.shot}") }
                    }
                    giveWay()
                    if (stop) return
                    val t = System.currentTimeMillis(); val r = at.value
                    Steps.begin()
                    val made2 = try { val shot = now.shots.first { it.file == r.shot }; val p = picture(shot); Steps.mark("read"); try { if (r.given) pipe.givenPage(r, p, ProjectStore.original(id, shot) ?: error("the page cannot be read"), kinds[at.index][0], !colourBook) else pipe.second(r, p, kinds[at.index], !colourBook) } finally { p.release() } }
                    catch (e: Throwable) { r.copy(pages = r.pages.map { it.copy(done = true, file = "", error = e.toString().take(200)) }) }
                    Diag.note(context, "pages\tsecond\t${r.shot}\t${System.currentTimeMillis() - t} ms")
                    // where the time went, step by step: on the clock / of the processor @ the core at the step's end
                    Steps.take().takeIf { it.isNotEmpty() }?.let { Diag.note(context, "pages\tsteps\t${r.shot}\t${Thread.currentThread().name}\t$it") }
                    // what the dialog shows of the page just made: a colour page itself, a text page's clean picture before its cut
                    val fresh2 = made2.pages.filter { it.done && it.error.isEmpty() }.map { if (it.colour) File(pages, it.file) else File(work, "${r.name}_${it.side}.bw.png") }
                    synchronized(records) { records[r.shot] = made2; save() }
                    val n = finished.incrementAndGet()
                    far(n); post { done = n; made += fresh2.size; latest = (latest + fresh2).takeLast(4) }
                }
            }
            val others = if (!capturing && due.size > 1) (1 until if (trial) 6 else THREADS).map { k -> thread(name = "pages-${k + 1}") { runCatching { worker(k) } } } else emptyList()
            worker(0); others.forEach { it.join() }
            if (stop) return
        }
        // 3. the cut of the text pages, by the book's own frame and its switch for page numbers. It is a matter of the whole book:
        //    while the camera is open it waits, and is made when the camera closes.
        if (stop || (capturing && !cutOnly)) return
        post { step = CUTTING; done = 0; total = 0; if (!cutOnly) fraction = 0.97f }
        val t = System.currentTimeMillis()
        book = ProjectStore.get(id) ?: return
        // the blurred shots, as the review marks them: their pages do not count for the book's size
        val blurred = book.shots.filter { book.blurred(it, shiroikuma.sosa.sk.SkUi.size(shiroikuma.sosa.sk.SkSize.BLUR_SHARE), edgePercent = shiroikuma.sosa.sk.SkUi.size(shiroikuma.sosa.sk.SkSize.BLUR_EDGE)) }.map { it.file }.toSet()
        pipe.third(ordered(), book.pageNumbers, fixes(book), blurred, book.base).forEach { records[it.shot] = it }
        save()
        // a page no record names any more — of a shot taken again, or found differently — is cleared away
        val named = ordered().flatMap { r -> r.pages.map { it.file } }.toSet()
        pages.listFiles()?.forEach { if (it.isFile && it.name !in named) it.delete() }
        Diag.note(context, "pages\tthird\t${System.currentTimeMillis() - t} ms\tall\t${System.currentTimeMillis() - began} ms")
        // 4. the text of the pages
        if (!stop) reading(false)
    }
}
