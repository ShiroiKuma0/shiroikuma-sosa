package shiroikuma.sosa.export

import java.io.OutputStream
import java.util.Locale

/**
 * A line of a page's text for the text layer: it runs from ([ax], [ay]) to ([bx], [by]) along its lower edge — for a
 * line that runs downwards its left edge — and is [high] broad; all in the page's points, measured from the upper left.
 */
class Words(val ax: Double, val ay: Double, val bx: Double, val by: Double, val high: Double, val text: String) {
    companion object {
        private val LINE = Regex("^/F1 (\\S+) Tf (\\S+) (\\S+) \\S+ \\S+ (\\S+) (\\S+) Tm (\\S+) Tz <((?:[0-9A-F]{4})+)> Tj$")
        /** A line's direction in hundredths of a degree, counted as PDF counts: against the clock, from the right. */
        internal fun turn(dx: Double, dy: Double): Long = Math.round(Math.toDegrees(Math.atan2(dy, dx)) * 100)

        /**
         * The lines of a page's text layer, read back from the page's [content] as [Pdf] writes it; [high] is the page's
         * height in points. Null where the content is not of this writer's making — nothing is guessed about another's.
         * What is read here, written again, gives the same content to the letter: [Pdf] writes every line from its size,
         * its direction in hundredths of a degree, its place and its stretch, each rounded as it stands in the file.
         */
        fun read(content: String, high: Double): List<Words>? {
            val rows = content.trim().split('\n')
            if (rows.size < 4 || !rows[0].endsWith("cm /Im0 Do Q") || rows[1] != "BT 3 Tr" || rows.last() != "ET") return null
            return rows.subList(2, rows.size - 1).map { row ->
                val m = LINE.matchEntire(row) ?: return null
                val n = m.groupValues.drop(1).take(6).map { it.toDoubleOrNull() ?: return null }
                val size = n[0]; val angle = Math.toRadians(turn(n[1], n[2]) / 100.0); val dx = Math.cos(angle); val dy = Math.sin(angle)
                val hex = m.groupValues[7]; val text = String(ByteArray(hex.length / 2) { hex.substring(2 * it, 2 * it + 2).toInt(16).toByte() }, Charsets.UTF_16BE)
                val lift = 0.2 * size; val ax = n[3] + dy * lift; val ay = high - n[4] + dx * lift
                val len = n[5] * text.length * 0.5 * size / 100
                Words(ax, ay, ax + dx * len, ay - dy * len, size, text)
            }
        }
    }
}

/**
 * A PDF of pictures, one a page, written straight through to [out]: a page of print as a fax picture ([bilevel], see [G4]),
 * any other as a JPEG ([jpeg]). Nothing is kept in memory but where each part begins, so a book of any length is written
 * with the room one page takes. [close] writes the list of the pages and ends the file; it does not close [out].
 *
 * [date] is the moment of writing as PDF spells it, `D:20261220143600`; [rightToLeft] says that the book is read from the
 * right — a reader that shows two pages side by side then puts them the right way round.
 *
 * A page can carry its text ([Words]) over the picture, not drawn: what a reader finds, marks and copies.
 *
 * [sides] says which pages face each other, one letter a page in the order of the pages: `L` a left page, `R` a right
 * page, `S` a page that stands alone. It goes into the description as `/SKSides` ([SIDES]) — where 白い熊 書籍閲覧 reads it,
 * to show an `L` and the `R` right behind it side by side —, and only where it names every page written and nothing else.
 *
 * Pure Kotlin: nothing of Android, nothing of OpenCV.
 */
class Pdf(private val out: OutputStream, private val title: String, private val author: String, private val producer: String, private val date: String, private val rightToLeft: Boolean = false, private val tags: Tags = Tags(), private val sides: String = "") {
    private var at = 0L
    /** Where each object begins; the first three are kept for the catalogue, the list of pages and the description. */
    private val begins = arrayListOf(0L, 0L, 0L)
    private val pages = ArrayList<Int>()

    init { put("%PDF-1.4\n"); put(byteArrayOf('%'.code.toByte(), 0xE2.toByte(), 0xE3.toByte(), 0xCF.toByte(), 0xD3.toByte(), '\n'.code.toByte())) }

    private fun put(bytes: ByteArray) { out.write(bytes); at += bytes.size }
    private fun put(text: String) = put(text.toByteArray(Charsets.ISO_8859_1))

    /** A new object with [body], and [stream] behind it where it has one; its number. */
    private fun thing(body: String, stream: ByteArray? = null, number: Int = begins.size + 1): Int {
        if (number > begins.size) begins.add(at) else begins[number - 1] = at
        put("$number 0 obj\n")
        if (stream == null) put("<< $body >>\nendobj\n")
        else { put("<< $body /Length ${stream.size} >>\nstream\n"); put(stream); put("\nendstream\nendobj\n") }
        return number
    }

    private fun num(v: Double) = String.format(Locale.ROOT, "%.2f", v)

