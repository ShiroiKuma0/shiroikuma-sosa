package shiroikuma.sosa.process

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Range
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** A page made flat: its picture with a margin around the page, the finger mask laid the same way, and where the page lies in the picture. */
class FlatPage(val image: Mat, val fingers: Mat, val page: IntArray) {
    fun release() { image.release(); fingers.release() }
}

/**
 * How a page is laid flat: for the points of a coarse grid ([gw] by [gh]) over its picture, [w] by [h], where each lies in the
 * flat spread ([mx], [my]). The picture is not made here. The levelling reads the page's lines from a grey copy ([grey]) and
 * says how the points have to move; only then is the picture laid ([lay]) — once, straight from the shot, where it used to
 * be laid three times over, each time a little softer: the spread, the page, the levelled page.
 */
class PageLay(private val f: Flat, private val fingers: Mat, private val gw: Int, private val gh: Int, private val mx: FloatArray, private val my: FloatArray, val w: Int, val h: Int, val page: IntArray) {
    /** A coarse grid of values as a full map [cols] by [rows]: filled in between, as OpenCV enlarges a picture. */
    private fun map(b: Bag, v: FloatArray, cols: Int, rows: Int): Mat {
        val coarse = b.own(Mat(gh, gw, CvType.CV_32F)); coarse.put(0, 0, v)
        val out = b.mat(); Imgproc.resize(coarse, out, Size(cols.toDouble(), rows.toDouble()), 0.0, 0.0, Imgproc.INTER_LINEAR)
        return out
    }

    /** The page in grey as the map lays it — at half its size with [half], which is enough for a large page and quicker. */
    fun grey(half: Boolean): Mat = bag { b ->
        val from = if (half) f.half else f.grayMat
        val kx = from.cols().toDouble() / f.w; val ky = from.rows().toDouble() / f.h
        val cols = if (half) (w + 1) / 2 else w; val rows = if (half) (h + 1) / 2 else h
        val fx = map(b, FloatArray(mx.size) { ((mx[it] + 0.5) * kx - 0.5).toFloat() }, cols, rows); val fy = map(b, FloatArray(my.size) { ((my[it] + 0.5) * ky - 0.5).toFloat() }, cols, rows)
        val out = Mat(); Imgproc.remap(from, out, fx, fy, Imgproc.INTER_LINEAR, Core.BORDER_REPLICATE, Scalar(0.0))
        out
    }

