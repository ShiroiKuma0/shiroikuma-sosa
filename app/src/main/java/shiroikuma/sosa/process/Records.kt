package shiroikuma.sosa.process

import org.json.JSONArray
import org.json.JSONObject

/**
 * One page of a shot and everything the processing found for it. Nothing here alters the shot: a page is made again from
 * the original and these values. [rect] is its place in the flattened spread, [share] how much of it is coloured;
 * [colour] and [local] are the book's decisions it was made with; [page] its place in its own flattened picture; the
 * print's values belong to a text page; [file] is the result in "pages/", [cut] the part of the flattened picture it shows.
 */
data class PageRecord(
    val side: String,
    val rect: IntArray,
    val share: Double,
    val colour: Boolean = false,
    val local: Boolean = true,
    val done: Boolean = false,
    val page: IntArray? = null,
    val box: IntArray? = null,
    val scale: Double = 0.0,
    val trim: IntArray? = null,
    val topKind: String = "", val topRow: Int = 0,
    val bottomKind: String = "", val bottomRow: Int = 0,
    val file: String = "",
    val cut: IntArray? = null,
    /** A colour page's cut as it was found, in its whole picture kept in "work/": what a correction by hand goes back to. */
    val own: IntArray? = null,
    /** The print's bounds as the cut took them: without the lines left out. */
    val kept: IntArray? = null,
    val how: String = "",
    val leftOut: Boolean = false,
    val error: String = "",
    /** What was done to the page's file by hand beside its cut ([Fix.hand]): regions made paper, turns, tones. */
    val hand: String = "",
    /** A colour page kept in grey ([Fix.GREY]). */
    val grey: Boolean = false,
    /** The share of the page that is coloured within it, without what hangs on its rim; below 0 in a record made before this was measured. */
    val within: Double = -1.0,
    /** The share of the page that is a picture in grey tones ([Tones]); below 0 in a record made before this was measured, and in a given page. */
    val tones: Double = -1.0,
    /** The colour of the page's paper ([Spread.paper]); null in a record made before this was measured; all 0 for a page that is to stay as it is. */
    val paper: IntArray? = null,
)

/**
 * What was set for a page by hand, in the review. The pipeline reads it and never writes it. [time] is the shot's own: a shot
 * taken again loses the corrections of its pages. [cut] is the part of the page's whole picture to show, in the coordinates
 * of [PageRecord.cut]; [whole] asks for the whole page; [kind] is [TEXT], [GREY], [COLOUR] or empty for what the pipeline finds;
 * [out] leaves the page out of the book that is exported — its picture stays. [face] says where the page lies in the open
 * book where that is not what its shot says: `L`, `R`, or `S` for a page that stands alone; empty for as it was found. It is
 * what a reader pairs the pages by (`Pdf`), and like the kind it outlives a retake.
 */
