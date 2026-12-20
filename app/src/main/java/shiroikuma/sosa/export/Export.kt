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
     * the picture is, in points an inch ([density]) — [FINE] for a page made from a shot, its own for a page that came out of
     * a PDF. The fineness says how large the page is on paper.
     */
    class Page(val file: File, val text: Boolean, val density: Double = FINE)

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
                return Coded(w, h, G4.encode(points, w, h), true, true, made[0] * 72 / fine(page), made[1] * 72 / fine(page))
            } finally { m.release() }
        }
        val (data, made) = picture(page, level)
        val shape = checkNotNull(jpegShape(data)) { "the page's JPEG has no head: ${page.file.name}" }
        return Coded(shape[0], shape[1], data, false, shape[2] == 1, made[0] * 72 / fine(page), made[1] * 72 / fine(page))
    }

    private fun fine(page: Page) = if (page.density > 0) page.density else FINE

    /**
     * Writes [pages] to [out] as one PDF and returns its size in bytes, or -1 where [each] — called before every page with the
     * number of pages written — said to stop. [out] is not closed.
     */
    fun write(pages: List<Page>, out: OutputStream, title: String, author: String, producer: String, date: String, rightToLeft: Boolean, level: Level, each: (Int) -> Boolean = { true }): Long {
        val pdf = Pdf(out, title, author, producer, date, rightToLeft)
        for ((i, page) in pages.withIndex()) {
            if (!each(i)) return -1
            val c = code(page, level)
            if (c.text) pdf.bilevel(c.width, c.height, c.data, c.wide, c.high) else pdf.jpeg(c.width, c.height, c.grey, c.data, c.wide, c.high)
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
