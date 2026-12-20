package shiroikuma.sosa.export

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * A book's text as a plain file: the lines of its pages, as they were read and in their order, put together into
 * paragraphs. A line that ends short of its column ends a paragraph, a line that begins inside it or after a gap
 * begins one; a word broken at a line's end is joined; a paragraph goes on over the end of a page. Page numbers and
 * running heads are left out. Japanese is joined without spaces. Pure Kotlin.
 */
object TextFile {
    /** A line laid along its reading: from [a] to [b] along the line, at [c] across, [thick] broad — all as shares of the page. */
    private class Row(val said: Export.Said) {
        val q = said.quad; val up = said.upright
        val a = if (up) (q[1] + q[3]) / 2 else (q[0] + q[6]) / 2
        val b = if (up) (q[7] + q[5]) / 2 else (q[2] + q[4]) / 2
        val c = if (up) (q[0] + q[2] + q[4] + q[6]) / 4 else (q[1] + q[3] + q[5] + q[7]) / 4
        val thick = max(1e-4f, if (up) (abs(q[2] - q[0]) + abs(q[4] - q[6])) / 2 else (abs(q[7] - q[1]) + abs(q[5] - q[3])) / 2)
        val text = said.text.trim()
        val cjk = text.any { it in '\u3040'..'\u30ff' || it in '\u4e00'..'\u9fff' }
        var from = 0f; var to = 1f
    }

    private val NUMBER = Regex("^[\\s\\-–—·.\\[\\]()]*([0-9]{1,4}|[ivxlcdm]{1,6})[\\s\\-–—·.\\[\\]()]*$", RegexOption.IGNORE_CASE)
    private fun key(t: String) = t.lowercase().filter { it.isLetter() }

    /** The text of the book whose pages hold the lines [pages], each page's in reading order. */
    fun book(pages: List<List<Export.Said>>): String {
        val rows = pages.map { p -> p.map { Row(it) }.filter { it.text.isNotEmpty() } }
        // a running head: the same words at the top of two pages or more (three let a head through that was misread on the others)
        val heads = HashMap<String, Int>()
        for (p in rows) p.take(2).map { key(it.text) }.filter { it.length >= 3 }.distinct().forEach { heads[it] = (heads[it] ?: 0) + 1 }
        val body = rows.map { all ->
            // furigana that was read as a line of its own: much narrower than the lines of the page
            val usual = all.filter { it.cjk }.map { it.thick }.sorted().let { if (it.isEmpty()) 0f else it[it.size / 2] }
            val p = all.filter { !(it.cjk && it.thick < 0.85f * usual && it.b - it.a < 8f * it.thick && it.text.all { c -> c in '\u3040'..'\u30ff' }) }
            p.filterIndexed { i, r ->
                val edge = i < 2 || i >= p.size - 2
                !(edge && NUMBER.matches(r.text)) && !(i < 2 && (heads[key(r.text)] ?: 0) >= 2 && r.text.length < 60)
            }
        }
        // Where a line's column begins and ends: by the lines right before and after it. Not by the whole page — a page that
        // was not laid quite flat has its lines begin a little further in from top to bottom, and each would be taken for a
        // paragraph of its own.
        for (p in body) for ((i, r) in p.withIndex()) {
            val near = (max(0, i - 3)..min(p.size - 1, i + 3)).map { p[it] }.filter { it.up == r.up && min(it.b, r.b) - max(it.a, r.a) > 0.5f * min(it.b - it.a, r.b - r.a) }
            r.from = near.minOf { it.a }; r.to = near.maxOf { it.b }
        }
        val out = StringBuilder(); var last: Row? = null; var lastPage = -1
        for ((n, p) in body.withIndex()) {
            val steps = p.zipWithNext().filter { (x, y) -> x.up == y.up && min(x.b, y.b) > max(x.a, y.a) }.map { (x, y) -> abs(y.c - x.c) }.sorted()
            val pitch = if (steps.isEmpty()) 0f else steps[steps.size / 2]
            for (r in p) {
                val prev = last
                if (prev == null) out.append(r.text)
                else {
                    val short = prev.to - prev.b > (if (prev.cjk) 0.9f else 1.5f) * prev.thick
                    val inside = r.a - r.from > (if (r.cjk) 0.6f else 0.8f) * r.thick
                    val gap = lastPage == n && pitch > 0 && prev.up == r.up && min(prev.b, r.b) > max(prev.a, r.a) && abs(r.c - prev.c) > 1.8f * pitch
                    if (short || inside || gap) out.append("\n\n").append(r.text)
                    else if (prev.cjk || r.cjk) out.append(r.text)
                    else if (out.isNotEmpty() && out.last() in "-‐¬" && r.text.first().isLowerCase() && out.length > 1 && out[out.length - 2].isLetter()) { out.setLength(out.length - 1); out.append(r.text) }
                    else out.append(' ').append(r.text)
                }
                last = r; lastPage = n
            }
        }
        if (out.isNotEmpty()) out.append('\n')
        return out.toString()
    }
}
