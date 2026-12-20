# 白い熊 走査 — changelog

## 0.0.0+033 — 2026-12-20

### 白い熊 走査

#### Stage 1 — skeleton and capture

- The numbering starts at 0.0.0+000 (version code 2). The same state was first built under the
  wrong name 0.1.0+000 (version code 1); that file is kept.

- +000: the project: an own app, `shiroikuma.sosa`, GPL-3.0-or-later; Kotlin and Jetpack Compose,
  CameraX 1.7.0 with the Camera2 interop; English and Japanese.
- +000: books. The first screen lists the books being scanned, the newest first; “New book”
  asks for a title. A book is a directory in the app's own storage with `originals/` (the shots
  exactly as the camera gave them), `thumbs/`, `pages/` and `project.json`. A book's menu sets
  “Two pages per shot”, “Right page first” and “Largest picture size”, renames it, and deletes
  it behind a warning.
- +000: the capture screen, made for the folded panel held upright: the whole camera picture,
  one line of controls, and the whole lower area as the shutter.
  - A press never starts a focus search. The shot is handed to a queue and the shutter is free
    again at once; the queue writes the file, measures its sharpness and makes the small copy
    for the grid, on one thread of low priority. At most six shots may be on their way.
  - Three focus modes, changed by a tap on the pill: continuous on the middle half of the
    picture (a shot is taken at once when in focus, otherwise as soon as it is, after 600 ms at
    the latest — “Longest wait for the focus” on the UI page); held (one search, then the lens
    stays; a tap on the picture focuses again); by hand (a slider from far to the nearest the
    lens reaches), where the camera allows it.
  - Exposure and white balance are measured when the camera starts and then held; a tap on
    “Exposure held” measures again. “Lamp” is steady light, not a flash per shot; switching it
    measures the exposure again.
  - A yellow arrow in the shutter points to the top of the page; a tap turns it a quarter. Its
    direction is stored with every shot and remembered per book.
  - The counter, the state of the focus, and the last shot (a tap goes to the book).
  - About twelve megapixels (4096 × 3072) from the main rear camera; the largest size the camera
    gives is a setting of the book.
- +000: one book's screen: a plain grid of the shots as they were taken, upright by the arrow,
  each with its number and its sharpness (the variance of the Laplacian on a reduced copy). A
  shot under half of the book's middle sharpness is framed red — the share is set on the UI page.
  A tap shows the shot whole: pinch up to twice its own points, tap twice for point by point.
- +000: 白い熊 走査 UI, the page of the look, carried over from 白い熊 Matrix: “App language”
  first, search, chip index, folding sections, every colour a role, Export / Import, “About
  this app”, Maintenance — with two sections of its own, “Capture” and “Shots”.
- +000: Diagnostics: “Capture timing”, off by default, writes `sosa-capture_<day>.tsv` — one row
  per shot with the focus state at the press and at the shot, the wait for the focus, the time
  the camera took, the wait in the queue, the time to write and to measure, the time since the
  press before, size, sharpness, lens distance, lamp and arrow; and a line of what the camera
  says of itself at every start (hardware level, focus modes, nearest distance, picture sizes).
- +001: the capture screen gives the camera picture the largest size the screen allows in every
  state of the fold; the way back, the controls and the shutter take only what is left — under
  the picture when folded or unfolded, beside it when half open (then the picture has the whole
  height). The title bar is gone from this screen; the shutter arranges its parts by its shape.
- +001: colour on the list of books: the app's own icon beside the title; the palette of the
  way to the UI page in orange; a book shows its first shot as its face (a blue book icon while
  it has none), its date with a light-blue calendar, its shots with a green camera and its
  blurred shots in red; a line counts the books and shots. “Capture” has a green camera, and
  the icons of a book's menu are coloured by what their rows do. Every one of these colours is
  a role in the new section “Books” of the UI page.
- +002: the arrow to the top of the page left the shutter: it is a pill of its own among the
  controls (a tap turns it a quarter). The shutter says “Scan” loudly, with a camera before the
  word, the counter and the focus state under it.
- +002: one shot: a swipe left shows the next shot, a swipe right the one before; enlarged, a
  drag moves the picture as before.
