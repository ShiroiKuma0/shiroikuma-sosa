package shiroikuma.sosa.ocr

import shiroikuma.sosa.process.Steps
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** In what a line is written — which says which recogniser reads it. */
enum class Script { JAPANESE, LATIN, CYRILLIC }

/**
 * A line of a page as it was read: its four corners in the page's picture (upper left, upper right, lower right,
 * lower left, x and y each), its text, how sure the recogniser was (0 to 1), whether it runs downwards, its script.
 */
class Line(val quad: FloatArray, val text: String, val sure: Double, val upright: Boolean, val script: Script)

/** A page as it was read: its lines in reading order, and whether it is a Japanese page. */
class PageText(val lines: List<Line>, val japanese: Boolean)

/**
 * The reading of a page's text (plan 4.6.3). One network finds the lines (PP-OCRv6 small, detector); a page whose
 * text is mostly kana and kanji is read by NDLOCR-Lite's three recognisers, each for lines up to a length; any other
 * line is read by the Latin recogniser (PP-OCRv6 small) and by the East Slavic one (PP-OCRv5), and is Russian where
 * the latter reads Cyrillic letters. Kotlin on OpenCV and ONNX Runtime only — nothing of Android here: the harness
 * runs it as it is. [model] gives a network's bytes by its name, [list] a character list's text.
 *
 * One reader serves all threads; ONNX Runtime runs a network for several of them at a time.
 */
class Reader(private val model: (String) -> ByteArray, private val list: (String) -> String, private val threads: Int = 1, private val tune: (OrtSession.SessionOptions) -> Unit = {}, private val latinNet: String = "latin.onnx") {
    private val env = OrtEnvironment.getEnvironment()
    private val nets = HashMap<String, OrtSession>()
    private fun net(name: String): OrtSession = synchronized(nets) {
        nets.getOrPut(name) {
            val o = OrtSession.SessionOptions(); o.setIntraOpNumThreads(threads); o.setInterOpNumThreads(1); tune(o)
            env.createSession(model(name), o)
        }
    }
    /** A recogniser's characters: index 0 is "nothing", the last a space. */
    private val latin by lazy { listOf("") + list("latin.txt").split('\n').dropLastWhile { it.isEmpty() } + " " }
    private val eslav by lazy { listOf("") + list("eslav.txt").split('\n').dropLastWhile { it.isEmpty() }.map { it.trimEnd('\r') } + " " }
    private val kana by lazy { val t = list("japanese.txt"); val out = ArrayList<String>(); var i = 0; while (i < t.length) { val c = t.codePointAt(i); out += String(Character.toChars(c)); i += Character.charCount(c) }; out }

    /** Frees the networks. */
    fun close() { synchronized(nets) { nets.values.forEach { it.close() }; nets.clear() } }

    // ---- the lines of a page

    /** A line found: its corners in order, its start and end (the middles of its short sides), its length and breadth. */
    private class Found(val q: FloatArray) {
        val w = max(dist(q, 0, 1), dist(q, 3, 2)); val h = max(dist(q, 0, 3), dist(q, 1, 2))
        val upright = h > w
        val long = max(w, h); val short = min(w, h)
        val ax: Float; val ay: Float; val bx: Float; val by: Float
        init {
            if (upright) { ax = (q[0] + q[2]) / 2; ay = (q[1] + q[3]) / 2; bx = (q[6] + q[4]) / 2; by = (q[7] + q[5]) / 2 }
            else { ax = (q[0] + q[6]) / 2; ay = (q[1] + q[7]) / 2; bx = (q[2] + q[4]) / 2; by = (q[3] + q[5]) / 2 }
        }
        val mx get() = (ax + bx) / 2; val my get() = (ay + by) / 2
        val x0 get() = min(min(q[0], q[2]), min(q[4], q[6])); val x1 get() = max(max(q[0], q[2]), max(q[4], q[6]))
        val y0 get() = min(min(q[1], q[3]), min(q[5], q[7])); val y1 get() = max(max(q[1], q[3]), max(q[5], q[7]))
        var text = ""; var sure = 0.0; var script = Script.LATIN
        var across = 0.0; var from = 0.0; var to = 0.0
    }

