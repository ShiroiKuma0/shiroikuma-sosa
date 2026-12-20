package shiroikuma.sosa.work

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import shiroikuma.sosa.MainActivity
import shiroikuma.sosa.R
import shiroikuma.sosa.diag.DiagNotice
import shiroikuma.sosa.project.ProjectStore
import shiroikuma.sosa.sk.SkLanguage

/**
 * Keeps the making of the pages alive while the app is out of sight: a service in the foreground whose notice shows how
 * far the work is, and which keeps the processor awake under a dark screen. A tap on the notice leads back to the book
 * and its dialog. When the work ends the notice goes; if nobody is looking at the dialog, one more says that it is done.
 */
class PagesService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var lock: PowerManager.WakeLock? = null
    private var book = ""
    private val tick = object : Runnable {
        override fun run() {
            if (Processor.running == null) { finish(); return }
            runCatching { getSystemService(NotificationManager::class.java)?.notify(ID, notice()) }
            main.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        book = Processor.running ?: ""
        getSystemService(NotificationManager::class.java)?.let { m ->
            m.createNotificationChannel(NotificationChannel(CHANNEL, SkLanguage.words(this).getString(R.string.process_notice_channel), NotificationManager.IMPORTANCE_LOW))
            m.cancel(DONE)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID, notice(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else startForeground(ID, notice())
        }
        if (lock == null) lock = runCatching {
            getSystemService(PowerManager::class.java)?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "shiroikuma.sosa:pages")?.apply { setReferenceCounted(false); acquire(6 * 60 * 60 * 1000L) }
        }.getOrNull()
        main.removeCallbacks(tick); main.post(tick)
        return START_NOT_STICKY
    }

    override fun onDestroy() { main.removeCallbacks(tick); runCatching { lock?.release() }; lock = null; super.onDestroy() }

    private fun open(): PendingIntent = PendingIntent.getActivity(
        this, 10, Intent(this, MainActivity::class.java).putExtra(EXTRA_BOOK, book).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun name(): String = ProjectStore.get(book)?.name ?: ""

    private fun notice(): Notification {
        val words = SkLanguage.words(this)
        val text = when (Processor.step) {
            Processor.FINDING -> words.getString(R.string.process_finding, Processor.done, Processor.total)
            Processor.MAKING -> words.getString(R.string.process_making, Processor.done, Processor.total)
            Processor.READING -> words.getString(R.string.process_reading, Processor.done, Processor.total)
            else -> words.getString(R.string.process_cutting)
        }
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher_monochrome)
            .setContentTitle(words.getString(R.string.process_notice_title, name()))
            .setContentText(text)
            .setProgress(1000, (Processor.fraction * 1000).toInt(), false)
            .setContentIntent(open())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun finish() {
        if (Build.VERSION.SDK_INT >= 33) stopForeground(STOP_FOREGROUND_REMOVE) else @Suppress("DEPRECATION") stopForeground(true)
        val end = Processor.outcome
        // Whoever looks at the dialog sees the end there; everybody else is told.
        if (end != null && !(MainActivity.inFront && Processor.shown) && DiagNotice.allowed(this)) {
            val words = SkLanguage.words(this)
            val title = words.getString(if (end.error.isNotEmpty()) R.string.process_failed_title else if (end.stopped) R.string.process_stopped else R.string.process_notice_done)
            val done = Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.mipmap.ic_launcher_monochrome)
                .setContentTitle("$title — ${end.name}")
                .setContentText(words.getString(R.string.process_result, end.pages, end.notMade, clock(end.seconds)))
                .setContentIntent(open())
                .setAutoCancel(true)
                .build()
            runCatching { getSystemService(NotificationManager::class.java)?.notify(DONE, done) }
        }
        stopSelf()
    }

    companion object {
        private const val CHANNEL = "pages"
        private const val ID = 2
        private const val DONE = 3
        const val EXTRA_BOOK = "shiroikuma.sosa.pages.BOOK"

        /** Seconds as a clock: 1:05, or 1:02:03. */
        fun clock(seconds: Long): String = if (seconds >= 3600) "%d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60) else "%d:%02d".format(seconds / 60, seconds % 60)

        /** Takes away the notice that the work is done: it was seen. */
        fun seen(context: Context) { runCatching { context.getSystemService(NotificationManager::class.java)?.cancel(DONE) } }
    }
}
