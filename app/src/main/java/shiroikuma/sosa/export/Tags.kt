package shiroikuma.sosa.export

/**
 * What a book says of itself in its file, beside its pages: the fields a library such as Calibre keeps for a book.
 * [author] names several writers with " & " between them, [tags] several tags with commas; [language] is a code
 * ("en", "cs", "ja"); [published] and [date] — the day the book was taken into the library — are days as
 * "2026-12-20", or only a year, or a year and a month.
 */
data class Tags(
    val title: String = "", val author: String = "", val tags: String = "", val language: String = "",
    val published: String = "", val date: String = "", val publisher: String = "",
) {
    /** The tags one by one. */
    val each: List<String> get() = tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    /** The writers one by one. */
    val writers: List<String> get() = author.split(" & ").map { it.trim() }.filter { it.isNotEmpty() }
}

/**
 * The same as the block of XMP a PDF carries, in the form Calibre writes and reads: Dublin Core for all but [Tags.date],
 * which is Calibre's own `calibre:timestamp`. Nothing in it but the tags — no moment of writing —, so that a book taken
 * in and written again is the same file.
 */
object Xmp {
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    private fun plain(s: String): String = Regex("&(#x?[0-9A-Fa-f]+|amp|lt|gt|quot|apos);").replace(s) { m ->
        when (val e = m.groupValues[1]) {
            "amp" -> "&"; "lt" -> "<"; "gt" -> ">"; "quot" -> "\""; "apos" -> "'"
            else -> runCatching { String(Character.toChars(if (e.startsWith("#x") || e.startsWith("#X")) e.drop(2).toInt(16) else e.drop(1).toInt())) }.getOrDefault(m.value)
        }
    }

    private val DAY = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val MOMENT = Regex("^(\\d{4}-\\d{2}-\\d{2})T.*$")
    /** A day as XMP wants a moment, and back; anything else stays as it is. */
    private fun moment(day: String) = if (DAY.matches(day)) day + "T00:00:00+00:00" else day
    private fun day(moment: String) = MOMENT.find(moment)?.groupValues?.get(1) ?: moment

    fun write(t: Tags): ByteArray {
        fun list(name: String, kind: String, items: List<String>, lang: Boolean = false) = if (items.isEmpty()) "" else
            "<dc:$name><rdf:$kind>" + items.joinToString("") { "<rdf:li" + (if (lang) " xml:lang=\"x-default\"" else "") + ">" + esc(it) + "</rdf:li>" } + "</rdf:$kind></dc:$name>\n"
        val s = "<?xpacket begin=\"\uFEFF\" id=\"W5M0MpCehiHzreSzNTczkc9d\"?>\n" +
            "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\">\n<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">\n" +
            "<rdf:Description rdf:about=\"\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\">\n" +
            list("title", "Alt", listOf(t.title).filter { it.isNotBlank() }, true) +
            list("creator", "Seq", t.writers) +
            list("subject", "Bag", t.each) +
            list("publisher", "Bag", listOf(t.publisher.trim()).filter { it.isNotEmpty() }) +
            list("date", "Seq", listOf(moment(t.published.trim())).filter { it.isNotEmpty() }) +
            list("language", "Bag", listOf(t.language.trim()).filter { it.isNotEmpty() }) +
            "<dc:format>application/pdf</dc:format>\n</rdf:Description>\n" +
            (if (t.date.isBlank()) "" else "<rdf:Description rdf:about=\"\" xmlns:calibre=\"http://calibre-ebook.com/xmp-namespace\">\n<calibre:timestamp>" + esc(moment(t.date.trim())) + "</calibre:timestamp>\n</rdf:Description>\n") +
            "</rdf:RDF>\n</x:xmpmeta>\n<?xpacket end=\"w\"?>"
        return s.toByteArray(Charsets.UTF_8)
    }

    /** What a block of XMP says; empty fields for what it does not say. */
    fun read(xml: String): Tags {
        fun items(name: String): List<String> {
            val body = Regex("<$name[^>]*>(.*?)</$name>", RegexOption.DOT_MATCHES_ALL).find(xml)?.groupValues?.get(1) ?: return emptyList()
            val li = Regex("<rdf:li[^>]*>(.*?)</rdf:li>", RegexOption.DOT_MATCHES_ALL).findAll(body).map { plain(it.groupValues[1]).trim() }.filter { it.isNotEmpty() }.toList()
            return if (li.isNotEmpty() || body.contains("<")) li else listOf(plain(body).trim()).filter { it.isNotEmpty() }
        }
        fun cut(s: String) = s.filter { it.code >= 32 }.take(400)
        return Tags(
            title = cut(items("dc:title").firstOrNull() ?: ""), author = cut(items("dc:creator").joinToString(" & ")), tags = cut(items("dc:subject").joinToString(", ")),
            language = cut(items("dc:language").firstOrNull() ?: "").take(16), published = cut(day(items("dc:date").firstOrNull() ?: "")).take(40),
            date = cut(day(items("calibre:timestamp").firstOrNull() ?: "")).take(40), publisher = cut(items("dc:publisher").firstOrNull() ?: ""),
        )
    }
}
