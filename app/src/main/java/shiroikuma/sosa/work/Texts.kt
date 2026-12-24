package shiroikuma.sosa.work

import org.json.JSONArray
import org.json.JSONObject
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.imgcodecs.Imgcodecs
import shiroikuma.sosa.ocr.PageText
import shiroikuma.sosa.ocr.Reader
import shiroikuma.sosa.ocr.Script
import shiroikuma.sosa.process.Breath
import shiroikuma.sosa.process.Fix
import shiroikuma.sosa.project.Project
import java.io.File

/**
 * The text of a book's pages as it was read (stage 6). A page is read on its whole picture — the one its cut is set
 * on —, turned as the page was turned by hand, so that a new cut only chooses among the lines that are there. What is
 * read lies beside that picture as `work/<shot>_<side>.text.json`, with the mark of what it was read from: the
 * picture, the turn and the language set. A page whose mark no longer fits is read again.
 *
 * A page's text can also be given: it came with the PDF the page was taken from ([give]). It lies in the book's `texts/`
 * as `<shot>_<side>.json`, in the terms of the whole picture as it stands, and is never read over: while it is there the
 * page counts as read, whatever the language set, and it is what the export writes — for a page left as it came, to the
 * letter what the file said.
 */
object Texts {
    /** The languages a book or a page can be said to be in. */
    val LANGUAGES = listOf("ja", "en", "cs", "ru", "de")
    /** A book or a page that is not read. */
    const val NONE = "none"

    /** The language in force for a page: its own where one is set, else the book's; empty lets the page say it itself. */
    fun tag(book: Project, fix: Fix?): String = fix?.language?.takeIf { it.isNotEmpty() } ?: book.language

    private fun script(tag: String): Script? = when (tag) { "ja" -> Script.JAPANESE; "ru" -> Script.CYRILLIC; "en", "cs", "de" -> Script.LATIN; else -> null }

    fun file(whole: File): File = File(whole.parentFile, whole.name.substringBefore('.') + ".text.json")
    /** Where the text given for the page of [whole] lies, if any is. */
    fun given(whole: File): File = File(File(whole.parentFile?.parentFile, "texts"), whole.name.substringBefore('.') + ".json")
    /**
     * Where the readings confirmed by hand for the page of [whole] lie (白い熊, 2026-12-24): the lines the reader doubted and
     * that were looked at and found right, as `<shot>_<side>.sure.json` in the book's `texts/`. A confirmation belongs to
     * what a line says, not to where it lies: the page stays one that is read, and a line that reads otherwise after a
     * remake is doubted again. It falls with the shot, as the given text does.
     */
    fun sure(whole: File): File = File(File(whole.parentFile?.parentFile, "texts"), whole.name.substringBefore('.') + ".sure.json")
    private fun confirmed(whole: File): Set<String> = runCatching {
        val f = sure(whole); if (!f.isFile) return emptySet()
        val all = JSONObject(f.readText()).optJSONArray("sure") ?: return emptySet()
        (0 until all.length()).mapTo(HashSet()) { all.optString(it) }
    }.getOrDefault(emptySet())

    /**
     * Says of [readings] — what the reader read of lines of the page — that they are right: such a line is not doubted any
     * more ([DOUBT]), in the marks, in the review's filter, and in what makes a page one that reads badly. False where
     * nothing new was said.
     */
    @Synchronized fun confirm(whole: File, readings: Collection<String>): Boolean = undoable(whole) {
        runCatching {
            val was = confirmed(whole); val now = was + readings.filter { it.isNotBlank() }
            if (now.size == was.size) return@runCatching false
            val to = sure(whole); to.parentFile?.mkdirs(); val tmp = File(to.parentFile, to.name + ".new")
            tmp.writeText(JSONObject().put("sure", JSONArray(now.sorted())).toString()); tmp.renameTo(to)
        }.getOrDefault(false)
    }

    /** The text in force for the page: the given one, else what was read. */
    private fun source(whole: File): File = given(whole).takeIf { it.isFile } ?: file(whole)