- +002: the grid of a book: a long press on a shot opens its menu — open, select, delete. While
  shots are selected a tap selects, a bar offers “Select all”, “Clear the selection” and
  “Delete the selected”, and Back clears the selection. Deleting asks first and removes the
  shot's record, its original and its small copy.
- +003 (stage 1 passed — 白い熊, 2026-12-20: “Let's proceed”; the same code was first built as
  0.1.0+001, version code 5, which stays in `~/tmp` — 白い熊: “we stay at 0.0.0 until I decide on a
  first /p”): the held focus is the default (the trace of ten spreads per mode: all three take about
  0.29 s per shot, and a lens that stays put gives the more even sharpness). It no longer needs
  a tap on the picture: the first shot finds the focus and every later one keeps it; a tap on
  the picture still focuses anew. A search that finds nothing is tried again at the next shot.
- +004: the continuous focus is the default again (白い熊: the hand moves up and down between
  shots; in “Test 3” a held lens left five of six shots soft). It now measures nearly the whole
  picture instead of the middle half: on spreads whose middle is gutter and blank paper the
  camera had nothing to focus on and two to four of seven shots were blurred while it reported
  focus. The mark on the capture screen shows the measured area.
- +005: blurred shots are found by a new measure — how steep the edges of the print are, against
  the step from paper to ink around them. It does not grow with the amount of print, so one limit
  holds for a full page and for a page of three lines; the old one compared with the book's
  middle and called nearly blank pages blurred. The limit is on the UI page (“Blurred: print
  edges less steep than this”). Shots from before are measured when their book is opened.
- +005: a blurred shot says “Blurred” across the foot of its cell in the book, and on its own
  screen; there “Retake” opens the camera for one shot, which takes the blurred one's place and
  position, and comes back to the shot.
- +005: a book's menu has “Keep page numbers in the cut” (on). It is stored with the book for
  the processing of the later stages.

#### Stages 2 and 3 — the pages

Stage 2 was a prototype on the PC (`.scratch/stage2`, not in the repository), judged by 白い熊 on
sheets of three test books; stage 3 is that pipeline inside the app (白い熊, 2026-12-20: “Start
stage 3: port the pipeline into the app”).

- +006: “Process the pages” in a book makes its pages from its shots, behind the screen, on one
  thread of low priority, in three passes:
  1. per shot — FairScan's segmentation network finds the paper, FairScan's own code the book's
     outline; the spread is made flat, a little wider than the outline; the fold is found, and how
     much colour each page holds;
  2. per shot, once the book as a whole has said which pages are colour pages — each page is
     made flat by its own four edges (the curved upper and lower rim, the fold as a slanted line
     on the gutter's darkest line, the outer edge followed where it really runs; the corners
     where the edges meet; a Coons patch onto a rectangle), levelled by its text lines, and
     filtered with FairScan's filters (black-and-white for text, colour for colour pages). A
     colour page is cut at once: the page itself, strips of what lies beside it left out, thumbs
     that reach in from outside filled from the page around them;
  3. per book — a running head (a line apart at the same height on most pages) and page numbers
     are told from the print; a text page is cut tight to its print, a short or empty one gets
     the book's usual frame. “Keep page numbers in the cut” decides whether numbers and running
     heads stay; changing it cuts the text pages again without making them anew.
- +006: the originals are only read. Every value a page was made with is kept per page in
  `project.json` (`pages`); the results are in `pages/`, what the passes hand to each other in
  `work/`. The book is updated after every shot: stopping, or leaving the app, loses at most the
  shot in work, and the next run goes on from there. A shot taken again, or new shots, are
  processed by the next run; deleting a shot deletes its pages.
- +006: a book shows “Shots” or “Pages”: the grid of pages in reading order (right page first
  where the book says so), each with its shot's number and side and how it was cut; pages that
  could not be made are framed in the warning's colour. A tap shows a page whole, with the same
  swipe, pinch and double tap as a shot.
- +006: the pipeline is plain Kotlin on OpenCV (`process`), so the same code runs on the PC
  (`.scratch/stage3`); there it was compared with the prototype on the 65 test shots. With the
  capture trace on, the time of every pass per shot is recorded.
- +006: new parts: OpenCV 4.12.0 (Apache-2.0); from FairScan (GPL-3.0-or-later) its
  `imageprocessing` sources, unchanged, under `org/fairscan/imageprocessing`, and its
  segmentation model, bundled in the APK — the app still holds no `INTERNET` permission.
