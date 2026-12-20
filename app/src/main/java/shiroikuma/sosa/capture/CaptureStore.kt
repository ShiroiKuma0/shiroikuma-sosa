package shiroikuma.sosa.capture

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import shiroikuma.sosa.project.FocusMode
import shiroikuma.sosa.sk.SkUi

/** What the capture screen was left with: the focus mode, the distance set by hand, the lamp. Travels in Export / Import. */
object CaptureStore {
    private const val FOCUS_MODE = "focus_mode"
    private const val MANUAL_DIOPTRES = "manual_dioptres"
    private const val LAMP = "lamp"

    private var prefs: SharedPreferences? = null

    /** The continuous focus is where a fresh install starts (白い熊, 2026-12-20: the hand moves up and down between shots, which a held lens does not follow). */
    var focusMode by mutableStateOf(FocusMode.CONTINUOUS)
        private set

    /** The distance set by hand, in dioptres (1 / metres); 0 until one is set, and the camera's present one is taken. */
    var manualDioptres by mutableFloatStateOf(0f)
        private set
    var lamp by mutableStateOf(false)
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(SkUi.APP_PREFS, Context.MODE_PRIVATE)
        prefs = p
        focusMode = p.getString(FOCUS_MODE, null)?.let { FocusMode.of(it) } ?: FocusMode.CONTINUOUS
        manualDioptres = runCatching { p.getFloat(MANUAL_DIOPTRES, 0f) }.getOrDefault(0f)
        lamp = runCatching { p.getBoolean(LAMP, false) }.getOrDefault(false)
    }

    fun storeFocusMode(mode: FocusMode) { focusMode = mode; prefs?.edit()?.putString(FOCUS_MODE, mode.key)?.apply() }
    fun storeManualDioptres(dioptres: Float) { manualDioptres = dioptres; prefs?.edit()?.putFloat(MANUAL_DIOPTRES, dioptres)?.apply() }
    fun storeLamp(on: Boolean) { lamp = on; prefs?.edit()?.putBoolean(LAMP, on)?.apply() }
}
