package shiroikuma.sosa.process

import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc

/**
 * A page that came into the book as it is — out of a PDF — and not through the camera: its picture is the page. Nothing is
 * looked for in it, flattened or cut; what it is, it says itself: print in black and white, a grey picture, or one in colour.
 */
object Given {
    /** What a given page is, kept as its [PageRecord.share]: below 0 it is a page of print, else a picture. */
    const val TEXT = -1.0; const val GREY = 0.0; const val COLOUR = 1.0

    /** A picture is in colour where its points are tinted this much in the mean (of 255) … */
    private const val TINT = 6.0
    /** … or where this share of them is clearly coloured: a stamp, a small figure. */
    private const val COLOURED = 40.0; private const val COLOURED_SHARE = 0.004
    /** A page of print in black and white has next to nothing between ink and paper: under this share of its points, which the smoothed rims of letters take up at most. */
    private const val BETWEEN = 0.06

    /** What the [picture] is: [TEXT], [GREY] or [COLOUR]. */
    fun kind(picture: Mat): Double = bag { b ->
        val grey = if (picture.channels() == 1) picture else {
            val parts = ArrayList<Mat>(); Core.split(picture, parts); parts.forEach { b.own(it) }
            val most = b.mat(); val least = b.mat()
            Core.max(parts[0], parts[1], most); Core.max(most, parts[2], most); Core.min(parts[0], parts[1], least); Core.min(least, parts[2], least)
            val tint = b.mat(); Core.subtract(most, least, tint)
            val strong = b.mat(); Imgproc.threshold(tint, strong, COLOURED, 255.0, Imgproc.THRESH_BINARY)
            if (Core.mean(tint).`val`[0] > TINT || Core.countNonZero(strong) > COLOURED_SHARE * tint.total()) return@bag COLOUR
            b.mat().also { Imgproc.cvtColor(picture, it, Imgproc.COLOR_BGR2GRAY) }
        }
        val between = b.mat(); Core.inRange(grey, Scalar(64.0), Scalar(191.0), between)
        if (Core.countNonZero(between) < BETWEEN * grey.total()) TEXT else GREY
    }
}
