package shiroikuma.sosa.process

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.pow

/**
 * What is set for the look of a page by hand ([Fix]): a fine turn, the weight of a text page's print, the tones of a colour
 * or grey page. The third pass applies it to the page's whole picture; the review shows the same on a small copy, through
 * the same functions — [scale] says how much smaller that copy is.
 */
object Look {
    /**
     * [m] turned about its middle by [tenths] of a degree, to the right above 0, in a picture of the same size. What comes in
     * from outside is paper: white on a text page (one channel, which stays black and white), the edge's own tone on a colour page.
     */
    fun tilted(m: Mat, tenths: Int): Mat {
        if (tenths == 0) return m
        val turn = Imgproc.getRotationMatrix2D(Point(m.cols() / 2.0, m.rows() / 2.0), -tenths / 10.0, 1.0)
        val out = Mat()
        try {
            if (m.channels() == 1) {
                Imgproc.warpAffine(m, out, turn, m.size(), Imgproc.INTER_LINEAR, Core.BORDER_CONSTANT, Scalar(255.0))
                Imgproc.threshold(out, out, 127.0, 255.0, Imgproc.THRESH_BINARY)
            } else Imgproc.warpAffine(m, out, turn, m.size(), Imgproc.INTER_CUBIC, Core.BORDER_REPLICATE, Scalar(0.0))
        } finally { turn.release() }
        return out
    }

    /**
     * A text page's print made heavier ([dark] above 0) or lighter, −100 to 100: the black-and-white picture is softened a
     * little and told apart anew at another level, which moves every edge of the print out or in by up to a point and a half.
     */
    fun text(page: Mat, dark: Int, scale: Double = 1.0): Mat {
        if (dark == 0) return page
        val soft = Mat(); val out = Mat()
        try {
            // softened only a little, so that a thin stroke keeps its middle: made lighter, print thins before it breaks
            Imgproc.GaussianBlur(page, soft, Size(0.0, 0.0), (0.8 * scale).coerceAtLeast(0.35))
            Imgproc.threshold(soft, out, 127.0 + dark * (if (dark > 0) 1.2 else 0.65), 255.0, Imgproc.THRESH_BINARY)
        } finally { soft.release() }
        return out
    }

    /** The paper's tone in a colour picture, blue, green, red: what nearly all of the picture is darker than. Read on a small copy. */
    fun paper(m: Mat): DoubleArray {
        val small = Mat()
        try {
            val k = 320.0 / maxOf(m.cols(), m.rows(), 320)
            Imgproc.resize(m, small, Size(maxOf(1.0, m.cols() * k), maxOf(1.0, m.rows() * k)), 0.0, 0.0, Imgproc.INTER_AREA)
            val n = small.rows() * small.cols(); val bytes = ByteArray(n * 3); small.get(0, 0, bytes)
            return DoubleArray(3) { c ->
                val counts = IntArray(256); for (i in 0 until n) counts[bytes[i * 3 + c].toInt() and 255]++
                var seen = 0; var v = 255
                while (v > 0) { seen += counts[v]; if (seen >= n * 0.10) break; v-- }
                v.toDouble().coerceAtLeast(64.0)
            }
        } finally { small.release() }
    }

    /**
     * The tones of a colour page (three channels) set by hand, each −100 to 100 and 0 for as it is: [bright] lifts or lowers
     * all of it, [contrast] spreads the tones about the middle or draws them together, [sat] makes the colours stronger or
     * paler; [paper], 0 to 100, lifts the paper's tone ([paperTone], from [paper]) towards white, which takes its tint away
     * too. All of it is one step per point of the picture. With [grey] the result has one channel.
     */
    fun colour(m: Mat, bright: Int, contrast: Int, sat: Int, paper: Int, grey: Boolean, paperTone: DoubleArray? = null): Mat {
        val plain = bright == 0 && contrast == 0 && sat == 0 && paper == 0
        if (plain && !grey) return m
        val toned = if (plain) m else {
            val tone = paperTone ?: if (paper > 0) paper(m) else doubleArrayOf(255.0, 255.0, 255.0)
            val gain = DoubleArray(3) { 1 + paper / 100.0 * ((255.0 / tone[it]).coerceAtMost(2.5) - 1) }
            val k = 2.0.pow(contrast / 100.0); val lift = 128 - 128 * k + bright * 0.8
            val s = 1 + sat / 100.0; val w = doubleArrayOf(0.114, 0.587, 0.299)
            // out = S · (k · gain · in + lift), S drawing every channel towards the grey of the three or away from it
            val step = Mat(3, 4, CvType.CV_64F)
            for (r in 0 until 3) { for (c in 0 until 3) step.put(r, c, ((if (r == c) s else 0.0) + (1 - s) * w[c]) * k * gain[c]); step.put(r, 3, lift) }
            val out = Mat()
            try { Core.transform(m, out, step) } finally { step.release() }
            out
        }
        if (!grey) return toned
        val one = Mat()
        try { Imgproc.cvtColor(toned, one, Imgproc.COLOR_BGR2GRAY) } finally { if (toned !== m) toned.release() }
        return one
    }
}
