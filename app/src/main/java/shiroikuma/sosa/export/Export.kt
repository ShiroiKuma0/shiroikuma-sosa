package shiroikuma.sosa.export

import org.opencv.core.Mat
import org.opencv.core.MatOfByte
import org.opencv.core.MatOfInt
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import java.io.File
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A book's pages written as one PDF ([Pdf]): a page of print as a black-and-white fax picture ([G4]), a colour or grey page
 * as a JPEG. How large the pictures go in, and how hard the JPEGs are pressed, is the book's quality ([Level]).
 *
 * Kotlin on OpenCV only — nothing of Android: the PC harness runs it as it is.
 */
object Export {
    /**
     * One page that goes into the book: its picture as the pages were made, whether it is black-and-white print, and how fine
     * the picture is, in points an inch ([density]) — [fineness] for a page made from a shot, its own for a page that came out of
     * a PDF. The fineness says how large the page is on paper. [side] is where the page lies in the open book: `L`, `R`, or
     * `S` for a page that stands alone ([sides]).
     */
    class Page(val file: File, val text: Boolean, val density: Double = FINE, val said: List<Said> = emptyList(), val side: String = "S")

    /**
     * What the file says of its pages' sides ([Pdf]): a letter a page, or nothing for a book that has no left or right page
     * at all — a reader then pairs the pages as it does those of any other file.
     */
    fun sides(pages: List<Page>): String = pages.joinToString("") { if (it.side == "L" || it.side == "R") it.side else "S" }.takeIf { s -> s.any { it != 'S' } } ?: ""

    /**
     * A line of a page's text as it was read: its four corners (upper left, upper right, lower right, lower left, x and y
     * each) as shares of the page's picture, whether it runs downwards, and what it says.
     */
    class Said(val quad: FloatArray, val upright: Boolean, val text: String)

    /** The lines [said] of a page of [wide] by [high] points, as the text layer takes them. */
    fun words(said: List<Said>, wide: Double, high: Double): List<Words> = said.map { s ->
        val x = DoubleArray(4) { s.quad[2 * it] * wide }; val y = DoubleArray(4) { s.quad[2 * it + 1] * high }
        if (s.upright) Words(x[0], y[0], x[3], y[3], Math.hypot(x[1] - x[0], y[1] - y[0]), s.text)          // down its left edge
        else Words(x[3], y[3], x[2], y[2], Math.hypot(x[0] - x[3], y[0] - y[3]), s.text)                      // along its lower edge
    }

    /**
     * The other way: the lines [words] of a text layer, of a page of [wide] by [high] points, as a page's lines. A line
     * that runs more down than along is taken for one that runs downwards. [words] of what this gives are the same lines.
     */
    fun said(words: List<Words>, wide: Double, high: Double): List<Said> = words.mapNotNull { w ->
        val len = Math.hypot(w.bx - w.ax, w.by - w.ay); if (len <= 0 || wide <= 0 || high <= 0) return@mapNotNull null
        val px = (w.bx - w.ax) / len; val py = (w.by - w.ay) / len          // along the line, in the page
        val nx = py * w.high; val ny = -px * w.high                         // from its lower edge to its upper one
        val down = py > Math.abs(px)
        val x: DoubleArray; val y: DoubleArray
        if (down) { x = doubleArrayOf(w.ax, w.ax + nx, w.bx + nx, w.bx); y = doubleArrayOf(w.ay, w.ay + ny, w.by + ny, w.by) }
        else { x = doubleArrayOf(w.ax + nx, w.bx + nx, w.bx, w.ax); y = doubleArrayOf(w.ay + ny, w.by + ny, w.by, w.ay) }
        Said(FloatArray(8) { if (it % 2 == 0) (x[it / 2] / wide).toFloat() else (y[it / 2] / high).toFloat() }, down, w.text)
    }

    /**
     * A quality: the most points an inch a page of print keeps ([text]) and a colour or grey page keeps ([picture]) — 0 for all
     * it has —, and how a reduced picture is pressed as a JPEG ([jpeg], 1 to 100).
     *
     * A quality is a bound, not a share: a page that is at it already, or under it, goes into the file as it is — print bit for
     * bit, a JPEG byte for byte. So a book that is exported, taken in again and exported again loses nothing the second time
     * (+029 reduced by a share, and the pictures of such a book shrank to three quarters with every round).
     */
    class Level(val text: Double, val picture: Double, val jpeg: Int)

    /** The qualities a book can be exported in, from all there is to the smallest file. */
    val LEVELS = listOf(Level(0.0, 0.0, 0), Level(0.0, 225.0, 85), Level(240.0, 180.0, 78), Level(195.0, 150.0, 70))

    /** A page made from a shot is taken to be this fine, in points an inch: a page of a book then comes out near its true size. */
    const val FINE = 300.0

