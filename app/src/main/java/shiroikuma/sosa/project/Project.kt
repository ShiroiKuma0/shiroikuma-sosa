package shiroikuma.sosa.project

import org.json.JSONArray
import org.json.JSONObject
import shiroikuma.sosa.process.Fix
import shiroikuma.sosa.process.FixJson

/** How the camera is focused for a shot. */
enum class FocusMode(val key: String) {
    /** Continuous autofocus on the middle of the picture; the shutter waits a short while for it at most. */
    CONTINUOUS("continuous"),

    /** Focused once, then held until it is focused again. */
    LOCKED("locked"),

    /** A distance set by hand. */
    MANUAL("manual");

    companion object {
        fun of(key: String?): FocusMode = entries.firstOrNull { it.key == key } ?: CONTINUOUS
    }
}

/** What one shot holds: two facing pages, or one page. */
enum class Framing(val key: String) {
    SPREAD("spread"), SINGLE("single");

    companion object {
        fun of(key: String?): Framing = entries.firstOrNull { it.key == key } ?: SPREAD
    }
}

/** The size of a shot: about twelve megapixels, or the largest the camera gives. */
enum class CaptureSize(val key: String) {
    STANDARD("12mp"), LARGEST("largest");

    companion object {
        fun of(key: String?): CaptureSize = entries.firstOrNull { it.key == key } ?: STANDARD
    }
}

/**
 * One shot as it was taken. [file] is its name in "originals/". [arrow] is where the top of the
 * page lay on the screen, in degrees clockwise from up (0, 90, 180, 270). [rotation] is how far the
 * stored picture has to be turned clockwise to stand as the screen showed it. [sharpness] is the
 * variance of the Laplacian on a reduced copy, below 0 while it is not measured.
 */
data class Shot(
    val file: String,
    val arrow: Int,
    val rotation: Int,
    val time: Long,
    val focusMode: FocusMode,
    val sharpness: Double = -1.0,
    /** How steep the edges of the print are (Sharpness.edge): -1 while not measured, -2 when there is too little print to judge. */
    val edge: Double = -1.0,
    /** Which measure [edge] was taken with (Sharpness.EDGE_BY); a figure of an older one is taken anew when the book is opened. */
    val edgeBy: Int = 1,
    val width: Int = 0,
    val height: Int = 0,
    /** The lens' distance in dioptres as the camera reported it; below 0 when it reported none. */
    val focusDioptres: Float = -1f,
    /** How long the shutter waited for the focus, in milliseconds. */
    val focusWaitMs: Int = 0,
    val lamp: Boolean = false,
    /** Not a shot of the camera: a page that came as it is, out of a PDF. Its picture in "originals/" is the page. */
    val given: Boolean = false,
    /** How fine the picture of a page that came out of a PDF is, in points an inch: with it the page keeps its size on paper. 0 where it is not known. */
    val density: Double = 0.0,
    /**
     * The one side of this shot that belongs to the book — "L" or "R" —, empty for all of it. One page of a spread taken
     * again leaves two shots that each give one page: the old one its other side, the new one the side that was wanted
     * (or the single page it shows, where only that page was photographed). The page not used stays in the shot, unseen.
     */
    val only: String = "",
    /** The shot this one shares a spread with, where [only] came by a page taken again: when one of the two is deleted, the other is whole again. */
    val mate: String = "",
) {
    /** How far the stored picture is turned clockwise so that the top of the page is up. */
    val uprightTurn: Int get() = uprightTurn(rotation, arrow)
}

/** The stored picture turned by [rotation] stands as the screen showed it; turning it back by [arrow] puts the page's top up. */
fun uprightTurn(rotation: Int, arrow: Int): Int = (((rotation - arrow) % 360) + 360) % 360

/** The arrow after a tap: a quarter turn clockwise. */
fun nextArrow(arrow: Int): Int = (((arrow / 90 + 1) % 4) + 4) % 4 * 90

/**
 * A scan project: one book. [id] is the name of its directory. [pages] holds the per-page
 * parameters of the later stages, kept as they are until then.
 */
