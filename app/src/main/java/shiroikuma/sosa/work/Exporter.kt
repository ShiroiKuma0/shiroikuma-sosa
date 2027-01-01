package shiroikuma.sosa.work

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc
import shiroikuma.sosa.R
import shiroikuma.sosa.export.BookName
import shiroikuma.sosa.export.Export
import shiroikuma.sosa.project.Project
import shiroikuma.sosa.sk.SkFiles
import shiroikuma.sosa.sk.SkUi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.concurrent.thread
import kotlin.math.abs

/**
 * A book written out as a PDF ([Export]) into a directory that 白い熊 chooses each time: one book at a time, on a thread of
 * its own. The screen only sets what is wanted and shows how far it is ([shiroikuma.sosa.ui.ExportDialog]).
 */
object Exporter {
    /** The book whose export is set, written or just ended; null while there is none. */
    var book by mutableStateOf<String?>(null); private set
    var writing by mutableStateOf(false); private set
    var done by mutableStateOf(0); private set
    var total by mutableStateOf(0); private set
    var stopping by mutableStateOf(false); private set

    /** How an export ended: the file's name and size, or that it was stopped, or what went wrong. */
    class Outcome(val name: String, val file: String, val bytes: Long, val pages: Int, val stopped: Boolean, val error: String, val text: String = "")
    var outcome by mutableStateOf<Outcome?>(null); private set

    @Volatile private var stop = false

    /** The directory of the last export, offered again at the next one. */
    private const val LAST = "export_tree"
    private const val NAME_ALWAYS = "name_always"; private const val NAME_BETWEEN = "name_between"; private const val NAME_NUMBERS = "name_numbers"

    fun open(id: String) { if (!writing) { outcome = null; book = id } }

    /** What the book says of itself in the file: what is set for it, the language its text is read in and the day it was begun where nothing is. */
    fun tags(book: Project): shiroikuma.sosa.export.Tags = shiroikuma.sosa.export.Tags(
        title = book.full, author = book.author.trim(), tags = book.tags, language = book.tongue.ifBlank { book.language.takeIf { it in Texts.LANGUAGES } ?: "" },
        published = book.published, date = book.added.ifBlank { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(java.util.Date(book.created)) }, publisher = book.publisher,
    )

    /** Leaves the export: not while a file is being written. */
    fun close() { if (!writing) { outcome = null; book = null } }

    fun stop() { if (writing) { stop = true; stopping = true } }

    /** The pages that go into the book: every page that is made and not left out, in reading order. */
    fun pages(book: Project, words: Boolean = false): List<Export.Page> {
        // a page that came out of a PDF is as fine as it came
        val fine = book.shots.filter { it.given && it.density > 0 }.associate { it.file to it.density }
        val all = Processor.pages(book)
        // A page is as fine as its page is high against the book's usual page — a spread's page that was not taken again by
        // itself —, so that every page has the book's size on paper ([Export.fineness]). Its picture stays as it is.
        fun high(p: BookPage): Int = p.page?.page?.let { it[3] - it[1] } ?: 0
        val alone = book.shots.filter { it.only.isNotEmpty() }.map { it.file }.toSet()
        val made = all.filter { it.page != null && !it.shot.given && high(it) > 0 }
        val usual = Export.usual(made.filter { it.page?.side != "S" && it.shot.shot !in alone }.map { high(it) }.ifEmpty { made.map { high(it) } })
        fun fineness(p: BookPage): Double {
            fine[p.shot.shot]?.let { return it }
            return if (p.shot.given) Export.FINE else Export.fineness(high(p), usual)
        }
        return all.filter { it.page != null && !it.out }.mapNotNull { p ->
            p.file?.takeIf { it.isFile }?.let { f ->
                val said = if (!words) emptyList() else Processor.whole(book.id, p)?.let { w -> Texts.said(w, p.page!!, p.fix, Texts.tag(book, p.fix)) }.orEmpty()
                Export.Page(f, p.page?.colour != true && f.extension.lowercase() == "png", fineness(p), said, p.face)
            }
        }
    }

    /** How many of the pages that go into the book have no text read as they stand — not counting those that are not to be read. */
    fun unread(book: Project): Int = Processor.pages(book).count { p ->
        p.page != null && !p.out && p.file?.isFile == true && Processor.whole(book.id, p)?.let { w -> Texts.current(w, p.fix?.turn ?: 0, Texts.tag(book, p.fix)) } != true
    }

