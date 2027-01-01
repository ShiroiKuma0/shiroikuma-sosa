package shiroikuma.sosa

import android.app.Application
import android.content.Context
import kotlin.concurrent.thread
import shiroikuma.sosa.capture.CaptureStore
import shiroikuma.sosa.diag.Diag
import shiroikuma.sosa.project.ProjectStore
import shiroikuma.sosa.sk.SkLanguage
import shiroikuma.sosa.sk.SkUi

class SosaApp : Application() {
    // Below Android 13 the chosen language does not reach the application context by itself, and
    // what is built off it (a notification) would come out in the system's language.
    override fun attachBaseContext(base: Context) = super.attachBaseContext(SkLanguage.wrap(base))

    override fun onCreate() {
        super.onCreate()
        SkUi.init(this)
        shiroikuma.sosa.sk.SkTagStore.load(this)
        Diag.init(this)
        CaptureStore.init(this)
        ProjectStore.init(this)
        // Asserted at every start: the system forgets the per-app language over a sideloaded update.
        SkLanguage.reassert(this)
        val keepDays = SkUi.diagKeepDays
        thread(name = "diag-clean-up") { Diag.cleanUp(this, keepDays) }
    }
}
