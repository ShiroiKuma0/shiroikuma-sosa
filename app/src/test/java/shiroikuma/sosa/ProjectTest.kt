package shiroikuma.sosa

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import shiroikuma.sosa.process.Sharpness
import shiroikuma.sosa.project.CaptureSize
import shiroikuma.sosa.project.FocusMode
import shiroikuma.sosa.project.Framing
import shiroikuma.sosa.project.Project
import shiroikuma.sosa.project.ProjectJson
import shiroikuma.sosa.project.Shot
import shiroikuma.sosa.project.nextArrow
import shiroikuma.sosa.project.uprightTurn

class ProjectTest {
    private fun shot(file: String, sharpness: Double = 100.0) =
        Shot(file = file, arrow = 90, rotation = 90, time = 1_700_000_000_000, focusMode = FocusMode.LOCKED, sharpness = sharpness, width = 4096, height = 3072, focusDioptres = 3.5f, focusWaitMs = 120, lamp = true)

    @Test
    fun aProjectComesBackAsItWasWritten() {
        val project = Project(
            id = "2026-12-20_10-00-00", name = "吾輩は猫である", created = 1_766_000_000_000, framing = Framing.SINGLE, rightFirst = false,
            captureSize = CaptureSize.LARGEST, arrow = 270, shots = listOf(shot("0001.jpg"), shot("0002.jpg", 42.5)), pages = "[{\"n\":1}]",
        )
        val back = ProjectJson.decode(project.id, ProjectJson.encode(project))
        assertNotNull(back)
        assertEquals(project.copy(pages = back!!.pages), back)
        assertEquals(1, org.json.JSONArray(back.pages).getJSONObject(0).getInt("n"))
    }

    @Test
    fun whatIsNotAProjectIsRefusedAndOddValuesTakeTheirDefaults() {
        assertNull(ProjectJson.decode("x", "not json"))
        val odd = ProjectJson.decode("x", """{"framing":"?","arrow":95,"shots":[{"file":"../evil.jpg"},{"file":"0003.jpg","arrow":-90,"focus_mode":"?"},7]}""")!!
        assertEquals("x", odd.name)
        assertEquals(Framing.SPREAD, odd.framing)
        assertTrue(!odd.rightFirst)
        // a book written before the switch was off by default said "on" without anybody having chosen it
        assertTrue(!ProjectJson.decode("x", """{"version":1,"right_first":true}""")!!.rightFirst)
        assertTrue(ProjectJson.decode("x", """{"version":2,"right_first":true}""")!!.rightFirst)
        assertEquals(90, odd.arrow)
        assertEquals(listOf("0003.jpg"), odd.shots.map { it.file })
        assertEquals(270, odd.shots[0].arrow)
        assertEquals(FocusMode.CONTINUOUS, odd.shots[0].focusMode)
        assertEquals(-1.0, odd.shots[0].sharpness, 0.0)
    }

    @Test
    fun theNextFileFollowsTheHighestNumberAlsoOfThoseOnTheirWay() {
        val empty = Project("p", "p", 0)
        assertEquals("0001.jpg", empty.nextFile())
        val some = empty.copy(shots = listOf(shot("0001.jpg"), shot("0007.jpg")))
        assertEquals("0008.jpg", some.nextFile())
        assertEquals("0010.jpg", some.nextFile(setOf("0008.jpg", "0009.jpg")))
    }

    @Test
    fun theArrowTurnsByQuartersAndThePageComesUpright() {
        assertEquals(listOf(90, 180, 270, 0), listOf(0, 90, 180, 270).map { nextArrow(it) })
        // The picture stands as the screen showed it after its own rotation; the arrow is then turned back.
        assertEquals(90, uprightTurn(90, 0))
        assertEquals(0, uprightTurn(90, 90))
        assertEquals(270, uprightTurn(90, 180))
        assertEquals(180, uprightTurn(90, 270))
        assertEquals(270, uprightTurn(0, 90))
    }