    /**
     * Keeps [said] — lines in shares of a picture of [width] by [height] points — as the text given for the page
     * [name] (`<shot>_<side>`) of the book whose given texts lie in [texts].
     */
    fun give(texts: File, name: String, said: List<shiroikuma.sosa.export.Export.Said>, width: Int, height: Int) {
        val o = JSONObject().put("given", true).put("turn", 0).put("width", width).put("height", height).put("language", told(said.map { it.text })).put("error", "").put("ms", 0)
        o.put("lines", JSONArray(said.map { l -> JSONObject().put("t", l.text).put("u", l.upright).put("q", JSONArray(l.quad.mapIndexed { i, v -> v.toDouble() * (if (i % 2 == 0) width else height) })) }))
        texts.mkdirs(); val f = File(texts, "$name.json"); val tmp = File(texts, "$name.json.new"); tmp.writeText(o.toString()); tmp.renameTo(f)
    }

    /** What lines of text are written in, by their letters alone — for a text that came without saying. */
    fun told(lines: List<String>): String {
        var kana = 0; var han = 0; var russian = 0; var other = 0; var czech = 0; var german = 0
        for (c in lines.joinToString("").lowercase()) when {
            c in '\u3040'..'\u30ff' -> kana++
            c in '\u4e00'..'\u9fff' -> han++
            c in '\u0400'..'\u04ff' -> russian++
            c.isLetter() -> { other++; if (c in "ěščřžůťďň") czech++ else if (c in "äöüß") german++ }
        }
        val all = kana + han + russian + other
        return when { all == 0 -> ""; kana + han > russian + other -> "ja"; russian > other -> "ru"; czech >= 3 && czech > german && czech * 100 > all -> "cs"; german >= 3 && german * 150 > all -> "de"; else -> "en" }
    }
    /** Raised with a change of how a page is read, so that what was read before is read anew. */
    const val READ_BY = 6
    internal fun mark(whole: File, turn: Int, tag: String) = "${whole.name}:${whole.length()}:${whole.lastModified()}:$turn:$tag:$READ_BY"

    /** Whether the page with the whole picture [whole] is read as it stands — or is not to be read at all. */
    fun current(whole: File, turn: Int, tag: String): Boolean {
        if (tag == NONE || given(whole).isFile) return true
        val f = file(whole)
        return f.isFile && runCatching { JSONObject(f.readText()).optString("of") == mark(whole, turn, tag) }.getOrDefault(false)
    }

    /** Thrown by the breath of a reading that has to make room: the page is left unread, and read later. */
    class Yield : RuntimeException()

    /** What is kept of a page's reading: its language (a code, empty for a page without text), its lines, the time it took. */
    class Kept(val language: String, val lines: Int, val ms: Long, val error: String, /** How many of its lines were corrected or removed by hand. */ val hand: Int = 0, /** How many of its lines the reader doubted ([DOUBT]) and no hand has corrected or confirmed ([confirm]). */ val doubt: Int = 0) {
        /**
         * The page reads badly (白い熊, 2026-12-21): the reader doubted [BAD] in 100 of its lines or more. Over the test books
         * an ordinary page has 5 to 16 in 100 doubted, a page that stood up steeply in its shot, or was soft, 44 to 63. The
         * book's outline in the shot does not tell such a page — measured, it has the shape of any other.
         */
        val bad: Boolean get() = lines >= 8 && doubt * 100 >= BAD * lines
    }
    const val BAD = 40

    private val bads = HashMap<String, Pair<Long, Boolean>>()
    /** Whether the page of [whole] reads badly ([Kept.bad]); remembered until its text changes. */
    @Synchronized fun bad(whole: File): Boolean {
        val f = source(whole); val at = f.lastModified() * 31 + sure(whole).let { it.lastModified() + it.length() }
        bads[f.path]?.takeIf { it.first == at }?.let { return it.second }
        return (kept(whole)?.bad == true).also { bads[f.path] = at to it }
    }