    /**
     * How fine a page made from a shot is, whose page stands [high] points high where the book's usual page stands [usual].
     * A page has as many points as the book stood large in its shot — the phone held higher or lower, one page taken again by
     * itself filling the shot —, and the book's cut is a share of the page: taken as [FINE] each, the pages of one book came
     * out between 100 and 147 mm wide (白い熊's "Antická atletika", 2026-12-24). So a page is as much finer as it is higher,
     * and comes out at the book's size on paper; its picture stays as it is.
     */
    fun fineness(high: Int, usual: Int): Double = if (high <= 0 || usual <= 0) FINE else (FINE * high / usual).coerceIn(FINE * 0.5, FINE * 3)

    /** The usual height of a book's pages: the middle one; 0 where there is none. */
    fun usual(heights: List<Int>): Int = heights.filter { it > 0 }.sorted().let { if (it.isEmpty()) 0 else it[it.size / 2] }

    /** A page that would keep this share of its size or more is not reduced at all: so little is not worth a second pass over the picture. */
    private const val NEARLY = 0.9

    /** The share of its size a page keeps at [level]: 1 where it goes in as it is. */
    fun keep(page: Page, level: Level): Double {
        val most = if (page.text) level.text else level.picture
        if (most <= 0 || page.density <= 0) return 1.0
        return (most / page.density).let { if (it >= NEARLY) 1.0 else it }
    }
    /** The quality of a book for which none was chosen. */
    const val USUAL = 1

    fun level(i: Int): Level = LEVELS[i.coerceIn(0, LEVELS.size - 1)]

    /** A reduced page of print turns a point to ink from this much ink in it (of 255): rather a stroke too heavy than one lost. */
    private const val INK_FROM = 150.0

    /** A page ready for the file. */
    /** How wide a page is on paper, in points: by the width its picture had before any reducing, and how fine it is. */
    private fun wide(made: Int, page: Page) = made * 72 / fine(page)
    /**
     * How high it is: by the shape of the picture of [w] by [h] points that goes into the file, from the width as the file
     * says it — in hundredths of a point. That is how a file taken in counts it back (the fineness of a page out of a PDF is
     * its picture's width over its page's), so the page keeps its size to the letter from the first round on. Counted from
     * the picture before reducing, the cover of 白い熊's "English" came back 0.08 points lower (2026-12-20).
     */
    private fun high(w: Int, h: Int, made: Int, page: Page) = h * (Math.round(wide(made, page) * 100) / 100.0) / w

    class Coded(val width: Int, val height: Int, val data: ByteArray, val text: Boolean, val grey: Boolean, val wide: Double, val high: Double)

    /** Width, height and number of colours of a JPEG, from its head; null where [data] is none that a PDF takes. */
    fun jpegShape(data: ByteArray): IntArray? {
        if (data.size < 4 || (data[0].toInt() and 0xFF) != 0xFF || (data[1].toInt() and 0xFF) != 0xD8) return null
        var i = 2
        while (i + 9 < data.size) {
            if ((data[i].toInt() and 0xFF) != 0xFF) return null
            val mark = data[i + 1].toInt() and 0xFF
            if (mark == 0xFF) { i++; continue }
            val length = ((data[i + 2].toInt() and 0xFF) shl 8) or (data[i + 3].toInt() and 0xFF)
            // the frame's head: plain, extended or in steps; the other kinds no PDF reader takes
            if (mark in 0xC0..0xC2) return intArrayOf(((data[i + 7].toInt() and 0xFF) shl 8) or (data[i + 8].toInt() and 0xFF), ((data[i + 5].toInt() and 0xFF) shl 8) or (data[i + 6].toInt() and 0xFF), data[i + 9].toInt() and 0xFF)
            if (mark == 0xDA || mark in 0xC3..0xCF && mark != 0xC4 && mark != 0xC8 && mark != 0xCC) return null
            i += 2 + length
        }
        return null
    }

    /** The picture of a page of print at the size of [level] — ink 0, paper 255 —, and the size it was made in. The caller releases it. */
    private fun print(page: Page, level: Level): Pair<Mat, IntArray> {
        val m = Imgcodecs.imread(page.file.absolutePath, Imgcodecs.IMREAD_GRAYSCALE)
        check(!m.empty()) { "the page's picture cannot be read: ${page.file.name}" }
        val made = intArrayOf(m.cols(), m.rows()); val keep = keep(page, level)
        if (keep >= 1.0) return m to made
        val less = Mat()
        try { Imgproc.resize(m, less, Size(max(1.0, (m.cols() * keep).roundToInt().toDouble()), max(1.0, (m.rows() * keep).roundToInt().toDouble())), 0.0, 0.0, Imgproc.INTER_AREA) } finally { m.release() }
        Imgproc.threshold(less, less, INK_FROM, 255.0, Imgproc.THRESH_BINARY)
        return less to made
    }