    /** The lines of [bgr], found on the picture reduced so that its longer side is [side] at most. */
    private fun find(bgr: Mat, side: Int): List<Found> {
        val w = bgr.cols(); val h = bgr.rows(); val k = min(1.0, side.toDouble() / max(w, h))
        val rw = max(32, (w * k / 32).roundToInt() * 32); val rh = max(32, (h * k / 32).roundToInt() * 32)
        val small = Mat(); Imgproc.resize(bgr, small, Size(rw.toDouble(), rh.toDouble()), 0.0, 0.0, if (k < 1) Imgproc.INTER_AREA else Imgproc.INTER_LINEAR)
        val px = ByteArray(rw * rh * 3); small.get(0, 0, px); small.release()
        val n = rw * rh; val x = FloatArray(3 * n)
        for (i in 0 until n) for (c in 0 until 3) x[c * n + i] = ((px[3 * i + c].toInt() and 255) / 255f - MEAN[c]) / STD[c]
        val prob = FloatArray(n)
        val s = net("lines.onnx")
        OnnxTensor.createTensor(env, FloatBuffer.wrap(x), longArrayOf(1, 3, rh.toLong(), rw.toLong())).use { t ->
            s.run(mapOf(s.inputNames.first() to t)).use { r -> (r[0] as OnnxTensor).floatBuffer.get(prob) }
        }
        val p = Mat(rh, rw, CvType.CV_32F); p.put(0, 0, prob)
        val bin = Mat(); Imgproc.threshold(p, bin, THRESH, 255.0, Imgproc.THRESH_BINARY); bin.convertTo(bin, CvType.CV_8U)
        val contours = ArrayList<MatOfPoint>(); val hier = Mat(); Imgproc.findContours(bin, contours, hier, Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE); hier.release(); bin.release()
        val out = ArrayList<Found>()
        for (c in contours) {
            if (c.rows() >= 4) {
                val c2 = MatOfPoint2f(*c.toArray()); val rect = Imgproc.minAreaRect(c2); c2.release()
                val bw = rect.size.width; val bh = rect.size.height
                if (min(bw, bh) >= 3) {
                    val box = Imgproc.boundingRect(c)
                    val mask = Mat.zeros(box.height, box.width, CvType.CV_8U)
                    val moved = MatOfPoint(*c.toArray().map { Point(it.x - box.x, it.y - box.y) }.toTypedArray()); Imgproc.fillPoly(mask, listOf(moved), Scalar(1.0)); moved.release()
                    val part = p.submat(box); val mean = Core.mean(part, mask).`val`[0]; part.release(); mask.release()
                    if (mean >= BOX) {
                        val d = bw * bh * UNCLIP / (2 * (bw + bh))
                        val pts = Mat(); Imgproc.boxPoints(org.opencv.core.RotatedRect(rect.center, Size(bw + 2 * d, bh + 2 * d), rect.angle), pts)
                        val v = FloatArray(8); pts.get(0, 0, v); pts.release()
                        for (i in 0 until 4) { v[2 * i] = (v[2 * i] * w / rw).coerceIn(0f, w - 1f); v[2 * i + 1] = (v[2 * i + 1] * h / rh).coerceIn(0f, h - 1f) }
                        out += Found(ordered(v))
                    }
                }
            }
            c.release()
        }
        p.release()
        return out
    }

    /** The line of [f] cut out of [bgr], lying as it lies in the picture; [k] times as broad and longer by [more] points at either end. */
    private fun cut(bgr: Mat, f: Found, k: Double = 1.0, more: Double = 0.0): Mat {
        var q = f.q
        if (k != 1.0 || more != 0.0) {
            val len = hypot((f.bx - f.ax).toDouble(), (f.by - f.ay).toDouble()).coerceAtLeast(1e-6)
            val tx = (f.bx - f.ax) / len; val ty = (f.by - f.ay) / len; val ux = -ty; val uy = tx; val s = f.short * k / 2
            val ax = f.ax - tx * more; val ay = f.ay - ty * more; val bx = f.bx + tx * more; val by = f.by + ty * more
            q = ordered(floatArrayOf((ax - ux * s).toFloat(), (ay - uy * s).toFloat(), (ax + ux * s).toFloat(), (ay + uy * s).toFloat(), (bx + ux * s).toFloat(), (by + uy * s).toFloat(), (bx - ux * s).toFloat(), (by - uy * s).toFloat()))
        }
        val ow = max(1, max(dist(q, 0, 1), dist(q, 3, 2)).roundToInt()); val oh = max(1, max(dist(q, 0, 3), dist(q, 1, 2)).roundToInt())
        val src = MatOfPoint2f(Point(q[0].toDouble(), q[1].toDouble()), Point(q[2].toDouble(), q[3].toDouble()), Point(q[4].toDouble(), q[5].toDouble()), Point(q[6].toDouble(), q[7].toDouble()))
        val dst = MatOfPoint2f(Point(0.0, 0.0), Point(ow.toDouble(), 0.0), Point(ow.toDouble(), oh.toDouble()), Point(0.0, oh.toDouble()))
        val m = Imgproc.getPerspectiveTransform(src, dst); src.release(); dst.release()
        val out = Mat(); Imgproc.warpPerspective(bgr, out, m, Size(ow.toDouble(), oh.toDouble()), Imgproc.INTER_CUBIC, Core.BORDER_REPLICATE); m.release()
        return out
    }