    // ---- taking back what was done to a page's text by hand
    private val undo = HashMap<String, ArrayList<Pair<String, String>>>()
    private fun undoKey(whole: File) = "${whole.path}:${whole.length()}:${whole.lastModified()}"
    /**
     * Remembers the page's given text and its confirmed readings as they stand — [NONE_GIVEN] where it has none — before
     * [change] changes them; nothing where [change] changed nothing.
     */
    private fun <T> undoable(whole: File, change: () -> T): T {
        fun now() = listOf(given(whole), sure(whole)).map { if (it.isFile) it.readText() else NONE_GIVEN }.let { it[0] to it[1] }
        val before = now()
        val out = change()
        if (now() != before) undo.getOrPut(undoKey(whole)) { ArrayList() }.let { it += before; if (it.size > 100) it.removeAt(0) }
        return out
    }
    private const val NONE_GIVEN = "\u0000"
    /** How many steps of the page's text can be taken back ([back]): what was corrected, taken out, added, fitted or confirmed by hand since the app was started. */
    @Synchronized fun steps(whole: File): Int = undo[undoKey(whole)]?.size ?: 0
    /** Takes the last change by hand to the page's text back. */
    @Synchronized fun back(whole: File): Boolean = runCatching {
        val all = undo[undoKey(whole)] ?: return false; val was = all.removeLastOrNull() ?: return false
        for ((to, text) in listOf(given(whole) to was.first, sure(whole) to was.second)) {
            if (text == NONE_GIVEN) to.delete() else { to.parentFile?.mkdirs(); val tmp = File(to.parentFile, to.name + ".new"); tmp.writeText(text); tmp.renameTo(to) }
        }
        true
    }.getOrDefault(false)

    fun kept(whole: File): Kept? = runCatching {
        val o = JSONObject(source(whole).readText()); val all = o.optJSONArray("lines")
        var there = 0; var hand = 0; var doubt = 0; val ok = confirmed(whole)
        for (i in 0 until (all?.length() ?: 0)) {
            val l = all!!.optJSONObject(i) ?: continue
            if (!l.optBoolean("x")) there++; if (l.optBoolean("x") || l.has("o") || l.has("n") || l.has("p")) hand++
            if (!l.optBoolean("x") && !l.has("o") && !l.has("n") && l.optDouble("s", 1.0) < DOUBT && l.optString("t") !in ok) doubt++
        }
        Kept(o.optString("language"), there, o.optLong("ms"), o.optString("error"), hand, doubt)
    }.getOrNull()

    /**
     * A line as the correcting by hand sees it: what it says now ([text]) and what was read ([read]), its four corners in
     * the picture it was read on — the whole picture turned by [Lines.turn] quarters —, whether it runs downwards, how sure
     * the reader was of it (1 where that is not known, or its reading was confirmed by hand), and whether it is taken out of the text ([gone]).
     */
    class Line(val text: String, val read: String, val quad: DoubleArray, val upright: Boolean, val sure: Double, val gone: Boolean)
    class Lines(val turn: Int, val width: Int, val height: Int, val lines: List<Line>)

    /** The lines of the text in force for the page of [whole]; null where there is none. */
    fun lines(whole: File): Lines? = runCatching {
        val o = JSONObject(source(whole).readText()); val all = o.optJSONArray("lines") ?: return null; val ok = confirmed(whole)
        Lines(o.optInt("turn") % 4, o.optInt("width"), o.optInt("height"), (0 until all.length()).map { i ->
            val l = all.getJSONObject(i); val q = l.optJSONArray("q"); val read = if (l.has("o")) l.optString("o") else l.optString("t")
            Line(l.optString("t"), read, DoubleArray(8) { q?.optDouble(it) ?: 0.0 }, l.optBoolean("u"), if (read in ok) 1.0 else l.optDouble("s", 1.0), l.optBoolean("x"))
        })
    }.getOrNull()

    /**
     * Keeps the page's text as corrected by hand: [texts] is what each of its lines says now, [gone] the lines taken out.
     * It becomes the page's given text — never read over, and what the export writes. A line remembers what was read of
     * it, so that it can be put back; a page with nothing corrected any more goes back to being a page that is read
     * (unless its text came with a PDF, which stays given). False where there is no text to correct. A line added by hand
     * ([add]) that says nothing, or is taken out, is gone for good.
     */
    @Synchronized fun correct(whole: File, texts: List<String>, gone: Set<Int>): Boolean = undoable(whole) { corrected(whole, texts, gone) }
    private fun corrected(whole: File, texts: List<String>, gone: Set<Int>): Boolean = runCatching {
        val o = JSONObject(source(whole).readText()); val all = o.optJSONArray("lines") ?: return false
        if (all.length() != texts.size) return false
        for (i in 0 until all.length()) {
            val l = all.getJSONObject(i); val read = if (l.has("o")) l.optString("o") else l.optString("t"); val now = texts[i].replace('\n', ' ')
            l.put("t", now); if (now != read) l.put("o", read) else l.remove("o")
            if (i in gone) l.put("x", true) else l.remove("x")
        }
        val stay = JSONArray()
        for (i in 0 until all.length()) { val l = all.getJSONObject(i); if (!(l.optBoolean("n") && (l.has("x") || l.optString("t").isBlank()))) stay.put(l) }
        o.put("lines", stay)
        keepGiven(whole, o, stay)
    }.getOrDefault(false)

