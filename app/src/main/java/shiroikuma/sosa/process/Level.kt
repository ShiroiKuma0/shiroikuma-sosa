package shiroikuma.sosa.process

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/** The fine levelling of a flattened page by its print: the text lines are made to run level. */
object Level {
    /** One measured area: its middle (0…1 across and down the page), the slope of the lines there (as a tangent), how sure. */
    private class Area(val x: Double, val y: Double, val slope: Double, val weight: Double)

    /** The most points of print one area's slope is read from. */
    private const val POINTS = 2500

    /** The slope of the text lines in overlapping areas of a grey page. */
    private fun slopes(gray: Mat): List<Area> {
        val sm = Mat()
        Imgproc.resize(gray, sm, Size(), 1000.0 / gray.rows(), 1000.0 / gray.rows(), Imgproc.INTER_AREA)
        Imgproc.adaptiveThreshold(sm, sm, 255.0, Imgproc.ADAPTIVE_THRESH_MEAN_C, Imgproc.THRESH_BINARY_INV, 31, 15.0)
        val w = sm.cols(); val h = sm.rows(); val bin = ByteArray(w * h).also { sm.get(0, 0, it) }
        sm.release()
        val m = (w * .03).toInt()
        val ww = w * .3; val wh = h * .15
        val top = (2 * wh).toInt(); val a = (wh * .6).toInt(); val z = min((wh * 1.4).toInt(), top + 1)
        val out = ArrayList<Area>()
        val xs = DoubleArray(w * h / 8 + 1); val ys = DoubleArray(w * h / 8 + 1)
        val hist = IntArray(top + 1); val v = DoubleArray(21)
        for (cy in Num.linspace(.08, .92, 13)) for (cx in Num.linspace(.15, .85, 7)) {
            Breath.take()
            var n = 0
            val ya = (cy * h - wh / 2).toInt().coerceAtLeast(m); val yb = (cy * h + wh / 2).toInt().coerceAtMost(h - 1 - m)
            val xa = (cx * w - ww / 2).toInt().coerceAtLeast(m); val xb = (cx * w + ww / 2).toInt().coerceAtMost(w - 1 - m)
            // the rows and columns of the area, settled once: the loop over its points only asks for print
            var y0 = ya; while (y0 <= yb && abs(y0 - cy * h) >= wh / 2) y0++
            var y1 = yb; while (y1 >= y0 && abs(y1 - cy * h) >= wh / 2) y1--
            var x0 = xa; while (x0 <= xb && abs(x0 - cx * w) >= ww / 2) x0++
            var x1 = xb; while (x1 >= x0 && abs(x1 - cx * w) >= ww / 2) x1--
            for (y in y0..y1) {
                val row = y * w; val dy = y - cy * h + wh
                for (x in x0..x1) if (bin[row + x].toInt() != 0 && n < xs.size) { xs[n] = x - cx * w; ys[n] = dy; n++ }
            }
            if (n < 300 || z - a < 2) continue
            // Enough points say where the lines run: of a full area of print every few are taken, spread evenly over it.
            if (n > POINTS) { val k = n.toDouble() / POINTS; for (p in 0 until POINTS) { val q = (p * k).toInt(); xs[p] = xs[q]; ys[p] = ys[q] }; n = POINTS }
            // how clearly the lines show along the slope of number [i] (of 61, from -0.3 to 0.3)
            fun clear(i: Int): Double {
                val t = -0.3 + i * 0.01
                hist.fill(0)
                for (p in 0 until n) hist[Num.round(ys[p] - t * xs[p]).coerceIn(0, top)]++
                var sum = 0.0; var sq = 0.0
                for (j in a until z) { sum += hist[j]; sq += hist[j].toDouble() * hist[j] }
                val mean = sum / (z - a); return sq / (z - a) - mean * mean
            }
            // Every third slope first, then the two to either side of the best: 25 slopes tried, not 61. Over the test books this
            // finds the slope the full search finds in 99 of 100 areas; the rest have two answers nearly as good, or are barely
            // sure — and the fit over the page does not go by single areas. How sure an area is, is said against the 21 first.
            for (k in 0..20) v[k] = clear(3 * k)
            var i = 0; for (k in 1..20) if (v[k] > v[i]) i = k
            var best = v[i]; i *= 3
            for (j in max(0, i - 2)..min(60, i + 2)) if (j % 3 != 0) { val c = clear(j); if (c > best || (c == best && j < i)) { best = c; i = j } }
            val conf = best / (Num.median(v) + 1e-6)
            if (conf < 1.5 || i == 0 || i == 60) continue
            out.add(Area(cx, cy, -0.3 + i * 0.01, min(conf, 4.0)))
        }
        return out
    }

