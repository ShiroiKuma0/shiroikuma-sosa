package shiroikuma.sosa.work

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc
import shiroikuma.sosa.R
import shiroikuma.sosa.export.Export
import shiroikuma.sosa.project.Project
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

    fun open(id: String) { if (!writing) { outcome = null; book = id } }

    /** What the book says of itself in the file: what is set for it, the language its text is read in and the day it was begun where nothing is. */
    fun tags(book: Project): shiroikuma.sosa.export.Tags = shiroikuma.sosa.export.Tags(
        title = book.name, author = book.author.trim(), tags = book.tags, language = book.tongue.ifBlank { book.language.takeIf { it in Texts.LANGUAGES } ?: "" },
        published = book.published, date = book.added.ifBlank { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(java.util.Date(book.created)) }, publisher = book.publisher,
    )

    /** Leaves the export: not while a file is being written. */
    fun close() { if (!writing) { outcome = null; book = null } }

    fun stop() { if (writing) { stop = true; stopping = true } }

    /** The pages that go into the book: every page that is made and not left out, in reading order. */
    fun pages(book: Project, words: Boolean = false): List<Export.Page> {
        // a page that came out of a PDF is as fine as it came; a page made from a shot is taken to be of the usual fineness
        val fine = book.shots.filter { it.given && it.density > 0 }.associate { it.file to it.density }
        val all = Processor.pages(book)
        // One page taken again by itself fills the shot, and is larger in points than the book's pages, which were two to a shot:
        // it is as much finer, and comes out at the book's size on paper. Its picture stays as it is.
        fun high(p: BookPage): Int = p.page?.page?.let { it[3] - it[1] } ?: 0
        val usual = all.filter { it.page != null && !it.shot.given && it.page.side != "S" && high(it) > 0 }.map { high(it) }.sorted().let { if (it.isEmpty()) 0 else it[it.size / 2] }
        val alone = book.shots.filter { it.only.isNotEmpty() }.map { it.file }.toSet()
        fun fineness(p: BookPage): Double {
            fine[p.shot.shot]?.let { return it }
            if (usual <= 0 || p.shot.shot !in alone || p.page?.side != "S" || high(p) <= 0) return Export.FINE
            return (Export.FINE * high(p) / usual).coerceIn(Export.FINE * 0.5, Export.FINE * 3)
        }
        return all.filter { it.page != null && !it.out }.mapNotNull { p ->
            p.file?.takeIf { it.isFile }?.let { f ->
                val said = if (!words) emptyList() else Processor.whole(book.id, p)?.let { w -> Texts.said(w, p.page!!, p.fix, Texts.tag(book, p.fix)) }.orEmpty()
                Export.Page(f, p.page?.colour != true && f.extension.lowercase() == "png", fineness(p), said)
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

    /** The directory to offer in the picker: the one of the last export, named the way the picker takes a place to begin at. */
    fun last(context: Context): Uri? = runCatching {
        context.getSharedPreferences(SkUi.APP_PREFS, Context.MODE_PRIVATE).getString(LAST, null)?.let { Uri.parse(it) }
            ?.let { DocumentsContract.buildDocumentUri(it.authority, DocumentsContract.getTreeDocumentId(it)) }
    }.getOrNull()

    /** A name a file can have, from a book's title. */
    fun fileName(title: String): String =
        title.map { if (it.code < 32 || it in "/\\:*?\"<>|") '_' else it }.joinToString("").trim().trim('.').take(120).ifBlank { "book" } + ".pdf"

    /** The moment as a PDF spells it, with the distance to universal time. */
    private fun moment(): String {
        val now = Date(); val off = TimeZone.getDefault().getOffset(now.time) / 60000
        return "D:" + SimpleDateFormat("yyyyMMddHHmmss", Locale.ROOT).format(now) + String.format(Locale.ROOT, "%s%02d'%02d'", if (off < 0) "-" else "+", abs(off) / 60, abs(off) % 60)
    }

    /** Writes the book [id] into the directory [tree], which the system's picker gave, at the book's own quality. */
    fun start(context: Context, id: String, tree: Uri) {
        val project = shiroikuma.sosa.project.ProjectStore.get(id) ?: return
        if (writing) return
        val app = context.applicationContext; val layer = layer(app); val beside = textFile(app)
        val pages = pages(project, layer || beside)
        app.getSharedPreferences(SkUi.APP_PREFS, Context.MODE_PRIVATE).edit().putString(LAST, tree.toString()).apply()
        book = id; outcome = null; stop = false; stopping = false; done = 0; total = pages.size; writing = true
        val producer = app.getString(R.string.app_name) + " " + (runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull() ?: "")
        thread(name = "export") {
            var doc: Uri? = null; var name = fileName(project.name)
            val end = try {
                check(Processor.opencv) { "OpenCV is not there" }
                check(pages.isNotEmpty()) { "no pages" }
                val into = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
                doc = checkNotNull(DocumentsContract.createDocument(app.contentResolver, into, "application/pdf", name)) { "the file could not be made there" }
                // the directory may have given the file another name, where one of this name was there already
                runCatching { app.contentResolver.query(doc, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0)?.let { n -> name = n } } }
                val size = checkNotNull(app.contentResolver.openOutputStream(doc, "w")) { "the file could not be opened" }.buffered(1 shl 16).use { out ->
                    Export.write(if (layer) pages else pages.map { Export.Page(it.file, it.text, it.density) }, out, project.name, project.author.trim(), producer.trim(), moment(), project.rightFirst, Export.level(project.quality), tags(project)) { n -> done = n; !stop }
                }
                if (size < 0) Outcome(project.name, name, 0, done, true, "") else {
                    done = pages.size
                    // the text beside the PDF, under the same name
                    var text = ""
                    if (beside) {
                        val words = shiroikuma.sosa.export.TextFile.book(pages.map { it.said })
                        val txt = checkNotNull(DocumentsContract.createDocument(app.contentResolver, into, "text/plain", name.removeSuffix(".pdf") + ".txt")) { "the text file could not be made there" }
                        text = name.removeSuffix(".pdf") + ".txt"
                        runCatching { app.contentResolver.query(txt, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0)?.let { n -> text = n } } }
                        checkNotNull(app.contentResolver.openOutputStream(txt, "w")) { "the text file could not be opened" }.use { it.write(words.toByteArray(Charsets.UTF_8)) }
                    }
                    Outcome(project.name, name, size, pages.size, false, "", text)
                }
            } catch (e: Throwable) { Outcome(project.name, name, 0, done, false, e.message?.take(300) ?: e.toString().take(300)) }
            // a file that is not whole is not left behind
            if (end.stopped || end.error.isNotEmpty()) doc?.let { d -> runCatching { DocumentsContract.deleteDocument(app.contentResolver, d) } }
            outcome = end; writing = false; stopping = false
        }
    }
}
