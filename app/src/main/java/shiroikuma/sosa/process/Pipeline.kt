package shiroikuma.sosa.process

import org.fairscan.imageprocessing.ColorMode
import org.fairscan.imageprocessing.enhanceCapturedImage
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfInt
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import java.io.File

/**
 * The way from a shot to its pages, in three passes:
 *  1. per shot — the book's outline, the flattened spread, the fold, how much colour each page holds;
 *  2. per shot, once the book has said which pages are colour pages — every page flattened by its own edges, levelled
 *     by its text lines and filtered; a colour page is cut at once, a text page's print is measured;
 *  3. per book — running heads, the usual frame, and the cut of every text page.
 * The originals are only read. [work] takes what the passes hand to each other, [pages] the results.
 */
class Pipeline(private val segmenter: Segmenter, private val work: File, private val pages: File) {
    private fun write(file: File, m: Mat, vararg params: Int) {
        file.parentFile?.mkdirs()
        val fresh = File(file.parentFile, "new-" + file.name)       // written beside and moved over, so that a stop in the middle leaves no half picture
        val p = MatOfInt(*params)
        val ok = Imgcodecs.imwrite(fresh.absolutePath, m, p); p.release()
        if (!ok || !fresh.renameTo(file)) { fresh.delete(); throw IllegalStateException("cannot write ${file.name}") }
    }

    private fun mask(name: String) = File(work, "$name.mask.png")
    private fun fingers(name: String) = File(work, "$name.fingers.png")
    private fun clean(name: String, side: String) = File(work, "${name}_$side.bw.png")
    private fun ink(name: String, side: String) = File(work, "${name}_$side.ink.png")
    private fun whole(name: String, side: String) = File(work, "${name}_$side.colour.jpg")

    /** Pass 1 for the upright [picture] of a shot. */
    fun first(shot: String, time: Long, picture: Mat, single: Boolean, by: Outline? = null, only: String = ""): ShotRecord {
        val (mask, quad) = if (by != null) Spread.byHand(picture, by.quad) to by.quad else Spread.find(picture, segmenter) ?: return ShotRecord(shot, time, false, foundBy = FOUND_BY)
        Breath.take()
        val flat = Spread.flat(picture, mask, quad)
        try {
            Breath.take()
            val info = Spread.analyse(flat, quad, single, by?.fold, only)
            val rec = ShotRecord(shot, time, true, quad, info.width, info.height, info.fold, foundBy = FOUND_BY, hand = by?.sign ?: "", only = only, pages = info.pages.map { PageRecord(it.side.toString(), it.rect, it.colour, within = it.within, tones = it.tones, paper = it.paper) })
            write(mask(rec.name), mask)
            // the finger mask goes with it: the second pass reads it instead of measuring the spread's colour a second time
            info.fingers?.let { try { write(fingers(rec.name), it) } finally { it.release() } }
            return rec
        } finally { flat.release(); mask.release() }
    }

    /**
     * The measures of the grey tones ([Tones]) and of the paper ([Spread.paper]) alone, for a record made before they were taken: the spread is laid flat from the
     * mask and the outline that are there, and nothing else of the record changes. Null where the mask is gone.
     */
    fun tones(rec: ShotRecord, picture: Mat): ShotRecord? = bag { b ->
        val mask = Imgcodecs.imread(mask(rec.name).absolutePath, Imgcodecs.IMREAD_GRAYSCALE)
        if (mask.empty()) { mask.release(); return@bag null }
        b.own(mask)
        val flat = Spread.flat(picture, mask, rec.quad)
        try {
            Breath.take()
            val fingers = b.own(fingerMask(rec.name, flat) ?: run { val chroma = b.own(Spread.chroma(flat)); Breath.take(); Spread.fingers(flat, chroma) })
            rec.copy(pages = rec.pages.map { it.copy(tones = Tones.share(flat, it.rect, fingers), paper = Spread.paper(flat, it.rect)) })
        } finally { flat.release() }
    }