    /** Text as PDF takes any writing: UTF-16 in hexadecimal, behind its mark. */
    private fun text(s: String) = "<FEFF" + s.toByteArray(Charsets.UTF_16BE).joinToString("") { String.format(Locale.ROOT, "%02X", it.toInt() and 0xFF) } + ">"

    private fun page(picture: Int, wide: Double, high: Double, words: List<Words>) {
        fun round(v: Double) = Math.round(v * 100) / 100.0
        val picked = words.filter { it.text.isNotBlank() && round(it.high) > 0 && Math.hypot(it.bx - it.ax, it.by - it.ay) > 0 }
        if (picked.isEmpty()) {
            val draw = thing("", "q ${num(wide)} 0 0 ${num(high)} 0 0 cm /Im0 Do Q".toByteArray(Charsets.ISO_8859_1))
            pages.add(thing("/Type /Page /Parent 2 0 R /MediaBox [0 0 ${num(wide)} ${num(high)}] /Resources << /XObject << /Im0 $picture 0 R >> >> /Contents $draw 0 R"))
            return
        }
        // The text lies over the picture and is not drawn (rendering mode 3): each line along its own lower edge, drawn out to its length.
        // Everything is worked out from the numbers as they stand in the file — the size in hundredths of a point, the direction in
        // hundredths of a degree —, so that a file taken in and written again says the same to the letter ([Words.read]).
        val b = StringBuilder("q ${num(wide)} 0 0 ${num(high)} 0 0 cm /Im0 Do Q\nBT 3 Tr\n")
        for (w in picked) {
            val size = round(w.high); val len = Math.hypot(w.bx - w.ax, w.by - w.ay)
            val angle = Math.toRadians(Words.turn(w.bx - w.ax, -(w.by - w.ay)) / 100.0); val dx = Math.cos(angle); val dy = Math.sin(angle)
            val lift = 0.2 * size; val ox = w.ax - dy * lift; val oy = high - w.ay + dx * lift
            val units = w.text.length          // one glyph of half the size's breadth for every UTF-16 unit
            b.append("/F1 ${num(size)} Tf ${fine(dx)} ${fine(dy)} ${fine(-dy)} ${fine(dx)} ${num(ox)} ${num(oy)} Tm ${num(100 * len / (units * 0.5 * size))} Tz ${hex(w.text)} Tj\n")
        }
        b.append("ET")
        val draw = thing("/Filter /FlateDecode", deflated(b.toString().toByteArray(Charsets.ISO_8859_1)))
        pages.add(thing("/Type /Page /Parent 2 0 R /MediaBox [0 0 ${num(wide)} ${num(high)}] /Resources << /XObject << /Im0 $picture 0 R >> /Font << /F1 ${font()} 0 R >> >> /Contents $draw 0 R"))
    }

    private fun fine(v: Double) = String.format(Locale.ROOT, "%.5f", v)
    private fun hex(s: String) = "<" + s.toByteArray(Charsets.UTF_16BE).joinToString("") { String.format(Locale.ROOT, "%02X", it.toInt() and 0xFF) } + ">"
    private fun deflated(bytes: ByteArray): ByteArray {
        val d = java.util.zip.Deflater(9); d.setInput(bytes); d.finish()
        val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(8192)
        while (!d.finished()) out.write(buf, 0, d.deflate(buf))
        d.end(); return out.toByteArray()
    }

    private var fontAt = 0
    /**
     * The font of the text layer, written once: a font of one empty glyph for every character there is — the text is
     * never drawn, it only has to be found, marked and copied. A character's code is its UTF-16 unit, and the font's
     * table says so back ("ToUnicode"). The font file is Tesseract's "GlyphLessFont" (Apache-2.0; see licenses/NOTICE.txt).
     */
    private fun font(): Int {
        if (fontAt != 0) return fontAt
        val file = java.util.Base64.getDecoder().decode(GLYPHLESS)
        val data = thing("/Length1 ${file.size}", file)
        val about = thing("/Type /FontDescriptor /FontName /GlyphLessFont /Flags 5 /FontBBox [0 0 500 1000] /ItalicAngle 0 /Ascent 1000 /Descent 0 /CapHeight 1000 /StemV 80 /FontFile2 $data 0 R")
        val map = thing("/Filter /FlateDecode", deflated(ByteArray(2 * 65536) { if (it % 2 == 1) 1 else 0 }))          // every character is glyph 1
        val inner = thing("/Type /Font /Subtype /CIDFontType2 /BaseFont /GlyphLessFont /CIDSystemInfo << /Registry (Adobe) /Ordering (Identity) /Supplement 0 >> /FontDescriptor $about 0 R /CIDToGIDMap $map 0 R /DW 500")
        val back = thing("", ("/CIDInit /ProcSet findresource begin\n12 dict begin\nbegincmap\n/CIDSystemInfo << /Registry (Adobe) /Ordering (UCS) /Supplement 0 >> def\n/CMapName /Adobe-Identity-UCS def\n/CMapType 2 def\n" +
            "1 begincodespacerange\n<0000> <FFFF>\nendcodespacerange\n1 beginbfrange\n<0000> <FFFF> <0000>\nendbfrange\nendcmap\nCMapName currentdict /CMap defineresource pop\nend\nend\n").toByteArray(Charsets.ISO_8859_1))
        fontAt = thing("/Type /Font /Subtype /Type0 /BaseFont /GlyphLessFont /Encoding /Identity-H /DescendantFonts [$inner 0 R] /ToUnicode $back 0 R")
        return fontAt
    }

