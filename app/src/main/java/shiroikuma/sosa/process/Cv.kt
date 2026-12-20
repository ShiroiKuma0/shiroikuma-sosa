package shiroikuma.sosa.process

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

/** Holds the pictures made on the way, and gives their memory back when the work is done: it lies outside the Java heap. */
class Bag {
    private val all = ArrayList<Mat>()
    fun <T : Mat> own(m: T): T { all.add(m); return m }
    fun mat(): Mat = own(Mat())
    fun release() { all.forEach { it.release() }; all.clear() }
}

inline fun <R> bag(block: (Bag) -> R): R {
    val b = Bag()
    try { return block(b) } finally { b.release() }
}

/** A grey picture read out for quick access. */
class Gray(val w: Int, val h: Int, val d: ByteArray) {
    fun at(y: Int, x: Int): Int = d[y * w + x].toInt() and 255

    companion object {
        fun of(m: Mat): Gray = Gray(m.cols(), m.rows(), ByteArray(m.cols() * m.rows()).also { m.get(0, 0, it) })
    }
}

/**
 * Values over the columns [x0, x0 + w) of a picture [full] columns wide. A position beyond the picture
 * counts as its nearest column, as it did in the prototype; one beyond the part held, as that part's.
 */
class Plane(val x0: Int, val w: Int, val h: Int, val full: Int, val d: FloatArray) {
    fun at(y: Int, x: Int): Float {
        val c = (if (x < 0) 0 else if (x >= full) full - 1 else x) - x0
        return d[y * w + (if (c < 0) 0 else if (c >= w) w - 1 else c)]
    }
}

/** A plane of value(y, x), each point then the mean over nine rows (a box 1 wide and 9 high, mirrored at the ends). */
inline fun plane(c0: Int, c1: Int, h: Int, full: Int, value: (Int, Int) -> Float): Plane {
    val w = c1 - c0
    val d = FloatArray(w * h)
    val col = FloatArray(h)
    for (x in c0 until c1) {
        for (y in 0 until h) col[y] = value(y, x)
        for (y in 0 until h) {
            var s = 0f
            for (dy in -4..4) {
                var yy = y + dy
                if (yy < 0) yy = -yy
                if (yy >= h) yy = 2 * h - 2 - yy
                s += col[yy.coerceIn(0, h - 1)]
            }
            d[y * w + x - c0] = s / 9f
        }
    }
    return Plane(c0, w, h, full, d)
}

object Cv {
    /** The largest piece of a mask with its holes closed, as 0 and 255. */
    fun filled(mask: Mat): Mat = bag { b ->
        val bin = b.mat()
        Imgproc.threshold(mask, bin, 127.0, 255.0, Imgproc.THRESH_BINARY)
        val cs = ArrayList<MatOfPoint>()
        Imgproc.findContours(bin, cs, b.mat(), Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
        val out = Mat.zeros(mask.size(), CvType.CV_8UC1)
        cs.maxByOrNull { Imgproc.contourArea(it) }?.let { Imgproc.drawContours(out, listOf(it), -1, Scalar(255.0), -1) }
        cs.forEach { it.release() }
        out
    }

    fun ellipse(size: Int): Mat = Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, Size(size.toDouble(), size.toDouble()))

    /** A row of numbers smoothed by a Gaussian of the width [sigma]. */
    fun blurRow(v: FloatArray, sigma: Double): FloatArray = bag { b ->
        val m = b.own(Mat(1, v.size, CvType.CV_32F)); m.put(0, 0, v)
        Imgproc.GaussianBlur(m, m, Size(0.0, 0.0), sigma)
        FloatArray(v.size).also { m.get(0, 0, it) }
    }

    /** A count for each value 0…255 of a one-channel picture, where [mask] is set. */
    fun histogram(channel: Mat, mask: Mat): IntArray = bag { b ->
        val h = b.mat()
        Imgproc.calcHist(listOf(channel), org.opencv.core.MatOfInt(0), mask, h, org.opencv.core.MatOfInt(256), org.opencv.core.MatOfFloat(0f, 256f))
        val f = FloatArray(256); h.get(0, 0, f)
        IntArray(256) { f[it].toInt() }
    }

    /** [mask] (0 and 255) widened by [by] points all round — through the distances, which costs the same at any width, where a round kernel of that width costs many times more. */
    fun grown(mask: Mat, by: Int): Mat = bag { b ->
        val inv = b.mat(); Core.bitwise_not(mask, inv)
        val far = b.mat(); Imgproc.distanceTransform(inv, far, Imgproc.DIST_L2, 3)
        val out = Mat(); Imgproc.threshold(far, out, by.toDouble(), 255.0, Imgproc.THRESH_BINARY_INV); out.convertTo(out, CvType.CV_8U)
        out
    }

    /** The parts numbered [ids] of a labelled picture, as 0 and 255; [stats] are those of the labelling. */
    fun parts(labels: Mat, stats: Mat, ids: Collection<Int>): Mat = bag { b ->
        val out = Mat.zeros(labels.size(), CvType.CV_8UC1)
        val row = IntArray(5)
        for (i in ids) {
            stats.get(i, 0, row)
            val r = org.opencv.core.Rect(row[0], row[1], row[2], row[3])
            val eq = b.mat()
            Core.compare(labels.submat(r), Scalar(i.toDouble()), eq, Core.CMP_EQ)
            out.submat(r).setTo(Scalar(255.0), eq)
        }
        out
    }
}