    @Test
    fun aShotFarBelowTheMiddleSharpnessCountsAsBlurred() {
        val book = Project("p", "p", 0, shots = listOf(shot("1.jpg", 100.0), shot("2.jpg", 120.0), shot("3.jpg", 40.0), shot("4.jpg", -1.0)))
        assertEquals(100.0, book.medianSharpness, 0.0)
        assertTrue(book.blurred(book.shots[2], 50))
        assertFalse(book.blurred(book.shots[0], 50))
        // A shot not yet measured is not called blurred.
        assertFalse(book.blurred(book.shots[3], 50))
        assertEquals(-1.0, Project("q", "q", 0).medianSharpness, 0.0)
    }

    @Test
    fun whereThePrintsEdgesAreMeasuredTheyDecideWhatIsBlurred() {
        val book = Project("p", "p", 0, shots = listOf(shot("1.jpg", 100.0), shot("2.jpg", 120.0), shot("3.jpg", 40.0)))
        // Little print gives a low sharpness, but steep edges: not blurred. Much print with flat edges: blurred.
        assertFalse(book.blurred(book.shots[2].copy(edge = 0.35), 50))
        assertTrue(book.blurred(book.shots[1].copy(edge = 0.22), 50))
        // between the two: the soft shots of 2026-12-20 lay at 0.30 and under, the sharp ones at 0.34 and above
        assertTrue(book.blurred(book.shots[1].copy(edge = 0.30), 50))
        // Too little print to judge is never called blurred.
        assertFalse(book.blurred(book.shots[2].copy(edge = shiroikuma.sosa.process.Sharpness.NO_PRINT), 50))
        val again = ProjectJson.decode("p", ProjectJson.encode(book.copy(pageNumbers = false, shots = listOf(book.shots[0].copy(edge = 0.27)))))!!
        assertFalse(again.pageNumbers)
        assertEquals(0.27, again.shots[0].edge, 1e-9)
    }

    @Test
    fun theEdgeFigureFallsWhenPrintIsBlurredAndIgnoresHowMuchPrintThereIs() {
        val w = 320; val h = 320
        fun page(lines: Int): IntArray = IntArray(w * h) { i -> val x = i % w; val y = i / w; if (y / 20 < lines && y % 20 in 6..9 && x in 40..280 && (x / 4) % 2 == 0) 40 else 220 }
        fun soften(a: IntArray): IntArray = IntArray(w * h) { i ->
            val x = i % w; val y = i / w; var sum = 0; var n = 0
            for (dy in -3..3) for (dx in -3..3) { val xx = x + dx; val yy = y + dy; if (xx in 0 until w && yy in 0 until h) { sum += a[yy * w + xx]; n++ } }
            sum / n
        }
        val sharpness = shiroikuma.sosa.process.Sharpness
        val full = sharpness.edge(page(16), w, h); val few = sharpness.edge(page(3), w, h); val soft = sharpness.edge(soften(page(16)), w, h)
        assertTrue(full > 0.4)
        assertEquals(full, few, 0.05)
        assertTrue(soft < full * 0.6)
        assertEquals(sharpness.NO_PRINT, sharpness.edge(IntArray(w * h) { 220 }, w, h), 0.0)
    }

    @Test
    fun theSizeSetForTheBookTravelsInItsFile() {
        val book = Project("p", "p", 0, baseWide = 0.55, baseHigh = 0.93)
        assertEquals(listOf(0.55, 0.93), ProjectJson.decode("p", ProjectJson.encode(book))!!.base!!.toList())
        assertEquals(null, ProjectJson.decode("p", ProjectJson.encode(book.copy(baseWide = 0.0, baseHigh = 0.0)))!!.base)
        assertEquals(null, ProjectJson.decode("p", ProjectJson.encode(book.copy(baseWide = 99.0)))!!.base)
    }

