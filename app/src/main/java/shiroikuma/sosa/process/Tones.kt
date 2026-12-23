package shiroikuma.sosa.process

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Whether a page holds a picture in grey tones — a drawing in soft shades, a photograph in halftone. The filter for print
 * keeps nothing but the darkest edges of one (白い熊's “Olympijský mýtus”, 2026-12-23), and its colour, which is none, does
 * not tell it. What tells it is area: letters and lines close over to paper within the breadth of a few strokes, a picture stays.
 */
object Tones {
    /** Above this share of its area a page holds a picture. Over 780 pages of the test books plain print measures 0, the smallest photograph 0.006. */
    const val PICTURE = 0.005

    /** A tone of a picture, as a share of the paper's level where it lies: from [LOW] to [HIGH]. Its [CORE] is lighter than the table beside a page. */
    private const val LOW = 0.2; private const val CORE = 0.3; private const val HIGH = 0.76
    /** What letters close over by, and what is thicker than the strokes of the boldest title: shares of the page's width. */
    private const val CLOSE = 0.014; private const val THICK = 0.06
    /** What lies within this share of the width or height along an edge alone is no part of the page's content: a thumb, the shade of the fold. */
    private const val RIM = 0.15
    /** The page's outermost strip, left out altogether. */
    private const val OUTER = 0.03
    /** A row's paper is never taken for darker than this share of the page's: light falls off gently down a page, a grey band across all of it does not. */
    private const val ROW_LEAST = 0.8
    /** The least area of an area's thick parts, as a share of the page. */
    private const val LEAST = 0.002
    /** The page is looked at at half its size, and what is closed at a quarter of that. */
    private const val STEP = 4

    /**
     * The share of the page [rect] of a flat spread that is a picture in grey: areas of a middle tone, measured against the
     * paper's own level in their column and row — which takes the light's slope into the fold away —, with a part in them
     * that is thicker than any letter, and reaching further into the page than its rim. [fingers], the finger mask of the
     * spread, and what lies outside the paper count as paper.
     */
    fun share(f: Flat, rect: IntArray, fingers: Mat): Double = bag { b ->
        val half = f.half
        val x0 = (rect[0] / 2).coerceIn(0, half.cols() - 1); val y0 = (rect[1] / 2).coerceIn(0, half.rows() - 1)
        val w = min((rect[2] - rect[0]) / 2, half.cols() - x0); val h = min((rect[3] - rect[1]) / 2, half.rows() - y0)
        if (w < 160 || h < 160) return@bag 0.0
        val page = b.mat(); val on = half.submat(Rect(x0, y0, w, h)); on.copyTo(page); on.release()
        val px = ByteArray(w * h); page.get(0, 0, px)
        val s = f.shape; val fw = fingers.cols(); val fh = fingers.rows()
        val hand = ByteArray(fw * fh); if (hand.isNotEmpty()) fingers.get(0, 0, hand)
        for (y in 0 until h) {
            val yy = min(2 * (y + y0), s.h - 1); val left = s.left[yy]; val right = s.right[yy]; val none = s.rowCount[yy] == 0
            val fy = if (fh > 0) min(yy / Spread.FINGER_SCALE, fh - 1) * fw else 0
            for (x in 0 until w) {
                val xx = min(2 * (x + x0), s.w - 1)
                if (none || xx < left || xx > right || s.colCount[xx] == 0 || yy < s.top[xx] || yy > s.bottom[xx] ||
                    (hand.isNotEmpty() && hand[fy + min(xx / Spread.FINGER_SCALE, fw - 1)].toInt() != 0)) px[y * w + x] = -1
            }
        }
        page.put(0, 0, px)
        Breath.take()
        val k = max(5, (w * CLOSE).toInt()) or 1
        val kernel = b.own(Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(k.toDouble(), k.toDouble())))
        Imgproc.morphologyEx(page, page, Imgproc.MORPH_CLOSE, kernel)
        Breath.take()
        page.get(0, 0, px)
        // the closed page at a quarter of that size, without its outermost strip
        val allW = (w + STEP - 1) / STEP; val allH = (h + STEP - 1) / STEP
        val ix = (allW * OUTER).toInt(); val iy = (allH * OUTER).toInt(); val cw = allW - 2 * ix; val ch = allH - 2 * iy
        val c = IntArray(cw * ch) { i -> px[(i / cw + iy) * STEP * w + (i % cw + ix) * STEP].toInt() and 255 }
        // the paper's level: of the page, of every column, of every row; what was made paper says nothing
        val count = IntArray(256)
        fun level(share: Double, none: Int, at: (Int) -> Int, n: Int): Int {
            count.fill(0); var all = 0
            for (i in 0 until n) { val v = at(i); if (v < 253) { count[v]++; all++ } }
            if (all == 0) return none
            var seen = 0; val want = share * all
            for (v in 0..252) { seen += count[v]; if (seen >= want) return v }
            return 252
        }
        val paper = level(0.95, 255, { c[it] }, c.size)
        fun even(v: IntArray): IntArray = IntArray(v.size) { i -> IntArray(9) { d -> v[(i + d - 4).coerceIn(0, v.size - 1)] }.also { it.sort() }[4] }
        val cols = even(IntArray(cw) { x -> level(0.90, paper, { c[it * cw + x] }, ch) })
        val rows = even(IntArray(ch) { y -> level(0.90, paper, { c[y * cw + it] }, cw) })
        val tone = ByteArray(cw * ch); val core = ByteArray(cw * ch)
        for (y in 0 until ch) {
            val row = rows[y].toDouble().coerceIn(ROW_LEAST * paper, paper.toDouble())
            for (x in 0 until cw) {
                val v = c[y * cw + x] / (row * cols[x] / paper).coerceIn(0.35 * paper, paper.toDouble()).coerceAtLeast(1.0)
                if (v > LOW && v < HIGH) tone[y * cw + x] = -1
                if (v > CORE && v < HIGH) core[y * cw + x] = -1
            }
        }
        fun opened(of: ByteArray, size: Int): Mat {
            val m = b.own(Mat(ch, cw, CvType.CV_8U)); m.put(0, 0, of)
            val by = b.own(Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(size.toDouble(), size.toDouble())))
            Imgproc.morphologyEx(m, m, Imgproc.MORPH_OPEN, by, Point(-1.0, -1.0), 1, Core.BORDER_CONSTANT, Scalar(0.0))
            return m
        }
        val areas = opened(tone, 3); val thick = opened(core, max(3, (cw * THICK).roundToInt()))
        if (Core.countNonZero(thick) == 0) return@bag 0.0
        val labels = b.mat(); val stats = b.mat(); val middles = b.mat()
        val n = Imgproc.connectedComponentsWithStats(areas, labels, stats, middles, 4, CvType.CV_32S)
        val all = IntArray(n * 5); stats.get(0, 0, all)
        val part = IntArray(cw * ch); labels.get(0, 0, part); thick.get(0, 0, core)
        val solid = IntArray(n); for (i in part.indices) if (core[i].toInt() != 0) solid[part[i]]++
        val rx = (cw * RIM).toInt(); val ry = (ch * RIM).toInt()
        var sum = 0L
        for (i in 1 until n) {
            val l = all[5 * i]; val t = all[5 * i + 1]; val r = l + all[5 * i + 2]; val u = t + all[5 * i + 3]
            if (r <= rx || l >= cw - rx || u <= ry || t >= ch - ry || solid[i] < LEAST * cw * ch) continue
            sum += all[5 * i + 4]
        }
        sum.toDouble() / (cw.toLong() * ch)
    }
}