    /** The finger mask as the first pass left it, where it is there and fits the spread. */
    private fun fingerMask(name: String, flat: Flat): Mat? = fingers(name).takeIf { it.exists() }?.let { Imgcodecs.imread(it.absolutePath, Imgcodecs.IMREAD_GRAYSCALE) }
        ?.let { m -> if (!m.empty() && kotlin.math.abs(m.cols() - flat.w / Spread.FINGER_SCALE.toDouble()) <= 1 && kotlin.math.abs(m.rows() - flat.h / Spread.FINGER_SCALE.toDouble()) <= 1) m else { m.release(); null } }

    /** Pass 1 for a page that came as it is ([Given]): nothing is looked for — the picture is the page, and says what it is. */
    fun given(shot: String, time: Long, picture: Mat): ShotRecord {
        val w = picture.cols(); val h = picture.rows()
        return ShotRecord(shot, time, true, doubleArrayOf(0.0, 0.0, w.toDouble(), 0.0, w.toDouble(), h.toDouble(), 0.0, h.toDouble()), w, h, -1, foundBy = FOUND_BY, given = true,
            pages = listOf(PageRecord("S", intArrayOf(0, 0, w, h), Given.kind(picture))))
    }

    /**
     * Pass 2 for such a page, read from [original]. As a picture ([colour]) it is kept as it came — a JPEG byte for byte; as
     * print it is its black-and-white picture: its own two tones where it has only those, else what the filter makes of it.
     */
    fun givenPage(rec: ShotRecord, picture: Mat, original: File, colour: Boolean, local: Boolean): ShotRecord {
        val p = rec.pages.firstOrNull() ?: return rec
        if (made(p, colour, local)) return rec
        val all = intArrayOf(0, 0, picture.cols(), picture.rows())
        val next = try {
            if (colour) {
                val file = "${rec.name}_S.jpg"
                val jpeg = original.inputStream().use { val head = ByteArray(2); it.read(head) == 2 && (head[0].toInt() and 0xFF) == 0xFF && (head[1].toInt() and 0xFF) == 0xD8 }
                if (jpeg) { pages.mkdirs(); work.mkdirs(); original.copyTo(whole(rec.name, "S"), overwrite = true); original.copyTo(File(pages, file), overwrite = true) }
                else { write(whole(rec.name, "S"), picture, Imgcodecs.IMWRITE_JPEG_QUALITY, 96); write(File(pages, file), picture, Imgcodecs.IMWRITE_JPEG_QUALITY, 92) }
                clean(rec.name, "S").delete(); ink(rec.name, "S").delete(); File(pages, "${rec.name}_S.png").delete()
                p.copy(colour = true, local = local, done = true, page = all, file = file, cut = all, own = all, how = Cut.COLOUR, box = null, kept = null, trim = null, leftOut = false, hand = "", grey = false, error = "")
            } else bag { b ->
                val bw = if (p.share == Given.TEXT) {
                    val grey = if (picture.channels() == 1) picture else b.mat().also { Imgproc.cvtColor(picture, it, Imgproc.COLOR_BGR2GRAY) }
                    b.mat().also { Imgproc.threshold(grey, it, 127.0, 255.0, Imgproc.THRESH_BINARY) }
                } else b.own(enhanceCapturedImage(picture, ColorMode.BLACK_AND_WHITE, ColorMode.GRAYSCALE, 0L))
                check(bw.size() == picture.size() && bw.channels() == 1) { "the filter changed the picture's shape" }
                write(clean(rec.name, "S"), bw)
                ink(rec.name, "S").delete(); File(pages, "${rec.name}_S.jpg").delete(); whole(rec.name, "S").delete()
                p.copy(colour = false, local = local, done = true, page = all, box = null, file = "", cut = null, own = null, kept = null, trim = null, how = "", leftOut = false, hand = "", grey = false, error = "")
            }
        } catch (e: Throwable) { p.copy(colour = colour, local = local, done = true, file = "", error = e.toString().take(200)) }
        return rec.copy(pages = listOf(next))
    }

