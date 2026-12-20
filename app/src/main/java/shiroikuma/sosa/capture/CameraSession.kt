package shiroikuma.sosa.capture

import android.content.Context
import android.graphics.ImageFormat
import android.graphics.Rect
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.MeteringRectangle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import shiroikuma.sosa.project.CaptureSize
import shiroikuma.sosa.diag.Diag
import shiroikuma.sosa.project.FocusMode

/** One shot as the camera handed it over, with the moments of its making (milliseconds since boot). */
class Captured(
    val bytes: ByteArray, val width: Int, val height: Int, val rotation: Int,
    val pressAt: Long, val fireAt: Long, val doneAt: Long,
    val afAtPress: Int, val afAtFire: Int, val dioptres: Float,
)

/**
 * The camera of the capture screen: the main rear camera, a preview and a still capture that does
 * not start a focus search of its own — but for the locked mode's first shot, which finds the
 * focus that all later ones keep. The three focus modes, the lock of exposure and white
 * balance and the lamp are set through the Camera2 interop; the focus state is read off every
 * frame of the preview.
 *
 * Everything here is called on the main thread; [shoot] answers on the capture thread.
 */
@OptIn(ExperimentalCamera2Interop::class)
class CameraSession(private val context: Context) {
    private val main = Handler(Looper.getMainLooper())
    // One thread that ends by itself when idle: it is never shut down, so a shot that the camera
    // answers after the screen was left still finds it.
    private val executor = ThreadPoolExecutor(0, 1, 20, TimeUnit.SECONDS, LinkedBlockingQueue()) { Thread(it, "capture") }
    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var region: MeteringRectangle? = null
    private var mode = FocusMode.CONTINUOUS
    private var manual = 0f
    private var bound = 0
    private var torch = false

    /** What the preview is drawn from. */
    var surfaceRequest by mutableStateOf<SurfaceRequest?>(null)
        private set

    /** True once the camera runs. */
    var ready by mutableStateOf(false)
        private set

    /** Why the camera does not run, in the system's words; null while it does. */
    var failure by mutableStateOf<String?>(null)
        private set

    /** The camera's focus state, one of CaptureResult.CONTROL_AF_STATE_*. */
    var afState by mutableIntStateOf(CaptureResult.CONTROL_AF_STATE_INACTIVE)
        private set

    /** Whether exposure and white balance are held. */
    var exposureLocked by mutableStateOf(false)
        private set

    /** Whether the lens can be set by hand: the camera lists the mode and a nearest distance. */
    var manualAvailable by mutableStateOf(false)
        private set

    /** The nearest distance the lens reaches, in dioptres; 0 for a fixed lens. */
    var nearestDioptres by mutableFloatStateOf(0f)
        private set

    /** Whether the one focus search of the locked mode is running, and whether the last one found focus. */
    var focusing by mutableStateOf(false)
        private set
    var lockFound by mutableStateOf(true)
        private set

    /** Whether the locked mode holds a focus. It holds none until the first shot, which finds it. */
    var held by mutableStateOf(false)
        private set

    /** The size of the shots, once known. */
    var shotSize by mutableStateOf<Size?>(null)
        private set

    /** What the camera says of itself, for the trace: one line. */
    var facts = ""
        private set

    /** The lens' present distance in dioptres as the last frame reported it; below 0 when it reports none. */
    @Volatile
    var dioptres = -1f
        private set

    @Volatile private var lastAf = CaptureResult.CONTROL_AF_STATE_INACTIVE
    @Volatile private var aeState = 0
    @Volatile private var awbState = 0

    // The watch on the preview (白い熊, 2026-12-20: the picture went black with the phone close to the page, and only leaving the
    // screen brought it back): the time of the last frame, and what the frames say of light and lens.
    @Volatile private var lastFrame = 0L
    @Volatile private var frames = 0
    @Volatile private var exposureNs = 0L
    @Volatile private var iso = 0
    private var again: (() -> Unit)? = null
    private var shown: () -> Boolean = { true }
    private var boundAt = 0L
    private var toldLight = 0.0
    private var toldDioptres = -1f
    private var toldState = ""

