package shiroikuma.sosa.process

import kotlin.math.abs
import kotlin.math.floor

/**
 * A polynomial y(x), kept in a variable moved and scaled to the points it was fitted to, so that a fit
 * over pixel positions in the thousands stays well conditioned. [c] holds the highest power first.
 */
class Poly(private val c: DoubleArray, private val mid: Double = 0.0, private val scale: Double = 1.0) {
    fun at(x: Double): Double {
        val u = (x - mid) / scale
        var v = 0.0
        for (k in c) v = v * u + k
        return v
    }

    /** The same curve moved by [dy]. */
    fun plus(dy: Double): Poly = Poly(c.copyOf().also { it[it.size - 1] += dy }, mid, scale)

    companion object {
        /** The line y = [slope] x + [at0]. */
        fun line(slope: Double, at0: Double): Poly = Poly(doubleArrayOf(slope, at0))
    }
}

/**
 * Where the pipeline may be held up for a moment: it calls [take] between its steps and inside its long searches, and
 * whoever runs it — the app, while the camera is open — may let the call wait until the camera is done with a shot.
 */
object Breath {
    @Volatile var hook: (() -> Unit)? = null
    fun take() { hook?.invoke() }
}

/**
 * Where a shot's work spends its time. The pipeline names its steps with [mark]: the time since the mark before belongs to
 * that step. Whoever runs it switches the measure [on], may give the thread's own processor time ([cpu], in milliseconds) and
 * the core it runs on ([core]), calls [begin] before a shot and reads [take] after it. Every thread has its own record.
 */
object Steps {
    @Volatile var on = false
    @Volatile var cpu: (() -> Long)? = null
    @Volatile var core: (() -> Int)? = null

    private class Run { var at = System.nanoTime(); var cpuAt = 0L; val parts = LinkedHashMap<String, LongArray>() }
    private val run = ThreadLocal<Run>()

    fun begin() { if (on) run.set(Run().also { it.cpuAt = cpu?.invoke() ?: 0 }) else run.remove() }

    fun mark(step: String) {
        val r = run.get() ?: return
        val now = System.nanoTime(); val c = cpu?.invoke() ?: 0
        val p = r.parts.getOrPut(step) { LongArray(3) }
        p[0] += now - r.at; p[1] += c - r.cpuAt; p[2] = (core?.invoke() ?: -1).toLong()
        r.at = now; r.cpuAt = c
    }

    /** The steps of the shot just done, each as "name wall/processor@core" in milliseconds; empty when nothing was measured. */
    fun take(): String {
        val r = run.get() ?: return ""
        run.remove()
        return r.parts.entries.joinToString(" ") { "${it.key} ${it.value[0] / 1_000_000}/${it.value[1]}@${it.value[2]}" }
    }
}

/** Small numeric tools of the page pipeline; they follow NumPy's definitions, which the prototype was tuned with. */
object Num {
    /** Solves the least-squares problem A c = y for few unknowns, each row of [a] weighted by [w]. */
    fun lstsq(a: Array<DoubleArray>, y: DoubleArray, w: DoubleArray? = null): DoubleArray {
        val n = a[0].size
        val m = Array(n) { DoubleArray(n + 1) }
        for (r in a.indices) {
            val k = w?.get(r)?.let { it * it } ?: 1.0
            if (k == 0.0) continue
            for (i in 0 until n) {
                val ai = a[r][i] * k
                for (j in 0 until n) m[i][j] += ai * a[r][j]
                m[i][n] += ai * y[r]
            }
        }
        for (i in 0 until n) {      // Gaussian elimination with pivoting; a tiny ridge keeps a degenerate system solvable
            m[i][i] += 1e-12
            var p = i
            for (r in i + 1 until n) if (abs(m[r][i]) > abs(m[p][i])) p = r
            val t = m[i]; m[i] = m[p]; m[p] = t
            val d = m[i][i]
            if (abs(d) < 1e-300) continue
            for (r in 0 until n) {
                if (r == i) continue
                val f = m[r][i] / d
                if (f == 0.0) continue
                for (j in i..n) m[r][j] -= f * m[i][j]
            }
        }
        return DoubleArray(n) { if (abs(m[it][it]) < 1e-300) 0.0 else m[it][n] / m[it][it] }
    }

