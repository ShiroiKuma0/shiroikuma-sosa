package shiroikuma.sosa.process

/**
 * How sharp a picture is: the variance of the Laplacian of its brightness. A sharp page of text
 * has strong edges and a high figure; a blurred one a low figure. The figure depends on what is
 * shown, so shots are compared within one book, not against a fixed limit.
 */
object Sharpness {
    /**
     * [luma] holds [width] × [height] brightness values, row by row. Only the middle is measured —
     * the share [middle] of each side — so that the table around the book does not count.
     */
    fun laplacianVariance(luma: IntArray, width: Int, height: Int, middle: Double = 0.7): Double {
        if (width < 3 || height < 3 || luma.size < width * height) return 0.0
        val x0 = maxOf(1, ((1 - middle) / 2 * width).toInt())
        val x1 = minOf(width - 1, width - x0)
        val y0 = maxOf(1, ((1 - middle) / 2 * height).toInt())
        val y1 = minOf(height - 1, height - y0)
        var sum = 0.0
        var squares = 0.0
        var n = 0
        for (y in y0 until y1) {
            val row = y * width
            for (x in x0 until x1) {
                val i = row + x
                val v = (luma[i - width] + luma[i + width] + luma[i - 1] + luma[i + 1] - 4 * luma[i]).toDouble()
                sum += v
                squares += v * v
                n++
            }
        }
        if (n == 0) return 0.0
        val mean = sum / n
        return squares / n - mean * mean
    }

    /** A shot with this share of [burnt] or more is burnt out: good shots stay under 0.15, the burnt-out book of 2026-12-20 had 0.82 and more. */
    const val BURNT = 0.30

    /**
     * How much of the picture's middle (a quarter in from every side) is burnt out: the share of its points
     * that stand at the limit in any colour. [argb] holds [width] × [height] points. Paper so bright has lost
     * its print and its tint — a shot taken with an exposure that was measured on something darker.
     */
    fun burnt(argb: IntArray, width: Int, height: Int): Double {
        if (width < 4 || height < 4 || argb.size < width * height) return 0.0
        var at = 0
        var n = 0
        for (y in height / 4 until height - height / 4) {
            val row = y * width
            for (x in width / 4 until width - width / 4) {
                val p = argb[row + x]
                if (maxOf((p shr 16) and 255, (p shr 8) and 255, p and 255) >= 250) at++
                n++
            }
        }
        return if (n == 0) 0.0 else at.toDouble() / n
    }

    /** What [edge] gives for a picture with too little print to judge: neither sharp nor blurred. */
    const val NO_PRINT = -2.0

    /**
     * How steep the edges of the print are: the brightness step between neighbouring points, as a share of
     * the whole step from paper to ink around it. Unlike [laplacianVariance] the figure does not grow with
     * the amount of print, so one limit holds for a full page and for a page of three lines: sharp print
     * comes to 0.34 and above, soft print stays at 0.31 and under (four books of 2026-12-20; the limit is 0.32). [luma] holds [width] × [height] brightness
     * values at about half the camera's resolution. The picture is laid out in squares of [block] points;
     * only squares that hold both paper and ink count, and the figure is taken near the top of what they
     * give (the 95th of a hundred), so that a page blurred in one half still shows its sharp half.
     */
    fun edge(luma: IntArray, width: Int, height: Int, block: Int = 16): Double {
        val w = width - width % block
        val h = height - height % block
        if (w < block * 4 || h < block * 4 || luma.size < width * height) return NO_PRINT
        val histogram = IntArray(256)
        for (y in 0 until h) { val row = y * width; for (x in 0 until w) histogram[luma[row + x].coerceIn(0, 255)]++ }
        val n = w * h
        fun level(share: Double): Int { var sum = 0; var i = 0; while (i < 255 && sum + histogram[i] < n * share) { sum += histogram[i]; i++ }; return i }
        val range = level(0.95) - level(0.005)
        if (range < 24) return NO_PRINT
        val limit = 0.4 * range
        val bins = IntArray(1001)
        var counted = 0
        var withPrint = 0
        for (by in 0 until h / block) for (bx in 0 until w / block) {
            var low = 255
            var high = 0
            for (y in by * block until (by + 1) * block) { val row = y * width; for (x in bx * block until (bx + 1) * block) { val v = luma[row + x]; if (v < low) low = v; if (v > high) high = v } }
            val step = high - low
            if (step <= limit) continue
            withPrint++
            for (y in by * block until (by + 1) * block) {
                val row = y * width
                for (x in bx * block until (bx + 1) * block) {
                    val across = if (x in 1 until w - 1) Math.abs(luma[row + x + 1] - luma[row + x - 1]) else 0
                    val down = if (y in 1 until h - 1) Math.abs(luma[row + width + x] - luma[row - width + x]) else 0
                    bins[minOf(1000, maxOf(across, down) * 500 / step)]++
                    counted++
                }
            }
        }
        if (withPrint < 0.02 * (w / block) * (h / block)) return NO_PRINT
        var sum = 0
        for (i in 0..1000) { sum += bins[i]; if (sum >= counted * 0.95) return i / 1000.0 }
        return 1.0
    }

    /** The brightness of packed ARGB pixels, 0 to 255. */
    fun luma(argb: IntArray): IntArray = IntArray(argb.size) { i ->
        val p = argb[i]
        (((p shr 16) and 0xFF) * 77 + ((p shr 8) and 0xFF) * 150 + (p and 0xFF) * 29) shr 8
    }
}