    @Test
    fun aKindSetByHandStaysWhenThePageIsTakenAgain() {
        fun shot(file: String, time: Long) = Shot(file, 0, 0, time, FocusMode.CONTINUOUS)
        val colour = shiroikuma.sosa.process.Fix.COLOUR
        val cut = shiroikuma.sosa.process.Fix("a.jpg", 1, "S", cut = intArrayOf(1, 2, 3, 4), kind = colour, turn = 1)
        val book = Project("p", "p", 0, shots = listOf(shot("a.jpg", 1), shot("b.jpg", 1)), fixes = listOf(cut, shiroikuma.sosa.process.Fix("b.jpg", 1, "L", kind = colour), shiroikuma.sosa.process.Fix("b.jpg", 1, "R", turn = 1)))
        // the whole shot: its kind stays, what counted in the old picture falls — and again at the next retake
        val again = book.with(shot("a.jpg", 2)).with(shot("a.jpg", 3))
        assertEquals(colour, again.fix("a.jpg", "S")!!.kind)
        assertEquals(null, again.fix("a.jpg", "S")!!.cut)
        assertEquals(0, again.fix("a.jpg", "S")!!.turn)
        assertEquals(colour, again.fix("b.jpg", "L")!!.kind)
        // one page of a spread: the new shot has the kind of the page it stands in for, whichever way it is found
        val one = book.retaken(shot("n.jpg", 5), "b.jpg", "L")
        assertEquals(listOf(colour, colour), listOf("L", "S").map { one.fix("n.jpg", it)!!.kind })
        assertEquals(null, book.retaken(shot("n.jpg", 5), "b.jpg", "R").fix("n.jpg", "R"))
        // a correction that had already fallen does not come back
        assertEquals(null, book.copy(fixes = listOf(cut.copy(time = 0))).with(shot("a.jpg", 2)).fix("a.jpg", "S"))
    }

    @Test
    fun onePageOfASpreadTakenAgainLeavesTwoShotsOfOnePageEach() {
        fun shot(file: String) = Shot(file, 0, 0, 1, FocusMode.CONTINUOUS)
        val book = Project("p", "p", 0, shots = listOf(shot("a.jpg"), shot("b.jpg"), shot("c.jpg")))
        // the left page is read first: its new shot stands before the old one, which keeps its right page
        val left = book.retaken(shot("n.jpg"), "b.jpg", "L")
        assertEquals(listOf("a.jpg", "n.jpg", "b.jpg", "c.jpg"), left.shots.map { it.file })
        assertEquals(listOf("", "L", "R", ""), left.shots.map { it.only })
        // the right page: behind it — and before it in a book read from the right
        assertEquals(listOf("a.jpg", "b.jpg", "n.jpg", "c.jpg"), book.retaken(shot("n.jpg"), "b.jpg", "R").shots.map { it.file })
        assertEquals(listOf("a.jpg", "n.jpg", "b.jpg", "c.jpg"), book.copy(rightFirst = true).retaken(shot("n.jpg"), "b.jpg", "R").shots.map { it.file })
        // it travels in the book's file, and the old shot is whole again when the new one is deleted
        val again = ProjectJson.decode("p", ProjectJson.encode(left))!!
        assertEquals(listOf("", "L", "R", ""), again.shots.map { it.only })
        assertEquals(listOf("", "b.jpg", "n.jpg", ""), again.shots.map { it.mate })
        assertEquals(listOf("", "", ""), again.without(setOf("n.jpg")).shots.map { it.only })
        assertEquals(listOf("a.jpg", "b.jpg", "c.jpg", "n.jpg"), book.retaken(shot("n.jpg"), "gone.jpg", "L").shots.map { it.file })
    }