    // ---- the recognisers

    /** A lying line read by a recogniser of PP-OCR's kind ([name], with its [chars]): its text and how sure it is. */
    private fun ctc(line: Mat, name: String, chars: List<String>): Pair<String, Double> {
        val nw = max(1, min(WIDEST, ceil(NARROW * HIGH * line.cols() / line.rows()).toInt())); val bw = max(HIGH, nw)
        val small = Mat(); Imgproc.resize(line, small, Size(nw.toDouble(), HIGH.toDouble()), 0.0, 0.0, if (line.rows() > HIGH) Imgproc.INTER_AREA else Imgproc.INTER_LINEAR)
        val px = ByteArray(nw * HIGH * 3); small.get(0, 0, px); small.release()
        val x = FloatArray(3 * HIGH * bw)
        for (y in 0 until HIGH) for (xx in 0 until nw) { val i = (y * nw + xx) * 3; for (c in 0 until 3) x[c * HIGH * bw + y * bw + xx] = (px[i + c].toInt() and 255) / 127.5f - 1f }
        val s = net(name)
        val text = StringBuilder(); var sum = 0.0; var kept = 0
        OnnxTensor.createTensor(env, FloatBuffer.wrap(x), longArrayOf(1, 3, HIGH.toLong(), bw.toLong())).use { t ->
            s.run(mapOf(s.inputNames.first() to t)).use { r ->
                val o = r[0] as OnnxTensor; val shape = o.info.shape; val steps = shape[1].toInt(); val classes = shape[2].toInt()
                val v = FloatArray(steps * classes); o.floatBuffer.get(v)
                var prev = -1
                for (st in 0 until steps) {
                    var best = 0; var top = v[st * classes]
                    for (c in 1 until classes) { val p = v[st * classes + c]; if (p > top) { top = p; best = c } }
                    if (best != prev && best != 0) { text.append(if (best < chars.size) chars[best] else "?"); sum += top; kept++ }
                    prev = best
                }
            }
        }
        return text.toString() to (if (kept > 0) sum / kept else 0.0)
    }

    /** A line read by one of NDLOCR-Lite's recognisers ([name]): its text and how sure it is. A line higher than wide is laid down first. */
    private fun parseq(line: Mat, name: String): Pair<String, Double> {
        val s = net(name)
        val shape = s.inputInfo.values.first().info.let { (it as ai.onnxruntime.TensorInfo).shape }; val ih = shape[2].toInt(); val iw = shape[3].toInt()
        val lying = if (line.rows() > line.cols() * 0.8) Mat().also { Core.rotate(line, it, Core.ROTATE_90_COUNTERCLOCKWISE) } else line
        val small = Mat(); Imgproc.resize(lying, small, Size(iw.toDouble(), ih.toDouble()), 0.0, 0.0, Imgproc.INTER_LINEAR); if (lying !== line) lying.release()
        val px = ByteArray(iw * ih * 3); small.get(0, 0, px); small.release()
        val n = iw * ih; val x = FloatArray(3 * n)
        for (i in 0 until n) for (c in 0 until 3) x[c * n + i] = (px[3 * i + 2 - c].toInt() and 255) / 127.5f - 1f          // red first
        val text = StringBuilder(); var sum = 0.0; var kept = 0
        OnnxTensor.createTensor(env, FloatBuffer.wrap(x), longArrayOf(1, 3, ih.toLong(), iw.toLong())).use { t ->
            s.run(mapOf(s.inputNames.first() to t)).use { r ->
                val o = r[0] as OnnxTensor; val sh = o.info.shape; val steps = sh[1].toInt(); val classes = sh[2].toInt()
                val v = FloatArray(steps * classes); o.floatBuffer.get(v)
                for (st in 0 until steps) {
                    var best = 0; var top = v[st * classes]
                    for (c in 1 until classes) { val p = v[st * classes + c]; if (p > top) { top = p; best = c } }
                    if (best == 0) break
                    text.append(kana.getOrElse(best - 1) { "?" }); sum += top; kept++
                }
            }
        }
        return text.toString().replace(" 、", "、").replace("、 ", "、").replace(" 。", "。").replace("。 ", "。") to (if (kept > 0) sum / kept else 0.0)
    }

