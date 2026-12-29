# 白い熊 走査 — shiroikuma-sosa

## What this is

An own Android app, not a fork: a fast book scanner. 白い熊 photographs bought books page by page
— click, click, click, two facing pages per shot — and reads them as PDF in 白い熊 書籍閲覧. The
shots are processed in a batch afterwards (split, crop, filter), reviewed in a grid, and exported.

- Label `白い熊 走査`, UI page `白い熊 走査 UI`, app ID and namespace `shiroikuma.sosa`.
- Kotlin, Jetpack Compose, one `:app` module, `minSdk 26`. Camera through CameraX with the
  Camera2 interop. No Fossify commons.
- Licence GPL-3.0-or-later; third-party parts in `licenses/`.
- English, Japanese and Czech (Czech on 白い熊's word, 2026-12-21), all complete in every build: every
  string added or reworded gets its Japanese and its Czech in the same change, and the key sets of
  `values`, `values-ja` and `values-cs` are compared before a build is called done. Czech style:
  vykání in messages, the infinitive on buttons, „…“, „adresář“.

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
  (code 5) were built against this; neither file is in `~/tmp` any more (the directory was emptied on 2026-12-20, not by this chat). `gradle.properties` holds `APP_VERSION` (it moves only on 白い熊's
  word; it starts at `0.0.0` — 白い熊, 2026-12-20: “It must start at 0.0.0+000”. The first build was
  mis-numbered `0.1.0+000`, version code 1; `0.0.0+000` is code 2), `BUILD_NUMBER` (the `+NNN` of the next build, back to
  0 whenever `APP_VERSION` rises) and `FORK_VERSION_CODE` (one higher per build, never reset).
- Build, sign, copy to `~/tmp` and raise the counters:
  `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew buildFork < /dev/null`
- `assembleRelease` alone compiles and signs without copying or counting — use it for checks.
- Unit tests: `./gradlew testDebugUnitTest`.
- Signing reads the gitignored `keystore.properties` (mode 600), which names the keystore
  (`~/.android-keystores/sosa.jks`, alias `sosa`) and holds its passwords. No password is ever
  written here, in a commit or in a chat.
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
| `work` | `Texts`: the text read of a page, kept beside its whole picture, and the language in force for it; `Importer`: a PDF taken in as a new book, behind the screen (`ui/ImportDialog`); `Exporter`: the export behind the screen — the pages that go in, the directory picked, the writing, its end (`ui/ExportDialog`); `Processor`: the run of the pipeline over a book, behind the screen, its progress and its end, and the list of a book's pages; `PagesService`: the foreground service whose notification keeps the run alive outside the app and leads back to the dialog (`ui/ProcessDialog`) |
| `ocr` | the reading of a page's text (stage 6): `Reader` finds the lines and reads them, tells the script itself, puts them in reading order. Kotlin on OpenCV and ONNX Runtime only — **nothing of Android here either**; the harness runs it with `OCR=1` |
| `org.fairscan.imageprocessing` (beside `shiroikuma`) | FairScan's sources, unchanged — never edit them; credit in `licenses/NOTICE.txt` |
| `ui` | the list of books, one book's grid of shots or of pages — the grid of pages is the review —, one shot, one page with what is set for it by hand (`PagePane`; `CutEditor`, the frame of the cut with its magnifier) |
| `diag` | the diagnostics: the timing trace of the capture |
| `export` | the book as a PDF: `BookName` (the name the file is offered under — pure Kotlin, unit-tested), `G4` (a black-and-white picture as fax, CCITT Group 4), `Pdf` (the writer, straight through to a stream) — both pure Kotlin, unit-tested —, `Export` (a book's pages into the file, the qualities, the estimate of the size, the look of a dense page), and `PdfPeek` (a light look into a PDF that is taken in: its pictures, its pages' sizes, title and author — pure Kotlin, unit-tested). Kotlin on OpenCV only — **nothing of Android here either**: the harness writes the test books with it (`EXPORT=1`) |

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
  Import, and the switches of the diagnostics (`shiroikuma_diag`) with the first.
- **The books travel in Export / Import too, as two parts** (白い熊, 2026-12-21; `sk/SkBackup`): “The books” —
  `project.json`, `originals/`, `thumbs/`, `texts/` and the order of the list, what cannot be made again — and “The
  pages as made” — `pages/` and `work/` —, which only ever goes with the first. A book taken in without its made pages
  has its records emptied (`pages = "[]"`), so that its pages are made anew. **A restore only adds books**: a book whose
  id is there already is left as it is — or, with the panel's switch “Import books that are already here as copies”,
  comes in beside it under an id of its own (the old one with `_`, as a new book's) and a title marked “(from the
  backup)”; nothing on the phone is ever overwritten. A book's id is its directory's name and never its title: renaming
  a book does not make room for the one in the backup. The end names the books added and the books left, by title. The books are laid down
  in `projects/.in/` first and take their places when the file is read whole. Pictures go into the ZIP unpacked
  (deflate level 0). No backup with books while a book is in work. A new directory of a book must be put into
  `SkBackup.KEPT` or `SkBackup.MADE`, or it is not carried.
- **A book's row on the list says how much room its data take** (`ProjectStore.sizes`, `measure`; the role `BOOK_SIZE`),
  and the line above the list what all books take together.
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
- **The blur measure takes the paper's level without its specks** (0.7.1+000; `Sharpness.edge`, `Sharpness.EDGE_BY` 2):
  the step from ink to paper in a square is counted up to its brightest spot of five points a side, never its brightest
  point. On mottled orange paper the first measure gave four sharp pages 0.24 to 0.30 at every take (白い熊's book of
  2026-12-23, kept as `.scratch/stage2/in/orange`). The figure is scaled so that the limit stays 0.32: sharp shots of the test books come to 0.35 and above,
  blurred ones to 0.29 and under. Tried and left: a share of the square's points as the paper's level (blur spreads the
  ink, and the blurred shots rise with the sharp), a higher bar for a square to count, the figure square by square, an
  edge against the step in a short line through it. A shot remembers which measure its figure is of (`Shot.edgeBy`), and
  an older one is taken anew when the book is opened (`ShotWriter.measureMissing`); a change to the measure raises
  `EDGE_BY`. The harness prints every shot's figure with `EDGE=1 <shots> <book>…`.
- **A finger that goes sideways over a picture is taken by the picture** (`Zoomable`, 0.7.1+000): it consumes the moves,
  which ends the hold that the taps wait for. Left to them, a swipe longer than the hold's time was a hold, and the page
  did not turn on the whole screen, where a hold offers “Add a line here”.
- **One page of a spread can be taken again by itself** (0.8.0+000; 白い熊, 2026-12-23; `Shot.only`, `Shot.mate`,
  `Project.retaken`): the new shot is a shot of its own, standing where its page is read — before the old shot where the
  page is the first of the two, behind it otherwise —, and gives the side wanted, or the single page it shows where only
  that was photographed; the old shot keeps its other side. Both originals stay, and the two pages not used are made but
  never listed: `Processor.pages` is the one place that leaves them out, so the grid, the export, the reading and the
  deleting all go by it — never walk a record's pages for the book's pages anywhere else. A shot taken again whole keeps
  the side it gives (`ShotWriter.write`); deleting one of the two makes the other whole again (`Project.without`).
  “Retake” on a page's pane does this for a page of a spread, “Retake both pages” the retake of the whole shot;
  the capture screen is told the side (`CaptureScreen(side)`), and leads back to where it was asked from.
- **A retake stays open while its shot is blurred or burnt out** (0.8.0+001; `CaptureScreen`: `retaken`, `armed`): the
  screen closes by itself only behind a shot that is neither; otherwise the next press replaces that same shot — for one
  page of a spread the new shot, never a further one —, and “Keep it” leaves. 0.8.0+000 and everything before it closed
  after the one shot, whatever it was.
- **Only print is judged for blur** (0.9.0+000; `Sharpness.edge`, `EDGE_BY` 3; `STROKE`, `STROKES`, `PRINT`): a square
  counts where its dark points are strokes — within 3 points of paper — and where fewer than 0.8 of the squares with a step
  are such, the shot is a picture and gets `NO_PRINT`. A spread of a grey drawing measured 0.26 to 0.31 at eight takes
  (白い熊's book of 2026-12-23, kept as `.scratch/stage2/in/grey`). Blurred print keeps 0.93 and more of its squares,
  ordinary pages 0.84 and more, pictures and covers 0.78 and less. Whether there is print enough at all is asked of the
  squares with a step, not of those that passed: shot 40 of `test5`, blurred with little print, lost its verdict otherwise.
- **What stands apart towards the fold is print only if wide and inked enough** (0.9.0+000; `Cut.without`: `APART_GAP`
  0.045, `APART_WIDE` 0.02, `APART_INK` 0.005). Gutter marks had widened seven right pages of a book and with them every page's right margin
  (kept as `.scratch/stage2/in/anticka`, its record in `.scratch/books/anticka`; the harness takes a book's arrows, order
  and sides with `BOOK=<project.json>`). Never on the outer side and never on a single page: there a narrow part is a
  column of lines that run downwards or a title — the Japanese test book lost columns on three pages, `cs` its cover's
  title. A narrower gap sets single downward columns apart at the fold too.
- **Marks beside the print are told from it by their shape** (0.10.2+000; `Cut.lettered`, on both sides and before
  `Cut.without`): the marks of a row that stand close together are one group, and it is print where it is as wide as a short
  word, or where single letters are most of what stands on that side. The edges of the pages underneath — thin upright lines,
  whole or in dashes — are neither; `Cut.text` makes what lies beside the print's box paper. Where more than 12 in 100 of the
  ink would go (`MARKS_MOST`) nothing goes: that is broken print of a blurred shot (shot 8 of `test3`).
- **The spare room of the book's width is shared by both sides** (`across` in `Cut.book`): a page's own edge is found now
  nearer, now farther, so a usual block is never placed by it; only a narrower one is, and it keeps at least the usual room.
- **The book's size is that of its usual pages, never of its widest** (0.11.0+000; 白い熊, 2026-12-24; `Cut.book`): nine pages in
  ten fit it, and it goes no further than `ROOM` over the middle one; a larger block makes its own page larger, in that
  direction alone (`TIGHT`). Never let a few pages set it again: that gave whole books wide margins three times.
  “Use this size for the book” (`Project.baseWide`, `baseHigh`, shares of the page's height; `BASE=<wide>,<high>` with `RECUT`)
  sets it by hand from any text page's cut. No switch for pages without a common size — advised against, 白い熊 agreed.
- **Tinted paper is told by the paper itself, against the book's usual paper** (0.11.0+000; `Spread.paper`, `Spread.tinted`,
  `PageRecord.paper`): `chroma` takes the paper's tone out first and cannot see it. Only a few pages of a book may be such
  (many are a lamp: `test1`), and only a stronger colour counts. An older record is only measured, with the grey tones.
  `TINTED=1` in the harness names the pages taken — over the test books exactly pages 1 to 4 of `anticka` —, `PAPER=1` prints
  every page's paper.
- **What hangs on a page's rim is a blot only where it is solid** (0.11.0+000; `Cut.print`, `BLOT_FULL`), or a narrow upright
  strip: lines of print that reach the fold are half ink, and were dropped with it, so that the cut went through the foot of
  the page. The print is looked for before the cleaning (`Pipeline.page`) — cleaned, a blot has left its specks. A book cut by an
  older way has only the clean picture: there `known`, the print found before, keeps the specks out. A page's edge is no page
  number (`Cut.edge`), but 1 and 11 are: a piece no higher than a digit counts as an edge only alone, with print below it.
- **Print at a page's rim is never cleaned away** (0.11.1+000; 白い熊, 2026-12-24: “This is a big problem.”). Page numbers, the
  first letters of titles, the ends of lines at the fold and whole last lines were lost on some twenty pages of two books, and
  differently from one making of a shot to the next. Four parts, each needed:
  - `Spread.held` (`HOLD` 0.015; `FOUND_BY` 6): a side of the outline that lies inside the mask's closed hull — at the fingertips
    of a hand that holds the page — is moved out to it. With a lower limit every outline moves (0.006 moved all of them).
  - `Flatten.edges`: the search for an edge's step reaches out to the outer envelope of the mask's rim (`Num.envelope`, `BITE`),
    and the edge is laid through the points that no finger lies at (`finger`, skin by its colour against the page's own paper —
    the spread's finger mask goes by how coloured a point is and misses a finger under a warm lamp), the points inside that curve
    dropped round by round (`FINGER_EVEN`); it is taken only where it runs further out. A plain curve of the second order: a
    finer one swung out of the page through the gaps between the fingers. Paper that runs out of the spread ends at its rim.
  - `Cut.rim`: letters in a row (`rows`) on the rim of the page's area or beyond it stay, and the area grows to hold them
    (`PageRecord.page` may reach past the picture). On a side only a row that runs on into the page, at head and foot one
    that stands on paper. `Cut.clean` spares them (`spare`).
  - `Cut.beside` (`Hands.core`): letters of a row that comes out of a hand's reach stay; only what touches the skin itself
    goes. Where `beside` alone spares something, the print is still looked for in the picture before the cleaning — in the
    clean one the specks inside a table's blot count as marks and widen the page (`test5`, shots 13, 14, 16).
  Not solved: letters a finger lies on; a single page taken for a spread (shot 104 of `anticka`, the book turned).
- **The fold's three bands must agree** (0.11.1+000; `Flatten.foldLine`, `FOLD_LEAN` 0.02): where the fold lies in its own shade
  a band steps left as easily as right, and the line laid through such steps ran from one page into the other — a page narrower
  and slanted (shots 65, 72 of `anticka`), or the facing page's edge as lines beside the print (shot 118 of `olymp`). Bands
  further apart than a lean keep the line's lean and take the middle step. Which side the fold steps to is still a toss on
  about 2 in 100 pages; it stays off the print either way.
- **The standing check** (`.scratch/stage3/check/`, its work in `.scratch/check/`: `in/` the shots, `books/` the phone's
  `project.json` of `olymp` and `anticka`, `inst/` the harness as built, a directory for each run). After any change to the
  first or second pass or to the cleaning: `run.sh <install> <tag>` (every test book, 1.5 minutes), `cmp.py <tagA> <tagB>` and
  `diff.py <tagA> <tagB> [sheet.jpg]` (records and finished pages against the run before — look at every page that changed),
  `check.sh <install> <tag>` and `rimcheck.py <tag>` with `sheet.py` (every letter-shaped part the cleaning takes away, each to
  be looked at: 193 in 0.11.1, table and edges but for the two cases not solved; 302 in 0.11.0), `check.sh <install> <tag> 1.5`
  and `noise.py <tag>` (the same pages from shots with slight noise: 31 of 668 differ in 0.11.1, 30 in 0.11.0 — the fold's toss
  and nearly empty pages). The run of the release is kept as `.scratch/check/0.11.1`. Name pages to 白い熊 by the shot's
  number in the app — its place in `project.json` — and the printed page number, never by the file's name.
- **A change to `Cut.book` or `Cut.text` raises `Pipeline.CUT_BY`**: a book cut by an older way is cut anew when it is opened
  (`Processor.uncut`), without making its pages. Check one with `RECUT=<out.json> <project.json> <book's directory with work/>
  <model>` in the harness: the third pass alone, a few seconds a book, on the `ink` and `bw` pictures pulled from the phone
  (`TO=` names the directory of the pages). Compare the pages of every test book, not only their widths. It rewrites the `ink` pictures in `work/`: run it on a copy. Look, too, for ink on
  and beyond the line of every cut — that is how the lost lines at the foot were found.
- **A kind set by hand outlives a retake** (`Project.kind`, in `with` and `retaken`); everything else of a `Fix` falls.
- **The fold keeps off the print** (0.9.0+001; `Spread.clear`, `AWAY_PRINT` 0.014; `FOUND_BY` 5): it is put into the band
  without print it lies in, or the nearest within 6 in 100 of the pages' width, and there away from the print by more
  than a page's rim (`Cut.inner`, which cleans what lies in it) — but only where the band has that room on both sides;
  in a narrow gutter it stays, just off the print (pushed to the middle, shots 25, 29, 30 of `test1` lost the paragraph
  at the head of their right pages). `Flatten.foldLine` does the same with its line, in three bands down the page:
  it looks for the darkest line and went back into the shade. Not where colour beyond the paper's tint lies at the fold
  (`test2`). Before, a left page that bulges over the fold lost the last letters of its lines — cut by the fold (shot 59
  of `anticka`) or whole in the laid page and wiped by the rim's cleaning (shot 75). A right page may now show the
  gutter's shade as a thin line at its inner edge (shot 25 of `test1`): the lesser harm. Check a change here with
  `FOLD=1` on the shots of `anticka` and on `test1`, and look at the finished pages, not only the fold.
- **One page taken again by itself ends at the fold** (0.9.0+000; `Spread.beside`, `ShotRecord.only`): a strip of the
  facing page is told by its print — lines that run out over the paper's edge, an empty band, then the page's own — and
  the page is then laid as that side of a spread, with the fold there (its record has one page, `L` or `R`, and a fold).
  The dark valley and the rim's dip that `Spread.fold` goes by are too faint there. A record made for another side than
  its shot's is made anew (`Processor.current`). `STRIP=1` in the harness prints where a strip is found.
- **Every page made from a shot is as fine as its page is high** (0.11.2+000; `Export.fineness`, `Export.usual`, in
  `Exporter.pages`): 300 points an inch times the height of its page's area over the usual height of the book's spread pages
  that were not taken again by themselves. A page has as many points as the book stood large in its shot, and the cut is a
  share of the page: counted as 300 each, the pages of one book — one shape, cut alike — came out 100 to 147 mm wide in the
  PDF (白い熊's two books, 2026-12-24). Until then only a page taken again by itself was so counted, and since 0.9.0 only
  where its record's side was `S`. A picture is never scaled for this. The harness's `EXPORT=1` does the same (`FLAT=1` for
  300 each); after a change, read the sizes with `pdfinfo -l` and run the rounds with `ROUND=`.
- **A retake never waits for its page** (0.9.0+002; 白い熊, 2026-12-23: “it should be like shooting regularly”): sharp, the
  screen closes at once, and the page is made and read behind it. 0.9.0+000 and +001 held the screen until the page was
  read (10 to 20 s) — do not bring that back. A page whose shot was taken again since its record was made is not one
  that reads badly (`Review.has`), so the list of those says at once which page is next.
- **The page shown is held by what it is** (0.9.0+003; `MainActivity`: `pageKey`, `stepOn`): `page` is a place among
  `Processor.pages`, and the places move — a retake of one page takes a page out of the list until the new shot's is
  made. When the list changes the place follows the page's key; behind a retake from a page or the grid the pane goes on
  to the next page that passes the review. A page that leaves the review otherwise stays shown, with its note.
- **A book owed a remake starts it when it is opened** (0.9.0+003; `Processor.opened`), not behind the first retake.
- **Pages whose last reading was bad are read first** (0.9.0+004; `reading` in `Processor.run`): a page's old text
  stays beside its picture through a remake, and says so. A remake of a book of 131 shots is 3.5 minutes of making and
  about 11 of reading on the phone — the reading is what is waited for.
- **A page shows its picture, a foot, and the rest behind “More”** (0.13.0+000; 白い熊, 2026-12-26: for a lay user;
  `PagePane` in `PageScreen.kt`): the foot holds what is wrong with the page in red (`warn`), the other pages as a row of small
  pictures pushed sideways (`PageStrip`, 0.13.0+001: those that pass the review, the page shown in the middle; beside the
  grid two arrows and the place “Page n / N” instead) and the pills of `FOOT_PILLS` —
  trim, retake, on a page of a spread the retake of both pages (白い熊, 2026-12-29), the text — with “More”. “More” — or a drag upwards — lays the panel bare (`panel`; `PullUp` with `scroll`,
  so that the panel scrolls under the finger): the other pills under the headings of `PANEL`, in a fixed order, and “About
  this page” last. A new pill of the page is added with `pill("<key>") { … }` and its key put into `FOOT_PILLS` or under a
  heading of `PANEL`; a choice of several is one `Segments`. Never a column of all pills under the picture again: in
  0.12.0+001 thirteen pills took the folded screen's whole height, the picture had none and the row of previous and next
  fell off. The order by carrying of 0.10.0 (`ui/Pills.kt`, `pills_page`) is gone on 白い熊's word.
- **Pages that read badly and blurred pages are always in sight** (0.13.0+000; 白い熊, 2026-12-26; `Attention` in
  `Common.kt`): two pills, “Reads badly: N” first and “Blurred: N” second, red, bold and thickly framed while there is
  such a page, dim otherwise, and small enough to stand side by side on the folded screen. Above the grid of pages a tap narrows the review to them (`Review.only`) and a second tap
  takes that back; at the head of a page's own screen a tap goes to the next such page, round to the first.
- **The pill that makes pages shows only while shots are owed their pages** (0.13.0+000; `Processor.owed`), and says how
  many; while a run is on it carries the step and opens the dialog. Never a pill that does nothing when pressed. “Cut the
  pages again” and “Make all pages again” are in the book's ⋮ menu, where every switch has a line that says what it does
  (`SkMenuNote`).
- **The list of books counts pages, not shots** (0.13.0+001; 白い熊, 2026-12-26; `Processor.count`): a book's row and the
  line above the list — the pages made, and two, or one by the book's framing, for a shot not made yet, as the capture
  screen counts.
- **A long press on a book's ⋮ opens the UI page** (0.13.0+000; 白い熊, 2026-12-26), and the way back leads to that book
  (`uiFrom` in `MainActivity`).
- **A page's cell names its cut only where it is not the usual one** (0.13.0+000; `PageCell`): the label's ground covered
  the foot of nearly every page.
- **What a book says of itself in its file** (0.9.0+002; `export/Tags`, `Xmp`; `Project.tags`, `tongue`, `published`,
  `added`, `publisher`; `ui/DetailsDialog`, “Title, author, tags” — a pill of the book and a row of its menus; the author stands under the book's title): title (the book's name), author, tags,
  language, published, date, publisher, as Calibre keeps them. `Pdf` writes them as a block of XMP — Dublin Core, and
  `calibre:timestamp` for the date — and the plain title, author and keywords; `PdfPeek` reads the block where it lies
  plain, and the import sets them (`Importer.start`). An empty language follows the language the text is read in, an
  empty date the day the book was begun (`Exporter.tags`). The block holds nothing but the tags — no moment of writing —
  so that a book taken in and written again stays the same file; a day is written as a moment at midnight and read
  back as the day. After a change, write a file with `TAGS=<out.pdf> <picture.jpg>` in the harness and read it with
  `ebook-meta` and `pdfinfo -meta`.
- **The file says which pages face each other** (0.14.0+000; 白い熊, 2026-12-27; `Pdf.SIDES`, `Export.sides`, `BookPage.face`,
  `Fix.face`, `project/Facing`): one entry of the description, `/SKSides (SLRLR…)`, a letter a page in the order of the
  pages — `L`, `R`, or `S` for a page that stands alone —, its length the number of pages written; none for a book without
  a left or a right page. 白い熊 書籍閲覧 reads it (pdfium's `FPDF_GetMetaText`, which is why it lies in the description
  and not in the XMP block or the catalogue) and shows an `L` with the `R` right behind it as one row — the `R` first in a
  book read from the right. **The form is a contract with that app: change it only together with its chat.** A page's
  side is its spread's (`BookPage.found`: the record's side, or `Shot.only`), or the one set by hand (`Fix.face`, which
  like the kind outlives a retake and is no part of `Fix.hand` — nothing is made anew for it, and the screens do not call
  `Processor.fixed` for it). By hand in five ways — one page (`page_face` in the panel), a page with the page beside it
  (0.14.1+002: “Pair with…” in a page's menu, then a tap on the other; `pairWith`, `pairTo`, `Facing.pair` — only two pages
  in a row, and a page that one of them faced until then stands alone), the picked pages, from a page on,
  the whole book (`BookScreen`: `face`, `facing`, the dialog behind `pairing`) —, all by `Facing`: two by two, one left
  over alone, a page wider than high alone, photographed spreads untouched. The import keeps the letters of a file of
  this app's making as `Fix.face` of its pages (`PdfPeek.Found.sides`), so that the book written again is the same file.
  No `/PageLayout`: the reader cannot read it, and it makes other viewers open the file in two pages unasked. After a
  change, write a file with text and sides (`OCRPDF=` with `OCRSIDES=SLR…`), run it three times round with `ROUND=` in
  every quality, and compare with `cmp`; `SIDES=<out.pdf> <letter>:<picture>…` writes a sample by hand. The two samples
  the reader's chat was given lie in `.scratch/sides/`.
- **The exported file's name is put together by `export/BookName`** (0.14.1+000; 白い熊, 2026-12-27; pure Kotlin, unit-tested
  with 白い熊's own example): `<title>; <subtitle> (<authors>) -- [06][607][<number of the language>] (<year>) <tags>.pdf`. A
  part the book does not have is left out with its brackets, `[06][607]` stays in any case; a colon anywhere in the name
  becomes a semicolon, whatever the rules say (0.14.1+001; 白い熊: the semicolon is the default between title and
  subtitle, 0.14.1+000 had a comma); too long (`MOST`, 240 bytes — the text file beside it has a name as long), the subtitle is shortened
  first, then the title. The rules — the part that is always there, what stands between title and subtitle, the numbers
  of the languages — are set in the section “Name of the exported file” of the UI page (`ui/FileNameSection`), kept in
  the app's preferences (`name_always`, `name_between`, `name_numbers`; `Exporter.rules`). The export's dialog shows the
  name in a field (`Exporter.offered`); what is typed there holds for that export only (`BookName.typed`).
- **A book's subtitle is a field of its own** (`Project.subtitle`; 0.14.1+000): beside the title in the file's name, and
  behind it and a colon in the title the PDF says of itself (`Project.full`). A PDF taken in keeps its whole title as the
  book's name — nothing is split —, so that the book written again is the same file.
- **Pairs are seen at the spine** (0.14.1+000; `Facing.joined`, `ui.Spine`, the role `PAGE_PAIR`): a bar on the edge where
  the other page of a pair lies, in the grid of pages and in `PageStrip`; a left or right page without the other wears it
  in the warning's colour. `Facing.joined` pairs as the reader of the file does — pages left out do not count. “Not in a
  pair: N” (`ui.PairPill`, in the row of `Attention`) only frames those pages; it never narrows the grid (白い熊,
  2026-12-27: the pages around them are what they are judged by).
- **The capture screen counts pages** (made pages, and two — or one, by the book's framing — for a shot not made yet),
  the shots under it.
- **A page's cell in the grid says its place in the book**, and under it, smaller, its shot and side (`PageCell`).
- **A burnt-out shot is told like a blurred one** (0.0.1+001): `ShotWriter` measures the middle of every shot
  (`Sharpness.burnt`: the share of points at the limit in any colour; `Sharpness.BURNT`, 0.30), vibrates twice, arms the
  retake (`ShotWriter.tooBright` says which of the two it is) and bumps `ShotWriter.burnt`, on which the capture screen
  has the exposure measured anew. The exposure is held from about a second after the camera opens, on whatever lies
  there — a dark cover burnt out every page of 白い熊's “English” (2026-12-20), which also made it a colour book.
- **The left page comes first**; `rightFirst` is only for a book read from right to left, and is
  off unless 白い熊 switches it on.
- **The segmentation network needs room around the book**: it is shown the picture reduced and
  widened by a quarter on every side (`Segmenter.masks`), and a mask that still lost parts is
  closed to its convex outline (`Spread.closed`). Without that it lost a page, or the whole book,
  in 11 of 52 shots of a book that filled the picture (白い熊's run of 2026-12-20, kept as
  `.scratch/stage2/in/test5`). A change to how the book is found raises `Pipeline.FOUND_BY`, so
  that older records are made anew.
- **What a book is — print or colour pages — is told by the colour within its pages** (`Spread.within`,
  `PageRecord.within`, `Spread.kinds`): colour that lies in a page's rim alone (15 in 100 of its width and height along
  every edge) does not count, nor do single coloured points. The purple flap of a paperback's cover, lying under every
  right page inside the book's outline, had made a book of plain print a book of colour pages (白い熊's “Japanese
  vertical”, 2026-12-20). Over the test books the middle page of a book of print has at most 2 in 1000 of such colour,
  that of the cookbook `test2` 10 in 1000; the limit is 5. A single page is still a colour page by its whole share
  (above 6 in 100). A book whose records were made before this (`within` below 0) is told by the old measure, so that
  it stays what it was.
- **A page that holds a picture in grey tones is told by area** (白い熊, 2026-12-23; `process/Tones`, `PageRecord.tones`,
  `Tones.PICTURE` 0.005; `Pipeline.greys`): colour says nothing about a grey drawing, which was made a page of print and
  lost all but its darkest edges. Letters and lines are closed over; what stays a middle tone — against the paper's own
  level in its column and row, which takes the slope of the light into the fold away —, is thicker than a bold title's
  stroke and reaches in past the page's rim is a picture. Such a page is made as a colour page and kept in grey by the
  third pass; it does not count for what the book is, nor for its size. Over the 780 pages of the test books plain print
  measures exactly 0, pictures 0.006 and more; the false ones are both pages of shot 11 of `test1` (shaken, a hand on the
  page); the statue on shot 8 of `cs` is missed. An older record is only measured (`Pipeline.tones`, `Processor.told`), and only
  its grey pages are made anew; a page of print with a cut or a text set by hand stays print. 白い熊's book is kept as
  `.scratch/stage2/in/olymp`, its record in `.scratch/books/olymp`. In the harness `NOTONES=1` runs without this, for a
  comparison, `RETOLD=1` checks the measure of older records, and `TONES=dump` writes every page as the measure sees it.
- **An outline far from a rectangle is not believed at once** (`Spread.skew` above 12°; good ones
  stay within 10°): the mask has then lost a corner of the book, which no closing brings back
  (shot 4 of `test5`, beside a finger). `Spread.grown` adds the paper the network left out — what
  has the paper's colour and hangs together with the mask — and its outline is taken where it is
  nearer to a rectangle. Every other shot keeps the outline it had.
- **A believed outline whose mask lost a corner gets the paper added too** (`Spread.away`, `AWAY` 0.08: how far the
  mask stays from the corner of its outline it reaches least, as a share of the diagonal; ordinary shots of the test
  books stay under 0.07). A page standing up steeply lost its upper corner in the mask while the outline came right
  from the long edges; the page's top edge followed the cut and the first lines were gone (shot 10 of
  `.scratch/stage2/in/en2`, 2026-12-20). `Spread.grown` is taken where it halves that distance; the outline stays.
- **The main lens is opened by itself** (`CameraSession.mainRear`, `alone`; 0.0.1+000). The phone's rear camera “0” is
  three lenses under one name (its own “2” main, “3” ultra-wide, “4” tele), and goes over to the ultra-wide — its macro
  lens — by itself when something is nearer than the main lens can focus (about 9 cm; a hand turning the page is enough).
  From there the app got a black picture at 30 frames a second, and the phone never went back: that was the black-out of
  2026-12-20, read from the camera service while it lasted (lens “3”, 1.95 mm instead of 5.75, the shot black). So the
  camera bound is the main lens as a camera of its own, where the phone offers one; where it does not start or gives no
  frame, the camera of all lenses is taken after all, and then a frame that comes through another lens
  (`CaptureResult.LENS_FOCAL_LENGTH`) has the camera bound again and no shot is taken meanwhile (`astray`). The trace's
  session line names the camera and its focal length.
- **The preview is watched** (`CameraSession.watch`): the trace gets a line when the preview's light, lens or pace changes
  much, and the camera is bound again when no frame comes for two seconds.
- **What is set by hand lives apart from what the pipeline found** (stage 4): `Project.fixes` holds a
  `Fix` per page — its cut, “whole page”, its kind (text or colour), “left out”, regions erased to
  paper, quarter turns (the last two are applied by pass 3 and remembered in `PageRecord.hand`) — and only the
  screens write it; the records in `Project.pages` are written only by `Processor`, whole, after
  every shot, so a screen must never change them. After a change of a `Fix` the screen calls
  `Processor.fixed`: a new cut is a cut-only run (pass 3), a new kind makes the page again. A `Fix`
  carries its shot's time and falls with a retake, but for its kind. “Left out” only keeps a page out of the export.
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
  as 300 points an inch where its page is of the usual height (`Export.fineness`); a page out of a PDF as fine as it came (`Shot.density`), with which it also keeps its size on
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
- **A shot in which no book was found stands in the grid of pages as one place** and can be picked and deleted there
  like a page (白い熊, 2026-12-20: a black shot could not be deleted). Nothing else can be set for it.
- **A page is deleted with the shot it was made from** (the grid of pages: “Delete” in a page's menu, “Delete the
  selected” in the menu while pages are picked; 白い熊, 2026-12-20). A page out of a PDF is its own shot. A
  page of a spread whose facing page stays cannot go without the shot — it is left out of the book instead (`Fix.out`),
  and the dialog says how many pages that are.
- **The text of the pages is read behind their making** (stage 6, 0.1.0+001; 白い熊, 2026-12-20: “Why don't we chain this
  behind the page processing?”): `Processor.run` ends with `reading` — step `READING`. A page is read on its whole
  picture (`Processor.whole`), turned by its quarter turns, so that a new cut only chooses among lines that are there;
  what is read lies beside it as `work/<shot>_<side>.text.json` with the mark of what it was read from (`Texts.mark`:
  the picture, the turn, the language), and a page whose mark no longer fits is read again. Behind the camera one
  thread, which makes room for every new shot (`Texts.Yield`, thrown from the reader's breath) and for the camera's
  closing — the cut comes first —; after the cut five pages at a time. **The book is whole while its text is read**:
  nothing may wait for the reading — the import ends before it, the export is open during it, and a correction by
  hand interrupts it (`again`). A page left out is not read.
- **The text in the export** (0.2.0+000): `Texts.said` carries a page's lines from the whole picture they were read on
  to the finished page — back out of the quarter turn, through the fine turn (`Look.tilted`'s own matrix), the cut,
  into the quarter turn again — as shares of the page (`Export.Said`); a change to how pass 3 makes a page from its
  whole picture must be made there too (unit test `aLineReadOnTheWholePictureLiesRightInTheFinishedPage`). `Pdf` lays
  them over the picture not drawn (rendering mode 3, Tesseract's empty font); `export/TextFile` makes the paragraphs
  of `<title>.txt` — a column's edges are told from the three lines before and after a line, never from the whole
  page, which is not laid quite flat. The two switches live in the app's preferences (`export_text_layer`, on;
  `export_text_file`, off). The harness writes both with `OCRPDF=`.
- **A PDF of this app's making is taken in with its text, and written again it is the same file** (白い熊, 2026-12-20):
  `Words.read` reads a page's text layer back — only in the form `Pdf` writes, nothing is guessed about another
  program's —, `PdfPeek.words` finds it, `Importer` hands it to `Texts.give`, which keeps it in the book's `texts/` as
  `<shot>_<side>.json`. A given text is never read over (`Texts.current`), wins over what was read (`Texts.source`), and
  falls only with its shot (deleted, or taken again). `Pdf` works every line out from its numbers as they stand in the
  file (size in hundredths of a point, direction in hundredths of a degree, `Words.turn`): never write a line from
  unrounded values again, or the second round differs from the first. A page's height on paper follows the shape of
  the picture that goes into the file (`Export.high`). After any change to `Pdf`, `Export`, `Texts.said` or the import,
  run a PDF with text three times round with `ROUND=` in every quality and compare the files with `cmp` — they must be
  the same from the first round on (unit test `aTextLayerTakenInAndWrittenAgainIsTheSame`).
- **A page's text is corrected on the page itself** (白い熊, 2026-12-20; `PagePane`, `ui/LineBox`): on the whole
  screen only — beside the grid a tap on the page gives it the whole screen — a tap on a line
  opens it in a box above it — beside it where it runs downwards —, and a tap elsewhere, the way back, a swipe or
  leaving the page keeps what the box says (`keep`; what is open is held apart from the page shown). Never a screen of
  its own for this: 0.4.0+000 had a list of strips with their text, and 白い熊 lost the place in it at once.
  `Zoomable` tells where in the picture a tap fell (`onTapAt`) and lays the marks and the box over the picture
  (`over`); `Texts.placed` gives the lines where they lie in the finished page, `Texts.set` keeps one line —
  through `Texts.correct`, as the page's given text in `texts/` (`hand` beside `given`; a line remembers what was read
  of it as `o`, a line taken out is `x`). `Texts.forget` (“Read the text again”, behind a warning) throws the given
  text away. A page with nothing set by hand any more is a read page again; a text that came with a PDF stays given.
  Corrections fall only with a retake. After a change the screen calls `Processor.texts()`.
  **The page is never made smaller for the keyboard**: `Zoomable` is moved up (`lift`) as far as the open line needs;
  +001 and +002 padded the view by the keyboard, which refitted the page. `ui/TextReview` (“Check the text”) shows
  the page over its text laid out as the page is, one sheet under one zoom and one place for both halves, the bar
  between them carried by hand (`review_split` in the app's preferences). A page of lines that run downwards has
  the halves side by side, text on the left (`across`, `review_split_across`). In the review a line is corrected where it stands in the
  text, as a field at its own place — never the box of the whole screen; emptied, the line is taken out; the arrow keys lead to the
  line before and after. Every line in sight there is a place of its own that takes the tap (`places`) — worked out
  from the tap's place on the half, a tap opened a line one or two below (0.5.0+002, +003; the cause was not found). **The window is `adjustResize`**: without a rule the system pushed the whole screen up over the
  app's own room for the keyboard, and taps fell two lines off (0.5.0+002). **On the whole screen a tap picks a
  line** (0.5.1+002; 白い熊, 2026-12-21: to see what was read “without getting into the edit mode unnecessarily”): its frame,
  what it says in a label above it (`LineLabel`), and a veil over all of the page that was not read (`LineFrames`; never
  yellow lines alone on the white paper — 0.5.1+002 had them, poorly seen; the picked frame is yellow edged in black); the pencil on the label opens
  the box. A finger held on a place without a line offers “Add a line here”, and the app places the frame itself
  (`PagePane.addAt`); the rings at a picked line's ends fit it to its print (`LineHandles`). No carrying of a whole line and
  no reordering by hand — 白い熊 dropped both as unneeded. While a line is picked or open the pull-up of the pills rests: it
  sees every drag up or down before the page does (`verticalDrag`, the initial pass). (`Texts.add`, `Texts.move`:) its
  frame comes in shares of the finished page and goes back into the picture the text was read on through `Texts.back`,
  the way back of `Texts.placed` — a change to one is made in the other (unit test
  `aLineAddedOrMovedByHandLiesWhereItWasDrawn`). An added line is `n`, a moved one remembers where it was read as `p`;
  an added line left empty or taken out is dropped by `Texts.correct`. The red mark
  (`Texts.DOUBT`, the reader's own sureness under 0.97) is a weak guide: the reader is sure of most of its mistakes.
- **A page that reads badly is told by its reading, never by its outline** (0.6.0+000; `Texts.Kept.bad`, `Texts.BAD`: 40
  in 100 lines doubted, of 8 lines or more; `Review.BAD`): over every test shot the outline of a page that stood up steeply
  measured like any other (side lengths, the fold's place), so a warning at the shot cannot be built from it.
- **A doubted reading is confirmed by what it says** (0.12.0+000; 白い熊, 2026-12-24; `Texts.confirm`, `Texts.sure`, `Texts.marks`,
  `Placed.doubted`; `Review.DOUBTED`): the readings found right lie in the book's `texts/` as `<shot>_<side>.sure.json`, apart
  from the given text — the page stays one that is read, and after a remake a line that reads the same stays confirmed while
  one that reads otherwise is doubted again. Never keep a confirmation in the given text: that would make more than half of a
  book's pages given by hand, and such a page is never read again. A confirmed line counts as sure everywhere (`lines`,
  `placed`, `kept`). The tick on a picked line's label confirms that line, “Text is right” (a pill of the page, and in “Check
  the text”) the marked lines of the page as they lie within its cut; the filter “Doubted lines” goes by the same lines. It
  goes through `undoable`, which remembers both files; “Read the text again” throws it away; it falls with the shot, by its
  name. On 白い熊's two books 109 of 201 and 182 of 231 pages had a mark when this was built.
- **A line's mark is a bar in two tones** (0.12.0+001; `ui/LineBox.kt`: `lineMark`, `MARK_OFF`): a core in the frame's yellow
  with a border in the mark's colour — `SHOT_BLURRED` for a doubted reading, `PAGE_HAND` for a line set by hand. Never one
  colour alone: the red bar of 0.12.0+000 was not seen on the red cover of 白い熊's book. `LineMarks` and the text half of
  `TextReview` both draw it with `lineMark`.
- **What is done by hand to a page's text can be taken back** (`Texts.back`, `Texts.steps`): `correct`, `add` and `move`
  each remember the given text as it stood (`Texts.undoable`), in memory, by the whole picture's name, size and time —
  a retake starts anew, “Read the text again” empties it. A new way of changing the given text goes through `undoable`.
- **The rows of a text page are level up to the spine already** (measured 2026-12-21 over 216 text pages of the test
  books: the rows in the eighth of the print next to the spine stand off those in the middle by 1 point in the median,
  2 at the ninetieth of a hundred; the worst pages are blurred or nearly empty ones). The plan's 4.6.1 has nothing of
  that kind left to straighten.
- **The Latin recogniser is PP-OCRv6 small with its convolutions in 8 bit** (`assets/ocr/latin.onnx`, 13 MB; made by
  `.scratch/ocr/light.py` and the lines after it in the plan: opset 13, `quantize_static`, QDQ, per channel, `Conv`
  only, calibrated on 222 lines of the test pages; the original is `.scratch/ocr/models/v6_small_rec.onnx`). On the
  phone 4.4 s a page of text instead of 6.2; on the PC 25 wrong characters instead of 19 over the checked Czech,
  English and German pages. Tried and left: everything in 8 bit, 8-bit weights without calibration, the older mobile
  recogniser, narrower lines. Five pages are read at a time at an ordinary priority (`Way.ordinary`): 6.5 s a page
  where four threads inside one page take 12. The lines are found on a picture of 1120 points (`Reader.SIDE`).
- **ONNX Runtime's XNNPACK engine is never switched on** (`addXnnpack`): 0.1.0+003 fell with a SIGSEGV inside it at the
  first line (2026-12-20). On the phone a line takes about 0.26 s on one thread where the PC takes 0.04; several pages
  at a time at the pipeline's priority only shared the same cores (15 s a page alone, 45 s each with five).
- **The language is told by the page itself; a tag is a correction** (`Project.language`, `Fix.language`; `Texts.tag`):
  empty for “Automatic” / “As the book”, a code of `Texts.LANGUAGES`, or `none` for what is not read. The models and
  their lists are `app/src/main/assets/ocr/` (149 MB, in the repository on 白い熊's word, 2026-12-20); OpenCV's own
  runner cannot load the recognisers, so ONNX Runtime runs them. Tags for parts of a page are not built yet.
- **ONNX Runtime's manifest asks for `INTERNET` and `ACCESS_NETWORK_STATE` and brings a telemetry provider**: the app's
  manifest takes all three out (`tools:node="remove"`). 0.1.0+000 was built before that, carries the permission, and
  was never delivered. After any change of a library, read the permissions of the built package (`aapt2 dump badging`).
- **No network.** The app holds no `INTERNET` permission; a model or library a later stage
  needs is bundled.
- The capture screen is made for the folded panel held upright and locks the screen upright
  while it is open; the review of the later stages is laid out for the half-open screen.
- The launcher icon is generated by `.scratch/icon/icon.py` (`install <variant>`).