    @Test
    fun brightSpecksInThePaperDoNotMakeSharpPrintSoft() {
        // Grey print on a paper with a texture: single points far brighter than the paper around them. The paper's
        // level is the paper's, not the specks' — the figure stays where it is without them, and above the limit.
        val w = 320; val h = 320
        fun page(specks: Boolean): IntArray = IntArray(w * h) { i ->
            val x = i % w; val y = i / w
            if (y % 20 in 6..9 && x in 40..280 && (x / 4) % 2 == 0) 90 else if (specks && (x * 7 + y * 13) % 11 == 0) 215 else 160
        }
        val plain = Sharpness.edge(page(false), w, h); val mottled = Sharpness.edge(page(true), w, h)
        assertTrue(plain > 0.4)
        assertEquals(plain, mottled, 0.03)
    }

    @Test
    fun sharpEdgesGiveAHigherFigureThanSmoothOnes() {
        val w = 64
        val h = 64
        val flat = IntArray(w * h) { 128 }
        val stripes = IntArray(w * h) { i -> if ((i % w) / 2 % 2 == 0) 0 else 255 }
        val ramp = IntArray(w * h) { i -> (i % w) * 4 }
        assertEquals(0.0, Sharpness.laplacianVariance(flat, w, h), 0.0)
        assertTrue(Sharpness.laplacianVariance(stripes, w, h) > 1000.0)
        assertTrue(Sharpness.laplacianVariance(ramp, w, h) < 1.0)
        assertEquals(0.0, Sharpness.laplacianVariance(IntArray(4), 2, 2), 0.0)
        assertEquals(listOf(0, 255, 76), Sharpness.luma(intArrayOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF0000.toInt())).toList())
    }

    @Test
    fun anOutlineByHandComesBackAndTakesTheCutsOfItsPagesAlong() {
        val book = Project(id = "b", name = "b", created = 1, shots = listOf(shot("0001.jpg"), shot("0002.jpg")))
            .fixed("0001.jpg", "L") { it.copy(cut = intArrayOf(10, 20, 300, 400), out = true) }
            .fixed("0002.jpg", "L") { it.copy(cut = intArrayOf(1, 2, 3, 4)) }
            .outlined("0001.jpg", doubleArrayOf(1.0, 2.0, 900.0, 3.0, 901.0, 700.0, 4.0, 699.0), 0.48)
        val back = ProjectJson.decode(book.id, ProjectJson.encode(book))!!
        assertEquals("1,2,900,3,901,700,4,699|4800", back.outline("0001.jpg")!!.sign)
        assertNull(back.outline("0002.jpg"))
        // the cut of the shot's page counted in a picture that is made anew: it is gone, what else was set stays
        assertNull(back.fix("0001.jpg", "L")!!.cut); assertTrue(back.fix("0001.jpg", "L")!!.out)
        assertEquals(listOf(1, 2, 3, 4), back.fix("0002.jpg", "L")!!.cut!!.toList())
        // taken back, and gone with a shot taken again
        assertNull(back.outlined("0001.jpg", null, -1.0).outline("0001.jpg"))
        assertNull(back.copy(shots = listOf(shot("0001.jpg").copy(time = 9), shot("0002.jpg"))).outline("0001.jpg"))
    }

    @Test
    fun theOrderOfTheShotsIsTheBooksOwn() {
        val book = Project(id = "b", name = "b", created = 1, shots = listOf(shot("0001.jpg"), shot("0002.jpg"), shot("0003.jpg")))
        fun names(p: Project) = p.shots.map { it.file.take(4).toInt() }
        // a new shot goes to the end, or behind the shot it is to follow; a shot taken again keeps its place
        assertEquals(listOf(1, 2, 3, 4), names(book.with(shot("0004.jpg"))))
        assertEquals(listOf(1, 4, 2, 3), names(book.with(shot("0004.jpg"), "0001.jpg")))
        assertEquals(listOf(1, 2, 3, 4), names(book.with(shot("0004.jpg"), "0009.jpg")))
        val again = book.with(shot("0002.jpg").copy(time = 7), "0003.jpg")
        assertEquals(listOf(1, 2, 3), names(again)); assertEquals(7L, again.shots[1].time)
        // moved shots keep their order among themselves
        assertEquals(listOf(3, 1, 2), names(book.moved(setOf("0003.jpg"), "0001.jpg")))
        assertEquals(listOf(2, 1, 3), names(book.moved(setOf("0001.jpg", "0003.jpg"), null)))
        assertEquals(listOf(2, 1, 3), names(book.moved(setOf("0001.jpg", "0003.jpg"), "0003.jpg")))
        assertEquals(listOf(1, 3, 2), names(book.moved(setOf("0002.jpg"), null)))
        val back = ProjectJson.decode("b", ProjectJson.encode(book.moved(setOf("0003.jpg"), "0001.jpg")))!!
        assertEquals(listOf(3, 1, 2), names(back))
    }

    @Test
    fun aCorrectionByHandComesBackAndGoesWithItsShot() {
        val book = Project(id = "b", name = "b", created = 1, shots = listOf(shot("0001.jpg"), shot("0002.jpg")))
            .fixed("0001.jpg", "L") { it.copy(cut = intArrayOf(10, 20, 300, 400)) }
            .fixed("0002.jpg", "R") { it.copy(kind = shiroikuma.sosa.process.Fix.COLOUR, out = true, turn = 3, erase = listOf(intArrayOf(1, 2, 30, 40), intArrayOf(5, 6, 70, 80))) }
            .fixed("0009.jpg", "L") { it.copy(out = true) }      // no such shot
        assertEquals(2, book.fixes.size)
        val back = ProjectJson.decode(book.id, ProjectJson.encode(book))!!
        assertEquals(listOf(10, 20, 300, 400), back.fix("0001.jpg", "L")!!.cut!!.toList())
        assertTrue(back.fix("0002.jpg", "R")!!.out)
        assertEquals(shiroikuma.sosa.process.Fix.COLOUR, back.fix("0002.jpg", "R")!!.kind)
        assertEquals(3, back.fix("0002.jpg", "R")!!.turn)
        assertEquals(listOf(listOf(1, 2, 30, 40), listOf(5, 6, 70, 80)), back.fix("0002.jpg", "R")!!.erase.map { it.toList() })
        assertEquals("3:1,2,30,40;5,6,70,80", back.fix("0002.jpg", "R")!!.hand)
        assertEquals("", back.fix("0001.jpg", "L")!!.hand)
        assertNull(back.fix("0001.jpg", "R"))
        // set back to nothing, a correction is gone
        assertNull(back.fixed("0001.jpg", "L") { it.copy(cut = null) }.fix("0001.jpg", "L"))
        // a shot taken again has another time: what was set for its pages no longer stands, and is dropped at the next change
        val again = back.copy(shots = listOf(shot("0001.jpg").copy(time = 5), shot("0002.jpg")))
        assertNull(again.fix("0001.jpg", "L"))
        assertEquals(1, again.fixed("0002.jpg", "R") { it.copy(out = false) }.fixes.size)
    }

    @Test
    fun theLookSetByHandComesBackAndIsPartOfWhatAPageWasMadeWith() {
        val grey = shiroikuma.sosa.process.Fix.GREY
        val book = Project(id = "b", name = "b", created = 1, shots = listOf(shot("0001.jpg"), shot("0002.jpg")))
            .fixed("0001.jpg", "L") { it.copy(tilt = -23, dark = 40) }
            .fixed("0001.jpg", "R") { it.copy(kind = grey, bright = 10, contrast = -20, sat = 30, paper = 60, turn = 1) }
            .fixed("0002.jpg", "L") { it.copy(kind = grey) }
        val back = ProjectJson.decode(book.id, ProjectJson.encode(book))!!
        val left = back.fix("0001.jpg", "L")!!; val right = back.fix("0001.jpg", "R")!!
        assertEquals(listOf(-23, 40), listOf(left.tilt, left.dark))
        assertEquals(listOf(10, -20, 30, 60), listOf(right.bright, right.contrast, right.sat, right.paper))
        assertEquals(grey, right.kind)
        assertTrue(left.toned && left.shaped && right.toned)
        // a page's record keeps what it was made with: any of it changed, the page is made anew
        assertEquals("|-23|40|0,0,0,0|", left.hand)
        assertEquals("1:|0|0|10,-20,30,60|g", right.hand)
        assertEquals("|0|0|0,0,0,0|g", back.fix("0002.jpg", "L")!!.hand)
        // only the fine turn taken back: the weight of the print stays; all of it taken back, the correction is gone
        assertEquals("|0|40|0,0,0,0|", back.fixed("0001.jpg", "L") { it.copy(tilt = 0) }.fix("0001.jpg", "L")!!.hand)
        assertNull(back.fixed("0001.jpg", "L") { it.copy(tilt = 0, dark = 0) }.fix("0001.jpg", "L"))
    }
}