    /** A Japanese line of about [count] characters: the recogniser for so many reads it; one that came to its limit hands the line on. */
    private fun japanese(line: Mat, count: Double): Pair<String, Double> {
        if (count <= 24) { val t = parseq(line, "japanese30.onnx"); if (t.first.codePointCount(0, t.first.length) < 25) return t }
        if (count <= 46) { val t = parseq(line, "japanese50.onnx"); if (t.first.codePointCount(0, t.first.length) < 45) return t }
        return parseq(line, "japanese100.onnx")
    }

    // ---- a page

    /**
     * Reads the page [bgr] — its whole picture, black and white or in colour. [as] says the script where it was set
     * by hand; null lets the page say it itself. [breath] is called between the lines, so that the work can give way.
     */
    fun read(bgr: Mat, `as`: Script? = null, breath: () -> Unit = {}): PageText {
        val three = if (bgr.channels() == 3) bgr else Mat().also { Imgproc.cvtColor(bgr, it, Imgproc.COLOR_GRAY2BGR) }
        try {
            val found = find(three, SIDE); Steps.mark("find"); breath()
            if (found.isEmpty()) return PageText(emptyList(), `as` == Script.JAPANESE)
            val columns = found.filter { it.upright }.sumOf { it.long.toDouble() } > found.filter { !it.upright }.sumOf { it.long.toDouble() }
            val breadth = median(found.filter { it.long > 4 * it.short }.map { it.short.toDouble() }.ifEmpty { found.map { it.short.toDouble() } })
            // what the page is: its longest lines, read by the Latin recogniser, are kana and kanji or they are not
            val latinRead = HashMap<Found, Pair<String, Double>>()
            val japanese = when (`as`) {
                Script.JAPANESE -> true
                null -> {
                    val some = found.sortedByDescending { it.long }.take(SAMPLE)
                    for (f in some) { latinRead[f] = lying(three, f).let { m -> ctc(m, latinNet, latin).also { m.release() } }; breath() }
                    Steps.mark("tell")
                    val sure = some.mapNotNull { latinRead[it] }.filter { it.second > 0.8 }.ifEmpty { some.mapNotNull { latinRead[it] } }
                    val s = letters(sure.joinToString("") { it.first }); val n = s[0] + s[1] + s[2]
                    n > 0 && s[0] > 0.5 * n
                }
                else -> false
            }
            return if (japanese) PageText(japanesePage(three, found, columns, breadth, breath), true)
            else PageText(westernPage(three, found, breadth, `as`, latinRead, breath), false)
        } finally { if (three !== bgr) three.release() }
    }

    /** The line of [f] lying with its top up: a line that runs downwards is turned so that its top comes to the left. */
    private fun lying(bgr: Mat, f: Found): Mat {
        val c = cut(bgr, f)
        if (f.h < 1.5 * f.w) return c
        val t = Mat(); Core.rotate(c, t, Core.ROTATE_90_COUNTERCLOCKWISE); c.release(); return t
    }