data class Project(
    val id: String,
    val name: String,
    val created: Long,
    val framing: Framing = Framing.SPREAD,
    /** In a spread the right page comes first — a book bound at the right, as vertical Japanese is; otherwise the left one. */
    val rightFirst: Boolean = false,
    val captureSize: CaptureSize = CaptureSize.STANDARD,
    /** Whether the cut of a page keeps its page number (and the running head on its line), or leaves them out. */
    val pageNumbers: Boolean = true,
    /** The arrow as it was left, offered again at the next capture. */
    val arrow: Int = 0,
    val shots: List<Shot> = emptyList(),
    val pages: String = "[]",
    /** What was set for single pages by hand, in the review; see [Fix]. */
    val fixes: List<Fix> = emptyList(),
    /** The book's outline in single shots, set by hand; see [shiroikuma.sosa.process.Outline]. */
    val outlines: List<shiroikuma.sosa.process.Outline> = emptyList(),
    /** Who wrote the book: it goes into the exported file beside the title, which is [name]. */
    val author: String = "",
    /** The book's subtitle (白い熊, 2026-12-27): beside the title in the name of the exported file, behind it in the file's own title ([full]). */
    val subtitle: String = "",
    /**
     * What else the book says of itself in its file (`export.Tags`): its tags, with commas between them; the code of its
     * language — empty for the language its text is read in —; when it was published; the day it came into the library —
     * empty for the day it was begun —; its publisher.
     */
    val tags: String = "", val tongue: String = "", val published: String = "", val added: String = "", val publisher: String = "",
    /** The quality the book is exported in: a place in `Export.LEVELS`; 1 is the usual one. */
    val quality: Int = 1,
    /** The language of the book's text: a code of `Texts.LANGUAGES`, `none` for a book that is not read, empty for what the pages say themselves. */
    val language: String = "",
    /**
     * The size of the book's text pages where it was taken from one of them by hand: that page's cut, across and down, as
     * shares of its page's height; 0 for the size the pages say themselves.
     */
    val baseWide: Double = 0.0, val baseHigh: Double = 0.0,
) {
    /** The book's whole title as its file says it: the title, and behind a colon the subtitle where there is one. */
    val full: String get() = if (subtitle.isBlank()) name else name.trim() + ": " + subtitle.trim()

    /** The size set by hand for the book's text pages, as [shiroikuma.sosa.process.Cut.book] takes it; null where none is set. */
    val base: DoubleArray? get() = if (baseWide > 0 && baseHigh > 0) doubleArrayOf(baseWide, baseHigh) else null

    /** The outline set by hand for the shot [shot]; null where none is set, or the shot was taken again since. */
    fun outline(shot: String): shiroikuma.sosa.process.Outline? {
        val time = shots.firstOrNull { it.file == shot }?.time ?: return null
        return outlines.firstOrNull { it.shot == shot && it.time == time }
    }

    /**
     * The book with the outline of a shot set by hand ([quad], [fold]), or taken back ([quad] null). The cuts and the erased
     * regions of the shot's pages go with the change: they counted in pictures that are made anew now.
     */
    fun outlined(shot: String, quad: DoubleArray?, fold: Double): Project {
        val times = shots.associate { it.file to it.time }
        val time = times[shot] ?: return this
        val rest = outlines.filter { it.shot != shot && times[it.shot] == it.time }
        return copy(
            outlines = if (quad == null) rest else rest + shiroikuma.sosa.process.Outline(shot, time, quad, fold),
            fixes = fixes.map { if (it.shot == shot) it.copy(cut = null, whole = false, erase = emptyList()) else it }.filter { !it.empty },
        )
    }

    /** The correction that stands for the page [side] of the shot [shot]; null where none is set, or the shot was taken again since. */
    fun fix(shot: String, side: String): Fix? {
        val time = shots.firstOrNull { it.file == shot }?.time ?: return null
        return fixes.firstOrNull { it.shot == shot && it.side == side && it.time == time }
    }

    /** The book with the correction of one page changed by [change]. Corrections that say nothing, or belong to a shot that is gone or was taken again, are dropped. */
    fun fixed(shot: String, side: String, change: (Fix) -> Fix): Project {
        val times = shots.associate { it.file to it.time }
        val time = times[shot] ?: return this
        val next = change(fix(shot, side) ?: Fix(shot, time, side)).copy(shot = shot, time = time, side = side)
        return copy(fixes = (fixes.filter { !(it.shot == shot && it.side == side) && times[it.shot] == it.time } + next).filter { !it.empty })
    }

    /** The middle sharpness of the measured shots; below 0 while none is measured. */
    val medianSharpness: Double get() {
        val measured = shots.map { it.sharpness }.filter { it >= 0 }.sorted()
        if (measured.isEmpty()) return -1.0
        return if (measured.size % 2 == 1) measured[measured.size / 2] else (measured[measured.size / 2 - 1] + measured[measured.size / 2]) / 2
    }

    /**
     * Whether [shot] is blurred. Its print's edges decide, where they were measured: under [edgePercent]
     * hundredths the shot is blurred, and a shot with too little print to judge is never called so. A shot
     * from before that measure is compared with the project's middle sharpness: under [sharePercent] of it.
     */
    fun blurred(shot: Shot, sharePercent: Int, median: Double = medianSharpness, edgePercent: Int = 32): Boolean = when {
        shot.edge >= 0 -> shot.edge * 100 < edgePercent
        shot.edge < -1.5 -> false
        else -> shot.sharpness >= 0 && median > 0 && shot.sharpness < median * sharePercent / 100.0
    }

    /**
     * The book with [shot] put in: in the place of the shot of its name — a shot taken again —, else right behind the shot
     * [after], else at the end. The order of the shots is the order of the book; their names only tell them apart.
     */
    fun with(shot: Shot, after: String? = null): Project {
        val at = shots.indexOfFirst { it.file == shot.file }
        if (at >= 0) return copy(shots = shots.toMutableList().also { it[at] = shot }, fixes = fixes.flatMap { f ->
            if (f.shot != shot.file) listOf(f) else if (f.time == shots[at].time) kind(f, shot) else emptyList()
        })
        val behind = shots.indexOfFirst { it.file == after }
        return copy(shots = shots.toMutableList().also { if (behind >= 0) it.add(behind + 1, shot) else it.add(shot) })
    }

    /** The book with the shots [files] taken out and put back, in their order, before the shot [before] — at the end where that is null, or one of them. */
    /**
     * The book with one page of a spread taken again: [shot] gives the page [side] ("L" or "R") in the place of the one
     * the shot [of] gave, and [of] keeps its other side. The new shot stands where its page is read — before [of] where
     * the page is the first of the two, behind it otherwise. Where [of] is no longer there, the shot goes to the end.
     */
    fun retaken(shot: Shot, of: String, side: String): Project {
        val at = shots.indexOfFirst { it.file == of }
        if (at < 0) return copy(shots = shots + shot)
        val other = if (side == "L") "R" else "L"
        val first = side == (if (rightFirst) "R" else "L")
        val list = shots.toMutableList()
        list[at] = list[at].copy(only = other, mate = shot.file)
        list.add(if (first) at else at + 1, shot.copy(only = side, mate = of))
        // found with the strip of its facing page the new page is that side, else a single page: its kind holds for either
        val kept = fix(of, side)?.let { f -> listOf(side, "S").flatMap { kind(f, shot).map { k -> k.copy(side = it) } } }.orEmpty()
        return copy(shots = list, fixes = fixes + kept)
    }

    /**
     * What stays of the correction [f] when its page is taken again as [shot]: the kind set by hand, and the side the page has
     * in the open book ([Fix.face]) — the page lies where it lay. A page of colour is one
     * in every picture of it, while a cut or an erased region counts in the old one. (Page 4 of 白い熊's “Antická atletika”,
     * orange paper set to colour, came back black and white from its retake, 2026-12-23.)
     */
    private fun kind(f: Fix, shot: Shot): List<Fix> = if (f.kind.isEmpty() && f.face.isEmpty()) emptyList() else listOf(Fix(shot.file, shot.time, f.side, kind = f.kind, face = f.face))

    /** The book without the shots [files]. A shot that shared its spread with one of them (`Shot.mate`) gives both its pages again. */
    fun without(files: Set<String>): Project = copy(shots = shots.filter { it.file !in files }.map { if (it.mate in files) it.copy(only = "", mate = "") else it })

    fun moved(files: Set<String>, before: String?): Project {
        val going = shots.filter { it.file in files }
        if (going.isEmpty()) return this
        val rest = shots.filterNot { it.file in files }
        val at = rest.indexOfFirst { it.file == before }.let { if (it < 0) rest.size else it }
        return copy(shots = rest.subList(0, at) + going + rest.subList(at, rest.size))
    }

    /** The name of the next shot's file: one more than the highest number there is. */
    fun nextFile(taken: Collection<String> = emptyList()): String {
        val highest = (shots.map { it.file } + taken).mapNotNull { it.substringBefore('.').toIntOrNull() }.maxOrNull() ?: 0
        return "%04d.jpg".format(highest + 1)
    }
}

