package shiroikuma.sosa.diag

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import shiroikuma.sosa.MainActivity
import shiroikuma.sosa.R

/**
 * The notice that stays while anything is being recorded: it says so, and offers "Mark" (a
 * numbered line in the recording) and "Turn all off".
 */
object DiagNotice {
    private const val CHANNEL = "diag"
    private const val ID = 1
    const val MARK = "shiroikuma.sosa.diag.MARK"
    const val OFF = "shiroikuma.sosa.diag.OFF"

    /** Whether the system lets the app post a notice; before Android 13 it always does. */
    fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Shows the notice while something is recorded and takes it away when nothing is. */
    fun update(context: Context) {
        val app = context.applicationContext
        val manager = app.getSystemService(NotificationManager::class.java) ?: return
        if (!Diag.anyOn) { manager.cancel(ID); return }
        if (!allowed(app)) return
        val words = shiroikuma.sosa.sk.SkLanguage.words(app)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, words.getString(R.string.sk_diag_notice_channel), NotificationManager.IMPORTANCE_LOW))
        fun action(name: String, request: Int) = PendingIntent.getBroadcast(
            app, request, Intent(app, DiagReceiver::class.java).setAction(name), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val open = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notice = Notification.Builder(app, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher_monochrome)
            .setContentTitle(words.getString(R.string.sk_diag_notice_title))
            .setContentText(words.getString(R.string.sk_diag_kind_capture))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(null, words.getString(R.string.sk_diag_mark), action(MARK, 1)).build())
            .addAction(Notification.Action.Builder(null, words.getString(R.string.sk_diag_all_off), action(OFF, 2)).build())
            .build()
        runCatching { manager.notify(ID, notice) }
    }
}

/** Takes the notice's two actions. */
class DiagReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            // The app's own toast lives in its window: it is used while that window is in front, the system's otherwise.
            DiagNotice.MARK -> {
                val text = shiroikuma.sosa.sk.SkLanguage.words(context).getString(R.string.sk_diag_mark_done, Diag.mark(context))
                if (shiroikuma.sosa.MainActivity.inFront) shiroikuma.sosa.sk.SkToast.show(text) else Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            }
            DiagNotice.OFF -> Diag.allOff(context)
        }
    }
}
