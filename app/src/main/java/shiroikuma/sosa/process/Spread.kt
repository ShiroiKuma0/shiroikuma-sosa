package shiroikuma.sosa.process

import org.fairscan.imageprocessing.ImageSize
import org.fairscan.imageprocessing.Mask
import org.fairscan.imageprocessing.Mode
import org.fairscan.imageprocessing.detectDocumentQuad
import org.fairscan.imageprocessing.scaledTo
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfByte
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.dnn.Dnn
import org.opencv.dnn.Image2BlobParams
import org.opencv.imgproc.Imgproc
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * FairScan's segmentation network (GPL-3.0, github.com/pynicolas/fairscan-segmentation-model), run through
 * OpenCV as FairScan's own evaluation tools do: it marks what is paper in a picture reduced to 256 x 256.
 */
class Segmenter(onnx: ByteArray) {
    private val net = MatOfByte(*onnx).let { b -> Dnn.readNetFromONNX(b).also { b.release() } }

    /**
     * The paper in [bgr], as masks of 0 and 255, 256 x 256 each. The network was made for a sheet with room around it: of an open
     * book that fills the picture it loses large parts of a page. So it is shown the picture made smaller, with its own rim drawn
     * out by [ROOM] on every side. The first mask is that of the widened picture, in which the book's outline is looked for; the
     * second is its middle, the picture itself.
     */
    fun masks(bgr: Mat): Pair<Mat, Mat> {
        val k = SIDE.toDouble() / max(bgr.cols(), bgr.rows())
        val small = Mat(); Imgproc.resize(bgr, small, Size(), k, k, Imgproc.INTER_AREA)
        val px = Math.round(small.cols() * ROOM).toInt(); val py = Math.round(small.rows() * ROOM).toInt()
        val wide = Mat(); Core.copyMakeBorder(small, wide, py, py, px, px, Core.BORDER_REPLICATE)
        val params = Image2BlobParams(Scalar(1 / 58.395, 1 / 57.12, 1 / 57.375), Size(256.0, 256.0), Scalar(123.675, 116.28, 103.53), true)
        val blob = Dnn.blobFromImageWithParams(wide, params)
        // one network for all threads: one of them at a time
        val output = synchronized(net) { net.setInput(blob); net.forward() }
        val logits = output.reshape(1, 256)
        val whole = Mat(); Core.compare(logits, Scalar(0.5), whole, Core.CMP_GE)
        val a = Math.round(256 * ROOM / (1 + 2 * ROOM)).toInt()
        val middle = Mat(); Imgproc.resize(logits.submat(Rect(a, a, 256 - 2 * a, 256 - 2 * a)), middle, Size(256.0, 256.0), 0.0, 0.0, Imgproc.INTER_LINEAR)
        val mask = Mat(); Core.compare(middle, Scalar(0.5), mask, Core.CMP_GE)
        small.release(); wide.release(); blob.release(); logits.release(); output.release(); middle.release()
        return whole to mask
    }

    companion object {
        /** The room given around the picture, as a share of its size, on every side. */
        const val ROOM = 0.25
        /** The longer side the picture is reduced to before it is widened. */
        private const val SIDE = 768
    }
}

/** One page's place in the flattened spread: [side] is L, R or S (a single page). */
/** [colour] is the share of the page that is coloured, [within] the part of it that lies in the page and does not hang on its rim, [tones] the share that is a picture in grey ([Tones]), [paper] the colour of its paper ([Spread.paper]). */
class PageArea(val side: Char, val rect: IntArray, val colour: Double, val within: Double = -1.0, val tones: Double = -1.0, val paper: IntArray? = null)

/**
 * What the first pass finds in a shot: the book's outline in the upright picture, the fold, the pages — and the finger mask
 * of the spread ([fingers], reduced; the taker's to release), which falls out of the colour the pages are measured by and
 * which the second pass would otherwise have to work out again.
 */
class SpreadInfo(val quad: DoubleArray, val width: Int, val height: Int, val fold: Int, val pages: List<PageArea>, val fingers: Mat? = null)

/** Where a mask begins and ends in every column and row. */
class MaskShape(val w: Int, val h: Int, m: ByteArray) {
    val colCount = IntArray(w); val rowCount = IntArray(h)
    /** The first and the last set row of each column; 0 and h - 1 where the column is empty. */
    val top = IntArray(w); val bottom = IntArray(w) { h - 1 }
    /** The first and the last set column of each row; 0 and w - 1 where the row is empty. */
    val left = IntArray(h); val right = IntArray(h) { w - 1 }

    init {
        val seenCol = BooleanArray(w)
        for (y in 0 until h) {
            var first = -1; var last = -1; val o = y * w
            for (x in 0 until w) if (m[o + x].toInt() != 0) {
                if (first < 0) first = x
                last = x; colCount[x]++; rowCount[y]++
                if (!seenCol[x]) { seenCol[x] = true; top[x] = y }
                bottom[x] = y
            }
            if (first >= 0) { left[y] = first; right[y] = last }
        }
    }
}

/**
 * A spread made flat by the book's outline, with what the later steps read from it. [source] is the upright shot it was
 * laid from — not its own, never released here — and [back] the nine numbers that lead a point of the spread back into it:
 * a page's picture is laid straight from the shot, once, and not from this picture.
 */
class Flat(val image: Mat, val mask: Mat, val source: Mat? = null, val back: DoubleArray? = null) {
    val w: Int = image.cols(); val h: Int = image.rows()
    val shape: MaskShape by lazy { MaskShape(w, h, ByteArray(w * h).also { mask.get(0, 0, it) }) }
    private val grayLazy = lazy { Mat().also { Imgproc.cvtColor(image, it, Imgproc.COLOR_BGR2GRAY) } }
    val grayMat: Mat get() = grayLazy.value
    val gray: Gray by lazy { Gray.of(grayMat) }
    /** The grey picture smoothed a little: what the edges are read from. */
    private val softLazy = lazy { Mat().also { Imgproc.GaussianBlur(grayMat, it, Size(0.0, 0.0), 2.0) } }
    val softMat: Mat get() = softLazy.value
    val soft: Gray by lazy { Gray.of(softMat) }
    private val halfLazy = lazy { Mat().also { Imgproc.resize(grayMat, it, Size(), 0.5, 0.5, Imgproc.INTER_AREA) } }
    /** The grey picture at half its size: what the levelling reads the lines of a large page from. */
    val half: Mat get() = halfLazy.value