data class Fix(
    val shot: String,
    val time: Long,
    val side: String,
    val cut: IntArray? = null,
    val whole: Boolean = false,
    val kind: String = "",
    val out: Boolean = false,
    /** Regions that are made paper, each left, top, right, bottom in the page's whole picture, as [cut] counts. */
    val erase: List<IntArray> = emptyList(),
    /** Quarter turns to the right the finished page is given, 0 to 3. */
    val turn: Int = 0,
    /** A fine turn of the page's whole picture about its middle, in tenths of a degree, to the right above 0; the [cut] counts in the picture so turned. */
    val tilt: Int = 0,
    /** A text page's print made heavier (above 0) or lighter, −100 to 100. */
    val dark: Int = 0,
    /** The tones of a colour or grey page: each −100 to 100, 0 for as it is; [paper], 0 to 100, lifts the paper towards white. */
    val bright: Int = 0, val contrast: Int = 0, val sat: Int = 0, val paper: Int = 0,
    /** The language of the page's text where it is not the book's: a code of `Texts.LANGUAGES`, `none` for a page that is not read, empty for the book's. */
    val language: String = "",
    /** The page's side in the open book, set by hand or come with a PDF: `L`, `R`, `S`, or empty for the side its shot gives. */
    val face: String = "",
) {
    /** Whether anything is set at all. */
    val empty: Boolean get() = cut == null && !whole && kind.isEmpty() && !out && erase.isEmpty() && turn == 0 && !toned && language.isEmpty() && face.isEmpty()
    /** Whether the page's picture is other than the pipeline alone would make it. */
    val shaped: Boolean get() = cut != null || whole || kind.isNotEmpty() || erase.isNotEmpty() || turn != 0 || toned
    /** Whether the fine turn, the print's weight or a tone is set. */
    val toned: Boolean get() = tilt != 0 || dark != 0 || bright != 0 || contrast != 0 || sat != 0 || paper != 0
    /** What the third pass does to the page beside its cut, as one word: a page's record keeps it ([PageRecord.hand]), and is made anew when it differs. */
    val hand: String get() = (if (erase.isEmpty() && turn == 0) "" else "$turn:" + erase.joinToString(";") { it.joinToString(",") }) +
        if (!toned && kind != GREY) "" else "|$tilt|$dark|$bright,$contrast,$sat,$paper|" + if (kind == GREY) "g" else ""

    companion object {
        const val TEXT = "text"; const val COLOUR = "colour"
        /** A page of tones without colour — a pencil drawing, a photograph in halftone: made as a colour page, and kept in grey. */
        const val GREY = "grey"
        /** The farthest the fine turn goes, in tenths of a degree. */
        const val TILT_MOST = 150
        fun key(shot: String, side: String) = "$shot|$side"
    }
}

/**
 * The book's outline in a shot, set by hand where the pipeline did not find it right: its four corners in the upright picture
 * (upper left, upper right, lower right, lower left, each across and down), and where the fold crosses the book, as a share of
 * the way from its left to its right edge — below 0 for a single page. It carries its shot's [time] and falls with a retake.
 */
data class Outline(val shot: String, val time: Long, val quad: DoubleArray, val fold: Double) {
    /** The outline as one word: a shot's record keeps it ([ShotRecord.hand]), and is made anew when it differs. */
    val sign: String get() = quad.joinToString(",") { Math.round(it).toString() } + "|" + Math.round(fold * 10000)
}

object OutlineJson {
    fun encode(outlines: List<Outline>): JSONArray = JSONArray().apply {
        outlines.forEach { o -> put(JSONObject().apply { put("shot", o.shot); put("time", o.time); put("quad", JSONArray().apply { o.quad.forEach { put(it) } }); put("fold", o.fold) }) }
    }

    /** Reads what [encode] wrote; what is odd is left out. */
    fun decode(a: JSONArray?): List<Outline> = (0 until (a?.length() ?: 0)).mapNotNull { i ->
        val o = a?.optJSONObject(i) ?: return@mapNotNull null
        val shot = o.optString("shot").takeIf { it.isNotBlank() && !it.contains('/') && !it.contains("..") } ?: return@mapNotNull null
        val quad = o.optJSONArray("quad")?.takeIf { it.length() == 8 }?.let { q -> DoubleArray(8) { q.optDouble(it) } }?.takeIf { q -> q.all { it.isFinite() } } ?: return@mapNotNull null
        Outline(shot, o.optLong("time"), quad, o.optDouble("fold", -1.0).let { if (it.isFinite()) it.coerceAtMost(0.95) else -1.0 })
    }
}

object FixJson {
    fun encode(fixes: List<Fix>): JSONArray = JSONArray().apply {
        fixes.forEach { f ->
            put(JSONObject().apply {
                put("shot", f.shot); put("time", f.time); put("side", f.side); put("cut", RecordsJson.ints(f.cut))
                put("whole", f.whole); put("kind", f.kind); put("out", f.out); put("turn", f.turn)
                put("tilt", f.tilt); put("dark", f.dark); put("bright", f.bright); put("contrast", f.contrast); put("sat", f.sat); put("paper", f.paper)
                put("erase", JSONArray().apply { f.erase.forEach { put(RecordsJson.ints(it)) } })
                put("language", f.language); put("face", f.face)
            })
        }
    }

