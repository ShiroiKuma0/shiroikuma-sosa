package shiroikuma.sosa

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import shiroikuma.sosa.export.Export
import shiroikuma.sosa.export.G4
import shiroikuma.sosa.export.Pdf
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

class ExportTest {
    /** A picture with every kind of run in it: short ones, runs past 64, 1792 and 2560 points, a line all ink, a line all paper. */
    private fun picture(w: Int, h: Int) = ByteArray(w * h) { i ->
        val x = i % w; val y = i / w
        val ink = when {
            y in 60..69 -> x < 2700
            y in 70..79 -> x >= 2600
            y == 50 -> true
            y == 51 -> false
            else -> ((x * 7 + y * 13) % 97 < 40) != ((x / 700) % 2 == 1 && y % 5 < 3)
        }
        if (ink) 0 else 255.toByte()
    }

    /**
     * The fax code of the picture above is the one that poppler read back point for point on 2026-12-20 (`pdfimages`, and
     * MuPDF for the pages of the test books). A change to the tables or to the way a line is told fails here.
     */
    @Test fun theFaxCodeOfAPictureIsTheOneTwoReadersTookBack() {
        val code = G4.encode(picture(3000, 120), 3000, 120)
        assertEquals(30482, code.size)
        assertEquals("4f3de68fe49b44aade3d7a07f0c3f82d00c71902a4238a88ab713f623e512c21", MessageDigest.getInstance("SHA-256").digest(code).joinToString("") { "%02x".format(it) })
    }

    /** What is written as fax is read back point for point: the test picture with every kind of run, and pictures of chance. */
    @Test fun theFaxCodeIsReadBack() {
        val a = picture(3000, 120); assertArrayEquals(a, G4.decode(G4.encode(a, 3000, 120), 3000, 120))
        val chance = java.util.Random(7)
        for ((w, h) in listOf(1 to 1, 7 to 5, 64 to 64, 513 to 40, 2600 to 9, 9000 to 3)) for (dense in listOf(0.5, 0.05, 0.995)) {
            val p = ByteArray(w * h); var ink = false
            for (i in p.indices) { if (chance.nextDouble() > dense || i % w == 0 && chance.nextBoolean()) ink = !ink; p[i] = if (ink) 0 else 255.toByte() }
            // every third line is the line above it, moved by one point: the way print goes on from line to line
            for (y in 1 until h) if (y % 3 == 0) for (x in w - 1 downTo 0) p[y * w + x] = if (x == 0) 255.toByte() else p[(y - 1) * w + x - 1]
            assertArrayEquals("$w x $h at $dense", p, G4.decode(G4.encode(p, w, h), w, h))
        }
        val white = ByteArray(100 * 40) { 255.toByte() }; assertArrayEquals(white, G4.decode(G4.encode(white, 100, 40), 100, 40))
        val black = ByteArray(100 * 40); assertArrayEquals(black, G4.decode(G4.encode(black, 100, 40), 100, 40))
        // what is no fax picture, or breaks off, is told as such
        assertNull(G4.decode(byteArrayOf(0, 0, 0, 0), 100, 40))
        assertNull(G4.decode(G4.encode(a, 3000, 120).copyOf(2000), 3000, 120))
    }

    @Test fun aPictureOfOnePointAndOneOfNoInkAreWritten() {
        assertTrue(G4.encode(byteArrayOf(0), 1, 1).isNotEmpty())
        // a white page: every line is the line above it, one bit each, then the end
        assertEquals((40 + 24 + 7) / 8, G4.encode(ByteArray(100 * 40) { 255.toByte() }, 100, 40).size)
    }

    private fun find(hay: ByteArray, needle: String, from: Int = 0): Int {
        val n = needle.toByteArray(Charsets.ISO_8859_1)
        outer@ for (i in from..hay.size - n.size) { for (j in n.indices) if (hay[i + j] != n[j]) continue@outer; return i }
        return -1
    }

