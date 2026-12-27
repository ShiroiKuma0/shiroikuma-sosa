package shiroikuma.sosa.export

import java.io.File
import java.io.RandomAccessFile

/**
 * A look into a PDF without reading it as a whole: the pictures it holds and the pages' sizes, in the order the file has
 * them, and its title and author. A scanned book is a file of one picture a page; this says how large those pictures are,
 * so that a page can be taken out at the picture's own size — and where a picture is a JPEG, where its bytes lie.
 *
 * Only what stands in the file in plain sight is found — which the head of every picture does, also in a file whose other
 * parts are packed. What is found is a hint, never the truth about the file: whoever uses it checks it against the page.
 *
 * Pure Kotlin: nothing of Android, nothing of OpenCV.
 */
object PdfPeek {
    /**
     * A picture: its size in points, whether it is a JPEG that can be taken as it is ([jpeg]) or a black-and-white picture in the
     * way of fax that [G4] reads ([fax]), and where its [length] bytes begin ([at]; below 0 where that is not known).
     */
    class Image(val number: Int, val width: Int, val height: Int, val jpeg: Boolean, val at: Long, val length: Long, val fax: Boolean = false)

    class Found(val images: List<Image>, /** Width and height of each page that says its own size, in points of 1/72 inch. */ val boxes: List<DoubleArray>, val title: String, val author: String, /** What the file says of the book beside these: its block of XMP, and its plain keywords. */ val tags: Tags = Tags(),
        /** For each page of [boxes], where what it draws lies in the file, pressed: the place and the length; null where that is not plain. */ val contents: List<LongArray?> = emptyList(),
        /** The sides of the file's pages as this app writes them ([Pdf.SIDES]): a letter a page, `L`, `R` or `S`; empty where the file does not say. */ val sides: String = "")

    /** The file through a window that moves along it. */
    private class Window(file: File) : AutoCloseable {
        private val raf = RandomAccessFile(file, "r"); val size = raf.length()
        private val buf = ByteArray(1 shl 20); private var from = 0L; private var held = 0
        operator fun get(at: Long): Int {
            if (at < 0 || at >= size) return -1
            if (at < from || at >= from + held) {
                // a little before the place too: what is read looks back a few bytes
                from = maxOf(0L, at - 64); raf.seek(from); held = 0
                while (held < buf.size) { val n = raf.read(buf, held, buf.size - held); if (n <= 0) break; held += n }
                if (at >= from + held) return -1
            }
            return buf[(at - from).toInt()].toInt() and 0xFF
        }
        fun has(at: Long, word: String): Boolean { for (i in word.indices) if (get(at + i) != word[i].code) return false; return true }
        override fun close() = raf.close()
    }

    private fun space(c: Int) = c == 32 || c == 10 || c == 13 || c == 9 || c == 12 || c == 0

    /** The dictionary that begins at [at] (its `<<`), as text, and the place behind it; null where it has no end within reach. */
    private fun dictionary(w: Window, at: Long): Pair<String, Long>? {
        var p = at; var deep = 0; val s = StringBuilder()
        while (p - at < 16384) {
            val c = w[p]; if (c < 0) return null
            if (c == '('.code) {            // a text in brackets may hold anything, brackets too
                var open = 0
                while (p - at < 16384) {
                    val d = w[p]; if (d < 0) return null
                    s.append(d.toChar()); p++
                    if (d == '\\'.code) { val e = w[p]; if (e >= 0) { s.append(e.toChar()); p++ } } else if (d == '('.code) open++ else if (d == ')'.code && --open == 0) break
                }
                continue
            }
            if (c == '<'.code && w[p + 1] == '<'.code) { deep++; s.append("<<"); p += 2; continue }
            if (c == '>'.code && w[p + 1] == '>'.code) { deep--; s.append(">>"); p += 2; if (deep == 0) return s.toString() to p; continue }
            s.append(c.toChar()); p++
        }
        return null
    }