/** "project.json": the project and its shots, written whole. */
object ProjectJson {
    /** 2: "right_first" is off unless it was switched on; in version 1 it was on for every book, and is not believed. */
    const val VERSION = 2

    fun encode(project: Project): String = JSONObject().apply {
        put("version", VERSION)
        put("name", project.name)
        put("created", project.created)
        put("framing", project.framing.key)
        put("right_first", project.rightFirst)
        put("capture_size", project.captureSize.key)
        put("page_numbers", project.pageNumbers)
        put("author", project.author); put("subtitle", project.subtitle)
        put("tags", project.tags); put("tongue", project.tongue); put("published", project.published); put("added", project.added); put("publisher", project.publisher)
        put("quality", project.quality)
        put("language", project.language)
        put("arrow", project.arrow)
        if (project.base != null) { put("base_wide", project.baseWide); put("base_high", project.baseHigh) }
        put("shots", JSONArray().apply {
            project.shots.forEach { s ->
                put(JSONObject().apply {
                    put("file", s.file)
                    put("arrow", s.arrow)
                    put("rotation", s.rotation)
                    put("time", s.time)
                    put("focus_mode", s.focusMode.key)
                    put("sharpness", s.sharpness)
                    put("edge", s.edge)
                    put("edge_by", s.edgeBy)
                    put("width", s.width)
                    put("height", s.height)
                    put("focus_dioptres", s.focusDioptres.toDouble())
                    put("focus_wait_ms", s.focusWaitMs)
                    put("lamp", s.lamp)
                    if (s.given) put("given", true)
                    if (s.density > 0) put("density", s.density)
                    if (s.only.isNotEmpty()) put("only", s.only)
                    if (s.mate.isNotEmpty()) put("mate", s.mate)
                })
            }
        })
        put("pages", runCatching { JSONArray(project.pages) }.getOrDefault(JSONArray()))
        put("fixes", FixJson.encode(project.fixes))
        put("outlines", shiroikuma.sosa.process.OutlineJson.encode(project.outlines))
    }.toString(1)