    /**
     * Writes [o] with its lines [all] as the page's given text, marked as set by hand — or throws the given text away where
     * nothing is set by hand any more and the text did not come with a PDF: the page is then one that is read. By hand is a
     * line corrected (`o`: what was read), taken out (`x`), added (`n`) or moved (`p`: where it was read).
     */
    private fun keepGiven(whole: File, o: JSONObject, all: JSONArray): Boolean {
        var hand = false
        for (i in 0 until all.length()) { val l = all.getJSONObject(i); if (l.has("o") || l.has("x") || l.has("n") || l.has("p")) hand = true }
        val to = given(whole); val came = o.optBoolean("given") && !o.optBoolean("hand")
        if (!hand && !came) { to.delete(); return true }
        o.put("given", true); if (!came) o.put("hand", true)
        to.parentFile?.mkdirs(); val tmp = File(to.parentFile, to.name + ".new"); tmp.writeText(o.toString()); return tmp.renameTo(to)
    }

    /**
     * The way back of [placed]: the corners [quad] of a line in the finished page, in shares, as they lie in the picture the
     * page's text was read on. A change to [placed] must be made here too. Null where the text says nothing of its picture.
     */
    private fun back(o: JSONObject, p: shiroikuma.sosa.process.PageRecord, fix: Fix?, quad: FloatArray): JSONArray? {
        val t = o.optInt("turn") % 4; val f = (fix?.turn ?: 0) % 4; val tw = o.optInt("width"); val th = o.optInt("height")
        if (tw <= 0 || th <= 0 || quad.size != 8) return null
        val w = if (t % 2 == 0) tw else th; val h = if (t % 2 == 0) th else tw
        var cut = p.cut ?: intArrayOf(0, 0, w, h)
        if (p.colour) { val x0 = cut[0].coerceIn(0, w - 1); val y0 = cut[1].coerceIn(0, h - 1); cut = intArrayOf(x0, y0, x0 + (cut[2] - x0).coerceIn(1, w - x0), y0 + (cut[3] - y0).coerceIn(1, h - y0)) }
        val cw = (cut[2] - cut[0]).coerceAtLeast(1).toDouble(); val ch = (cut[3] - cut[1]).coerceAtLeast(1).toDouble()
        val angle = Math.toRadians(-(fix?.tilt ?: 0) / 10.0); val ca = Math.cos(angle); val sa = Math.sin(angle); val cx = w / 2.0; val cy = h / 2.0
        val out = JSONArray()
        for (k in 0 until 4) {
            val fx = quad[2 * k].toDouble(); val fy = quad[2 * k + 1].toDouble()
            // out of the finished page's quarter turn, into the cut
            val (xc, yc) = when (f) { 1 -> fy * cw to ch - 1 - fx * ch; 2 -> cw - 1 - fx * cw to ch - 1 - fy * ch; 3 -> cw - 1 - fy * cw to fx * ch; else -> fx * cw to fy * ch }
            val xt = xc + cut[0] - cx; val yt = yc + cut[1] - cy
            // back out of the fine turn
            val x0 = ca * xt - sa * yt + cx; val y0 = sa * xt + ca * yt + cy
            // into the quarter turn the text was read in
            val (x, y) = when (t) { 1 -> h - 1 - y0 to x0; 2 -> w - 1 - x0 to h - 1 - y0; 3 -> y0 to w - 1 - x0; else -> x0 to y0 }
            out.put(Math.round(x * 10) / 10.0).put(Math.round(y * 10) / 10.0)
        }
        return out
    }

