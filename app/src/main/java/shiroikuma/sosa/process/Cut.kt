package shiroikuma.sosa.process

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import org.opencv.photo.Photo
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** The first or the last line of a page's print, where it stands apart: [kind] is "number", "head" or "" (nothing apart); [row] is where the rest begins or ends. */
class End(val kind: String, val row: Int)

/**
 * The print of a text page, as the cut needs it. [ink] is the print reduced by [scale] ([inkW] x [inkH], 0 and 1), inside
 * [inner] of the page's picture; [box] is its bounds in the picture; [trim] the rows of [ink] the print itself begins and ends at.
 */
class Print(val box: IntArray?, val ink: ByteArray, val inkW: Int, val inkH: Int, val scale: Double, val top: End, val bottom: End, val trim: IntArray?)

/** The usual place of the print on a page of one book, in shares of the page's height. */
class Frame(val w: Double, val h: Double, val top: Double, val left: Map<Char, Double>)

/** What the cut of a text page came to: the part of the picture, how it was chosen, whether lines were left out, whether the page is [blank] but for the edges of the pages underneath, and the [marks] within the print's bounds that become paper: pieces of such edges. */
class TextCut(val cut: IntArray, val box: IntArray?, val how: String, val leftOut: Boolean, val blank: Boolean = false, val marks: List<IntArray> = emptyList())

/** The cut: one size for the regular text pages of a book, placed around their print; a text page of another shape or with a larger
 *  block keeps its own size, tight to its print; a colour page is the page itself. */
object Cut {
    const val USUAL = "usual"; const val TIGHT = "tight"; const val SHORT = "short"; const val EMPTY = "empty"; const val COLOUR = "colour"; const val WHOLE = "whole"; const val HAND = "hand"

    /** The most of the yellow of a point that is taken to explain its red, where the paper itself is that red ([hands]). */
    private const val SHADE_TINT = 0.7

    /** How far from a blot in the shade its specks are taken away with it, as a share of the page's width ([clean]). */
    private const val SPECKS_BY = 0.05

    /** A part of the print in the shade is dust up to the square of the page's width by this ([clean]). */
    private const val DUST = 480

    /** A part of the print in the shade is a shadow's blot from the square of the page's width by this ([clean]). */
    private const val BLOT = 16
    /** How far the spread's finger mask reaches beyond a finger, about; a share of the page's width ([hands]). */
    private const val FINGER_RIM = 0.03

    /**
     * What [hands] finds: the hands, and the shade that the plain red would have taken for one; and [core], the skin itself —
     * the hands are widened beyond it, so that a thumb's own rim goes with it. All as 0 and 255, of the page's size.
     */
    class Hands(val mask: Mat, val shade: Mat, val core: Mat) { fun release() { mask.release(); shade.release(); core.release() } }

    /** What lies on a page and is not paper: thumbs found by their colour — redder and darker than the page's paper, reaching in from its rim —, and what of the finger mask of the first steps lies near skin. */
    fun hands(image: Mat, fingers: Mat, page: IntArray): Hands = bag { b ->
        val k = 4
        val small = b.mat(); Imgproc.resize(image, small, Size(), 1.0 / k, 1.0 / k, Imgproc.INTER_AREA)
        Imgproc.GaussianBlur(small, small, Size(0.0, 0.0), 1.5); Imgproc.cvtColor(small, small, Imgproc.COLOR_BGR2Lab)
        val px0 = page[0] / k; val py0 = page[1] / k; val px1 = min(page[2] / k, small.cols()); val py1 = min(page[3] / k, small.rows())
        val ch = ArrayList<Mat>(); Core.split(small, ch); ch.forEach { b.own(it) }
        val area = Rect(px0, py0, px1 - px0, py1 - py0)
        val medL = Num.percentile(Cv.histogram(ch[0].submat(area), Mat()), 50.0); val medA = Num.percentile(Cv.histogram(ch[1].submat(area), Mat()), 50.0)
        // Shade is not skin. Paper in the shade — along the fold of a book that bends steeply into it — keeps its own tint and
        // only deepens it: it grows redder and yellower in the measure of the paper itself. Skin leaves that line towards red. So
        // the red that counts is the red beyond what the yellow explains; it is never more than the plain red, so nothing new is
        // taken for a hand. (Shots 13 to 48 of test5: the starts of the lines of most right pages were taken away with the shade.)
        val medB = Num.percentile(Cv.histogram(ch[2].submat(area), Mat()), 50.0)
        val paper = b.mat(); Core.compare(ch[0].submat(area), Scalar(medL), paper, Core.CMP_GE)
        val pa = Core.mean(ch[1].submat(area), paper).`val`[0] - 128; val pb = Core.mean(ch[2].submat(area), paper).`val`[0] - 128
        val tint = if (pb > 2) (pa / pb).coerceIn(0.0, SHADE_TINT) else 0.0
        val yellow = b.mat(); Core.subtract(ch[2], Scalar(medB), yellow)
        val redness = b.mat(); Core.addWeighted(ch[1], 1.0, yellow, -tint, 0.0, redness)
        val dim = b.mat(); val m = b.mat()
        Core.inRange(ch[0], Scalar(0.0), Scalar(ceil(medL - 6) - 1), dim); Core.inRange(redness, Scalar(floor(medA + 6) + 1), Scalar(255.0), m)
        Core.bitwise_and(m, dim, m)
        val ix = ((px1 - px0) * .04).toInt(); val iy = ((py1 - py0) * .03).toInt()
        val st = IntArray(5)
        /** The parts of [of] that are large enough for a thumb, and of these the ones that reach in from the page's rim. */
        fun parts(of: Mat): Pair<Mat, Mat> {
            Imgproc.morphologyEx(of, of, Imgproc.MORPH_OPEN, b.own(Mat.ones(5, 5, CvType.CV_8U)))
            val labels = b.mat(); val stats = b.mat(); val n = Imgproc.connectedComponentsWithStats(of, labels, stats, b.mat(), 8, CvType.CV_32S)
            val large = (1 until n).filter { stats.get(it, 0, st); st[4] > 0.0004 * area.width * area.height }
            val rim = large.filter { stats.get(it, 0, st); st[0] < px0 + ix || st[1] < py0 + iy || st[0] + st[2] > px1 - ix || st[1] + st[3] > py1 - iy }
            return b.own(Cv.parts(labels, stats, large)) to b.own(Cv.parts(labels, stats, rim))
        }
        // the same by the plain red: what it takes and the red beyond the yellow does not, is shade
        val plain = b.mat(); Core.inRange(ch[1], Scalar(floor(medA + 6) + 1), Scalar(255.0), plain); Core.bitwise_and(plain, dim, plain)
        val shade = parts(plain).second
        val (near, thumb) = parts(m)
        val r = max(3, ((py1 - py0) * .014).toInt())
        Imgproc.dilate(shade, shade, b.own(Cv.ellipse(2 * r + 1)))      // as the hands are widened: the shade must not reach beyond what the plain red took
        // what the spread's own search took for a finger — by how coloured it is, and the shade is coloured — counts only near skin
        val by = b.own(Cv.grown(near, 2 * r))
        val skin = b.own(thumb.clone())
        Imgproc.dilate(thumb, thumb, b.own(Cv.ellipse(2 * r + 1)))
        val out = Mat(); Imgproc.resize(thumb, out, image.size(), 0.0, 0.0, Imgproc.INTER_NEAREST)
        val f = b.mat(); Imgproc.threshold(fingers, f, 127.0, 255.0, Imgproc.THRESH_BINARY)
        val wide = b.mat(); Imgproc.resize(by, wide, image.size(), 0.0, 0.0, Imgproc.INTER_NEAREST)
        Core.bitwise_and(f, wide, f); Core.bitwise_or(out, f, out)
        // the shade: what the plain red took, and of the finger mask what is no finger — less the hands; put together small
        val all = b.mat(); Imgproc.resize(fingers, all, small.size(), 0.0, 0.0, Imgproc.INTER_NEAREST); Imgproc.threshold(all, all, 127.0, 255.0, Imgproc.THRESH_BINARY)
        Core.bitwise_or(shade, all, shade); Core.bitwise_and(all, by, all); Core.bitwise_or(all, thumb, all); shade.setTo(Scalar(0.0), all)
        val rest = Mat(); Imgproc.resize(shade, rest, image.size(), 0.0, 0.0, Imgproc.INTER_NEAREST)
        // the skin itself: the thumbs as they were found, and of the spread's finger mask — widened where it was made — its middle
        val middle = b.mat(); Imgproc.erode(all, middle, b.own(Cv.ellipse(2 * max(1, ((px1 - px0) * FINGER_RIM).toInt()) + 1)))
        Core.bitwise_or(skin, middle, skin)
        val core = Mat(); Imgproc.resize(skin, core, image.size(), 0.0, 0.0, Imgproc.INTER_NEAREST)
        Hands(out, rest, core)
    }

    /** How much of a large part at the rim is ink where it is a blot of shade or a hand; print is about half ink ([print]). */
    private const val BLOT_FULL = 0.75
    /** How high a piece of a page's edge is at least where the ends of the print are looked for: higher than a digit ([print]). */
    private const val EDGE_HIGH = 20
    /** About the height of a digit there, and how near the next digit of a number stands. */
    private const val DIGIT_HIGH = 12
    private const val DIGIT_NEAR = 12

    /** Whether a part of the reduced print, at [x], [w] wide and [h] high in [width], has the look of the edge of a page underneath: a thin upright piece near the page's own edge. */
    private fun edge(x: Int, w: Int, h: Int, width: Int): Boolean {
        val rim = (width * LINES_WITHIN).toInt()
        return (x + w <= rim || x >= width - rim) && h >= 6 && h > 2.5 * w && w <= max(4, width / 100)
    }