    /**
     * The page's picture and its finger mask. [move], on a grid of [mw] by [mh] over the picture, says how far below a point
     * the picture's own point lies that belongs there — what the levelling found; null for none.
     */
    fun lay(move: FloatArray?, mw: Int, mh: Int): FlatPage = bag { b ->
        // Where each point of the coarse grid lies in the flat spread, the levelling's move taken in. All of it is smooth: worked
        // out on the grid, it is filled in between.
        val cx: FloatArray; val cy: FloatArray
        if (move == null) { cx = mx; cy = my } else {
            cx = FloatArray(gw * gh); cy = FloatArray(gw * gh)
            for (i in 0 until gh) {
                val y = (i + 0.5f) * h / gh - 0.5f
                val v = ((y + 0.5f) * mh / h - 0.5f).coerceIn(0f, mh - 1f); val v0 = v.toInt().coerceIn(0, max(0, mh - 2)); val v1 = min(v0 + 1, mh - 1); val tv = v - v0
                for (j in 0 until gw) {
                    val x = (j + 0.5f) * w / gw - 0.5f
                    val u = ((x + 0.5f) * mw / w - 0.5f).coerceIn(0f, mw - 1f); val u0 = u.toInt().coerceIn(0, max(0, mw - 2)); val u1 = min(u0 + 1, mw - 1); val tu = u - u0
                    val m = (move[v0 * mw + u0] * (1 - tu) + move[v0 * mw + u1] * tu) * (1 - tv) + (move[v1 * mw + u0] * (1 - tu) + move[v1 * mw + u1] * tu) * tv
                    // the point so far below lies between two rows of the grid; beyond the picture it is the picture's rim
                    val at = ((y + m + 0.5f) * gh / h - 0.5f).coerceIn(0f, gh - 1f); val i0 = at.toInt().coerceIn(0, max(0, gh - 2)); val i1 = min(i0 + 1, gh - 1); val t = at - i0
                    cx[i * gw + j] = mx[i0 * gw + j] * (1 - t) + mx[i1 * gw + j] * t
                    cy[i * gw + j] = my[i0 * gw + j] * (1 - t) + my[i1 * gw + j] * t
                }
            }
        }
        Breath.take()
        // the picture: from the shot itself where the spread knows the way back into it
        val back = f.back; val source = f.source
        val image = Mat()
        if (back != null && source != null) {
            val sx = FloatArray(cx.size); val sy = FloatArray(cx.size)
            for (k in cx.indices) {
                val x = cx[k].toDouble(); val y = cy[k].toDouble(); val d = back[6] * x + back[7] * y + back[8]
                sx[k] = ((back[0] * x + back[1] * y + back[2]) / d).toFloat(); sy[k] = ((back[3] * x + back[4] * y + back[5]) / d).toFloat()
            }
            Imgproc.remap(source, image, map(b, sx, w, h), map(b, sy, w, h), Imgproc.INTER_CUBIC, Core.BORDER_REPLICATE, Scalar(0.0))
        } else Imgproc.remap(f.image, image, map(b, cx, w, h), map(b, cy, w, h), Imgproc.INTER_CUBIC, Core.BORDER_REPLICATE, Scalar(0.0))
        Steps.mark("lay")
        Breath.take()
        // the finger mask is coarse: laid at a quarter of the size from the reduced mask, and enlarged
        val kx = fingers.cols().toDouble() / f.w; val ky = fingers.rows().toDouble() / f.h
        val qw = max(1, w / 4); val qh = max(1, h / 4)
        val small = b.mat()
        Imgproc.remap(fingers, small, map(b, FloatArray(cx.size) { ((cx[it] + 0.5) * kx - 0.5).toFloat() }, qw, qh), map(b, FloatArray(cy.size) { ((cy[it] + 0.5) * ky - 0.5).toFloat() }, qw, qh), Imgproc.INTER_LINEAR, Core.BORDER_CONSTANT, Scalar(0.0))
        val hands = Mat(); Imgproc.resize(small, hands, Size(w.toDouble(), h.toDouble()), 0.0, 0.0, Imgproc.INTER_LINEAR)
        Steps.mark("lay-fingers")
        FlatPage(image, hands, page)
    }
}

/**
 * Every page made flat and upright by its own four edges — the curved upper and lower rim of the paper, the
 * fold and the outer edge — mapped onto a rectangle (a Coons patch). Needs no print on the page.
 */
object Flatten {
    private class Line(val slope: Double, val at0: Double, val strength: Double) { val poly get() = Poly.line(slope, at0) }

    /** The straight line x(y) over the rows [ys] along which [r] is strongest, within [win] of [centre] and leaning at most [lean] (as a tangent) against it. */
    private fun bestLine(r: Plane, ys: IntArray, centre: DoubleArray, win: Int, lean: Double): Line {
        val n = ys.size; val span = (ys[n - 1] - ys[0]).toDouble()
        val frac = DoubleArray(n) { (ys[it] - ys[0]) / max(1.0, span) }
        val offs = DoubleArray(win + 1) { -win + 2.0 * it }
        var best = -1.0; var b0 = 0.0; var b1 = 0.0
        for (d0 in offs) { Breath.take(); for (d1 in offs) {
            if (abs(d1 - d0) > lean * span) continue
            var s = 0f
            for (i in 0 until n) s += r.at(ys[i], Num.round(centre[i] + d0 + frac[i] * (d1 - d0)))
            val sc = (s / n).toDouble()
            if (sc > best) { best = sc; b0 = centre[0] + d0; b1 = centre[n - 1] + d1 }
        } }
        val b = (b1 - b0) / max(1.0, span)
        return Line(b, b0 - b * ys[0], best)
    }