    /** The upper and the lower rim of the paper per column; where the mask has lost a dark part of a page, the spread's own straight rim. */
    val rims: Pair<IntArray, IntArray> by lazy {
        val s = shape
        val cols = (0 until w).filter { s.colCount[it] > 0 }
        if (cols.isEmpty()) return@lazy s.top.copyOf() to s.bottom.copyOf()
        val span = Num.range(cols.first() + (cols.size * .04).toInt(), cols.last() - (cols.size * .04).toInt(), 8)
        fun straight(edge: IntArray): IntArray {
            if (span.size < 4) return edge.copyOf()
            val ln = Num.robustFit(DoubleArray(span.size) { span[it].toDouble() }, DoubleArray(span.size) { edge[span[it]].toDouble() }, 1)
            return IntArray(w) { x -> val v = ln.at(x.toDouble()); if (kotlin.math.abs(edge[x] - v) > 0.04 * h) v.toInt() else edge[x] }
        }
        straight(s.top) to straight(s.bottom)
    }

    fun release() { if (grayLazy.isInitialized()) grayMat.release(); if (softLazy.isInitialized()) softMat.release(); if (halfLazy.isInitialized()) half.release(); image.release(); mask.release() }
}

object Spread {
    /** How far the outline is widened on every side, so that nothing of a page is cut. */
    private const val GROW = 0.05

    /** The paper mask of the upright picture and the book's outline in it (upper left, upper right, lower right, lower left); null when no book is found. */
    fun find(picture: Mat, segmenter: Segmenter): Pair<Mat, DoubleArray>? {
        val (wide, mask) = segmenter.masks(picture)
        try {
            // Where a mask has lost parts of the book — or gives no outline at all — the book is found by the mask's closed outline.
            val quad = closed(wide)?.let { c -> c.second.release(); quad(c.first, picture).also { c.first.release() } }
                ?: quad(wide, picture)
                ?: closed(wide, always = true)?.let { c -> c.second.release(); quad(c.first, picture).also { c.first.release() } }
                ?: run { mask.release(); return null }
            // An outline far from a rectangle: the mask has lost a corner of the book, which no closing brings back. The picture
            // itself is asked then — the paper around the mask that the network left out — and believed where it gives a better one.
            if (skew(quad) > SKEW) grown(wide, picture)?.let { more ->
                try {
                    val better = closed(more, always = true)?.let { c -> c.second.release(); quad(c.first, picture).also { c.first.release() } }
                    if (better != null && skew(better) < skew(quad) - 3) {
                        val a = Math.round(256 * Segmenter.ROOM / (1 + 2 * Segmenter.ROOM)).toInt()
                        val middle = Mat(); Imgproc.resize(more.submat(Rect(a, a, 256 - 2 * a, 256 - 2 * a)), middle, Size(256.0, 256.0), 0.0, 0.0, Imgproc.INTER_NEAREST)
                        mask.release()
                        val filled = closed(middle)?.let { c -> c.first.release(); middle.release(); c.second } ?: middle
                        return filled to held(more, better, picture)
                    }
                } finally { more.release() }
            }
            // An outline that is believed, but whose mask does not fill it: the network has lost a corner of a page that stands up,
            // and the outline came right all the same, from the long edges. The page's own edge would follow the cut, and what is
            // printed beyond it would be lost. The paper around the mask is asked here too, and taken where it fills the outline.
            val away = away(wide, quad, picture)
            if (away > AWAY) grown(wide, picture)?.let { more ->
                try {
                    val then = away(more, quad, picture)
                    if (then < away / 2) {
                        val a = Math.round(256 * Segmenter.ROOM / (1 + 2 * Segmenter.ROOM)).toInt()
                        val middle = Mat(); Imgproc.resize(more.submat(Rect(a, a, 256 - 2 * a, 256 - 2 * a)), middle, Size(256.0, 256.0), 0.0, 0.0, Imgproc.INTER_NEAREST)
                        mask.release()
                        val filled = closed(middle)?.let { c -> c.first.release(); middle.release(); c.second } ?: middle
                        return filled to held(more, quad, picture)
                    }
                } finally { more.release() }
            }
            val filled = closed(mask)?.let { c -> c.first.release(); mask.release(); c.second } ?: mask
            return filled to held(wide, quad, picture)
        } finally { wide.release() }
    }

    /** A side of the outline is moved out only where the paper lies this far beyond it, as a share of the outline's diagonal ([held]):
     *  the mask's closed outline lies 0.4 to 1 in 100 beyond every side of a good outline, and at most 1.2 on a side that no finger holds. */
    private const val HOLD = 0.015