class CaptureLayoutTest {
    private fun area(height: Float) = height * height * 3 / 4

    @Test
    fun thePictureIsAsLargeAsEachStateOfTheFoldAllows() {
        // Folded, upright: the picture takes the whole width, the rest lies under it.
        val foldedUnder = shiroikuma.sosa.capture.pictureUnder(336f, 709f)
        assertEquals(448f, foldedUnder, 0.01f)
        assertTrue(area(foldedUnder) > area(shiroikuma.sosa.capture.pictureBeside(336f, 709f)))
        // Half open, nearly square: the picture takes the whole height, the rest lies beside it.
        val halfBeside = shiroikuma.sosa.capture.pictureBeside(683f, 710f)
        assertEquals(710f, halfBeside, 0.01f)
        assertTrue(area(halfBeside) > area(shiroikuma.sosa.capture.pictureUnder(683f, 710f)))
        // Unfolded, upright: under again, as high as the strip for the rest allows.
        val openUnder = shiroikuma.sosa.capture.pictureUnder(744f, 1061f)
        assertEquals(861f, openUnder, 0.01f)
        assertTrue(area(openUnder) > area(shiroikuma.sosa.capture.pictureBeside(744f, 1061f)))
        // No room at all gives no picture, never a negative one.
        assertEquals(0f, shiroikuma.sosa.capture.pictureUnder(100f, 100f), 0f)
    }

