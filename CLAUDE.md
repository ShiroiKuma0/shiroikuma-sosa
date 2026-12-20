# 白い熊 走査 — shiroikuma-sosa

## What this is

An own Android app, not a fork: a fast book scanner. 白い熊 photographs bought books page by page
— click, click, click, two facing pages per shot — and reads them as PDF in 白い熊 書籍閲覧. The
shots are processed in a batch afterwards (split, crop, filter), reviewed in a grid, and exported.

- Label `白い熊 走査`, UI page `白い熊 走査 UI`, app ID and namespace `shiroikuma.sosa`.
- Kotlin, Jetpack Compose, one `:app` module, `minSdk 26`. Camera through CameraX with the
  Camera2 interop. No Fossify commons.
- Licence GPL-3.0-or-later; third-party parts in `licenses/`.
- English and Japanese, both complete in every build: every string added or reworded gets its
  Japanese in the same change, and the key sets of `values` and `values-ja` are compared before a
  build is called done. Czech only if 白い熊 asks.

The plan, with every decision 白い熊 took, is `~/.claude/plans/sosa-plan.md`. Read it before
starting a stage. Each stage ends with a signed build on the phone and 白い熊's verdict before the
next one starts; `CHANGELOG-shiroikuma.md` says which stages are in.

## Repository

- Own project: branch `main` only, no upstream, no mirror branch. `origin` is `ShiroiKuma0/shiroikuma-sosa` on GitHub,
  made at the first “/p” (2026-12-20, release `0.0.0+033`).
- Sync, commit and release are the global skills “up”, “c”, “p”, with the sheet
  `~/.claude/skills/up/repos/shiroikuma-sosa.md`. “up” has nothing to do here. No local skills.
- Never commit or push unless 白い熊 says so.

## Version and build