    /**
     * The outline [quad] with every side moved out as far as paper lies beyond it along half the side's length. The network
     * leaves fingers out of its mask, and a side that fingers hold then runs through their tips, short of the paper's edge.
     * The flat spread is laid by the outline: it ended short of that edge too, the page's own edge was then read from its last
     * line of print, and that line, or the page number, was cleaned away with the rim (白い熊's books of 2026-12-23). The paper
     * between the fingers reaches the real edge, and the mask's closed outline bridges the fingers: where that covers half of a
     * side, there is paper. A side nothing lies beyond stays where it is.
     */
    fun held(wide: Mat, quad: DoubleArray, picture: Mat): DoubleArray = bag { b ->
        val c = closed(wide, always = true) ?: return@bag quad
        val hull = b.own(c.first); c.second.release()
        val r = Segmenter.ROOM; val w = picture.cols() * (1 + 2 * r); val h = picture.rows() * (1 + 2 * r)
        val mw = hull.cols(); val mh = hull.rows(); val m = ByteArray(mw * mh); hull.get(0, 0, m)
        fun paper(x: Double, y: Double): Boolean {
            if (x < 0 || y < 0 || x >= picture.cols() || y >= picture.rows()) return false
            val mx = Math.round((x + picture.cols() * r) / w * mw).toInt(); val my = Math.round((y + picture.rows() * r) / h * mh).toInt()     // a point of the mask stands for what lies around it, as the outline's own corners do
            return mx in 0 until mw && my in 0 until mh && m[my * mw + mx].toInt() != 0
        }
        val cx = (0 until 4).sumOf { quad[2 * it] } / 4; val cy = (0 until 4).sumOf { quad[2 * it + 1] } / 4
        val diag = max(hypot(quad[4] - quad[0], quad[5] - quad[1]), hypot(quad[6] - quad[2], quad[7] - quad[3]))
        val step = diag * 0.002
        var moved = false
        // every side as a point on it and its direction, moved out
        val sides = Array(4) { i ->
            val n = (i + 1) % 4
            val ax = quad[2 * i]; val ay = quad[2 * i + 1]; val dx = quad[2 * n] - ax; val dy = quad[2 * n + 1] - ay
            val len = max(1e-9, hypot(dx, dy)); var nx = dy / len; var ny = -dx / len
            if ((ax + dx / 2 - cx) * nx + (ay + dy / 2 - cy) * ny < 0) { nx = -nx; ny = -ny }
            var t = 0.0
            while (t + step <= 0.12 * diag) {
                var on = 0
                for (k in 0..40) { val s = 0.08 + 0.84 * k / 40; if (paper(ax + s * dx + (t + step) * nx, ay + s * dy + (t + step) * ny)) on++ }
                if (on * 2 < 41) break
                t += step
            }
            if (t < HOLD * diag) t = 0.0 else moved = true
            doubleArrayOf(ax + t * nx, ay + t * ny, dx, dy)
        }
        if (!moved) return@bag quad
        // a corner is where the side before it meets its own
        DoubleArray(8).also { out ->
            for (i in 0 until 4) {
                val p = sides[(i + 3) % 4]; val q = sides[i]
                val det = p[2] * q[3] - p[3] * q[2]
                if (abs(det) < 1e-9) return@bag quad
                val s = ((q[0] - p[0]) * q[3] - (q[1] - p[1]) * q[2]) / det
                out[2 * i] = Math.rint(p[0] + s * p[2]); out[2 * i + 1] = Math.rint(p[1] + s * p[3])
            }
        }
    }

    /** A mask that stays further than this from a corner of its outline, as a share of the outline's diagonal, has lost that corner. */
    private const val AWAY = 0.08

    /** How far the mask [wide] stays away from the corner of the outline [quad] it reaches least, as a share of the outline's diagonal. */
    fun away(wide: Mat, quad: DoubleArray, picture: Mat): Double = bag { b ->
        val r = Segmenter.ROOM; val w = picture.cols() * (1 + 2 * r); val h = picture.rows() * (1 + 2 * r)
        val x = DoubleArray(4) { i -> (quad[2 * i] + picture.cols() * r) / w * wide.cols() }; val y = DoubleArray(4) { i -> (quad[2 * i + 1] + picture.rows() * r) / h * wide.rows() }
        val off = b.mat(); Core.bitwise_not(wide, off)
        val far = b.mat(); Imgproc.distanceTransform(off, far, Imgproc.DIST_L2, 3)
        var worst = 0.0
        for (i in 0 until 4) {
            val cx = Math.round(x[i]).toInt().coerceIn(0, wide.cols() - 1); val cy = Math.round(y[i]).toInt().coerceIn(0, wide.rows() - 1)
            worst = max(worst, far.get(cy, cx)[0])
        }
        worst / max(1.0, max(hypot(x[2] - x[0], y[2] - y[0]), hypot(x[3] - x[1], y[3] - y[1])))
    }

    /** An outline whose corners are further than this from a right angle, in degrees, is not believed at once. Good outlines stay within 10. */
    private const val SKEW = 12.0

    /** How far the corners of an outline are from right angles at most, in degrees. */
    fun skew(quad: DoubleArray): Double {
        var worst = 0.0
        for (i in 0 until 4) {
            val p = (i + 3) % 4; val n = (i + 1) % 4
            val ax = quad[2 * p] - quad[2 * i]; val ay = quad[2 * p + 1] - quad[2 * i + 1]; val bx = quad[2 * n] - quad[2 * i]; val by = quad[2 * n + 1] - quad[2 * i + 1]
            val cos = (ax * bx + ay * by) / (Math.hypot(ax, ay) * Math.hypot(bx, by) + 1e-9)
            worst = max(worst, abs(Math.toDegrees(Math.acos(cos.coerceIn(-1.0, 1.0))) - 90))
        }
        return worst
    }