    /** Whether the PDF gets the pages' text laid over them, and whether the text is written beside it as a file: kept in the app's preferences. */
    private const val LAYER = "export_text_layer"; private const val FILE = "export_text_file"
    fun layer(context: Context): Boolean = context.getSharedPreferences(SkUi.APP_PREFS, Context.MODE_PRIVATE).getBoolean(LAYER, true)
    fun textFile(context: Context): Boolean = context.getSharedPreferences(SkUi.APP_PREFS, Context.MODE_PRIVATE).getBoolean(FILE, false)
    fun layer(context: Context, on: Boolean) { context.getSharedPreferences(SkUi.APP_PREFS, Context.MODE_PRIVATE).edit().putBoolean(LAYER, on).apply() }
    fun textFile(context: Context, on: Boolean) { context.getSharedPreferences(SkUi.APP_PREFS, Context.MODE_PRIVATE).edit().putBoolean(FILE, on).apply() }

    /** How many pages of the book are left out of it by hand. */
    fun leftOut(book: Project): Int = Processor.pages(book).count { it.page != null && it.out }

    /** About how large the book's file comes at the quality [level], in bytes; -1 where nothing can be said. Not for the main thread. */
    fun estimate(book: Project, level: Int, go: () -> Boolean): Long = runCatching {
        if (!Processor.opencv) return -1
        Export.estimate(pages(book), Export.level(level), go = go)
    }.getOrDefault(-1)

    /**
     * How the book will look at the quality [level]: a part of its densest page of print, and of its heaviest colour or grey
     * page, as the file will hold them. The heaviest file is the densest page. Not for the main thread.
     */
    fun previews(book: Project, level: Int): List<Bitmap> = runCatching {
        if (!Processor.opencv) return emptyList()
        pages(book).groupBy { it.text }.toSortedMap(compareByDescending { it }).values.mapNotNull { kind ->
            val page = kind.maxByOrNull { it.file.length() } ?: return@mapNotNull null
            val part = Export.preview(page, Export.level(level)); val shown = Mat()
            try {
                Imgproc.cvtColor(part, shown, if (part.channels() == 1) Imgproc.COLOR_GRAY2RGBA else Imgproc.COLOR_BGR2RGBA)
                Bitmap.createBitmap(shown.cols(), shown.rows(), Bitmap.Config.ARGB_8888).also { Utils.matToBitmap(shown, it) }
            } finally { part.release(); shown.release() }
        }
    }.getOrDefault(emptyList())

    /** The directory to begin at: the one of the last export, a path or an address of Android's picker. */
    fun last(context: Context): Uri? = runCatching {
        context.getSharedPreferences(SkUi.APP_PREFS, Context.MODE_PRIVATE).getString(LAST, null)?.let { Uri.parse(it) }
    }.getOrNull()

    /** What the name of an exported file is put together by ([BookName]): set on the UI page, kept with the app's settings. */
    fun rules(context: Context): BookName.Rules = context.getSharedPreferences(SkUi.APP_PREFS, Context.MODE_PRIVATE).let { p ->
        BookName.Rules(p.getString(NAME_ALWAYS, null) ?: BookName.ALWAYS, p.getString(NAME_BETWEEN, null) ?: BookName.BETWEEN, p.getString(NAME_NUMBERS, null)?.let { BookName.numbers(it) } ?: BookName.NUMBERS)
    }
    fun rules(context: Context, to: BookName.Rules) {
        context.getSharedPreferences(SkUi.APP_PREFS, Context.MODE_PRIVATE).edit().putString(NAME_ALWAYS, to.always).putString(NAME_BETWEEN, to.between).putString(NAME_NUMBERS, BookName.line(to.numbers)).apply()
    }
    /** The rules as they came with the app. */
    fun rulesReset(context: Context) { context.getSharedPreferences(SkUi.APP_PREFS, Context.MODE_PRIVATE).edit().remove(NAME_ALWAYS).remove(NAME_BETWEEN).remove(NAME_NUMBERS).apply() }

    /** The name the file of [book] is offered under: title, subtitle, authors, the library's marks, the year, the tags ([BookName]). */
    fun offered(context: Context, book: Project): String = tags(book).let { t -> BookName.of(book.name, book.subtitle, t.author, t.language, t.published, t.tags, rules(context)) }