    /** The polynomial of degree [deg] nearest to the points; only those marked in [use], where given. */
    fun polyfit(x: DoubleArray, y: DoubleArray, deg: Int, use: BooleanArray? = null): Poly {
        val idx = x.indices.filter { use == null || use[it] }
        if (idx.isEmpty()) return Poly(DoubleArray(deg + 1))
        val lo = idx.minOf { x[it] }
        val hi = idx.maxOf { x[it] }
        val mid = (lo + hi) / 2
        val scale = ((hi - lo) / 2).takeIf { it > 0 } ?: 1.0
        val a = Array(idx.size) { r ->
            val u = (x[idx[r]] - mid) / scale
            DoubleArray(deg + 1).also { row -> var p = 1.0; for (k in deg downTo 0) { row[k] = p; p *= u } }
        }
        return Poly(lstsq(a, DoubleArray(idx.size) { y[idx[it]] }), mid, scale)
    }

    /** The outer envelope of a rim over the columns [xs]: the tightest curve without a dent that lies outside it everywhere; [out] is 1 for a lower rim, -1 for an upper one. */
    fun envelope(xs: List<Int>, rim: IntArray, out: Int): DoubleArray {
        val n = xs.size; val hull = IntArray(n); var m = 0
        fun v(i: Int) = out * rim[xs[i]].toDouble()
        for (i in 0 until n) {
            while (m >= 2) {
                val a = hull[m - 2]; val b = hull[m - 1]
                if ((xs[b] - xs[a]).toDouble() * (v(i) - v(a)) - (v(b) - v(a)) * (xs[i] - xs[a]) >= 0) m-- else break
            }
            hull[m++] = i
        }
        val e = DoubleArray(n); var k = 0
        for (i in 0 until n) {
            while (k + 1 < m - 1 && hull[k + 1] <= i) k++
            val a = hull[k]; val b = hull[if (k + 1 < m) k + 1 else m - 1]
            e[i] = out * (if (b == a) v(a) else v(a) + (v(b) - v(a)) * (xs[i] - xs[a]) / (xs[b] - xs[a]))
        }
        return e
    }

    /** A fit that drops the points lying far off it, round by round. */
    fun robustFit(x: DoubleArray, y: DoubleArray, deg: Int, rounds: Int = 4): Poly {
        val w = BooleanArray(x.size) { true }
        repeat(rounds) {
            val c = polyfit(x, y, deg, w)
            val r = DoubleArray(x.size) { y[it] - c.at(x[it]) }
            val kept = r.filterIndexed { i, _ -> w[i] }.toDoubleArray()
            val med = median(kept)
            val mad = median(DoubleArray(kept.size) { abs(kept[it] - med) }) + 1e-6
            for (i in x.indices) w[i] = abs(r[i]) < 3.5 * 1.4826 * mad + 2
            if (w.count { it } < deg + 3) { w.fill(true); return polyfit(x, y, deg, w) }
        }
        return polyfit(x, y, deg, w)
    }

    fun median(v: DoubleArray): Double = percentile(v, 50.0)

    /** The [p]th percentile, between the two nearest values where it falls between them. */
    fun percentile(v: DoubleArray, p: Double): Double {
        if (v.isEmpty()) return 0.0
        val s = v.sortedArray()
        val at = (s.size - 1) * p / 100
        val i = floor(at).toInt()
        return if (i + 1 < s.size) s[i] + (s[i + 1] - s[i]) * (at - i) else s[i]
    }

    /** The [p]th percentile of values counted in [hist], a count for each value 0, 1, 2 … */
    fun percentile(hist: IntArray, p: Double): Double {
        val n = hist.sumOf { it.toLong() }
        if (n == 0L) return 0.0
        val at = (n - 1) * p / 100
        val i = floor(at).toLong()
        var seen = 0L
        var a = -1
        for (v in hist.indices) {
            seen += hist[v]
            if (a < 0 && seen > i) a = v
            if (seen > i + 1 || (seen > i && i + 1 >= n)) return a + (v - a) * (at - i)
        }
        return a.toDouble()
    }

    /** Rounds as NumPy does: a half goes to the even neighbour. */
    fun round(v: Double): Int = Math.rint(v).toInt()

    /** [n] values evenly from [a] to [b], both included. */
    fun linspace(a: Double, b: Double, n: Int): DoubleArray = DoubleArray(n) { if (n == 1) a else a + (b - a) * it / (n - 1) }

    /** a, a + step, … below [b]. */
    fun range(a: Int, b: Int, step: Int = 1): IntArray = if (b <= a) IntArray(0) else IntArray((b - a + step - 1) / step) { a + it * step }
}