    @Test
    fun aShotWhoseMiddleStandsAtTheLimitIsBurntOut() {
        val w = 40; val h = 40
        val paper = IntArray(w * h) { 0xFFD8D0C0.toInt() }
        assertEquals(0.0, Sharpness.burnt(paper, w, h), 0.0)
        // red and green at the limit, blue not: the yellow paper of a burnt-out page
        val glare = IntArray(w * h) { i -> if ((i / w) in 10 until 30 && (i % w) in 10 until 30 && i % 5 != 0) 0xFFFFFCD0.toInt() else 0xFF303030.toInt() }
        assertEquals(0.8, Sharpness.burnt(glare, w, h), 0.01)
        assert(Sharpness.burnt(glare, w, h) >= Sharpness.BURNT)
    }

    @Test
    fun theLanguageOfABookAndOfAPageIsKept() {
        val fix = shiroikuma.sosa.process.Fix("0001.jpg", 5, "L", language = "ru")
        assertTrue(!fix.empty && !fix.shaped)
        val book = Project("p", "p", 0, language = "ja", fixes = listOf(fix))
        val back = ProjectJson.decode("p", ProjectJson.encode(book))!!
        assertEquals("ja", back.language); assertEquals("ru", back.fixes.single().language)
        // a book from before has none, and what is no code is not taken
        assertEquals("", ProjectJson.decode("p", """{"version":2,"name":"p","created":0}""")!!.language)
        assertEquals("", ProjectJson.decode("p", """{"version":2,"name":"p","created":0,"language":"../x"}""")!!.language)
    }

