package shiroikuma.sosa.work

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.core.MatOfInt
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import shiroikuma.sosa.export.Export
import shiroikuma.sosa.export.G4
import shiroikuma.sosa.export.PdfPeek
import shiroikuma.sosa.process.Given
import shiroikuma.sosa.project.FocusMode
import shiroikuma.sosa.project.ProjectStore
import shiroikuma.sosa.project.Shot
import java.io.ByteArrayInputStream
import java.io.File
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * A PDF taken in as a new book: every page of it becomes a page of the book as it is ([Given]) — a book scanned in part
 * elsewhere need not be scanned again; shots are added to it, and it is exported anew. The file comes from the app's own
 * picker, or is shared to the app, or opened with it. The screen is [shiroikuma.sosa.ui.ImportDialog].
 *
 * A page's picture is stored in "originals/" like a shot. Where the page is one picture and nothing else, that picture itself
 * is taken out of the file: a JPEG byte for byte, a black-and-white picture in the way of fax bit for bit — so a book of this
 * app's own making comes back exactly as it went out. Any other page is stored as the system draws it, at the size of the
 * picture it holds, or at 300 points an inch where it holds none or several — print as a PNG, a picture as a JPEG. What the
 * system draws is never exact to the point (the phone's renderer smooths and shifts by a fraction of one; on 2026-12-20, 84
 * of 97 pages of print came back changed that way), which is why a page's own picture is taken wherever there is one.
 */
object Importer {
    /** A file that was read and waits for the word to go: its [name], how many [pages] it has, and what it says of its title and author. */
    class Offer(val file: File, val name: String, val pages: Int, val title: String, val author: String, val peek: PdfPeek.Found)

    /** How it ended: the new [book], or none — stopped, or failed with [error] ([LOCKED], [UNREADABLE], or what the system said). */
    /** How an import ended; [drawn] of its [pages] could not be taken as the pictures they are in the file, and were drawn. */
    class Outcome(val book: String?, val name: String, val pages: Int, val stopped: Boolean, val error: String, val drawn: Int = 0, /** How many pages came with their text. */ val texts: Int = 0)

    /** How many pages of the import in work were drawn instead of taken as they are. */
    private var redrawn = 0

    const val LOCKED = "locked"; const val UNREADABLE = "unreadable"

    var reading by mutableStateOf(false); private set
    var offer by mutableStateOf<Offer?>(null); private set
    var writing by mutableStateOf(false); private set
    var done by mutableStateOf(0); private set
    var total by mutableStateOf(0); private set
    var stopping by mutableStateOf(false); private set
    /** The pages are all in; the book's records and page files are being made. */
    var finishing by mutableStateOf(false); private set
    var outcome by mutableStateOf<Outcome?>(null); private set

    @Volatile private var stop = false

    private fun post(block: () -> Unit) { Handler(Looper.getMainLooper()).post(block) }
    private fun room(context: Context) = File(context.cacheDir, "import")
    /** The copy of the file is cleared away. */
    private fun clear(context: Context) { runCatching { room(context).deleteRecursively() } }