- +007 (白い熊, 2026-12-20: “I want a dialog, with progress info, eye-candy, beautiful - showing
  pages processed. It should have a Stop button … and a Hide - which will enable us to exit the
  app, it'll run, the notification keeping it alive. When the processing is done, the dialog
  should say Finished and display just one OK button. Tapping the notification outside should
  get us back to the dialog.”): “Process the pages” opens a dialog. It shows the pages as they
  come out — the newest large, sliding in, the three before it beside it —, a bar with the share
  done, the step in words, the pages made, the time taken and, once it can be told, the time
  left. “Stop” ends the work after the shot in hand; “Hide” takes the dialog away while the work
  goes on. At the end the dialog says “Finished” (or “Stopped”, or why it stopped) with the
  book's count of pages and the time, and has the one button “OK”.
- +007: while pages are made a foreground service holds a notification with the step and a
  progress bar, and keeps the processor awake under a dark screen, so the work goes on outside
  the app. A tap on it leads back to the book and its dialog. When the work ends while nobody
  looks at the dialog, a notification says so. While the work runs the book has “Progress”
  in place of “Process the pages”, which shows the dialog again. New permissions:
  `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `WAKE_LOCK`.
- +008 (白い熊: “the dialog should only pop up when there is something to process”): “Process the
  pages” on a book whose pages are all made opens no dialog and starts no notification; a toast
  says that every page is made already.
- +008 (白い熊: “the processing itself should run right-away in the background, while shooting new
  photos - in a way that doesn't slow the photo-taking down”): as soon as a shot is stored its
  pages are made, behind the camera, without a dialog — under the same notification, on the one
  thread of low priority. While the camera is open the work keeps OpenCV to that one thread,
  starts nothing while a shot is being written, and leaves the cut of the text pages (a matter
  of the whole book) for the moment the camera closes. Whether a page is a colour page is
  decided by the book as it stands; pages made under a decision that later turns are made again.
  “Progress” in the book shows the dialog of such a run; “Process the pages” stays for books
  shot before, and after a stop.
- +008 (白い熊: “for left-right books it's illogical to show the R page before the L, this must only
  be done for Japanese right-left books”): the left page comes first. “Right page first (a book
  read from right to left)” is off for a new book; every book made before had it on without
  anybody having chosen it, and is read as off (`project.json` version 2).
- +009 (the trace of +008, ten spreads: the camera took 0.40 s per shot against 0.29 s before,
  with the pages being made behind it; 白い熊: “3.1. with 4.1.”): the page work now pauses inside
  a shot too — at every step and inside its long searches — for as long as a picture is on its
  way from the press to its file; before, it only looked before starting a shot and then ran
  for up to five seconds. With the camera closed two shots are in work at a time.
- +009 (白い熊: “could we check on the fly - right when having taken the picture and for instance
  when a blurred page is seen vibrate two times? … This way even before turning the page, we'd
  take this page again”): a shot that comes out blurred — by the measure and the limit the book
  already marks blurred shots with — makes the phone vibrate twice, about half a second after
  the press. The camera picture and the shutter take the warning's colour, the shutter reads
  “Retake N”, and the next press takes that shot again, in its place. “Keep it” leaves the shot
  as it is. It only waits to be taken again while it is the newest shot; after a later press it
  is just marked in the book. New permission: `VIBRATE`.
- +010 (白い熊: “4.2.”, the open items of the pipeline; the colour test book): a page with a
  coloured band or the dark part of a photograph at its rim was cut inside the page — the
  contents page lost its red heading, the photograph page its lower rim — because the network
  that marks the paper leaves such parts out. In a shot with a colour page the paper mask is now
  closed to its convex outline when it holds clearly less than that outline (`Spread.closed`),
  and the book is found again by it. Text books are untouched: of the 65 test shots only the six
  affected ones of the colour book and one colour cover changed.
- +011 (白い熊: “Only for regular text pages, these should be cut down to the max, but then
  maintain a uniform width and height … none of these should affect, interfere, with the
  unified size”): the regular text pages of a book get one size — the largest block of print
  among the ordinary pages, with the margin, in each page's own measure — placed around the
  print where it fills the size and at the usual place where the page is short or empty; what
  reaches past the picture is paper. Not regular, and left at its own size, tight to its print:
  a text page of another shape (a flap, two pages taken as one, a sheet of another size; more
  than 8 % off the usual shape) and one whose block is larger than the book's size. Such pages
  do not count for the size either. Colour pages — covers, photographs — are the page itself
  as before. The pixel size of a page still follows the distance it was shot from; the shape is
  the same to the pixel.
- +012 (白い熊: “5.1. and 5.2. if the effort is worth it”): a page number is looked for in the
  corners and the middle of the print's width, and that width is now the width of the print's
  bulk (all but half a percent of the ink at either side) — a speck or a stray stroke in the
  margin had moved the corners, and the number was then not taken as one. Test 1: 72 of 81 pages
  have their number left out (70 before); the other nine have none. Left as they are: the
  running heads of Test 3, which the rule would find in a whole book (a head must stand at the
  same height on 15 % of the pages, and the 25 test pages are front matter), and the narrow
  white strip of the pages underneath along the outer edge of a colour page.
- +013 (白い熊's run of 52 shots, 2026-12-20): in 5 shots no book was found and in 6 only one page,
  although the shots were good. The network that marks the paper was made for a sheet with room
  around it; of an open book filling the picture it lost large parts of a page. It now sees the
  picture reduced and widened by a quarter on every side, the book's outline is looked for in
  that widened picture, and a mask that still lost parts is closed to its convex outline — for
  every shot, in the first pass (in +010 only for colour pages, in the second). On the PC the
  52 shots give 100 of 101 pages (84 before; one blank left page is still not found); the three
  older test books are complete as before. Records made the older way are made anew
  (`found_by`), and pages no record names any more are cleared away.
- +013: a regular page is now one whose shape is within −28 % … +30 % of the usual one (8 % was
  too narrow: how wide a page is found differs by a fifth among ordinary pages), and a block up
  to 5 % larger than the book's size still gets that size (the margin takes it up). In the four
  test books one text page of 206 keeps its own size.
- +013: with the camera closed and the book on the screen the page work runs at an ordinary
  priority. As background threads the two took 8.7 s per shot each on the phone, no faster
  together than one alone (4.5 s).
- +013 (白い熊: the camera picture went black twice, with the phone close to the page, and only
  leaving the screen brought it back): the trace shows nothing of it, so the camera is watched
  now. A line goes to the trace when the preview's light, lens distance or pace changes much
  and when the camera reports a state or an error; when no frame comes for two seconds the
  camera is bound again by itself.
- +014, stage 4, first part — the review:
  - The grid of pages is what a book opens with once it has pages. Every page carries its marks:
    how it was cut, its shot blurred, corrected by hand, left out of the book.
  - On the half-open and the open screen the page stands beside the grid; folded, it has its own
    screen as before.
  - For a page, by hand: its cut (“Cut”: the frame over the page's whole picture, every edge and
    corner dragged, a magnifier in the corner away from the finger; “Whole page”; “Automatic”),
    its kind (text or colour page), and “Leave out” (kept, but not in the book that is exported).
    “The shot” leads to the shot and its “Retake”.
  - A long press on a page opens its menu; pages picked out are set together, and “Select all of
    this kind” picks out, say, every empty page.
  - What is set by hand is kept apart from what the processing found (`fixes` in `project.json`)
    and survives “Make all pages again” (new, in the book's menu). A retake of the shot drops it.
  - A colour page's whole picture is kept in `work/`; colour pages made before are made again once.
  - Not in this part: the filters of the grid (their look needs 白い熊's go-ahead first), the
    split line and the book's outline by hand, turning, “erase to paper”, “insert after”, reordering.
- +014: with the capture's trace on, every shot's page work writes its steps to the trace — time
  on the clock, time of the processor, the core —, and a run of 24 shots or more works in four
  phases (one thread; two; two with OpenCV kept to its caller; three such), to find out why two
  threads are no faster than one on this phone.
- +015 (白い熊: “As a colour page” gave a skewed page, and “As a text page” after it a skewed text):
  the switch only showed it — the page was skewed from the first pass. In that shot the network
  had lost the lower left corner of the left page, beside a finger, and the book's outline ran
  slanting across the page. An outline whose corners are more than 12° from right angles is now
  looked for a second time, with the paper the network left out added by its colour, and taken
  where that is nearer to a rectangle. On the PC that shot's two pages come out straight, as a
  text page and as a colour page; no other outline in the four test books changes. Records are
  made anew (`found_by` 3).
- +016 (白い熊: “We need a way to toggle full-screen when reviewing the pictures too.”): a page or a
  shot can have the whole screen — a tap on the picture, or the round button in its upper right
  corner, switches it, and the way back leaves it first. The grid, the bars of the app and of the
  system and the buttons are hidden; swiping, pinching and the double tap work as before, and a
  page says which one it is in a small line at the foot. The cut by hand is not shown so.
- +017 (白い熊: the folded look is not good): folded, the book's screen showed the grid and the page
  side by side, squeezed into the narrow panel. The app had asked the system how wide the screen
  is, and this phone goes on answering with the width it had before it was folded. The room is
  now measured where the screen is laid out: folded there is the grid alone, and a page has its
  own screen. +016 holds the same fault and was not sent to the phone.
- +018 (白い熊: “4.1. and 4.2. Let's proceed with 6.”):
  - A finger on a colour page is removed also where it reaches deep into the page, as long as the
    paper around it is plain; its dark side, its nail and its shadow go with it. Over a picture or
    print the cautious rule stays.
  - “Erase to paper” on a page: regions dragged out over the page's whole picture become paper —
    white on a text page, the tone around them on a colour page. “Turn to the right” turns a page
    by a quarter, also for several picked pages at once.
  - The levelling of the text lines finds its shifts on a small copy and lays the page anew once
    instead of three times; a round that does not come nearer ends it, which keeps a cover or a
    picture from being bent by lines that are none.
  - With the camera closed three shots are in work at a time. The measuring run (trace on, 24
    shots or more) now compares two, three, three with OpenCV single, and four threads.
- +019 (白い熊: “Let's proceed with 6.” — the rest of stage 4):
  - The book's outline and its fold can be set by hand on a shot's own screen (“Outline”): four
    corners to drag, with a magnifier, and the line of the fold; “As one page” takes the shot as a
    single page. The shot's pages are then made from that outline.
  - “Add shots after this one” in a shot's menu opens the camera, and what is taken goes in behind
    that shot. “Move” in the menu — also for several picked shots — and then a tap on the shot
    they are to stand before, or “To the end”. The order of a book is now its own; before, it was
    the order of the file names.
- +020 (白い熊: “4.1. Yes. 1.2. … all the command pills … on the full-screen view of the picture
  too: like we have in Hyakumanshunkan”):
  - On the whole screen a page, or a shot, is pulled up, and what can be done to it lies under
    it: the pills, and the way to the page before and after. “Cut”, “Erase to paper” and
    “Outline” then take the whole screen for the picture, with only their own buttons — below the
    picture, or beside it where the screen is wider than high. Their hints are shown as a toast.
  - The review's filters, in the theme's look and without a search field: over the grid of pages
    a bar of the kinds of page, as wide as their shares — a tap shows that kind alone —, the row
    with what is on, or with the pinned filters (“Blurred”, “By hand”, “Left out”), how many
    pages pass, and the fold button; unfolded, every kind and every mark with its count. Chips
    are rearranged and pinned by holding and carrying them. The page's own view steps among the
    pages that pass. The line “Pages: … · not made: …” is gone. A section “Filters” on the UI
    page holds the colours and measures; “Reset the order of the filters” is in Maintenance.
  - A shot in the grid is moved by holding and carrying it onto the place it is to take; held and
    let go, it shows its menu as before. “Move” in the menu stays, for a way longer than the
    screen.
  - Faster: four shots are in work at a time with the camera closed, also while the books are
    looked for; the search for the slope of the lines takes at most 2500 points per area. The
    measuring run now compares three, four, five and six threads. Measured with +019 on the book
    of 52 shots: 161 s in all, 0.85 s per shot for finding the book (one after the other), 2.0 s
    per shot for making the pages with four threads against 2.4 s with three.
- +021 (白い熊: “The app just crashed towards the end of 4.1.” and “it should pull up and down
  in a completely straight line”):
  - The crash of +020 in the measuring run is mended. OpenCV's thread count was set anew before
    every shot, which tears its pool down under the other shots in work; with six at a time it
    fell (SIGSEGV in `resize`). It is now set once, to one thread, when OpenCV is loaded.
  - A picture pulled up or down no longer moves sideways with the finger: which way a finger goes
    is settled once, when it leaves its place, and only a finger going sideways pulls the picture
    towards its neighbour.
  - Five shots are in work at a time (was four). The measuring run gives three, four, five and
    six a quarter of the book each. Measured with +020 until it fell: 0.40 s per shot for finding
    the book (was 0.85 s); making the pages 2.4 s per shot with three, 1.7 s with four, about
    1.4 s with five, 1.5 to 1.7 s with six.
- +022 (白い熊, over pictures of Doc Scanner's tools: “2. All yes.” and “some color management
  would be good - like saturation, brightness … I could always fine tune it per page”):
  - “Cut” has a scale under the picture for a fine turn, up to 15° either way in tenths of a
    degree; the frame stays upright, and level lines cross it while the scale is held. A tap on
    the number sets it back.
  - “Tones” on a page: for a text page the darkness of its print; for a colour page brightness,
    contrast, saturation and “Paper whiter”. The picture shows the result while the sliders move.
    For several picked pages the same sliders are in a dialog.
  - A third kind of page, grey, beside text and colour (“As a grey page”).
  - “Turn to the left”, also for picked pages. In “Outline” every edge has a grip in its middle
    that moves the whole edge.
- +023 (白い熊: “Do 4.2.” — the speed of the levelling and of the thumb search on colour pages):
  - A page's picture is laid once, straight from the shot, by the flattening and the levelling
    together; it used to be laid three times over (the spread, the page, the levelled page).
    Quicker, and the print is not softened twice more.
  - The levelling's smooth slope over the page no longer works out an exponential for every grid
    point and measured area; the flattening's step picture is made by OpenCV, and the fold is
    looked for only in the columns it can lie in.
  - Thumbs on a colour page are looked for at half the size and filled at a quarter of it.
  - The finger mask of a spread is kept from the first pass for the second.
  - On the PC, with OpenCV on one thread: the second pass of the 52-shot text book 68.5 s → 52.3 s,
    of the colour book of 11 shots 20.2 s → 11.9 s.
  - The capture's trace names the steps inside the flattening, the levelling and the thumb search.
- +024 (白い熊: “2.2. Yes.”): the pages of a blurred shot no longer count for the size the book's
  text pages share. The page that had set the width of a whole test book was a shaken shot — not,
  as first said, a blank page with show-through.
- +025 (白い熊: “3.1.”): the levelling looks for the slope of the text lines among every third
  slope first and then beside the best — 25 tries an area instead of 61; the points of an area are
  gathered without arithmetic for every point. On the PC the slope search takes 42 % less time;
  over the test books it gives the full search's answer in 99 of 100 areas, and no page lost or
  gained print.
- +026 (白い熊: “Do 3.2.”): the starts of the lines beside the fold are no longer taken away. The
  fold itself was found right; the search for hands on a text page took the shaded paper along a
  steeply bent fold for skin and wiped it. It now tells shade from skin by the tint — shade only
  deepens the paper's own — and lets the finger mask of the first pass count only near skin. In the
  shade the cleaning removes what the filter makes of a deep shadow (its blot, the specks around it
  and around a hand, dust). Over the test books 20 right pages of the fourth get their line starts
  back, every thumb is still removed, and the other three books come out as before. Pages made
  earlier change only when they are made again.

#### Stage 5 — the export

- +027 (白い熊: “Do 5.1.”): a book is written out as a PDF.
  - “Export” beside “Shots” on the grid of pages opens the dialog: the book's title, how many pages go in and how many
    are left out, the author (kept with the book), the quality — “As made”, “Good”, “Small”, “Smallest”, kept with the
    book —, a part of the book's densest page of print and of its heaviest colour page as the file will hold them, and
    about how large the file comes. “Choose the directory” opens the system's picker at the directory of the last export;
    the file takes the book's title as its name. Then the progress, page by page, with “Stop”; then “Finished” with the
    file's name, its pages and its size. A stopped or failed export leaves no file.
  - The file is written by the app's own writer (`export/Pdf.kt`, PDF 1.4, straight through to the stream): one picture
    a page, title and author in its description, the direction of reading for a book read from the right. A page of print
    is its black-and-white picture as CCITT Group 4 (`export/G4.kt`) — at “As made” and “Good” point for point what the
    review shows; a colour or grey page is a JPEG: at “As made” the page's own file, untouched, else reduced (75, 60,
    50 %) and pressed anew; print is reduced only at “Small” (80 %) and “Smallest” (65 %). A page is taken to be made at
    300 points an inch, so a book's page comes out near its true size.
  - Pages left out stay out; a book whose shots are not all made says so in the dialog.
  - Checked on the PC: the test books written in every quality; every text page taken out of the file again by poppler
    and by MuPDF is the page point for point (97 of 97 of `test5`, 80 of 80 of `test1`), also a picture 9000 points wide
    with runs past 2560; Ghostscript reads the files without a complaint. 100 pages of `test5`: 9.2, 6.3, 4.4 and 3.4 MB;
    21 colour pages of `test2`: 20.1, 8.3, 4.4 and 2.6 MB; 81 pages of `test1`: 4.7, 3.5, 2.5 and 2.0 MB. Unit tests: the
    fax code of a picture against the checksum of what the two readers took back, the file read back from its end, the
    head of a JPEG, a book's author and quality.
- 白い熊, 2026-12-20, on +026 (the shade beside the fold): “6.2. is good.” Stage 4 is closed with it.
- +028 (白い熊: the export's progress “always runs to cca 25% of its length and then the file is fully exported”): the bar
  of the export shows the pages written as they are, without the glide the bar of the pages has. That glide takes 0.7 s
  and began anew with every page — at many pages a second it never got beyond its slow start. The file itself was whole.
- 白い熊, 2026-12-20, on the export of +027 and +028: “4.1. Good.” Stage 5 is closed with it.

#### After stage 5

- +029 (白い熊: “We should now implement importing a PDF, via opening a file and via sharing to our app from a file
  manager … I have a partially scanned book in PDF, don't want to rescan it all - so import it, add some scanned pages to
  it and then export it again.”): a PDF is taken in as a new book.
  - Three ways in: “Import a PDF” beside “New book” on the list of books (the system's file picker), “Share” from a file
    manager, and “Open with”. The file is read, and the dialog shows its name and its pages, with the title and the author
    the book is to have — taken from the file where it says them, else the file's name. “Import” takes the pages in, one by
    one, with “Stop”; “Finished” opens the new book. A stopped or failed import leaves no book; a PDF under a password and
    a file that is no PDF are told as such.
  - Every page of the PDF is a page of the book, as it is: nothing is looked for in it, flattened or cut. A page that is one
    JPEG is kept as that JPEG, byte for byte; any other page is drawn by the system at the size of the picture it holds
    (300 points an inch where it holds none) — print in two tones stays print, in black and white; a grey or coloured
    picture stays a picture. In the book such a page stands as a shot of its own (marked “Imported page”), so it is moved,
    deleted, or taken again like one, and shots are added before, between and behind (“Add shots after this one”). Cut,
    erase, turns, tones, “As a text page”, “Leave out” work on it; the book's unified size leaves it alone.
  - Checked on the PC: the 100 pages of `test5` put through as pages that came as they are — its 97 pages of print come
    out point for point, its 3 pictures byte for byte, and the book exported again is the first export, byte for byte
    save its title; corrections by hand on such pages (kind, cut, grey); the look into the file on PDFs of five writers
    (the app's own, Pillow, Ghostscript, MuPDF twice). The three camera books come out with the same records as before.
    Not checked off the phone: the drawing of the pages by the system's `PdfRenderer`, the three ways in, the dialog.
- +030 (白い熊, on +029: the book's thumb does not follow a page corrected by hand; “it still runs some page modification
  after import”; “there seems to be progressive degradation” — Test5 exported, taken in as Test6, exported, taken in as
  Test7, exported: 6.56, 5.64, 5.16 MB):
  - The degradation had two causes, both found in the three files. The pictures: the quality “Good” reduced them to 75 %
    of what it was given — at every export again (2360, 1770, 1328, 996 points wide). And the print: the phone's renderer
    does not draw a black-and-white page point for point; 84 of 97 pages of print came back smoothed and set a fraction of
    a point aside, again with every round.
  - A quality is now a bound, in points an inch: “Good” takes pictures down to 225, “Small” print to 240 and pictures to
    180, “Smallest” to 195 and 150; a page made from a shot counts as 300. A page that is at the bound or under it goes in
    as it is. A page out of a PDF keeps how fine it came (`Shot.density`), and with that its size on paper. The dialog
    names the bounds instead of shares.
  - A page of print is no longer drawn when it is taken in: its own picture is read out of the PDF bit for bit (CCITT
    Group 4, `G4.decode`), as a JPEG already was taken byte for byte. The drawing only checks that the picture is the
    page's, and serves pages that are not one picture.
  - The import puts the book together itself: its pages are made before “Finished”, under “Putting the book together…”,
    and the book opens without the dialog of the pages. Nothing was changed there before either — the pages were copied —,
    but it ran after the import and looked like more work on them.
  - The book's face on the list of books is its first page as it stands now, with what was set for it by hand; before, it
    was the first shot's small copy.
  - Checked on the PC with 白い熊's own “Test5.pdf”: the app's reader gives all 97 pages of print as poppler does; taken in
    and written out three times at “Good”, the file stays at 6 562 184 bytes and every picture is the first file's, byte
    for byte; the same at “Small”. Unit tests: the fax code read back (the test picture, pictures of chance, white, black,
    broken data), the bounds of the qualities. Not checked on the phone: that the check of a page against its drawing
    passes there for print (for the JPEGs it did in +029).
- +031 (白い熊, on +030: “the size still keeps decreasing on every export. Has it really been fixed?” — 6.56, 6.45, 6.39,
  6.35 MB; and for the list of books: carrying by holding, a menu on holding):
  - Only in part, as the four files show: the three pictures were the same through all rounds, and 62 of the 97 pages of
    print came back bit for bit. The other 35 failed the check of a page's own picture against the page as the phone draws
    it, and were stored as drawn, as in +029 — the same pages in every round.
  - The cause: the renderer lays a page onto its size in whole points before it applies the scale it is given, and +030
    gave it a scale counted from the true size. A page of 363.84 by 584.88 points so came out smaller by 0.84 and 0.88
    points — up to seven points of the picture at its far corner. Measured on all 35 originals pulled from the phone: as
    drawn they are 3.6 to 5.8 apart from their true pictures (the check allows 3.5), with the cut-off size taken into
    account 0.05 to 1.4. The scale is now counted from the whole points, for the check and for pages that are drawn.
  - The end of an import says how the pages came in: “each exactly as it is in the file”, or how many were drawn anew.
  - The list of books: a book is carried by holding it and takes the place of the book it is let go over; held and let go
    it shows its menu — open, rename, export, move to the top, move to the end, delete. The order is the books' own from
    then on (`projects/order.txt`); a new book comes in on top.
  - Not checked on the phone: the new scale itself — it follows from the measurements above, and the import's own last
    line now shows whether it holds.
- +032 (白い熊, on +031: “4.1. Good.” — the round of import and export keeps its size now; multi-select for the books, and
  deleting the picked pages inside a book):
  - The list of books: “Select” in a book's menu picks it out; while any is picked a tap picks more, a row above the list
    counts them, and the menu and the row offer “Select all”, “Clear the selection” and “Delete the selected”. The warning
    names the books that go. A book whose pages are being made or written out cannot be deleted meanwhile.
  - The grid of pages: picked pages are deleted from the menu (“Delete the selected”) or from the row above the grid; one
    page from its own menu (“Delete”). A page goes with the shot it was made from. Where the facing page of the same shot
    is not picked, the shot must stay: such a page is left out of the book instead, and the warning says how many.
  - “Open with” stays registered, and an import goes on making a new book (白い熊: “4.2. Yes.”).
  - Not checked on the phone.
- +033 (白い熊, on +032, with one page picked on the half-open screen: “the top is huge and no way to see the pages below
  then. This must be implemented differently.”):
  - A selection takes one line now, on the grid of pages, the grid of shots and the list of books alike: “Selected: N”, a
    round ✕ that ends the selection, and “Actions”. Everything that can be done with what is picked is one menu — behind
    “Actions”, and under any page, shot or book that is held: select all, clear the selection; for pages leave out, take in
    again, the two turns (the menu stays open for them), tones, the three kinds, undo the corrections; delete the selected.
  - Not checked on the phone.
