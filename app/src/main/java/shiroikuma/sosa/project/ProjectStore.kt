package shiroikuma.sosa.project

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableStateMapOf
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The scan projects, in the app's own external storage: "projects/<id>/" with "originals/" (the
 * shots as the camera gave them, never altered), "thumbs/" (small upright copies for the grid),
 * "pages/" (the pages made from the shots), "work/" (what the processing hands from one pass to the next) and "project.json". No file here ends in ".log".
 *
 * The projects are mirrored into Compose state; every change is written to "project.json" at once.
 */
object ProjectStore {
    private val projects = mutableStateMapOf<String, Project>()
    private val main = Handler(Looper.getMainLooper())
    private var root: File? = null

    fun init(context: Context) {
        if (root != null) return
        root = context.applicationContext.getExternalFilesDir(null)?.let { File(it, "projects").apply { mkdirs() } }
        reload()
    }

    /** Reads every project from the storage again. */
    fun reload() {
        val found = root?.listFiles().orEmpty().filter { it.isDirectory }.mapNotNull { dir ->
            val file = File(dir, "project.json")
            if (!file.isFile) null else ProjectJson.decode(dir.name, runCatching { file.readText() }.getOrDefault(""))
        }
        projects.clear()
        found.forEach { projects[it.id] = it }
        order.clear()
        root?.let { r -> order.addAll(runCatching { File(r, ORDER).readLines() }.getOrDefault(emptyList()).map { it.trim() }.filter { it.isNotEmpty() }.distinct()) }
    }

    /** The places the books were given by hand, the first on top: their ids, a line each, in "order.txt" beside the books. */
    private val order = androidx.compose.runtime.mutableStateListOf<String>()
    private const val ORDER = "order.txt"

    /**
     * Puts the book [id] before the book [before] — at the end without one. From then on the list keeps the order it has;
     * only a book made later comes in on top.
     */
    fun place(id: String, before: String?) {
        val ids = all().map { it.id }.toMutableList()
        if (id == before || !ids.remove(id)) return
        ids.add(before?.let { ids.indexOf(it) }?.takeIf { it >= 0 } ?: ids.size, id)
        order.clear(); order.addAll(ids)
        root?.let { r -> runCatching { File(r, ORDER).writeText(ids.joinToString("\n")) } }
    }

    /** Whether the storage is there; without it nothing can be scanned. */
    val available: Boolean get() = root != null

    /** Every project: those not given a place by hand first, the newest on top, then the others in their order ([place]). */
    fun all(): List<Project> {
        val at = order.withIndex().associate { it.value to it.index }
        val (placed, fresh) = projects.values.partition { it.id in at }
        return fresh.sortedByDescending { it.created } + placed.sortedBy { at[it.id] }
    }

    fun get(id: String): Project? = projects[id]

    fun dir(id: String): File? = root?.let { File(it, id) }
    fun originals(id: String): File? = dir(id)?.let { File(it, "originals").apply { mkdirs() } }
    fun thumbs(id: String): File? = dir(id)?.let { File(it, "thumbs").apply { mkdirs() } }
    /** What the processing hands from one pass to the next; can be made again from the originals. */
    fun work(id: String): File? = dir(id)?.let { File(it, "work").apply { mkdirs() } }
    /** The pages made from the shots. */
    fun pages(id: String): File? = dir(id)?.let { File(it, "pages").apply { mkdirs() } }
    /** The text of pages that is kept as it is: what came with a PDF. Not made again like what lies in `work/`. */
    fun texts(id: String): File? = dir(id)?.let { File(it, "texts").apply { mkdirs() } }
    fun original(id: String, shot: Shot): File? = originals(id)?.let { File(it, shot.file) }
    fun thumb(id: String, shot: Shot): File? = thumbs(id)?.let { File(it, shot.file) }