    /** Reads what [encode] wrote; what is odd is left out. */
    fun decode(a: JSONArray?): List<Fix> = (0 until (a?.length() ?: 0)).mapNotNull { i ->
        val o = a?.optJSONObject(i) ?: return@mapNotNull null
        val shot = o.optString("shot").takeIf { it.isNotBlank() && !it.contains('/') && !it.contains("..") } ?: return@mapNotNull null
        val side = o.optString("side").takeIf { it == "L" || it == "R" || it == "S" } ?: return@mapNotNull null
        val cut = RecordsJson.ints(o, "cut", 4)?.takeIf { it[2] > it[0] && it[3] > it[1] }
        val erase = o.optJSONArray("erase")?.let { e -> (0 until e.length()).mapNotNull { k -> e.optJSONArray(k)?.takeIf { it.length() == 4 }?.let { r -> IntArray(4) { r.optInt(it) } }?.takeIf { it[2] > it[0] && it[3] > it[1] } } }.orEmpty()
        Fix(shot, o.optLong("time"), side, cut, o.optBoolean("whole"), o.optString("kind").takeIf { it == Fix.TEXT || it == Fix.COLOUR || it == Fix.GREY } ?: "", o.optBoolean("out"), erase, o.optInt("turn").coerceIn(0, 3),
            o.optInt("tilt").coerceIn(-Fix.TILT_MOST, Fix.TILT_MOST), o.optInt("dark").coerceIn(-100, 100), o.optInt("bright").coerceIn(-100, 100), o.optInt("contrast").coerceIn(-100, 100), o.optInt("sat").coerceIn(-100, 100), o.optInt("paper").coerceIn(0, 100),
            language = o.optString("language").takeIf { it.length <= 8 && it.all { c -> c in 'a'..'z' } } ?: "",
            face = o.optString("face").takeIf { it == "L" || it == "R" || it == "S" } ?: "")
            .takeIf { !it.empty }
    }
}

/** One shot's record: [time] is the shot's own, so that a shot taken again is known; [found] is false where no book was seen in it. */
data class ShotRecord(
    val shot: String,
    val time: Long,
    val found: Boolean,
    val quad: DoubleArray = DoubleArray(0),
    val width: Int = 0,
    val height: Int = 0,
    val fold: Int = -1,
    val pages: List<PageRecord> = emptyList(),
    val error: String = "",
    /** The way of finding the book this record was made by ([Pipeline.FOUND_BY]): a record of an older way is made anew. */
    val foundBy: Int = 0,
    /** The outline set by hand this record was made from ([Outline.sign]); empty where the pipeline found the book itself. */
    val hand: String = "",
    /** A page that came as it is, out of a PDF ([Given]): its one page is the picture itself. */
    val given: Boolean = false,
    /** The side the shot was taken for where it stands in for one page of a spread (`Shot.only`): the first pass ends such a page at the fold. */
    val only: String = "",
    /** The way of cutting the text pages this record was cut by ([Pipeline.CUT_BY]): a book cut by an older way is cut anew, its pages stay. */
    val cutBy: Int = 0,
) {
    /** The shot's name without its ending: what its work files and pages are named by. */
    val name: String get() = shot.substringBeforeLast('.')
}

object RecordsJson {
    internal fun ints(a: IntArray?): Any = a?.let { JSONArray().apply { it.forEach { v -> put(v) } } } ?: JSONObject.NULL
    internal fun ints(o: JSONObject, key: String, size: Int): IntArray? = o.optJSONArray(key)?.takeIf { it.length() == size }?.let { a -> IntArray(size) { a.optInt(it) } }