    /** Reads the file at [uri]; false while another one is in work. What was read is offered in the dialog. */
    fun take(context: Context, uri: Uri): Boolean {
        if (reading || writing) return false
        val app = context.applicationContext
        offer = null; outcome = null; stop = false; stopping = false; reading = true
        thread(name = "import-read") {
            var name = ""
            val read = runCatching {
                name = runCatching { app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } }.getOrNull()
                    ?: uri.lastPathSegment?.substringAfterLast('/') ?: ""
                // the system's reader wants a file it can move about in: the PDF is copied into the app's own room first
                clear(app)
                val file = File(room(app).apply { mkdirs() }, "in.pdf")
                (app.contentResolver.openInputStream(uri) ?: error(UNREADABLE)).use { from ->
                    file.outputStream().use { to -> val buf = ByteArray(1 shl 16); while (!stop) { val n = from.read(buf); if (n < 0) break; to.write(buf, 0, n) } }
                }
                check(!stop) { "stopped" }
                val pages = try { open(file).use { it.pageCount } } catch (e: SecurityException) { error(LOCKED) } catch (e: java.io.IOException) { error(UNREADABLE) }
                check(pages > 0) { UNREADABLE }
                val peek = PdfPeek.read(file) { !stop }
                Offer(file, name, pages, peek.title.ifBlank { name.replace(Regex("\\.pdf$", RegexOption.IGNORE_CASE), "") }, peek.author, peek)
            }
            post {
                reading = false; stopping = false
                if (stop) { clear(app); return@post }
                read.onSuccess { offer = it }.onFailure { e -> clear(app); outcome = Outcome(null, name, 0, false, e.message?.take(300) ?: e.toString().take(300)) }
            }
        }
        return true
    }

    private fun open(file: File): PdfRenderer {
        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        return try { PdfRenderer(fd) } catch (e: Throwable) { runCatching { fd.close() }; throw e }
    }

    fun stop() { if (reading || writing) { stop = true; stopping = true } }

    /** Leaves the import: what was offered is given up, an end is acknowledged. Not while pages are being taken in. */
    fun close(context: Context) { if (!writing && !reading) { offer = null; outcome = null; clear(context.applicationContext) } }

    /** Takes the offered file in as a new book named [title]. */
    fun start(context: Context, title: String, author: String) {
        val o = offer ?: return
        if (writing) return
        val app = context.applicationContext
        val book = (if (Processor.opencv) ProjectStore.create(title.trim().ifBlank { o.title }) else null)
            ?: run { offer = null; clear(app); outcome = Outcome(null, o.name, 0, false, "no storage"); return }
        if (author.isNotBlank()) ProjectStore.update(book.id) { it.copy(author = author.trim()) }
        // what the file says of the book beside its title and author
        o.peek.tags.let { t -> if (t.tags.isNotBlank() || t.language.isNotBlank() || t.published.isNotBlank() || t.date.isNotBlank() || t.publisher.isNotBlank())
            ProjectStore.update(book.id) { it.copy(tags = t.tags, tongue = t.language, published = t.published, added = t.date, publisher = t.publisher) } }
        offer = null; stop = false; stopping = false; finishing = false; done = 0; redrawn = 0; total = o.pages; writing = true
        thread(name = "import") {
            val error = runCatching {
                pages(o, book.id)
                // The book is put together before the import says it is done: its pages are made from what came in — which for
                // such pages is no more than copying —, so that nothing is left to run when the book is opened.
                if (!stop) {
                    finishing = true
                    val begun = java.util.concurrent.CountDownLatch(1)
                    post { Processor.start(app, book.id, quiet = true); begun.countDown() }
                    begun.await()
                    while (Processor.running == book.id && Processor.step != Processor.READING) { if (stop) Processor.stop(); Thread.sleep(80) }
                }
            }.exceptionOrNull()
            post {
                clear(app)
                if (error != null || stop) {
                    // a book that is not whole is not left behind
                    ProjectStore.delete(book.id)
                    outcome = Outcome(null, book.name, done, error == null, error?.let { it.message?.take(300) ?: it.toString().take(300) } ?: "")
                } else {
                    outcome = Outcome(book.id, book.name, done, false, "", redrawn, texts)
                    // where another book's pages were in work just then, this one's are made behind it
                    Processor.kick(app, book.id)
                }
                writing = false; stopping = false; finishing = false
            }
        }
    }

    /** How many pages of the import in work came with their text. */
    @Volatile var texts = 0; private set

    private fun pages(o: Offer, id: String) {
        texts = 0
        val originals = ProjectStore.originals(id) ?: error("no storage"); val thumbs = ProjectStore.thumbs(id) ?: error("no storage")
        open(o.file).use { pdf ->
            val n = pdf.pageCount
            // one picture a page, and one size a page: then the file's order is taken for the pages' — and checked page by page
            val images = o.peek.images.takeIf { it.size == n }; val boxes = o.peek.boxes.takeIf { it.size == n }
            val trust = booleanArrayOf(true)
            val fresh = ArrayList<Shot>()
            // The sides this app wrote into the file come with the pages, so that the book written again pairs them as before:
            // kept as a page's side set by hand, where it is not a page that stands alone. Only a list that names every page counts.
            val sides = o.peek.sides.takeIf { it.length == n }
            val faces = ArrayList<shiroikuma.sosa.process.Fix>()
            fun hand() { if (fresh.isNotEmpty()) { val some = fresh.toList(); val set = faces.toList(); fresh.clear(); faces.clear(); ProjectStore.update(id) { it.copy(shots = it.shots + some, fixes = it.fixes + set) } } }
            for (i in 0 until n) {
                if (stop) return
                val shot = pdf.openPage(i).use { page -> one(o.file, page, images?.get(i), boxes?.get(i), originals, thumbs, "%04d".format(i + 1), trust) }
                // The text this app laid over the page comes with it, and is kept as it is: the page is not read again.
                if (boxes != null && shot.width > 0 && shot.height > 0) runCatching {
                    val words = PdfPeek.words(o.file, o.peek, i)
                    if (words.isNotEmpty()) { Texts.give(ProjectStore.texts(id) ?: error("no storage"), shot.file.substringBeforeLast('.') + "_S", Export.said(words, boxes[i][0], boxes[i][1]), shot.width, shot.height); texts++ }
                }
                fresh.add(shot)
                sides?.get(i)?.takeIf { it == 'L' || it == 'R' }?.let { faces.add(shiroikuma.sosa.process.Fix(shot.file, shot.time, "S", face = it.toString())) }
                if (fresh.size >= 10) hand()
                done = i + 1
            }
            hand()
        }
    }

    /** How light each point of a picture is, 0 to 255. */
    private fun luma(b: Bitmap): IntArray {
        val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        for (i in px.indices) { val c = px[i]; px[i] = (((c shr 16) and 255) * 77 + ((c shr 8) and 255) * 150 + (c and 255) * 29) shr 8 }
        return px
    }

    /**
     * How far two pictures of [w] by [h] points are apart: the mean difference of their blocks of sixteen points a side (of 255).
     * That the system draws a page smoothed and a point aside counts for little so (under 1 on the pages of 2026-12-20);
     * another page of the same book is 30 away.
     */
    private fun apart(a: IntArray, b: IntArray, w: Int, h: Int): Double {
        val bw = w / 16; val bh = h / 16
        if (bw == 0 || bh == 0) return 255.0
        var sum = 0L
        for (by in 0 until bh) for (bx in 0 until bw) {
            var d = 0
            for (y in by * 16 until by * 16 + 16) { val row = y * w; for (x in bx * 16 until bx * 16 + 16) d += a[row + x] - b[row + x] }
            sum += abs(d)
        }
        return sum / 256.0 / (bw * bh)
    }

    /** The small copy of a picture for the grids, as a shot has one. */
    private fun small(from: Bitmap): Bitmap {
        val k = 360f / maxOf(from.width, from.height)
        return if (k < 1f) Bitmap.createScaledBitmap(from, maxOf(1, (from.width * k).roundToInt()), maxOf(1, (from.height * k).roundToInt()), true) else from.copy(Bitmap.Config.ARGB_8888, false)
    }

    private fun thumb(from: Bitmap, target: File) { val s = small(from); try { target.outputStream().use { s.compress(Bitmap.CompressFormat.JPEG, 82, it) } } finally { s.recycle() } }

    /**
     * One page into the book's originals, with its small copy; the shot that stands for it. [trust] says whether the file's
     * pictures are still taken for its pages', one for one; a page that shows another picture than the one in its place ends that.
     */
    private fun one(pdf: File, page: PdfRenderer.Page, image: PdfPeek.Image?, box: DoubleArray?, originals: File, thumbs: File, name: String, trust: BooleanArray): Shot {
        val pw = page.width; val ph = page.height
        fun like(w: Int, h: Int) = abs(w.toDouble() / h - pw.toDouble() / ph) < 0.02 * pw / ph
        // the page's size as the file says it, finer than the system's whole points — where the two agree
        val wide = box?.takeIf { abs(it[0] - pw) <= 1 && abs(it[1] - ph) <= 1 }?.get(0) ?: pw.toDouble()
        val high = box?.takeIf { abs(it[0] - pw) <= 1 && abs(it[1] - ph) <= 1 }?.get(1) ?: ph.toDouble()
        // how fine the picture is on its page: with that the page keeps its size when the book is exported again
        fun shot(file: String, w: Int, h: Int) = Shot(file, 0, 0, System.currentTimeMillis(), FocusMode.CONTINUOUS, edge = -2.0, width = w, height = h, given = true, density = w / (wide / 72.0))
        /**
         * The page drawn into [w] by [h] points. The system's renderer first lays a page onto its size in whole points, the
         * part of a point cut off — a page of 363.84 by 584.88 onto 363 by 584 —, and only then applies the scale it is given:
         * so the scale that fills the picture is counted from the whole points. (+030 counted it from the page's true size;
         * every page then came out smaller by that part of a point, up to seven points of the picture at its far corner, and
         * 35 of 97 pages of print failed the check below.) [fine] counts from the true size after all, for a renderer that
         * does not cut.
         */
        fun drawn(w: Int, h: Int, fine: Boolean = false): Bitmap {
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); b.eraseColor(Color.WHITE)
            val sx = w / (if (fine) wide else pw.toDouble()); val sy = h / (if (fine) high else ph.toDouble())
            page.render(b, null, Matrix().apply { setScale(sx.toFloat(), sy.toFloat()) }, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
            return b
        }
        /** The page drawn at the size of [own] — a picture of [w] by [h], its points' lightness —, and how far the two are apart; of the two ways to draw it, the nearer. */
        fun seen(own: IntArray, w: Int, h: Int): Pair<Double, Bitmap> {
            val a = drawn(w, h); val far = apart(own, luma(a), w, h)
            if (far < SAME || (wide == pw.toDouble() && high == ph.toDouble())) return far to a
            val b = drawn(w, h, fine = true); val other = apart(own, luma(b), w, h)
            return if (other < far) { a.recycle(); other to b } else { b.recycle(); far to a }
        }
        /** Whether the page, drawn, is the picture: [far] apart at most [SAME]. Far more than that, and the file's order is not the pages'. */
        fun same(far: Double): Boolean { if (far > OTHER) trust[0] = false; return far < SAME }
        val im = image?.takeIf { like(it.width, it.height) }

        // 1. The page is one picture: that picture is the page — once the page, drawn, has shown that it is this picture and stands as it does.
        if (im != null && trust[0] && im.jpeg) runCatching {
            val bytes = PdfPeek.bytes(pdf, im) ?: return@runCatching
            val shape = Export.jpegShape(bytes) ?: return@runCatching
            if (shape[0] != im.width || shape[1] != im.height || (shape[2] != 1 && shape[2] != 3)) return@runCatching
            val turn = ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            if (turn != ExifInterface.ORIENTATION_NORMAL && turn != ExifInterface.ORIENTATION_UNDEFINED) return@runCatching
            val longer = maxOf(im.width, im.height)
            val own = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = if (longer >= 6400) 4 else if (longer >= 1600) 2 else 1 }) ?: return@runCatching
            val (far, seen) = seen(luma(own), own.width, own.height)
            try {
                if (same(far)) {
                    val file = "$name.jpg"
                    File(originals, file).writeBytes(bytes); thumb(own, File(thumbs, file))
                    return shot(file, im.width, im.height)
                }
            } finally { own.recycle(); seen.recycle() }
        }
        if (im != null && trust[0] && im.fax) runCatching {
            val points = PdfPeek.bytes(pdf, im)?.let { G4.decode(it, im.width, im.height) } ?: return@runCatching
            // compared at a size that fits the memory: every k-th point of the picture's blocks against the page drawn k times smaller
            var k = 1; while ((im.width / k).toLong() * (im.height / k) > 6_000_000L) k++
            val w = im.width / k; val h = im.height / k
            if (w < 16 || h < 16) return@runCatching
            val own = IntArray(w * h)
            for (y in 0 until h) for (x in 0 until w) {
                var sum = 0
                for (dy in 0 until k) { val row = (y * k + dy) * im.width + x * k; for (dx in 0 until k) sum += points[row + dx].toInt() and 0xFF }
                own[y * w + x] = sum / (k * k)
            }
            val (far, seen) = seen(own, w, h)
            try {
                if (same(far)) {
                    val file = "$name.png"
                    val m = Mat(im.height, im.width, org.opencv.core.CvType.CV_8U)
                    try { m.put(0, 0, points); check(Imgcodecs.imwrite(File(originals, file).absolutePath, m)) { "the page could not be stored: $file" } } finally { m.release() }
                    thumb(seen, File(thumbs, file))
                    return shot(file, im.width, im.height)
                }
            } finally { seen.recycle() }
        }

        // 2. The page as the system draws it: at the size of its picture, or at 300 points an inch.
        var w: Int; var h: Int
        if (im != null) { w = im.width; h = im.height }
        else if (image != null && like(image.height, image.width)) { w = image.height; h = image.width }      // a page turned on its side
        else { val k = minOf(DENSITY / 72.0, LONGEST / maxOf(pw, ph).toDouble()); w = (pw * k).roundToInt(); h = (ph * k).roundToInt() }
        if (w.toDouble() * h > MOST) { val k = sqrt(MOST / (w.toDouble() * h)); w = (w * k).toInt(); h = (h * k).toInt() }
        w = maxOf(1, w); h = maxOf(1, h)
        redrawn++
        val bitmap = drawn(w, h)
        val rgba = Mat(); val bgr = Mat(); val grey = Mat(); val how = MatOfInt(Imgcodecs.IMWRITE_JPEG_QUALITY, 95)
        var little: Bitmap? = null
        try {
            // each copy of a large page is let go as soon as the next one stands
            little = small(bitmap)
            Utils.bitmapToMat(bitmap, rgba); bitmap.recycle()
            Imgproc.cvtColor(rgba, bgr, Imgproc.COLOR_RGBA2BGR); rgba.release()
            val kind = Given.kind(bgr)
            if (kind != Given.COLOUR) Imgproc.cvtColor(bgr, grey, Imgproc.COLOR_BGR2GRAY)
            val file = name + if (kind == Given.TEXT) ".png" else ".jpg"
            val ok = when (kind) {
                Given.TEXT -> Imgcodecs.imwrite(File(originals, file).absolutePath, grey)
                Given.GREY -> Imgcodecs.imwrite(File(originals, file).absolutePath, grey, how)
                else -> Imgcodecs.imwrite(File(originals, file).absolutePath, bgr, how)
            }
            check(ok) { "the page could not be stored: $file" }
            File(thumbs, file).outputStream().use { little.compress(Bitmap.CompressFormat.JPEG, 82, it) }
            return shot(file, w, h)
        } finally { little?.recycle(); if (!bitmap.isRecycled) bitmap.recycle(); rgba.release(); bgr.release(); grey.release(); how.release() }
    }

    /** A page, drawn, is the picture in its place where the two are less than this apart ([apart]) … */
    private const val SAME = 3.5
    /** … and plainly another page's where they are more than this apart. */
    private const val OTHER = 12.0
    /** A page without a picture of its own size is drawn at this many points an inch, its longer side at most [LONGEST] points … */
    private const val DENSITY = 300; private const val LONGEST = 4200
    /** … and no page with more points than this. */
    private const val MOST = 20e6
}