    private fun terms(x: Double, y: Double, full: Boolean): DoubleArray = if (full) doubleArrayOf(1.0, x, y, x * y, x * x, y * y) else doubleArrayOf(1.0, x, y)

    /** A smooth slope over the page from the measured areas. */
    private class Field(val full: Boolean, val c: DoubleArray, val areas: List<Area>, val w: DoubleArray, val local: Boolean) {
        private val rest = DoubleArray(areas.size) { i -> areas[i].slope - dot(terms(areas[i].x, areas[i].y, full), c) }

        /** The slope at a point: the smooth fit, and where the page holds many measured areas, their local mean around the point on top of it. */
        /** For every column of [xs], how much each measured area counts there by its distance across the page alone. */
        fun across(xs: DoubleArray): Array<DoubleArray> = Array(xs.size) { j -> DoubleArray(areas.size) { i -> w[i] * exp(-((xs[j] - areas[i].x).let { it * it } / (2 * .12 * .12))) } }

        /** The slopes of a row — at every [xs] and the height [y] — into [out]: [at] for each, with [across] made once for all rows. */
        fun row(xs: DoubleArray, y: Double, across: Array<DoubleArray>, out: DoubleArray) {
            val near = full && areas.size >= 30 && local
            val down = if (near) DoubleArray(areas.size) { i -> exp(-((y - areas[i].y).let { it * it } / (2 * .07 * .07))) } else null
            for (j in xs.indices) {
                val x = xs[j]
                var t = if (full) c[0] + c[1] * x + c[2] * y + c[3] * x * y + c[4] * x * x + c[5] * y * y else c[0] + c[1] * x + c[2] * y
                if (down != null) {
                    val a = across[j]; var num = 0.0; var den = 1e-3
                    for (i in a.indices) { val k = a[i] * down[i]; num += k * rest[i]; den += k }
                    t += num / den
                }
                out[j] = t
            }
        }

        fun at(x: Double, y: Double): Double {
            var t = dot(terms(x, y, full), c)
            if (full && areas.size >= 30 && local) {
                var num = 0.0; var den = 1e-3
                for (i in areas.indices) {
                    val k = w[i] * exp(-((x - areas[i].x).let { it * it } / (2 * .12 * .12) + (y - areas[i].y).let { it * it } / (2 * .07 * .07)))
                    num += k * rest[i]; den += k
                }
                t += num / den
            }
            return t
        }
    }

    private fun dot(a: DoubleArray, b: DoubleArray): Double { var s = 0.0; for (i in a.indices) s += a[i] * b[i]; return s }

    private fun fit(s: List<Area>, local: Boolean): Field? {
        if (s.isEmpty()) return null
        if (s.size < 4) return Field(false, doubleArrayOf(Num.median(DoubleArray(s.size) { s[it].slope }), 0.0, 0.0), emptyList(), DoubleArray(0), false)
        val full = s.size >= 14
        val a = Array(s.size) { terms(s[it].x, s[it].y, full) }; val y = DoubleArray(s.size) { s[it].slope }
        var w = DoubleArray(s.size) { s[it].weight }; var c = DoubleArray(0)
        repeat(5) {
            c = Num.lstsq(a, y, w)
            w = DoubleArray(s.size) { i -> s[i].weight / (1 + (abs(dot(a[i], c) - y[i]) / 0.02).let { it * it }) }
        }
        return Field(full, c, s, w, local)
    }

    /** A round of the levelling counts only where it asks for less than this share of what the round before asked for. */
    private const val STILL = 0.8f