    /**
     * A line the reader missed, added by hand: its four corners [quad] in the finished page, in shares (upper left, upper
     * right, lower right, lower left), and whether it runs downwards. It says nothing yet, and goes into the text beside
     * the line nearest to it — behind it where it lies further on in the reading. Its place among the lines, as [lines]
     * counts; below 0 where the page has no text to add to.
     */
    @Synchronized fun add(whole: File, p: shiroikuma.sosa.process.PageRecord, fix: Fix?, quad: FloatArray, upright: Boolean): Int = undoable(whole) { added(whole, p, fix, quad, upright) }
    private fun added(whole: File, p: shiroikuma.sosa.process.PageRecord, fix: Fix?, quad: FloatArray, upright: Boolean): Int = runCatching {
        val o = JSONObject(source(whole).readText()); val all = o.optJSONArray("lines") ?: return -1
        val q = back(o, p, fix, quad) ?: return -1
        fun middle(a: JSONArray, i: Int) = (0 until 4).sumOf { a.optDouble(2 * it + i) } / 4
        fun reach(a: JSONArray, i: Int) = (0 until 4).maxOf { a.optDouble(2 * it + i) } - (0 until 4).minOf { a.optDouble(2 * it + i) }
        val mx = middle(q, 0); val my = middle(q, 1)
        var near = -1; var least = Double.MAX_VALUE
        for (i in 0 until all.length()) {
            val a = all.getJSONObject(i).optJSONArray("q")?.takeIf { it.length() == 8 } ?: continue
            val d = Math.hypot(middle(a, 0) - mx, middle(a, 1) - my); if (d < least) { least = d; near = i }
        }
        var at = 0
        if (near >= 0) {
            val a = all.getJSONObject(near).getJSONArray("q"); val nx = middle(a, 0); val ny = middle(a, 1)
            // along: on the nearest line's level it is behind it where it lies to its right, else where it lies below;
            // downwards: in its column where it lies below, else where it lies to its left
            val behind = if (upright) (if (Math.abs(mx - nx) <= 0.5 * reach(a, 0)) my > ny else mx < nx) else (if (Math.abs(my - ny) <= 0.5 * reach(a, 1)) mx > nx else my > ny)
            at = if (behind) near + 1 else near
        }
        val line = JSONObject().put("t", "").put("u", upright).put("n", true).put("q", q)
        val next = JSONArray()
        for (i in 0 until all.length()) { if (i == at) next.put(line); next.put(all.get(i)) }
        if (at >= all.length()) next.put(line)
        o.put("lines", next)
        if (keepGiven(whole, o, next)) at else -1
    }.getOrDefault(-1)

    /** The line at [index] laid elsewhere by hand: its four corners [quad] in the finished page, in shares. Where it was read is remembered. */
    @Synchronized fun move(whole: File, p: shiroikuma.sosa.process.PageRecord, fix: Fix?, index: Int, quad: FloatArray): Boolean = undoable(whole) { moved(whole, p, fix, index, quad) }
    private fun moved(whole: File, p: shiroikuma.sosa.process.PageRecord, fix: Fix?, index: Int, quad: FloatArray): Boolean = runCatching {
        val o = JSONObject(source(whole).readText()); val all = o.optJSONArray("lines") ?: return false
        val l = all.optJSONObject(index) ?: return false; val q = back(o, p, fix, quad) ?: return false
        if (!l.has("p") && !l.optBoolean("n")) l.put("p", l.optJSONArray("q"))
        l.put("q", q)
        keepGiven(whole, o, all)
    }.getOrDefault(false)

    /** Throws away the text given for the page — corrected by hand, or come with a PDF — and the readings confirmed: the page is one that is read again. */
    @Synchronized fun forget(whole: File) { given(whole).delete(); sure(whole).delete(); undo.remove(undoKey(whole)) }

    /** Reads the page of [whole] and keeps what it says. A page that cannot be read is kept as such, so that it is not tried for ever. */
    fun read(reader: Reader, whole: File, turn: Int, tag: String, breath: () -> Unit = { Breath.take() }): Kept {
        val began = System.currentTimeMillis()
        val o = JSONObject().put("of", mark(whole, turn, tag)).put("turn", turn).put("tag", tag)
        var error = ""; var page: PageText? = null
        try {
            val m = Imgcodecs.imread(whole.absolutePath, Imgcodecs.IMREAD_COLOR)
            check(!m.empty()) { "the page's picture cannot be read" }
            val up = if (turn % 4 == 0) m else Mat().also { Core.rotate(m, it, when (turn % 4) { 1 -> Core.ROTATE_90_CLOCKWISE; 2 -> Core.ROTATE_180; else -> Core.ROTATE_90_COUNTERCLOCKWISE }); m.release() }
            try { o.put("width", up.cols()).put("height", up.rows()); page = reader.read(up, script(tag), breath) } finally { up.release() }
        } catch (e: Yield) { throw e } catch (e: Throwable) { error = e.toString().take(200) }
        val lines = page?.lines.orEmpty()
        val language = when { tag in LANGUAGES -> tag; page == null || lines.isEmpty() -> ""; else -> language(page) }
        o.put("language", language).put("error", error).put("ms", System.currentTimeMillis() - began)
        o.put("lines", JSONArray(lines.map { l -> JSONObject().put("t", l.text).put("s", Math.round(l.sure * 1000) / 1000.0).put("u", l.upright).put("k", l.script.name.take(1)).put("q", JSONArray(l.quad.map { Math.round(it * 10) / 10.0 })) }))
        val f = file(whole); val tmp = File(f.parentFile, f.name + ".new"); tmp.writeText(o.toString()); tmp.renameTo(f)
        return Kept(language, lines.size, System.currentTimeMillis() - began, error)
    }