    /** The strongest continuous line that runs down through [r] within [win] of [centre]: a gentle curve x(y), when it shows in enough rows. */
    private fun trace(r: Plane, rows: IntArray, centre: DoubleArray, win: Int): Poly? {
        val n = win / 2; val m = 2 * n + 1; val len = rows.size
        val s = Array(len) { i -> DoubleArray(m) { k -> r.at(rows[i], Num.round(centre[i] + (k - n) * 2)).toDouble() } }
        var acc = s[0].copyOf(); val back = Array(len) { ByteArray(m) }
        for (i in 1 until len) {
            val next = DoubleArray(m)
            for (k in 0 until m) {
                var v = if (k > 0) acc[k - 1] - 2.0 else -1e9 - 2.0; var j = -1
                if (acc[k] > v) { v = acc[k]; j = 0 }
                val c = if (k < m - 1) acc[k + 1] - 2.0 else -1e9 - 2.0
                if (c > v) { v = c; j = 1 }
                back[i][k] = j.toByte(); next[k] = v + s[i][k]
            }
            acc = next
        }
        var k = acc.indices.maxByOrNull { acc[it] } ?: return null
        val path = IntArray(len)
        for (i in len - 1 downTo 0) { path[i] = k; k = (k + back[i][k]).coerceIn(0, m - 1) }
        val seen = (0 until len).filter { s[it][path[it]] > 5 }
        if (seen.size < 20 || seen.size < 0.6 * len) return null
        return Num.robustFit(DoubleArray(seen.size) { rows[seen[it]].toDouble() }, DoubleArray(seen.size) { centre[seen[it]] + (path[seen[it]] - n) * 2 }, 2)
    }

    /** The gently bent line x(y) along which [r] is strongest over the rows, within [win] of [centre]: free to lean and to bow. */
    private fun bestCurve(r: Plane, rows: IntArray, centre: DoubleArray, win: Int): Poly {
        val n = rows.size; val w = r.full; val span = (rows[n - 1] - rows[0]).toDouble()
        val f = DoubleArray(n) { (rows[it] - rows[0]) / max(1.0, span) }
        val arch = DoubleArray(n) { 4 * f[it] * (1 - f[it]) }
        val offs = DoubleArray(2 * win / 3 + 1) { -win + 3.0 * it }
        val bows = generateSequence(-0.012 * w) { it + 5.0 }.takeWhile { it < 0.012 * w + 1 }.toList().toDoubleArray()
        val lean = 0.08 * span
        var best = -1.0; var bd0 = 0.0; var bd1 = 0.0; var bb = 0.0
        for (d0 in offs) { Breath.take(); for (d1 in offs) {
            if (abs(d1 - d0) > lean) continue
            for (bow in bows) {
                var s = 0f
                for (i in 0 until n) s += min(r.at(rows[i], Num.round(centre[i] + d0 + f[i] * (d1 - d0) + arch[i] * bow)), 40f)
                val sc = (s / n).toDouble()
                if (sc > best) { best = sc; bd0 = d0; bd1 = d1; bb = bow }
            }
        } }
        return Num.polyfit(DoubleArray(n) { rows[it].toDouble() }, DoubleArray(n) { centre[it] + bd0 + f[it] * (bd1 - bd0) + arch[it] * bb }, 2)
    }

    /** A page's upper or lower edge from the points found along it: a gentle curve, and a cubic only where it stays near that curve. */
    private fun rimFit(x: DoubleArray, y: DoubleArray, h: Int): Poly {
        val q = Num.robustFit(x, y, 2)
        val near = x.indices.filter { abs(y[it] - q.at(x[it])) < 0.012 * h }
        if (near.size < 12) return q
        val c = Num.robustFit(DoubleArray(near.size) { x[near[it]] }, DoubleArray(near.size) { y[near[it]] }, 3)
        return if (x.maxOf { abs(c.at(it) - q.at(it)) } < 0.015 * h) c else q
    }

    private class Edges(val top: Poly, val bottom: Poly, val outer: Poly)

    /** The mask's rim is bitten where it lies further inside its own outer envelope than this share of the spread's height. */
    private const val BITE = 0.01

    /** How far outside the step found for a page's edge a finger is looked for, and how far the edge without the fingers must run out beyond the other to be taken; a share of the spread's height. */
    private const val FINGER_OFF = 0.004
    /** How uneven the edge between the fingers may be, and how far it lies from the edge through all points at most; shares of the spread's height. */
    private const val FINGER_EVEN = 0.006
    private const val FINGER_FAR = 0.08
    /** Skin is redder than the page's paper by this (red less green, of 255), and no darker than that. */
    private const val SKIN_RED = 18
    private const val SKIN_DARK = 60