    /**
     * Pass 2 for a shot: its pages made with the book's decisions — [colour] for each page, [local] for the levelling.
     * A page that fails keeps its reason and does not stop the others.
     */
    fun second(rec: ShotRecord, picture: Mat, colour: List<Boolean>, local: Boolean): ShotRecord = bag { b ->
        val mask = b.own(Imgcodecs.imread(mask(rec.name).absolutePath, Imgcodecs.IMREAD_GRAYSCALE))
        check(!mask.empty()) { "the paper mask is missing" }
        val flat = Spread.flat(picture, mask, rec.quad)
        Steps.mark("flat")
        try {
            Breath.take()
            // the finger mask as the first pass left it; a book made by an older build has none, and it is worked out here
            val fingers = b.own(fingerMask(rec.name, flat) ?: run { val chroma = b.own(Spread.chroma(flat)); Breath.take(); Spread.fingers(flat, chroma) })
            Steps.mark("fingers")
            rec.copy(pages = rec.pages.mapIndexed { i, p ->
                // a page that stands as the book wants it is not made a second time
                if (made(p, colour[i], local)) p else try { page(rec, p.copy(colour = colour[i], local = local, error = ""), flat, fingers) }
                catch (e: Throwable) { p.copy(colour = colour[i], local = local, done = true, file = "", error = e.toString().take(200)) }
            })
        } finally { flat.release() }
    }

    private fun page(rec: ShotRecord, p: PageRecord, flat: Flat, fingers: Mat): PageRecord {
        val side = p.side[0]
        Breath.take()
        val rough = Flatten.page(flat, side, p.rect, rec.fold, p.colour, fingers)
        Steps.mark("flatten")
        Breath.take()
        val level = Level.follow(rough, p.local)
        Steps.mark("level")
        try {
            Breath.take()
            if (p.colour) {
                val filtered = enhanceCapturedImage(level.image, ColorMode.COLOR, ColorMode.COLOR, 0L)
                Steps.mark("filter")
                Breath.take()
                val (out, cut) = Cut.colour(filtered, level.image, level.page, side)
                Steps.mark("cut")
                val file = "${rec.name}_${p.side}.jpg"
                // the whole page is kept beside its cut, so that the review can cut it otherwise without making it again
                try { write(whole(rec.name, p.side), filtered, Imgcodecs.IMWRITE_JPEG_QUALITY, 96); write(File(pages, file), out, Imgcodecs.IMWRITE_JPEG_QUALITY, 92) } finally { out.release(); filtered.release() }
                Steps.mark("write")
                clean(rec.name, p.side).delete(); ink(rec.name, p.side).delete(); File(pages, "${rec.name}_${p.side}.png").delete()
                return p.copy(done = true, page = level.page, file = file, cut = cut, own = cut, how = Cut.COLOUR, box = null, kept = null, trim = null, leftOut = false, hand = "", grey = false)
            }
            return bag { b ->
                val bw = b.own(enhanceCapturedImage(level.image, ColorMode.BLACK_AND_WHITE, ColorMode.GRAYSCALE, 0L))
                check(bw.size() == level.image.size() && bw.channels() == 1) { "the filter changed the picture's shape" }
                Steps.mark("filter")
                Breath.take()
                val found = Cut.hands(level.image, level.fingers, level.page); val hands = b.own(found.mask); val shade = b.own(found.shade); b.own(found.core); val inner = Cut.inner(level.page)
                val dark = b.mat(); Imgproc.threshold(bw, dark, 127.0, 255.0, Imgproc.THRESH_BINARY_INV)
                val free = b.mat(); Core.bitwise_not(hands, free); Core.bitwise_and(dark, free, dark)
                Steps.mark("hands")
                // print on the rim of the page's area, or beyond it, stays, and the area grows to hold it
                val rim = Cut.rim(bw, level.image, hands, level.page); val page = rim?.page ?: level.page
                // and so does print beside a hand
                val beside = Cut.beside(bw, found, level.page)?.let { b.own(it) }
                val spare = rim?.print?.let { b.own(it) }?.also { if (beside != null) Core.bitwise_or(it, beside, it) } ?: beside
                Steps.mark("rim")
                Breath.take()
                Cut.clean(bw, hands, inner, shade, spare)
                // in the shade the print is what the cleaning left of it: the blot of a shadow and its specks are no print
                val gone = b.mat(); Core.compare(bw, Scalar(127.0), gone, Core.CMP_GT); Core.bitwise_and(gone, shade, gone); dark.setTo(Scalar(0.0), gone)
                // and in an area that grew, all of it: beyond the rim it was cleaned by, only the clean picture says what is print
                if (rim != null) Imgproc.threshold(bw, dark, 127.0, 255.0, Imgproc.THRESH_BINARY_INV)
                else if (beside != null) Core.bitwise_or(dark, beside, dark)      // print beside a hand, which went with the hand above
                Steps.mark("clean")
                Breath.take()
                val print = Cut.print(dark, Cut.inner(page), side, page[3] - page[1])
                Steps.mark("print")
                Breath.take()
                write(clean(rec.name, p.side), bw)
                keep(rec.name, p.side, print)
                Steps.mark("write")
                File(pages, "${rec.name}_${p.side}.jpg").delete(); whole(rec.name, p.side).delete()
                p.copy(done = true, page = page, file = "", cut = null, own = null, kept = null, how = "", leftOut = false, grey = false).of(print)
            }
        } finally { level.release() }
    }