    @Test fun theTagsOfABookComeBackOutOfItsFile() {
        val tags = shiroikuma.sosa.export.Tags(title = "Mirror of <Modernity> & more", author = "Stephen Vlastos & 白い熊", tags = "日本, 歴史", language = "en", published = "2026-12-20", date = "2026-12", publisher = "Univ. of California Press")
        val out = java.io.ByteArrayOutputStream()
        val pdf = shiroikuma.sosa.export.Pdf(out, tags.title, tags.author, "test", "D:20261220150000", false, tags)
        pdf.close()
        val file = java.io.File.createTempFile("tags", ".pdf"); file.writeBytes(out.toByteArray())
        try {
            val found = shiroikuma.sosa.export.PdfPeek.read(file)
            assertEquals(tags, found.tags)
            assertEquals(tags.title, found.title)
            // and written again from what was read, the block is the same
            assertArrayEquals(shiroikuma.sosa.export.Xmp.write(tags), shiroikuma.sosa.export.Xmp.write(found.tags))
        } finally { file.delete() }
        // what Calibre writes: lists with line breaks, a moment in place of a day
        val calibre = "<dc:creator>\n<rdf:Seq>\n<rdf:li>A B</rdf:li>\n<rdf:li>C D</rdf:li>\n</rdf:Seq>\n</dc:creator><dc:date><rdf:Seq><rdf:li>2026-12-20T00:00:00+01:00</rdf:li></rdf:Seq></dc:date><dc:publisher>\n<rdf:Bag/>\n</dc:publisher><calibre:timestamp>2026-12-20T15:00:27+01:00</calibre:timestamp>"
        val read = shiroikuma.sosa.export.Xmp.read(calibre)
        assertEquals("A B & C D", read.author); assertEquals("2026-12-20", read.published); assertEquals("2026-12-20", read.date); assertEquals("", read.publisher)
    }

    @Test
    fun aSideSetByHandIsKeptInTheBookAndStaysWhenThePageIsTakenAgain() {
        fun shot(file: String, time: Long) = Shot(file, 0, 0, time, FocusMode.CONTINUOUS)
        val book = Project("p", "p", 0, shots = listOf(shot("a.jpg", 1), shot("b.jpg", 1))).fixed("a.jpg", "S") { it.copy(face = "L", turn = 1) }.fixed("b.jpg", "S") { it.copy(face = "R") }
        val back = ProjectJson.decode("p", ProjectJson.encode(book))!!
        assertEquals("L", back.fix("a.jpg", "S")!!.face); assertEquals("R", back.fix("b.jpg", "S")!!.face)
        // a retake: the page lies where it lay, what counted in the old picture falls
        val again = back.with(shot("a.jpg", 2))
        assertEquals("L", again.fix("a.jpg", "S")!!.face); assertEquals(0, again.fix("a.jpg", "S")!!.turn)
        // taken back, nothing is kept of it
        assertNull(back.fixed("b.jpg", "S") { it.copy(face = "") }.fix("b.jpg", "S"))
        // an odd side in the file is none
        assertNull(ProjectJson.decode("p", ProjectJson.encode(book).replace(Regex("\"face\"\\s*:\\s*\"R\""), "\"face\":\"X\""))!!.fix("b.jpg", "S"))
    }