    /** How strongly the picture steps from left to right, over the columns [c0, c1). */
    private fun steps(f: Flat, c0: Int, c1: Int): Plane = bag { b ->
        // as [plane] makes it — the step between the third column to either side, then the mean over nine rows — but by OpenCV: it is millions of points
        val w = f.w; val h = f.h; val n = c1 - c0; val out = FloatArray(n * h)
        val a = max(c0, 3); val z = min(c1, w - 3)      // the three columns at either end of the picture have no step
        if (z > a) {
            val d = b.mat(); Core.absdiff(f.softMat.submat(Range.all(), Range(a + 3, z + 3)), f.softMat.submat(Range.all(), Range(a - 3, z - 3)), d)
            val m = b.mat(); Imgproc.boxFilter(d, m, CvType.CV_32F, Size(1.0, 9.0), org.opencv.core.Point(-1.0, -1.0), true, Core.BORDER_REFLECT_101)
            if (z - a == n) m.get(0, 0, out) else {
                val part = FloatArray((z - a) * h); m.get(0, 0, part)
                for (y in 0 until h) System.arraycopy(part, y * (z - a), out, y * n + (a - c0), z - a)
            }
        }
        Plane(c0, n, h, w, out)
    }

    /**
     * The edges of one page in the flattened spread: the upper and the lower one as curves y(x), the outer one as a
     * curve x(y) that runs nearly along the fold. Without a [fold] the page stands alone and [side] names the edge looked for.
     */
    private fun edges(f: Flat, side: Char, rect: IntArray, fold: Poly?, colour: Boolean): Edges {
        val w = f.w; val h = f.h; val g = f.soft
        // Skin by its colour against the page's own paper: redder, and dimmer, but not as dark as a table. (The spread's finger
        // mask goes by how coloured a point is, and under a warm lamp a finger on cream paper is not.)
        val bgr = ByteArray(15)
        fun tint(x: Int, y: Int): IntArray {
            f.image.get(y.coerceIn(0, h - 1), (x - 2).coerceIn(0, max(0, w - 5)), bgr)
            var g0 = 0; var r0 = 0; for (k in 0 until 5) { g0 += bgr[3 * k + 1].toInt() and 255; r0 += bgr[3 * k + 2].toInt() and 255 }
            return intArrayOf((r0 - g0) / 5, g0 / 5)
        }
        val paper: IntArray by lazy {
            val red = ArrayList<Double>(); val light = ArrayList<Double>()
            for (i in 3..12) for (j in 3..12) { val t = tint(rect[0] + (rect[2] - rect[0]) * j / 15, rect[1] + (rect[3] - rect[1]) * i / 15); red.add(t[0].toDouble()); light.add(t[1].toDouble()) }
            intArrayOf(Num.median(red.toDoubleArray()).toInt(), Num.percentile(light.toDoubleArray(), 75.0).toInt())
        }
        fun finger(x: Int, y: Double): Boolean { val t = tint(x, y.toInt()); return t[0] > paper[0] + SKIN_RED && t[1] > SKIN_DARK && t[1] < paper[1] }
        val y0 = rect[1]; val y1 = rect[3]; val inner = (if (side == 'L') rect[2] else rect[0]).toDouble()
        val ys = Num.range(y0 + ((y1 - y0) * .1).toInt(), y1 - ((y1 - y0) * .1).toInt(), 4)
        val out0 = if (side == 'L') f.shape.left else f.shape.right
        val along = DoubleArray(ys.size) { fold?.at(ys[it].toDouble()) ?: inner }
        val off = Num.median(DoubleArray(ys.size) { out0[ys[it]].toDouble() }) - Num.median(along)
        val rim = DoubleArray(ys.size) { along[it] + off }        // the mask's outer rim, laid along the fold
        val reach = (0.2 * w).toInt()
        val c0 = if (side == 'L') 0 else max(0, rim.min().toInt() - reach); val c1 = if (side == 'L') min(w, rim.max().toInt() + reach) else w
        Breath.take()
        Steps.mark("flatten-soft")
        val r = steps(f, c0, c1)
        Steps.mark("flatten-steps")
        Breath.take()
        val (top0, bot0) = f.rims
        fun gy(y: Int, x: Int): Int = g.at(y + 3, x) - g.at(y - 3, x)

        fun rims(o: Poly): Pair<Poly, Poly> {
            Breath.take()
            val ym = (y0 + y1) / 2.0; val xo = o.at(ym); val xf = fold?.at(ym) ?: inner
            val xa = (if (side == 'L') xo else xf).toInt(); val xb = (if (side == 'L') xf else xo).toInt()
            val rr = (h * 0.03).toInt()
            val xs = Num.range(xa + ((xb - xa) * .06).toInt(), xb - ((xb - xa) * .06).toInt(), 4).filter { it in 0 until w }
            val tops = DoubleArray(xs.size); val bots = DoubleArray(xs.size)
            val sh = f.shape
            // Where a finger holds the page the mask's rim lies well inside the paper's edge — the network leaves the finger out,
            // and often the paper between two fingers with it —, further than the step is looked for around it. The rim's outer
            // envelope, drawn across such bites, says how far out the edge may lie there.
            val topOut = Num.envelope(xs, top0, -1); val botOut = Num.envelope(xs, bot0, 1)
            for ((i, x) in xs.withIndex()) {    // the first clear step from outside, not the strongest: a coloured band on the page steps more than its edge
                var a = max(3, min(top0[x], if (top0[x] - topOut[i] > BITE * h) topOut[i].toInt() else top0[x]) - rr); var b = min(h - 4, top0[x] + rr)
                tops[i] = top0[x].toDouble()
                // paper that runs out of the spread has no edge in it: the spread's own rim is its edge there, never the print nearest to it
                if (sh.colCount[x] > 0 && sh.top[x] <= 2) tops[i] = 0.0 else
                if (b > a) {
                    var top = Int.MIN_VALUE; for (y in a until b) top = max(top, gy(y, x))
                    val limit = 0.5 * max(top, 4); var at = a
                    for (y in a until b) if (gy(y, x) > limit) { at = y; break }
                    tops[i] = at.toDouble()
                }
                a = max(3, bot0[x] - rr); b = min(h - 4, max(bot0[x], if (botOut[i] - bot0[x] > BITE * h) botOut[i].toInt() else bot0[x]) + rr)
                bots[i] = bot0[x].toDouble()
                if (sh.colCount[x] > 0 && sh.bottom[x] >= h - 3) bots[i] = (h - 1).toDouble() else
                if (b > a) {
                    var top = Int.MIN_VALUE; for (y in a until b) top = max(top, -gy(y, x))
                    val limit = 0.5 * max(top, 4); var at = b - 1
                    for (y in b - 1 downTo a) if (-gy(y, x) > limit) { at = y; break }
                    bots[i] = at.toDouble()
                }
            }
            val xd = DoubleArray(xs.size) { xs[it].toDouble() }
            // Under a finger that holds the page there is no edge of the paper: the step found there is the fingertip's, further
            // in. With fingers along most of an edge the curve ran through their tips, and what was printed below it — a page
            // number, the last line — was outside the page. So the edge is also laid through the points that no finger lies at,
            // and that curve is taken where it runs further out: a finger only ever pulls an edge inwards.
            fun fit(v: DoubleArray, out: Int): Poly {
                val all = rimFit(xd, v, h)
                val free = xs.indices.filter { !finger(xs[it], v[it] + out * FINGER_OFF * h) }
                if (free.size == xs.size || free.size < max(12, xs.size * 4 / 10)) return all
                // Among the points left some are still a fingertip's, or print above one, and all of those lie inside the edge:
                // the curve is laid through the outermost run of points, those inside it dropped round by round. A plain curve
                // of the second order — the points lie in a few runs with gaps between, which a finer one swings through.
                val px = DoubleArray(free.size) { xd[free[it]] }; val pv = DoubleArray(free.size) { v[free[it]] }
                val use = BooleanArray(px.size) { true }; val even = FINGER_EVEN * h
                var own = Num.polyfit(px, pv, 2, use)
                for (round in 0 until 8) {
                    var changed = false
                    for (k in px.indices) { val d = out * (pv[k] - own.at(px[k])); val keep = d > -even && d < (if (round == 0) 5 else 3) * even; if (keep != use[k]) { use[k] = keep; changed = true } }
                    if (use.count { it } < max(12, px.size * 4 / 10)) return all
                    if (!changed) break
                    own = Num.polyfit(px, pv, 2, use)
                }
                val kept = px.indices.filter { use[it] }
                if (px[kept.last()] - px[kept.first()] < 0.6 * (xd.last() - xd.first())) return all
                if (xd.any { abs(own.at(it) - all.at(it)) > FINGER_FAR * h }) return all
                return if (xd.maxOf { out * (own.at(it) - all.at(it)) } > FINGER_OFF * h) own else all
            }
            return fit(tops, -1) to fit(bots, 1)
        }

        var o: Poly = bestLine(r, ys, rim, (w * 0.02).toInt(), 0.02).poly
        var tb = rims(o)
        if (fold != null) {
            // The outer edge is followed down the page wherever it runs. A page seen at a slant, or bent, is narrower at one end; its real
            // edge, not a straight line along the fold, is what the flattening stretches onto the side of the rectangle.
            val sg = if (side == 'L') 1 else -1
            val xin = o.at((y0 + y1) / 2.0) + sg * 0.05 * w
            val rows = Num.range((tb.first.at(xin) + 0.008 * h).toInt().coerceAtLeast(0), (tb.second.at(xin) - 0.008 * h).toInt().coerceAtMost(h), 4)
            var own: Poly? = null
            if (rows.size >= 40 && colour) {
                // Beside a colour page lie the table, the cover and the edges of the pages under it, all running along the page's own edge.
                // The strongest of these lines gives the edge's shape; going inward from it, what is neither dark nor coloured is paper, and
                // a narrow strip of paper followed by another clear line is the stack under the page, not the page.
                val rws = Num.range(rows[0], rows[rows.size - 1], 12); val upper = rws.copyOf((rws.size * 0.85).toInt())
                val base = bestCurve(r, upper, DoubleArray(upper.size) { o.at(upper[it].toDouble()) + sg * 0.03 * w }, (0.045 * w).toInt())
                val ds = Num.range(-(0.03 * w).toInt(), (0.075 * w).toInt())
                val lab = bag { b ->
                    val m = b.mat(); Imgproc.cvtColor(f.image.submat(Range.all(), Range(c0, c1)), m, Imgproc.COLOR_BGR2Lab)
                    ByteArray(m.rows() * m.cols() * 3).also { m.get(0, 0, it) }
                }
                val lw = c1 - c0
                val p = DoubleArray(ds.size); val cl = DoubleArray(ds.size); val paper = BooleanArray(ds.size)
                val v = Array(3) { DoubleArray(upper.size) }
                for (j in ds.indices) {
                    var s = 0f
                    for (i in upper.indices) {
                        val x = Num.round(base.at(upper[i].toDouble()) + sg * ds[j]).coerceIn(0, w - 1)
                        s += r.at(upper[i], x)
                        val at = (upper[i] * lw + (x - c0).coerceIn(0, lw - 1)) * 3
                        for (c in 0..2) v[c][i] = (lab[at + c].toInt() and 255).toDouble()
                    }
                    p[j] = (s / upper.size).toDouble(); cl[j] = Num.median(v[0])
                    paper[j] = hypot(Num.median(v[1]) - 128, Num.median(v[2]) - 128) <= 32
                }
                val bright = 0.85 * Num.percentile(cl, 90.0)
                for (j in ds.indices) paper[j] = paper[j] && cl[j] >= bright
                val run = max(4, (0.004 * w).toInt())
                val at = (0 until ds.size - run).firstOrNull { i -> (i until i + run).all { paper[it] } }
                val shift = if (at == null) 0.005 * w else {
                    val a = at + (0.003 * w).toInt(); val b = min(ds.size - 2, at + (0.026 * w).toInt())
                    val peak = if (b <= a) null else {
                        val floor = max(8.0, 2.0 * Num.median(p.copyOfRange(a, b)))
                        (a until b).firstOrNull { d -> p[d] >= floor && p[d] >= p[d - 1] && p[d] >= p[d + 1] }
                    }
                    ds[peak ?: at] + 3.0
                }
                own = base.plus(sg * shift)
            } else if (rows.size >= 40) {
                own = trace(r, rows, DoubleArray(rows.size) { o.at(rows[it].toDouble()) + sg * 0.005 * w }, (0.015 * w).toInt())
            }
            if (own != null) { o = own; tb = rims(o) }
        }
        return Edges(tb.first, tb.second, o)
    }