    /** The JPEG of a colour or grey page at the size and pressing of [level], with its shape; and the size the page was made in. */
    private fun picture(page: Page, level: Level): Pair<ByteArray, IntArray> {
        val keep = keep(page, level)
        // a page that is not reduced goes in as the file it is
        if (keep >= 1.0 && page.file.extension.lowercase() in setOf("jpg", "jpeg")) {
            val own = page.file.readBytes()
            jpegShape(own)?.takeIf { it[2] == 1 || it[2] == 3 }?.let { return own to intArrayOf(it[0], it[1]) }
        }
        val m = Imgcodecs.imread(page.file.absolutePath, Imgcodecs.IMREAD_UNCHANGED)
        check(!m.empty()) { "the page's picture cannot be read: ${page.file.name}" }
        val made = intArrayOf(m.cols(), m.rows()); val buf = MatOfByte(); val how = MatOfInt(Imgcodecs.IMWRITE_JPEG_QUALITY, if (level.jpeg <= 0) 95 else level.jpeg)
        try {
            if (m.channels() == 4) Imgproc.cvtColor(m, m, Imgproc.COLOR_BGRA2BGR)
            if (keep < 1.0) Imgproc.resize(m, m, Size(max(1.0, (made[0] * keep).roundToInt().toDouble()), max(1.0, (made[1] * keep).roundToInt().toDouble())), 0.0, 0.0, Imgproc.INTER_AREA)
            check(Imgcodecs.imencode(".jpg", m, buf, how)) { "the page could not be written as a JPEG: ${page.file.name}" }
            return buf.toArray() to made
        } finally { m.release(); buf.release(); how.release() }
    }

    /** The page as it goes into the file at [level]. */
    fun code(page: Page, level: Level): Coded {
        if (page.text) {
            val (m, made) = print(page, level)
            try {
                val w = m.cols(); val h = m.rows(); val points = ByteArray(w * h); m.get(0, 0, points)
                return Coded(w, h, G4.encode(points, w, h), true, true, wide(made[0], page), high(w, h, made[0], page))
            } finally { m.release() }
        }
        val (data, made) = picture(page, level)
        val shape = checkNotNull(jpegShape(data)) { "the page's JPEG has no head: ${page.file.name}" }
        return Coded(shape[0], shape[1], data, false, shape[2] == 1, wide(made[0], page), high(shape[0], shape[1], made[0], page))
    }

    private fun fine(page: Page) = if (page.density > 0) page.density else FINE

    /**
     * Writes [pages] to [out] as one PDF and returns its size in bytes, or -1 where [each] — called before every page with the
     * number of pages written — said to stop. [out] is not closed.
     */
    fun write(pages: List<Page>, out: OutputStream, title: String, author: String, producer: String, date: String, rightToLeft: Boolean, level: Level, tags: Tags = Tags(), each: (Int) -> Boolean = { true }): Long {
        val pdf = Pdf(out, title, author, producer, date, rightToLeft, tags, sides(pages))
        for ((i, page) in pages.withIndex()) {
            if (!each(i)) return -1
            val c = code(page, level)
            val words = words(page.said, c.wide, c.high)
            if (c.text) pdf.bilevel(c.width, c.height, c.data, c.wide, c.high, words) else pdf.jpeg(c.width, c.height, c.grey, c.data, c.wide, c.high, words)
        }
        return pdf.close()
    }

    /**
     * About how large the file of [pages] comes at [level], in bytes: up to [most] pages of each kind, spread over the book,
     * are made ready, and the rest is taken to be like them. -1 where [go] said to stop.
     */
    fun estimate(pages: List<Page>, level: Level, most: Int = 6, go: () -> Boolean = { true }): Long {
        var all = 600L
        for (kind in pages.groupBy { it.text }.values) {
            val some = if (kind.size <= most) kind else List(most) { kind[(it + 0.5).times(kind.size).div(most).toInt()] }
            var sum = 0L
            for (p in some) { if (!go()) return -1; sum += code(p, level).data.size }
            all += sum * kind.size / some.size + 420L * kind.size
        }
        return all
    }

    /**
     * How a page looks at [level]: a part of it — [share] of its width, twice as wide as high, around its middle — as the file
     * will hold it, so that what a smaller quality costs can be seen before the book is written. The caller releases it.
     */
    fun preview(page: Page, level: Level, share: Double = 0.4): Mat {
        val whole = if (page.text) print(page, level).first else {
            val buf = MatOfByte(*picture(page, level).first)
            try { Imgcodecs.imdecode(buf, Imgcodecs.IMREAD_UNCHANGED) } finally { buf.release() }
        }
        try {
            val w = max(1, min(whole.cols(), (whole.cols() * share).roundToInt())); val h = max(1, min(whole.rows(), w / 2))
            return whole.submat(Rect((whole.cols() - w) / 2, (whole.rows() - h) / 2, w, h)).clone()
        } finally { whole.release() }
    }
}