    /**
     * The paper mask [wide] of the widened picture with the paper around it that the network left out: what has the paper's own
     * colour, lies in the picture itself and hangs together with the mask. Null where it finds nothing to add, or would add so
     * much that it is rather the table than the book.
     */
    fun grown(wide: Mat, picture: Mat): Mat? = bag { b ->
        val k = 768.0 / max(picture.cols(), picture.rows())
        val small = b.mat(); Imgproc.resize(picture, small, Size(), k, k, Imgproc.INTER_AREA)
        val px = Math.round(small.cols() * Segmenter.ROOM).toInt(); val py = Math.round(small.rows() * Segmenter.ROOM).toInt()
        val room = b.mat(); Core.copyMakeBorder(small, room, py, py, px, px, Core.BORDER_REPLICATE)
        val tiny = b.mat(); Imgproc.resize(room, tiny, Size(256.0, 256.0), 0.0, 0.0, Imgproc.INTER_AREA)
        val lab = b.mat(); Imgproc.cvtColor(tiny, lab, Imgproc.COLOR_BGR2Lab)
        val n = 256 * 256
        val v = ByteArray(n * 3); lab.get(0, 0, v)
        val core = b.mat(); val el = b.own(Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(7.0, 7.0))); Imgproc.erode(wide, core, el)
        val inside = ByteArray(n); core.get(0, 0, inside)
        val have = ByteArray(n); wide.get(0, 0, have)
        // the paper's colour: the middle values well inside the mask
        val hist = Array(3) { IntArray(256) }; var count = 0
        for (i in 0 until n) if (inside[i].toInt() != 0) { count++; for (c in 0 until 3) hist[c][v[3 * i + c].toInt() and 255]++ }
        if (count < 500) return@bag null
        val mid = IntArray(3) { c -> Num.percentile(hist[c], 50.0).toInt() }
        // only the picture itself: its rim drawn out into the room around it says nothing
        val a = Math.round(256 * Segmenter.ROOM / (1 + 2 * Segmenter.ROOM)).toInt()
        val like = ByteArray(n)
        for (y in a until 256 - a) for (x in a until 256 - a) {
            val i = y * 256 + x
            val l = v[3 * i].toInt() and 255; val ca = v[3 * i + 1].toInt() and 255; val cb = v[3 * i + 2].toInt() and 255
            if (l >= mid[0] - 60 && abs(ca - mid[1]) <= 9 && abs(cb - mid[2]) <= 9) like[i] = -1
        }
        val paper = b.own(Mat(256, 256, CvType.CV_8U)); paper.put(0, 0, like)
        val three = b.own(Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(3.0, 3.0)))
        Imgproc.morphologyEx(paper, paper, Imgproc.MORPH_OPEN, three)        // a thin bridge to something else is cut
        Core.bitwise_or(paper, wide, paper)
        val labels = b.mat(); val parts = Imgproc.connectedComponents(paper, labels)
        if (parts < 2) return@bag null
        val lab2 = IntArray(n); labels.get(0, 0, lab2)
        val held = IntArray(parts); val size = IntArray(parts)
        for (i in 0 until n) { size[lab2[i]]++; if (have[i].toInt() != 0) held[lab2[i]]++ }
        val best = (1 until parts).maxByOrNull { held[it] } ?: return@bag null
        val before = have.count { it.toInt() != 0 }
        if (size[best] < before * 1.02 || size[best] > before * 1.8) return@bag null
        val out = Mat(); Core.compare(labels, Scalar(best.toDouble()), out, Core.CMP_EQ)
        out
    }

    /** The book's outline in the upright [picture] by the paper mask [wide] of the picture widened by [Segmenter.ROOM]; null when there is none. */
    fun quad(wide: Mat, picture: Mat): DoubleArray? {
        val r = Segmenter.ROOM; val w = picture.cols() * (1 + 2 * r); val h = picture.rows() * (1 + 2 * r)
        val quad = detectDocumentQuad(object : Mask {
            override val width = wide.cols(); override val height = wide.rows()
            override fun toMat(): Mat = wide.clone()
        }, ImageSize(w, h), Mode.CAPTURE)?.scaledTo(wide.cols(), wide.rows(), w.toInt(), h.toInt()) ?: return null
        return listOf(quad.topLeft, quad.topRight, quad.bottomRight, quad.bottomLeft).flatMap { listOf(Math.rint(it.x - picture.cols() * r), Math.rint(it.y - picture.rows() * r)) }.toDoubleArray()
    }

    /** A mask is taken to have lost parts of the book when its closed outline holds this much more than itself. */
    private const val LOST = 1.035

    /**
     * The paper [mask] closed: its convex outline, and the mask with everything well inside that outline filled in — or null when
     * the mask nearly is its outline already (unless [always]). The network that marks the paper was made for single sheets; in an
     * open book it loses what does not look like paper to it — a coloured band, the dark part of a photograph, and often a large
     * part of a page that lies in shade or bends away. An open book is convex, so what lies inside the outline of the mask's
     * largest part, and the smaller parts right beside it, belong to it. Along the outline the mask stays as the network gave it:
     * the rims of the paper and the dip at the fold are read from there.
     */
    fun closed(mask: Mat, always: Boolean = false): Pair<Mat, Mat>? = bag { b ->
        val labels = b.mat(); val stats = b.mat(); val cents = b.mat()
        val n = Imgproc.connectedComponentsWithStats(mask, labels, stats, cents)
        if (n < 2) return@bag null
        val area = IntArray(n) { stats.get(it, Imgproc.CC_STAT_AREA)[0].toInt() }
        val big = (1 until n).maxByOrNull { area[it] }!!
        fun hull(of: Mat): Mat {
            val pts = b.own(org.opencv.core.MatOfPoint()); Core.findNonZero(of, pts)
            val idx = b.own(org.opencv.core.MatOfInt()); Imgproc.convexHull(pts, idx)
            val all = pts.toArray(); val poly = b.own(org.opencv.core.MatOfPoint(*idx.toArray().map { all[it] }.toTypedArray()))
            return Mat.zeros(mask.size(), CvType.CV_8U).also { Imgproc.fillConvexPoly(it, poly, Scalar(255.0)) }
        }
        val main = b.mat(); Core.compare(labels, Scalar(big.toDouble()), main, Core.CMP_EQ)
        val first = b.own(hull(main))
        // the small parts that touch the outline, widened a little, are of the book too
        val round = b.own(Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, Size(11.0, 11.0)))
        val wide = b.mat(); Imgproc.dilate(first, wide, round)
        val lab = IntArray(mask.rows() * mask.cols()); labels.get(0, 0, lab)
        val near = ByteArray(lab.size); wide.get(0, 0, near)
        val touch = BooleanArray(n); for (i in lab.indices) if (near[i].toInt() != 0) touch[lab[i]] = true
        val keep = ByteArray(lab.size) { i -> if (lab[i] != 0 && touch[lab[i]]) -1 else 0 }
        val kept = b.own(Mat(mask.rows(), mask.cols(), CvType.CV_8U)); kept.put(0, 0, keep)
        val out = hull(kept)
        if (!always && Core.countNonZero(out) < LOST * area[big]) { out.release(); return@bag null }
        val filled = Mat(); Imgproc.erode(out, filled, round); Core.bitwise_or(filled, kept, filled)
        out to filled
    }

    /** The paper mask of a book whose outline was set by hand: all that lies inside its four corners, as the network would give it. */
    fun byHand(picture: Mat, quad: DoubleArray): Mat = bag { b ->
        val kx = 256.0 / picture.cols(); val ky = 256.0 / picture.rows()
        val poly = b.own(org.opencv.core.MatOfPoint(*Array(4) { Point(quad[2 * it] * kx, quad[2 * it + 1] * ky) }))
        Mat.zeros(256, 256, CvType.CV_8U).also { Imgproc.fillConvexPoly(it, poly, Scalar(255.0)) }
    }

    /** Where the fold [fold] of a flat spread [width] wide lies between the book's left and right edge, as a share; and back. */
    fun foldShare(fold: Int, width: Int): Double = if (fold < 0 || width <= 0) -1.0 else (fold.toDouble() / width * (1 + 2 * GROW) - GROW).coerceIn(0.05, 0.95)
    private fun foldAt(share: Double, width: Int): Int = (width * (GROW + share) / (1 + 2 * GROW)).toInt()

    /** The spread flattened by its outline, and the paper mask with it. */
    fun flat(picture: Mat, mask256: Mat, quad: DoubleArray): Flat = bag { b ->
        val cx = (0 until 4).sumOf { quad[2 * it] } / 4; val cy = (0 until 4).sumOf { quad[2 * it + 1] } / 4
        val q = Array(4) { Point((cx + (quad[2 * it] - cx) * (1 + 2 * GROW)).toFloat().toDouble(), (cy + (quad[2 * it + 1] - cy) * (1 + 2 * GROW)).toFloat().toDouble()) }
        fun d(a: Point, c: Point) = hypot(a.x - c.x, a.y - c.y)
        val w = ((d(q[1], q[0]) + d(q[2], q[3])) / 2).toInt(); val h = ((d(q[3], q[0]) + d(q[2], q[1])) / 2).toInt()
        val from = b.own(MatOfPoint2f(*q))
        val to = b.own(MatOfPoint2f(Point(0.0, 0.0), Point(w.toDouble(), 0.0), Point(w.toDouble(), h.toDouble()), Point(0.0, h.toDouble())))
        val m = b.own(Imgproc.getPerspectiveTransform(from, to))
        // Laid finely, though only the edges, the fold and the colour are read from it: laid the cheaper way, the fold of shot 47
        // of the test book of 52 was found 22 points off, and a column of its text was cut away.
        val image = Mat()
        Imgproc.warpPerspective(picture, image, m, Size(w.toDouble(), h.toDouble()), Imgproc.INTER_CUBIC, Core.BORDER_REPLICATE, Scalar(0.0))
        val large = b.mat()
        Imgproc.resize(mask256, large, picture.size(), 0.0, 0.0, Imgproc.INTER_LINEAR)
        val warped = b.mat()
        Imgproc.warpPerspective(large, warped, m, Size(w.toDouble(), h.toDouble()), Imgproc.INTER_LINEAR)
        val inv = b.own(m.inv())
        Flat(image, Cv.filled(warped), picture, DoubleArray(9).also { inv.get(0, 0, it) })
    }

    private fun span(v: IntArray, share: Double = 0.3): Pair<Int, Int> {
        val limit = (v.maxOrNull() ?: 0) * share
        val first = v.indexOfFirst { it > limit }; val last = v.indexOfLast { it > limit }
        return first to last + 1
    }

    /** The fold: a narrow dark valley in the paper's tone, near the middle, where the book's upper and lower rim dip. */
    private fun fold(f: Flat, px0: Int, pw: Int, py0: Int, ph: Int): Int {
        val w = f.w; val g = f.gray; val s = f.shape
        val tone = FloatArray(w); val hist = IntArray(256)
        for (x in 0 until w) {      // the paper's tone per column: a high percentile, so that print does not count
            hist.fill(0)
            var y = py0 + ph / 5
            while (y < py0 + ph - ph / 5) { hist[g.at(y, x)]++; y += 8 }
            tone[x] = Num.percentile(hist, 80.0).toFloat()
        }
        val narrow = Cv.blurRow(tone, pw / 400.0); val wide = Cv.blurRow(tone, pw / 14.0)
        // the rim: the paper reaches less far up and down at the fold
        val reach = FloatArray(w) { if (s.colCount[it] > 0) (s.bottom[it] + 1 - s.top[it]).toFloat() else f.h.toFloat() }
        val height = Cv.blurRow(reach, pw / 200.0); val hw = Cv.blurRow(height, pw / 10.0)
        val a = (px0 + pw * .36).toInt(); val b = (px0 + pw * .64).toInt()
        var best = a; var top = Double.NEGATIVE_INFINITY
        for (x in a until b) {
            val prior = exp(-0.5 * ((x - (px0 + pw / 2.0)) / (pw * 0.07)).let { it * it })
            val score = ((wide[x] - narrow[x]) / 255.0 + 1.5 * (hw[x] - height[x]) / max(ph, 1)) * prior
            if (score > top) { top = score; best = x }
        }
        return best
    }

    /** Whether the column [x] of the flat spread holds print between the rows [y0] and [y1]: points much darker than the column's own paper. */
    private fun printed(f: Flat, x: Int, y0: Int, y1: Int, hist: IntArray): Boolean {
        val s = f.shape; val g = f.gray
        if (s.colCount[x] == 0 || s.top[x] > max(y0, f.h / 5) || s.bottom[x] < min(y1, f.h - f.h / 5)) return false
        hist.fill(0); var n = 0
        var y = y0
        while (y < y1) { hist[g.at(y, x)]++; n++; y += 4 }
        val dark = (Num.percentile(hist, 80.0) * 0.6).toInt()
        var ink = 0
        for (v in 0 until dark) ink += hist[v]
        return ink > 0.012 * n
    }

    /**
     * The fold [gx] moved off the print. A page that bulges over the fold throws its shade short of it, and the fold was
     * found in that shade, through the ends of the page's lines (shot 59 of `.scratch/stage2/in/anticka`: 36 points off,
     * the last letters of every line cut away). The fold is put into the band without print it lies in, or the nearest
     * one within 6 in 100 of the pages' width, and there away from the print ([AWAY_PRINT]); with no such band it stays.
     * The second pass, which follows the fold as a line, does the same with its line ([Flatten.foldLine]): it looks for
     * the darkest line again, and went back into the shade. Not where colour lies at the fold: a picture that runs up to
     * it is no print to step off (the cookbook `test2`, where the fold went a fortieth into the facing page).
     */
    fun clear(f: Flat, gx: Int, from: Double = 0.2, to: Double = 0.8): Int {
        val s = f.shape
        val (px0, px1) = span(s.colCount); val (py0, py1) = span(s.rowCount)
        val pw = px1 - px0; val ph = py1 - py0
        if (pw < 50 || ph < 50 || gx !in 0 until f.w) return gx
        val hist = IntArray(256); val y0 = py0 + (ph * from).toInt(); val y1 = py0 + (ph * to).toInt()
        val reach = (pw * 0.06).toInt(); val a = max(0, gx - reach); val b = min(f.w - 1, gx + reach)
        // colour beyond the paper's own tint, which a warm lamp or a tinted paper has everywhere
        val tints = IntArray(256); var seen = 0; val point = ByteArray(3)
        var cy = y0
        while (cy < y1) { var cx = a; while (cx <= b) { f.image.get(cy, cx, point); val c0 = point[0].toInt() and 255; val c1 = point[1].toInt() and 255; val c2 = point[2].toInt() and 255
            tints[max(c0, max(c1, c2)) - min(c0, min(c1, c2))]++; seen++; cx += 6 }; cy += 16 }
        val paper = Num.percentile(tints, 50.0).toInt(); var coloured = 0
        for (v in min(255, paper + 50)..255) coloured += tints[v]
        if (coloured > 0.03 * seen) return gx
        val print = BooleanArray(b - a + 1) { printed(f, a + it, y0, y1, hist) }
        // the bands without print, and the one the fold lies in or nearest to
        val band = max(4, (pw * 0.012).toInt()); val away = (pw * AWAY_PRINT).toInt()
        var best: IntArray? = null; var far = Int.MAX_VALUE
        var x = a
        while (x <= b) {
            if (print[x - a]) { x++; continue }
            var end = x
            while (end + 1 <= b && !print[end + 1 - a]) end++
            if (end - x + 1 >= band) { val d = if (gx < x) x - gx else if (gx > end) gx - end else 0; if (d < far) { far = d; best = intArrayOf(x, end) } }
            x = end + 1
        }
        val run = best ?: return gx
        // inside it, away from the print on either side — an end of the band at the end of what was looked at is no print
        // — and only where the band has that room on both sides: in a narrow gutter the fold stays where it was found, just
        // off the print. Pushed to the middle there, it came nearer to the facing page's print than that page's rim allows,
        // and whole paragraphs at the head of right pages fell out of their print (shots 25, 29, 30 of `test1`).
        val near = max(2, (pw * 0.004).toInt())
        val room = if (run[1] - run[0] >= 2 * away || run[0] == a || run[1] == b) away else near
        val lo = if (run[0] == a) run[0] else run[0] + room; val hi = if (run[1] == b) run[1] else run[1] - room
        return if (lo > hi) (run[0] + run[1]) / 2 else gx.coerceIn(lo, hi)
    }

    /**
     * How far from print the fold stays, as a share of the pages' width, where the band between the two pages' print has
     * the room: what lies in a page's rim is taken for dirt and cleaned away ([Cut.inner], 2 in 100 of the page's width),
     * and lines that ended nearer to the fold than that lost their last letters — whole in the laid page, gone from the
     * finished one (page 142 of `.scratch/stage2/in/anticka`).
     */
    private const val AWAY_PRINT = 0.014

    /**
     * The fold beside one page: where a shot that was to show one page of a spread took a strip of the facing page too
     * ([left]: the page wanted is the left one, the strip lies on its right). Told by the print: the facing page's lines
     * run out over the paper's edge, where no page has print, and an empty band — the two inner margins — lies between
     * them and the page's own. The fold is the middle of that band; below 0 where there is no such strip. The dark
     * valley and the dip of the rim that [fold] goes by are too faint so far from the middle (0.02 on such a shot,
     * as on any page).
     */
    fun beside(f: Flat, left: Boolean): Int {
        val s = f.shape
        val (px0, px1) = span(s.colCount); val (py0, py1) = span(s.rowCount)
        val pw = px1 - px0; val ph = py1 - py0
        if (pw < 50 || ph < 50) return -1
        val g = f.gray; val hist = IntArray(256)
        val y0 = py0 + ph / 5; val y1 = py1 - ph / 5
        // per column, seen from the strip's side (i = 0 at the paper's edge): whether it holds print
        val print = BooleanArray(pw) { i -> printed(f, if (left) px1 - 1 - i else px0 + i, y0, y1, hist) }
        val hole = max(2, pw / 50)
        // the strip: print from within a twentieth of the edge on, with no hole wider than a fiftieth
        var first = -1
        for (i in 0 until pw / 20) if (print[i]) { first = i; break }
        if (first < 0) return -1
        var end = first; var i = first
        while (i < pw && i - end <= hole) { if (print[i]) end = i; i++ }
        // the band without print behind it, up to the page's own print
        var next = end + 1
        while (next < pw && !print[next]) next++
        val band = next - end - 1
        if (next >= pw || end + 1 < 0.03 * pw || end > 0.4 * pw || band < 0.03 * pw || band > 0.25 * pw) return -1
        val at = (end + next) / 2
        return if (left) px1 - 1 - at else px0 + at
    }

    /** The points that are clearly coloured once the paper's own tone is taken out, as 0 and 255. */
    fun chroma(f: Flat): Mat = bag { b ->
        val ch = ArrayList<Mat>(); Core.split(f.image, ch); ch.forEach { b.own(it) }
        val any = Core.countNonZero(f.mask) > 0
        for (c in ch) {
            val tone = if (any) Num.percentile(Cv.histogram(c, f.mask), 85.0) else 235.0
            c.convertTo(c, CvType.CV_8U, 235.0 / max(tone, 1.0), -0.499)
        }
        val n = b.mat(); Core.merge(ch, n)
        Imgproc.cvtColor(n, n, Imgproc.COLOR_BGR2Lab)
        val lab = ArrayList<Mat>(); Core.split(n, lab); lab.forEach { b.own(it) }
        val sum = b.mat()
        for (i in 1..2) {
            val d = b.mat(); Core.absdiff(lab[i], Scalar(128.0), d)
            d.convertTo(d, CvType.CV_16U); Core.multiply(d, d, d)
            if (i == 1) d.copyTo(sum) else Core.add(sum, d, sum)
        }
        val col = Mat(); Core.compare(sum, Scalar(28.0 * 28.0), col, Core.CMP_GT)
        val light = b.mat(); Core.inRange(lab[0], Scalar(51.0), Scalar(214.0), light)
        Core.bitwise_and(col, light, col)
        col
    }

    /** How far the picture is reduced for the finger mask. */
    const val FINGER_SCALE = 4

    /** Fingers: coloured blots of some size (the thin colour fringe of print under warm light is not one). Reduced by [FINGER_SCALE]; 0 and 255. */
    fun fingers(f: Flat, chroma: Mat): Mat = bag { b ->
        val k = FINGER_SCALE
        val small = b.mat(); Imgproc.resize(chroma, small, Size(), 1.0 / k, 1.0 / k, Imgproc.INTER_AREA)
        Imgproc.threshold(small, small, 127.0, 255.0, Imgproc.THRESH_BINARY)
        Imgproc.morphologyEx(small, small, Imgproc.MORPH_OPEN, b.own(Cv.ellipse((f.w * .012 / k).toInt() or 1)))
        val labels = b.mat(); val stats = b.mat()
        val n = Imgproc.connectedComponentsWithStats(small, labels, stats, b.mat())
        val area = IntArray(1)
        val big = (1 until n).filter { stats.get(it, Imgproc.CC_STAT_AREA, area); area[0] > f.w.toDouble() * f.h * 0.0015 / (k * k) }
        val out = Cv.parts(labels, stats, big)
        Imgproc.dilate(out, out, b.own(Cv.ellipse((f.w * .02 / k).toInt() or 1)))
        out
    }

    /** The first pass over one flattened spread. [single] says that the shots of this book hold one page each. */
    fun analyse(f: Flat, quad: DoubleArray, single: Boolean, hand: Double? = null, only: String = ""): SpreadInfo {
        val s = f.shape
        val (px0, px1) = span(s.colCount); val (py0, py1) = span(s.rowCount)
        val pw = px1 - px0; val ph = py1 - py0
        // with the outline set by hand, the fold is where the hand put it, and a single page is one because the hand says so
        val one = if (hand != null) hand < 0 else single || pw.toDouble() / ph < 0.95
        val gx = if (one) -1 else if (hand != null) foldAt(hand, f.w).coerceIn(px0 + 1, max(px0 + 1, px1 - 1)) else clear(f, fold(f, px0, pw, py0, ph))
        // One page of a spread taken again by itself ([only], its side) often shows a strip of the page beside it; the page
        // ends at the fold then, and is laid as that side of a spread, by the fold. Left in, the strip's cut lines were read with the page, which read badly for them alone.
        val strip = if (one && hand == null && (only == "L" || only == "R")) beside(f, only == "L") else -1
        val rects = if (one && strip >= 0) listOf(if (only == "L") intArrayOf(px0, py0, strip, py1) else intArrayOf(strip, py0, px1, py1))
            else if (one) listOf(intArrayOf(px0, py0, px1, py1)) else listOf(intArrayOf(px0, py0, gx, py1), intArrayOf(gx, py0, px1, py1))
        val col = chroma(f)
        val pages = rects.mapIndexed { i, r ->
            val ix = ((r[2] - r[0]) * .04).toInt(); val iy = ((r[3] - r[1]) * .04).toInt()
            val inner = Rect(r[0] + ix, r[1] + iy, max(1, r[2] - r[0] - 2 * ix), max(1, r[3] - r[1] - 2 * iy))
            val part = col.submat(inner)
            try { PageArea(if (one && strip >= 0) only[0] else if (one) 'S' else "LR"[i], r, Core.mean(part).`val`[0] / 255.0, within(part)) } finally { part.release() }
        }
        val hands = try { fingers(f, col) } finally { col.release() }
        val toned = try { pages.map { PageArea(it.side, it.rect, it.colour, it.within, Tones.share(f, it.rect, hands), paper(f, it.rect)) } } catch (e: Throwable) { hands.release(); throw e }
        return SpreadInfo(quad, f.w, f.h, if (strip >= 0) strip else gx, toned, hands)
    }

    /** The rim of a page: this share of its width and of its height along every edge ([within]). */
    private const val RIM = 0.15

    /**
     * The share of a page's area that is coloured — [col], its coloured points — without what lies in the page's rim alone:
     * a flap of the cover under the page, a thumb, a strip of the table. Such things are no part of the page and say nothing
     * about the book: the purple flap of a paperback, 3 in 100 of every right page, made a book of plain print a book of
     * colour pages (白い熊's “Japanese vertical”, 2026-12-20). A picture that runs out over the edge reaches further into
     * the page than the rim, and counts whole. Single coloured points — the camera's noise at the rims of letters — do not
     * count either: a piece counts where it fills a quarter of a block of 4 by 4 points.
     */
    private fun within(col: Mat): Double = bag { b ->
        val small = b.mat()
        Imgproc.resize(col, small, Size(max(1, col.cols() / 4).toDouble(), max(1, col.rows() / 4).toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)
        val solid = b.mat(); Imgproc.threshold(small, solid, 63.0, 255.0, Imgproc.THRESH_BINARY)
        val labels = b.mat(); val stats = b.mat(); val middles = b.mat()
        val n = Imgproc.connectedComponentsWithStats(solid, labels, stats, middles, 8, CvType.CV_32S)
        Breath.take()
        val w = small.cols(); val h = small.rows(); val rx = (w * RIM).toInt(); val ry = (h * RIM).toInt()
        val all = IntArray(n * 5); if (n > 0) stats.get(0, 0, all)
        val counts = BooleanArray(n) { k ->
            val x0 = all[5 * k]; val y0 = all[5 * k + 1]; val x1 = x0 + all[5 * k + 2]; val y1 = y0 + all[5 * k + 3]
            k > 0 && !(x1 <= rx || x0 >= w - rx || y1 <= ry || y0 >= h - ry)
        }
        val part = IntArray(w * h); labels.get(0, 0, part)
        val full = ByteArray(w * h); small.get(0, 0, full)
        var sum = 0L
        for (i in part.indices) if (counts[part[i]]) sum += full[i].toInt() and 255
        sum / 255.0 / (w.toLong() * h)
    }

    /** The colour of a page's paper: the middle lightness and the middle two colours (red, yellow; 0 for none) of the brighter points in the middle of the page. */
    fun paper(f: Flat, rect: IntArray): IntArray = bag { b ->
        val w = rect[2] - rect[0]; val h = rect[3] - rect[1]
        if (w < 50 || h < 50) return@bag IntArray(3)
        val part = b.own(f.image.submat(Rect(rect[0] + w / 5, rect[1] + h / 5, 3 * w / 5, 3 * h / 5)))
        val small = b.mat(); Imgproc.resize(part, small, Size(120.0, 160.0), 0.0, 0.0, Imgproc.INTER_AREA); Imgproc.cvtColor(small, small, Imgproc.COLOR_BGR2Lab)
        val px = ByteArray(120 * 160 * 3); small.get(0, 0, px)
        val order = (0 until 120 * 160).sortedByDescending { px[3 * it].toInt() and 255 }.take(120 * 160 * 4 / 10)
        fun middle(c: Int): Int = order.map { px[3 * it + c].toInt() and 255 }.sorted()[order.size / 2]
        intArrayOf(middle(0), middle(1) - 128, middle(2) - 128)
    }

    /** How far a page's paper stands from the usual paper of its book, and how much stronger its colour is, to be tinted paper ([tinted]). */
    private const val TINT_AWAY = 12.0
    private const val TINT_MORE = 6.0

    /**
     * Which pages are printed on tinted paper: their paper's colour stands apart from that of the book's usual page and is
     * stronger. The colour measure of the pages takes the paper's own tone out first, so orange paper with black print is
     * plain print to it (pages 1 to 4 of 白い熊's “Antická atletika”, 2026-12-23: 15 to 27 away from the book's paper, its other
     * pages at most 6, those of all test books at most 10). Only where such pages are few: many of them are a lamp that was
     * on for a part of the book, as in the first test book. [colour] says which pages are colour pages anyway; [papers] is
     * null, or without lightness, for a page that was not measured or is to stay as it is.
     */
    fun tinted(papers: List<IntArray?>, colour: List<Boolean>): List<Boolean> {
        val none = papers.map { false }
        val known = papers.filterNotNull().filter { it.size == 3 && it[0] > 0 }
        if (known.size < 24) return none
        val a = Num.median(known.map { it[1].toDouble() }.toDoubleArray()); val y = Num.median(known.map { it[2].toDouble() }.toDoubleArray())
        val usual = kotlin.math.hypot(a, y)
        val out = papers.mapIndexed { i, p -> !colour[i] && p != null && p.size == 3 && p[0] > 0 && kotlin.math.hypot(p[1] - a, p[2] - y) >= TINT_AWAY && kotlin.math.hypot(p[1].toDouble(), p[2].toDouble()) >= usual + TINT_MORE }
        return if (out.count { it } > max(4.0, 0.08 * known.size)) none else out
    }

    /**
     * Which pages of a book are colour pages: all of them in a book of colour pages, else those with clearly much colour
     * ([shares]). What the book is, is told by the colour within its pages ([within]): over the test books the middle page
     * of a book of print has at most 2 in 1000 of it, that of the one book of colour pages 10 in 1000. A book with records
     * made before that was measured (below 0) is told by its shares as it was, where a book of print came up to 8 in 1000.
     */
    fun kinds(shares: List<Double>, within: List<Double> = emptyList()): List<Boolean> {
        val measured = within.size == shares.size && within.all { it >= 0 }
        val colourBook = shares.isNotEmpty() && (if (measured) Num.median(within.toDoubleArray()) > 0.005 else Num.median(shares.toDoubleArray()) > 0.01)
        return shares.map { colourBook || it > 0.06 }
    }
}