    fun encode(records: List<ShotRecord>): JSONArray = JSONArray().apply {
        records.forEach { r ->
            put(JSONObject().apply {
                put("shot", r.shot); put("time", r.time); put("found", r.found)
                put("quad", JSONArray().apply { r.quad.forEach { put(it) } })
                put("width", r.width); put("height", r.height); put("fold", r.fold); put("error", r.error); put("found_by", r.foundBy); put("hand", r.hand); put("given", r.given); put("only", r.only); put("cut_by", r.cutBy)
                put("pages", JSONArray().apply {
                    r.pages.forEach { p ->
                        put(JSONObject().apply {
                            put("side", p.side); put("rect", ints(p.rect)); put("share", p.share); put("within", p.within); put("tones", p.tones); put("paper", ints(p.paper))
                            put("colour", p.colour); put("local", p.local); put("done", p.done)
                            put("page", ints(p.page)); put("box", ints(p.box)); put("scale", p.scale); put("trim", ints(p.trim))
                            put("top_kind", p.topKind); put("top_row", p.topRow); put("bottom_kind", p.bottomKind); put("bottom_row", p.bottomRow)
                            put("file", p.file); put("cut", ints(p.cut)); put("own", ints(p.own)); put("kept", ints(p.kept)); put("how", p.how); put("left_out", p.leftOut); put("error", p.error); put("hand", p.hand); put("grey", p.grey)
                        })
                    }
                })
            })
        }
    }

    /** Reads what [encode] wrote; what is missing or odd is left out or takes its default. */
    fun decode(a: JSONArray?): List<ShotRecord> = (0 until (a?.length() ?: 0)).mapNotNull { i ->
        val o = a?.optJSONObject(i) ?: return@mapNotNull null
        val shot = o.optString("shot").takeIf { it.isNotBlank() && !it.contains('/') && !it.contains("..") } ?: return@mapNotNull null
        val quad = o.optJSONArray("quad")?.let { q -> DoubleArray(q.length()) { q.optDouble(it) } } ?: DoubleArray(0)
        val pages = o.optJSONArray("pages") ?: JSONArray()
        ShotRecord(
            shot = shot, time = o.optLong("time"), found = o.optBoolean("found") && quad.size == 8, quad = quad,
            width = o.optInt("width"), height = o.optInt("height"), fold = o.optInt("fold", -1), error = o.optString("error"), foundBy = o.optInt("found_by", 1), hand = o.optString("hand"), given = o.optBoolean("given"), only = o.optString("only"), cutBy = o.optInt("cut_by"),
            pages = (0 until pages.length()).mapNotNull { j ->
                val p = pages.optJSONObject(j) ?: return@mapNotNull null
                val side = p.optString("side").takeIf { it == "L" || it == "R" || it == "S" } ?: return@mapNotNull null
                PageRecord(
                    side = side, rect = ints(p, "rect", 4) ?: return@mapNotNull null, share = p.optDouble("share", 0.0), within = p.optDouble("within", -1.0), tones = p.optDouble("tones", -1.0), paper = ints(p, "paper", 3),
                    colour = p.optBoolean("colour"), local = p.optBoolean("local", true), done = p.optBoolean("done"),
                    page = ints(p, "page", 4), box = ints(p, "box", 4), scale = p.optDouble("scale", 0.0), trim = ints(p, "trim", 2),
                    topKind = p.optString("top_kind"), topRow = p.optInt("top_row"), bottomKind = p.optString("bottom_kind"), bottomRow = p.optInt("bottom_row"),
                    file = p.optString("file").takeIf { !it.contains('/') && !it.contains("..") } ?: "", cut = ints(p, "cut", 4), own = ints(p, "own", 4), kept = ints(p, "kept", 4),
                    how = p.optString("how"), leftOut = p.optBoolean("left_out"), error = p.optString("error"), hand = p.optString("hand"), grey = p.optBoolean("grey"),
                )
            },
        )
    }
}