    private val IMAGE = Regex("/Subtype\\s*/Image(?![A-Za-z])")
    private val PAGE = Regex("/Type\\s*/Page(?![A-Za-z])")
    private val WIDTH = Regex("/Width\\s+(\\d+)(?!\\s+\\d+\\s+R)"); private val HEIGHT = Regex("/Height\\s+(\\d+)(?!\\s+\\d+\\s+R)")
    private val LENGTH = Regex("/Length\\s+(\\d+)(?!\\s+\\d+\\s+R)")
    private val DCT = Regex("/Filter\\s*(/DCTDecode(?![A-Za-z])|\\[\\s*/DCTDecode\\s*])")
    private val FAX = Regex("/Filter\\s*(/CCITTFaxDecode(?![A-Za-z])|\\[\\s*/CCITTFaxDecode\\s*])")
    private val FAX_K = Regex("/K\\s+(-?\\d+)"); private val FAX_COLUMNS = Regex("/Columns\\s+(\\d+)")
    private val FAX_ODD = Regex("/BlackIs1\\s+true|/EncodedByteAlign\\s+true")
    private val ODD = Regex("/Decode\\s*\\[|/SMask(?![A-Za-z])|/Mask(?![A-Za-z])|/ImageMask\\s+true")
    private val MASK_OF = Regex("/SMask\\s+(\\d+)\\s+\\d+\\s+R")
    private val CONTENTS = Regex("/Contents\\s+(\\d+)\\s+\\d+\\s+R")
    private val FLATE = Regex("/Filter\\s*(/FlateDecode(?![A-Za-z])|\\[\\s*/FlateDecode\\s*])")
    private val BOX = Regex("/MediaBox\\s*\\[\\s*(-?[\\d.]+)\\s+(-?[\\d.]+)\\s+(-?[\\d.]+)\\s+(-?[\\d.]+)\\s*]")

    /** The pages' sides in the file's description, as [Pdf] writes them: letters in brackets, nothing else. */
    private val SIDES = Regex("/" + Pdf.SIDES + "\\s*\\(([SLR]+)\\)")

    /** A text of the file's description: in brackets or in hexadecimal, in UTF-16 behind its mark or in the plain alphabet. */
    private fun text(dict: String, key: String): String {
        val at = Regex("/$key\\s*").find(dict)?.range?.last?.plus(1) ?: return ""
        if (at >= dict.length) return ""
        val bytes = ArrayList<Byte>()
        if (dict[at] == '<') {
            val hex = dict.substring(at + 1).substringBefore('>').filter { it.isLetterOrDigit() }
            hex.chunked(2).forEach { bytes.add((it.padEnd(2, '0').toIntOrNull(16) ?: return "").toByte()) }
        } else if (dict[at] == '(') {
            var i = at + 1; var open = 1
            while (i < dict.length) {
                val c = dict[i++]
                if (c == '\\' && i < dict.length) {
                    val e = dict[i++]
                    when (e) {
                        'n' -> bytes.add(10); 'r' -> bytes.add(13); 't' -> bytes.add(9); 'b' -> bytes.add(8); 'f' -> bytes.add(12); '\n' -> {}; '\r' -> { if (i < dict.length && dict[i] == '\n') i++ }
                        in '0'..'7' -> { var v = e - '0'; var n = 1; while (n < 3 && i < dict.length && dict[i] in '0'..'7') { v = v * 8 + (dict[i++] - '0'); n++ }; bytes.add(v.toByte()) }
                        else -> bytes.add(e.code.toByte())
                    }
                } else if (c == '(') { open++; bytes.add(c.code.toByte()) } else if (c == ')') { if (--open == 0) break; bytes.add(c.code.toByte()) } else bytes.add(c.code.toByte())
            }
        } else return ""
        val b = bytes.toByteArray()
        val s = if (b.size >= 2 && (b[0].toInt() and 0xFF) == 0xFE && (b[1].toInt() and 0xFF) == 0xFF) String(b, 2, b.size - 2, Charsets.UTF_16BE)
            else if (b.size >= 3 && (b[0].toInt() and 0xFF) == 0xEF && (b[1].toInt() and 0xFF) == 0xBB && (b[2].toInt() and 0xFF) == 0xBF) String(b, 3, b.size - 3, Charsets.UTF_8)
            else String(b, Charsets.ISO_8859_1)
        return s.filter { it.code >= 32 && it.code != 0xFFFD }.trim().take(200)
    }