- Own numbering, and **the own-versioning skill applies: the version step is proposed and confirmed
  before every build.** Until the first “/p” the version stayed 0.0.0 and every build only raised
  the counter (白い熊, 2026-12-20: “we stay at 0.0.0 until I decide on a first /p - you don't have
  to ask me about versions till then, we'll just keep bumping the +000”); the first “/p” came on
  2026-12-20 and released `0.0.0+033`, so that time is over. `0.1.0+000` (code 1) and `0.1.0+001`
  (code 5) were built against this and stay in `~/tmp`. `gradle.properties` holds `APP_VERSION` (it moves only on 白い熊's
  word; it starts at `0.0.0` — 白い熊, 2026-12-20: “It must start at 0.0.0+000”. The first build was
  mis-numbered `0.1.0+000`, version code 1, and stays in `~/tmp`; `0.0.0+000` is code 2), `BUILD_NUMBER` (the `+NNN` of the next build, back to
  0 whenever `APP_VERSION` rises) and `FORK_VERSION_CODE` (one higher per build, never reset).
- Build, sign, copy to `~/tmp` and raise the counters:
  `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew buildFork < /dev/null`
- `assembleRelease` alone compiles and signs without copying or counting — use it for checks.
- Unit tests: `./gradlew testDebugUnitTest`.
- Signing reads the gitignored `keystore.properties`, which names the keystore
  (`~/.android-keystores/sosa.jks`, alias `sosa`) and a password file outside the tree. No
  password is ever written here, in a commit or in a chat.
- The compile SDK is 37.2; CameraX is 1.7.0; OpenCV is 4.12.0 (the official `org.opencv:opencv`).
- The page pipeline on the PC, over the test shots of `.scratch/stage2/in` (from `.scratch/stage3`):
  `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ~/git/shiroikuma-sosa/gradlew -q run --args="<shots> <out> <model.onnx> <book>…" < /dev/null`;
  `compare.py <book>` sets its records against the prototype's. With `STEPS=1` (and `THREADS=1`) it
  prints where the second pass spends its time, step by step, with OpenCV on one thread as on the
  phone; `STEPS=2` per shot. `GIVEN=1` takes the pictures of `<shots>/<book>` as pages that came out of a PDF (`GIVENFIX` sets a kind or a cut by hand); `PEEK=1 <file.pdf>…` prints what `PdfPeek` finds (`PEEK=2` also reads every fax picture back and writes it beside the file); `ROUND=<file.pdf>` takes a PDF of one picture a page in as the app does and writes it out again in every quality. `EXPORT=1` writes the pages already lying in `<out>` as `<out>/<book>-<quality>.pdf`, one for each
  quality, and makes nothing else. `FOLD=1` writes every shot's flat spread with the fold of the first pass
  (red) and of the second (green) and makes nothing else.

## Where things live

`app/src/main/java/shiroikuma/sosa/`:

| package | holds |
| --- | --- |
| `sk` | the theme: colour roles, measures, fonts, pills, switches, dialogs, menus, rows, the UI page with its search, Export / Import, app language — carried over from 白い熊 Matrix (the newest descendant of 白い熊 時間's) |
| `capture` | the camera (`CameraSession`: focus modes, exposure lock, lamp, the shot), the queue behind the shutter (`ShotWriter`), what the capture screen was left with (`CaptureStore`), the capture screen |
| `project` | a scan project (one book) and its shots, `project.json`, the store — the model is pure Kotlin, unit-tested |
| `process` | the sharpness of a shot (`Sharpness.edge`), and the page pipeline: `Spread` (book outline, flat spread, fold, colour), `Flatten` (a page by its four edges), `Level` (text lines), `Cut` (print, page numbers, running heads, thumbs, the cut), `Pipeline` (the three passes), `Records` (what is kept per page). Kotlin on OpenCV only — **nothing of Android in this package**: the PC harness in `.scratch/stage3` compiles it as it is |
| `work` | `Importer`: a PDF taken in as a new book, behind the screen (`ui/ImportDialog`); `Exporter`: the export behind the screen — the pages that go in, the directory picked, the writing, its end (`ui/ExportDialog`); `Processor`: the run of the pipeline over a book, behind the screen, its progress and its end, and the list of a book's pages; `PagesService`: the foreground service whose notification keeps the run alive outside the app and leads back to the dialog (`ui/ProcessDialog`) |
| `org.fairscan.imageprocessing` (beside `shiroikuma`) | FairScan's sources, unchanged — never edit them; credit in `licenses/NOTICE.txt` |
| `ui` | the list of books, one book's grid of shots or of pages — the grid of pages is the review —, one shot, one page with what is set for it by hand (`PagePane`; `CutEditor`, the frame of the cut with its magnifier) |
| `diag` | the diagnostics: the timing trace of the capture |
| `export` | the book as a PDF: `G4` (a black-and-white picture as fax, CCITT Group 4), `Pdf` (the writer, straight through to a stream) — both pure Kotlin, unit-tested —, `Export` (a book's pages into the file, the qualities, the estimate of the size, the look of a dense page), and `PdfPeek` (a light look into a PDF that is taken in: its pictures, its pages' sizes, title and author — pure Kotlin, unit-tested). Kotlin on OpenCV only — **nothing of Android here either**: the harness writes the test books with it (`EXPORT=1`) |

The segmentation model is `app/src/main/assets/fairscan-segmentation-model.onnx`.

In the user-visible text a scan project is a “book” (本).

## Rules of this app

- **Originals are never altered.** A shot is written to `originals/` exactly as the camera gave
  it, and stays until 白い熊 deletes it — the shot, from the grid's menu, or the whole book — or
  takes it again (“Retake” on a shot's own screen puts the new picture in its place)
  (白い熊, 2026-12-20: “long-tap menu, and multi-select, and delete from menu”). Everything later
  works on copies and parameters.
- **The shutter never starts a focus search** — with one exception 白い熊 ordered on 2026-12-20:
  in the held mode the first shot of a session finds the focus (“it should focus on
  first tapping the scan button”), and so does a shot while no focus is held. Nothing else may
  slow it: a press hands the shot
  to `ShotWriter` and is free again. What costs time (writing, measuring, later processing) runs
  behind it on a thread of low priority. Any change to the capture path is measured with the
  timing trace before it is kept.
- **Only the main rear camera**, and the arrow on the capture screen — never the phone's own
  sense of “up”, which a phone held flat over a book does not have — says where the top of a
  page is. Its direction is stored with every shot (`Shot.arrow`; `Shot.uprightTurn`).
- **No colour outside the role table.** Every colour is a role in `sk`, set on the UI page. The
  only colour in XML is the window background in `themes.xml`, which the platform draws before
  any code runs; the launcher icon's layers are images.
- **Storage**: `getExternalFilesDir/projects/<id>/` with `originals/`, `thumbs/`, `pages/` (the
  results), `work/` (what the passes hand to each other; can be made again) and `project.json`
  (its `pages` holds every value a page was made with); diagnostics in `getExternalFilesDir/diag/`. No file written on the phone ends
  in `.log`.
- State that must survive closing the app — focus mode, distance by hand, lamp — lives in the
  preferences file `shiroikuma_sosa`; the theme's in `shiroikuma_ui`. Both travel in Export /
  Import. The books themselves do not.
- **The pages are made right behind the shots** (白い熊, 2026-12-20): `ShotWriter` tells `Processor`
  of every stored shot. While the camera is open the work must not slow it: one thread of low
  priority, nothing started while a shot is being
  written — also inside a shot's work, through `Breath.take()`, which the pipeline calls at every
  step and inside its long loops (keep doing so in new code) —, the book's cut left for when the
  camera closes. With the camera closed five shots are in work at a time, at an
  ordinary priority, in the first pass too (`Processor.THREADS`; the network takes one picture at a time, `Segmenter.masks`). With the capture's trace on, every shot's work writes its steps to the trace
  (`Steps`), and a run of 24 shots or more is a measurement in four phases (`Processor.run`). The progress dialog opens only for a
  run started by hand that has something to make.
- **OpenCV's thread count is set once, to 1, when it is loaded — and never again** (`Processor.opencv`).
  Setting it tears OpenCV's pool down under every thread that is inside it: +020 set it before
  every shot and fell with a SIGSEGV in `resize` with six shots in work (2026-12-20). Speed comes
  from several shots at a time, not from the pool.
- **A blurred shot is told at once**: `ShotWriter` vibrates twice and arms a retake
  (`ShotWriter.blurred`); the next press on the capture screen replaces that shot, “Keep it”
  disarms. Only the newest shot is ever armed.
- **The left page comes first**; `rightFirst` is only for a book read from right to left, and is
  off unless 白い熊 switches it on.
- **The segmentation network needs room around the book**: it is shown the picture reduced and
  widened by a quarter on every side (`Segmenter.masks`), and a mask that still lost parts is
  closed to its convex outline (`Spread.closed`). Without that it lost a page, or the whole book,
  in 11 of 52 shots of a book that filled the picture (白い熊's run of 2026-12-20, kept as
  `.scratch/stage2/in/test5`). A change to how the book is found raises `Pipeline.FOUND_BY`, so
  that older records are made anew.
- **An outline far from a rectangle is not believed at once** (`Spread.skew` above 12°; good ones
  stay within 10°): the mask has then lost a corner of the book, which no closing brings back
  (shot 4 of `test5`, beside a finger). `Spread.grown` adds the paper the network left out — what
  has the paper's colour and hangs together with the mask — and its outline is taken where it is
  nearer to a rectangle. Every other shot keeps the outline it had.
- **A black camera picture is watched for** (`CameraSession.watch`): the trace gets a line when
  the preview's light, lens or pace changes much, and the camera is bound again when no frame
  comes for two seconds. The cause of the black-out 白い熊 saw on 2026-12-20 is not known yet.
- **What is set by hand lives apart from what the pipeline found** (stage 4): `Project.fixes` holds a
  `Fix` per page — its cut, “whole page”, its kind (text or colour), “left out”, regions erased to
  paper, quarter turns (the last two are applied by pass 3 and remembered in `PageRecord.hand`) — and only the
  screens write it; the records in `Project.pages` are written only by `Processor`, whole, after
  every shot, so a screen must never change them. After a change of a `Fix` the screen calls
  `Processor.fixed`: a new cut is a cut-only run (pass 3), a new kind makes the page again. A `Fix`
  carries its shot's time and falls with a retake. “Left out” only keeps a page out of the export.
- **The look of a page set by hand** (`process/Look.kt`, applied by pass 3 to the page's whole
  picture, so nothing is made again for it): a fine turn (`Fix.tilt`, tenths of a degree, set on
  the scale under “Cut”; the cut counts in the picture so turned), the weight of a text page's print
  (`Fix.dark`), the tones of a colour page (`Fix.bright`, `contrast`, `sat`, `paper`), and the third
  kind `Fix.GREY` — made as a colour page, kept in grey (`PageRecord.grey`). All of it is part of
  `Fix.hand`. The “Tones” tool shows the same functions on the picture through `Processor.preview`.
  No strip of named filters (白い熊, 2026-12-20: fine tuning per page, yes).
- **The book's outline in a shot can be set by hand** (`Project.outlines`, an `Outline`: four corners
  in the upright shot and the fold as a share of the width, below 0 for one page; the shot's own
  screen, `OutlineEditor`). The first pass then takes it instead of looking (`Spread.byHand`), and
  the record remembers it (`ShotRecord.hand`): a record whose outline no longer is the one set is
  made anew (`Processor.current`). Setting it drops the cuts and erased regions of the shot's pages.
- **The order of the shots is the book's own**: the list in `project.json`, never the file names,
  which only tell shots apart (`Project.with`, `Project.moved`). New shots go to the end, or behind
  the shot named in `ProjectStore.insertAfter` (“Add shots after this one”); a retake keeps its place.
- **A page's whole picture is kept in `work/`** — `<shot>_<side>.bw.png` for a text page,
  `<shot>_<side>.colour.jpg` for a colour page: the cut by hand is set on it, and applied from it
  without making the page again.
- **The review is narrowed by the theme's filter head** (`sk/SkFilters.kt`, carried over from
  白い熊 自由作業盤; 白い熊's go-ahead of 2026-12-20 over the picture, without a search field): the
  share bar of the kinds of page, the row of what is on or pinned, the fold-under. What is chosen
  lives in `ui.Review`, for one book at a time; the grid shows the pages that pass
  (`Review.passing`), and a page's own view steps among them. Order, pins and the fold-under are
  kept in the theme's preferences (`SkUi.filterLayout`) and travel in the export.
- **What can be done to a picture lies under it on the whole screen** (`ui.PullUp`, as in 白い熊
  百万瞬間): pulled up, the picture lays the pills bare. A tool — cut, erase, outline — takes the
  whole screen with only its own buttons, below the picture or beside it where the space is wider
  than high (`ToolSpace`); its hint is a toast.
- **A shot is moved by holding and carrying it** in the grid of shots; held and let go, it shows
  its menu. The grid does not scroll under a carried shot — for a longer way there is “Move”.
- **The page beside the grid** where the screen's layout is given 600 dp or more (`roomy`, read
  in a `BoxWithConstraints`; the phone is 413 dp folded, 840 dp half open, at its density of
  390). Never ask `Configuration.screenWidthDp` for it: folded, this phone goes on reporting the
  width it had unfolded (+014 to +016 showed the two panes on the folded screen).
- **A picture can have the whole screen** (`ui.Full`): a tap on a page or a shot, or the round
  button in its corner; the system's bars are hidden with it, and the way back leaves it first.
- **One size only for the regular text pages of a book** (白い熊, 2026-12-20: rather no unified
  size than side effects): colour pages, covers, flaps, double pages taken as one and pages with a
  larger block keep their own size and never count for the book's (`Cut.book`).
- **The levelling finds its shifts on a small grey copy** (`Level.follow`) and hands them to
  `PageLay.lay`, which lays the page; the slope of the lines in an area is looked for among every
  third of its 61 slopes first, then beside the best (`Level.slopes`; +025) — over the test books
  the same answer as the full search in 99 of 100 areas, at 25 tries instead of 61. Two rewrites
  of the loop itself (whole numbers; no rounding call) gained nothing on the phone.
  A round that asks for as much as the one before ends the levelling — a picture has no lines to follow.
- **A thumb on a colour page** is taken only where its skin goes on beyond the page's edge; it may
  reach deep into the page only where the paper around it is plain (`Cut.thumbs`, `PLAIN_SHARE`).
- **A page's picture is laid once, straight from the shot** (`PageLay`, +023): the flattening only
  works out the map on a coarse grid, the levelling reads its lines from a grey copy
  (`PageLay.grey`) and says how the points move, and `PageLay.lay` then takes the picture from the
  upright shot through `Flat.back`. Never lay it in steps again — each step costs time and softens
  the print. The flat spread itself stays laid finely (cubic), although only the analysis reads
  it: laid the cheaper way, the fold of shot 47 of `test5` moved by 22 points and a column of text
  was cut away.
- **Shade is not a hand** (+026): paper in the shade — along the fold of a book that bends steeply
  into it — only deepens its own tint, skin leaves that tint towards red. So on a text page the
  hand search (`Cut.hands`) counts as red only what the yellow of a point does not explain
  (`SHADE_TINT`), and what the first pass took for a finger counts only near skin. Before, 20 right
  pages of `test5` lost the starts of their lines with the shade (白い熊 saw it on shot 37). What
  the plain red would have taken is kept as the shade (`Hands.shade`): there `Cut.clean` takes away
  what the filter makes of a deep shadow — its blot, the specks beside it and beside a hand, dust —
  and the print search reads the shade as cleaned. Never widen the shade beyond what the plain red
  took. A change here is checked on every text page of the test books: each thumb still taken, no
  large dark part new, and page `0026_R` of `test5` (the page beside it stands up and casts a
  shadow) clean and still a short page.
- **The finger mask of a spread is made by the first pass** and kept as `work/<shot>.fingers.png`;
  the second pass reads it, and works it out itself only for a book made before +023.
- **Thumbs on a colour page are looked for at half the size and filled at a quarter of it**
  (`Cut.thumbs`, `Cut.colour`): what is made up under a thumb is smooth anyway.
- **The records of a text book move with the slightest change of its pictures**: specks and
  pencil marks decide over a page number or a head here and there. When records are compared
  after a change, look at the pages that moved — and at their shots — before calling it a fault.
- **The pages of a blurred shot do not count for the book's size** (`Cut.TextPage.blurred`, told to
  `Pipeline.third` by `Processor` with the review's own limits): the filter breaks blurred print
  into pieces, and its block says nothing. Shot 11 of `test1`, shaken, had set the width of the
  whole book. (It looked like a blank page with show-through in the black-and-white picture; it
  was not. What shows through cannot be told from thin real print by how dark or how dense the
  ink is — tried on 2026-12-20, a contents page in small type measures the same.) The harness
  tells the blurred shots as the capture does; `BLUR=0` leaves that out.
- **A change to the pipeline is checked on the PC first**: run the three test books through
  `.scratch/stage3` and look at the pages before it goes into a build. The page-kind and the
  frame are decisions of the whole book, which is why the work runs in three passes.
- **The export is a PDF of pictures, written by the app's own writer** (stage 5; plan 4.5.1): a page of print goes in as
  it was made, black and white, as CCITT Group 4 — nothing of it is lost; a colour or grey page as a JPEG. A page left out
  (`Fix.out`) stays out; the order is `Processor.pages`; a book read from the right says so in the file. Title is the book's
  name, the author and the quality (`Project.author`, `Project.quality`, a place in `Export.LEVELS`) are the book's own. The
  directory is chosen in the system's picker at every export, the last one offered again (`export_tree` in the app's
  preferences); the file is the title with `.pdf`. A file that is not whole is deleted. The fax tables in `G4` were checked
  against poppler and MuPDF — every text page of the test books came back point for point —, and the unit test holds the
  checksum of one coded picture: after any change to `G4`, export a test book with `EXPORT=1`, take the pictures out again
  with `pdfimages -png` and compare them with the pages before the checksum is set anew.
