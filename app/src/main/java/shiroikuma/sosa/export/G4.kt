package shiroikuma.sosa.export

/**
 * A black-and-white picture written the way of fax, CCITT Group 4 (ITU-T T.6): what a PDF takes as /CCITTFaxDecode with /K -1.
 * Every line is told by how it differs from the line above it — print changes little from line to line, so a page of text
 * comes to some tens of kilobytes, and nothing of it is lost.
 *
 * Pure Kotlin: nothing of Android, nothing of OpenCV.
 */
object G4 {
    /** Codes as a word: the length in the upper half, the bits in the lower. */
    private fun codes(s: String): IntArray = s.trim().split(Regex("\\s+")).map { (it.length shl 16) or it.toInt(2) }.toIntArray()

    /** Runs of white of 0 to 63 points. */
    private val WHITE = codes("""
        00110101 000111 0111 1000 1011 1100 1110 1111 10011 10100 00111 01000 001000 000011 110100 110101
        101010 101011 0100111 0001100 0001000 0010111 0000011 0000100 0101000 0101011 0010011 0100100 0011000 00000010 00000011 00011010
        00011011 00010010 00010011 00010100 00010101 00010110 00010111 00101000 00101001 00101010 00101011 00101100 00101101 00000100 00000101 00001010
        00001011 01010010 01010011 01010100 01010101 00100100 00100101 01011000 01011001 01011010 01011011 01001010 01001011 00110010 00110011 00110100""")

    /** Runs of white of 64, 128 … 1728 points, to be followed by one of 0 to 63. */
    private val WHITE_MORE = codes("""
        11011 10010 010111 0110111 00110110 00110111 01100100 01100101 01101000 01100111 011001100 011001101 011010010 011010011
        011010100 011010101 011010110 011010111 011011000 011011001 011011010 011011011 010011000 010011001 010011010 011000 010011011""")

    /** Runs of black of 0 to 63 points. */
    private val BLACK = codes("""
        0000110111 010 11 10 011 0011 0010 00011 000101 000100 0000100 0000101 0000111 00000100 00000111 000011000
        0000010111 0000011000 0000001000 00001100111 00001101000 00001101100 00000110111 00000101000 00000010111 00000011000 000011001010 000011001011 000011001100 000011001101 000001101000 000001101001
        000001101010 000001101011 000011010010 000011010011 000011010100 000011010101 000011010110 000011010111 000001101100 000001101101 000011011010 000011011011 000001010100 000001010101 000001010110 000001010111
        000001100100 000001100101 000001010010 000001010011 000000100100 000000110111 000000111000 000000100111 000000101000 000001011000 000001011001 000000101011 000000101100 000001011010 000001100110 000001100111""")

    /** Runs of black of 64, 128 … 1728 points. */
    private val BLACK_MORE = codes("""
        0000001111 000011001000 000011001001 000001011011 000000110011 000000110100 000000110101 0000001101100 0000001101101 0000001001010 0000001001011 0000001001100 0000001001101 0000001110010
        0000001110011 0000001110100 0000001110101 0000001110110 0000001110111 0000001010010 0000001010011 0000001010100 0000001010101 0000001011010 0000001011011 0000001100100 0000001100101""")

    /** Runs of 1792, 1856 … 2560 points, of either colour. */
    private val MORE = codes("""
        00000001000 00000001100 00000001101 000000010010 000000010011 000000010100 000000010101 000000010110 000000010111
        000000011100 000000011101 000000011110 000000011111""")

    private const val PASS = (4 shl 16) or 0b0001
    private const val ACROSS = (3 shl 16) or 0b001
    /** The next change lies 3, 2, 1 points to the left of the one above it, right under it, 1, 2, 3 points to the right. */
    private val UNDER = intArrayOf((7 shl 16) or 0b0000010, (6 shl 16) or 0b000010, (3 shl 16) or 0b010, (1 shl 16) or 0b1, (3 shl 16) or 0b011, (6 shl 16) or 0b000011, (7 shl 16) or 0b0000011)
    private const val END = (12 shl 16) or 1

    /** The bits written so far. */
    private class Bits(guess: Int) {
        var bytes = ByteArray(maxOf(guess, 64)); var n = 0
        private var hold = 0L; private var held = 0
        fun put(code: Int) {
            val len = code ushr 16
            hold = (hold shl len) or (code and 0xFFFF).toLong(); held += len
            while (held >= 8) {
                if (n == bytes.size) bytes = bytes.copyOf(n * 2)
                held -= 8; bytes[n++] = (hold ushr held).toByte()
            }
        }
        fun done(): ByteArray { if (held > 0) put(((8 - held) shl 16)); return bytes.copyOf(n) }
    }

    /** A run of [length] points of one colour. */
    private fun run(to: Bits, length: Int, white: Boolean) {
        var n = length
        while (n >= 2560) { to.put(MORE[12]); n -= 2560 }
        if (n >= 64) { val m = n / 64; to.put(if (m >= 28) MORE[m - 28] else (if (white) WHITE_MORE else BLACK_MORE)[m - 1]); n -= m * 64 }
        to.put((if (white) WHITE else BLACK)[n])
    }