    private fun japanesePage(bgr: Mat, all: List<Found>, columns: Boolean, breadth: Double, breath: () -> Unit): List<Line> {
        val ls = all.filterIndexed { i, _ -> i !in ruby(all, columns, breadth) }
        for (f in ls) { val m = cut(bgr, f); Steps.mark("cut"); val t = japanese(m, PITCH * f.long / breadth); Steps.mark("japanese"); m.release(); f.text = t.first; f.sure = t.second; f.script = Script.JAPANESE; breath() }
        // A recogniser drops a whole phrase now and then, depending on how the line is cut out. A line that came out short
        // for its length is read again, cut out three other ways, and the reading nearest to the page's usual density counts.
        val dense = ls.filter { it.long / breadth > 8 && it.text.isNotEmpty() }.map { count(it.text) / (it.long / breadth) }
        if (dense.isNotEmpty()) {
            val usual = median(dense)
            for (f in ls) {
                val n = f.long / breadth
                if (n > 8 && count(f.text) < SHORT * usual * n) {
                    val got = arrayListOf(f.text to f.sure)
                    for ((k, more) in CUTS) { val m = cut(bgr, f, k, more); got += japanese(m, PITCH * n); m.release(); breath() }
                    Steps.mark("again")
                    val same = got.groupBy { it.first }.maxByOrNull { it.value.size }!!
                    val best = if (same.value.size > 2) same.value.first() else got.minByOrNull { abs(count(it.first) - usual * n) }!!
                    f.text = best.first; f.sure = best.second
                }
            }
        }
        return order(ls.filter { it.text.isNotBlank() }, columns, breadth).map { Line(it.q, it.text, it.sure, it.upright, Script.JAPANESE) }
    }

    /** Whether a line is Russian by its two readings: the East Slavic recogniser reads Cyrillic letters — which of the two is surer says nothing. */
    private fun cyrillic(rus: Pair<String, Double>, lat: Pair<String, Double>): Boolean {
        val s = letters(rus.first); val n = s[0] + s[1] + s[2]
        return s[1] > 0.5 * n && (n >= 3 || rus.second > lat.second + 0.2)
    }

    private fun westernPage(bgr: Mat, found: List<Found>, breadth: Double, `as`: Script?, read: Map<Found, Pair<String, Double>>, breath: () -> Unit): List<Line> {
        val out = ArrayList<Found>()
        for (f in found) {
            val m = lying(bgr, f); Steps.mark("cut")
            val lat = if (`as` == Script.CYRILLIC) "" to 0.0 else read[f] ?: ctc(m, latinNet, latin)
            Steps.mark("latin")
            // The Latin reading itself says where a line may be Cyrillic: such a line comes out of it as marks and spaces, or
            // unsure. Only there the line is read the other way too — 6 in 100 Latin lines, and all but 1 of 322 Russian ones.
            val doubt = lat.second < DOUBT || lat.first.count { it.isLetterOrDigit() } < 0.5 * lat.first.length || lat.first.isEmpty()
            val rus = if (`as` == Script.LATIN || (`as` == null && !doubt)) "" to 0.0 else ctc(m, "eslav.onnx", eslav)
            Steps.mark("eslav")
            m.release(); breath()
            // Russian where the East Slavic recogniser reads Cyrillic letters: which of the two is surer says nothing
            val russian = `as` == Script.CYRILLIC || (`as` == null && cyrillic(rus, lat))
            val t = if (russian) rus else lat
            if (t.first.isNotBlank() && t.second >= DROP) { f.text = t.first; f.sure = t.second; f.script = if (russian) Script.CYRILLIC else Script.LATIN; out += f }
        }
        return rows(out, breadth).map { Line(it.q, it.text, it.sure, it.upright, it.script) }
    }

    // ---- the order

    /** Furigana: a narrow short line close beside a line of the text (to the right of a column, above a row), within its length. */
    private fun ruby(ls: List<Found>, columns: Boolean, breadth: Double): Set<Int> {
        val out = HashSet<Int>()
        for ((i, l) in ls.withIndex()) {
            if (l.short > RUBY * breadth || l.long > 8 * breadth) continue
            for (m in ls) {
                if (m === l || m.short < 0.8 * breadth) continue
                val dx = l.mx - m.mx; val dy = l.my - m.my; val tx = m.bx - m.ax; val ty = m.by - m.ay; val n = hypot(tx.toDouble(), ty.toDouble()).coerceAtLeast(1e-6)
                val side = (dx * ty - dy * tx) / n; val at = (dx * tx + dy * ty) / n
                val off = if (columns) side else -side
                if (off > 0.3 * breadth && off < 1.1 * breadth && abs(at) < n / 2) { out += i; break }
            }
        }
        return out
    }

