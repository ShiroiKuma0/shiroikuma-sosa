package shiroikuma.sosa.sk

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject
import shiroikuma.sosa.R
import shiroikuma.sosa.project.ProjectJson
import shiroikuma.sosa.project.ProjectStore

/**
 * The backup of the app: one ZIP, named "shiroikuma-sosa_<yyyy-MM-dd_HH-mm-ss>.zip", with one
 * entry per category. Nothing here touches a screen; the panel calls it.
 *
 * The app's own state is carried as it is stored: every key of the preferences file
 * "shiroikuma_sosa" with its type, whatever a later build keeps there; the switches of the
 * diagnostics ("shiroikuma_diag") go with it, as "diag.json".
 *
 * The books travel in two parts. "books/<id>/" holds what cannot be made again: "project.json",
 * "originals/", "thumbs/" and "texts/"; "books/order.txt" is the order of the list. "made/<id>/"
 * holds "pages/" and "work/": what the pipeline made and what was read. A book taken in without
 * that part has its records emptied, so that its pages are made anew. A restore only ever adds
 * books: one whose id is already there is left as it is, or — where that is asked for — comes in
 * beside it as a copy, under an id of its own and a title that says so.
 */
object SkBackup {
    const val FORMAT = "shiroikuma-sosa-backup"
    const val VERSION = 1
    const val FILE_PREFIX = "shiroikuma-sosa_"
    private const val MIME_ZIP = "application/zip"

    /** A font file larger than this is not restored, and neither is a JSON entry larger than [JSON_LIMIT]. */
    private const val FONT_LIMIT = 40 * 1024 * 1024
    private const val JSON_LIMIT = 4 * 1024 * 1024
    private const val DIAG_PREFS = "shiroikuma_diag"
    private const val DIAG_ENTRY = "diag.json"

    /** What of a book lies under "books/<id>/", and what under "made/<id>/". */
    private val KEPT = listOf("originals", "thumbs", "texts")
    private val MADE = listOf("pages", "work")
    /** Where a restore lays the books down before they take their places, inside "projects/". */
    private const val STAGING = ".in"

    /** How far a backup of books has come, in bytes, and how far it has to go ([total] 0 where that is not known): any thread writes, the panel reads. */
    var done by androidx.compose.runtime.mutableLongStateOf(0L); private set
    var total by androidx.compose.runtime.mutableLongStateOf(0L); private set

    /** A tickable part of the backup. [id] names its entry in the ZIP. */
    enum class Cat(val id: String, @StringRes val label: Int, val onByDefault: Boolean = true) {
        UI("ui", R.string.sk_backup_cat_ui),
        APP("app", R.string.sk_backup_cat_app),
        FONTS("fonts", R.string.sk_backup_cat_fonts, onByDefault = false),
        BOOKS("books", R.string.sk_backup_cat_books),
        /** Only ever together with [BOOKS]. */
        MADE("made", R.string.sk_backup_cat_made);

        /** Whether the part is a directory of files in the ZIP, not one JSON entry. */
        val files: Boolean get() = this == FONTS || this == BOOKS || this == MADE
        val entry: String get() = if (files) "$id/" else "$id.json"

        companion object {
            fun ofEntry(name: String): Cat? = if (name == DIAG_ENTRY) APP else entries.firstOrNull { if (it.files) name.startsWith(it.entry) else name == it.entry }
        }
    }

    class Written(val name: String, val bytes: Long, val categories: Int)

    /** What a restore did: the categories taken, the books [added] and those [left] out because they are there already, by their titles. */
    class Restored(val categories: Int, val added: List<String> = emptyList(), val left: List<String> = emptyList())

    // ------------------------------------------------------------------ the books

    /** The directories of the books: those of "projects/" that hold a "project.json". */
    private fun books(): List<File> = ProjectStore.root()?.listFiles().orEmpty()
        .filter { it.isDirectory && !it.name.startsWith(".") && File(it, "project.json").isFile }.sortedBy { it.name }