    @Test
    fun singlePagesArePairedTwoByTwo() {
        val F = shiroikuma.sosa.project.Facing
        fun pages(s: String) = s.map { c -> when (c) { 'w' -> shiroikuma.sosa.project.Facing.Page("S", wide = true); 'o' -> shiroikuma.sosa.project.Facing.Page("S", out = true); 'L', 'R' -> shiroikuma.sosa.project.Facing.Page(c.toString()); else -> shiroikuma.sosa.project.Facing.Page("S") } }
        fun said(l: List<String?>) = l.joinToString("") { it ?: "-" }
        // the picked pages: two by two, an odd one alone; a book read from the right has its right page first
        assertEquals(listOf("L", "R", "L", "R"), F.pairs(4, false)); assertEquals(listOf("L", "R", "S"), F.pairs(3, false)); assertEquals(listOf("R", "L"), F.pairs(2, true)); assertEquals(listOf("S"), F.pairs(1, false))
        // the whole book: the cover alone, the pages behind it in pairs, the last one alone where it has no second
        assertEquals("SLRLRS", said(F.run(pages("ssssss"), 0, true, true, false)))
        assertEquals("LRLRLR", said(F.run(pages("ssssss"), 0, true, false, false)))
        assertEquals("SRLRLS", said(F.run(pages("ssssss"), 0, true, true, true)))
        // photographed spreads stay as they are, and the pairs begin anew behind them; a wide page stands alone; a page left out is not counted
        assertEquals("S--LR--S", said(F.run(pages("sLRssLRs"), 0, true, true, false)))
        assertEquals("SLRSLR", said(F.run(pages("ssswss"), 0, true, true, false)))
        assertEquals("SL-RS", said(F.run(pages("ssoss"), 0, true, true, false)))
        assertEquals("-SLR", said(F.run(pages("osss"), 0, true, true, false)))
        // from a page on: up to the next photographed spread, and the first of them is no cover
        assertEquals("--LRS---", said(F.run(pages("sssssLRs"), 2, false, false, false)))
        assertEquals("-LR", said(F.run(pages("sss"), 1, false, true, false)))
        // what the sides come to
        assertEquals(2, F.count("SLRLRLSR".map { it.toString() }, false)); assertEquals(1, F.count("SLRLR".map { it.toString() }, true)); assertEquals(2, F.count("SRLRL".map { it.toString() }, true))
    }

    @Test
    fun aSubtitleIsKeptAndStandsBehindTheTitle() {
        val book = Project("p", "Antická atletika", 0, subtitle = " Zrození sportu ")
        assertEquals("Antická atletika: Zrození sportu", book.full); assertEquals("Antická atletika", book.copy(subtitle = " ").full)
        assertEquals(" Zrození sportu ", ProjectJson.decode("p", ProjectJson.encode(book))!!.subtitle)
        assertEquals("", ProjectJson.decode("p", ProjectJson.encode(book).replace(Regex("\"subtitle\"\\s*:\\s*\"[^\"]*\",?"), ""))!!.subtitle)
    }

    @Test
    fun twoPagesInARowArePairedByHand() {
        val F = shiroikuma.sosa.project.Facing
        // two single pages: the earlier is the left one, whichever was named first
        assertEquals(listOf(null, "L", "R", null), F.pair(listOf("S", "S", "S", "S"), 1, 2, false)); assertEquals(listOf(null, "L", "R", null), F.pair(listOf("S", "S", "S", "S"), 2, 1, false))
        // a book read from the right
        assertEquals(listOf("R", "L"), F.pair(listOf("S", "S"), 0, 1, true))
        // a page between them that is not in the file does not part them; one that is does
        assertEquals(listOf("L", null, "R"), F.pair(listOf("S", "", "S"), 0, 2, false)); assertEquals(null, F.pair(listOf("S", "S", "S"), 0, 2, false))
        // a page with itself, a page that is not in the file, a place that is not there
        assertEquals(null, F.pair(listOf("S", "S"), 1, 1, false)); assertEquals(null, F.pair(listOf("S", ""), 0, 1, false)); assertEquals(null, F.pair(listOf("S", "S"), 1, 2, false))
        // the page that one of them faced until now stands alone: L R L R, the middle two paired
        val to = F.pair(listOf("L", "R", "L", "R"), 1, 2, false)!!
        assertEquals(listOf("S", "L", "R", "S"), to)
        assertEquals(listOf(F.ALONE, F.FIRST, F.SECOND, F.ALONE), F.joined(to.map { it!! }, false).toList())
        // two pages that are a pair already stay one, and nothing else moves
        assertEquals(listOf(null, "L", "R"), F.pair(listOf("S", "L", "R"), 1, 2, false))
        // a left page without the other, paired with the page behind it
        assertEquals(listOf("L", "R", null), F.pair(listOf("L", "S", "S"), 0, 1, false))
    }
}
