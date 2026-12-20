package shiroikuma.sosa.diag

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * Where recorded diagnostics live and what is done with them: counted, kept for a number of days,
 * exported, shared, purged. A recording writes one file per kind and day here, named
 * "sosa-<kind>_<yyyy-MM-dd>.tsv" (or .txt, .jsonl), behind a switch of its own that is off by
 * default. There is one: the timing trace of the capture.
 *
 * A file is never named "*.log": the phone's nightly clean-up deletes those.
 */
object Diag {
    private const val APP = DiagFile.APP
    private val NAME = Regex("^$APP-([a-z0-9-]+)_(\\d{4}-\\d{2}-\\d{2})\\.(txt|tsv|jsonl)$")

    private const val PREFS = "shiroikuma_diag"
    private const val CAPTURE_ON = "capture_on"

    /** The columns of a "shot" row of the capture trace, after the time and the word "shot". */
    const val SHOT_COLUMNS = "project\tfile\tmode\taf_at_press\taf_at_fire\twait_ms\tcapture_ms\tqueue_ms\twrite_ms\tmeasure_ms\tsince_previous_press_ms\tbytes\twidth\theight\tsharpness\tfocus_dioptres\tlamp\tarrow\trotation"

    /** Whether the timing of the capture is recorded. Off until it is switched on on the UI page. */
    var captureOn by androidx.compose.runtime.mutableStateOf(false)
        private set

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        captureOn = prefs.getBoolean(CAPTURE_ON, false)
        DiagNotice.update(context)
    }

    /** True while anything is being recorded. */
    val anyOn: Boolean get() = captureOn

    fun storeCaptureOn(context: Context, on: Boolean) {
        captureOn = on
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(CAPTURE_ON, on).apply()
        // The file says what was recorded, by which build, and what its columns are.
        if (on) {
            note(context, "diag capture on, " + runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull())
            DiagFile.append(context, DiagFile.CAPTURE, "tsv", "columns", "shot", *SHOT_COLUMNS.split('\t').toTypedArray())
        }
        DiagNotice.update(context)
    }

    /** Switches every recording off. */
    fun allOff(context: Context) {
        if (captureOn) storeCaptureOn(context, false)
    }

    private var marks = 0

    /** Writes a numbered line into every running recording, to find a moment again. Returns the number. */
    fun mark(context: Context): Int {
        val n = ++marks
        note(context, "mark #$n")
        return n
    }

    /** A line of words in the capture trace: what the camera can do, a session's start, a failure. */
    fun note(context: Context, line: String) { if (captureOn) DiagFile.append(context, DiagFile.CAPTURE, "tsv", "info", line) }

    /** One shot's row in the capture trace; [fields] in the order of [SHOT_COLUMNS]. */
    fun shot(context: Context, vararg fields: Any?) { if (captureOn) DiagFile.append(context, DiagFile.CAPTURE, "tsv", "shot", *fields.map { it.toString() }.toTypedArray()) }

    /** Raised after a clean-up or a purge, so that a writer holding a file open knows to open it again. */
    @Volatile
    var generation = 0
        private set

    /** The app's own diag directory, readable over adb without a permission; null while the storage is not there. */
    fun dir(context: Context): File? = DiagFile.dir(context)

    class Entry(val file: File, val kind: String, val day: String) {
        /** From when to when the file was written, "08:01–09:40": its first line's stamp and its last change. */
        val span: String get() {
            val first = runCatching { file.bufferedReader().use { it.readLine() } }.getOrNull()?.take(5)?.takeIf { Regex("\\d\\d:\\d\\d").matches(it) }
            val last = SimpleDateFormat("HH:mm", Locale.ROOT).format(Date(file.lastModified()))
            return if (first == null || first == last) last else "$first–$last"
        }
    }

    /** One kind of recording: its files, their size, and its first and last day. */
    class Kind(val kind: String, val files: Int, val bytes: Long, val firstDay: String, val lastDay: String)

    class Inventory(val entries: List<Entry>) {
        val files: Int get() = entries.size
        val bytes: Long = entries.sumOf { it.file.length() }
        val firstDay: String = entries.minOfOrNull { it.day }.orEmpty()
        val lastDay: String = entries.maxOfOrNull { it.day }.orEmpty()
        val kinds: List<Kind> = entries.groupBy { it.kind }.toSortedMap().map { (kind, list) ->
            Kind(kind, list.size, list.sumOf { it.file.length() }, list.minOf { it.day }, list.maxOf { it.day })
        }
    }

    /** Everything in the directory. A file named otherwise than the pattern counts under its own name's day of change. */
    fun inventory(context: Context): Inventory {
        val day = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
        return Inventory(dir(context)?.listFiles().orEmpty().filter { it.isFile }.sortedBy { it.name }.map { file ->
            val match = NAME.find(file.name)
            Entry(file, match?.groupValues?.get(1) ?: "other", match?.groupValues?.get(2) ?: day.format(Date(file.lastModified())))
        })
    }

    /** Deletes what is older than [keepDays] days; 0 keeps everything. Returns the files deleted. */
    fun cleanUp(context: Context, keepDays: Int): Int {
        if (keepDays <= 0) return 0
        val oldest = LocalDate.now().minusDays(keepDays.toLong()).toString()
        val gone = inventory(context).entries.count { it.day < oldest && it.file.delete() }
        if (gone > 0) generation++
        return gone
    }

    /** Deletes every recorded file. Returns the files deleted. */
    fun purge(context: Context): Int {
        val gone = inventory(context).entries.count { it.file.delete() }
        generation++
        return gone
    }

    /** Where the export's directory picker opens first: "tmp" on the device's own storage. */
    fun exportStart(): Uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:tmp")

    /**
     * Copies every file into a new subdirectory of [tree], named by the time of the export.
     * Returns the subdirectory's name and the files copied.
     */
    fun exportTo(context: Context, tree: Uri): Pair<String, Int> {
        val resolver = context.contentResolver
        val name = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).format(Date()) + "_$APP-diag"
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val target = DocumentsContract.createDocument(resolver, parent, DocumentsContract.Document.MIME_TYPE_DIR, name) ?: error("no directory")
        var copied = 0
        inventory(context).entries.forEach { entry ->
            // A type the provider knows no extension for keeps the name as it is given.
            val mime = when (entry.file.extension) { "txt" -> "text/plain"; "tsv" -> "text/tab-separated-values"; else -> "application/octet-stream" }
            val document = DocumentsContract.createDocument(resolver, target, mime, entry.file.name) ?: return@forEach
            resolver.openOutputStream(document)?.use { out -> entry.file.inputStream().use { it.copyTo(out) } } ?: return@forEach
            copied++
        }
        return name to copied
    }

    /** An intent that hands every file to another app; null when there is none. */
    fun shareIntent(context: Context): Intent? {
        val uris = inventory(context).entries.map { FileProvider.getUriForFile(context, context.packageName + ".files", it.file) }
        if (uris.isEmpty()) return null
        return Intent(Intent.ACTION_SEND_MULTIPLE).setType("text/plain")
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