    /** The files of a book's directory [sub] that go into a backup. */
    private fun files(book: File, sub: String): List<File> = File(book, sub).listFiles().orEmpty()
        .filter { it.isFile && plain(it.name) && !it.name.endsWith(".part") }.sortedBy { it.name }

    /** A name that is one plain part of a path: never a way out of the directory it is laid in. */
    private fun plain(name: String): Boolean = name.isNotBlank() && !name.startsWith(".") && name.none { it == '/' || it == '\\' || it.code < 32 }

    /** How much a part of the backup holds, in bytes — for the parts that are files. Walks them: not for the main thread. */
    fun size(context: Context, cat: Cat): Long = when (cat) {
        Cat.FONTS -> SkFonts.dir(context).listFiles().orEmpty().filter { it.isFile }.sumOf { it.length() }
        Cat.BOOKS -> books().sumOf { b -> File(b, "project.json").length() + KEPT.sumOf { sub -> files(b, sub).sumOf { it.length() } } }
        Cat.MADE -> books().sumOf { b -> MADE.sumOf { sub -> files(b, sub).sumOf { it.length() } } }
        else -> 0L
    }

    private fun ZipOutputStream.file(name: String, file: File) {
        putNextEntry(ZipEntry(name))
        runCatching { file.inputStream().use { it.copyTo(this, 1 shl 16) } }
        closeEntry()
        done += file.length()
    }

    /** Where the entry [parts] of [cat] is laid under [staging]; null for an entry that is none of a book's. */
    private fun staged(staging: File, cat: Cat, parts: List<String>): File? {
        if (parts.any { !plain(it) }) return null
        return when {
            cat == Cat.BOOKS && parts.size == 2 && parts[1] == "order.txt" -> File(staging, "order.txt")
            cat == Cat.BOOKS && parts.size == 3 && parts[2] == "project.json" -> File(staging, "books/${parts[1]}/project.json")
            cat == Cat.BOOKS && parts.size == 4 && parts[2] in KEPT -> File(staging, "books/${parts[1]}/${parts[2]}/${parts[3]}")
            cat == Cat.MADE && parts.size == 4 && parts[2] in MADE -> File(staging, "made/${parts[1]}/${parts[2]}/${parts[3]}")
            else -> null
        }
    }

    /**
     * The books laid down in [staging] take their places among the books. One that is there already is left as it is;
     * one that came without its pages has its records emptied. With [copyName] a book that is there already comes in
     * beside it, under an id of its own and the title [copyName] makes of its own. Returns the titles of the books added
     * and of those left.
     */
    private fun adopt(root: File, staging: File, withMade: Boolean, copyName: ((String) -> String)?): Pair<List<String>, List<String>> {
        val empty = root.listFiles().orEmpty().none { it.isDirectory && !it.name.startsWith(".") }
        val added = ArrayList<String>(); val left = ArrayList<String>()
        File(staging, "books").listFiles().orEmpty().filter { it.isDirectory }.sortedBy { it.name }.forEach { dir ->
            val id = dir.name
            val json = File(dir, "project.json")
            var project = runCatching { ProjectJson.decode(id, json.readText()) }.getOrNull() ?: return@forEach
            // the id is the directory's name and nothing else: a copy only needs another one, found as a new book's is
            var place = id
            if (File(root, place).exists()) {
                if (copyName == null) { left += project.name; return@forEach }
                while (File(root, place).exists()) place += "_"
                project = project.copy(name = copyName(project.name))
            }
            val made = File(staging, "made/$id")
            val whole = withMade && made.isDirectory
            if (whole) MADE.forEach { sub -> File(made, sub).takeIf { it.isDirectory }?.renameTo(File(dir, sub)) }
            if (!whole || place != id) json.writeText(ProjectJson.encode(if (whole) project else project.copy(pages = "[]")))
            if (dir.renameTo(File(root, place))) added += project.name
        }
        // the order of the list is taken only where there was no list
        val order = File(staging, "order.txt")
        if (empty && added.isNotEmpty() && order.isFile && !File(root, "order.txt").exists()) runCatching { order.copyTo(File(root, "order.txt")) }
        return added to left
    }