    /** What the [file] shows of itself; [go] is asked now and then and ends the look where it says no. */
    fun read(file: File, go: () -> Boolean = { true }): Found = Window(file).use { w ->
        val images = ArrayList<Image>(); val boxes = ArrayList<DoubleArray>(); val masks = HashSet<Int>(); var title = ""; var author = ""; var keywords = ""; var xmp = Tags(); var sides = ""
        val draws = ArrayList<Int>(); val pressed = HashMap<Int, LongArray>()
        var locked = false       // a file under a key: its texts are not readable
        var p = 0L
        while (p < w.size) {
            if ((p and 0xFFFFF) == 0L && !go()) break
            if (w[p] == 't'.code && w.has(p, "trailer")) { var d = p + 7; while (space(w[d])) d++; if (w.has(d, "<<")) dictionary(w, d)?.let { if (it.first.contains("/Encrypt")) locked = true }; p += 7; continue }
            if (w[p] != 'o'.code || !w.has(p, "obj") || !space(w[p - 1]) || w[p - 2] !in '0'.code..'9'.code) { p++; continue }
            // the part's number stands before it: "12 0 obj"
            var q = p - 2; while (w[q] in '0'.code..'9'.code) q--
            var number = 0
            if (space(w[q])) { while (space(w[q])) q--; var unit = 1; while (w[q] in '0'.code..'9'.code && unit < 100_000_000) { number += (w[q] - '0'.code) * unit; unit *= 10; q-- } }
            var d = p + 3; while (space(w[d])) d++
            if (!w.has(d, "<<")) { p += 3; continue }
            val got = dictionary(w, d)
            if (got == null) { p += 3; continue }
            val dict = got.first; val end = got.second
            if (dict.contains("/Encrypt") && dict.contains("/XRef")) locked = true
            var after = end; while (space(w[after])) after++
            var data = -1L
            if (w.has(after, "stream")) { data = after + 6; if (w[data] == 13) data++; if (w[data] == 10) data++ }
            if (IMAGE.containsMatchIn(dict)) {
                val width = WIDTH.find(dict)?.groupValues?.get(1)?.toIntOrNull(); val height = HEIGHT.find(dict)?.groupValues?.get(1)?.toIntOrNull()
                MASK_OF.findAll(dict).forEach { masks.add(it.groupValues[1].toInt()) }
                if (width != null && height != null && width > 0 && height > 0) {
                    val length = LENGTH.find(dict)?.groupValues?.get(1)?.toLongOrNull() ?: -1
                    val whole = !ODD.containsMatchIn(dict) && data >= 0 && length > 0 && data + length <= w.size
                    val fax = whole && FAX.containsMatchIn(dict) && !FAX_ODD.containsMatchIn(dict) && (FAX_K.find(dict)?.groupValues?.get(1)?.toIntOrNull() ?: 0) < 0 && FAX_COLUMNS.find(dict)?.groupValues?.get(1)?.toIntOrNull() == width
                    images.add(Image(number, width, height, whole && DCT.containsMatchIn(dict), data, length, fax))
                    // the picture's own bytes are stepped over: nothing in them is a part of the file
                    if (data >= 0 && length > 0 && data + length <= w.size) { p = data + length; continue }
                }
            } else if (PAGE.containsMatchIn(dict)) {
                BOX.find(dict)?.groupValues?.drop(1)?.map { it.toDoubleOrNull() }?.takeIf { b -> b.all { it != null } }?.let { b -> boxes.add(doubleArrayOf(b[2]!! - b[0]!!, b[3]!! - b[1]!!)); draws.add(CONTENTS.find(dict)?.groupValues?.get(1)?.toIntOrNull() ?: 0) }
            } else if (data >= 0 && dict.contains("/Metadata") && dict.contains("/XML") && !dict.contains("/Filter")) {
                // the book's block of XMP, where it lies plain
                val length = LENGTH.find(dict)?.groupValues?.get(1)?.toLongOrNull() ?: -1
                if (length in 1..(1L shl 19) && data + length <= w.size) {
                    val b = ByteArray(length.toInt()) { w[data + it].toByte() }
                    runCatching { Xmp.read(String(b, Charsets.UTF_8)) }.getOrNull()?.let { xmp = it }
                    p = data + length; continue
                }
            } else if (data >= 0 && FLATE.containsMatchIn(dict) && !dict.contains("/DecodeParms")) {
                // something pressed, of a length it says itself: what a page draws may be this
                val length = LENGTH.find(dict)?.groupValues?.get(1)?.toLongOrNull() ?: -1
                if (length in 1..(4L shl 20) && data + length <= w.size) { pressed[number] = longArrayOf(data, length); p = data + length; continue }
            } else if (!dict.contains("/Type") && (dict.contains("/Producer") || dict.contains("/CreationDate") || dict.contains("/Title"))) {
                text(dict, "Title").takeIf { it.isNotEmpty() }?.let { title = it }
                text(dict, "Author").takeIf { it.isNotEmpty() }?.let { author = it }
                text(dict, "Keywords").takeIf { it.isNotEmpty() }?.let { keywords = it }
                SIDES.find(dict)?.let { sides = it.groupValues[1] }
            }
            p = end
        }
        if (locked) { title = ""; author = ""; keywords = ""; xmp = Tags(); sides = "" }
        // the block of XMP first, the plain fields where it says nothing
        title = xmp.title.ifBlank { title }; author = xmp.author.ifBlank { author }
        // a picture that only says how see-through another one is, is not a page's picture
        Found(images.filter { it.number !in masks }, boxes, title, author, xmp.copy(title = title, author = author, tags = xmp.tags.ifBlank { keywords }), draws.map { pressed[it] }, sides)
    }