    /** Makes a project named [name] and returns it; null when the storage is not there. */
    fun create(name: String): Project? {
        val root = root ?: return null
        val now = Date()
        var id = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).format(now)
        while (File(root, id).exists()) id += "_"
        val dir = File(root, id)
        if (!dir.mkdirs()) return null
        listOf("originals", "thumbs", "pages").forEach { File(dir, it).mkdirs() }
        val project = Project(id = id, name = name.trim().ifBlank { id }, created = now.time)
        write(project)
        projects[id] = project
        return project
    }

    /** Changes a project through [change] and writes it. Safe from any thread; the state changes on the main one. */
    fun update(id: String, change: (Project) -> Project) {
        if (Looper.myLooper() != Looper.getMainLooper()) { main.post { update(id, change) }; return }
        val next = change(projects[id] ?: return)
        projects[id] = next
        write(next)
    }

    /** Changes what is set by hand for one page of a book; see [Project.fixed]. */
    /** Where the next new shots of a book go: behind this shot. Set from a shot's menu (“Add shots after this one”), moved on by every shot that follows, forgotten when the capture is opened the usual way. */
    val insertAfter = java.util.concurrent.ConcurrentHashMap<String, String>()

    fun move(id: String, files: Set<String>, before: String?) = update(id) { it.moved(files, before) }

    fun outline(id: String, shot: String, quad: DoubleArray?, fold: Double) = update(id) { it.outlined(shot, quad, fold) }

    /** The size of the book's text pages taken from a page's cut ([wide], [high], shares of its page's height), or left to the pages again (0). */
    fun base(id: String, wide: Double, high: Double) = update(id) { it.copy(baseWide = wide, baseHigh = high) }

    fun fix(id: String, shot: String, side: String, change: (shiroikuma.sosa.process.Fix) -> shiroikuma.sosa.process.Fix) = update(id) { it.fixed(shot, side, change) }

    /** Deletes the shots named [files] from a project: their records, their pictures and their small copies. */
    fun deleteShots(id: String, files: Set<String>) {
        val project = projects[id] ?: return
        val gone = project.shots.filter { it.file in files }
        if (gone.isEmpty()) return
        update(id) { p -> p.without(files) }
        gone.forEach { shot -> original(id, shot)?.delete(); thumb(id, shot)?.delete() }
        // what was made from them goes with them
        val names = gone.map { it.file.substringBeforeLast('.') }
        listOfNotNull(work(id), pages(id), texts(id)).forEach { dir -> dir.listFiles().orEmpty().filter { f -> names.any { f.name.startsWith("$it.") || f.name.startsWith("${it}_") } }.forEach { it.delete() } }
    }

    /** Deletes a project with everything in it. */
    fun delete(id: String) {
        projects.remove(id)
        sizes.remove(id)
        order.remove(id)
        dir(id)?.deleteRecursively()
    }

    /** How much room a project takes, in bytes. Walks the files: not for the main thread. */
    fun bytes(id: String): Long = dir(id)?.walkTopDown()?.filter { it.isFile }?.sumOf { it.length() } ?: 0

    /** The room every book was last found to take ([measure]), by its id: what the list of books shows. */
    val sizes = mutableStateMapOf<String, Long>()

    /** Measures the room the book [id] takes and keeps it in [sizes]. Walks the files: not for the main thread. */
    fun measure(id: String) {
        val bytes = bytes(id)
        main.post { if (projects.containsKey(id)) sizes[id] = bytes }
    }

    /** The directory of all books; null when the storage is not there. */
    fun root(): File? = root

    /** Written beside the old file and moved over it, so that a stop in the middle leaves the old one whole. */
    private fun write(project: Project) {
        val dir = dir(project.id) ?: return
        runCatching {
            val fresh = File(dir, "project.json.new")
            fresh.writeText(ProjectJson.encode(project))
            if (!fresh.renameTo(File(dir, "project.json"))) { File(dir, "project.json").writeText(fresh.readText()); fresh.delete() }
        }
    }
}