    /** A page of [wide] by [high] points (1/72 inch) that is the black-and-white picture [g4] of [width] by [height] points, as [G4] writes it. */
    fun bilevel(width: Int, height: Int, g4: ByteArray, wide: Double, high: Double, words: List<Words> = emptyList()) =
        page(thing("/Type /XObject /Subtype /Image /Width $width /Height $height /ColorSpace /DeviceGray /BitsPerComponent 1 /Filter /CCITTFaxDecode /DecodeParms << /K -1 /Columns $width /Rows $height >>", g4), wide, high, words)

    /** A page of [wide] by [high] points that is the JPEG [data] of [width] by [height] points, in grey ([grey]) or in colour. */
    fun jpeg(width: Int, height: Int, grey: Boolean, data: ByteArray, wide: Double, high: Double, words: List<Words> = emptyList()) =
        page(thing("/Type /XObject /Subtype /Image /Width $width /Height $height /ColorSpace ${if (grey) "/DeviceGray" else "/DeviceRGB"} /BitsPerComponent 8 /Filter /DCTDecode", data), wide, high, words)

    /** The pages written so far. */
    val count: Int get() = pages.size

    /** Ends the file; the bytes it has in all. */
    fun close(): Long {
        // what the book says of itself, as a library reads it: the block of XMP, and the plain fields below
        val about = thing("/Type /Metadata /Subtype /XML", Xmp.write(tags.copy(title = title, author = author)))
        thing("/Type /Catalog /Pages 2 0 R /Metadata $about 0 R" + if (rightToLeft) " /ViewerPreferences << /Direction /R2L >>" else "", number = 1)
        thing("/Type /Pages /Count ${pages.size} /Kids [${pages.joinToString(" ") { "$it 0 R" }}]", number = 2)
        thing("/Title ${text(title)}" + (if (author.isNotBlank()) " /Author ${text(author)}" else "") + (if (tags.each.isNotEmpty()) " /Keywords ${text(tags.each.joinToString(", "))}" else "") + " /Producer ${text(producer)} /CreationDate ($date)" +
            (if (sides.length == pages.size && sides.isNotEmpty() && sides.all { it in "SLR" }) " /$SIDES ($sides)" else ""), number = 3)
        val list = at
        put("xref\n0 ${begins.size + 1}\n0000000000 65535 f \n")
        for (b in begins) put(String.format(Locale.ROOT, "%010d 00000 n \n", b))
        put("trailer\n<< /Size ${begins.size + 1} /Root 1 0 R /Info 3 0 R >>\nstartxref\n$list\n%%EOF\n")
        out.flush()
        return at
    }

    companion object {
        /** The name under which the pages' sides stand in the file's description. */
        const val SIDES = "SKSides"
        /** Tesseract's "GlyphLessFont", 572 bytes: a TrueType font whose one glyph is empty. */
        private const val GLYPHLESS = "AAEAAAAKAIAAAwAgT1MvMlbeyJQAAAEoAAAAYGNtYXAACgA0AAABkAAAAB5nbHlmFSJBJAAAAbgAAAAYaGVhZAt48WUAAACsAAAANmhoZWEMAgQCAAAA5AAAACRobXR4BAAAAAAAAYgAAAAIbG9jYQAMAAAAAAGwAAAABm1heHAABAAFAAABCAAAACBuYW1l8usW2gAAAdAAAABLcG9zdAABAAEAAAIcAAAAIAABAAAAAQAAsJRxEF8PPPUEBwgAAAAAAM+a/G4AAAAA1MOn8gAAAAAEAAgAAAAAEAACAAAAAAAAAAEAAAgA//8AAAQAAAAAAAQAAAEAAAAAAAAAAAAAAAAAAAACAAEAAAACAAQAAQAAAAAAAQAAAAAAAAAAAAAAAAAAAAAAAwAAAZAABQAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAUAAQABAAAAAAAAAAAAAAAAAAAAAAAAAAAAR09PRwBAAAAAAAAB//8AAAABAAGAAAAAAAAAAAAAAAAAAAABAAAAAAAABAAAAAAAAAIAAQAAAAAAFAADAAAAAAAUAAYACgAAAAAAAAAAAAAAAAAMAAAAAQAAAAAEAAgAAAMAADEhESEEAPwACAAAAAADACoAAAADAAAABQAWAAAAAQAAAAAABQALABYAAwABBAkABQAWAAAAVgBlAHIAcwBpAG8AbgAgADEALgAwVmVyc2lvbiAxLjAAAAEAAAAAAAAAAAAAAAAAAQAAAAAAAAAAAAAAAAAAAAA="
    }
}
