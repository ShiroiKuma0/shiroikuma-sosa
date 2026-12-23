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
     * Which measure a figure of [edge] was taken with. A shot whose figure is of an older one is measured anew
     * (`Shot.edgeBy`): 1 took the paper's level in a square from its brightest point, 2 leaves the specks out, 3 judges
     * print only and gives no verdict on a picture.
     */
    const val EDGE_BY = 3

    /** How far from paper the ink of a stroke lies at most, in points: what is dark further in is an area, not a stroke ([edge]). */
    private const val STROKE = 3
    /** The share of a square's dark points that must lie in strokes for the square to hold print ([edge]). */
    private const val STROKES = 0.8
    /** The share of the squares with a step from dark to light that must hold print for the picture to be judged at all ([edge]). */
    private const val PRINT = 0.8

    /** The side of the square a bright spot must fill to count as paper in [edge]: what is smaller is a speck of the paper's texture. */
    private const val SPECK = 5

    /** Brings the figure of the second measure to the scale of the first, so that one limit (0.32) holds for the figures of both. */
    private const val SCALE = 0.32 / 0.26

    /**
     * How steep the edges of the print are: the brightness step between neighbouring points, as a share of
     * the whole step from paper to ink around it. Unlike [laplacianVariance] the figure does not grow with
     * the amount of print, so one limit holds for a full page and for a page of three lines: sharp print
     * comes to 0.35 and above, blurred print stays at 0.29 and under (the test books and 白い熊's book of
     * 2026-12-23; the limit is 0.32). [luma] holds [width] × [height] brightness
     * values at about half the camera's resolution. The picture is laid out in squares of [block] points;
     * only squares that hold both paper and ink count, and the figure is taken near the top of what they
     * give (the 90th of a hundred), so that a page blurred in one half still shows its sharp half.
     *
     * The paper's level in a square is its brightest spot of [SPECK] points a side, never its brightest point:
     * on a paper with a texture — a cover, a flap, mottled coloured stock — the brightest point is a speck far
     * above the paper around the print, the step came out too large and sharp print too soft. The first
     * measure told every take of four sharp pages on orange paper as blurred (0.24 to 0.30; 白い熊, 2026-12-23).
     * A share of the square's points instead of the spot would not do: blur spreads the ink, and the share
     * falls with it.
     *
     * Only print is judged. A square holds print where its dark points are strokes — nearly all of them within
     * [STROKE] points of paper — and are not the larger part of it; the figure is taken from such squares alone.
     * Where fewer than [PRINT] of the squares with a step hold print, the picture is a picture — a drawing, a
     * photograph, a cover — and gets no verdict ([NO_PRINT]): its soft shades are no blur. A spread of a grey
     * drawing was told as blurred at eight takes (0.26 to 0.31; 白い熊, 2026-12-23). Over the test books blurred
     * print keeps 0.93 and more of its squares, ordinary pages 0.84 and more, pictures and covers 0.78 and less.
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
        // the darkest point of every spot of SPECK points a side: along the rows first, then down the columns
        val reach = SPECK / 2
        val along = IntArray(w * h)
        for (y in 0 until h) { val row = y * width; for (x in 0 until w) { var low = 255; for (i in maxOf(0, x - reach)..minOf(w - 1, x + reach)) { val v = luma[row + i]; if (v < low) low = v }; along[y * w + x] = low } }
        val spot = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) { var low = 255; for (i in maxOf(0, y - reach)..minOf(h - 1, y + reach)) { val v = along[i * w + x]; if (v < low) low = v }; spot[y * w + x] = low }
        // every square's ink and paper level; a point is dark where it lies under the middle of the two
        val bw = w / block; val bh = h / block
        val lows = IntArray(bw * bh); val steps = IntArray(bw * bh)
        val light = ByteArray(w * h)
        for (by in 0 until bh) for (bx in 0 until bw) {
            var low = 255
            var high = 0
            for (y in by * block until (by + 1) * block) { val row = y * width; for (x in bx * block until (bx + 1) * block) { val v = luma[row + x]; if (v < low) low = v; val p = spot[y * w + x]; if (p > high) high = p } }
            lows[by * bw + bx] = low; steps[by * bw + bx] = high - low
            for (y in by * block until (by + 1) * block) { val row = y * width; for (x in bx * block until (bx + 1) * block) if (luma[row + x] * 2 >= high + low) light[y * w + x] = 1 }
        }
        // where paper is near: within STROKE points of a light point, along the rows first, then down the columns
        val beside = ByteArray(w * h)
        for (y in 0 until h) for (x in 0 until w) { var any = 0; for (i in maxOf(0, x - STROKE)..minOf(w - 1, x + STROKE)) if (light[y * w + i].toInt() != 0) { any = 1; break }; beside[y * w + x] = any.toByte() }
        val near = ByteArray(w * h)
        for (y in 0 until h) for (x in 0 until w) { var any = 0; for (i in maxOf(0, y - STROKE)..minOf(h - 1, y + STROKE)) if (beside[i * w + x].toInt() != 0) { any = 1; break }; near[y * w + x] = any.toByte() }
        val bins = IntArray(1001)
        var counted = 0
        var withStep = 0
        var withPrint = 0
        for (by in 0 until bh) for (bx in 0 until bw) {
            val step = steps[by * bw + bx]
            if (step <= limit) continue
            withStep++
            var dark = 0; var strokes = 0
            for (y in by * block until (by + 1) * block) for (x in bx * block until (bx + 1) * block) if (light[y * w + x].toInt() == 0) { dark++; if (near[y * w + x].toInt() != 0) strokes++ }
            if (dark == 0 || strokes < STROKES * dark || dark > block * block / 2) continue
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
        if (withPrint < PRINT * withStep) return NO_PRINT
        if (withStep < 0.02 * (w / block) * (h / block) || counted == 0) return NO_PRINT
        var sum = 0
        for (i in 0..1000) { sum += bins[i]; if (sum >= counted * 0.90) return minOf(1.0, i / 1000.0 * SCALE) }
        return 1.0
    }

    /** The brightness of packed ARGB pixels, 0 to 255. */
    fun luma(argb: IntArray): IntArray = IntArray(argb.size) { i ->
        val p = argb[i]
        (((p shr 16) and 0xFF) * 77 + ((p shr 8) and 0xFF) * 150 + (p and 0xFF) * 29) shr 8
    }
}