    // The lens the frames come through. The phone's rear camera "0" is three lenses under one name, and goes over to the
    // widest — its macro lens — by itself when something is nearer than the main lens can focus; from there this app got a
    // black picture, and the phone never went back (白い熊's shoot of 2026-12-20, 16:15: frames at 30 a second, focal length
    // 1.95 mm instead of 5.75, sensitivity at its top, the shot black). So the main lens is opened by itself where the phone
    // offers it as a camera of its own ([alone]) — a single lens has nothing to go over to —, and where it is not, a frame
    // from another lens has the camera bound again.
    @Volatile private var focalNow = 0f
    @Volatile private var mainFocal = 0f
    /** Whether the camera asked for is the main lens by itself, and whether that one would not start in this session. */
    private var solo = false
    private var soloFailed = false

    /** Whether the frames come through another lens than the main one. */
    private fun astray(): Boolean { val now = focalNow; val main = mainFocal; return main > 0f && now > 0f && kotlin.math.abs(now - main) > 0.05f * main }

    /** Looks at the preview every [WATCH_MS]: a line in the trace when its light, its lens or its pace changes much, and the camera
     *  bound anew when no frame has come for [STALL_MS]. */
    private val watch = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            // out of sight the camera rests, and no frame is no fault
            if (!shown()) { lastFrame = 0L; frames = 0; boundAt = now; main.postDelayed(this, WATCH_MS); return }
            val n = frames; frames = 0
            val light = exposureNs / 1e6 * iso; val d = dioptres
            val quiet = lastFrame != 0L && now - lastFrame > STALL_MS && now - boundAt > 2 * STALL_MS
            val changed = (toldLight > 0 && light > 0 && (light / toldLight > 1.6 || toldLight / light > 1.6)) || (toldLight == 0.0 && light > 0) ||
                kotlin.math.abs(d - toldDioptres) > 1.5f || n < 4
            if (changed || quiet) {
                Diag.note(context, "preview: $n frames in $WATCH_MS ms, last ${now - lastFrame} ms ago, exposure ${"%.1f".format(exposureNs / 1e6)} ms, iso $iso, lens ${"%.2f".format(d)} dioptres, ae $aeState, af $lastAf, held $exposureLocked")
                toldLight = light; toldDioptres = d
            }
            if (quiet) {
                Diag.note(context, "preview stalled: no frame for ${now - lastFrame} ms — the camera is bound again")
                again?.invoke()
                return
            }
            // the main lens by itself gave no frame at all: the phone does not let it be used so, and the camera of all lenses is taken
            if (solo && !soloFailed && lastFrame == 0L && now - boundAt > NEVER_MS) {
                soloFailed = true
                Diag.note(context, "the main lens by itself gave no frame in ${now - boundAt} ms — the camera of all lenses is bound instead")
                again?.invoke()
                return
            }
            if (astray() && now - boundAt > ASTRAY_MS) {
                Diag.note(context, "another lens: the frames come at ${"%.2f".format(focalNow)} mm, the main lens is ${"%.2f".format(mainFocal)} mm — the camera is bound again")
                focalNow = 0f
                again?.invoke()
                return
            }
            main.postDelayed(this, WATCH_MS)
        }
    }

    private val results = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
            dioptres = result.get(CaptureResult.LENS_FOCUS_DISTANCE) ?: -1f
            lastFrame = SystemClock.elapsedRealtime(); frames++
            exposureNs = result.get(CaptureResult.SENSOR_EXPOSURE_TIME) ?: 0L
            iso = result.get(CaptureResult.SENSOR_SENSITIVITY) ?: 0
            focalNow = result.get(CaptureResult.LENS_FOCAL_LENGTH) ?: 0f
            aeState = result.get(CaptureResult.CONTROL_AE_STATE) ?: 0
            awbState = result.get(CaptureResult.CONTROL_AWB_STATE) ?: 0
            val af = result.get(CaptureResult.CONTROL_AF_STATE) ?: CaptureResult.CONTROL_AF_STATE_INACTIVE
            if (af != lastAf) {
                lastAf = af
                main.post { afState = af; if (mode == FocusMode.CONTINUOUS && focused(af)) fireWaiting() }
            }
        }
    }

    /** Starts the camera for [owner]; [onReady] is told once it runs. Binding again replaces what ran. */
    fun bind(owner: LifecycleOwner, size: CaptureSize, focus: FocusMode, manualDioptres: Float, lamp: Boolean, onReady: (CameraSession) -> Unit = {}) {
        val mine = ++bound
        failure = null
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (mine != bound) return@addListener
            runCatching {
                val p = future.get()
                provider = p
                val previewBuilder = Preview.Builder().setResolutionSelector(
                    ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build(),
                )
                Camera2Interop.Extender(previewBuilder).setSessionCaptureCallback(results)
                val preview = previewBuilder.build().also { it.setSurfaceProvider { request -> surfaceRequest = request } }
                // Minimise latency: no wait for the camera's three measurements before the shot, and never a focus search.
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setFlashMode(ImageCapture.FLASH_MODE_OFF)
                    .setJpegQuality(95)
                    .setResolutionSelector(selector(size))
                    .build()
                p.unbindAll()
                val cam = p.bindToLifecycle(owner, mainRear(), preview, capture)
                // What the camera says of its own state goes into the trace: an error there is what a black picture would come from.
                cam.cameraInfo.cameraState.observe(owner) { st ->
                    val line = "${st.type}" + (st.error?.let { " error ${it.code}" } ?: "")
                    if (mine == bound && line != toldState) { toldState = line; Diag.note(context, "camera state $line") }
                }
                camera = cam
                imageCapture = capture
                readFacts(cam, capture)
                mode = if (focus == FocusMode.MANUAL && !manualAvailable) FocusMode.CONTINUOUS else focus
                manual = manualDioptres.coerceIn(0f, nearestDioptres)
                exposureLocked = false
                held = false
                focusing = false
                lockFound = true
                apply()
                torch = lamp
                if (lamp) cam.cameraControl.enableTorch(true)
                measureExposure()
                ready = true
                lastFrame = 0L; frames = 0; focalNow = 0f; boundAt = SystemClock.elapsedRealtime(); toldLight = 0.0; toldDioptres = -1f
                again = { bind(owner, size, mode, manual, torch, onReady) }
                shown = { owner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) }
                main.removeCallbacks(watch); main.postDelayed(watch, WATCH_MS)
                onReady(this)
            }.onFailure {
                // the main lens by itself would not start: once more, with the camera of all lenses
                if (solo && !soloFailed) {
                    soloFailed = true
                    Diag.note(context, "the main lens by itself did not start (${it.message ?: it}) — the camera of all lenses is bound instead")
                    bind(owner, size, focus, manualDioptres, lamp, onReady)
                } else { failure = it.message ?: it.toString(); ready = false }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    /** Stops the camera; a later [bind] starts it again. */
    fun unbind() {
        bound++
        ready = false
        main.removeCallbacksAndMessages(null)
        // A shot that still waited for the focus is told that nothing came, so that its place is given back.
        val left = waiting.toList()
        waiting.clear()
        left.forEach { w -> executor.execute { w.onResult(null) } }
        runCatching { provider?.unbindAll() }
        camera = null
        imageCapture = null
        surfaceRequest = null
    }

    /** The end of the session. */
    fun release() = unbind()

    /**
     * The main rear camera: by Android's convention the one numbered 0, the first rear one where there is no such — and where
     * that is several lenses under one name, its main lens by itself, if the phone offers it ([alone]).
     */
    private fun mainRear(): CameraSelector = CameraSelector.Builder().requireLensFacing(CameraSelector.LENS_FACING_BACK)
        .addCameraFilter { infos ->
            val zero = infos.firstOrNull { runCatching { Camera2CameraInfo.from(it).cameraId }.getOrNull() == "0" } ?: infos.firstOrNull() ?: return@addCameraFilter infos
            val one = if (soloFailed) null else runCatching { alone(infos, zero) }.getOrNull()
            solo = one != null
            listOf(one ?: zero)
        }
        .build()

    /**
     * The main lens of the camera [all] as a camera of its own, among [infos]: one of the lenses [all] is made of, with the
     * focal length and the sensor [all] itself names first. Null where [all] is a single lens, or the phone offers no such camera.
     */
    private fun alone(infos: List<androidx.camera.core.CameraInfo>, all: androidx.camera.core.CameraInfo): androidx.camera.core.CameraInfo? {
        if (android.os.Build.VERSION.SDK_INT < 28) return null
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as android.hardware.camera2.CameraManager
        val allId = Camera2CameraInfo.from(all).cameraId
        val of = manager.getCameraCharacteristics(allId)
        fun several(c: CameraCharacteristics) = c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.contains(CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA) == true
        if (!several(of)) return null
        val focal = of.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: return null
        val sensor = of.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
        val parts = of.physicalCameraIds
        return infos.firstOrNull { info ->
            val id = Camera2CameraInfo.from(info).cameraId
            if (id == allId || id !in parts) return@firstOrNull false
            val c = manager.getCameraCharacteristics(id)
            val f = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: return@firstOrNull false
            !several(c) && kotlin.math.abs(f - focal) < 0.02f * focal && c.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE) == sensor
        }
    }

    /** About twelve megapixels at 4:3, or the largest the camera gives. Sizes are counted the way the sensor lies. */
    private fun selector(size: CaptureSize): ResolutionSelector = when (size) {
        CaptureSize.STANDARD -> ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(ResolutionStrategy(Size(4096, 3072), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
            .build()
        CaptureSize.LARGEST -> ResolutionSelector.Builder()
            .setAllowedResolutionMode(ResolutionSelector.PREFER_HIGHER_RESOLUTION_OVER_CAPTURE_RATE)
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
            .build()
    }

    private fun readFacts(cam: Camera, capture: ImageCapture) {
        val info = Camera2CameraInfo.from(cam.cameraInfo)
        val afModes = info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: IntArray(0)
        val nearest = info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
        val array = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
        val regions = info.getCameraCharacteristic(CameraCharacteristics.CONTROL_MAX_REGIONS_AF) ?: 0
        nearestDioptres = nearest
        mainFocal = info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: 0f
        manualAvailable = nearest > 0f && CameraMetadata.CONTROL_AF_MODE_OFF in afModes
        // Nearly the whole picture: the middle of a spread is the gutter and often blank paper, with
        // nothing to focus on (the middle half alone left such spreads blurred — "Test 3", 2026-12-20).
        region = if (array != null && regions > 0) wide(array) else null
        shotSize = capture.resolutionInfo?.resolution
        val level = when (info.getCameraCharacteristic(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
            CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
            CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
            CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
            CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "3"
            CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
            else -> "?"
        }
        val map = info.getCameraCharacteristic(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val jpeg = (map?.getOutputSizes(ImageFormat.JPEG).orEmpty().toList() + map?.getHighResolutionOutputSizes(ImageFormat.JPEG).orEmpty().toList())
            .sortedByDescending { it.width.toLong() * it.height }.take(8).joinToString(" ") { "${it.width}x${it.height}" }
        facts = "camera ${info.cameraId}${if (solo) " (the main lens by itself)" else ""}, focal length $mainFocal mm, level $level, af modes ${afModes.joinToString(",")}, af regions $regions, " +
            "nearest ${nearest} dioptres, calibration ${info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION)}, " +
            "capabilities ${info.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.joinToString(",")}, " +
            "array ${array?.width()}x${array?.height()}, jpeg sizes $jpeg, shot size ${shotSize?.width}x${shotSize?.height}"
    }

    /** The picture without a tenth at each edge, where the desk and the hands lie. */
    private fun wide(array: Rect): MeteringRectangle {
        val x = array.width() / 10
        val y = array.height() / 10
        return MeteringRectangle(x, y, array.width() - 2 * x, array.height() - 2 * y, MeteringRectangle.METERING_WEIGHT_MAX)
    }

    /** Hands the camera everything that is set at present, in one bundle: a new bundle replaces the old one. */
    private fun apply() {
        val cam = camera ?: return
        val options = CaptureRequestOptions.Builder()
        when (mode) {
            FocusMode.CONTINUOUS -> {
                options.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                region?.let { options.setCaptureRequestOption(CaptureRequest.CONTROL_AF_REGIONS, arrayOf(it)) }
            }
            // The one search and the hold after it are CameraX's own; nothing of ours may overrule its focus mode.
            FocusMode.LOCKED -> Unit
            FocusMode.MANUAL -> {
                options.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_OFF)
                options.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, manual)
            }
        }
        if (exposureLocked) {
            options.setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, true)
            options.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, true)
        }
        runCatching { Camera2CameraControl.from(cam.cameraControl).setCaptureRequestOptions(options.build()) }
    }

    /** Changes the focus mode. Going to the distance by hand with none set takes the lens' present one. */
    fun setFocus(next: FocusMode, manualDioptres: Float): Float {
        val cam = camera ?: return manualDioptres
        if (mode == FocusMode.LOCKED && next != FocusMode.LOCKED) runCatching { cam.cameraControl.cancelFocusAndMetering() }
        mode = if (next == FocusMode.MANUAL && !manualAvailable) FocusMode.CONTINUOUS else next
        manual = (if (manualDioptres > 0f) manualDioptres else dioptres.coerceAtLeast(0f)).coerceIn(0f, nearestDioptres)
        held = false
        lockFound = true
        apply()
        return manual
    }

    /** The distance by hand, in dioptres. */
    fun setManual(dioptres: Float) {
        manual = dioptres.coerceIn(0f, nearestDioptres)
        if (mode == FocusMode.MANUAL) apply()
    }

    /** The locked mode's one search on the middle of the picture; the lens then stays where it ends. */
    fun focusOnce() {
        val cam = camera ?: return
        if (mode != FocusMode.LOCKED) return
        val point = SurfaceOrientedMeteringPointFactory(1f, 1f).createPoint(0.5f, 0.5f, 0.5f)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF).disableAutoCancel().build()
        focusing = true
        val mine = bound
        runCatching {
            val future = cam.cameraControl.startFocusAndMetering(action)
            future.addListener({
                if (mine != bound) return@addListener
                focusing = false
                lockFound = runCatching { future.get().isFocusSuccessful }.getOrDefault(false)
                // A search that found nothing holds nothing: the next shot searches again.
                held = lockFound
                fireWaiting()
            }, ContextCompat.getMainExecutor(context))
        }.onFailure { focusing = false; lockFound = false; held = false; fireWaiting() }
    }

    private var measureStart = 0L
    private val settle = object : Runnable {
        override fun run() {
            val waited = SystemClock.elapsedRealtime() - measureStart
            val settled = (aeState == CaptureResult.CONTROL_AE_STATE_CONVERGED || aeState == CaptureResult.CONTROL_AE_STATE_FLASH_REQUIRED) &&
                awbState == CaptureResult.CONTROL_AWB_STATE_CONVERGED
            if ((waited >= SETTLE_MIN && settled) || waited >= SETTLE_MAX) { exposureLocked = true; apply() } else main.postDelayed(this, 100)
        }
    }

    /** Lets exposure and white balance find their values anew, then holds them for the session. */
    fun measureExposure() {
        if (camera == null) return
        exposureLocked = false
        apply()
        measureStart = SystemClock.elapsedRealtime()
        main.removeCallbacks(settle)
        main.postDelayed(settle, 100)
    }

    /** The lamp: steady light, not a flash per shot. The exposure is measured again under the new light. */
    fun setLamp(on: Boolean) {
        val cam = camera ?: return
        torch = on
        runCatching { cam.cameraControl.enableTorch(on) }
        measureStart = SystemClock.elapsedRealtime()
        exposureLocked = false
        apply()
        main.removeCallbacks(settle)
        main.postDelayed(settle, 400)
    }

    /** A shot that waits for the focus: [run] takes it, at the latest when its time is up. */
    private inner class Waiting(val press: Long, val afAtPress: Int, val onResult: (Captured?) -> Unit) : Runnable {
        override fun run() { if (waiting.remove(this)) fire(press, afAtPress, onResult) }
    }

    private val waiting = ArrayList<Waiting>()

    private fun fireWaiting() {
        if (waiting.isEmpty()) return
        waiting.toList().forEach { main.removeCallbacks(it); it.run() }
    }

    /**
     * Takes a shot. In the continuous mode it is taken at once when the picture is in focus, and
     * otherwise as soon as it is, or after [waitLimitMs] at the latest. In the locked mode the first
     * shot — and any shot while no focus is held — starts the one search and is taken when it ends,
     * found or not ([LOCK_WAIT] at the latest); every later one at once. By hand: at once.
     * [onResult] is called on the capture thread, with null when the camera gave nothing.
     */
    fun shoot(waitLimitMs: Int, onResult: (Captured?) -> Unit) {
        val press = SystemClock.elapsedRealtime()
        val afAtPress = lastAf
        // through another lens the picture is black: no shot is taken, and the watch brings the main lens back
        if (astray()) { executor.execute { onResult(null) }; return }
        if (mode == FocusMode.LOCKED && !held) {
            val late = Waiting(press, afAtPress, onResult)
            waiting += late
            main.postDelayed(late, LOCK_WAIT)
            if (!focusing) focusOnce()
        } else if (mode != FocusMode.CONTINUOUS || waitLimitMs <= 0 || focused(afAtPress)) fire(press, afAtPress, onResult)
        else {
            val late = Waiting(press, afAtPress, onResult)
            waiting += late
            main.postDelayed(late, waitLimitMs.toLong())
        }
    }

    private fun fire(press: Long, afAtPress: Int, onResult: (Captured?) -> Unit) {
        val capture = imageCapture
        if (capture == null) { executor.execute { onResult(null) }; return }
        val fireAt = SystemClock.elapsedRealtime()
        val afAtFire = lastAf
        capture.takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val done = SystemClock.elapsedRealtime()
                val result = runCatching {
                    val buffer = image.planes[0].buffer
                    val bytes = ByteArray(buffer.remaining())
                    buffer.get(bytes)
                    Captured(bytes, image.width, image.height, image.imageInfo.rotationDegrees, press, fireAt, done, afAtPress, afAtFire, dioptres)
                }.getOrNull()
                image.close()
                onResult(result)
            }

            override fun onError(exception: ImageCaptureException) = onResult(null)
        })
    }

    companion object {
        private const val SETTLE_MIN = 500L
        private const val WATCH_MS = 700L
        private const val STALL_MS = 2000L
        /** No frame at all this long after the camera was bound: it does not run. */
        private const val NEVER_MS = 4000L
        /** A camera just bound is given this long before frames from another lens count. */
        private const val ASTRAY_MS = 1200L
        private const val SETTLE_MAX = 3000L

        /** The longest a shot of the locked mode waits for its search to end. */
        private const val LOCK_WAIT = 4000L

        /** Whether the camera says the picture is in focus. */
        fun focused(af: Int): Boolean = af == CaptureResult.CONTROL_AF_STATE_PASSIVE_FOCUSED || af == CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED

        /** Whether the camera is looking for the focus. */
        fun searching(af: Int): Boolean = af == CaptureResult.CONTROL_AF_STATE_PASSIVE_SCAN || af == CaptureResult.CONTROL_AF_STATE_ACTIVE_SCAN

        /** The focus state as a word, for the trace. */
        fun afName(af: Int): String = when (af) {
            CaptureResult.CONTROL_AF_STATE_INACTIVE -> "inactive"
            CaptureResult.CONTROL_AF_STATE_PASSIVE_SCAN -> "passive_scan"
            CaptureResult.CONTROL_AF_STATE_PASSIVE_FOCUSED -> "passive_focused"
            CaptureResult.CONTROL_AF_STATE_ACTIVE_SCAN -> "active_scan"
            CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED -> "focused_locked"
            CaptureResult.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED -> "not_focused_locked"
            CaptureResult.CONTROL_AF_STATE_PASSIVE_UNFOCUSED -> "passive_unfocused"
            else -> af.toString()
        }
    }
}