    /** The print of a text page found anew in its clean picture [bw], with the help of what an older way had found ([known]). */
    private fun print(bw: Mat, page: IntArray, side: Char, known: Mat): Print {
        val dark = Mat()
        try { Imgproc.threshold(bw, dark, 127.0, 255.0, Imgproc.THRESH_BINARY_INV); return Cut.print(dark, Cut.inner(page), side, page[3] - page[1], known) } finally { dark.release() }
    }

    private fun keep(name: String, side: String, print: Print) {
        val im = Mat(print.inkH, print.inkW, org.opencv.core.CvType.CV_8U)
        try { im.put(0, 0, print.ink); Core.multiply(im, Scalar(255.0), im); write(ink(name, side), im) } finally { im.release() }
    }

    private fun PageRecord.of(print: Print): PageRecord = copy(box = print.box, scale = print.scale, trim = print.trim, topKind = print.top.kind, topRow = print.top.row, bottomKind = print.bottom.kind, bottomRow = print.bottom.row)

    /**
     * Pass 3: the cut of every text page of the book, with or without page numbers and running heads, and of every page a
     * correction by hand says something else for ([fixes], by [Fix.key]). Only what changed is written again.
     */
    fun third(records: List<ShotRecord>, numbers: Boolean, fixes: Map<String, Fix> = emptyMap(), blurred: Set<String> = emptySet(), base: DoubleArray? = null): List<ShotRecord> {
        fun fix(r: ShotRecord, p: PageRecord) = fixes[Fix.key(r.shot, p.side)]?.takeIf { it.time == r.time }
        // the page itself, a little inside its edges
        fun inside(page: IntArray): IntArray { val d = ((page[2] - page[0]) * .012).toInt(); return intArrayOf(page[0] + d, page[1] + d, page[2] - d, page[3] - d) }
        fun turned(m: Mat, turn: Int): Mat = when (turn) {
            1 -> Mat().also { Core.rotate(m, it, Core.ROTATE_90_CLOCKWISE) }; 2 -> Mat().also { Core.rotate(m, it, Core.ROTATE_180) }
            3 -> Mat().also { Core.rotate(m, it, Core.ROTATE_90_COUNTERCLOCKWISE) }; else -> m
        }
        class At(val shot: Int, val page: Int, val rec: ShotRecord, val p: PageRecord, val text: Cut.TextPage)
        val all = ArrayList<At>()
        for ((si, r) in records.withIndex()) for ((pi, was) in r.pages.withIndex()) {
            if (!r.found || r.given || !was.done || was.colour || was.error.isNotEmpty() || was.page == null) continue
            // a book cut by an older way has its print found anew as well, in the clean pictures of its pages
            val p = if (r.cutBy == CUT_BY) was else {
                val bw = Imgcodecs.imread(clean(r.name, was.side).absolutePath, Imgcodecs.IMREAD_GRAYSCALE)
                val known = Imgcodecs.imread(ink(r.name, was.side).absolutePath, Imgcodecs.IMREAD_GRAYSCALE)
                try { if (bw.empty() || known.empty()) was else { val print = print(bw, was.page, was.side[0], known); keep(r.name, was.side, print); was.of(print) } } finally { bw.release(); known.release() }
            }
            val m = Imgcodecs.imread(ink(r.name, p.side).absolutePath, Imgcodecs.IMREAD_GRAYSCALE)
            if (m.empty()) continue
            val bytes = ByteArray(m.rows() * m.cols()); m.get(0, 0, bytes)
            val print = Print(p.box, ByteArray(bytes.size) { if (bytes[it].toInt() != 0) 1 else 0 }, m.cols(), m.rows(), p.scale, End(p.topKind, p.topRow), End(p.bottomKind, p.bottomRow), p.trim)
            m.release()
            all.add(At(si, pi, r, p, Cut.TextPage(p.side[0], was.page, print, r.shot in blurred)))
        }
        val cuts = Cut.book(all.map { it.text }, numbers, base)
        val next = records.map { it.pages.toMutableList() }
        for ((i, at) in all.withIndex()) {
            val page = at.p.page!!
            val by = fix(at.rec, at.p)
            val c = when {
                by?.cut != null -> TextCut(by.cut, at.p.box, Cut.HAND, false)
                by?.whole == true -> TextCut(inside(page), at.p.box, Cut.WHOLE, false)
                else -> cuts[i] ?: TextCut(inside(page), at.p.box, Cut.WHOLE, false)      // a book without a usual block of print
            }
            val file = "${at.rec.name}_${at.p.side}.png"
            val hand = by?.hand ?: ""
            val same = at.rec.cutBy == CUT_BY && at.p.file == file && at.p.cut.contentEquals(c.cut) && at.p.leftOut == c.leftOut && at.p.kept.contentEquals(c.box) && at.p.hand == hand && File(pages, file).isFile
            next[at.shot][at.page] = try {
                if (!same) {
                    val clean = Imgcodecs.imread(clean(at.rec.name, at.p.side).absolutePath, Imgcodecs.IMREAD_GRAYSCALE)
                    check(!clean.empty()) { "the page's work picture is missing" }
                    by?.erase?.forEach { Cut.paper(clean, it) }
                    // by hand: a fine turn of the whole picture before the cut, the print's weight after it
                    val level = Look.tilted(clean, by?.tilt ?: 0)
                    val cut = Cut.text(level, c); val out = Look.text(cut, by?.dark ?: 0); val up = turned(out, by?.turn ?: 0)
                    try { write(File(pages, file), up) } finally { if (up !== out) up.release(); if (out !== cut) out.release(); cut.release(); if (level !== clean) level.release(); clean.release() }
                }
                at.p.copy(file = file, cut = c.cut, kept = c.box, how = c.how, leftOut = c.leftOut, hand = hand)
            } catch (e: Throwable) { at.p.copy(file = "", error = e.toString().take(200)) }
        }
        // A page of print that came as it is has no cut of the book's: it is shown whole, or as a correction by hand says.
        for ((si, r) in records.withIndex()) for ((pi, p) in r.pages.withIndex()) {
            val page = p.page
            if (!r.found || !r.given || !p.done || p.colour || p.error.isNotEmpty() || page == null) continue
            val by = fix(r, p)
            val want = by?.cut ?: page
            val how = if (by?.cut != null) Cut.HAND else Cut.WHOLE
            val file = "${r.name}_${p.side}.png"; val hand = by?.hand ?: ""
            if (p.file == file && p.cut.contentEquals(want) && p.how == how && p.hand == hand && File(pages, file).isFile) continue
            next[si][pi] = try {
                val clean = Imgcodecs.imread(clean(r.name, p.side).absolutePath, Imgcodecs.IMREAD_GRAYSCALE)
                check(!clean.empty()) { "the page's work picture is missing" }
                by?.erase?.forEach { Cut.paper(clean, it) }
                val level = Look.tilted(clean, by?.tilt ?: 0)
                val cut = Cut.text(level, TextCut(want, null, how, false)); val out = Look.text(cut, by?.dark ?: 0); val up = turned(out, by?.turn ?: 0)
                try { write(File(pages, file), up) } finally { if (up !== out) up.release(); if (out !== cut) out.release(); cut.release(); if (level !== clean) level.release(); clean.release() }
                p.copy(file = file, cut = want, kept = null, how = how, leftOut = false, hand = hand)
            } catch (e: Throwable) { p.copy(file = "", error = e.toString().take(200)) }
        }
        // which pages the pipeline itself keeps in grey: those made with a colour page's tones for their grey pictures alone
        val greys = greys(records)
        // A colour page is cut when it is made; here only where a correction asks for another cut, or was taken back.
        for ((si, r) in records.withIndex()) for ((pi, p) in r.pages.withIndex()) {
            val page = p.page; val own = p.own
            if (!r.found || !p.done || !p.colour || p.error.isNotEmpty() || page == null || own == null || p.file.isEmpty()) continue
            val by = fix(r, p)
            val want = by?.cut ?: if (by?.whole == true && !r.given) inside(page) else own
            val how = if (by?.cut != null) Cut.HAND else if (by?.whole == true) Cut.WHOLE else Cut.COLOUR
            val hand = by?.hand ?: ""
            val grey = by?.kind == Fix.GREY || (by?.kind.isNullOrEmpty() && Fix.key(r.shot, p.side) in greys)
            // a given page that is grey by itself is stored in grey as it came: its record says nothing of it
            if (p.cut.contentEquals(want) && p.how == how && p.hand == hand && (r.given || p.grey == grey) && File(pages, p.file).isFile) continue
            // a page that came as it is and has nothing set by hand any more is again the file it came as
            if (r.given && by?.cut == null && hand.isEmpty() && whole(r.name, p.side).isFile) {
                next[si][pi] = try { whole(r.name, p.side).copyTo(File(pages, p.file), overwrite = true); p.copy(cut = want, how = how, hand = hand, grey = false) } catch (e: Throwable) { p.copy(error = e.toString().take(200)) }
                continue
            }
            next[si][pi] = try {
                val all = Imgcodecs.imread(whole(r.name, p.side).absolutePath, Imgcodecs.IMREAD_COLOR)
                try {
                    check(!all.empty()) { "the page's work picture is missing" }
                    by?.erase?.forEach { Cut.paper(all, it) }
                    // by hand: a fine turn of the whole picture before the cut; then its tones, the paper's tone taken from the whole page
                    val tone = if ((by?.paper ?: 0) > 0) Look.paper(all) else null
                    val level = Look.tilted(all, by?.tilt ?: 0)
                    val x0 = want[0].coerceIn(0, level.cols() - 1); val y0 = want[1].coerceIn(0, level.rows() - 1)
                    val part = level.submat(Rect(x0, y0, (want[2] - x0).coerceIn(1, level.cols() - x0), (want[3] - y0).coerceIn(1, level.rows() - y0)))
                    val look = Look.colour(part, by?.bright ?: 0, by?.contrast ?: 0, by?.sat ?: 0, by?.paper ?: 0, grey, tone)
                    val up = turned(look, by?.turn ?: 0)
                    try { write(File(pages, p.file), up, Imgcodecs.IMWRITE_JPEG_QUALITY, 92) } finally { if (up !== look) up.release(); if (look !== part) look.release(); part.release(); if (level !== all) level.release() }
                } finally { all.release() }
                p.copy(cut = want, how = how, hand = hand, grey = grey)
            } catch (e: Throwable) { p.copy(error = e.toString().take(200)) }
        }
        return records.mapIndexed { i, r -> r.copy(pages = next[i], cutBy = CUT_BY) }
    }