- **A PDF is taken in as a new book of pages that are kept as they are** (+029; 白い熊, 2026-12-20: a book scanned in part
  need not be scanned again — import it, add shots, export it again). The file comes from “Import a PDF” on the list of
  books, or is shared to the app, or opened with it (`MainActivity.shared`). Every page becomes a shot with `Shot.given`: its
  picture in `originals/` is the page, and its record (`ShotRecord.given`) has the one page `S`. The pipeline looks for
  nothing in it (`Pipeline.given`, `givenPage`): the picture says itself what it is (`Given.kind`, kept as the page's
  `share`: print in two tones, grey, colour); print is its own two tones, a picture stays as it came — a JPEG byte for
  byte, in `work/` and in `pages/`. Such a page has no say in what the book is (`Pipeline.decide`), no part in the book's
  cut (`Cut.book`), and is shown whole unless a correction by hand says otherwise; cut, erase, turns, tones, kind and
  “left out” work on it as on any page. “As a text page” on a given picture runs the filter over it. A shot's own things —
  outline by hand, sharpness — do not apply; “Retake” puts a camera shot in its place.
- **How a PDF's page becomes a picture** (`work/Importer`): the system's `PdfRenderer` draws it, from a copy of the file in
  the app's cache. `PdfPeek` only says how large the picture on each page is (and where a JPEG's bytes lie) — a hint from
  the file's plain parts, used only where the file has exactly one picture and one size a page, and checked for every page:
  the picture's shape must be the page's. A page that is one picture is stored as that picture itself — a JPEG byte for
  byte, a fax picture (CCITT Group 4, read by `G4.decode`) bit for bit —, once the page, drawn, has shown to be this
  picture (`Importer.apart`); one page that plainly shows another picture ends that trust for the rest of the file. Any
  other page is drawn at its picture's size — at 300 points an inch where the hint does not hold — and stored as a PNG
  (print) or a JPEG of quality 95. Never trust `PdfPeek` further than that: the order of a file's parts need not be the
  order of its pages.