    /**
     * Shifts the columns of the page's picture up and down so that its text lines run level. The shifts are found in up to three
     * rounds, each on the result of the one before — on a small grey copy; the picture itself is laid only then ([PageLay.lay]),
     * once, by the flattening and all the rounds together, which is quicker and keeps it sharper. The finger mask goes with it. A round that does not come nearer ends it. [local] is off in a book of colour pages, whose lines are few.
     */
    fun follow(p: PageLay, local: Boolean): FlatPage {
        val (x0, y0, x1, y1) = p.page
        val w = p.w; val h = p.h
        return bag { b ->
            // The lines are read off a small grey copy, the page about a thousand rows high; how far every point has to move is kept
            // on a coarse grid. Only at the end is the picture itself laid anew — once, not once a round.
            val s = 1000.0 / (y1 - y0)
            val grey = b.own(p.grey(s <= 0.5))
            val g0 = b.mat(); Imgproc.resize(grey, g0, Size(), s * w / grey.cols(), s * h / grey.rows(), Imgproc.INTER_AREA)
            val sw = g0.cols(); val sh = g0.rows()
            val area = Rect((x0 * s).toInt().coerceIn(0, sw - 2), (y0 * s).toInt().coerceIn(0, sh - 2), 1, 1).let { r ->
                Rect(r.x, r.y, ((x1 - x0) * s).toInt().coerceIn(1, sw - r.x), ((y1 - y0) * s).toInt().coerceIn(1, sh - r.y))
            }
            val gw = (w + 15) / 16 + 1; val gh = (h + 15) / 16 + 1
            // how far up or down the picture's own point lies that belongs at a grid point, after the rounds so far
            var move = FloatArray(gw * gh); var rounds = 0; var before = Float.MAX_VALUE
            fun ramp(n: Int, m: Int, alongX: Boolean): Mat {
                val v = FloatArray(n) { it.toFloat() }
                val one = b.own(if (alongX) Mat(1, n, CvType.CV_32F) else Mat(n, 1, CvType.CV_32F)); one.put(0, 0, v)
                val out = b.mat(); if (alongX) Core.repeat(one, m, 1, out) else Core.repeat(one, 1, m, out)
                return out
            }
            val sx = ramp(sw, sh, true); val sy = ramp(sh, sw, false)
            Steps.mark("level-small")
            for (round in 0 until 3) {
                Breath.take()
                val now = if (round == 0) b.own(g0.submat(area)) else {
                    val g = b.own(Mat(gh, gw, CvType.CV_32F)); g.put(0, 0, FloatArray(move.size) { (move[it] * s).toFloat() })
                    val d = b.mat(); Imgproc.resize(g, d, Size(sw.toDouble(), sh.toDouble()), 0.0, 0.0, Imgproc.INTER_LINEAR)
                    Core.add(d, sy, d)
                    val laid = b.mat(); Imgproc.remap(g0, laid, sx, d, Imgproc.INTER_LINEAR, Core.BORDER_REPLICATE, Scalar(0.0))
                    b.own(laid.submat(area))
                }
                Steps.mark("level-small")
                val found = slopes(now)
                Steps.mark("level-slopes")
                val f = fit(found, local) ?: break
                // the shift of a column is the sum of the slopes from the page's middle to it
                val mid = (x0 + x1) / 2f / 16f; val mj = mid.toInt().coerceIn(0, gw - 2); val mf = mid - mj
                val shift = FloatArray(gw * gh)
                val xs = DoubleArray(gw) { j -> ((j * 16f - x0) / (x1 - x0)).toDouble().coerceIn(-.05, 1.05) }
                val across = f.across(xs); val slope = DoubleArray(gw)
                for (i in 0 until gh) {
                    val y = ((i * 16f - y0) / (y1 - y0)).toDouble().coerceIn(-.05, 1.05)
                    f.row(xs, y, across, slope)
                    var before = 0f; var sum = 0f
                    for (j in 0 until gw) {
                        val v = slope[j].coerceIn(-0.25, 0.25).toFloat()
                        if (j > 0) sum += 8f * (before + v)
                        shift[i * gw + j] = sum; before = v
                    }
                    val at = shift[i * gw + mj] * (1 - mf) + shift[i * gw + mj + 1] * mf
                    for (j in 0 until gw) shift[i * gw + j] -= at
                }
                // A round that asks for as much as the one before, or more, has nothing to go by — a picture, a cover with a few
                // words: the lines found there are none, and following them would only bend the page. The levelling ends with it.
                var most = 0f
                for (i in max(0, y0 / 16) .. min(gh - 1, y1 / 16)) for (j in max(0, x0 / 16) .. min(gw - 1, x1 / 16)) most = max(most, abs(shift[i * gw + j]))
                if (round > 0 && most > STILL * before) break
                before = most
                // this round is laid over the ones before: a point is first moved by this round, then by what they said there
                val next = FloatArray(gw * gh)
                for (i in 0 until gh) for (j in 0 until gw) {
                    val k = i * gw + j
                    val yy = (i + shift[k] / 16f).coerceIn(0f, gh - 1f); val a = yy.toInt().coerceAtMost(gh - 2); val t = yy - a
                    next[k] = shift[k] + move[a * gw + j] * (1 - t) + move[(a + 1) * gw + j] * t
                }
                move = next; rounds++
                Steps.mark("level-field")
            }
            Steps.mark("level-field")
            Breath.take()
            p.lay(if (rounds == 0) null else move, gw, gh)
        }
    }
}
