package shiroikuma.sosa

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import shiroikuma.sosa.capture.CaptureScreen
import shiroikuma.sosa.capture.CaptureStore
import shiroikuma.sosa.project.ProjectStore
import shiroikuma.sosa.sk.SkLanguage
import shiroikuma.sosa.sk.SkRole
import shiroikuma.sosa.sk.SkTheme
import shiroikuma.sosa.sk.SkToastHost
import shiroikuma.sosa.sk.SkUi
import shiroikuma.sosa.sk.SkUiScreen
import shiroikuma.sosa.ui.BookScreen
import shiroikuma.sosa.ui.BooksScreen
import shiroikuma.sosa.ui.PageScreen
import shiroikuma.sosa.ui.ProcessDialog
import shiroikuma.sosa.work.PagesService
import shiroikuma.sosa.work.Processor
import android.content.Intent
import androidx.compose.runtime.LaunchedEffect
import shiroikuma.sosa.ui.ShotScreen

/**
 * The app's one window. It paints the window's ground and the strips under the status and
 * navigation bars from their roles, and hosts the screens between them: the books, one book's
 * shots, one shot, the camera, and the UI page.
 */
class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(SkLanguage.wrap(newBase))

    override fun onResume() { super.onResume(); inFront = true }

    /** A tap on the notice of the page making leads to its book and its dialog. */
    private fun taken(intent: Intent?) { intent?.getStringExtra(PagesService.EXTRA_BOOK)?.takeIf { it.isNotEmpty() }?.let { Processor.open(it); intent.removeExtra(PagesService.EXTRA_BOOK) } }

    /** A PDF shared to the app, or opened with it, is offered as a new book. */
    private fun shared(intent: Intent?) {
        intent ?: return
        val uri = when (intent.action) {
            Intent.ACTION_SEND -> androidx.core.content.IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, android.net.Uri::class.java)
            Intent.ACTION_VIEW -> intent.data
            else -> null
        } ?: return
        if (!shiroikuma.sosa.work.Importer.take(this, uri)) shiroikuma.sosa.sk.SkToast.show(getString(R.string.import_busy))
        // taken once: the same file is not offered again when the screen is made anew
        intent.action = Intent.ACTION_MAIN; intent.data = null; intent.removeExtra(Intent.EXTRA_STREAM)
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); taken(intent); shared(intent) }

    override fun onPause() { inFront = false; super.onPause() }

    companion object {
        /** Whether the app's own window is the one in front, where its own toast shows. */
        @Volatile
        var inFront = false
            private set

        /** Whether a screen of the app was made in this process already. */
        private var running = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SkUi.init(this)
        CaptureStore.init(this)
        ProjectStore.init(this)
        // A start by hand: from the launcher, or from the recent apps after the process has ended. Read before a shared PDF is
        // taken, which leaves the intent as one of an ordinary start.
        val byHand = shiroikuma.sosa.sk.startedByHand(anew = savedInstanceState != null, firstInProcess = !running, action = intent?.action)
        running = true
        if (savedInstanceState == null) { taken(intent); shared(intent) }
        // The theme can only say black before any code runs; from here on the role decides.
        window.setBackgroundDrawable(ColorDrawable(SkUi.argb(SkRole.GROUND)))
        setContent {
            SkTheme {
                val ground = SkUi.color(SkRole.GROUND)
                val status = SkUi.color(SkRole.BAR_STATUS)
                val navigation = SkUi.color(SkRole.BAR_NAVIGATION)
                // Where the app is: "books", "book", "shot", "page", "capture" or "ui", with the book and the shot it is at.
                var screen by rememberSaveable { mutableStateOf("books") }
                var book by rememberSaveable { mutableStateOf("") }
                // where the UI page was opened from, and leads back to: the list of books, or a book (its menu button, held)
                var uiFrom by rememberSaveable { mutableStateOf("books") }
                var shot by rememberSaveable { mutableStateOf(0) }
                var page by rememberSaveable { mutableStateOf(0) }
                // The page shown is held by what it is, not by its place alone: a retake of one page puts a shot into the book, and
                // the places of the pages behind it move — first down, while the new shot has no page yet, then up again. Held by
                // its place, the pane showed another page after a retake, now and then (白い熊, 2026-12-23).
                var pageKey by rememberSaveable { mutableStateOf("") }
                var stepOn by remember { mutableStateOf(false) }
                run {
                    val b = ProjectStore.get(book)
                    val list = remember(b?.id, b?.pages, b?.shots, b?.rightFirst, b?.fixes) { b?.let { shiroikuma.sosa.work.Processor.pages(it) }.orEmpty() }
                    var seen by remember { mutableStateOf<List<shiroikuma.sosa.work.BookPage>?>(null) }
                    // a retake has just ended: for a moment more, the page it left behind gives way to the next one that passes
                    LaunchedEffect(stepOn) { if (stepOn) { kotlinx.coroutines.delay(4000); stepOn = false } }
                    LaunchedEffect(list, page, stepOn) {
                        if (b == null || list.isEmpty()) { seen = list; return@LaunchedEffect }
                        if (stepOn) {
                            val passing = shiroikuma.sosa.ui.Review.passing(b, list)
                            if (passing.isNotEmpty() && page !in passing) { seen = list; pageKey = ""; stepOn = false; page = passing.firstOrNull { it >= page } ?: passing.last(); return@LaunchedEffect }
                        }
                        if (seen != null && seen !== list && pageKey.isNotEmpty() && list.getOrNull(page)?.key != pageKey) {
                            seen = list
                            val at = list.indexOfFirst { it.key == pageKey }
                            if (at >= 0) { page = at; return@LaunchedEffect }
                            // the page is gone — taken again as a shot of its own: the next page that passes the review
                            val passing = shiroikuma.sosa.ui.Review.passing(b, list)
                            if (passing.isNotEmpty() && page !in passing) { page = passing.firstOrNull { it >= page } ?: passing.last(); return@LaunchedEffect }
                        }
                        seen = list; list.getOrNull(page)?.let { pageKey = it.key }
                    }
                }
                // Which grid the book's screen shows: "shots", "pages", or empty for the pages wherever there are any.
                var grid by rememberSaveable { mutableStateOf("") }
                // The file of the shot that is being taken again, on the screen "retake".
                var retake by rememberSaveable { mutableStateOf("") }
                // The side of that shot that is taken again alone — "L" or "R" —, empty for the whole shot; and the screen it was asked from.
                var retakeSide by rememberSaveable { mutableStateOf("") }
                var retakeFrom by rememberSaveable { mutableStateOf("shot") }
                // The notice of the page making was tapped: to its book, unless the camera is open.
                Processor.openBook?.let { wanted ->
                    LaunchedEffect(wanted) {
                        if (ProjectStore.get(wanted) != null && screen != "capture" && screen != "retake") { book = wanted; screen = "book" }
                        Processor.openBook = null
                    }
                }
                // A picture that has the whole screen hides the system's bars too; any other screen brings them back.
                val full = shiroikuma.sosa.ui.Full.on
                LaunchedEffect(screen) { if (screen != "book" && screen != "page" && screen != "shot") shiroikuma.sosa.ui.Full.on = false }
                LaunchedEffect(full) {
                    val bars = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                    if (full) { bars.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE; bars.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
                    else bars.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                }
                // The system draws its bars' marks light or dark; which one is read off the role behind them.
                SideEffect {
                    window.setBackgroundDrawable(ColorDrawable(SkUi.argb(SkRole.GROUND)))
                    enableEdgeToEdge(statusBarStyle = barStyle(status.luminance() > 0.5f), navigationBarStyle = barStyle(navigation.luminance() > 0.5f))
                }
                Box(Modifier.fillMaxSize().background(ground)) {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(status))
                        Box(Modifier.fillMaxWidth().weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
                            when (screen) {
                                "ui" -> SkUiScreen(onBack = { screen = uiFrom }, onOpenAppSettings = null)
                                "book" -> BookScreen(book, grid, page, onGrid = { grid = it }, onBack = { screen = "books" }, onCapture = { screen = "capture" }, onShot = { shot = it; screen = "shot" },
                                    onOpenUi = { uiFrom = "book"; screen = "ui" },
                                    onPage = { page = it; screen = "page" }, onPageAt = { page = it },
                                    onRetake = { file, side -> retake = file; retakeSide = side; retakeFrom = "book"; screen = "retake" })
                                "page" -> PageScreen(book, page, onBack = { screen = "book" }, onIndex = { page = it }, onShot = { shot = it; screen = "shot" },
                                    onRetake = { file, side -> retake = file; retakeSide = side; retakeFrom = "page"; screen = "retake" })
                                "shot" -> ShotScreen(book, shot, onBack = { screen = "book" }, onIndex = { shot = it }, onRetake = { retake = it; retakeSide = ""; retakeFrom = "shot"; screen = "retake" })
                                "retake" -> CaptureScreen(book, retake, retakeSide, onBack = {
                                    // back among the pages: where the review is narrowed and the page taken again has left it, the next
                                    // one that passes is shown — also when the book only learns of the new shot a moment later
                                    if (retakeFrom != "shot") stepOn = true
                                    screen = retakeFrom
                                })
                                "capture" -> CaptureScreen(book, onBack = { screen = "book" })
                                else -> BooksScreen(onOpen = { book = it; grid = ""; page = 0; screen = "book" }, onOpenUi = { uiFrom = "books"; screen = "ui" })
                            }
                        }
                        Box(Modifier.fillMaxWidth().windowInsetsBottomHeight(WindowInsets.navigationBars).background(navigation))
                    }
                    ProcessDialog()
                    shiroikuma.sosa.ui.ExportDialog()
                    shiroikuma.sosa.ui.ImportDialog()
                    shiroikuma.sosa.sk.SkShareHost()
                    shiroikuma.sosa.sk.SkAccessAtStart(byHand)
                    SkToastHost(Modifier.windowInsetsPadding(WindowInsets.safeDrawing))
                }
            }
        }
    }

    /** A bar the window draws behind itself: nothing of the system's own over it, only its marks. */
    private fun barStyle(lightGround: Boolean): SystemBarStyle =
        if (lightGround) SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        else SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
}