    /** A Japanese page's order. Columns: from the right, each downwards; rows: downwards. Leaning lines are set straight first; a head or a page number outside the text is read before or after it. */
    private fun order(ls: List<Found>, columns: Boolean, breadth: Double): List<Found> {
        if (ls.isEmpty()) return ls
        if (!columns) return rows(ls, breadth)
        val body = ls.filter { it.long > 4 * breadth }.ifEmpty { ls }
        val lean = median(body.filter { abs(it.by - it.ay) > 1 }.map { ((it.bx - it.ax) / (it.by - it.ay)).toDouble() }.ifEmpty { listOf(0.0) })
        for (l in ls) { l.across = l.mx - l.my * lean; l.from = min(l.ay, l.by).toDouble(); l.to = max(l.ay, l.by).toDouble() }
        val top = body.minOf { it.from }; val bottom = body.maxOf { it.to }
        val head = ls.filter { it !in body && it.to < top + 0.3 * breadth }; val foot = ls.filter { it !in body && it !in head && it.from > bottom - 0.3 * breadth }
        val rest = ls.filter { it !in head && it !in foot }
        class Group(var across: Double, val lines: ArrayList<Found>)
        val groups = ArrayList<Group>()
        for (l in rest.sortedByDescending { it.long }) {          // the long lines found the columns, the short ones join them
            val near = groups.minByOrNull { abs(it.across - l.across) }
            if (near != null && abs(near.across - l.across) <= 0.5 * breadth) near.lines += l else groups += Group(l.across, arrayListOf(l))
        }
        groups.sortByDescending { it.across }
        return head.sortedByDescending { it.across } + groups.flatMap { g -> g.lines.sortedBy { it.from } } + foot.sortedByDescending { it.across }
    }

    /**
     * Lines that run across, in reading order: downwards, and where the page is set in columns side by side, one column
     * after the other. A gutter is a place across which hardly a line runs, with lines on both sides that stand beside
     * each other; a line that does run across it (a heading over both columns) parts what is above it from what is below.
     */
    private fun rows(ls: List<Found>, breadth: Double, whole: Boolean = true): List<Found> {
        if (ls.size < 6) return plainRows(ls)
        // A page number or a running head stands apart from the columns, above or below all of them: on a page of columns
        // it is read before or after them, not at the end of the column it happens to stand under (白い熊, 2026-12-21).
        if (whole) {
            val wide = ls.maxOf { it.x1 } - ls.minOf { it.x0 }
            fun apart(level: List<Found>, rest: List<Found>, gap: Float) = rest.size >= 6 && gap >= 0.8 * breadth && level.all { it.x1 - it.x0 < 0.5 * wide }
            val down = ls.sortedBy { it.my }
            val foot = down.takeLastWhile { abs(it.my - down.last().my) <= 0.5 * (it.y1 - it.y0) }; val over = ls - foot.toSet()
            if (over.isNotEmpty() && apart(foot, over, foot.minOf { it.y0 } - over.maxOf { it.y1 })) return rows(over, breadth) + foot.sortedBy { it.x0 }
            val head = down.takeWhile { abs(it.my - down.first().my) <= 0.5 * (it.y1 - it.y0) }; val under = ls - head.toSet()
            if (under.isNotEmpty() && apart(head, under, under.minOf { it.y0 } - head.maxOf { it.y1 })) return head.sortedBy { it.x0 } + rows(under, breadth, false)
        }
        var best: Triple<Double, List<Found>, List<Found>>? = null; var most = 0
        val edges = (ls.map { it.x1.toDouble() + breadth / 4 } + ls.map { it.x0.toDouble() - breadth / 4 }).distinct()
        for (g in edges) {
            val left = ls.filter { it.x1 <= g }; val right = ls.filter { it.x0 >= g }; val cross = ls.size - left.size - right.size
            if (left.size < 3 || right.size < 3 || cross > 0.2 * ls.size) continue
            val a0 = left.minOf { it.y0 }; val a1 = left.maxOf { it.y1 }; val b0 = right.minOf { it.y0 }; val b1 = right.maxOf { it.y1 }
            val over = min(a1, b1) - max(a0, b0)
            if (over < 0.5 * min(a1 - a0, b1 - b0)) continue
            val score = min(left.size, right.size) - 2 * cross
            if (score > most) { most = score; best = Triple(g, left, right) }
        }
        val b = best ?: return plainRows(ls)
        val cross = ls.filter { it !in b.second && it !in b.third }.sortedBy { it.my }
        if (cross.isEmpty()) return rows(b.second, breadth, false) + rows(b.third, breadth, false)
        val out = ArrayList<Found>(); var above = Float.NEGATIVE_INFINITY
        for (c in cross + listOf(null)) {
            val until = c?.my ?: Float.POSITIVE_INFINITY
            val l = b.second.filter { it.my > above && it.my <= until }; val r = b.third.filter { it.my > above && it.my <= until }
            out += if (l.size >= 2 && r.size >= 2) rows(l, breadth, false) + rows(r, breadth, false) else plainRows(l + r)
            if (c != null) out += c
            above = until
        }
        return out
    }