    /** The file is read back the way a reader does it: from its end to the list of its parts, and from there to every part. */
    @Test fun thePdfIsReadBackFromItsEnd() {
        val out = ByteArrayOutputStream()
        val pdf = Pdf(out, "相撲の本", "白い熊", "test", "D:20261220150000+01'00'", rightToLeft = true)
        val fax = G4.encode(picture(300, 20), 300, 20)
        val jpeg = ByteArray(1000) { (it * 31).toByte() }      // any bytes: the writer does not look into a JPEG
        pdf.bilevel(300, 20, fax, 72.0, 4.8)
        pdf.jpeg(640, 480, false, jpeg, 153.6, 115.2)
        pdf.jpeg(640, 480, true, jpeg, 153.6, 115.2)
        assertEquals(3, pdf.count)
        val size = pdf.close(); val file = out.toByteArray()
        assertEquals(size, file.size.toLong())
        val text = String(file, Charsets.ISO_8859_1)
        assertTrue(text.startsWith("%PDF-1.4\n")); assertTrue(text.endsWith("%%EOF\n"))

        val list = text.substringAfterLast("startxref\n").substringBefore("\n").toInt()
        assertTrue(text.startsWith("xref\n", list))
        val lines = text.substring(list).lines()
        val count = lines[1].removePrefix("0 ").toInt()
        assertEquals(3 + 3 * 3 + 1 + 1, count)                  // catalogue, list of pages, description; picture, drawing and page thrice; the book's XMP; the free one
        assertEquals("0000000000 65535 f ", lines[2])
        val begins = (1 until count).map { lines[2 + it].also { l -> assertEquals(20, l.length + 1); assertTrue(l.endsWith(" 00000 n ")) }.take(10).toInt() }
        for ((i, b) in begins.withIndex()) assertTrue("part ${i + 1} begins where the list says", text.startsWith("${i + 1} 0 obj\n", b))
        assertTrue(text.contains("/Size $count /Root 1 0 R /Info 3 0 R"))

        fun part(n: Int) = text.substring(begins[n - 1]).substringBefore("endobj")
        assertTrue(part(1).contains("/Type /Catalog") && part(1).contains("/Direction /R2L"))
        assertTrue(part(2).contains("/Count 3"))
        val kids = Regex("(\\d+) 0 R").findAll(part(2).substringAfter("/Kids")).map { it.groupValues[1].toInt() }.toList()
        assertEquals(3, kids.size)
        // the title in UTF-16 behind its mark
        val title = Regex("/Title <FEFF([0-9A-F]+)>").find(part(3))!!.groupValues[1].chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        assertEquals("相撲の本", String(title, Charsets.UTF_16BE))
        assertTrue(part(3).contains("/Author <FEFF") && part(3).contains("/CreationDate (D:20261220150000+01'00')"))

        // each page names its picture, and the picture's bytes lie whole behind its head
        val shapes = kids.map { k ->
            val page = part(k); assertTrue(page.contains("/Type /Page /Parent 2 0 R"))
            val im = Regex("/Im0 (\\d+) 0 R").find(page)!!.groupValues[1].toInt()
            val at = begins[im - 1]; val head = text.substring(at, text.indexOf("stream\n", at))
            val length = Regex("/Length (\\d+)").find(head)!!.groupValues[1].toInt()
            val from = find(file, "stream\n", at) + 7
            assertEquals("\nendstream", String(file, from + length, 10, Charsets.ISO_8859_1))
            Triple(head, from, length)
        }
        assertTrue(shapes[0].first.contains("/CCITTFaxDecode") && shapes[0].first.contains("/K -1 /Columns 300 /Rows 20") && shapes[0].first.contains("/BitsPerComponent 1"))
        assertArrayEquals(fax, file.copyOfRange(shapes[0].second, shapes[0].second + shapes[0].third))
        assertTrue(shapes[1].first.contains("/DCTDecode") && shapes[1].first.contains("/DeviceRGB") && shapes[1].first.contains("/Width 640 /Height 480"))
        assertTrue(shapes[2].first.contains("/DeviceGray"))
        assertArrayEquals(jpeg, file.copyOfRange(shapes[1].second, shapes[1].second + shapes[1].third))
        assertTrue(part(kids[0]).contains("/MediaBox [0 0 72.00 4.80]"))
    }

    @Test fun aBookWithoutAnAuthorHasNoneAndIsReadFromTheLeft() {
        val out = ByteArrayOutputStream(); val pdf = Pdf(out, "A", " ", "test", "D:20261220150000")
        pdf.jpeg(1, 1, true, byteArrayOf(1), 1.0, 1.0); pdf.close()
        val text = String(out.toByteArray(), Charsets.ISO_8859_1)
        assertTrue(!text.contains("/Author") && !text.contains("/Direction"))
    }