    /** Reads what [encode] wrote. A file is not trusted: what is missing or odd takes its default. */
    fun decode(id: String, text: String): Project? = runCatching {
        val o = JSONObject(text)
        val shots = o.optJSONArray("shots") ?: JSONArray()
        Project(
            id = id,
            name = o.optString("name", id),
            created = o.optLong("created", 0),
            framing = Framing.of(o.optString("framing")),
            rightFirst = o.optInt("version", 1) >= 2 && o.optBoolean("right_first", false),
            captureSize = CaptureSize.of(o.optString("capture_size")),
            pageNumbers = o.optBoolean("page_numbers", true),
            author = o.optString("author", ""), subtitle = o.optString("subtitle", ""),
            tags = o.optString("tags", ""), tongue = o.optString("tongue", ""), published = o.optString("published", ""), added = o.optString("added", ""), publisher = o.optString("publisher", ""),
            quality = o.optInt("quality", 1).coerceIn(0, 9),
            language = o.optString("language", "").takeIf { it.length <= 8 && it.all { c -> c in 'a'..'z' } } ?: "",
            arrow = quarter(o.optInt("arrow", 0)),
            baseWide = share(o.optDouble("base_wide", 0.0)), baseHigh = share(o.optDouble("base_high", 0.0)),
            shots = (0 until shots.length()).mapNotNull { i ->
                val s = shots.optJSONObject(i) ?: return@mapNotNull null
                val file = s.optString("file").takeIf { it.isNotBlank() && !it.contains('/') && !it.contains("..") } ?: return@mapNotNull null
                Shot(
                    file = file,
                    arrow = quarter(s.optInt("arrow", 0)),
                    rotation = quarter(s.optInt("rotation", 0)),
                    time = s.optLong("time", 0),
                    focusMode = FocusMode.of(s.optString("focus_mode")),
                    sharpness = s.optDouble("sharpness", -1.0),
                    edge = s.optDouble("edge", -1.0),
                    edgeBy = s.optInt("edge_by", 1),
                    width = s.optInt("width", 0),
                    height = s.optInt("height", 0),
                    focusDioptres = s.optDouble("focus_dioptres", -1.0).toFloat(),
                    focusWaitMs = s.optInt("focus_wait_ms", 0),
                    lamp = s.optBoolean("lamp", false),
                    given = s.optBoolean("given", false),
                    density = s.optDouble("density", 0.0).let { if (it.isFinite() && it > 0) it else 0.0 },
                    only = s.optString("only", "").takeIf { it == "L" || it == "R" } ?: "",
                    mate = s.optString("mate", ""),
                )
            },
            pages = (o.optJSONArray("pages") ?: JSONArray()).toString(),
            fixes = FixJson.decode(o.optJSONArray("fixes")),
            outlines = shiroikuma.sosa.process.OutlineJson.decode(o.optJSONArray("outlines")),
        )
    }.getOrNull()

    /** A size as a share of a page's height: from a tenth to three times of it, else none. */
    private fun share(v: Double): Double = if (v.isFinite() && v in 0.1..3.0) v else 0.0

    private fun quarter(degrees: Int): Int = (((degrees / 90) % 4) + 4) % 4 * 90
}