    /**
     * The picture of [width] by [height] points in [points], one byte a point, line after line: below 128 is ink, the rest paper.
     */
    fun encode(points: ByteArray, width: Int, height: Int): ByteArray {
        require(points.size >= width * height) { "the picture is smaller than its size says" }
        val out = Bits(width * height / 64)
        // where a line changes its colour, from the left: at even places to ink, at odd ones back to paper; then the width, four times
        var above = IntArray(width + 4) { width }; var line = IntArray(width + 4)
        for (y in 0 until height) {
            var n = 0; var ink = false; val from = y * width
            for (x in 0 until width) if (((points[from + x].toInt() and 0xFF) < 128) != ink) { line[n++] = x; ink = !ink }
            line[n] = width; line[n + 1] = width; line[n + 2] = width; line[n + 3] = width
            var at = -1; var white = true; var next = 0; var up = 0
            while (at < width) {
                // above: the first change beyond where we stand that goes the way the next change of this line goes, and the one after it
                while (above[up] <= at && above[up] < width) up++
                val b = if ((up and 1) == (if (white) 0 else 1)) up else up + 1
                val b1 = above[b]; val b2 = above[b + 1]; val a1 = line[next]
                if (b2 < a1) { out.put(PASS); at = b2 }
                else if (a1 - b1 in -3..3) { out.put(UNDER[a1 - b1 + 3]); at = a1; white = !white; next++ }
                else {
                    val a2 = line[next + 1]
                    out.put(ACROSS); run(out, a1 - maxOf(at, 0), white); run(out, a2 - a1, !white)
                    at = a2; next += 2
                }
            }
            val t = above; above = line; line = t
        }
        out.put(END); out.put(END)
        return out.done()
    }

    /** For the next 13 bits of a run's code: its length in the upper half, the run in the lower; 0 where no code begins so. */
    private fun runs(ends: IntArray, more: IntArray): IntArray {
        val at = IntArray(8192)
        fun put(code: Int, run: Int) { val len = code ushr 16; val from = (code and 0xFFFF) shl (13 - len); for (i in 0 until (1 shl (13 - len))) at[from + i] = (len shl 16) or run }
        ends.forEachIndexed { i, c -> put(c, i) }; more.forEachIndexed { i, c -> put(c, 64 * (i + 1)) }; MORE.forEachIndexed { i, c -> put(c, 1792 + 64 * i) }
        return at
    }
    private val WHITE_AT by lazy { runs(WHITE, WHITE_MORE) }
    private val BLACK_AT by lazy { runs(BLACK, BLACK_MORE) }

    /**
     * The picture of [width] by [height] points that [data] holds in the way of [encode] — what a PDF calls /CCITTFaxDecode
     * with /K -1: one byte a point, 0 for ink and 255 for paper. Null where the data is not that, or breaks off.
     */
    fun decode(data: ByteArray, width: Int, height: Int): ByteArray? = runCatching {
        if (width <= 0 || height <= 0 || width.toLong() * height > 200_000_000L) return null
        val out = ByteArray(width * height) { 255.toByte() }
        var pos = 0L
        fun peek(n: Int): Int {
            val i = (pos ushr 3).toInt(); var v = 0L
            for (k in 0..3) v = (v shl 8) or (if (i + k < data.size) (data[i + k].toInt() and 0xFF).toLong() else 0L)
            return ((v ushr (32 - (pos and 7).toInt() - n)) and ((1L shl n) - 1)).toInt()
        }
        fun run(white: Boolean): Int {
            var all = 0
            while (true) {
                val e = (if (white) WHITE_AT else BLACK_AT)[peek(13)]
                if (e == 0) return -1
                pos += e ushr 16; all += e and 0xFFFF
                if ((e and 0xFFFF) < 64) return all
            }
        }
        var above = IntArray(width + 4) { width }; var line = IntArray(width + 4)
        for (y in 0 until height) {
            var n = 0; var at = -1; var white = true; var up = 0; val row = y * width
            fun ink(from: Int, to: Int) { if (to > from) java.util.Arrays.fill(out, row + from, row + to, 0.toByte()) }
            while (at < width) {
                while (above[up] <= at && above[up] < width) up++
                val b = if ((up and 1) == (if (white) 0 else 1)) up else up + 1
                val b1 = above[b]; val b2 = above[b + 1]; val from = maxOf(at, 0)
                val m = peek(7)
                // the change lies under the one above it, or up to three points beside it
                val beside = when {
                    m ushr 6 == 1 -> { pos += 1; 0 }
                    m ushr 4 == 0b011 -> { pos += 3; 1 }; m ushr 4 == 0b010 -> { pos += 3; -1 }
                    m ushr 1 == 0b000011 -> { pos += 6; 2 }; m ushr 1 == 0b000010 -> { pos += 6; -2 }
                    m == 0b0000011 -> { pos += 7; 3 }; m == 0b0000010 -> { pos += 7; -3 }
                    else -> Int.MIN_VALUE
                }
                if (beside != Int.MIN_VALUE) {
                    val a1 = b1 + beside
                    if (a1 < from || a1 > width) return null
                    if (!white) ink(from, a1)
                    if (a1 < width) line[n++] = a1
                    at = a1; white = !white
                } else if (m ushr 3 == 0b0001) {           // nothing changes up to the next change above
                    pos += 4
                    if (!white) ink(from, b2)
                    at = b2
                } else if (m ushr 4 == 0b001) {            // two runs told by their lengths
                    pos += 3
                    val r1 = run(white); val r2 = run(!white)
                    if (r1 < 0 || r2 < 0) return null
                    val a1 = from + r1; val a2 = a1 + r2
                    if (a2 > width) return null
                    if (white) ink(a1, a2) else ink(from, a1)
                    if (a1 < width) line[n++] = a1
                    if (a2 < width) line[n++] = a2
                    at = a2
                } else return null                         // the end before its time, or a way of telling that is not ours
            }
            line[n] = width; line[n + 1] = width; line[n + 2] = width; line[n + 3] = width
            val t = above; above = line; line = t
        }
        out
    }.getOrNull()
}
