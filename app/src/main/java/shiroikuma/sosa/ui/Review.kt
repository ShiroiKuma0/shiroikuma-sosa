package shiroikuma.sosa.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import shiroikuma.sosa.project.Project
import shiroikuma.sosa.sk.SkSize
import shiroikuma.sosa.sk.SkUi
import shiroikuma.sosa.work.BookPage

/**
 * What the review of a book is narrowed to: one kind of page ([kind], as [pageKind] names it; none = every kind), and marks
 * a page must carry ([only]). It belongs to the book whose pages are looked at, and is forgotten with another book. The grid
 * shows the pages that pass; a page's own view steps from one of them to the next.
 */
object Review {
    const val BLURRED = "blurred"; const val HAND = "by-hand"; const val OUT = "out"; const val BAD = "reads-badly"; const val DOUBTED = "doubted"

    private var book by mutableStateOf("")
    var kind by mutableStateOf<String?>(null)
    var only by mutableStateOf(emptySet<String>())

    /** The filters are those of the book [id]: another book starts with none. */
    fun of(id: String) { if (book != id) { book = id; kind = null; only = emptySet() } }

    fun clear() { kind = null; only = emptySet() }

    fun has(page: BookPage, mark: String, book: Project): Boolean = when (mark) {
        BLURRED -> book.shots.getOrNull(page.shotNumber - 1)?.let { book.blurred(it, SkUi.size(SkSize.BLUR_SHARE), edgePercent = SkUi.size(SkSize.BLUR_EDGE)) } == true
        HAND -> page.fix?.shaped == true
        OUT -> page.out
        // a page whose shot was taken again since is not one: what was read is of the old picture, until the new one is made
        BAD -> book.shots.firstOrNull { it.file == page.shot.shot }?.time == page.shot.time && shiroikuma.sosa.work.Processor.whole(book.id, page)?.let { shiroikuma.sosa.work.Texts.bad(it) } == true
        // a page with a line that still carries the mark of a doubted reading (白い熊, 2026-12-24): the list of what is left to look at
        DOUBTED -> book.shots.firstOrNull { it.file == page.shot.shot }?.time == page.shot.time && page.page?.takeIf { it.done }?.let { p ->
            shiroikuma.sosa.work.Processor.whole(book.id, page)?.let { shiroikuma.sosa.work.Texts.marks(it, p, page.fix, shiroikuma.sosa.work.Texts.tag(book, page.fix)) > 0 }
        } == true
        else -> false
    }

    /** The places in [pages] of those that pass, in their order; every place while nothing is on, or for another book than the one narrowed. */
    fun passing(book: Project, pages: List<BookPage>): List<Int> {
        if (book.id != this.book || (kind == null && only.isEmpty())) return pages.indices.toList()
        val kind = kind; val only = only
        return pages.indices.filter { i -> val p = pages[i]; (kind == null || pageKind(p) == kind) && only.all { has(p, it, book) } }
    }
}