    /** How far apart the steps off the print of the fold's three bands may lie and still be a lean; a share of a page's width. */
    private const val FOLD_LEAN = 0.02

    /** The fold as a line x(y): it rarely runs straight down the flattened spread. Looked for near the fold found before, as the straight
     *  line along which the picture is darkest against both sides, or steps most from one side to the other; then moved onto the darkest
     *  line of the gutter, past which neither page may reach. */
    fun foldLine(f: Flat, gx: Int, rect: IntArray): Poly {
        val k = 4
        val g = bag { b ->
            val m = b.mat(); Imgproc.resize(f.image, m, Size(), 1.0 / k, 1.0 / k, Imgproc.INTER_AREA)
            Imgproc.cvtColor(m, m, Imgproc.COLOR_BGR2GRAY); Imgproc.GaussianBlur(m, m, Size(0.0, 0.0), 1.2); Gray.of(m)
        }
        // only the columns the line is looked for in: so far to either side of the fold found before, and no further
        val win = (g.w * 0.035).toInt(); val near = gx / k
        val r = plane((near - win - 2).coerceIn(0, g.w - 1), (near + win + 4).coerceIn(1, g.w), g.h, g.w) { y, x ->
            if (x < 3 || x >= g.w - 3) 0f else max((g.at(y, x - 3) + g.at(y, x + 3)) / 2f - g.at(y, x), 0.6f * abs(g.at(y, x + 3) - g.at(y, x - 3)))
        }
        val span = (rect[3] - rect[1]).toDouble() / k
        val ys = Num.range((rect[1].toDouble() / k + span * .06).toInt(), (rect[1].toDouble() / k + span * .94).toInt())
        val line = bestLine(r, ys, DoubleArray(ys.size) { gx.toDouble() / k }, win, 0.03)
        var at0 = line.at0 * k
        // the darkest line of the gutter
        val reach = (0.012 * f.w).toInt()
        val lo = (min(line.slope * rect[1] + at0, line.slope * rect[3] + at0) - reach - 12).toInt().coerceIn(0, f.w - 1)
        val hi = (max(line.slope * rect[1] + at0, line.slope * rect[3] + at0) + reach + 12).toInt().coerceIn(lo + 1, f.w)
        val gg = bag { b -> val m = b.mat(); Imgproc.GaussianBlur(f.grayMat.submat(Range.all(), Range(lo, hi)), m, Size(0.0, 0.0), 3.0); Gray.of(m) }
        val ry = Num.range((rect[1] + (rect[3] - rect[1]) * .1).toInt(), (rect[1] + (rect[3] - rect[1]) * .9).toInt(), 8)
        if (ry.isEmpty()) return Poly.line(line.slope, at0)
        val prof = DoubleArray(2 * reach + 1) { j ->
            Num.median(DoubleArray(ry.size) { i -> gg.at(ry[i], (Num.round(line.slope * ry[i] + at0 + (j - reach)).coerceIn(0, f.w - 1) - lo).coerceIn(0, gg.w - 1)).toDouble() })
        }
        val darkest = prof.indices.minByOrNull { prof[it] }!!
        if (prof[reach] - prof[darkest] >= 6) at0 += darkest - reach
        // off the print, as the first pass's fold: the darkest line may be the shade of a page that bulges over the fold
        // — asked in three bands down the page, since the line leans: where the bands ask for different steps, the line is laid anew
        val parts = arrayOf(doubleArrayOf(0.12, 0.42), doubleArrayOf(0.35, 0.65), doubleArrayOf(0.58, 0.88))
        val by = DoubleArray(3) { rect[1] + (rect[3] - rect[1]) * (parts[it][0] + parts[it][1]) / 2 }
        val bx = DoubleArray(3) { val x = Num.round(line.slope * by[it] + at0); Spread.clear(f, x, parts[it][0], parts[it][1]).toDouble() }
        val moved = (0..2).any { abs(bx[it] - (line.slope * by[it] + at0)) >= 1 }
        if (!moved) return Poly.line(line.slope, at0)
        // Where the fold lies in its own shade, with paper to either side, a band steps left as easily as right. Bands that
        // step further apart than a lean explains have not found a leaning fold: laid through them, the line ran across the
        // print from one page into the other, and the page came out narrower and slanted (shots 65 and 72 of
        // `.scratch/stage2/in/anticka`). The line then keeps its lean and takes the step most bands ask for.
        val step = DoubleArray(3) { bx[it] - (line.slope * by[it] + at0) }
        if (step.max() - step.min() > FOLD_LEAN * (rect[2] - rect[0])) return Poly.line(line.slope, at0 + Num.median(step))
        val my = by.average(); val mx = bx.average()
        val slope = (0..2).sumOf { (by[it] - my) * (bx[it] - mx) } / (0..2).sumOf { (by[it] - my) * (by[it] - my) }
        return Poly.line(slope, mx - slope * my)
    }