    /**
     * The lines read of the page [p] whose whole picture is [whole], as they lie in the finished page: what was read on the
     * whole picture goes the way the picture went — the fine turn by hand, the cut, the quarter turns. A line whose middle
     * the cut leaves out, or that lies in a region made paper, or among the page numbers the cut blanks, is not there.
     * Empty where the page is not read as it stands.
     */
    fun said(whole: File, p: shiroikuma.sosa.process.PageRecord, fix: Fix?, tag: String): List<shiroikuma.sosa.export.Export.Said> =
        placed(whole, p, fix, tag).filter { !it.gone && it.said.text.isNotBlank() }.map { it.said }

    /** Under this the reader was not sure of a line: it is marked, as a place to look first — the reader is sure of most of its mistakes too. */
    const val DOUBT = 0.97

    /**
     * A line as it lies in the finished page ([said]), with its place among the page's lines ([index], as [lines] and
     * [correct] count), what was read of it, how sure the reader was, and whether it is taken out of the text.
     */
    class Placed(val index: Int, val said: shiroikuma.sosa.export.Export.Said, val read: String, val sure: Double, val gone: Boolean, /** Added or moved by hand. */ val laid: Boolean = false) {
        /** The line carries the mark of a doubted reading: it stands as it was read, and the reader was not sure of it. */
        val doubted: Boolean get() = !gone && !laid && said.text == read && sure < DOUBT
    }

    private val marked = HashMap<String, Pair<String, Int>>()
    /**
     * How many lines of the finished page carry the mark of a doubted reading ([Placed.doubted]) — the lines the review's
     * filter goes by. Remembered until the page's text, its confirmed readings, its cut or what is set for it changes.
     */
    @Synchronized fun marks(whole: File, p: shiroikuma.sosa.process.PageRecord, fix: Fix?, tag: String): Int {
        val sign = listOf(whole, file(whole), given(whole), sure(whole)).joinToString(":") { "${it.lastModified()}.${it.length()}" } +
            ":${p.cut?.contentToString()}:${p.kept?.contentToString()}:${p.leftOut}:${p.colour}:${fix?.turn}:${fix?.tilt}:${fix?.erase?.joinToString { it.contentToString() }}:$tag"
        marked[whole.path]?.takeIf { it.first == sign }?.let { return it.second }
        return placed(whole, p, fix, tag).count { it.doubted }.also { marked[whole.path] = sign to it }
    }

    /** One line of the page's text set by hand: what it says now, and whether it is taken out. See [correct]. */
    fun set(whole: File, index: Int, text: String, gone: Boolean): Boolean {
        val all = lines(whole)?.lines ?: return false
        if (index !in all.indices) return false
        return correct(whole, all.mapIndexed { i, l -> if (i == index) text else l.text }, all.indices.filter { if (it == index) gone else all[it].gone }.toSet())
    }

