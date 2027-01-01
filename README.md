<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_foreground.png" width="120" alt="白い熊 走査 icon" />

# 白い熊 走査

**A fast book scanner for Android, in black and yellow: click, click, click — two facing pages per shot, and a PDF at the end.**

The pages are made behind the shots while the next ones are taken: found, flattened, split, levelled and cut — and their text is read, on the phone itself.

**📥 Latest release: [`0.18.0+000`](https://github.com/ShiroiKuma0/shiroikuma-sosa/releases/latest)** — [all releases »](https://github.com/ShiroiKuma0/shiroikuma-sosa/releases)

</div>

---

Made for photographing a bought book page by page and reading it as a PDF afterwards. This is
not a fork: the app is written from scratch, in Kotlin and Jetpack Compose, with the camera
through CameraX. Finding the paper in a shot is the work of
[FairScan](https://github.com/pynicolas/FairScan)'s segmentation network, which the app carries
with it.

## What it does

- **A shutter that never waits.** A press hands the shot on and is free again; writing,
  measuring and everything later run behind it. An arrow on the screen says where the top of the
  page is — a phone held flat over a book does not know.
- **A blurred shot is told at once.** The phone vibrates twice, and the next press takes that
  shot again, before the page is turned.
- **The pages make themselves.** Behind every shot the book is found, the spread laid flat and
  split at the fold, the lines of text levelled, and each page cut down to its print — the text
  pages of a book all to one size. Thumbs that hold the book open are taken away. Print becomes
  black and white, pictures stay in colour or grey.
- **The originals are never altered.** Every shot stays as the camera gave it until it is
  deleted by hand; everything later works on copies and on values that can be set anew.
- **A review that can be narrowed.** The pages in a grid, with a filter for the blurred ones,
  the ones corrected by hand and the ones left out; on a wide screen the page stands beside the
  grid.
- **Corrections by hand, where the automatics miss.** The cut with a magnifier, a fine turn,
  regions erased to paper, quarter turns, the weight of the print, the tones of a picture, text
  or colour or grey — for one page, or for all the selected ones at once. The book's outline in
  a shot can be set by hand too.
- **A PDF of pictures, written by the app's own writer.** Print goes in black and white as fax
  (CCITT Group 4) — nothing of it is lost; pictures as JPEG. Four qualities, each a bound in
  dots per inch, with the size of the file told before it is written. A book read from the
  right says so in the file.
- **A PDF taken in as a book.** A book scanned in part need not be scanned again: import the
  PDF — from the app, by sharing or by opening it —, add shots, export it again. The pages come
  in as the very pictures they are in the file, so a round of export and import loses nothing.
- **The text is read on the phone.** Behind the making of the pages their text is read, by
  models the app carries: Latin script (English, Czech, German and more), Cyrillic, and
  Japanese, vertical too. A page says itself which script it is; a tag on a book or a page
  corrects it.
- **A PDF that can be searched.** The text lies over each page of the PDF, not drawn, where
  its print is; it can also be written as a text file beside it, in paragraphs.
- **A round of export and import loses nothing — the text neither.** A PDF of this app's
  making comes back in with its text, and written again it is the same file.
- **See what was read, on the page itself.** Tap a line and its reading stands above it, while
  a veil lies over everything the reader did not read — a missed line is print on grey. A
  pencil opens the line for correcting; a finger held on a missed line adds it; rings at a
  line's ends fit its frame to the print. “Check the text” puts the page and its text side by side,
  one sheet under one zoom, with a bar between them to carry — above and below for lines that
  run along, left and right for Japanese that runs downwards. There a line is corrected where
  it stands in the text, the arrow keys lead from line to line, and “As read” puts a reading
  back. “Undo” takes back what was done to a page's text, step by step.
- **One page of a spread, taken again by itself.** “Retake” on a page takes that page alone —
  as the spread again or as the single page — and the other page of the old shot stays. The
  camera closes at once behind a sharp shot and the review goes on to the next page to mend.
- **Only print is judged for blur.** A grey drawing or mottled paper does not ask for a retake.
- **Grey pages are recognised.** A drawing in soft shades, a photograph or a shaded table among
  pages of print keeps its tones, in grey, without a word from you; the pages of print stay black
  and white.
- **The fold keeps off the print.** A page that bulges over the gutter keeps the last letters
  of its lines, and marks in the gutter do not widen a book's pages.
- **Print at the rim of a page stays.** A page number at the foot, the first letters of a title,
  the last line above the fingers that hold the book, the words beside a thumb: letters that
  stand in a row are print wherever they stand, and the page reaches out to hold them. The
  page's edge is found on the paper, not at the fingertips.
- **A book's pages take the size of its usual pages.** A few wide ones no longer give the whole
  book wide margins; a page with a larger block grows by itself. “Use this size for the book”
  on any page sets the size by hand.
- **One size on paper.** In the PDF every page of a book has the book's size, however high the
  phone was held over each shot; no picture is scaled for it.
- **Pages on tinted paper keep their colour**, where a few pages of a book stand out by their
  paper.
- **A book's details travel in its PDF.** Title, author, tags, language, published, date and
  publisher, as Calibre keeps them: written into the exported file, read out of one taken in.
- **Facing pages stay facing.** The PDF says which pages lie opposite each other in the open
  book, so that a reader — 白い熊 書籍閲覧 does — can show a left and a right page as one row
  and a cover or a plate by itself. Spreads that were photographed are pairs already; single
  pages are paired by hand: one page, a page with the page beside it, the picked pages, from a
  page on, or the whole book. In the grid a bar at the spine joins the two pages of a pair, and
  “Not in a pair” frames the others.
- **A file name in the form of your library.** The export offers a name put together from the
  book's details — title, subtitle, authors, marks of your own with a number for the language,
  the year, the tags — and shows it in a field to change. What the marks are and which number a
  language has is set on the UI page.
- **A page shows its picture first.** Under it only what is needed most — the arrows to the
  page before and after, “All pages”, “Trim”, “Retake”, “Check the text” — and everything else
  behind “More”, a panel under plain headings that comes up from the foot.
- **What needs a look is always in sight.** “Reads badly” and “Blurred” stand above the pages,
  bright red while there is such a page: a tap shows only those, or goes on to the next one.
- **Buttons that say what they do.** “Make the missing pages” shows only while shots wait for
  their pages, and says how many; “Title, author, tags” opens the book's details; every switch
  of a book's menu has a line of explanation, and an empty book shows the three steps to a PDF.
- **A list of the lines to look at.** A line the reader was not sure of carries a mark; the filter
  “Doubted lines” shows the pages that have one. A reading that is right is confirmed with a tick
  — or the whole page with “Text is right” — and the page leaves the list.
- **A page that reads badly says so.** Where the reader doubted much of a page, the page is
  marked in the review and can be filtered for — a page that stood up steeply, a soft one, a
  glare.
- **The camera tells what went wrong.** A blurred shot and a burnt-out one both vibrate twice
  and are taken again with the next press.
- **The books move with you.** Export / Import carries the settings and, ticked apart, the
  books themselves — the shots with everything set by hand, and the pages as made — in one
  file, to another phone or back after a new install. An import never overwrites a book: one
  that is there already is left alone, or comes in beside it as a copy. Every book says how
  much room it takes.
- **A file dialog of its own.** Saving a book, opening a PDF or a backup, choosing a directory: one
  dialog over almost the whole screen, with five looks from columns to large tiles, the places
  used last, and a question before a file is replaced. It needs the access to all files, which
  the app asks for at the start; refused, Android's picker does the work.
- **A search that goes all the way down.** It looks into every directory below the open one: by a
  part of the name, by tags, codes and years (`sumo -- [227] 2019`), or by a regular expression —
  with the tags offered while you type, and filters over what was found.
- **A share dialog of its own** for the recorded diagnostics: every app a pill, in the order you
  carry them into, with direct targets such as one chat, and a name, icon and colour of your
  choice for each.
- **Nothing leaves the phone by itself.** The app has no network permission; the models are inside it.
- **Black and yellow, and every colour and measure adjustable** on the app's UI page. English,
  Japanese and Czech.

[`CHANGELOG-shiroikuma.md`](CHANGELOG-shiroikuma.md) says what every build brought.

## Built with

[FairScan](https://github.com/pynicolas/FairScan)'s image processing and segmentation model
(GPL-3.0-or-later), [OpenCV](https://opencv.org), [ONNX Runtime](https://github.com/microsoft/onnxruntime), the text models of
[PaddleOCR](https://github.com/PaddlePaddle/PaddleOCR) and of the National Diet Library's
[NDLOCR-Lite](https://github.com/ndl-lab/ndlocr-lite), AndroidX CameraX and Jetpack Compose — the
details are in [`licenses/NOTICE.txt`](licenses/NOTICE.txt). The app is under the GNU General
Public License, version 3 or later.

## Building

```bash
git clone https://github.com/ShiroiKuma0/shiroikuma-sosa.git
cd shiroikuma-sosa
./gradlew assembleDebug
```

JDK 21 and the Android SDK are needed. A release build (`./gradlew assembleRelease`) is signed
with a keystore of your own, named in a `keystore.properties` beside `gradle.properties` — see
the head of `app/build.gradle.kts`.