    fun fileName(): String = FILE_PREFIX + SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).format(Date()) + ".zip"

    // ------------------------------------------------------------------ the app's own state

    /**
     * A preferences file as JSON, each value with its type ("b", "i", "l", "f", "s", "ss"), so
     * that a long comes back a long and a set a set.
     */
    private fun prefsToJson(context: Context, file: String): JSONObject = JSONObject().apply {
        context.getSharedPreferences(file, Context.MODE_PRIVATE).all.forEach { (key, value) ->
            val typed = when (value) {
                is Boolean -> "b" to value
                is Int -> "i" to value
                is Long -> "l" to value
                is Float -> "f" to value.toDouble()
                is String -> "s" to value
                is Set<*> -> "ss" to JSONArray(value.map { it.toString() })
                else -> null
            } ?: return@forEach
            put(key, JSONObject().put("t", typed.first).put("v", typed.second))
        }
    }

    /** Replaces the preferences file with what [json] holds. An entry that is not of its stated type is left out. */
    private fun prefsFromJson(context: Context, file: String, json: JSONObject) {
        val e = context.getSharedPreferences(file, Context.MODE_PRIVATE).edit().clear()
        json.keys().forEach { key ->
            val entry = json.optJSONObject(key) ?: return@forEach
            val v = entry.opt("v")
            when (entry.optString("t")) {
                "b" -> (v as? Boolean)?.let { e.putBoolean(key, it) }
                "i" -> (v as? Number)?.let { e.putInt(key, it.toInt()) }
                "l" -> (v as? Number)?.let { e.putLong(key, it.toLong()) }
                "f" -> (v as? Number)?.let { e.putFloat(key, it.toFloat()) }
                "s" -> (v as? String)?.let { e.putString(key, it) }
                "ss" -> (v as? JSONArray)?.let { a -> e.putStringSet(key, (0 until a.length()).map { a.optString(it) }.toSet()) }
            }
        }
        e.commit()
    }

    // ------------------------------------------------------------------ writing

    /** Writes [categories] into [out] as a ZIP and closes it. Returns the categories written. */
    fun writeZip(context: Context, categories: Set<Cat>, out: OutputStream): Set<Cat> {
        val ordered = Cat.entries.filter { it in categories }
        val written = LinkedHashSet<Cat>()
        done = 0; total = ordered.sumOf { size(context, it) }
        ZipOutputStream(out).use { zip ->
            zip.json("manifest.json", JSONObject().apply {
                put("format", FORMAT)
                put("version", VERSION)
                put("app", context.packageName)
                put("appVersion", runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty())
                put("createdTs", System.currentTimeMillis())
                put("categories", JSONArray(ordered.map { it.id }))
            })
            ordered.forEach { cat ->
                when (cat) {
                    Cat.UI -> zip.json(cat.entry, SkUi.toJson())
                    Cat.APP -> { zip.json(cat.entry, prefsToJson(context, SkUi.APP_PREFS)); zip.json(DIAG_ENTRY, prefsToJson(context, DIAG_PREFS)) }
                    // pictures are packed already: they are laid in as they are, which is several times faster
                    Cat.BOOKS -> {
                        zip.setLevel(java.util.zip.Deflater.NO_COMPRESSION)
                        ProjectStore.root()?.let { File(it, "order.txt") }?.takeIf { it.isFile }?.let { zip.file("books/order.txt", it) }
                        books().forEach { b ->
                            zip.file("books/${b.name}/project.json", File(b, "project.json"))
                            KEPT.forEach { sub -> files(b, sub).forEach { zip.file("books/${b.name}/$sub/${it.name}", it) } }
                        }
                        zip.setLevel(java.util.zip.Deflater.DEFAULT_COMPRESSION)
                    }
                    Cat.MADE -> {
                        zip.setLevel(java.util.zip.Deflater.NO_COMPRESSION)
                        books().forEach { b -> MADE.forEach { sub -> files(b, sub).forEach { zip.file("made/${b.name}/$sub/${it.name}", it) } } }
                        zip.setLevel(java.util.zip.Deflater.DEFAULT_COMPRESSION)
                    }
                    Cat.FONTS -> SkFonts.dir(context).listFiles().orEmpty().filter { it.isFile && !it.name.endsWith(".part") }.sortedBy { it.name }.forEach { font ->
                        zip.putNextEntry(ZipEntry("fonts/${font.name}"))
                        font.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
                written += cat
            }
        }
        return written
    }

    private fun ZipOutputStream.json(name: String, json: JSONObject) {
        putNextEntry(ZipEntry(name))
        write(json.toString(2).toByteArray())
        closeEntry()
    }

    /**
     * Writes the backup into the directory [tree] names. The archive is written under a ".part"
     * name and takes its final name only once it is complete; a failure removes the part, so
     * that nothing half-written ever looks like a backup.
     */
    fun exportToTree(context: Context, tree: Uri, categories: Set<Cat>): Written {
        val resolver = context.contentResolver
        val name = fileName()
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        var part: Uri? = null
        try {
            part = DocumentsContract.createDocument(resolver, parent, MIME_ZIP, "$name.part") ?: error("no document")
            val counter = Counting(resolver.openOutputStream(part) ?: error("no stream"))
            val written = writeZip(context, categories, counter)
            DocumentsContract.renameDocument(resolver, part, name) ?: error("no rename")
            return Written(name, counter.count, written.size)
        } catch (e: Exception) {
            part?.let { runCatching { DocumentsContract.deleteDocument(resolver, it) } }
            throw e
        }
    }

    private class Counting(val out: OutputStream) : OutputStream() {
        var count = 0L
        override fun write(b: Int) { out.write(b); count++ }
        override fun write(b: ByteArray, off: Int, len: Int) { out.write(b, off, len); count += len }
        override fun flush() = out.flush()
        override fun close() = out.close()
    }

    // ------------------------------------------------------------------ reading

    /** The entry [zip] stands at, up to [JSON_LIMIT]: a file is not trusted to be the size it should be. */
    private fun readJson(zip: ZipInputStream, limit: Int = JSON_LIMIT): JSONObject {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(65536)
        while (true) {
            val n = zip.read(buffer)
            if (n < 0) break
            require(bytes.size() + n <= limit) { "entry too large" }
            bytes.write(buffer, 0, n)
        }
        return JSONObject(bytes.toString(Charsets.UTF_8.name()))
    }

    /**
     * Reads a backup from [input] and returns what to apply; nothing is changed yet except the
     * font files, which are only added. A file is not trusted: entries are matched by name, sizes
     * are limited, and every value is taken only with the type it states.
     */
    fun read(context: Context, input: InputStream, categories: Set<Cat>, copies: Boolean = false): Pending {
        var ui: JSONObject? = null
        var app: JSONObject? = null
        var diag: JSONObject? = null
        var fonts = false
        var known = false
        val root = ProjectStore.root()
        val staging = root?.takeIf { Cat.BOOKS in categories }?.let { File(it, STAGING) }
        staging?.deleteRecursively()
        var books = emptyList<String>() to emptyList<String>()
        done = 0; total = 0
        try {
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "manifest.json") {
                    val manifest = readJson(zip)
                    require(manifest.optString("format") == FORMAT && manifest.optInt("version", -1) in 1..VERSION) { "not a backup of this app" }
                    known = true
                    continue
                }
                val cat = Cat.ofEntry(entry.name) ?: continue
                if (cat !in categories || entry.isDirectory) continue
                when (cat) {
                    Cat.UI -> ui = readJson(zip)
                    Cat.APP -> if (entry.name == DIAG_ENTRY) diag = readJson(zip) else app = readJson(zip)
                    Cat.BOOKS, Cat.MADE -> {
                        val target = staging?.let { staged(it, cat, entry.name.split('/')) } ?: continue
                        target.parentFile?.mkdirs()
                        target.outputStream().use { out ->
                            val buffer = ByteArray(1 shl 16)
                            var read = 0L
                            while (true) {
                                val n = zip.read(buffer)
                                if (n < 0) break
                                out.write(buffer, 0, n); read += n
                            }
                            done += read
                        }
                    }
                    Cat.FONTS -> {
                        // The name alone, never a path out of the fonts directory.
                        val name = File(entry.name).name
                        if (name.isBlank() || name.startsWith(".")) continue
                        val part = File(SkFonts.dir(context), "$name.part")
                        try {
                            part.outputStream().use { out ->
                                val buffer = ByteArray(65536)
                                var total = 0L
                                while (true) {
                                    val n = zip.read(buffer)
                                    if (n < 0) break
                                    total += n
                                    require(total <= FONT_LIMIT) { "font file too large" }
                                    out.write(buffer, 0, n)
                                }
                            }
                            part.renameTo(File(SkFonts.dir(context), name))
                            fonts = true
                        } finally {
                            part.delete()
                        }
                    }
                }
            }
        }
        require(known) { "not a backup of this app" }
        if (root != null && staging != null) books = adopt(root, staging, Cat.MADE in categories, if (copies) { name -> context.getString(R.string.sk_backup_copy_name, name) } else null)
        } finally { staging?.deleteRecursively() }
        return Pending(ui, app, diag, fonts, books.first, books.second)
    }

    /** A backup read and checked, to be applied on the main thread. */
    class Pending(private val ui: JSONObject?, private val app: JSONObject?, private val diag: JSONObject?, private val fonts: Boolean, private val added: List<String>, private val left: List<String>) {
        fun apply(context: Context): Restored {
            app?.let { prefsFromJson(context, SkUi.APP_PREFS, it) }
            diag?.let { prefsFromJson(context, DIAG_PREFS, it) }
            if (added.isNotEmpty()) ProjectStore.reload()
            SkUi.init(context)
            ui?.let { SkUi.fromJson(it); SkLanguage.applyStored(context) }
            if (fonts) SkUi.fontsChanged()
            return Restored(listOfNotNull(ui, app, fonts.takeIf { it }, (added.size + left.size).takeIf { it > 0 }).size, added, left)
        }
    }

    // ------------------------------------------------------------------ the directory

    /** Keeps the right to the directory the picker returned, across restarts. */
    fun keep(context: Context, tree: Uri) {
        context.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        SkUi.storeExportDir(tree.toString())
    }

    /** The directory as a person reads it: "Backups" of "primary:Backups", or the whole id. */
    fun directoryName(tree: String): String = runCatching {
        DocumentsContract.getTreeDocumentId(Uri.parse(tree)).substringAfter(':').ifBlank { DocumentsContract.getTreeDocumentId(Uri.parse(tree)) }
    }.getOrDefault(tree)

    /** The newest complete backup in the directory, with its time; a ".part" is never one. */
    fun newest(context: Context, tree: Uri): Pair<String, Long>? = runCatching {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        var best: Pair<String, Long>? = null
        context.contentResolver.query(children, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_LAST_MODIFIED), null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(0) ?: continue
                if (!name.startsWith(FILE_PREFIX) || !name.endsWith(".zip")) continue
                val modified = c.getLong(1)
                if (best == null || modified > best!!.second) best = name to modified
            }
        }
        best
    }.getOrNull()

    fun stamp(millis: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(Date(millis))

    /** "4.6 MB", "12.0 kB": a size as a person reads it. */
    fun humanSize(bytes: Long): String = when {
        bytes >= 1_073_741_824L -> String.format(Locale.ROOT, "%.2f GB", bytes / 1_073_741_824.0)
        bytes >= 1_048_576L -> String.format(Locale.ROOT, "%.1f MB", bytes / 1_048_576.0)
        bytes >= 1024L -> String.format(Locale.ROOT, "%.1f kB", bytes / 1024.0)
        else -> "$bytes B"
    }

    /** Starts the app again from its launcher entry, then ends this process. */
    fun restart(context: Context) {
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        }
        Runtime.getRuntime().exit(0)
    }
}