    companion object {
        /** The way the book is found in a shot. 2: the network sees the picture with room around it, and a mask that lost parts is closed.
         *  3: an outline far from a rectangle is looked for again with the paper the network left out. 6: a side of the outline that
         *  lies inside the paper — at the fingertips of a hand that holds the page — is moved out to the paper's edge ([Spread.held]). */
        const val FOUND_BY = 6

        /** The way the text pages of a book are cut (`Cut.book`, `Cut.text`): raised with a change to it, so that the books there are get cut anew.
         *  3: the edges of the pages underneath, told by their shape, become paper inside the cut too ([Cut.marks]). */
        const val CUT_BY = 3

        /** The picture of a shot as it was stored, turned by [turn] degrees clockwise so that the top of the page is up. Null when it cannot be read. */
        fun upright(file: File, turn: Int): Mat? {
            val m = Imgcodecs.imread(file.absolutePath, Imgcodecs.IMREAD_COLOR or Imgcodecs.IMREAD_IGNORE_ORIENTATION)
            if (m.empty()) { m.release(); return null }
            val code = when (((turn % 360) + 360) % 360) { 90 -> Core.ROTATE_90_CLOCKWISE; 180 -> Core.ROTATE_180; 270 -> Core.ROTATE_90_COUNTERCLOCKWISE; else -> return m }
            val out = Mat(); Core.rotate(m, out, code); m.release()
            return out
        }

        /** Whether a page stands as the book wants it: made, with these decisions, and — a colour page — with its whole picture kept. */
        fun made(p: PageRecord, colour: Boolean, local: Boolean): Boolean = p.done && p.colour == colour && p.local == local && (!p.colour || p.own != null || p.error.isNotEmpty())

        /**
         * The book's decisions from the first pass: which pages are made as colour pages — those of colour, and those with a
         * picture in grey tones ([greys]), which the third pass then keeps in grey —, and whether it is a book of colour pages.
         * A kind set by hand ([fixes], by [Fix.key]) stands for its page; it does not change what the book is.
         */
        fun decide(records: List<ShotRecord>, fixes: Map<String, Fix> = emptyMap()): Pair<List<List<Boolean>>, Boolean> {
            // a page that came as it is says itself what it is, and has no say in what the book is
            val own = records.filter { !it.given }.flatMap { it.pages }
            val kinds = Spread.kinds(own.map { it.share }, own.map { it.within })
            val tinted = Spread.tinted(own.map { it.paper }, kinds)
            var at = 0
            val per = records.map { r -> r.pages.map { p ->
                val auto = if (r.given) p.share >= 0 else { val i = at++; kinds[i] || tinted[i] || p.tones > Tones.PICTURE }
                when (fixes[Fix.key(r.shot, p.side)]?.takeIf { it.time == r.time }?.kind) { Fix.TEXT -> false; Fix.COLOUR, Fix.GREY -> true; else -> auto }
            } }
            // the grey pages and those of tinted paper do not count: they do not make a book of print a book of colour pages
            return per to (kinds.count { it } > 0.5 * kinds.size)
        }

        /** The pages, by [Fix.key], that hold a picture in grey tones and are no colour pages: they are kept in grey unless their kind is set by hand. */
        fun greys(records: List<ShotRecord>): Set<String> {
            val own = records.filter { it.found && !it.given }.flatMap { r -> r.pages.map { r.shot to it } }
            val kinds = Spread.kinds(own.map { it.second.share }, own.map { it.second.within })
            val tinted = Spread.tinted(own.map { it.second.paper }, kinds)
            return own.filterIndexed { i, (_, p) -> !kinds[i] && !tinted[i] && p.tones > Tones.PICTURE }.map { (shot, p) -> Fix.key(shot, p.side) }.toSet()
        }
    }
}
