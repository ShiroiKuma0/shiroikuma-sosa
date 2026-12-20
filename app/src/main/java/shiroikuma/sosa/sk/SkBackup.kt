package shiroikuma.sosa.sk

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.annotation.StringRes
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

/**
 * The backup of the app: one ZIP, named "shiroikuma-sosa_<yyyy-MM-dd_HH-mm-ss>.zip", with one
 * entry per category. Nothing here touches a screen; the panel calls it.
 *
 * The app's own state is carried as it is stored: every key of the preferences file
 * "shiroikuma_sosa" with its type, whatever a later build keeps there.
 */
object SkBackup {
    const val FORMAT = "shiroikuma-sosa-backup"
    const val VERSION = 1
    const val FILE_PREFIX = "shiroikuma-sosa_"
    private const val MIME_ZIP = "application/zip"

    /** A font file larger than this is not restored, and neither is a JSON entry larger than [JSON_LIMIT]. */
    private const val FONT_LIMIT = 40 * 1024 * 1024
    private const val JSON_LIMIT = 4 * 1024 * 1024

    /** A tickable part of the backup. [id] names its entry in the ZIP. */
    enum class Cat(val id: String, @StringRes val label: Int, val onByDefault: Boolean = true) {
        UI("ui", R.string.sk_backup_cat_ui),
        APP("app", R.string.sk_backup_cat_app),
        FONTS("fonts", R.string.sk_backup_cat_fonts, onByDefault = false);

        val entry: String get() = if (this == FONTS) "fonts/" else "$id.json"

        companion object {
            fun ofEntry(name: String): Cat? = entries.firstOrNull { if (it == FONTS) name.startsWith("fonts/") else name == it.entry }
        }
    }

    class Written(val name: String, val bytes: Long, val categories: Int)

    /** What a restore did: the categories taken. */
    class Restored(val categories: Int)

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
                    Cat.APP -> zip.json(cat.entry, prefsToJson(context, SkUi.APP_PREFS))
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
    fun read(context: Context, input: InputStream, categories: Set<Cat>): Pending {
        var ui: JSONObject? = null
        var app: JSONObject? = null
        var fonts = false
        var known = false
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
                    Cat.APP -> app = readJson(zip)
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
        return Pending(ui, app, fonts)
    }

    /** A backup read and checked, to be applied on the main thread. */
    class Pending(private val ui: JSONObject?, private val app: JSONObject?, private val fonts: Boolean) {
        fun apply(context: Context): Restored {
            app?.let { prefsFromJson(context, SkUi.APP_PREFS, it) }
            SkUi.init(context)
            ui?.let { SkUi.fromJson(it); SkLanguage.applyStored(context) }
            if (fonts) SkUi.fontsChanged()
            return Restored(listOfNotNull(ui, app, fonts.takeIf { it }).size)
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