    /**
     * The lines of the text layer of page [page] (as [Found.boxes] counts) — of a file this app wrote: the page's content is
     * read by [Words.read], which knows no other's. Empty for any other page, and for a page without text.
     */
    fun words(file: File, found: Found, page: Int): List<Words> = runCatching {
        val at = found.contents.getOrNull(page) ?: return emptyList(); val box = found.boxes.getOrNull(page) ?: return emptyList()
        val raw = RandomAccessFile(file, "r").use { r -> ByteArray(at[1].toInt()).also { r.seek(at[0]); r.readFully(it) } }
        val inf = java.util.zip.Inflater(); inf.setInput(raw)
        val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(65536)
        while (!inf.finished()) { val n = inf.inflate(buf); if (n <= 0 && (inf.needsInput() || inf.needsDictionary())) break; out.write(buf, 0, n); if (out.size() > (32 shl 20)) return emptyList() }
        inf.end()
        Words.read(String(out.toByteArray(), Charsets.ISO_8859_1), box[1]) ?: emptyList()
    }.getOrDefault(emptyList())

    /** The bytes of a picture that is a JPEG or in the way of fax; null where they cannot be had, or are more than [most]. */
    fun bytes(file: File, image: Image, most: Long = 96L shl 20): ByteArray? {
        if (!(image.jpeg || image.fax) || image.at < 0 || image.length <= 0 || image.length > most) return null
        return runCatching { RandomAccessFile(file, "r").use { r -> if (image.at + image.length > r.length()) null else ByteArray(image.length.toInt()).also { r.seek(image.at); r.readFully(it) } } }.getOrNull()
    }
}
