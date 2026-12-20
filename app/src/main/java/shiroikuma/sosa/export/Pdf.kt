package shiroikuma.sosa.export

import java.io.OutputStream
import java.util.Locale

/**
 * A PDF of pictures, one a page, written straight through to [out]: a page of print as a fax picture ([bilevel], see [G4]),
 * any other as a JPEG ([jpeg]). Nothing is kept in memory but where each part begins, so a book of any length is written
 * with the room one page takes. [close] writes the list of the pages and ends the file; it does not close [out].
 *
 * [date] is the moment of writing as PDF spells it, `D:20261220143600`; [rightToLeft] says that the book is read from the
 * right — a reader that shows two pages side by side then puts them the right way round.
 *
 * Pure Kotlin: nothing of Android, nothing of OpenCV.
 */
class Pdf(private val out: OutputStream, private val title: String, private val author: String, private val producer: String, private val date: String, private val rightToLeft: Boolean = false) {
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

    private fun page(picture: Int, wide: Double, high: Double) {
        val draw = thing("", "q ${num(wide)} 0 0 ${num(high)} 0 0 cm /Im0 Do Q".toByteArray(Charsets.ISO_8859_1))
        pages.add(thing("/Type /Page /Parent 2 0 R /MediaBox [0 0 ${num(wide)} ${num(high)}] /Resources << /XObject << /Im0 $picture 0 R >> >> /Contents $draw 0 R"))
    }

    /** A page of [wide] by [high] points (1/72 inch) that is the black-and-white picture [g4] of [width] by [height] points, as [G4] writes it. */
    fun bilevel(width: Int, height: Int, g4: ByteArray, wide: Double, high: Double) =
        page(thing("/Type /XObject /Subtype /Image /Width $width /Height $height /ColorSpace /DeviceGray /BitsPerComponent 1 /Filter /CCITTFaxDecode /DecodeParms << /K -1 /Columns $width /Rows $height >>", g4), wide, high)

    /** A page of [wide] by [high] points that is the JPEG [data] of [width] by [height] points, in grey ([grey]) or in colour. */
    fun jpeg(width: Int, height: Int, grey: Boolean, data: ByteArray, wide: Double, high: Double) =
        page(thing("/Type /XObject /Subtype /Image /Width $width /Height $height /ColorSpace ${if (grey) "/DeviceGray" else "/DeviceRGB"} /BitsPerComponent 8 /Filter /DCTDecode", data), wide, high)

    /** The pages written so far. */
    val count: Int get() = pages.size

    /** Ends the file; the bytes it has in all. */
    fun close(): Long {
        thing("/Type /Catalog /Pages 2 0 R" + if (rightToLeft) " /ViewerPreferences << /Direction /R2L >>" else "", number = 1)
        thing("/Type /Pages /Count ${pages.size} /Kids [${pages.joinToString(" ") { "$it 0 R" }}]", number = 2)
        thing("/Title ${text(title)}" + (if (author.isNotBlank()) " /Author ${text(author)}" else "") + " /Producer ${text(producer)} /CreationDate ($date)", number = 3)
        val list = at
        put("xref\n0 ${begins.size + 1}\n0000000000 65535 f \n")
        for (b in begins) put(String.format(Locale.ROOT, "%010d 00000 n \n", b))
        put("trailer\n<< /Size ${begins.size + 1} /Root 1 0 R /Info 3 0 R >>\nstartxref\n$list\n%%EOF\n")
        out.flush()
        return at
    }
}
