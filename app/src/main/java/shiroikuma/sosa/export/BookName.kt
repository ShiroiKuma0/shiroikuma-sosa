package shiroikuma.sosa.export

/**
 * The name the exported file is offered under (白い熊, 2026-12-27), in the form of 白い熊's library:
 *
 *     Antická atletika; Zrození sportu (Jean-Manuel Roubineau) -- [06][607][677] (2026) スポーツ.pdf
 *
 * title, subtitle, the authors in brackets, behind two dashes the marks of the library — a part that is always there
 * and the number of the book's language —, the year it was published, its tags with commas between them. A part the
 * book does not have is left out with its brackets; the part that is always there stays in any case.
 *
 * Pure Kotlin, unit-tested.
 */
object BookName {
    /** What stands behind the dashes in every name, as 白い熊 gave it. */
    const val ALWAYS = "[06][607]"
    /** What stands between a title and its subtitle: a semicolon (白い熊, 2026-12-27; 0.14.1+000 had a comma). */
    const val BETWEEN = "; "
    /** The numbers of the languages, by the language's code, as 白い熊 gave them. */
    val NUMBERS: Map<String, String> = linkedMapOf("cs" to "677", "en" to "007", "ja" to "227", "ru" to "467", "de" to "107")
    /** The most bytes a name has, in UTF-8: a file system takes 255, and the text file beside the PDF has a name as long. */
    const val MOST = 240

    /** What a name is put together by: set on the UI page, kept with the app's settings. */
    class Rules(val always: String = ALWAYS, val between: String = BETWEEN, val numbers: Map<String, String> = NUMBERS)

    private const val BARRED = "/\\*?\"<>|"
    /**
     * [s] without what a file's name cannot hold. A colon becomes a semicolon (白い熊, 2026-12-27) — whatever stands
     * between title and subtitle by the rules —, everything else of that kind a space.
     */
    private fun plain(s: String): String = s.replace(Regex("\\s*:\\s+"), "; ").map { if (it == ':') ';' else if (it.code < 32 || it in BARRED) ' ' else it }.joinToString("").replace(Regex("\\s+"), " ").trim().trim(';').trim()
    private fun bytes(s: String) = s.toByteArray(Charsets.UTF_8).size
    /** [s] with whole characters taken off its end until it has no more than [most] bytes. */
    private fun cut(s: String, most: Int): String {
        if (most <= 0) return ""
        var end = s.length
        while (end > 0 && bytes(s.substring(0, end)) > most) { end--; if (end > 0 && Character.isHighSurrogate(s[end - 1])) end-- }
        return s.substring(0, end).trim().trimEnd(',', ';', '-', '.', ' ')
    }

    /** The number of the [language] — a code as "cs", or one with a region as "cs-CZ" —; empty where none is set for it. */
    fun number(language: String, rules: Rules): String {
        val code = language.trim().lowercase()
        return (rules.numbers[code] ?: rules.numbers[code.substringBefore('-').substringBefore('_')] ?: "").trim()
    }

    /**
     * The name of the file for a book, with ".pdf". Where it would be longer than a file system takes, the subtitle is
     * shortened first and the title after it.
     */
    fun of(title: String, subtitle: String, author: String, language: String, published: String, tags: String, rules: Rules = Rules()): String {
        var head = plain(title).ifEmpty { "book" }
        var under = plain(subtitle)
        val writers = plain(author)
        val marks = plain(rules.always) + number(language, rules).let { n -> if (n.isEmpty()) "" else "[" + plain(n) + "]" }
        val year = Regex("\\d{4}").find(published)?.value ?: ""
        val said = tags.split(',').map { plain(it) }.filter { it.isNotEmpty() }.joinToString(", ")
        val tail = (if (writers.isEmpty()) "" else " ($writers)") + (if (marks.isEmpty()) "" else " -- $marks") + (if (year.isEmpty()) "" else " ($year)") + (if (said.isEmpty()) "" else " $said")
        fun whole() = (head + (if (under.isEmpty()) "" else rules.between + under) + tail).trim().trimEnd('.')
        val room = MOST - 4
        if (bytes(whole()) > room && under.isNotEmpty()) under = cut(under, bytes(under) - (bytes(whole()) - room))
        if (bytes(whole()) > room) head = cut(head, bytes(head) - (bytes(whole()) - room)).ifEmpty { cut(head, 12).ifEmpty { "book" } }
        return cut(whole(), room).ifEmpty { "book" } + ".pdf"
    }

    /** A name as it was typed, made one a file can have: what a name cannot hold is taken out, and it ends in ".pdf". */
    fun typed(name: String): String {
        val stem = name.trim().let { if (it.endsWith(".pdf", ignoreCase = true)) it.dropLast(4) else it }
        return cut(plain(stem).trimEnd('.'), MOST - 4).ifEmpty { "book" } + ".pdf"
    }

    /** The numbers of the languages as one line, for the settings: "cs=677;en=007". */
    fun line(numbers: Map<String, String>): String = numbers.entries.joinToString(";") { it.key + "=" + it.value }
    /** Reads what [line] wrote; what is odd is left out. */
    fun numbers(line: String): Map<String, String> = linkedMapOf<String, String>().apply {
        line.split(';').forEach { one -> val code = one.substringBefore('=', "").trim().lowercase(); val n = one.substringAfter('=', "").trim(); if (code.isNotEmpty() && n.isNotEmpty() && code.length <= 16 && n.length <= 16) put(code, n) }
    }
}