    /** Downwards, and what stands on one level from the left. */
    private fun plainRows(ls: List<Found>): List<Found> {
        if (ls.isEmpty()) return ls
        val sorted = ls.sortedBy { it.my }; val groups = arrayListOf(arrayListOf(sorted[0]))
        for (l in sorted.drop(1)) {
            val r = groups.last().last()
            if (abs(l.my - r.my) <= 0.5 * max(l.y1 - l.y0, r.y1 - r.y0)) groups.last() += l else groups += arrayListOf(l)
        }
        return groups.flatMap { g -> g.sortedBy { it.x0 } }
    }

    companion object {
        private val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f); private val STD = floatArrayOf(0.229f, 0.224f, 0.225f)
        /** The detector's settings, as the sister apps measured them for PP-OCR. */
        private const val THRESH = 0.2; private const val BOX = 0.45; private const val UNCLIP = 1.4
        /** The longer side the page is reduced to for finding its lines. */
        private const val SIDE = 1120
        private const val WIDEST = 3200
        /** A line read with less certainty than this is left out. */
        /** A Latin reading less sure than this is set against the Cyrillic one. */
        private const val DOUBT = 0.9
        /** The height a line is given for PP-OCR's recognisers. */
        @JvmStatic var HIGH = 48
        /** How much narrower than its true shape a line is handed to them: their time goes with the width. */
        @JvmStatic var NARROW = 1.0
        private const val DROP = 0.5
        /** As many of the longest lines say whether a page is Japanese. */
        private const val SAMPLE = 10
        /** Characters in a Japanese line: its length by the usual breadth of a line, times this. */
        private const val PITCH = 1.08
        /** A line under this share of the page's usual density is read again. */
        private const val SHORT = 0.94
        /** Furigana is narrower than this share of the usual breadth. */
        private const val RUBY = 0.75
        /** How a short line is cut out again: times as broad, longer by so many points at either end. */
        private val CUTS = listOf(1.15 to 0.0, 1.0 to 8.0, 1.15 to 8.0)

        private fun dist(q: FloatArray, a: Int, b: Int) = hypot((q[2 * a] - q[2 * b]).toDouble(), (q[2 * a + 1] - q[2 * b + 1]).toDouble()).toFloat()
        private fun median(v: List<Double>): Double { if (v.isEmpty()) return 0.0; val s = v.sorted(); return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2 }
        private fun count(t: String) = t.codePointCount(0, t.length)

        /** Upper left, upper right, lower right, lower left — also for a long line that leans: the corners in their order round the middle, beginning with the one nearest the picture's upper left. */
        fun ordered(q: FloatArray): FloatArray {
            val cx = (q[0] + q[2] + q[4] + q[6]) / 4; val cy = (q[1] + q[3] + q[5] + q[7]) / 4
            val p = (0 until 4).sortedBy { Math.atan2((q[2 * it + 1] - cy).toDouble(), (q[2 * it] - cx).toDouble()) }
            val first = (0 until 4).minByOrNull { q[2 * p[it]] + q[2 * p[it] + 1] }!!
            return FloatArray(8) { i -> val k = p[(first + i / 2) % 4]; q[2 * k + i % 2] }
        }

        /** How many of the letters of [t] are kana or kanji, Cyrillic, and other letters. */
        fun letters(t: String): IntArray {
            val c = IntArray(3); var i = 0
            while (i < t.length) {
                val o = t.codePointAt(i); i += Character.charCount(o)
                if (o in 0x3040..0x30ff || o in 0x4e00..0x9fff) c[0]++ else if (o in 0x400..0x4ff) c[1]++ else if (Character.isLetter(o)) c[2]++
            }
            return c
        }
    }
}