- **What `PdfRenderer` draws is never taken for exact**: on the phone it smooths a black-and-white page and sets it a
  fraction of a point aside — 84 of 97 pages of print of a book exported by +029 and taken in again had changed, and went
  on changing with every round (白い熊's Test5 → Test6 → Test7, 2026-12-20). That is why a page's own picture is taken
  out of the file wherever there is one, and the drawing only serves to check it and for pages that are not one picture.
- **The renderer lays a page onto its size in whole points before it applies the scale it is given** (pdfium: 363.84 by
  584.88 points become 363 by 584). The scale that fills a picture is therefore counted from `PdfRenderer.Page.width` and
  `height`, never from the page's true size (`Importer.one`, `drawn`). +030 counted from the true size: every drawing came
  out smaller by that part of a point, and 35 of 97 pages of print failed the check against their own picture and were
  stored as drawn (白い熊's second round, 6.56 → 6.45 → 6.39 → 6.35 MB). The end of an import says how many pages were
  taken as they are and how many were drawn (`Importer.Outcome.drawn`) — for a PDF of this app's making, none is drawn.
- **A quality of the export is a bound in points an inch, never a share** (`Export.Level`, `Export.keep`): a page at the
  bound or under it goes into the file as it is — print bit for bit, a JPEG byte for byte. A page made from a shot counts
  as 300 points an inch; a page out of a PDF as fine as it came (`Shot.density`), with which it also keeps its size on
  paper. So a book exported, taken in and exported again at the same quality is the same book: in +029 every round took
  the pictures down to three quarters again. After a change to the export or the import, run a PDF three times round with
  `ROUND=` and compare the pictures with `pdfimages -all` and `cmp`.
- **The import ends with the book whole**: the pages are made (`Processor.start`, quiet) before “Finished” is shown, and
  the book is opened without the pages' dialog (白い熊, 2026-12-20: “it still runs some page modification after import”).
- **A book's face on the list of books is its first page as it stands**, with what was set for it by hand; the first
  shot's small copy only while no page is made.
- **The list of books keeps the order it was given by hand** (`ProjectStore.place`; the ids in `projects/order.txt`): a
  book is carried by holding it, up and down only; held and let go, it shows its menu (open, rename, export, to the top,
  to the end, delete). A book made later comes in on top. As in the grid of shots, the list does not scroll under a
  carried book — for a longer way there are “Move to the top” and “Move to the end”. “Select” in the menu picks a book
  out; while any is picked a tap picks, and the menu deletes all of them together.
- **A selection takes one line, never a row of pills** (`ui.SelectionBar`: the count, a round ✕ that ends it, and
  “Actions”): what can be done with the picked pages, shots or books is one menu, shown behind “Actions” and under any
  held item. +032 had a pill for each of a dozen actions above the grid of pages, which took the grid's whole room on
  the half-open screen (白い熊, 2026-12-20: “the top is huge and no way to see the pages below”). A new action for a
  selection goes into that menu (`pickedMenu`, `selectedMenu`).
- **A page is deleted with the shot it was made from** (the grid of pages: “Delete” in a page's menu, “Delete the
  selected” in the menu while pages are picked; 白い熊, 2026-12-20). A page out of a PDF is its own shot. A
  page of a spread whose facing page stays cannot go without the shot — it is left out of the book instead (`Fix.out`),
  and the dialog says how many pages that are.
- **No network.** The app holds no `INTERNET` permission; a model or library a later stage
  needs is bundled.
- The capture screen is made for the folded panel held upright and locks the screen upright
  while it is open; the review of the later stages is laid out for the half-open screen.
- The launcher icon is generated by `.scratch/icon/icon.py` (`install <variant>`).