    /** The print inside [rect] of a page: [ink] is 0 and 255, of the picture's size. Specks and what hangs on the rim are left out.
     *  [known] is the print as an older way found it, reduced, where only the cleaned picture is left: the cleaning takes a blot at the
     *  rim and leaves its specks, so what is not in it comes in only as a line of print. */
    fun print(ink: Mat, rect: IntArray, side: Char, pageHeight: Int, known: Mat? = null): Print = bag { b ->
        val sub = ink.submat(Rect(rect[0], rect[1], rect[2] - rect[0], rect[3] - rect[1]))
        val s = 800.0 / max(sub.rows(), sub.cols())
        val raw = b.mat(); Imgproc.resize(sub, raw, Size(), s, s, Imgproc.INTER_AREA)
        Imgproc.threshold(raw, raw, 30.0, 1.0, Imgproc.THRESH_BINARY)
        val m = b.mat(); Imgproc.morphologyEx(raw, m, Imgproc.MORPH_CLOSE, b.own(Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(13.0, 5.0))))
        val ww = m.cols(); val hh = m.rows()
        val labels = b.mat(); val stats = b.mat(); val n = Imgproc.connectedComponentsWithStats(m, labels, stats, b.mat(), 8, CvType.CV_32S)
        val lab = IntArray(ww * hh); labels.get(0, 0, lab); val rawBytes = ByteArray(ww * hh); raw.get(0, 0, rawBytes)
        val old = known?.takeIf { it.cols() == ww && it.rows() == hh }?.let { k -> ByteArray(ww * hh).also { k.get(0, 0, it) } }
        val was = IntArray(n); val now = IntArray(n)
        if (old != null) for (j in lab.indices) if (rawBytes[j].toInt() != 0) { now[lab[j]]++; if (old[j].toInt() != 0) was[lab[j]]++ }
        val keep = BooleanArray(n); val st = IntArray(5)
        var bx0 = Int.MAX_VALUE; var by0 = Int.MAX_VALUE; var bx1 = -1; var by1 = -1
        for (i in 1 until n) {
            stats.get(i, 0, st); val (x, y, w, h) = st; val a = st[4]
            if (a < 14) continue
            // what hugs the rim is shade or a neighbour's edge: thin along it, or a large blot (shade or a hand)
            val rimX = x <= 1 || x + w >= ww - 1; val rimY = y <= 1 || y + h >= hh - 1
            if ((rimX && w < ww * .08) || (rimY && h < hh * .05)) continue
            // (a blot is solid; a line of print that reaches the rim — at the fold it often does — is half empty, and was lost here
            // until 0.11.0, and with it the foot of three pages of 白い熊's “Antická atletika”; a narrow upright strip along the
            // side is the edges of the pages underneath)
            if ((rimX || rimY) && a > ww * hh * .01) { var full = 0; for (j in y until y + h) for (k in x until x + w) if (lab[j * ww + k] == i && rawBytes[j * ww + k].toInt() != 0) full++; if (full > BLOT_FULL * a || rimX && h > 3 * w && w < ww * .12) continue }
            if (old != null && was[i] < .2 * now[i] && !(w > ww * .2 && w > 2 * h)) continue
            keep[i] = true; bx0 = min(bx0, x); by0 = min(by0, y); bx1 = max(bx1, x + w); by1 = max(by1, y + h)
        }
        val mask = ByteArray(ww * hh) { if (rawBytes[it].toInt() != 0 && keep[lab[it]]) 1 else 0 }
        val none = End("", 0)
        if (bx1 < 0) return@bag Print(null, mask, ww, hh, s, none, none, null)
        val box = intArrayOf((rect[0] + bx0 / s).toInt(), (rect[1] + by0 / s).toInt(), (rect[0] + bx1 / s).toInt(), (rect[1] + by1 / s).toInt())
        // the ends are looked for without the edges of the pages underneath: a dash of theirs had been taken for the page number
        val bare = mask.copyOf()
        val single = b.own(Mat(hh, ww, CvType.CV_8U)); single.put(0, 0, mask)
        val parts = b.mat(); val sizes = b.mat(); val c = Imgproc.connectedComponentsWithStats(single, parts, sizes, b.mat(), 8, CvType.CV_32S)
        val at = Array(c) { i -> IntArray(5).also { sizes.get(i, 0, it) } }
        val edges = pieces(at, ww)
        if (edges.any { it }) { parts.get(0, 0, lab); for (i in bare.indices) if (edges[lab[i]]) bare[i] = 0 }
        val e = ends(bare, ww, hh, s, pageHeight, side).let { if (it.third != null) it else ends(mask, ww, hh, s, pageHeight, side) }
        Print(box, mask, ww, hh, s, e.first, e.second, e.third)
    }

    private class Sums(val m: ByteArray, val w: Int, val h: Int) {
        private val p = IntArray((w + 1) * (h + 1))
        init { for (y in 0 until h) { var r = 0; for (x in 0 until w) { r += m[y * w + x]; p[(y + 1) * (w + 1) + x + 1] = p[y * (w + 1) + x + 1] + r } } }
        /** The marks in the rows [y0, y1) and columns [x0, x1); what lies beyond the picture counts as none. */
        fun sum(y0: Int, y1: Int, x0: Int = 0, x1: Int = w): Int {
            val a = y0.coerceIn(0, h); val b = y1.coerceIn(a, h); val c = x0.coerceIn(0, w); val d = x1.coerceIn(c, w)
            return p[b * (w + 1) + d] - p[a * (w + 1) + d] - p[b * (w + 1) + c] + p[a * (w + 1) + c]
        }
    }

    /** A page number at the foot (or the head) of the print: a small group of marks in a corner or in the middle, with nothing around it
     *  and nearly all of the print on its other side. Gives its first row and the one after its last, or null. */
    private fun numberBlob(mask: ByteArray, w: Int, h: Int, sums: Sums, s: Double, pageHeight: Int, bottom: Boolean): IntArray? = bag { b ->
        val u = pageHeight * s
        val total = sums.sum(0, h); if (total == 0) return@bag null
        // The width of the print is that of its bulk: a speck in the margin does not move the corners a number is looked for in.
        val c0 = (0 until w).first { sums.sum(0, h, 0, it + 1) >= 0.005 * total }
        val whole = (0 until w).first { sums.sum(0, h, 0, it + 1) >= 0.995 * total } - c0 + 1
        val m = b.own(Mat(h, w, CvType.CV_8U)); m.put(0, 0, mask)
        Imgproc.dilate(m, m, b.own(Mat.ones(3, max(3, (0.012 * u).toInt()) or 1, CvType.CV_8U)))
        val labels = b.mat(); val stats = b.mat(); val n = Imgproc.connectedComponentsWithStats(m, labels, stats, b.mat(), 8, CvType.CV_32S)
        val lab = IntArray(w * h); labels.get(0, 0, lab)
        val own = IntArray(n); for (i in lab.indices) if (mask[i].toInt() != 0) own[lab[i]]++
        var best: IntArray? = null; val st = IntArray(5)
        for (i in 1 until n) {
            stats.get(i, 0, st); val (x, y, bw, bh) = st
            if (!(bh >= 0.006 * u && bh <= 0.024 * u && bw >= 0.004 * u && bw <= 0.09 * whole && own[i] >= 12)) continue
            val pos = (x + bw / 2.0 - c0) / whole
            if (!(pos < 0.12 || pos > 0.88 || (pos > 0.42 && pos < 0.58))) continue
            val beyond = if (bottom) sums.sum(0, y) else sums.sum(y + bh, h)
            if (beyond < 0.93 * (total - own[i])) continue
            val my = (0.013 * u).toInt(); val mx = (0.05 * whole).toInt(); val inside = sums.sum(y, y + bh, x, x + bw)
            if (sums.sum(y - my, y + bh + my, x - mx, x + bw + mx) - inside > 0.15 * inside) continue
            if (best == null || (if (bottom) y > best[0] else y < best[0])) best = intArrayOf(y, y + bh)
        }
        best
    }

    /** The first and the last line of the print, where they stand apart from the rest; and the rows the print itself begins and ends at,
     *  specks before and after it left out. */
    private fun ends(mask: ByteArray, w: Int, h: Int, s: Double, pageHeight: Int, side: Char): Triple<End, End, IntArray?> {
        val sums = Sums(mask, w, h); val u = pageHeight * s
        val ink = IntArray(h) { sums.sum(it, it + 1) }
        var runs = ArrayList<IntArray>(); var a = -1
        for (y in 0 until h) {
            if (ink[y] >= 2 && a < 0) a = y
            if (ink[y] < 2 && a >= 0) { runs.add(intArrayOf(a, y)); a = -1 }
        }
        if (a >= 0) runs.add(intArrayOf(a, h))
        runs = ArrayList(runs.filter { it[1] - it[0] >= 0.004 * u && sums.sum(it[0], it[1]) >= 15 })
        var top = End("", 0); var bottom = End("", 0)
        if (runs.isEmpty()) return Triple(top, bottom, null)
        val trim = intArrayOf(runs.first()[0], runs.last()[1])
        // What lies beyond a page number is not print: the cut ends with the number.
        numberBlob(mask, w, h, sums, s, pageHeight, true)?.let { bottom = End("number", it[0]); trim[1] = it[1] }
        numberBlob(mask, w, h, sums, s, pageHeight, false)?.let { top = End("number", it[1]); trim[0] = it[0] }
        if (runs.size < 2) return Triple(top, bottom, trim)
        val gaps = DoubleArray(runs.size - 1) { (runs[it + 1][0] - runs[it][1]).toDouble() }
        val med = if (gaps.size >= 4) Num.median(gaps) else 0.0
        fun cols(y0: Int, y1: Int): Pair<Int, Int>? {
            var lo = -1; var hi = -1
            for (x in 0 until w) if (sums.sum(y0, y1, x, x + 1) > 0) { if (lo < 0) lo = x; hi = x }
            return if (lo < 0) null else lo to hi
        }
        val all = cols(runs.first()[0], runs.last()[1]) ?: return Triple(top, bottom, trim)
        val whole = (all.second - all.first + 1).toDouble()
        for (end in 0..1) {
            val r = if (end == 0) runs.first() else runs.last()
            val gap = if (end == 0) gaps.first() else gaps.last()
            val rest = if (end == 0) runs[1][0] else runs[runs.size - 2][1]
            val c = cols(r[0], r[1]) ?: continue
            if (r[1] - r[0] > 0.03 * u) continue
            // A running head reaches the outer corner, where its page number stands; a title is centred.
            val outer = when (side) { 'L' -> (c.first - all.first) / whole < 0.05; 'R' -> (all.second - c.second) / whole < 0.05; else -> true }
            val apart = (c.second - c.first + 1) / whole >= 0.12 && outer && gap >= max(1.5 * med, 0.012 * u)
            if (end == 0 && top.kind == "" && apart) top = End("head", rest)
            if (end == 1 && bottom.kind == "" && apart) bottom = End("head", rest)
        }
        return Triple(top, bottom, trim)
    }

    /** How much of a page's ink a part that stands apart from the rest must hold to be print ([without]). */
    private const val APART_INK = 0.005
    /** How wide a gap without ink sets a part of the page apart, as a share of the mask's width ([without]). */
    private const val APART_GAP = 0.045
    /** How wide a part that stands apart must be to be print, as a share of the mask's width: narrower, it is a line of shade along the fold, whole or in dashes ([without]). */
    private const val APART_WIDE = 0.02

    /**
     * The print's bounds in the picture when only the rows [top, bottom) of its reduced mask count. Across, the page falls
     * into parts with an empty gap between them, and a part is print only where it is wide enough and holds enough of the
     * ink: a few specks in the gutter are neither, the thin line of shade along the fold is not wide — however much ink it
     * is — and the edge of the page beside is the same. That holds on the side of the fold only: on the outer side a
     * narrow part is print — a column of lines that run downwards, standing by itself, lost three pages of the Japanese
     * test book their first or last column when the rule held on both sides. Such marks had widened seven right pages of a book by a sixth, and
     * with them the size of the whole book: every page got a wide margin on its right (白い熊's book of 2026-12-23, kept as
     * `.scratch/stage2/in/anticka`).
     */
    private fun without(p: Print, inner: IntArray, top: Int, bottom: Int, side: Char): IntArray? {
        val cols = IntArray(p.inkW); var total = 0
        val (from, to) = lettered(p, max(0, top), min(p.inkH, bottom)) ?: return null
        for (y in max(0, top) until min(p.inkH, bottom)) for (x in from..to) if (p.ink[y * p.inkW + x].toInt() != 0) { cols[x]++; total++ }
        if (total == 0) return null
        val gap = max(2, (APART_GAP * p.inkW).toInt())
        // the parts: [first column, last column, ink]
        val parts = ArrayList<IntArray>(); var empty = gap
        for (x in 0 until p.inkW) {
            if (cols[x] == 0) { empty++; continue }
            if (empty >= gap) parts.add(intArrayOf(x, x, 0))
            val part = parts.last(); part[1] = x; part[2] += cols[x]; empty = 0
        }
        // only towards the fold: on the page's outer side a narrow part is a column that stands by itself, or a page number
        val most = parts.maxByOrNull { it[2] }!!
        val print = parts.filter { part ->
            val inwards = when (side) { 'L' -> part[0] > most[1]; 'R' -> part[1] < most[0]; else -> false }
            !inwards || (part[1] - part[0] + 1 >= APART_WIDE * p.inkW && part[2] >= APART_INK * total)
        }
        val x0 = print.first()[0]; val x1 = print.last()[1]
        var y0 = Int.MAX_VALUE; var y1 = -1
        for (y in max(0, top) until min(p.inkH, bottom)) for (c in x0..x1) if (p.ink[y * p.inkW + c].toInt() != 0) { y0 = min(y0, y); y1 = max(y1, y) }
        if (y1 < 0) return null
        return intArrayOf((inner[0] + x0 / p.scale).toInt(), (inner[1] + y0 / p.scale).toInt(), (inner[0] + (x1 + 1) / p.scale).toInt(), (inner[1] + (y1 + 1) / p.scale).toInt())
    }

    /** Marks of one row nearer to each other than this belong together, as a share of the mask's width ([lettered]). */
    private const val ROW_NEAR = 0.02
    /** A group of marks this wide, as a share of the mask's width, is print whatever its height ([lettered]). */
    private const val WORD_WIDE = 0.022
    /** More of the ink than this is never told from the print: what stands apart then is print that the filter broke into pieces ([lettered]). */
    private const val MARKS_MOST = 0.12
    /** … but where more than this of it is thin upright pieces, within [LINES_WITHIN] of the page's width from its edge, it is the edges of pages all the same: on a nearly empty page they are most of the ink. */
    private const val LINES_LEAST = 0.6
    private const val LINES_WITHIN = 0.2
    /** The margin around the print, as a share of the book's width of print ([book]). */
    private const val MARGIN = 0.03
    /** How far the book's size may go over the print of its usual page, and how much wider than the size a block may be before its page grows ([book]). */
    private const val ROOM = 1.07
    private const val FITS = 1.035

    /**
     * The first and the last column of the reduced mask that belong to print, among the rows [top, bottom). The marks that
     * stand close together in a row are taken as one, and such a group is print where it is as wide as a short word, or has the shape
     * of a single letter. The edges of the pages underneath show beside a page as thin upright lines, whole or in dashes,
     * and are neither. They had widened the block of half the left pages of a book, and through its size every page got
     * a wide margin on one side (page 80 of 白い熊's “Olympijský mýtus”, 2026-12-23). A column of lines that run downwards
     * is made of letters, and stays; so does everything on a page whose print is broken ([MARKS_MOST]). Null for a page with
     * nothing on it but such edges.
     */
    private fun lettered(p: Print, top: Int, bottom: Int): Pair<Int, Int>? {
        val all = 0 to p.inkW - 1
        if (bottom <= top) return all
        return bag { b ->
            val m = b.own(Mat(bottom - top, p.inkW, CvType.CV_8U)); m.put(0, 0, p.ink.copyOfRange(top * p.inkW, bottom * p.inkW))
            // what is surely the edge of a page underneath: a thin upright piece near the page's own edge. (A thin letter is one
            // by its shape, too; the word it stands in is print without it.)
            val labels = b.mat(); val marks = b.mat(); val c = Imgproc.connectedComponentsWithStats(m, labels, marks, b.mat(), 8, CvType.CV_32S)
            val of = IntArray(c * 5); marks.get(0, 0, of)
            val edges = (1 until c).filter { i -> edge(of[5 * i], of[5 * i + 2], of[5 * i + 3], p.inkW) }
            /** How much ink such pieces hold outside the columns [lo] to [hi]. */
            fun lines(lo: Int, hi: Int): Int = edges.sumOf { i -> if (of[5 * i] + of[5 * i + 2] <= lo || of[5 * i] > hi) of[5 * i + 4] else 0 }
            val near = max(3, (ROW_NEAR * p.inkW).toInt()) or 1
            val rest = b.mat(); m.copyTo(rest); if (edges.isNotEmpty()) rest.setTo(Scalar(0.0), b.own(Cv.parts(labels, marks, edges)))
            val rows = b.mat(); Imgproc.morphologyEx(rest, rows, Imgproc.MORPH_CLOSE, b.own(Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(near.toDouble(), 1.0))))
            val stats = b.mat(); val n = Imgproc.connectedComponentsWithStats(rows, b.mat(), stats, b.mat(), 8, CvType.CV_32S)
            val st = IntArray(n * 5); stats.get(0, 0, st)
            var lo = Int.MAX_VALUE; var hi = -1; val word = max(6, (WORD_WIDE * p.inkW).toInt())
            // a word, or a rule across
            for (i in 1 until n) {
                val x = st[5 * i]; val w = st[5 * i + 2]; val h = st[5 * i + 3]
                if (w >= word && h >= 2 && h <= 2 * w) { lo = min(lo, x); hi = max(hi, x + w - 1) }
            }
            // letters or digits by themselves beside the words — a page number, a column of lines that run downwards — are print
            // where they are most of what stands on that side; the short pieces of a line are not
            val lo0 = if (hi < 0) p.inkW else lo; val hi0 = hi; val single = IntArray(2); val other = IntArray(2)
            for (i in 1 until n) {
                val x = st[5 * i]; val w = st[5 * i + 2]; val h = st[5 * i + 3]; val side = if (x < lo0) 0 else if (x + w - 1 > hi0) 1 else continue
                if (w >= 4 && h >= 5 && h <= 2.5 * w) single[side] += st[5 * i + 4] else other[side] += st[5 * i + 4]
            }
            for (i in 1 until n) {
                val x = st[5 * i]; val w = st[5 * i + 2]; val h = st[5 * i + 3]; val side = if (x < lo0) 0 else if (x + w - 1 > hi0) 1 else continue
                if (single[side] > 2 * other[side] && w >= 4 && h >= 5 && h <= 2.5 * w) { lo = min(lo, x); hi = max(hi, x + w - 1) }
            }
            if (hi < 0) { val ink = Core.countNonZero(m); return@bag if (ink > 0 && lines(p.inkW, p.inkW) > LINES_LEAST * ink) null else all }
            var out = 0; var ink = 0
            for (y in top until bottom) for (x in 0 until p.inkW) if (p.ink[y * p.inkW + x].toInt() != 0) { ink++; if (x < lo || x > hi) out++ }
            if (out > MARKS_MOST * ink && lines(lo, hi) <= LINES_LEAST * out) all else lo to hi
        }
    }

    /** How far beyond the print around it a piece of a page's edge stands at least, in points of the reduced print ([marks]). */
    private const val MARK_OFF = 6
    /** How far above and below such a piece the print is asked where it begins, as a share of the reduced print's height. */
    private const val MARK_ROWS = 0.06
    /** A piece higher than this share of the print's height is a rule of the page's own. */
    private const val MARK_HIGH = 0.4

    /**
     * The pieces of the edges of the pages underneath that [Cut.text] does not reach, as parts of the page's picture: where a page
     * is laid at a slant, they stand beside the lines at their own height and yet within the bounds of the print as a whole (shot
     * 118 of 白い熊's “Olympijský mýtus”). Such a piece is thin and upright, near the page's own edge, and stands clear outside
     * the print of the lines around it; a digit 1 at the start of a line stands in that line's own edge and stays.
     */
    fun marks(p: Print, rect: IntArray): List<IntArray> = bag { b ->
        val m = b.own(Mat(p.inkH, p.inkW, CvType.CV_8U)); m.put(0, 0, p.ink)
        val stats = b.mat(); val c = Imgproc.connectedComponentsWithStats(m, b.mat(), stats, b.mat(), 8, CvType.CV_32S)
        val at = Array(c) { i -> IntArray(5).also { stats.get(i, 0, it) } }
        val pieces = pieces(at, p.inkW)
        if (pieces.none { it }) return@bag emptyList()
        val reach = (MARK_ROWS * p.inkH).toInt(); val side = (p.inkW * LINES_WITHIN).toInt()
        (1 until c).filter { pieces[it] && at[it][3] <= MARK_HIGH * p.inkH }.mapNotNull { i ->
            val (x, y, w, h) = at[i]
            val left = x + w <= side
            // where the print of the lines around it begins, or ends
            var edge = if (left) Int.MAX_VALUE else -1
            for (k in 1 until c) {
                if (pieces[k] || edge(at[k][0], at[k][2], at[k][3], p.inkW) || at[k][4] < 8 || at[k][1] >= y + h + reach || at[k][1] + at[k][3] <= y - reach) continue
                edge = if (left) min(edge, at[k][0]) else max(edge, at[k][0] + at[k][2])
            }
            if (if (left) x + w + MARK_OFF > edge else edge >= 0 && x - MARK_OFF < edge) return@mapNotNull null
            intArrayOf((rect[0] + (x - 2) / p.scale).toInt(), (rect[1] + (y - 2) / p.scale).toInt(), (rect[0] + (x + w + 2) / p.scale).toInt() + 1, (rect[1] + (y + h + 2) / p.scale).toInt() + 1)
        }
    }

    /** Which parts of the reduced print (their left, top, width, height and size) are pieces of the edges of the pages underneath. */
    private fun pieces(at: Array<IntArray>, width: Int): BooleanArray {
        val c = at.size
        // a piece no higher than a digit is one only where it stands alone, with something below it: 1 and 11 are page numbers
        fun alone(i: Int): Boolean {
            val (x, y, w, h) = at[i]
            return (1 until c).none { k -> k != i && at[k][1] < y + h && at[k][1] + at[k][3] > y && at[k][0] < x + w + DIGIT_NEAR && at[k][0] + at[k][2] > x - DIGIT_NEAR } &&
                (1 until c).any { k -> at[k][1] >= y + h && at[k][4] >= 12 && !edge(at[k][0], at[k][2], at[k][3], width) }
        }
        return BooleanArray(c) { i -> i > 0 && edge(at[i][0], at[i][2], at[i][3], width) && (at[i][3] >= EDGE_HIGH || at[i][3] >= DIGIT_HIGH && alone(i)) }
    }

    /** The part of the page that lies clear of its rim, where the print is looked for. */
    fun inner(page: IntArray): IntArray {
        val ix = ((page[2] - page[0]) * .02).toInt(); val iy = ((page[3] - page[1]) * .015).toInt()
        return intArrayOf(page[0] + ix, page[1] + iy, page[2] - ix, page[3] - iy)
    }

    /** One text page of a book, for [book]; [blurred] when its shot is: its print is broken then, and says nothing of the book's size. */
    class TextPage(val side: Char, val page: IntArray, val print: Print, val blurred: Boolean = false)

    /**
     * The cut of every text page of a book. A running head is a line that stands apart at the same end of most pages, at the same
     * height on every page that has it (which a chapter's title does not); a page number stands apart and is short. With [numbers]
     * off both are left out. [base] is the size of a page set by hand for the book, across and down, as shares of the page's height. Gives null for every page when the book has no page with a usual block of print.
     */
    fun book(pages: List<TextPage>, numbers: Boolean, base: DoubleArray? = null): List<TextCut?> {
        fun height(q: TextPage) = q.page[3] - q.page[1]
        fun at(q: TextPage, top: Boolean): Double = (if (top) q.print.trim!![0] else q.print.trim!![1]) / (q.print.scale * height(q))
        val text = pages.filter { it.print.box != null && it.print.trim != null }
        val heads = arrayOfNulls<Double>(2)
        for (e in 0..1) {
            val c = text.filter { (if (e == 0) it.print.top else it.print.bottom).kind == "head" }.map { at(it, e == 0) }
            if (c.isEmpty()) continue
            val m = c.maxByOrNull { v -> c.count { abs(it - v) < 0.015 } }!!
            if (c.count { abs(it - m) < 0.015 } >= max(3.0, 0.15 * text.size)) heads[e] = m
        }
        val boxes = HashMap<TextPage, IntArray?>(); val left = HashMap<TextPage, Boolean>(); val blank = HashMap<TextPage, Boolean>()
        for (q in pages) {
            val p = q.print; var box = p.box; var out = false
            if (p.box != null && p.trim != null) {
                fun leave(e: Int): Int? {
                    val end = if (e == 0) p.top else p.bottom
                    val h = heads[e]
                    return if (!numbers && (end.kind == "number" || (end.kind == "head" && h != null && abs(at(q, e == 0) - h) < 0.015))) end.row else null
                }
                val t = leave(0); val bt = leave(1); out = t != null || bt != null
                val from = t ?: p.trim[0]; val to = bt ?: p.trim[1]
                if (lettered(p, max(0, from), min(p.inkH, to)) == null) { blank[q] = true; box = null }
                else box = without(p, inner(q.page), from, to, q.side)
            }
            boxes[q] = box; left[q] = out
        }
        fun normal(q: TextPage): Boolean = boxes[q]?.let { (it[2] - it[0]).toDouble() * (it[3] - it[1]) > 0.35 * (q.page[2] - q.page[0]) * height(q) } ?: false
        val usual = pages.filter { normal(it) }
        if (usual.isEmpty()) return pages.map { null }
        fun shares(of: List<TextPage>, f: (TextPage, IntArray) -> Double) = of.map { f(it, boxes[it]!!) / height(it) }.toDoubleArray()
        // A regular page has the shape most pages with a usual block of print have. A cover's flap, two pages taken as one, a sheet
        // of another size are not regular: they keep their own size, and do not count for the book's.
        fun shape(q: TextPage) = (q.page[2] - q.page[0]).toDouble() / max(1, height(q))
        val usualShape = Num.median(usual.map { shape(it) }.toDoubleArray())
        // (How wide a page is found differs by a fifth among ordinary pages: the edge of the pages underneath counts with it at times.)
        fun regular(q: TextPage) = shape(q) / usualShape in 0.72..1.3
        // A blurred shot does not count either: the filter breaks its print into pieces, and what is found as its block is wider
        // or narrower than the print. (Shot 11 of the first test book, shaken, had set the width of the whole book.)
        val model = usual.filter { regular(it) && !it.blurred }.ifEmpty { usual.filter { regular(it) } }.ifEmpty { usual }
        // The book's size is that of its usual pages, never of its widest: nine pages in ten fit it — the left and the right
        // pages of a book differ by a few hundredths —, and it goes no further than [ROOM] over the middle one. A page
        // whose print is larger becomes larger by itself and changes no other (白い熊, 2026-12-24). Until 0.10.2 the size held the largest blocks that several pages share, and a
        // few pages with something wrong beside their print gave every page of the book a wide margin. The height counts
        // from a page a little above the middle: many pages of a book end early.
        val ws = shares(model) { _, b -> (b[2] - b[0]).toDouble() }; val hs = shares(model) { _, b -> (b[3] - b[1]).toDouble() }
        // set by hand instead ([base]): the whole size of a page of the book, its margins with it
        val byHand = base?.let { val w = it[0] / (1 + 2 * MARGIN); doubleArrayOf(w, max(0.1, it[1] - 2 * MARGIN * w)) }
        val frame = Frame(
            byHand?.get(0) ?: min(Num.percentile(ws, 90.0), Num.median(ws) * ROOM), byHand?.get(1) ?: min(Num.percentile(hs, 90.0), Num.percentile(hs, 60.0) * ROOM),
            Num.median(shares(model) { q, b -> (b[1] - q.page[1]).toDouble() }),
            "LRS".associateWith { sd -> model.filter { it.side == sd }.takeIf { it.isNotEmpty() }?.let { Num.median(shares(it) { q, b -> (b[0] - q.page[0]).toDouble() }) } ?: 0.1 },
        )
        val usualW = Num.median(ws)
        return pages.map { q ->
            val b = boxes[q]; val h = height(q); val m = (MARGIN * frame.w * h).toInt()
            val fw = Num.round(frame.w * h); val fh = Num.round(frame.h * h)
            if (!regular(q)) {
                // its own size: tight to its print, or the page itself where there is none
                if (b != null) return@map TextCut(intArrayOf(max(b[0] - m, 0), max(b[1] - m, 0), b[2] + m, b[3] + m), b, TIGHT, left[q] == true, marks = marks(q.print, inner(q.page)))
                val d = ((q.page[2] - q.page[0]) * .012).toInt()
                return@map TextCut(intArrayOf(q.page[0] + d, q.page[1] + d, q.page[2] - d, q.page[3] - d), null, WHOLE, false, blank[q] == true)
            }
            // The margin takes up a block a little larger than the size; a larger one makes its own page larger, in that direction alone.
            val wide = b != null && b[2] - b[0] > fw * FITS; val high = b != null && b[3] - b[1] > fh + fw * (FITS - 1)
            // The book's size, in the page's own measure: around the print where it fills the size, at the usual place where it is short.
            fun place(lo: Int?, hi: Int?, size: Int, usualAt: Double): Int {
                if (lo == null || hi == null) return Num.round(usualAt)
                if (hi - lo >= 0.9 * size) return lo - (size - (hi - lo)) / 2
                return Num.round(usualAt).coerceIn(min(hi - size, lo), max(hi - size, lo))
            }
            // Across, the room the size leaves beside a usual block is shared by both sides. A narrower block — verses, a short
            // page — stands at its usual place, but never nearer to an edge than a usual one does. (A page's own edge is found
            // now nearer, now farther, and a block under nine tenths of the size had all the room put on one side for it:
            // page 42 of 白い熊's “Antická atletika”, 2026-12-23.)
            val spare = max(0, Num.round((frame.w - usualW) * h / 2))
            fun across(lo: Int?, hi: Int?): Int {
                val at = q.page[0] + frame.left[q.side]!! * h - spare
                if (lo == null || hi == null) return Num.round(at)
                if (hi - lo >= fw - 2 * spare) return lo - (fw - (hi - lo)) / 2
                return Num.round(at).coerceIn(hi + spare - fw, lo - spare)
            }
            val x = if (wide) b!![0] else across(b?.get(0), b?.get(2)); val x1 = if (wide) b!![2] else x + fw
            val y = if (high) b!![1] else place(b?.get(1), b?.get(3), fh, q.page[1] + frame.top * h); val y1 = if (high) b!![3] else y + fh
            TextCut(intArrayOf(x - m, y - m, x1 + m, y1 + m), b, if (wide || high) TIGHT else if (normal(q)) USUAL else if (b != null) SHORT else EMPTY, left[q] == true, blank[q] == true, if (b != null) marks(q.print, inner(q.page)) else emptyList())
        }
    }

    /** Print on the rim of a page's area or beyond it ([rim]): its picture, 0 and 255, of the page's picture's size, and the page's area grown to hold it. */
    class Rim(val print: Mat, val page: IntArray)

    /** A letter is at least this high and at most that, as shares of the page's height; a word run together at most [LETTER_WIDE] of its width ([rim]). */
    private const val LETTER_LOW = 0.0035
    private const val LETTER_HIGH = 0.05
    private const val LETTER_WIDE = 0.2
    /** Letters of one row stand no further apart than their height by this; a thin upright piece no further from a letter than by [LETTER_BESIDE]. */
    private const val LETTER_GAP = 1.2
    private const val LETTER_BESIDE = 0.6
    /** This much of what lies around print on the rim is paper, by its colour. */
    private const val RIM_PAPER = 0.55
    /** How much room print on the rim gets on its outer side, as a share of the page's height. */
    private const val RIM_ROOM = 0.005

    /** The rows that letters stand in: for each of the letters [ids] — parts of [st], from left to right — the row's own number. */
    private fun rows(st: IntArray, ids: List<Int>, thin: BooleanArray, high: Int): IntArray {
        val group = IntArray(st.size / 5) { it }
        fun root(i: Int): Int { var r = i; while (group[r] != r) r = group[r]; var k = i; while (group[k] != r) { val nx = group[k]; group[k] = r; k = nx }; return r }
        val reach = (LETTER_GAP * high).toInt()
        for ((k, i) in ids.withIndex()) {
            val xi = st[5 * i]; val yi = st[5 * i + 1]; val wi = st[5 * i + 2]; val hi = st[5 * i + 3]
            for (m in k + 1 until ids.size) {
                val j = ids[m]; val gap = st[5 * j] - (xi + wi)
                if (gap > reach) break
                val yj = st[5 * j + 1]; val hj = st[5 * j + 3]; val least = min(hi, hj)
                if (min(yi + hi, yj + hj) - max(yi, yj) < 0.5 * least) continue
                if (gap <= (if (thin[i] || thin[j]) LETTER_BESIDE else LETTER_GAP) * least) group[root(i)] = root(j)
            }
        }
        for (i in ids) group[i] = root(i)
        return group
    }

    /**
     * The print that stands beside a hand; null where there is none. A hand is taken wider than the skin, so that the thumb's own
     * rim goes with it, and in the shade around it the specks go; with both went the words of a line that runs on beside a thumb
     * — of the last line of a page held at its foot, most of all (page 172 of 白い熊's “Antická atletika”, 2026-12-24; the notes
     * at the foot of `test5`). Print is told there as on the rim ([rim]): letters that stand in a row — a row that comes out of
     * the hand's reach, with letters that lie clear of it. What touches the skin itself is the thumb.
     */
    fun beside(bw: Mat, hands: Hands, page: IntArray): Mat? = bag { b ->
        val at = b.mat(); Core.bitwise_or(hands.mask, hands.shade, at)
        if (Core.countNonZero(at) == 0) return@bag null
        val pw = page[2] - page[0]; val ph = page[3] - page[1]; val cols = bw.cols(); val rws = bw.rows()
        val dark = b.mat(); Imgproc.threshold(bw, dark, 127.0, 255.0, Imgproc.THRESH_BINARY_INV)
        val labels = b.mat(); val stats = b.mat(); val n = Imgproc.connectedComponentsWithStats(dark, labels, stats, b.mat(), 8, CvType.CV_32S)
        if (n < 2) return@bag null
        val st = IntArray(n * 5); stats.get(0, 0, st)
        // how much of each part lies in a hand's reach, and whether it touches skin
        val reached = IntArray(n); val skin = BooleanArray(n)
        val box = Imgproc.boundingRect(at); val near = b.own(Cv.grown(hands.core, 2))
        val line = IntArray(box.width); val a = ByteArray(box.width); val c = ByteArray(box.width)
        for (y in box.y until box.y + box.height) {
            labels.get(y, box.x, line); at.get(y, box.x, a); near.get(y, box.x, c)
            for (x in 0 until box.width) { val i = line[x]; if (i > 0) { if (a[x].toInt() != 0) reached[i]++; if (c[x].toInt() != 0) skin[i] = true } }
        }
        val low = max(8, (ph * LETTER_LOW).toInt()); val high = (ph * LETTER_HIGH).toInt(); val wide = (pw * LETTER_WIDE).toInt()
        val letter = BooleanArray(n); val thin = BooleanArray(n); var any = false
        for (i in 1 until n) {
            val x = st[5 * i]; val y = st[5 * i + 1]; val w = st[5 * i + 2]; val h = st[5 * i + 3]; val area = st[5 * i + 4]
            if (skin[i] || x <= 0 || y <= 0 || x + w >= cols || y + h >= rws) continue
            if (h < low || h > high || w < 3 || w > wide || w > 6 * h || area < 20) continue
            if (w > 1.5 * h && area > 0.9 * w * h) continue
            letter[i] = true; thin[i] = 2 * h > 9 * w
            if (reached[i] > 0) any = true
        }
        if (!any) return@bag null
        val ids = (1 until n).filter { letter[it] }.sortedBy { st[5 * it] }
        val row = rows(st, ids, thin, high)
        val size = IntArray(n); val solid = IntArray(n); val clear = IntArray(n)
        for (i in ids) { val r = row[i]; size[r]++; if (!thin[i]) { solid[r]++; if (reached[i] == 0) clear[r]++ } }
        val spared = HashSet<Int>(); val boxes = ArrayList<IntArray>()
        for ((r, members) in ids.filter { reached[it] > 0 }.groupBy { row[it] }) {
            if (size[r] < BESIDE_ROW || clear[r] < BESIDE_CLEAR) continue
            spared.addAll(members)
            val x0 = members.minOf { st[5 * it] }; val y0 = members.minOf { st[5 * it + 1] }; val x1 = members.maxOf { st[5 * it] + st[5 * it + 2] }; val y1 = members.maxOf { st[5 * it + 1] + st[5 * it + 3] }
            val rise = y1 - y0; boxes.add(intArrayOf(x0 - rise / 2, y0 - 6 * rise / 10, x1 + rise / 2, y1 + 4 * rise / 10))
        }
        if (spared.isEmpty()) return@bag null
        // with a row its small parts: dots, accents, commas
        for (i in 1 until n) {
            if (i in spared || skin[i] || reached[i] == 0) continue
            val x = st[5 * i]; val y = st[5 * i + 1]; val w = st[5 * i + 2]; val h = st[5 * i + 3]
            if (h > high || w > high) continue
            if (boxes.any { x >= it[0] && y >= it[1] && x + w <= it[2] && y + h <= it[3] }) spared.add(i)
        }
        Cv.parts(labels, stats, spared)
    }

    /** A row beside a hand is print with this many letters, of which so many lie clear of the hand's reach ([beside]). */
    private const val BESIDE_ROW = 4
    private const val BESIDE_CLEAR = 2

    /** The page whose inner part ([inner]) is [r]. */
    private fun around(r: IntArray): IntArray {
        fun by(size: Int, share: Double): Int { var i = (size * share / (1 - 2 * share)).toInt(); while (((size + 2 * i) * share).toInt() > i) i++; while (((size + 2 * i) * share).toInt() < i) i--; return i }
        val ix = by(r[2] - r[0], .02); val iy = by(r[3] - r[1], .015)
        return intArrayOf(r[0] - ix, r[1] - iy, r[2] + ix, r[3] + iy)
    }

    /**
     * The print that lies on the rim of the page's area or beyond it, and the area that holds it; null where there is none. [bw] is
     * the page as the filter made it, [image] as it was photographed, [hands] what [hands] found; [page] the page's area.
     *
     * The cleaning takes away what touches the rim of the area's inner part and all that lies beyond: the table, the shade of the
     * fold, the edges of the pages underneath, the letters of the facing page. But a page's edge is found now nearer, now farther,
     * and print stood there too: page numbers at the foot, the first letters of a title, the last line of a page, the ends of lines
     * at the fold — all of them cleaned away, in book after book (白い熊's “Olympijský mýtus” and “Antická atletika”,
     * 2026-12-24), and differently from one making of the same shot to the next. So print is told there by what it is: letters
     * that stand in a row. On a side of the page such a row stays where it runs on into the page — the facing page's letters lie
     * beyond a gutter —; at the head and the foot where it lies on paper. A single part, thin upright pieces among themselves,
     * a line along the rim, anything that reaches the picture's own rim or lies at a hand are not print.
     */
    fun rim(bw: Mat, image: Mat, hands: Mat, page: IntArray): Rim? = bag { b ->
        val pw = page[2] - page[0]; val ph = page[3] - page[1]; val cols = bw.cols(); val rows = bw.rows()
        val inner = inner(page)
        // clear of the strip that [clean] tells by what hangs on the rim
        val c0 = inner[0] + 3; val c1 = inner[1] + 3; val c2 = inner[2] - 3; val c3 = inner[3] - 3
        val dark = b.mat(); Imgproc.threshold(bw, dark, 127.0, 255.0, Imgproc.THRESH_BINARY_INV); dark.setTo(Scalar(0.0), hands)
        val labels = b.mat(); val stats = b.mat(); val n = Imgproc.connectedComponentsWithStats(dark, labels, stats, b.mat(), 8, CvType.CV_32S)
        if (n < 2) return@bag null
        val st = IntArray(n * 5); stats.get(0, 0, st)
        val low = max(8, (ph * LETTER_LOW).toInt()); val high = (ph * LETTER_HIGH).toInt(); val wide = (pw * LETTER_WIDE).toInt()
        val letter = BooleanArray(n); val thin = BooleanArray(n); val within = BooleanArray(n); val across = BooleanArray(n)
        var any = false
        for (i in 1 until n) {
            val x = st[5 * i]; val y = st[5 * i + 1]; val w = st[5 * i + 2]; val h = st[5 * i + 3]; val a = st[5 * i + 4]
            if (x <= 0 || y <= 0 || x + w >= cols || y + h >= rows) continue        // the table, the facing page, what the picture's rim was drawn out to
            if (h < low || h > high || w < 3 || w > wide || w > 6 * h || a < 20) continue
            if (w > 1.5 * h && a > 0.9 * w * h) continue                             // a solid block
            letter[i] = true; thin[i] = 2 * h > 9 * w
            across[i] = x >= c0 && x + w <= c2                                       // within the area from side to side
            within[i] = across[i] && y >= c1 && y + h <= c3
            if (!within[i]) any = true
        }
        if (!any) return@bag null
        // the rows: letters that stand beside each other
        val ids = (1 until n).filter { letter[it] }.sortedBy { st[5 * it] }
        val row = rows(st, ids, thin, high); fun root(i: Int) = row[i]
        val size = IntArray(n); val solid = IntArray(n); val inside = BooleanArray(n); val anchor = BooleanArray(n)
        for (i in ids) { val r = root(i); size[r]++; if (!thin[i]) solid[r]++; if (within[i]) inside[r] = true; if (across[i]) anchor[r] = true }
        // what lies at a hand: the rim of a finger, its nail
        val by = max(4, (pw * .005).toInt())
        fun atHand(i: Int): Boolean {
            val x0 = max(st[5 * i] - by, 0); val y0 = max(st[5 * i + 1] - by, 0); val x1 = min(st[5 * i] + st[5 * i + 2] + by, cols); val y1 = min(st[5 * i + 1] + st[5 * i + 3] + by, rows)
            return Core.countNonZero(hands.submat(Rect(x0, y0, x1 - x0, y1 - y0))) > 0
        }
        // the rows on the rim, each by its own bounds
        val rimmed = ids.filter { !within[it] }.groupBy { root(it) }.filter { (r, _) -> size[r] >= 2 && solid[r] >= 1 }
        if (rimmed.isEmpty()) return@bag null
        // the paper's colour, asked only where a row stands by itself
        var lab: Mat? = null; var mid: IntArray? = null; val k = 4
        fun onPaper(x0: Int, y0: Int, x1: Int, y1: Int): Boolean {
            if (lab == null) {
                val small = b.mat(); Imgproc.resize(image, small, Size(), 1.0 / k, 1.0 / k, Imgproc.INTER_AREA); Imgproc.cvtColor(small, small, Imgproc.COLOR_BGR2Lab); lab = small
                val ch = ArrayList<Mat>(); Core.split(small, ch); ch.forEach { b.own(it) }
                val area = Rect(c0 / k, c1 / k, max(1, min(c2 / k, small.cols()) - c0 / k), max(1, min(c3 / k, small.rows()) - c1 / k))
                // of the brighter half: the print does not count
                val light = Num.percentile(Cv.histogram(ch[0].submat(area), Mat()), 50.0)
                val paper = b.mat(); Core.compare(ch[0].submat(area), Scalar(light), paper, Core.CMP_GE)
                mid = IntArray(3) { c -> Num.percentile(Cv.histogram(ch[c].submat(area), paper), 50.0).toInt() }
            }
            val l = lab!!; val m = mid!!
            val a0 = (x0 / k).coerceIn(0, l.cols() - 1); val b0 = (y0 / k).coerceIn(0, l.rows() - 1); val a1 = ((x1 + k - 1) / k).coerceIn(a0 + 1, l.cols()); val b1 = ((y1 + k - 1) / k).coerceIn(b0 + 1, l.rows())
            val part = b.mat(); Core.inRange(l.submat(Rect(a0, b0, a1 - a0, b1 - b0)), Scalar(m[0] * .75, m[1] - 9.0, m[2] - 12.0), Scalar(255.0, m[1] + 9.0, m[2] + 12.0), part)
            return Core.countNonZero(part) >= RIM_PAPER * (a1 - a0) * (b1 - b0)
        }
        val spared = HashSet<Int>(); val boxes = ArrayList<IntArray>()
        for ((r, members) in rimmed) {
            // on a side of the page, only what runs on into it; at the head and the foot, what stands on paper
            val own = members.filter { (across[it] || anchor[r]) && !atHand(it) }
            if (own.isEmpty()) continue
            val x0 = own.minOf { st[5 * it] }; val y0 = own.minOf { st[5 * it + 1] }; val x1 = own.maxOf { st[5 * it] + st[5 * it + 2] }; val y1 = own.maxOf { st[5 * it + 1] + st[5 * it + 3] }
            val rise = y1 - y0
            if (!inside[r] && !onPaper(x0 - rise / 2, y0 - rise / 2, x1 + rise / 2, y1 + rise / 2)) continue
            spared.addAll(own); boxes.add(intArrayOf(x0 - rise / 2, y0 - 6 * rise / 10, x1 + rise / 2, y1 + 4 * rise / 10))
        }
        if (spared.isEmpty()) return@bag null
        // with a row its small parts: dots, accents, commas, a thin letter that stands apart
        for (i in 1 until n) {
            if (i in spared) continue
            val x = st[5 * i]; val y = st[5 * i + 1]; val w = st[5 * i + 2]; val h = st[5 * i + 3]
            if (x <= 0 || y <= 0 || x + w >= cols || y + h >= rows || h > high || w > wide) continue
            if (x >= c0 && y >= c1 && x + w <= c2 && y + h <= c3) continue
            if (boxes.any { x >= it[0] && y >= it[1] && x + w <= it[2] && y + h <= it[3] } && !atHand(i)) spared.add(i)
        }
        var x0 = inner[0]; var y0 = inner[1]; var x1 = inner[2]; var y1 = inner[3]; val room = max(12, (ph * RIM_ROOM).toInt())
        for (i in spared) { x0 = min(x0, st[5 * i] - room); y0 = min(y0, st[5 * i + 1] - room); x1 = max(x1, st[5 * i] + st[5 * i + 2] + room); y1 = max(y1, st[5 * i + 1] + st[5 * i + 3] + room) }
        // (the area may reach past the picture, as a cut may: it is a measure, and its inner part is what is looked at)
        Rim(Cv.parts(labels, stats, spared), around(intArrayOf(max(x0, 0), max(y0, 0), min(x1, cols), min(y1, rows))))
    }

    /** A text page's black-and-white picture made clean: hands and everything outside [inner] become paper, and so does what hangs on the rim — but for the print there, [spare] ([rim]). */
    fun clean(bw: Mat, hands: Mat, inner: IntArray, shade: Mat? = null, spare: Mat? = null) = bag { b ->
        if (spare == null) bw.setTo(Scalar(255.0), hands) else { val h = b.own(hands.clone()); h.setTo(Scalar(0.0), spare); bw.setTo(Scalar(255.0), h) }
        val keep = b.own(Mat.zeros(bw.size(), CvType.CV_8U)); val r = Rect(inner[0], inner[1], inner[2] - inner[0], inner[3] - inner[1])
        keep.submat(r).setTo(Scalar(255.0)); Core.bitwise_not(keep, keep); if (spare != null) keep.setTo(Scalar(0.0), spare); bw.setTo(Scalar(255.0), keep)
        val sub = bw.submat(r); val dark = b.mat(); Imgproc.threshold(sub, dark, 127.0, 255.0, Imgproc.THRESH_BINARY_INV)
        val labels = b.mat(); val stats = b.mat(); Imgproc.connectedComponentsWithStats(dark, labels, stats, b.mat(), 8, CvType.CV_32S)
        val ids = HashSet<Int>()
        for (strip in listOf(Rect(0, 0, r.width, 3), Rect(0, r.height - 3, r.width, 3), Rect(0, 0, 3, r.height), Rect(r.width - 3, 0, 3, r.height))) {
            val v = IntArray(strip.width * strip.height); labels.submat(strip).get(0, 0, v); v.forEach { if (it > 0) ids.add(it) }
        }
        // print that reaches over the rim does not hang on it, and print beside a hand is no speck
        val print = HashSet<Int>()
        if (spare != null) {
            val part = spare.submat(r); val box = Imgproc.boundingRect(part)
            val row = IntArray(box.width); val set = ByteArray(box.width)
            for (y in box.y until box.y + box.height) { labels.get(y, box.x, row); part.get(y, box.x, set); for (x in 0 until box.width) if (set[x].toInt() != 0 && row[x] > 0) print.add(row[x]) }
            ids.removeAll(print)
        }
        val hang = b.own(Cv.parts(labels, stats, ids)); sub.setTo(Scalar(255.0), hang)
        if (shade == null) return@bag
        // A deep shadow — the fold itself, a page that stands up beside this one, a thumb's own — is a blot or a dash to the
        // filter, with specks around it. The blot hangs on the rim and is gone, the thumb is gone; in the shade the specks beside
        // them go with them. Print in the shade stays. (Nothing goes here that the shade taken for a hand did not take before,
        // but for the rest of a part that lay across its rim.)
        val sh = shade.submat(r)
        val left = b.mat(); Core.bitwise_and(dark, sh, left); left.setTo(Scalar(0.0), hang)
        if (Core.countNonZero(left) == 0) return@bag
        val box = Imgproc.boundingRect(left)       // only where there is print in the shade
        val n = stats.rows(); val all = IntArray(n * 5); stats.get(0, 0, all); val size = IntArray(n) { all[it * 5 + Imgproc.CC_STAT_AREA] }
        val row = IntArray(box.width); val dim = ByteArray(box.width)
        /** How much of each part lies where [mask] is set. */
        fun share(mask: Mat): IntArray {
            val of = IntArray(n)
            for (y in box.y until box.y + box.height) {
                labels.get(y, box.x, row); mask.get(y, box.x, dim)
                for (x in 0 until box.width) if (dim[x].toInt() != 0 && row[x] > 0) of[row[x]]++
            }
            return of
        }
        val shaded = share(sh)
        // the blot itself where it does not reach the rim — a hand may lie between: what is larger than any letter of a headline
        val most = (r.width / BLOT) * (r.width / BLOT)
        val blots = (1 until n).filter { it !in ids && shaded[it] * 2 > size[it] && size[it] >= most }
        val seed = b.mat(); Core.bitwise_and(hang, sh, seed); Core.bitwise_or(seed, hands.submat(r), seed)
        if (blots.isNotEmpty()) Core.bitwise_or(seed, b.own(Cv.parts(labels, stats, blots)), seed)
        val k = 4; val less = b.mat(); Imgproc.resize(seed, less, Size(), 1.0 / k, 1.0 / k, Imgproc.INTER_AREA)
        Imgproc.threshold(less, less, 0.0, 255.0, Imgproc.THRESH_BINARY)
        val zone = b.mat(); Imgproc.resize(b.own(Cv.grown(less, (r.width * SPECKS_BY / k).toInt())), zone, sub.size(), 0.0, 0.0, Imgproc.INTER_NEAREST); Core.bitwise_and(zone, sh, zone)
        val into = share(zone)
        // … and so does the dust: what is smaller than any printed mark (a third of a millimetre on a page of 14 cm)
        val dust = max(6, (r.width / DUST) * (r.width / DUST))
        val specks = (1 until n).filter { it !in ids && it !in print && (into[it] * 2 > size[it] || (shaded[it] * 2 > size[it] && (size[it] <= dust || size[it] >= most))) }
        if (specks.isNotEmpty()) sub.setTo(Scalar(255.0), b.own(Cv.parts(labels, stats, specks)))
    }

    /** The cut of a clean text page; where lines are left out, what lies above and below the print becomes paper. */
    /**
     * Makes a region of a page's picture paper (left, top, right, bottom): white on a text page; on a colour page the tone of what
     * lies around the region, running evenly from edge to edge — an edge at the picture's rim takes the tone of the one facing it.
     */
    fun paper(picture: Mat, region: IntArray) {
        val x0 = region[0].coerceIn(0, picture.cols()); val y0 = region[1].coerceIn(0, picture.rows())
        val x1 = region[2].coerceIn(x0, picture.cols()); val y1 = region[3].coerceIn(y0, picture.rows())
        val w = x1 - x0; val h = y1 - y0
        if (w < 1 || h < 1) return
        if (picture.channels() == 1) { val part = picture.submat(Rect(x0, y0, w, h)); part.setTo(Scalar(255.0)); part.release(); return }
        bag { b ->
            val m = 8
            // the tone along one edge: a strip just outside it, averaged across and smoothed along
            fun edge(r: Rect, along: Int): FloatArray? {
                if (r.width < 1 || r.height < 1) return null
                val strip = b.own(picture.submat(r)); val line = b.mat()
                Core.reduce(strip, line, if (along == w) 0 else 1, Core.REDUCE_AVG, CvType.CV_32F)
                Imgproc.GaussianBlur(line, line, Size(0.0, 0.0), max(3.0, along * 0.04), 0.0, Core.BORDER_REPLICATE)
                return FloatArray(along * 3).also { line.get(0, 0, it) }
            }
            var top = edge(Rect(x0, max(0, y0 - m), w, y0 - max(0, y0 - m)), w); var bottom = edge(Rect(x0, y1, w, min(picture.rows(), y1 + m) - y1), w)
            var left = edge(Rect(max(0, x0 - m), y0, x0 - max(0, x0 - m), h), h); var right = edge(Rect(x1, y0, min(picture.cols(), x1 + m) - x1, h), h)
            top = top ?: bottom; bottom = bottom ?: top; left = left ?: right; right = right ?: left
            if (top == null && left == null) return@bag
            val out = ByteArray(w * h * 3)
            for (y in 0 until h) {
                if (y % 64 == 0) Breath.take()
                val v = if (h > 1) y.toFloat() / (h - 1) else 0f
                for (x in 0 until w) {
                    val u = if (w > 1) x.toFloat() / (w - 1) else 0f
                    for (c in 0..2) {
                        val across = top?.let { t -> (1 - v) * t[x * 3 + c] + v * bottom!![x * 3 + c] }
                        val down = left?.let { l -> (1 - u) * l[y * 3 + c] + u * right!![y * 3 + c] }
                        // where both pairs of edges are there, each counts the more the nearer its edge is
                        val value = if (across != null && down != null) {
                            val a = min(u, 1 - u) * w; val d = min(v, 1 - v) * h
                            if (a + d <= 0f) (across + down) / 2 else (across * a + down * d) / (a + d)
                        } else across ?: down!!
                        out[(y * w + x) * 3 + c] = value.coerceIn(0f, 255f).toInt().toByte()
                    }
                }
            }
            val part = b.own(picture.submat(Rect(x0, y0, w, h))); part.put(0, 0, out)
        }
    }

    fun text(clean: Mat, c: TextCut): Mat {
        // The cut may reach past the picture: the size is the book's, and what lies outside is paper.
        val w = max(1, c.cut[2] - c.cut[0]); val h = max(1, c.cut[3] - c.cut[1])
        val out = Mat(h, w, clean.type(), Scalar(255.0))
        val x0 = max(c.cut[0], 0); val y0 = max(c.cut[1], 0); val x1 = min(c.cut[2], clean.cols()); val y1 = min(c.cut[3], clean.rows())
        if (x1 > x0 && y1 > y0) clean.submat(Rect(x0, y0, x1 - x0, y1 - y0)).copyTo(out.submat(Rect(x0 - c.cut[0], y0 - c.cut[1], x1 - x0, y1 - y0)))
        if (c.blank) { out.setTo(Scalar(255.0)); return out }
        // beside the print there is nothing but marks that were told from it ([lettered], [without]): they become paper
        val beside = c.box
        if (beside != null && c.how != HAND && c.how != WHOLE) {
            val d = max(4, w / 100); val l = beside[0] - d - c.cut[0]; val r = beside[2] + d - c.cut[0]
            if (l > 0) out.colRange(0, min(l, w)).setTo(Scalar(255.0))
            if (r < w) out.colRange(max(r, 0), w).setTo(Scalar(255.0))
        }
        for (k in c.marks) {
            val l = max(k[0] - c.cut[0], 0); val t = max(k[1] - c.cut[1], 0); val r = min(k[2] - c.cut[0], w); val u = min(k[3] - c.cut[1], h)
            if (r > l && u > t) out.submat(Rect(l, t, r - l, u - t)).setTo(Scalar(255.0))
        }
        if (c.leftOut) {
            val b = c.box
            if (b == null) out.setTo(Scalar(255.0)) else {
                if (b[1] > c.cut[1]) out.rowRange(0, min(b[1] - c.cut[1], h)).setTo(Scalar(255.0))
                if (b[3] < c.cut[3]) out.rowRange(max(b[3] - c.cut[1], 0).coerceAtMost(h), h).setTo(Scalar(255.0))
            }
        }
        return out
    }

    /** How far in from the left and the right rim a colour page really begins: a strip of the cover, of the table or of the facing page
     *  shows as a sharp step, over the page's whole height, close to the rim. */
    private fun strips(img: Mat, page: IntArray): IntArray {
        val (x0, y0, x1, y1) = page; val pw = x1 - x0; val ph = y1 - y0
        val w = (pw * 0.045).toInt(); val d = max(3, (pw * 0.006).toInt()); val take = min(w + d + 2, pw)
        val ya = y0 + ph / 10; val yb = y1 - ph / 10
        if (yb - ya < 8 || take < d + 2) return intArrayOf(0, 0)
        return IntArray(2) { sideIx ->
            val lab = bag { b ->
                val m = b.mat()
                Imgproc.GaussianBlur(img.submat(Rect(if (sideIx == 0) x0 else x1 - take, ya, take, yb - ya)), m, Size(5.0, 1.0), 0.0, 0.0, Core.BORDER_REFLECT_101 or Core.BORDER_ISOLATED)
                Imgproc.cvtColor(m, m, Imgproc.COLOR_BGR2Lab); ByteArray(take * (yb - ya) * 3).also { m.get(0, 0, it) }
            }
            val rows = Num.range(0, yb - ya, 4); val v = DoubleArray(rows.size); var hit = -1
            fun px(row: Int, c: Int, ch: Int): Int = lab[(row * take + (if (sideIx == 0) c else take - 1 - c)) * 3 + ch].toInt() and 255
            for (c in 0 until min(w, take - d)) {
                for ((i, r) in rows.withIndex()) v[i] = (abs(px(r, c + d, 0) - px(r, c, 0)) + abs(px(r, c + d, 1) - px(r, c, 1)) + abs(px(r, c + d, 2) - px(r, c, 2))).toDouble()
                if (Num.median(v) > 22) hit = c
            }
            if (hit < 0) 0 else hit + d + 2
        }
    }

    /** Around a thumb, paper is what is no darker than the paper there by more than [PLAIN_L] and has its colour within [PLAIN_C] (Lab, smoothed). */
    private const val PLAIN_L = 16.0
    private const val PLAIN_C = 6.0
    /** The thumb lies on plain paper where this share of what is around it is paper; it may then cover this share of the page. */
    private const val PLAIN_SHARE = 0.9
    private const val DEEP_MOST = 0.07

    /**
     * The thumbs on a colour page: skin that reaches in from outside the page, across its outer or lower edge. Skin printed on the page
     * ends at the page's edge; a thumb goes on beyond it, and that part outside gives its colour. A small wedge of the table that shows
     * at a corner, where the page is lifted or rounded, is taken with it. Null where there is none.
     */
    private fun thumbs(natural: Mat, page: IntArray, side: Char): Mat? = bag { b ->
        // Looked for at half the size: a thumb is large, every measure of the search goes by the page's own size, and it is
        // a quarter of the work.
        val small = b.mat(); Imgproc.resize(natural, small, Size(), 0.5, 0.5, Imgproc.INTER_AREA)
        val found = thumbsIn(small, IntArray(4) { page[it] / 2 }, side) ?: return@bag null
        val full = Mat(); Imgproc.resize(found, full, natural.size(), 0.0, 0.0, Imgproc.INTER_NEAREST); found.release()
        full
    }

    /** [thumbs] on the page's picture at half its size. */
    private fun thumbsIn(natural: Mat, page: IntArray, side: Char): Mat? = bag { b ->
        val (x0, y0, x1, y1) = page; val w = x1 - x0; val h = y1 - y0; val iw = natural.cols(); val ih = natural.rows()
        val lab = b.mat(); Imgproc.GaussianBlur(natural, lab, Size(0.0, 0.0), 1.5); Imgproc.cvtColor(lab, lab, Imgproc.COLOR_BGR2Lab)
        val ch = ArrayList<Mat>(); Core.split(lab, ch); ch.forEach { b.own(it) }
        val core = b.mat(); Core.inRange(lab, Scalar(70.0, 142.0, 134.0), Scalar(215.0, 162.0, 156.0), core)     // outside the page lie also a mat, a cover's blurred rim: only clear skin starts a thumb
        fun region(vararg r: IntArray): Mat {
            val m = b.own(Mat.zeros(natural.size(), CvType.CV_8U))
            for (q in r) {
                val a = q[0].coerceIn(0, iw); val c = q[2].coerceIn(a, iw); val t = q[1].coerceIn(0, ih); val u = q[3].coerceIn(t, ih)
                if (c > a && u > t) m.submat(Rect(a, t, c - a, u - t)).setTo(Scalar(255.0))
            }
            return m
        }
        val gx = (0.008 * w).toInt(); val gy = (0.006 * h).toInt(); val lo = max(0, y0 + h / 3); val xl = max(0, x0 - gx)
        // what is printed may run a little past the edge found: outside begins beyond that
        val reaches = arrayListOf(intArrayOf(xl, y1 - (0.09 * h).toInt(), x1 + gx, y1 + gy)); val outs = arrayListOf(intArrayOf(0, y1 + gy, iw, ih))
        if (side == 'L' || side == 'S') { reaches.add(intArrayOf(xl, lo, x0 + (0.11 * w).toInt(), y1 + gy)); outs.add(intArrayOf(0, lo, xl, ih)) }
        if (side == 'R' || side == 'S') { reaches.add(intArrayOf(x1 - (0.11 * w).toInt(), lo, x1 + gx, y1 + gy)); outs.add(intArrayOf(x1 + gx, lo, iw, ih)) }
        val reach = region(*reaches.toTypedArray()); val out = region(*outs.toTypedArray()); val inside = region(page)
        // On plain paper a thumb may reach further in: there is nothing printed that it could be taken for.
        val deeps = arrayListOf(intArrayOf(xl, y1 - (0.30 * h).toInt(), x1 + gx, y1 + gy))
        if (side == 'L' || side == 'S') deeps.add(intArrayOf(xl, lo, x0 + (0.30 * w).toInt(), y1 + gy))
        if (side == 'R' || side == 'S') deeps.add(intArrayOf(x1 - (0.30 * w).toInt(), lo, x1 + gx, y1 + gy))
        val deep = region(*deeps.toTypedArray()); val far2 = (0.30 * h).toInt()
        val found = Mat.zeros(natural.size(), CvType.CV_8U)
        val seeds = b.mat(); Core.bitwise_and(core, out, seeds)
        val labels = b.mat(); val stats = b.mat(); val n = Imgproc.connectedComponentsWithStats(seeds, labels, stats, b.mat(), 8, CvType.CV_32S)
        val st = IntArray(5); val rr = (0.065 * h).toInt()
        Steps.mark("thumb-look")
        for (i in 1 until n) {
            stats.get(i, 0, st)
            if (st[4] < 0.0004 * w * h) continue
            bag { c ->
                val bx = Rect(st[0], st[1], st[2], st[3])
                val grow = far2 + rr
                val ax = max(0, bx.x - grow); val ay = max(0, bx.y - grow)
                val roi = Rect(ax, ay, min(iw, bx.x + bx.width + grow) - ax, min(ih, bx.y + bx.height + grow) - ay)
                val seed = c.mat(); Core.compare(labels.submat(roi), Scalar(i.toDouble()), seed, Core.CMP_EQ)
                val med = DoubleArray(3) { Num.percentile(Cv.histogram(ch[it].submat(roi), seed), 50.0) }
                val far = c.mat(); Core.bitwise_not(seed, far); Imgproc.distanceTransform(far, far, Imgproc.DIST_L2, 5)
                val near = c.mat(); Imgproc.threshold(far, near, rr.toDouble(), 255.0, Imgproc.THRESH_BINARY_INV); near.convertTo(near, CvType.CV_8U)   // a thumb reaches in only so far
                val like = c.mat()
                Core.inRange(lab.submat(roi), Scalar(ceil(med[0] - 30), ceil(med[1] - 9), ceil(med[2] - 10)), Scalar(floor(med[0] + 30), floor(med[1] + 9), floor(med[2] + 10)), like)
                val skin = c.mat(); like.copyTo(skin)
                val sv = ByteArray(roi.width * roi.height); seed.get(0, 0, sv)
                // what of [of] hangs together with the seed, as far as [within] lets it reach; only its part on the page counts
                fun reached(within: Mat, of: Mat): Mat {
                    val m = c.mat(); Core.bitwise_or(within, out.submat(roi), m); Core.bitwise_and(of, m, m); Core.bitwise_or(m, seed, m)
                    val l2 = c.mat(); val s2 = c.mat(); Imgproc.connectedComponentsWithStats(m, l2, s2, c.mat(), 8, CvType.CV_32S)
                    val lv = IntArray(sv.size); l2.get(0, 0, lv)
                    val ids = HashSet<Int>(); for (j in lv.indices) if (sv[j].toInt() != 0 && lv[j] > 0) ids.add(lv[j])
                    val blob = c.own(Cv.parts(l2, s2, ids)); Core.bitwise_and(blob, inside.submat(roi), blob)
                    return blob
                }
                fun around(m: Mat, from: Double, to: Double): Mat {
                    // by distance: as far from [m] as between the two shares of the page's height
                    val d = c.mat(); Core.bitwise_not(m, d); Imgproc.distanceTransform(d, d, Imgproc.DIST_L2, 3)
                    val band = c.mat(); Core.inRange(d, Scalar(from * h), Scalar(to * h), band); Core.bitwise_and(band, inside.submat(roi), band)
                    return band
                }
                Core.bitwise_and(near, reach.submat(roi), near)
                var blob = reached(near, skin); var size = Core.countNonZero(blob); var most = 0.05
                // Further in, where the thumb lies on plain paper: there nothing printed can be taken for it. Its skin gives the paper
                // around it; all that is not that paper and hangs together with it — its dark side, its nail, its shadow — is the thumb.
                val wide = c.mat(); Imgproc.threshold(far, wide, far2.toDouble(), 255.0, Imgproc.THRESH_BINARY_INV); wide.convertTo(wide, CvType.CV_8U)
                Core.bitwise_and(wide, deep.submat(roi), wide)
                val whole = reached(wide, skin); val all = Core.countNonZero(whole)
                if (all > size * 1.15 && all <= DEEP_MOST * w * h) {
                    val ring = around(whole, 0.02, 0.08)
                    val notSkin = c.mat(); Core.bitwise_not(skin, notSkin); Core.bitwise_and(ring, notSkin, ring)
                    if (Core.countNonZero(ring) > 0.25 * all) {
                        val here = DoubleArray(3) { Num.percentile(Cv.histogram(ch[it].submat(roi), ring), 50.0) }
                        val other = c.mat()
                        Core.inRange(lab.submat(roi), Scalar(here[0] - PLAIN_L, here[1] - PLAIN_C, here[2] - PLAIN_C), Scalar(255.0, here[1] + PLAIN_C, here[2] + PLAIN_C), other)
                        Core.bitwise_not(other, other)
                        val both = c.mat(); Core.bitwise_or(other, skin, both)
                        val more = reached(wide, both); val sum = Core.countNonZero(more)
                        val rim = around(more, 0.01, 0.035); val clean = c.mat(); Core.bitwise_not(other, clean); Core.bitwise_and(clean, rim, clean)
                        val share = Core.countNonZero(clean).toDouble() / max(1, Core.countNonZero(rim))
                        // a thumb is skin for a good part; a few specks of skin colour beside something dark are none
                        if (sum <= DEEP_MOST * w * h && share >= PLAIN_SHARE && all >= 0.15 * sum) {
                            val d = c.mat(); Core.bitwise_not(more, d); Imgproc.distanceTransform(d, d, Imgproc.DIST_L2, 3)
                            blob = c.mat(); Core.inRange(d, Scalar(0.0), Scalar(0.012 * h), blob); Core.bitwise_and(blob, inside.submat(roi), blob)
                            size = sum; most = DEEP_MOST
                        }
                    }
                }
                if (size >= 0.0003 * w * h && size <= most * w * h) Core.bitwise_or(found.submat(roi), blob, found.submat(roi))
            }
        }
        Steps.mark("thumb-seeds")
        // the table at a lower corner
        val dark = b.mat(); Core.inRange(ch[0], Scalar(0.0), Scalar(59.0), dark)
        val sum = b.mat()
        for (i in 1..2) { val d = b.mat(); Core.absdiff(ch[i], Scalar(128.0), d); d.convertTo(d, CvType.CV_16U); Core.multiply(d, d, d); if (i == 1) d.copyTo(sum) else Core.add(sum, d, sum) }
        val grey = b.mat(); Core.compare(sum, Scalar(625.0), grey, Core.CMP_LT); Core.bitwise_and(dark, grey, dark)
        val low = region(intArrayOf(0, y1 - (0.03 * h).toInt(), iw, ih)); Core.bitwise_and(low, reach, low); Core.bitwise_or(low, out, low)
        val where = b.mat(); Core.bitwise_and(dark, low, where)
        val outside = b.mat(); Core.bitwise_and(dark, out, outside)
        val l3 = b.mat(); val s3 = b.mat(); val n3 = Imgproc.connectedComponentsWithStats(where, l3, s3, b.mat(), 8, CvType.CV_32S)
        val reachIn = ArrayList<Int>()
        for (i in 1 until n3) {
            s3.get(i, 0, st)
            if (st[4] < 0.00005 * w * h) continue
            val r = Rect(st[0], st[1], st[2], st[3])
            if (r.x + r.width <= x0 || r.x >= x1 || r.y + r.height <= y0 || r.y >= y1) continue      // does not touch the page at all
            val eq = b.mat(); Core.compare(l3.submat(r), Scalar(i.toDouble()), eq, Core.CMP_EQ); Core.bitwise_and(eq, outside.submat(r), eq)
            if (Core.countNonZero(eq) > 0) reachIn.add(i)
        }
        val wedge = b.own(Cv.parts(l3, s3, reachIn)); Core.bitwise_and(wedge, inside, wedge)
        val l4 = b.mat(); val s4 = b.mat(); val n4 = Imgproc.connectedComponentsWithStats(wedge, l4, s4, b.mat(), 8, CvType.CV_32S)
        val small = (1 until n4).filter { s4.get(it, 0, st); st[4] >= 0.00005 * w * h && st[4] <= 0.004 * w * h }
        if (small.isNotEmpty()) Core.bitwise_or(found, b.own(Cv.parts(l4, s4, small)), found)
        Steps.mark("thumb-table")
        if (Core.countNonZero(found) == 0) { found.release(); return@bag null }
        Imgproc.dilate(found, found, b.own(Cv.ellipse(2 * (0.012 * h).toInt() + 1)))
        found
    }

    /** The cut of a colour page: the page itself, a little inside its edges, strips of what lies beside it left out, and thumbs
     *  filled from the page around them. [filtered] is changed. Gives the cut picture and its place. */
    fun colour(filtered: Mat, natural: Mat, page: IntArray, side: Char): Pair<Mat, IntArray> {
        val (x0, y0, x1, y1) = page; val i = ((x1 - x0) * .012).toInt()
        val s = strips(filtered, page); val l = max(s[0], i); val r = max(s[1], i)
        Steps.mark("strips")
        thumbs(natural, page, side)?.let { tm ->
            // only the page itself is the source: beyond its edge the thumb goes on
            val pr = Rect(x0, y0, x1 - x0, y1 - y0); val sub = filtered.submat(pr); val mask = tm.submat(pr)
            if (Core.countNonZero(mask) > 0) {
                val bx = Imgproc.boundingRect(mask)
                val ax = max(0, bx.x - 60); val ay = max(0, bx.y - 60)
                val around = Rect(ax, ay, min(pr.width, bx.x + bx.width + 59) - ax, min(pr.height, bx.y + bx.height + 59) - ay)
                // The paper under a thumb is made up at a quarter of the size and laid in enlarged: what is made up is smooth
                // anyway, and filling it point by point at full size was the longest step of a colour page.
                bag { b ->
                    val part = sub.submat(around); val under = mask.submat(around)
                    val to = Size(max(1, around.width / 4).toDouble(), max(1, around.height / 4).toDouble())
                    val less = b.mat(); Imgproc.resize(part, less, to, 0.0, 0.0, Imgproc.INTER_AREA)
                    // a point of the small picture that holds any of the thumb is made up whole
                    val hole = b.mat(); Imgproc.resize(under, hole, to, 0.0, 0.0, Imgproc.INTER_AREA); Imgproc.threshold(hole, hole, 0.0, 255.0, Imgproc.THRESH_BINARY)
                    val fill = b.mat(); Photo.inpaint(less, hole, fill, 3.0, Photo.INPAINT_TELEA)
                    val large = b.mat(); Imgproc.resize(fill, large, part.size(), 0.0, 0.0, Imgproc.INTER_CUBIC)
                    large.copyTo(part, under)
                }
                Steps.mark("thumb-fill")
            }
            tm.release()
        }
        val cut = intArrayOf(x0 + l, y0 + i, x1 - r, y1 - i)
        return filtered.submat(Rect(cut[0], cut[1], max(1, cut[2] - cut[0]), max(1, cut[3] - cut[1]))).clone() to cut
    }
}