    /** The lines of [said], and those taken out by hand as well, each with what is known of it. */
    fun placed(whole: File, p: shiroikuma.sosa.process.PageRecord, fix: Fix?, tag: String): List<Placed> = runCatching {
        if (tag == NONE || !current(whole, fix?.turn ?: 0, tag)) return emptyList()
        // [t]: the quarter turn the lines were read in; [f]: the one the finished page has — the same for a page that was read
        val o = JSONObject(source(whole).readText()); val t = o.optInt("turn") % 4; val f = (fix?.turn ?: 0) % 4; val given = o.optBoolean("given")
        val tw = o.optInt("width"); val th = o.optInt("height"); val lines = o.optJSONArray("lines")
        if (tw <= 0 || th <= 0 || lines == null) return emptyList()
        val w = if (t % 2 == 0) tw else th; val h = if (t % 2 == 0) th else tw
        var cut = p.cut ?: intArrayOf(0, 0, w, h)
        // a colour page's cut keeps within the picture
        if (p.colour) { val x0 = cut[0].coerceIn(0, w - 1); val y0 = cut[1].coerceIn(0, h - 1); cut = intArrayOf(x0, y0, x0 + (cut[2] - x0).coerceIn(1, w - x0), y0 + (cut[3] - y0).coerceIn(1, h - y0)) }
        val cw = (cut[2] - cut[0]).coerceAtLeast(1).toDouble(); val ch = (cut[3] - cut[1]).coerceAtLeast(1).toDouble()
        val angle = Math.toRadians(-(fix?.tilt ?: 0) / 10.0); val ca = Math.cos(angle); val sa = Math.sin(angle); val cx = w / 2.0; val cy = h / 2.0
        val kept = p.kept.takeIf { p.leftOut }; val ok = confirmed(whole)
        val out = ArrayList<Placed>()
        for (i in 0 until lines.length()) {
            val l = lines.optJSONObject(i) ?: continue; val q = l.optJSONArray("q")?.takeIf { it.length() == 8 } ?: continue
            val quad = FloatArray(8); var mx = 0.0; var my = 0.0; var ux = 0.0; var uy = 0.0
            for (k in 0 until 4) {
                val x = q.optDouble(2 * k); val y = q.optDouble(2 * k + 1)
                // back from the quarter turn it was read in, into the whole picture
                val x0 = when (t) { 1 -> y; 2 -> w - 1 - x; 3 -> w - 1 - y; else -> x }; val y0 = when (t) { 1 -> h - 1 - x; 2 -> h - 1 - y; 3 -> x; else -> y }
                ux += x0 / 4; uy += y0 / 4
                // the fine turn about the picture's middle, as OpenCV's rotation matrix makes it
                val xt = ca * x0 + sa * y0 + (1 - ca) * cx - sa * cy; val yt = -sa * x0 + ca * y0 + sa * cx + (1 - ca) * cy
                mx += xt / 4; my += yt / 4
                val xc = xt - cut[0]; val yc = yt - cut[1]
                // the quarter turn of the finished page
                val (fx, fy) = when (f) { 1 -> (ch - 1 - yc) / ch to xc / cw; 2 -> (cw - 1 - xc) / cw to (ch - 1 - yc) / ch; 3 -> yc / ch to (cw - 1 - xc) / cw; else -> xc / cw to yc / ch }
                // a given line stays where it was said to be, also where that is beyond the page's edge
                quad[2 * k] = (if (given) fx else fx.coerceIn(0.0, 1.0)).toFloat(); quad[2 * k + 1] = (if (given) fy else fy.coerceIn(0.0, 1.0)).toFloat()
            }
            if (mx < cut[0] || mx > cut[2] || my < cut[1] || my > cut[3]) continue
            if (kept != null && (my < kept[1] || my > kept[3])) continue
            if (fix?.erase?.any { ux >= it[0] && ux <= it[2] && uy >= it[1] && uy <= it[3] } == true) continue
            val read = if (l.has("o")) l.optString("o") else l.optString("t")
            out += Placed(i, shiroikuma.sosa.export.Export.Said(quad, l.optBoolean("u"), l.optString("t")), read, if (read in ok) 1.0 else l.optDouble("s", 1.0), l.optBoolean("x"), l.has("n") || l.has("p"))
        }
        out
    }.getOrDefault(emptyList())

    /** What a page that was read without a language set is written in, by its script and the marked letters of its text. */
    fun language(page: PageText): String {
        if (page.japanese) return "ja"
        var russian = 0; var other = 0; var czech = 0; var german = 0
        for (l in page.lines) {
            val n = l.text.count { it.isLetter() }
            if (l.script == Script.CYRILLIC) russian += n else other += n
            for (c in l.text.lowercase()) { if (c in "ěščřžůťďň") czech++ else if (c in "äöüß") german++ }
        }
        // A name with an umlaut does not make an English page German: the marked letters must be a fair share of all.
        val all = (russian + other).coerceAtLeast(1)
        return when { russian > other -> "ru"; czech >= 3 && czech > german && czech * 100 > all -> "cs"; german >= 3 && german * 150 > all -> "de"; else -> "en" }
    }
}