    /** How the page [side] of a spread (its [rect] and the fold [gx] from the first pass) is laid flat; [fingers] is the spread's finger mask, reduced. */
    fun page(f: Flat, side: Char, rect: IntArray, gx: Int, colour: Boolean, fingers: Mat): PageLay {
        val top: Poly; val bot: Poly; val left: Poly; val right: Poly
        if (side == 'S') {      // a single page: both sides are outer edges
            val a = edges(f, 'L', rect, null, false); val b = edges(f, 'R', rect, null, false)
            top = a.top; bot = a.bottom; left = a.outer; right = b.outer
        } else {
            val fold = foldLine(f, gx, rect)
            Steps.mark("flatten-fold")
            val e = edges(f, side, rect, fold, colour)
            top = e.top; bot = e.bottom
            if (side == 'L') { left = e.outer; right = fold } else { left = fold; right = e.outer }
        }
        Breath.take()
        Steps.mark("flatten-edges")
        val ym = (rect[1] + rect[3]) / 2.0; val xa = left.at(ym); val xb = right.at(ym)
        val wp = (xb - xa).toInt().coerceAtLeast(8)
        val hp = Num.median(Num.linspace(xa, xb, 50).map { bot.at(it) - top.at(it) }.toDoubleArray()).toInt().coerceAtLeast(8)
        val e = 0.03
        val ow = (wp * (1 + 2 * e)).toInt(); val oh = (hp * (1 + 2 * e)).toInt()
        // The corners: where a side edge really meets the upper or the lower edge.
        fun corner(sidef: Poly, rimf: Poly, start: Double): DoubleArray {
            var x = start; var y = 0.0
            repeat(8) { y = rimf.at(x); x = sidef.at(y) }
            return doubleArrayOf(x, y)
        }
        val c00 = corner(left, top, xa); val c01 = corner(left, bot, xa); val c10 = corner(right, top, xb); val c11 = corner(right, bot, xb)
        // The map is smooth: it is worked out on a coarse grid and filled in between.
        val k = 8; val gw = (ow + k - 1) / k; val gh = (oh + k - 1) / k
        val tx = DoubleArray(gw); val ty = DoubleArray(gw); val bx = DoubleArray(gw); val by = DoubleArray(gw); val ss = DoubleArray(gw)
        for (j in 0 until gw) {
            val s = -e + (1 + 2 * e) * ((j + 0.5) * ow / gw - 0.5) / (ow - 1); ss[j] = s
            tx[j] = c00[0] + s * (c10[0] - c00[0]); ty[j] = top.at(tx[j])
            bx[j] = c01[0] + s * (c11[0] - c01[0]); by[j] = bot.at(bx[j])
        }
        val mx = FloatArray(gw * gh); val my = FloatArray(gw * gh)
        for (i in 0 until gh) {
            val t = -e + (1 + 2 * e) * ((i + 0.5) * oh / gh - 0.5) / (oh - 1)
            val ly = c00[1] + t * (c01[1] - c00[1]); val lx = left.at(ly)
            val ry = c10[1] + t * (c11[1] - c10[1]); val rx = right.at(ry)
            for (j in 0 until gw) {
                val s = ss[j]
                mx[i * gw + j] = ((1 - t) * tx[j] + t * bx[j] + (1 - s) * lx + s * rx - ((1 - s) * (1 - t) * c00[0] + s * (1 - t) * c10[0] + (1 - s) * t * c01[0] + s * t * c11[0])).toFloat()
                my[i * gw + j] = ((1 - t) * ty[j] + t * by[j] + (1 - s) * ly + s * ry - ((1 - s) * (1 - t) * c00[1] + s * (1 - t) * c10[1] + (1 - s) * t * c01[1] + s * t * c11[1])).toFloat()
            }
        }
        val px = (wp * e).toInt(); val py = (hp * e).toInt()
        return PageLay(f, fingers, gw, gh, mx, my, ow, oh, intArrayOf(px, py, px + wp, py + hp))
    }
}