    /** The moment as a PDF spells it, with the distance to universal time. */
    private fun moment(): String {
        val now = Date(); val off = TimeZone.getDefault().getOffset(now.time) / 60000
        return "D:" + SimpleDateFormat("yyyyMMddHHmmss", Locale.ROOT).format(now) + String.format(Locale.ROOT, "%s%02d'%02d'", if (off < 0) "-" else "+", abs(off) / 60, abs(off) % 60)
    }

    /** The files an export under the name [typed] writes, as they will be called. */
    fun writes(context: Context, typed: String): List<String> = BookName.typed(typed).let { if (textFile(context)) listOf(it, beside(it)) else listOf(it) }
    private fun beside(pdf: String) = pdf.removeSuffix(".pdf") + ".txt"

    /**
     * Writes the book [id] into the directory [tree], a path or an address of Android's picker ([SkFiles]), at the book's own quality, under the
     * name [named] — as it was offered, or as it was changed in the dialog —, else under the name that is offered. What is there already
     * is replaced only with [replace], and only once the new file is whole; otherwise the new file gets a number.
     */
    fun start(context: Context, id: String, tree: Uri, named: String? = null, replace: Boolean = false) {
        val project = shiroikuma.sosa.project.ProjectStore.get(id) ?: return
        if (writing) return
        val app = context.applicationContext; val layer = layer(app); val beside = textFile(app)
        val pages = pages(project, layer || beside)
        app.getSharedPreferences(SkUi.APP_PREFS, Context.MODE_PRIVATE).edit().putString(LAST, tree.toString()).apply()
        book = id; outcome = null; stop = false; stopping = false; done = 0; total = pages.size; writing = true
        val producer = app.getString(R.string.app_name) + " " + (runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull() ?: "")
        thread(name = "export") {
            var doc: Uri? = null; var txt: Uri? = null; var name = named?.takeIf { it.isNotBlank() }?.let { BookName.typed(it) } ?: offered(app, project)
            val end = try {
                check(Processor.opencv) { "OpenCV is not there" }
                check(pages.isNotEmpty()) { "no pages" }
                val into = SkFiles.root(tree)
                val over = replace && SkFiles.isPath(into)
                fun made(mime: String, called: String) = SkFiles.create(app, into, mime, if (over) "$called.part" else called)
                doc = made("application/pdf", name)
                // the directory may have given the file another name, where one of this name was there already
                if (!over) SkFiles.name(app, doc)?.let { n -> name = n }
                val size = checkNotNull(app.contentResolver.openOutputStream(doc, "w")) { "the file could not be opened" }.buffered(1 shl 16).use { out ->
                    Export.write(if (layer) pages else pages.map { Export.Page(it.file, it.text, it.density, side = it.side) }, out, project.full, project.author.trim(), producer.trim(), moment(), project.rightFirst, Export.level(project.quality), tags(project)) { n -> done = n; !stop }
                }
                if (size < 0) Outcome(project.name, name, 0, done, true, "") else {
                    done = pages.size
                    // the text beside the PDF, under the same name
                    var text = ""
                    if (beside) {
                        val words = shiroikuma.sosa.export.TextFile.book(pages.map { it.said })
                        text = beside(name)
                        txt = made("text/plain", text)
                        if (!over) SkFiles.name(app, txt)?.let { n -> text = n }
                        checkNotNull(app.contentResolver.openOutputStream(txt, "w")) { "the text file could not be opened" }.use { it.write(words.toByteArray(Charsets.UTF_8)) }
                    }
                    // from here on the new file stands in the old one's place, and is not to be deleted any more
                    if (over) { SkFiles.replace(doc, name); doc = null; txt?.let { SkFiles.replace(it, text) }; txt = null }
                    Outcome(project.name, name, size, pages.size, false, "", text)
                }
            } catch (e: Throwable) { Outcome(project.name, name, 0, done, false, e.message?.take(300) ?: e.toString().take(300)) }
            // a file that is not whole is not left behind
            if (end.stopped || end.error.isNotEmpty()) listOfNotNull(doc, txt).forEach { d -> SkFiles.delete(app, d) }
            outcome = end; writing = false; stopping = false
        }
    }
}
