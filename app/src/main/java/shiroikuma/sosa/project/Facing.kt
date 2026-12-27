package shiroikuma.sosa.project

/**
 * Which pages of a book face each other, set by hand (白い熊, 2026-12-27): pages photographed one by one, or come out of a
 * PDF, say nothing of it themselves. A page's side is `L`, `R`, or `S` for one that stands alone; a reader shows an `L` and
 * the `R` right behind it side by side — in a book read from the right the `R` comes first.
 *
 * Pure Kotlin, unit-tested. Every function gives, for each page it was handed, the side to set — null for a page that
 * is left as it is.
 */
object Facing {
    /**
     * A page as the pairing sees it: the side it was [found] on (`L` or `R` for a page of a photographed spread, else `S`),
     * whether it is [wide]r than high — a double page taken as one picture —, and whether it is left [out] of the book.
     */
    class Page(val found: String, val wide: Boolean = false, val out: Boolean = false)

    private fun order(rightFirst: Boolean) = if (rightFirst) listOf("R", "L") else listOf("L", "R")

    /** [count] pages, in the order of the book, two by two as a pair; an odd one left at the end stands alone. */
    fun pairs(count: Int, rightFirst: Boolean): List<String> = List(count) { i -> if (i == count - 1 && count % 2 == 1) "S" else order(rightFirst)[i % 2] }

    /**
     * The single pages of [pages] from the place [from] on, two by two: up to the first page of a photographed spread, or to
     * the end where [whole] is set, which leaves such spreads as they are and goes on behind them. A wide page stands alone,
     * and so does a page left without a second one; a page left out is not counted. With [firstAlone] the first page of the
     * book that counts stands alone — its cover.
     */
    fun run(pages: List<Page>, from: Int, whole: Boolean, firstAlone: Boolean, rightFirst: Boolean): List<String?> {
        val to = arrayOfNulls<String>(pages.size); val two = order(rightFirst)
        var open = -1          // the first page of a pair that waits for its second
        var first = firstAlone && pages.take(from).none { !it.out }
        for (i in from.coerceAtLeast(0) until pages.size) {
            val p = pages[i]
            if (p.out) continue
            if (p.found != "S") { if (whole) { open = -1; first = false; continue } else break }
            to[i] = "S"
            if (first || p.wide) { first = false; open = -1; continue }
            if (open < 0) open = i else { to[open] = two[0]; to[i] = two[1]; open = -1 }
        }
        return to.toList()
    }

    /** How a page stands among the others ([joined]): not counted, the first or the second page of a pair, alone, or a left or right page without the other. */
    const val OUT = 0; const val FIRST = 1; const val SECOND = 2; const val ALONE = 3
    /** A page that would be the first of a pair and has no second behind it, and one that would be the second and has no first before it. */
    const val WAITS = -1; const val LATE = -2

    /**
     * How each page stands, as a reader of the exported file pairs them: [faces] are the pages' sides in the order of the
     * book, empty for a page that is not in the file. An `L` with the `R` right behind it is a pair — in a book read from
     * the right the `R` with the `L`.
     */
    fun joined(faces: List<String>, rightFirst: Boolean): IntArray {
        val two = order(rightFirst); val to = IntArray(faces.size)
        val at = faces.indices.filter { faces[it].isNotEmpty() }
        var k = 0
        while (k < at.size) {
            val i = at[k]; val f = faces[i]
            if (f == two[0] && k + 1 < at.size && faces[at[k + 1]] == two[1]) { to[i] = FIRST; to[at[k + 1]] = SECOND; k += 2 }
            else { to[i] = if (f == two[0]) WAITS else if (f == two[1]) LATE else ALONE; k++ }
        }
        return to
    }

    /**
     * The pages at [a] and [b] made a pair by hand (白い熊, 2026-12-27): the side to set for each page of [faces] — as
     * [joined] takes them, empty for a page that is not in the file —, null for a page that stays as it is. The earlier of
     * the two is the first page of the pair. A page that either of them faced until now stands alone. Null where the two
     * are not two pages in a row: only such can face each other in the file.
     */
    fun pair(faces: List<String>, a: Int, b: Int, rightFirst: Boolean): List<String?>? {
        val first = minOf(a, b); val second = maxOf(a, b)
        if (first == second || first !in faces.indices || second !in faces.indices || faces[first].isEmpty() || faces[second].isEmpty()) return null
        if ((first + 1 until second).any { faces[it].isNotEmpty() }) return null
        val two = order(rightFirst); val was = joined(faces, rightFirst)
        val at = faces.indices.filter { faces[it].isNotEmpty() }
        fun mate(i: Int): Int? = at.indexOf(i).let { k -> when (was[i]) { FIRST -> at.getOrNull(k + 1); SECOND -> at.getOrNull(k - 1); else -> null } }
        val to = arrayOfNulls<String>(faces.size)
        listOf(first, second).forEach { i -> mate(i)?.let { m -> if (m != first && m != second) to[m] = "S" } }
        to[first] = two[0]; to[second] = two[1]
        return to.toList()
    }

    /** How many pairs the sides [faces] make. */
    fun count(faces: List<String>, rightFirst: Boolean): Int = joined(faces, rightFirst).count { it == FIRST }
}
