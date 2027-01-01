package shiroikuma.sosa.sk

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.IntentCompat
import androidx.core.graphics.drawable.toBitmap
import shiroikuma.sosa.R
import org.json.JSONArray
import org.json.JSONObject
import java.text.Collator
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The share dialog in place of the system's sheet (白い熊, 2026-12-31; the theme's "Share dialog"): what is shared, and with
 * whom. [SkShareHost] draws it. Nothing else in the app may start a share.
 */
object SkShare {
    internal class Request(val activity: Activity, val send: Intent)

    internal var request by mutableStateOf<Request?>(null)

    /** The screens that can draw the dialog, the one in front last. */
    internal val hosts = CopyOnWriteArrayList<Activity>()

    /** Shares [send], an ACTION_SEND or ACTION_SEND_MULTIPLE of files that is not wrapped into a chooser. The system's sheet comes only where no screen of the app is open. */
    fun open(context: Context, send: Intent) {
        val here = activityOf(context)?.takeIf { it in hosts } ?: hosts.lastOrNull()
        if (here != null) request = Request(here, send)
        else context.startActivity(Intent.createChooser(send, context.getString(R.string.sk_share_title)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    internal fun activityOf(context: Context): Activity? = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()
}

/**
 * One pill of the dialog as it is by itself: an app, or with [link] a place inside of one. [icon] is the icon of the app behind
 * it, null when that is gone; [label] is the original name, by which the first order goes.
 */
internal class SkShareTarget(val key: String, val label: String, val icon: ImageBitmap?, val app: ComponentName?, val link: SkShareLink?) {
    /** The picture the destination came with. */
    val picture: ImageBitmap? = link?.picture?.let { SkShareIcons.unpacked(it) }
}

/**
 * A direct target: a destination inside another app, such as one paired device or one chat. What [destination] is, only that
 * app knows. [name] and [picture], a small PNG in Base64, are what the app gave when it was chosen; what was changed since is
 * a [SkShareEdit].
 */
internal class SkShareLink(val app: String, val destination: String, val name: String, val picture: String? = null) {
    val key: String get() = "link:$app:$destination"
}

/** What was changed on a pill in its editor, only what differs from the pill by itself. [icon] is a key of [SK_SHARE_GLYPHS]; a [picture], an app's icon or one from a file, stands before it. */
internal data class SkShareEdit(val name: String?, val icon: String?, val picture: SkSharePicture?, val color: Int?, val frame: Boolean, val text: Boolean) {
    val changed: Boolean get() = name != null || icon != null || picture != null || color != null
}

/** Asks the app (first) to let one of its destinations be chosen, with the present one (second) marked; null = nothing was chosen. */
internal class SkPickDestination : ActivityResultContract<Pair<String, String?>, SkPickDestination.Picked?>() {
    class Picked(val destination: String, val label: String?, val picture: String?, val isProtected: Boolean)

    override fun createIntent(context: Context, input: Pair<String, String?>): Intent =
        Intent(SkShareTargets.ACTION_PICK).setPackage(input.first).apply { input.second?.let { putExtra(SkShareTargets.EXTRA_DESTINATION, it) } }

    override fun parseResult(resultCode: Int, intent: Intent?): Picked? {
        val to = intent?.takeIf { resultCode == Activity.RESULT_OK }?.getStringExtra(SkShareTargets.EXTRA_DESTINATION)
        if (to.isNullOrEmpty()) return null
        return Picked(to, intent.getStringExtra(EXTRA_LABEL)?.takeIf { it.isNotBlank() }, picture(intent.getByteArrayExtra(EXTRA_ICON)), intent.getBooleanExtra(EXTRA_PROTECTED, false))
    }

    /** It comes from another app: its size is looked at before it is decoded, and what is kept is encoded anew. One that is not as agreed is left out. */
    private fun picture(bytes: ByteArray?): String? = runCatching {
        if (bytes == null || bytes.size !in 1..MOST_BYTES) return null
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        if (o.outMimeType != "image/png" || o.outWidth !in 1..MOST_PX || o.outHeight !in 1..MOST_PX) return null
        SkShareIcons.packed(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
    }.getOrNull()

    private companion object {
        const val EXTRA_LABEL = "shiroikuma.extra.SHARE_DESTINATION_LABEL"
        const val EXTRA_ICON = "shiroikuma.extra.SHARE_DESTINATION_ICON"
        const val EXTRA_PROTECTED = "shiroikuma.extra.SHARE_DESTINATION_PROTECTED"
        const val MOST_PX = 96
        const val MOST_BYTES = 128 * 1024
    }
}

/**
 * The apps a share can go to, their order, the hidden ones and the direct targets. The contract between the 白い熊 apps is
 * written down in 書類管理's skui/SkShareDestination.kt (this app shares files only, never a text): an app that answers [ACTION_PICK] lets one of its destinations be
 * chosen and gives back an opaque text, which goes with every later share.
 */
internal object SkShareTargets {
    // named in the manifest's queries
    const val ACTION_PICK = "shiroikuma.action.PICK_SHARE_DESTINATION"
    private const val ACTION_SEND_TO = "shiroikuma.action.SEND_TO_DESTINATION"
    const val EXTRA_DESTINATION = "shiroikuma.extra.SHARE_DESTINATION"

    // ---------------------------------------------------------------- what is kept

    private fun list(key: String): List<String> = runCatching { JSONArray(SkUi.text(key)).let { a -> List(a.length()) { a.getString(it) } } }.getOrDefault(emptyList())

    private fun packed(list: List<String>) = if (list.isEmpty()) "" else JSONArray(list).toString()
    private fun store(key: String, list: List<String>) = SkUi.storeText(key, packed(list))

    val order: List<String> get() = list(SkUi.SHARE_ORDER)
    val hidden: List<String> get() = list(SkUi.SHARE_HIDDEN)
    fun resetOrder() = store(SkUi.SHARE_ORDER, emptyList())
    fun hide(key: String, hide: Boolean) = store(SkUi.SHARE_HIDDEN, (hidden - key) + if (hide) listOf(key) else emptyList())

    val links: List<SkShareLink> get() = runCatching {
        JSONArray(SkUi.text(SkUi.SHARE_LINKS)).let { a -> List(a.length()) { i -> a.getJSONObject(i).let { SkShareLink(it.getString("app"), it.getString("destination"), it.optString("name"), it.optString("picture").ifEmpty { null }) } } }
    }.getOrDefault(emptyList())

    private fun packedLinks(links: List<SkShareLink>) =
        if (links.isEmpty()) "" else JSONArray(links.map { JSONObject().put("app", it.app).put("destination", it.destination).put("name", it.name).putOpt("picture", it.picture) }).toString()

    /** The edits by the key of their pill. That of an app that is gone stays: it may come back. */
    val edits: Map<String, SkShareEdit> get() = runCatching {
        val all = JSONObject(SkUi.text(SkUi.SHARE_EDITS).ifEmpty { "{}" })
        all.keys().asSequence().associateWith { k ->
            all.getJSONObject(k).let { SkShareEdit(it.optString("name").ifEmpty { null }, it.optString("icon").ifEmpty { null }, it.optString("picture").ifEmpty { null }?.let { p -> SkSharePicture(p, it.optBoolean("ofApp")) }, if (it.has("color")) it.getInt("color") else null, it.optBoolean("frame"), it.optBoolean("text")) }
        }
    }.getOrDefault(emptyMap())

    private fun packedEdits(edits: Map<String, SkShareEdit>): String {
        if (edits.isEmpty()) return ""
        val all = JSONObject()
        edits.forEach { (k, e) ->
            all.put(k, JSONObject().putOpt("name", e.name).putOpt("icon", e.icon).putOpt("picture", e.picture?.png).putOpt("color", e.color).apply { if (e.picture?.ofApp == true) put("ofApp", true); if (e.frame) put("frame", true); if (e.text) put("text", true) })
        }
        return all.toString()
    }

    fun storeEdit(key: String, edit: SkShareEdit?) = SkUi.storeText(SkUi.SHARE_EDITS, packedEdits(if (edit == null) edits - key else edits + (key to edit)))

    /**
     * Puts [link] in the place of the one with the key [old], or before all others when that is null. Another destination is
     * another key: its place in the order and its edits go along, all in one write. False, with nothing written, when another
     * pill has the destination already.
     */
    fun save(old: String?, link: SkShareLink, edit: SkShareEdit?): Boolean {
        val key = link.key; val now = links
        if (key != old && now.any { it.key == key }) return false
        val at = now.indexOfFirst { it.key == old }
        SkUi.storeTexts(mapOf(
            SkUi.SHARE_LINKS to packedLinks(if (at >= 0) now.toMutableList().also { it[at] = link } else now + link),
            SkUi.SHARE_ORDER to packed(moved(order, old, key)),
            SkUi.SHARE_EDITS to packedEdits((edits - key).let { if (old == null) it else it - old }.let { if (edit == null) it else it + (key to edit) }),
        ))
        return true
    }

    /** The [order] with [key] in the place of [old], or first where there was none. */
    internal fun moved(order: List<String>, old: String?, key: String): List<String> = when (old) {
        key -> order
        null -> listOf(key) + (order - key)
        else -> (order - key).map { if (it == old) key else it }
    }

    fun remove(link: SkShareLink) = SkUi.storeTexts(mapOf(
        SkUi.SHARE_LINKS to packedLinks(links.filter { it.key != link.key }), SkUi.SHARE_ORDER to packed(order - link.key), SkUi.SHARE_EDITS to packedEdits(edits - link.key),
    ))

    /** Keeps the order that is [shown]. Apps that do not take what is shared now stay behind the one they used to follow. */
    fun keepOrder(shown: List<String>) = store(SkUi.SHARE_ORDER, merged(order, shown))

    internal fun merged(before: List<String>, shown: List<String>): List<String> {
        val now = shown.toSet()
        val first = before.takeWhile { it !in now }
        val behind = HashMap<String, MutableList<String>>()
        var last: String? = null
        before.forEach { key -> if (key in now) last = key else last?.let { behind.getOrPut(it) { ArrayList() } += key } }
        return first + shown.flatMap { listOf(it) + behind[it].orEmpty() }
    }

    // ---------------------------------------------------------------- who takes it

    /** Every app that takes [send], in the order that is kept; a new one keeps to the alphabet behind those with a place. Not for the main thread. */
    fun of(context: Context, send: Intent, iconPx: Int): List<SkShareTarget> {
        val pm = context.packageManager; val hide = hidden.toSet(); val names = Collator.getInstance()
        val direct = links.map { target(context, it, iconPx) }
        val apps = pm.queryIntentActivities(send, PackageManager.MATCH_DEFAULT_ONLY).filter { it.activityInfo.exported && it.activityInfo.packageName != context.packageName }
            .map { ComponentName(it.activityInfo.packageName, it.activityInfo.name) to it }.distinctBy { it.first }.filter { it.first.flattenToString() !in hide }
            .map { (at, info) -> SkShareTarget(at.flattenToString(), info.loadLabel(pm).toString(), runCatching { info.loadIcon(pm).toBitmap(iconPx, iconPx).asImageBitmap() }.getOrNull(), at, null) }
            .sortedWith { a, b -> names.compare(a.label, b.label) }
        val places = order.withIndex().associate { it.value to it.index }
        return (direct + apps).sortedBy { places[it.key] ?: Int.MAX_VALUE }
    }

    /** The pill of a direct target. Not for the main thread where there are many. */
    fun target(context: Context, link: SkShareLink, iconPx: Int) =
        SkShareTarget(link.key, link.name, runCatching { context.packageManager.getApplicationIcon(link.app).toBitmap(iconPx, iconPx).asImageBitmap() }.getOrNull(), null, link)

    /** The name of an app that is hidden; its address where it is no longer installed. */
    fun label(context: Context, key: String): String =
        edits[key]?.name ?: runCatching { context.packageManager.let { pm -> pm.getActivityInfo(ComponentName.unflattenFromString(key)!!, 0).loadLabel(pm).toString() } }.getOrDefault(key)

    /** The apps that have places of their own to offer: package and name. */
    fun offering(context: Context): List<Pair<String, String>> = context.packageManager.let { pm ->
        pm.queryIntentActivities(Intent(ACTION_PICK), PackageManager.MATCH_DEFAULT_ONLY).filter { it.activityInfo.exported && it.activityInfo.packageName != context.packageName }
            .map { it.activityInfo.packageName to it.activityInfo.applicationInfo.loadLabel(pm).toString() }.distinct()
    }

    // ---------------------------------------------------------------- on its way

    /** Hands [send] to [target]. */
    fun send(activity: Activity, send: Intent, target: SkShareTarget) {
        val problem = try {
            if (target.link == null) {
                // a task of its own for the other app, as the system's sheet gives it
                activity.startActivity(readable(Intent(send), files(send)).setComponent(target.app).addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK))
                null
            } else deliver(activity, send, target.link)
        } catch (_: ActivityNotFoundException) { R.string.sk_share_failed } catch (_: SecurityException) { R.string.sk_share_failed }
        if (problem != null) SkToast.show(activity.getString(problem))
    }

    /** The files that [send] carries, one or several. */
    internal fun files(send: Intent): List<Uri> =
        if (send.action == Intent.ACTION_SEND_MULTIPLE) IntentCompat.getParcelableArrayListExtra(send, Intent.EXTRA_STREAM, Uri::class.java).orEmpty().filterNotNull()
        else listOfNotNull(IntentCompat.getParcelableExtra(send, Intent.EXTRA_STREAM, Uri::class.java))

    /** The system fills the clip data for its own send actions only, and the right to read goes by the clip data. */
    private fun readable(intent: Intent, files: List<Uri>): Intent = intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply {
        if (files.isNotEmpty()) clipData = ClipData.newRawUri("", files.first()).also { c -> files.drop(1).forEach { c.addItem(ClipData.Item(it)) } }
    }

    /** What goes to [link]: the files of [send] with the destination, for [action]. Several go as a list, one by itself. */
    internal fun addressed(send: Intent, action: String, link: SkShareLink): Intent = files(send).let { files ->
        readable(Intent(action), files).setPackage(link.app).setType(send.type ?: "*/*").putExtra(EXTRA_DESTINATION, link.destination).apply {
            if (files.size > 1) putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(files)) else putExtra(Intent.EXTRA_STREAM, files.firstOrNull())
        }
    }

    /** To a place inside another app. Null where all went well, else what to say. */
    private fun deliver(activity: Activity, send: Intent, link: SkShareLink): Int? {
        val files = files(send)
        if (files.isEmpty()) return R.string.sk_share_failed
        // first the app's own small dialog over our screen, else its ordinary share
        val info = listOf(ACTION_SEND_TO, if (files.size > 1) Intent.ACTION_SEND_MULTIPLE else Intent.ACTION_SEND).firstNotNullOfOrNull { action ->
            val ask = Intent(action).setPackage(link.app).setType(send.type ?: "*/*")
            activity.packageManager.queryIntentActivities(ask, PackageManager.MATCH_DEFAULT_ONLY).firstOrNull { it.activityInfo.exported }
                ?.let { addressed(send, action, link).setComponent(ComponentName(it.activityInfo.packageName, it.activityInfo.name)) }
        } ?: return R.string.sk_share_app_gone
        // the transfer may outlive the window it began in, and with it the right to read
        files.forEach { file -> runCatching { activity.grantUriPermission(link.app, file, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        activity.startActivity(info)
        return null
    }
}
