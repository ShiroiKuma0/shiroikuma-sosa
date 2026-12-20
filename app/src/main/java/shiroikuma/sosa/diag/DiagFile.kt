package shiroikuma.sosa.diag

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The writing of a diagnostic line. A file is "sosa-<kind>_<yyyy-MM-dd>.tsv" (or ".txt") — never
 * ".log", which the phone's clean-up deletes — opened, appended to and closed for every line, so a
 * file deleted under the app is simply made again. Every line begins with the time of day.
 */
object DiagFile {
    const val APP = "sosa"

    /** The timing trace of the capture: one row per shot, tab-separated. */
    const val CAPTURE = "capture"

    /** A day's file grows no larger than this, so that a recording gone wild cannot fill the phone. */
    private const val DAY_CAP = 64L * 1024 * 1024

    /** The app's own diag directory, readable over adb without a permission; null while the storage is not there. */
    fun dir(context: Context): File? = context.getExternalFilesDir(null)?.let { File(it, "diag").apply { mkdirs() } }

    /** Appends one line; [fields] are joined by tabs after the time, so a ".tsv" stays one. */
    @Synchronized
    fun append(context: Context, kind: String, extension: String, vararg fields: String) {
        val dir = dir(context) ?: return
        val now = Date()
        runCatching {
            val file = File(dir, "$APP-${kind}_" + SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(now) + "." + extension)
            val separator = if (extension == "tsv") "\t" else " "
            if (file.length() < DAY_CAP) file.appendText(SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT).format(now) + separator + fields.joinToString(separator) { it.replace('\t', ' ').replace('\n', ' ') } + "\n")
        }
    }
}