    @Test fun theShapeOfAJpegIsReadFromItsHead() {
        fun head(frame: Int, w: Int, h: Int, colours: Int) = byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 4, 1, 2,
            0xFF.toByte(), frame.toByte(), 0, 11, 8, (h shr 8).toByte(), h.toByte(), (w shr 8).toByte(), w.toByte(), colours.toByte(), 0, 0, 0, 0, 0, 0,
        )
        assertArrayEquals(intArrayOf(1700, 2600, 3), Export.jpegShape(head(0xC0, 1700, 2600, 3)))
        assertArrayEquals(intArrayOf(640, 480, 1), Export.jpegShape(head(0xC2, 640, 480, 1)))
        assertNull(Export.jpegShape(head(0xC3, 640, 480, 3)))       // a kind of JPEG no PDF reader takes
        assertNull(Export.jpegShape(byteArrayOf(1, 2, 3, 4)))
    }

    @Test fun aBookKeepsItsAuthorAndItsQuality() {
        val book = shiroikuma.sosa.project.Project("p", "相撲の本", 0, author = "白い熊", quality = 2)
        val back = shiroikuma.sosa.project.ProjectJson.decode("p", shiroikuma.sosa.project.ProjectJson.encode(book))!!
        assertEquals("白い熊", back.author); assertEquals(2, back.quality)
        // a book of before the export has no author and the usual quality
        val old = shiroikuma.sosa.project.ProjectJson.decode("p", """{"version":2,"name":"p","created":0}""")!!
        assertEquals("", old.author); assertEquals(Export.USUAL, old.quality)
    }

    /** The light look into a PDF finds the pictures and the pages of a file of the app's own writer, and its title. */
    @Test fun aLookIntoAPdfFindsItsPicturesAndItsPages() {
        val file = java.io.File.createTempFile("peek", ".pdf")
        try {
            // a JPEG's head and some bytes — among them what looks like the beginning of a part of the file, which must not be taken for one
            val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte()) + "\n7 0 obj\n<< /Subtype /Image /Width 9 /Height 9 >>\n".toByteArray() + ByteArray(500) { (it * 7).toByte() }
            file.outputStream().use { out ->
                val pdf = Pdf(out, "相撲の本 (第一巻)", "白い熊", "test", "D:20261220150000")
                pdf.jpeg(640, 480, false, jpeg, 153.6, 115.2)
                pdf.bilevel(300, 20, G4.encode(picture(300, 20), 300, 20), 72.0, 4.8)
                pdf.jpeg(1700, 2600, true, jpeg, 408.0, 624.0)
                pdf.close()
            }
            val found = shiroikuma.sosa.export.PdfPeek.read(file)
            assertEquals(listOf(640 to 480, 300 to 20, 1700 to 2600), found.images.map { it.width to it.height })
            assertEquals(listOf(true, false, true), found.images.map { it.jpeg })
            assertEquals(listOf(false, true, false), found.images.map { it.fax })
            assertArrayEquals(jpeg, shiroikuma.sosa.export.PdfPeek.bytes(file, found.images[0]))
            assertArrayEquals(jpeg, shiroikuma.sosa.export.PdfPeek.bytes(file, found.images[2]))
            assertArrayEquals(picture(300, 20), G4.decode(shiroikuma.sosa.export.PdfPeek.bytes(file, found.images[1])!!, 300, 20))
            assertEquals(listOf(153.6 to 115.2, 72.0 to 4.8, 408.0 to 624.0), found.boxes.map { it[0] to it[1] })
            assertEquals("相撲の本 (第一巻)", found.title); assertEquals("白い熊", found.author)
        } finally { file.delete() }
    }

    /** A title in brackets, with brackets and marks of its own in it, and a picture that only says how see-through another is. */
    @Test fun aLookIntoAPdfOfAnotherWriter() {
        val file = java.io.File.createTempFile("peek", ".pdf")
        try {
            file.writeText("%PDF-1.7\n1 0 obj\n<< /Title (A \\(small\\) book >> of (mine)) /Author <FEFF767D3044718A> /Producer (x) >>\nendobj\n" +
                "2 0 obj\n<< /Type /XObject /Subtype /Image /Width 100 /Height 200 /SMask 3 0 R /Filter /FlateDecode /Length 4 >>\nstream\nabcd\nendstream\nendobj\n" +
                "3 0 obj\n<</Type/XObject/Subtype/Image/Width 100/Height 200/Filter/FlateDecode/Length 5 0 R>>\nstream\nabcd\nendstream\nendobj\n" +
                "4 0 obj\n<</Type/Pages/Kids[6 0 R]/Count 1/MediaBox[0 0 10 10]>>\nendobj\n5 0 obj\n4\nendobj\n" +
                "6 0 obj\n<</Type/Page/Parent 4 0 R/MediaBox[ 10 20 110.5 220 ]>>\nendobj\n", Charsets.ISO_8859_1)
            val found = shiroikuma.sosa.export.PdfPeek.read(file)
            assertEquals(listOf(2), found.images.map { it.number }); assertEquals(false, found.images[0].jpeg)
            assertEquals(1, found.boxes.size); assertEquals(100.5, found.boxes[0][0], 1e-9); assertEquals(200.0, found.boxes[0][1], 1e-9)
            assertEquals("A (small) book >> of (mine)", found.title); assertEquals("白い熊", found.author)
        } finally { file.delete() }
    }

    /** A page that came as it is keeps that through the book's file, and has no say in what kind of book it is. */
    @Test fun aGivenPageIsKeptAndDecidesNothingForTheBook() {
        val shot = shiroikuma.sosa.project.Shot("0001.png", 0, 0, 5, shiroikuma.sosa.project.FocusMode.CONTINUOUS, edge = -2.0, given = true)
        val book = shiroikuma.sosa.project.Project("p", "p", 0, shots = listOf(shot, shot.copy(file = "0002.jpg", given = false)))
        val back = shiroikuma.sosa.project.ProjectJson.decode("p", shiroikuma.sosa.project.ProjectJson.encode(book))!!
        assertEquals(listOf(true, false), back.shots.map { it.given })
        val quad = doubleArrayOf(0.0, 0.0, 9.0, 0.0, 9.0, 9.0, 0.0, 9.0)
        fun rec(name: String, given: Boolean, vararg shares: Double) = shiroikuma.sosa.process.ShotRecord(name, 5, true, quad, given = given,
            pages = shares.mapIndexed { i, s -> shiroikuma.sosa.process.PageRecord(if (shares.size == 1) "S" else if (i == 0) "L" else "R", intArrayOf(0, 0, 9, 9), s) })
        val records = listOf(rec("1", true, shiroikuma.sosa.process.Given.COLOUR), rec("2", true, shiroikuma.sosa.process.Given.TEXT), rec("3", true, shiroikuma.sosa.process.Given.GREY), rec("4", false, 0.0, 0.001), rec("5", true, shiroikuma.sosa.process.Given.COLOUR))
        assertEquals(listOf(true, true, true, false, true), shiroikuma.sosa.process.RecordsJson.decode(shiroikuma.sosa.process.RecordsJson.encode(records)).map { it.given })
        val (kinds, colourBook) = shiroikuma.sosa.process.Pipeline.decide(records)
        assertEquals(listOf(listOf(true), listOf(false), listOf(true), listOf(false, false), listOf(true)), kinds)
        assertEquals(false, colourBook)
        // a kind set by hand stands for a given page too
        val by = mapOf(shiroikuma.sosa.process.Fix.key("2", "S") to shiroikuma.sosa.process.Fix("2", 5, "S", kind = shiroikuma.sosa.process.Fix.COLOUR))
        assertEquals(listOf(true), shiroikuma.sosa.process.Pipeline.decide(records, by).first[1])
        // a book of given pages alone
        assertEquals(listOf(listOf(true), listOf(false)), shiroikuma.sosa.process.Pipeline.decide(records.take(2)).first)
    }

    @Test fun aPageWithAPictureInGreyIsMadeWithItsTonesAndKeptInGrey() {
        val quad = doubleArrayOf(0.0, 0.0, 9.0, 0.0, 9.0, 9.0, 0.0, 9.0)
        fun page(side: String, share: Double, tones: Double) = shiroikuma.sosa.process.PageRecord(side, intArrayOf(0, 0, 9, 9), share, within = share, tones = tones)
        fun rec(name: String, vararg p: shiroikuma.sosa.process.PageRecord) = shiroikuma.sosa.process.ShotRecord(name, 5, true, quad, pages = p.toList())
        // a cover in colour, a drawing beside a title, a spread of print, a page of a record from before the measure
        val records = listOf(rec("1", page("S", 0.6, 0.1)), rec("2", page("L", 0.0, 0.25), page("R", 0.0, 0.0)), rec("3", page("L", 0.0, 0.0), page("R", 0.001, 0.0)), rec("4", page("S", 0.0, -1.0)))
        val (kinds, colourBook) = shiroikuma.sosa.process.Pipeline.decide(records)
        assertEquals(listOf(listOf(true), listOf(true, false), listOf(false, false), listOf(false)), kinds)
        assertEquals(false, colourBook)
        assertEquals(setOf(shiroikuma.sosa.process.Fix.key("2", "L")), shiroikuma.sosa.process.Pipeline.greys(records))
        // a book of drawings is no book of colour pages, and a kind set by hand stands
        assertEquals(false, shiroikuma.sosa.process.Pipeline.decide(listOf(rec("1", page("L", 0.0, 0.3), page("R", 0.0, 0.3)))).second)
        val by = mapOf(shiroikuma.sosa.process.Fix.key("2", "L") to shiroikuma.sosa.process.Fix("2", 5, "L", kind = shiroikuma.sosa.process.Fix.TEXT))
        assertEquals(listOf(false, false), shiroikuma.sosa.process.Pipeline.decide(records, by).first[1])
        // the measure is kept; a record without it says so
        assertEquals(records.map { r -> r.pages.map { it.tones } }, shiroikuma.sosa.process.RecordsJson.decode(shiroikuma.sosa.process.RecordsJson.encode(records)).map { r -> r.pages.map { it.tones } })
    }

    @Test fun aFewPagesOfTintedPaperAreColourPagesAndALampIsNot() {
        val quad = doubleArrayOf(0.0, 0.0, 9.0, 0.0, 9.0, 9.0, 0.0, 9.0)
        val white = intArrayOf(220, 1, 20); val orange = intArrayOf(177, 15, 26)
        fun book(n: Int, tinted: Int, paper: IntArray? = orange) = (1..n).map { k -> shiroikuma.sosa.process.ShotRecord("$k", 5, true, quad, pages = listOf(shiroikuma.sosa.process.PageRecord("S", intArrayOf(0, 0, 9, 9), 0.0, within = 0.0, tones = 0.0, paper = if (k <= tinted) paper else white))) }
        fun colour(records: List<shiroikuma.sosa.process.ShotRecord>) = shiroikuma.sosa.process.Pipeline.decide(records).let { (kinds, colourBook) -> assertEquals(false, colourBook); kinds.count { it[0] } }
        assertEquals(4, colour(book(60, 4)))
        assertEquals(0, colour(book(60, 20)))                                 // a lamp that was on for a third of the book
        assertEquals(0, colour(book(60, 4, intArrayOf(200, 0, 0))))           // paper with less colour than the book's
        assertEquals(0, colour(book(60, 4, intArrayOf(0, 0, 0))))             // pages that are to stay as they are
        assertEquals(0, colour(book(10, 2)))                                  // too few pages to tell the usual one
        assertEquals(emptySet<String>(), shiroikuma.sosa.process.Pipeline.greys(book(60, 4)))
        // the measure is kept, and a record without it says so
        val back = shiroikuma.sosa.process.RecordsJson.decode(shiroikuma.sosa.process.RecordsJson.encode(book(60, 1, null)))
        assertEquals(null, back[0].pages[0].paper); assertEquals(white.toList(), back[1].pages[0].paper!!.toList())
    }

    @Test fun everyQualityIsNoLargerThanTheOneBeforeIt() {
        fun bound(v: Double) = if (v <= 0) Double.MAX_VALUE else v
        for ((a, b) in Export.LEVELS.zipWithNext()) assertTrue(bound(b.text) <= bound(a.text) && bound(b.picture) <= bound(a.picture))
        assertEquals(0.0, Export.level(Export.USUAL).text, 0.0)     // the usual quality keeps print as it was made
        assertEquals(Export.LEVELS.last(), Export.level(99))
        // a quality is a bound: a page at it or under it is kept whole — so a second export takes nothing more
        val file = java.io.File("x.jpg"); val good = Export.level(1); val small = Export.level(2)
        assertEquals(0.75, Export.keep(Export.Page(file, false), good), 1e-9)                // a picture made from a shot: 300 down to 225
        assertEquals(1.0, Export.keep(Export.Page(file, false, 225.0), good), 0.0)           // the same picture, taken in again
        assertEquals(1.0, Export.keep(Export.Page(file, false, 150.0), good), 0.0)
        assertEquals(1.0, Export.keep(Export.Page(file, false, 240.0), good), 0.0)           // so little over the bound is left alone
        assertEquals(1.0, Export.keep(Export.Page(file, true), good), 0.0)                   // print is whole at the usual quality
        assertEquals(0.8, Export.keep(Export.Page(file, true), small), 1e-9)
        assertEquals(1.0, Export.keep(Export.Page(file, true, 240.0), small), 0.0)
    }

    @Test
    fun aLineAddedOrMovedByHandLiesWhereItWasDrawn() {
        val dir = java.nio.file.Files.createTempDirectory("texts").toFile(); java.io.File(dir, "work").mkdirs()
        val whole = java.io.File(dir, "work/0001_L.bw.png").also { it.writeBytes(ByteArray(10)) }
        val T = shiroikuma.sosa.work.Texts
        val drawn = floatArrayOf(0.2f, 0.3f, 0.7f, 0.3f, 0.7f, 0.34f, 0.2f, 0.34f)
        for (turn in 0..3) for (tilt in listOf(0, 15)) {
            T.forget(whole)
            val (tw, th) = if (turn % 2 == 1) 2000 to 1000 else 1000 to 2000
            T.file(whole).writeText(org.json.JSONObject().put("of", T.mark(whole, turn, "")).put("turn", turn).put("width", tw).put("height", th)
                .put("lines", org.json.JSONArray()
                    .put(org.json.JSONObject().put("t", "above").put("u", false).put("q", org.json.JSONArray(listOf(100, 200, 500, 200, 500, 260, 100, 260))))
                    .put(org.json.JSONObject().put("t", "below").put("u", false).put("q", org.json.JSONArray(listOf(100, 1500, 500, 1500, 500, 1560, 100, 1560))))).toString())
            val page = shiroikuma.sosa.process.PageRecord("L", intArrayOf(0, 0, 1, 1), 0.0, done = true, cut = intArrayOf(40, 60, 960, 1900))
            val fix = shiroikuma.sosa.process.Fix("0001.jpg", 0, "L", turn = turn, tilt = tilt)
            val before = T.placed(whole, page, fix, "").size
            val at = T.add(whole, page, fix, drawn, false)
            assertTrue(at >= 0)
            var l = T.placed(whole, page, fix, "").single { it.index == at }
            for (i in 0 until 8) assertEquals("turn $turn tilt $tilt corner $i", drawn[i], l.said.quad[i], 2e-3f)
            assertTrue(l.laid); assertEquals("", l.said.text)
            // said, it stays and goes into the text; left empty, it is gone again
            assertTrue(T.set(whole, at, "new", false)); assertEquals(before + 1, T.said(whole, page, fix, "").size)
            val there = T.placed(whole, page, fix, "").single { it.said.text == "new" }
            val to = FloatArray(8) { drawn[it] + 0.05f }
            assertTrue(T.move(whole, page, fix, there.index, to))
            l = T.placed(whole, page, fix, "").single { it.said.text == "new" }
            for (i in 0 until 8) assertEquals(to[i], l.said.quad[i], 2e-3f)
            assertTrue(T.set(whole, l.index, "", false)); assertEquals(before, T.placed(whole, page, fix, "").size)
            // nothing by hand any more: the page is one that is read again
            assertTrue(!T.given(whole).isFile)
        }
    }

    @Test
    fun aLineReadOnTheWholePictureLiesRightInTheFinishedPage() {
        val dir = java.nio.file.Files.createTempDirectory("texts").toFile()
        val whole = java.io.File(dir, "0001_L.bw.png").also { it.writeBytes(ByteArray(10)) }
        fun kept(turn: Int, w: Int, h: Int, q: List<Int>) = shiroikuma.sosa.work.Texts.file(whole).writeText(org.json.JSONObject()
            .put("of", shiroikuma.sosa.work.Texts.mark(whole, turn, "")).put("turn", turn).put("width", w).put("height", h)
            .put("lines", org.json.JSONArray().put(org.json.JSONObject().put("t", "abc").put("u", false).put("q", org.json.JSONArray(q)))).toString())
        fun page(cut: IntArray?) = shiroikuma.sosa.process.PageRecord("L", intArrayOf(0, 0, 1, 1), 0.0, done = true, cut = cut)
        fun fix(turn: Int) = shiroikuma.sosa.process.Fix("0001.jpg", 0, "L", turn = turn)
        val q = listOf(100, 200, 500, 200, 500, 260, 100, 260)
        // read as it lies, and shown whole: the shares of the picture
        kept(0, 1000, 2000, q)
        var s = shiroikuma.sosa.work.Texts.said(whole, page(null), null, "").single()
        assertEquals(0.1f, s.quad[0], 1e-3f); assertEquals(0.1f, s.quad[1], 1e-3f); assertEquals(0.5f, s.quad[4], 1e-3f); assertEquals(0.13f, s.quad[5], 1e-3f)
        // cut: counted from the cut's corner, in the cut's size
        s = shiroikuma.sosa.work.Texts.said(whole, page(intArrayOf(100, 200, 900, 1200)), null, "").single()
        assertEquals(0f, s.quad[0], 1e-3f); assertEquals(0f, s.quad[1], 1e-3f); assertEquals(0.5f, s.quad[4], 1e-3f); assertEquals(0.06f, s.quad[5], 1e-3f)
        // a line the cut leaves out is not there
        assertTrue(shiroikuma.sosa.work.Texts.said(whole, page(intArrayOf(0, 400, 1000, 2000)), null, "").isEmpty())
        // read on the picture turned by quarters, the page shown whole and turned the same: the line lies where it was read
        for (turn in 1..3) {
            val (tw, th) = if (turn % 2 == 1) 2000 to 1000 else 1000 to 2000
            kept(turn, tw, th, q)
            s = shiroikuma.sosa.work.Texts.said(whole, page(null), fix(turn), "").single()
            for (k in 0 until 4) { assertEquals(q[2 * k] / tw.toFloat(), s.quad[2 * k], 2e-3f); assertEquals(q[2 * k + 1] / th.toFloat(), s.quad[2 * k + 1], 2e-3f) }
            // with another turn set since, what was read no longer stands
            assertTrue(shiroikuma.sosa.work.Texts.said(whole, page(null), fix((turn + 1) % 4), "").isEmpty())
        }
        dir.deleteRecursively()
    }

    @Test
    fun theTextFileJoinsLinesIntoParagraphs() {
        fun line(x0: Float, x1: Float, y: Float, t: String) = shiroikuma.sosa.export.Export.Said(floatArrayOf(x0, y, x1, y, x1, y + 0.02f, x0, y + 0.02f), false, t)
        val one = listOf(line(0.4f, 0.6f, 0.03f, "A RUNNING HEAD"), line(0.1f, 0.9f, 0.10f, "The first line of a para-"), line(0.1f, 0.9f, 0.13f, "graph goes on here and"),
            line(0.1f, 0.5f, 0.16f, "ends short."), line(0.14f, 0.9f, 0.19f, "A new one begins inside and runs to the"), line(0.45f, 0.55f, 0.95f, "12"))
        val two = listOf(line(0.4f, 0.6f, 0.03f, "A RUNNING HEAD"), line(0.1f, 0.9f, 0.10f, "end of the page, and over it."), line(0.47f, 0.53f, 0.95f, "13"))
        val three = listOf(line(0.4f, 0.6f, 0.03f, "A RUNNING HEAD"), line(0.1f, 0.9f, 0.10f, "More."))
        assertEquals("The first line of a paragraph goes on here and ends short.\n\nA new one begins inside and runs to the end of the page, and over it. More.\n",
            shiroikuma.sosa.export.TextFile.book(listOf(one, two, three)))
        // Japanese columns: no spaces between the lines
        fun column(x: Float, y0: Float, y1: Float, t: String) = shiroikuma.sosa.export.Export.Said(floatArrayOf(x, y0, x + 0.03f, y0, x + 0.03f, y1, x, y1), true, t)
        assertEquals("四股は悪霊を払うためであり、立ち合いで手をつく。\n\nまた、相撲は\n", shiroikuma.sosa.export.TextFile.book(listOf(listOf(
            column(0.8f, 0.1f, 0.9f, "四股は悪霊を払うためであり、"), column(0.75f, 0.1f, 0.6f, "立ち合いで手をつく。"), column(0.7f, 0.14f, 0.9f, "　また、相撲は")))))
    }

    /** A PDF with text, taken in and written again, is the same file to the last byte — and again after that. */
    @Test
    fun aTextLayerTakenInAndWrittenAgainIsTheSame() {
        val dir = java.nio.file.Files.createTempDirectory("round").toFile()
        val work = java.io.File(dir, "work").apply { mkdirs() }; val texts = java.io.File(dir, "texts")
        val w = 1543; val h = 2535; val wide = w * 72.0 / 300; val high = h * 72.0 / 300
        val bits = G4.encode(ByteArray(w * h) { 255.toByte() }, w, h)
        val r = java.util.Random(7)
        // lines as a reading gives them: not quite level, some running down, one reaching beyond the page's edge
        val said = (0 until 60).map { i ->
            val down = i % 3 == 0; val x = 0.05f + 0.6f * r.nextFloat(); val y = 0.05f + 0.6f * r.nextFloat(); val t = 0.01f + 0.02f * r.nextFloat(); val l = 0.1f + 0.25f * r.nextFloat(); val s = 0.01f * (r.nextFloat() - 0.5f)
            val q = if (down) floatArrayOf(x, y, x + t, y, x + t + s, y + l, x + s, y + l) else floatArrayOf(x, y, x + l, y + s, x + l, y + s + t, x, y + t)
            Export.Said(q, down, if (down) "相撲の歴史は神と深い関わりがある" + i else "Tradition, “invented” — číslo $i")
        } + Export.Said(floatArrayOf(-0.01f, 0.9f, 0.5f, 0.9f, 0.5f, 0.93f, -0.01f, 0.93f), false, "beyond the edge")
        fun file(pages: List<List<Export.Said>>): ByteArray = java.io.ByteArrayOutputStream().also { out ->
            val pdf = Pdf(out, "題", "白い熊", "test", "D:20261220150000", false)
            for (p in pages) pdf.bilevel(w, h, bits, wide, high, Export.words(p, wide, high))
            pdf.close()
        }.toByteArray()
        /** Taken in as the app does it: the text layer read, given to the page, and said again for the page as it stands. */
        fun round(bytes: ByteArray): ByteArray {
            val f = java.io.File(dir, "in.pdf").also { it.writeBytes(bytes) }; val found = shiroikuma.sosa.export.PdfPeek.read(f)
            assertEquals(2, found.boxes.size); assertEquals(2, found.contents.size)
            texts.deleteRecursively()
            val pages = (0 until 2).map { i ->
                val whole = java.io.File(work, "000${i + 1}_S.bw.png").also { it.writeBytes(ByteArray(3)) }
                val words = shiroikuma.sosa.export.PdfPeek.words(f, found, i)
                if (words.isNotEmpty()) shiroikuma.sosa.work.Texts.give(texts, "000${i + 1}_S", Export.said(words, found.boxes[i][0], found.boxes[i][1]), w, h)
                shiroikuma.sosa.work.Texts.said(whole, shiroikuma.sosa.process.PageRecord("S", intArrayOf(0, 0, w, h), 0.0, done = true, cut = null), null, "")
            }
            return file(pages)
        }
        val first = file(listOf(said, emptyList()))
        val second = round(first); val third = round(second)
        // what the file says of its lines is said again to the letter
        assertTrue(second.contentEquals(third))
        assertTrue(first.contentEquals(second))
        // and the lines are the ones that went in
        val f = java.io.File(dir, "in.pdf"); val back = shiroikuma.sosa.export.PdfPeek.words(f, shiroikuma.sosa.export.PdfPeek.read(f), 0)
        assertEquals(said.size, back.size); assertEquals(said[1].text, back[1].text); assertEquals(said[0].text, back[0].text)
        assertTrue(shiroikuma.sosa.export.PdfPeek.words(f, shiroikuma.sosa.export.PdfPeek.read(f), 1).isEmpty())
        val again = Export.said(back, wide, high)
        assertTrue(again[0].upright); assertTrue(!again[1].upright)
        assertEquals(said[1].quad[6], again[1].quad[6], 2e-4f); assertEquals(said[1].quad[7], again[1].quad[7], 2e-4f)
    }

    /** A line corrected by hand is what the page says from then on; it can be put back, taken out, and the page read again. */
    @Test
    fun aCorrectionByHandIsKeptAndCanBeTakenBack() {
        val T = shiroikuma.sosa.work.Texts
        val dir = java.nio.file.Files.createTempDirectory("hand").toFile(); val work = java.io.File(dir, "work").apply { mkdirs() }
        val whole = java.io.File(work, "0001_L.bw.png").also { it.writeBytes(ByteArray(10)) }
        fun line(t: String, y: Int) = org.json.JSONObject().put("t", t).put("s", 0.9).put("u", false).put("q", org.json.JSONArray(listOf(100, y, 500, y, 500, y + 60, 100, y + 60)))
        T.file(whole).writeText(org.json.JSONObject().put("of", T.mark(whole, 0, "")).put("turn", 0).put("width", 1000).put("height", 2000).put("language", "en")
            .put("lines", org.json.JSONArray().put(line("matehes", 200)).put(line("a speck", 400)).put(line("right", 600))).toString())
        val page = shiroikuma.sosa.process.PageRecord("L", intArrayOf(0, 0, 1, 1), 0.0, done = true, cut = null)
        fun said() = T.said(whole, page, null, "").map { it.text }
        assertEquals(listOf("matehes", "a speck", "right"), said())
        // corrected and one line taken out: that is the page's text, and the page counts as read whatever is set for it
        assertTrue(T.correct(whole, listOf("matches", "a speck", "right"), setOf(1)))
        assertEquals(listOf("matches", "right"), said())
        assertTrue(T.given(whole).isFile); assertTrue(T.current(whole, 1, "ja"))
        var l = T.lines(whole)!!.lines
        assertEquals("matches", l[0].text); assertEquals("matehes", l[0].read); assertTrue(l[1].gone); assertEquals(0.9, l[0].sure, 1e-9)
        assertEquals(2, T.kept(whole)!!.lines); assertEquals(2, T.kept(whole)!!.hand)
        // corrected again: what was read is still remembered
        assertTrue(T.correct(whole, listOf("Matches", "a speck", "right"), setOf(1)))
        assertEquals("matehes", T.lines(whole)!!.lines[0].read)
        // everything put back: the page is one that is read again, and nothing is kept as given
        assertTrue(T.correct(whole, listOf("matehes", "a speck", "right"), emptySet()))
        assertTrue(!T.given(whole).exists()); assertEquals(listOf("matehes", "a speck", "right"), said())
        // a text that came with a PDF stays given also with nothing corrected, and is thrown away only on purpose
        T.give(java.io.File(dir, "texts"), "0001_L", listOf(Export.Said(floatArrayOf(0.1f, 0.1f, 0.5f, 0.1f, 0.5f, 0.13f, 0.1f, 0.13f), false, "came with it")), 1000, 2000)
        assertEquals(listOf("came with it"), said())
        assertTrue(T.correct(whole, listOf("came with it!"), emptySet())); assertEquals(listOf("came with it!"), said())
        assertTrue(T.correct(whole, listOf("came with it"), emptySet())); assertTrue(T.given(whole).isFile); assertEquals(listOf("came with it"), said())
        T.forget(whole); assertEquals(listOf("matehes", "a speck", "right"), said())
    }
    @Test fun pagesOfOneBookHaveOneSizeOnPaperHoweverLargeTheBookStoodInTheShot() {
        val E = shiroikuma.sosa.export.Export
        // the cut is a share of the page: 0.9 of its height high, whatever the height
        val heights = listOf(2241, 2451, 2614, 2742, 2997, 3229); val usual = E.usual(heights.dropLast(1))
        assertEquals(2614, usual)
        val onPaper = heights.map { h -> 0.9 * h * 72 / E.fineness(h, usual) }
        onPaper.forEach { assertEquals(onPaper[2], it, 1e-9) }
        assertEquals(E.FINE, E.fineness(usual, usual), 0.0)
        // nothing to go by: the usual fineness; and never beyond half or three times it
        assertEquals(E.FINE, E.fineness(0, usual), 0.0); assertEquals(E.FINE, E.fineness(2000, 0), 0.0); assertEquals(0, E.usual(emptyList()))
        assertEquals(E.FINE * 3, E.fineness(10 * usual, usual), 0.0); assertEquals(E.FINE * 0.5, E.fineness(usual / 10, usual), 0.0)
    }
    @Test
    fun aDoubtedReadingConfirmedByHandLosesItsMarkAndCanBeTakenBack() {
        val T = shiroikuma.sosa.work.Texts
        val dir = java.nio.file.Files.createTempDirectory("sure").toFile(); val work = java.io.File(dir, "work").apply { mkdirs() }
        val whole = java.io.File(work, "0001_L.bw.png").also { it.writeBytes(ByteArray(10)) }
        fun line(t: String, y: Int, s: Double) = org.json.JSONObject().put("t", t).put("s", s).put("u", false).put("q", org.json.JSONArray(listOf(100, y, 500, y, 500, y + 60, 100, y + 60)))
        fun read(first: String) = T.file(whole).writeText(org.json.JSONObject().put("of", T.mark(whole, 0, "")).put("turn", 0).put("width", 1000).put("height", 2000).put("language", "en")
            .put("lines", org.json.JSONArray().put(line(first, 200, 0.95)).put(line("sure of this", 400, 0.99)).put(line("far away.", 600, 0.9)).put(line("outside the cut", 1800, 0.5))).toString())
        read("doubted")
        // the cut leaves the last line out: it carries no mark on the page
        val page = shiroikuma.sosa.process.PageRecord("L", intArrayOf(0, 0, 1, 1), 0.0, done = true, cut = intArrayOf(0, 0, 1000, 1500))
        fun marked() = T.placed(whole, page, null, "").filter { it.doubted }.map { it.read }
        assertEquals(listOf("doubted", "far away."), marked()); assertEquals(2, T.marks(whole, page, null, "")); assertEquals(3, T.kept(whole)!!.doubt)
        // one line confirmed: its mark is gone, the page is still one that is read, and nothing is given
        assertTrue(T.confirm(whole, listOf("far away.")))
        assertEquals(listOf("doubted"), marked()); assertEquals(1, T.marks(whole, page, null, "")); assertEquals(2, T.kept(whole)!!.doubt)
        assertTrue(!T.given(whole).exists()); assertTrue(T.sure(whole).isFile); assertEquals(1.0, T.lines(whole)!!.lines[2].sure, 0.0)
        assertTrue(!T.confirm(whole, listOf("far away."))); assertEquals(1, T.steps(whole))
        // the whole page confirmed, and taken back step by step
        assertTrue(T.confirm(whole, marked())); assertEquals(0, T.marks(whole, page, null, "")); assertEquals(2, T.steps(whole))
        assertTrue(T.back(whole)); assertEquals(listOf("doubted"), marked())
        // a correction by hand and a confirmation stand side by side; a line corrected carries the hand's mark, not the doubt's
        assertTrue(T.correct(whole, listOf("Doubted", "sure of this", "far away.", "outside the cut"), emptySet())); assertEquals(emptyList<String>(), marked())
        assertTrue(T.back(whole)); assertEquals(listOf("doubted"), marked())
        // read anew after a remake: the same reading stays confirmed, another one is doubted again
        read("doubtful"); assertEquals(listOf("doubtful"), marked())
        assertTrue(T.back(whole)); assertTrue(!T.sure(whole).exists()); assertEquals(listOf("doubtful", "far away."), marked())
        // "Read the text again" throws the confirmations away with everything else
        assertTrue(T.confirm(whole, marked())); T.forget(whole); assertTrue(!T.sure(whole).exists()); assertEquals(0, T.steps(whole))
    }

    @Test
    fun thePagesSidesAreWrittenAndReadBack() {
        val w = 64; val h = 96; val bits = G4.encode(ByteArray(w * h) { 255.toByte() }, w, h)
        fun file(sides: String, pages: Int = 5): ByteArray = ByteArrayOutputStream().also { out ->
            val pdf = Pdf(out, "題 (1)", "白い熊", "test", "D:20261227120000", true, sides = sides)
            repeat(pages) { pdf.bilevel(w, h, bits, 100.0, 150.0) }
            pdf.close()
        }.toByteArray()
        fun peek(bytes: ByteArray) = java.io.File.createTempFile("sides", ".pdf").let { f -> f.writeBytes(bytes); shiroikuma.sosa.export.PdfPeek.read(f).also { f.delete() } }
        val marked = file("SRLRL")
        assertTrue(String(marked, Charsets.ISO_8859_1).contains("/SKSides (SRLRL)"))
        val found = peek(marked)
        assertEquals("SRLRL", found.sides); assertEquals("題 (1)", found.title); assertEquals(5, found.boxes.size)
        // written again with what was read, the file is the same
        assertArrayEquals(marked, file(found.sides))
        // a list that does not name every page, or names something else, is not written; a file without one says nothing
        assertTrue(!String(file("SRL"), Charsets.ISO_8859_1).contains("SKSides")); assertTrue(!String(file("SRLRX"), Charsets.ISO_8859_1).contains("SKSides"))
        assertEquals("", peek(file("")).sides)
        // a book of pages that all stand alone gets no list: a reader pairs such a file as any other
        val p = java.io.File("x.png")
        assertEquals("", Export.sides(listOf(Export.Page(p, true), Export.Page(p, true, side = "S"))))
        assertEquals("SLRS", Export.sides(listOf(Export.Page(p, true), Export.Page(p, true, side = "L"), Export.Page(p, true, side = "R"), Export.Page(p, true, side = "?"))))
    }

    @Test
    fun theNameOfTheFileIsInTheLibrarysForm() {
        val N = shiroikuma.sosa.export.BookName
        // 白い熊's own example (2026-12-27), with the semicolon 白い熊 then chose between title and subtitle
        assertEquals("Antická atletika; Zrození sportu (Jeon-Manuel Roubineau) -- [06][607][677] (2026) スポーツ.pdf",
            N.of("Antická atletika", "Zrození sportu", "Jeon-Manuel Roubineau", "cs", "2026-03-14", "スポーツ"))
        // … and as it was first given, with a comma set in the rules; a colon is a semicolon whatever the rules say
        val comma = shiroikuma.sosa.export.BookName.Rules(between = ", ")
        assertEquals("Antická atletika, Zrození sportu (Jeon-Manuel Roubineau) -- [06][607][677] (2026) スポーツ.pdf",
            N.of("Antická atletika", "Zrození sportu", "Jeon-Manuel Roubineau", "cs", "2026-03-14", "スポーツ", comma))
        assertEquals("A; B, S at 12;30 -- [06][607].pdf", N.of("A : B", "S at 12:30", "", "", "", "", comma))
        // several authors and tags; a colon in the title becomes a semicolon; a language with its region
        assertEquals("Olympijský mýtus; Hry (Vojtěch Jírovec & Martin Vait) -- [06][607][007] (1999) sport, dějiny.pdf",
            N.of("Olympijský mýtus: Hry", "", "Vojtěch Jírovec & Martin Vait", "en-GB", "1999", "sport , dějiny,"))
        // what the book does not have is left out with its brackets; the part that is always there stays
        assertEquals("相撲の本 -- [06][607].pdf", N.of("相撲の本", "", "", "", "", ""))
        assertEquals("T (A) -- [06][607] (2001).pdf", N.of("T", " ", "A", "fr", "in 2001", ""))
        // the rules as they are set: another part, another sign between the two titles, a language added
        val rules = shiroikuma.sosa.export.BookName.Rules("[1]", "; ", mapOf("fr" to "337"))
        assertEquals("T; S -- [1][337].pdf", N.of("T", "S", "", "FR", "", "", rules))
        assertEquals("T; S (A) x.pdf", N.of("T", "S", "A", "cs", "", "x", shiroikuma.sosa.export.BookName.Rules("", "; ", emptyMap())))
        // what a name cannot hold goes; a name is never empty
        assertEquals("a b c (d e) -- [06][607].pdf", N.of("a/b\\c?", "", "d|e", "", "", ""))
        assertEquals("book -- [06][607].pdf", N.of(" ", "", "", "", "", ""))
        // too long: the subtitle is shortened first, then the title; the rest stays whole
        val long = N.of("題".repeat(30), "副".repeat(100), "著者", "ja", "2020", "相撲")
        assertTrue(long.toByteArray(Charsets.UTF_8).size <= N.MOST); assertTrue(long.startsWith("題".repeat(30) + "; 副")); assertTrue(long.endsWith(" (著者) -- [06][607][227] (2020) 相撲.pdf"))
        val longer = N.of("題".repeat(120), "副".repeat(100), "著者", "ja", "2020", "相撲")
        assertTrue(longer.toByteArray(Charsets.UTF_8).size <= N.MOST); assertTrue(!longer.contains("副")); assertTrue(longer.startsWith("題題題")); assertTrue(longer.endsWith(" (著者) -- [06][607][227] (2020) 相撲.pdf"))
        // a name typed by hand
        assertEquals("My; book.pdf", N.typed(" My: book.PDF ")); assertEquals("x.pdf", N.typed("x")); assertEquals("book.pdf", N.typed("  "))
        // the numbers as the settings keep them
        assertEquals(N.NUMBERS, N.numbers(N.line(N.NUMBERS))); assertEquals(mapOf("fr" to "337"), N.numbers(" FR = 337 ;;=1;x="))
    }
}
