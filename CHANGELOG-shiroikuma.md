# 白い熊 走査 — changelog

## 0.18.0+000 — 2027-01-01

### 白い熊 走査

- 0.18.0+000 (not seen on the device before the build; the share dialog in the form 白い熊 made mandatory for every app on
  2026-12-31):
  - **Our own share dialog in place of the system's sheet**, where the app shares: the recorded diagnostics, in the section
    “Diagnostics” of the UI page. Every app that takes the files is a pill with its own icon; held and moved, a pill finds its
    place, which is kept; held and let go, it shows its menu.
  - **Direct targets**: “Add…”, always the last pill, adds a place inside another app, such as a chat of 白い熊 GNU Jami or a
    paired device of 白い熊 魔法絨毯, and brings hidden apps back. All files go there at once.
  - **Every pill can be edited**: name, icon, colour, and with two switches the frame and the text in that colour; for a direct
    target also where it sends to. A protected contact is shown in the editor first and kept only when it is added there.
  - **The icon of a pill** can be one of 25 glyphs, the icon of any installed app (“App icon…”, a list to search, with 族 for
    白い熊's own apps) or any picture (“Picture…”, its middle square). The last two are kept with the pill, so that they stay
    when the app or the picture is gone.
  - **The colour picker has a field for the colour's number** (`#RRGGBB`) beside its sliders, and keeps its preview in sight; for a
    pill the preview is the pill itself. The colours of the UI page are chosen with the same picker.
  - The section “Share dialog” on the UI page: its colours, and “Reset the arrangement”. Order, hidden apps, direct targets
    and what was changed on a pill travel in Export / Import.
  - **The access to all files is asked for when the app is started** and does not have it (白い熊's rule of 2026-12-31 for every
    app): “Grant” opens Android's page, “Not now” goes on with Android's picker; the next start asks again. A start with a
    PDF from another app does not ask.
  - **Pictures are chosen among tiles**: the file dialog keeps a look of its own for them.
  - **A filter held with a still finger says what it does** instead of being switched: its own tap took the lifting finger first.

## 0.17.0+000 — 2026-12-31

### 白い熊 走査

- 0.17.0+000 (not seen on the device before the build; the search as 白い熊 approved it for every app on 2026-12-31: “I want it
  everywhere - it's important.”):
  - **The file dialog's search looks into every directory below** the open one, no longer only at the names in it. What it
    finds stands by directory, each with its path and count. A file found further down is opened where it lies; a directory
    found is entered with a tap; when saving, a tap on a file takes its name.
  - **Three ways to search**, as pills under the field: by a part of the name; by tags, codes and years behind “ -- ”
    (`sumo -- [227] 2019`, with `a|b` for either and `-a` for without); by a regular expression. Typing “ -- ” goes over to the
    tags by itself; “Name” sets the tags aside, and “Tags” brings them back. “How to search” explains the way in use, with examples to tap.
  - **Help with the tags**: the tags that fit what is being typed, the most used first, and “All tags” with every tag there is.
  - **The filters** over what was found: kinds of file, codes, years, tags, untagged.
  - **Tag list file** in the section “File dialog” of the UI page: the Org file all of 白い熊's apps share, by which “sumo” also
    finds 相撲. It is only read. It travels in Export / Import with the app's settings.
  - Colours of all of it in the same section. The rules by which names are read are those of 白い熊 書類管理
    (`sk/SkTagNames.kt`), taken over unchanged.

## 0.16.0+000 — 2026-12-31

### 白い熊 走査

- 0.16.0+000 (not seen on the device before the build; the file dialog's common form as 白い熊 approved it for every app on
  2026-12-31):
  - **Five looks of the list** in the file dialog: columns, one column, compact (one line an entry), tiles, large tiles. The
    look is remembered apart for saving, opening and choosing a directory. Tiles show pictures and videos as they look and
    packages by their icon; every kind of file has an icon of its own.
  - **The list is tight**, with a thin line between the entries; every entry shows when it was changed, a file its size.
  - **The places** open from the first step of the path: the storages, up to six directories used last, and “Type a path” —
    also behind a long press on the path. The dialog begins where it was used last, unless the place that asks names a
    directory.
  - **A grip at the right edge** of a list that does not fit, to be dragged.
  - The tools over the path are search, order (new: by kind), look and hidden files; each shows by its icon how it stands.
    The buttons for the directory above and for the storages are gone: the path and the places do that. Back closes the
    dialog, no longer going back through the directories.
  - **A file that is there can be replaced** when a book is exported: a tap on it takes its name, and “Save” asks first. The
    old file stays until the new one is whole; a text file beside the PDF is asked for and replaced with it. Where Android's
    picker is used, a name that is taken gets a number, as before.
  - Colours of the tools, of the line between the entries and of the grip in the section “File dialog” of the UI page.

## 0.15.0+000 — 2026-12-31

### 白い熊 走査

- 0.15.0+000 (not seen on the device before the build; 白い熊, 2026-12-31: “Instruct Sōsa to rebuild its file saving and opening
  parts as per the new specifications.”)
  - **The app has its own file dialog**, in the form every sister app takes over: almost the whole screen, with the path,
    the room left on the storage and the list in a box. It saves the book's PDF (the name can be changed there too),
    opens a PDF, a backup or a font file — a tap marks the file, “Open” takes it — and chooses the backup directory and
    the one for the diagnostics. The list can be searched, sorted by name, date or size, and show hidden files.
  - **It needs “Access to all files”**, which the app asks for when the dialog is first needed. Refused, Android's picker
    comes as before, without asking again; the section “File dialog” of the UI page gives the access later, and holds the
    dialog's colours.
  - Directories chosen in Android's picker before go on working. A file is never overwritten: a name that is taken gets
    a number, as before.

## 0.14.1+003 — 2026-12-29

### 白い熊 走査

- 0.14.1+003 (not seen on the device before the build; 白い熊, 2026-12-29: “retake-both-sides should be visible here too.”):
  - **“Retake both pages” stands under the page itself**, right behind “Retake”, on a page of a photographed spread —
    no longer behind “More”, where it stood under the book's heading. On the folded screen the foot of such a page has
    three rows of pills instead of two.
- 0.14.1+002 (not seen on the device before the build; 白い熊, 2026-12-27: “Spárovat s…” in a page's menu):
  - **“Pair with…” in a page's menu in the grid of pages.** The page waits, in a thick frame of the pair's colour, and a
    toast says to tap the page that faces it; a tap on the page right before or after it makes the two a pair — the
    earlier one the left page, in a book read from the right the right one — and a toast names both. A tap on a page
    that is not beside it says that only two pages in a row can face each other, and the page goes on waiting; a tap on
    the waiting page itself, or the way back, leaves it. A page that one of the two faced until then stands alone.
- 0.14.1+001 (not seen on the device before the build; 白い熊, 2026-12-27: “Make the semicolon the default.”, “Replace it
  with a semicolon for the filename.”):
  - **A semicolon stands between title and subtitle in the file's name**, where 0.14.1+000 had a comma:
    `Antická atletika; Zrození sportu (Jean-Manuel Roubineau) -- [06][607][677] (2026) スポーツ.pdf`. It is the default of
    the setting “Between title and subtitle”; a comma that was saved there stays until “Defaults” is pressed.
  - **A colon in the file's name becomes a semicolon**, whatever stands between title and subtitle by the setting — in
    the name that is offered and in one typed into the export's dialog. In 0.14.1+000 a colon in a title became what
    the setting says, and elsewhere a space.
- 0.14.1+000 (not seen on the device before the build; 白い熊, 2026-12-27: the file's name in the library's form; where
  the pairs are seen):
  - **The exported file is offered under a name in the library's form**: title, subtitle, the authors in brackets, behind
    two dashes the library's marks — a part that is always there and the number of the book's language —, the year
    published, the tags with commas between them, as in
    `Antická atletika, Zrození sportu (Jean-Manuel Roubineau) -- [06][607][677] (2026) スポーツ.pdf`. A part the book does
    not have is left out with its brackets; the part that is always there stays. A name too long for a file is shortened
    at the subtitle first, then at the title. The export's dialog shows the name in a field, where it can be changed for
    that one export; the text file beside the PDF has the same name. Before, the name was the title alone.
  - **A book has a subtitle** (“Title, author, tags”). It stands beside the title in the file's name, and behind the
    title and a colon in the title the PDF says of itself.
  - **“Name of the exported file” on the UI page**: the part that is always there (`[06][607]`), what stands between
    title and subtitle (a comma and a space), and the numbers of the languages — Czech 677, English 007, Japanese 227,
    Russian 467, German 107 —, each of which can be changed, removed, and others added. Kept with the app's settings, so
    it travels in Export / Import.
  - **Pages that face each other are joined by a bar at the spine**, in the grid of pages and in the row of small
    pictures under a page: on the right edge of the first page of a pair and the left edge of the second. A left or
    right page that has no other page beside it wears the bar in the warning's colour. The bar's colour is a new role,
    “Pages that face each other: the bar at the spine”.
  - **“Not in a pair: N” above the grid of pages**, where the book has left or right pages: pressed, every page that is in
    no pair gets a bold frame. The grid stays whole — the pages around such a page are what it is judged by.
- 0.14.0+000 (not seen on the device before the build; 白い熊, 2026-12-27: facing pages marked in the PDF, so that a reader
  can show them side by side):
  - **The exported PDF says which pages face each other.** Every page has a side — left, right, or standing alone —, and
    the file carries them as one entry of its description, `/SKSides`, a letter a page (`SLRLR…`). 白い熊 書籍閲覧 reads it
    and, in its two-page view, shows a left page and the right page behind it as one row; a page that stands alone is a
    row of its own. A book in which no page is a left or a right one gets no entry, and a reader pairs it as any other
    file. Nothing else in the file changes.
  - **A PDF of this app's making is taken in with its pages' sides**, so that the book written again is the same file.
  - **Pages can be paired by hand**, for a book photographed page by page or taken in from another PDF, in four ways:
    “Left page / Right page / Alone” for one page (behind “More”, under “In the book”); “Pair as left and right” and
    “Stand alone” for the picked pages (“Actions”); “Pair the pages from here” in a page's menu in the grid, which pairs
    that page and the single pages behind it up to the next photographed spread; and “Pair the single pages” in the
    book's ⋮ menu for the whole book, with “The first page stands alone” for the cover and “Undo the pairing”. Pages are
    put together two by two; one left without a second stands alone, and so does a page wider than high. Photographed
    spreads stay as they are. A page's cell in the grid names its side.
  - A side set by hand stays with its page when the page is taken again, as its kind does.
  - Signing: the gitignored `keystore.properties` now holds the passwords itself, as the fork rules say; no password file
    beside the keystore is read any more.
- 0.13.0+001 (not seen on the device before the build; 白い熊, 2026-12-26):
  - **The list of books counts pages.** A book's row says how many pages it has, and the line above the list how many all
    books have together; until now both counted shots. A shot whose pages are not made yet counts as two pages — one in a
    book of single pages.
  - **The other pages stand under the page shown**, as a row of small pictures that is pushed sideways: the page shown in
    the middle in the frame of its place, each with its number, a blurred or badly read one in a red frame. A tap goes to
    that page. With a filter on, the row holds the pages that pass it. It takes the place of the two arrows and “All
    pages”: the arrow at the head leads back to all pages, a swipe over the page to the next.
  - “Reads badly” and “Blurred” are smaller and stand side by side on the folded screen, which leaves the page more room.

## 0.13.0+000 — 2026-12-26

### 白い熊 走査

- 0.13.0+000 (not seen on the device before the build; 白い熊, 2026-12-26: the app made plainer for someone who does not
  know it):
  - **One page: the picture first.** On the folded screen the page's thirteen pills took the whole height, the picture
    had none, and the way to the next page fell off the screen. A page now shows its place in the book as the heading
    (“Page 9 of 193”), the picture in all the room, and a foot: what is wrong with the page in red, the arrows to the
    page before and after with “All pages” between them, and four pills — “Trim”, “Retake”, “Check the text”, “More”.
  - **Everything else is behind “More”**, a panel that comes up from the foot — by the pill or by a drag —, under
    headings: Picture, Kind of page, Text, Shape and size, In the book, About this page. The two turns are one pill of
    two halves, the kind of page one pill of three. The pills can no longer be carried into an order of one's own.
  - **Pages that read badly and blurred pages are always in sight**: two pills, “Reads badly” first and “Blurred” second,
    bright red and bold while there is such a page, dim otherwise. Above the grid a tap shows only those pages, and a
    second tap all again; on a page's own screen a tap goes to the next such page.
  - **The book's screen**: a pill “Title, author, tags” opens the book's details, and so does a tap on the title, under
    which the author stands. “Process the pages” is gone: “Make the missing pages (shots: 12)” shows only while shots
    are without their pages, and carries the progress while the work runs. “Cut the pages again” has moved into the ⋮
    menu, beside “Make all pages again”. Pages and shots are one switch of two halves, each with its count.
  - **Plainer names**: “Trim” (Cut), “Remove marks” (Erase to paper), “Brightness and contrast” (Tones), “Straighten by
    the corners” (Corners of the book), “Both pages are one picture” and “Split into two pages” (As one page, As two
    pages), “Show the shot” (Shot), “Retake both pages”.
  - Each switch of the ⋮ menu has a line that says what it does. An empty book shows the three steps from the first shot
    to the PDF. The bar of the kinds of page shows only with the filters open, and the line under it says “All pages are
    shown”. A page's cell in the grid names its cut only where it is not the usual one — the label had covered the foot
    of nearly every page.
  - A long press on the ⋮ of a book opens the UI page; the way back leads to the book.

## 0.12.0+001 — 2026-12-24

### 白い熊 走査

- 0.12.0+001 (not seen on the device before the build; 白い熊, 2026-12-24):
  - **The mark of a line is a bar in two tones**: a yellow core with a border in the mark's colour — red for a doubted
    reading, the hand's colour for a line set by hand. The red bar alone was not seen on a red cover. The same bar stands in
    “Review the text”.
- 0.12.0+000 (not seen on the device before the build; 白い熊, 2026-12-24):
  - **A filter for the pages with doubted lines.** “Doubted lines” in the review's filter head shows the pages that have at
    least one line with the mark of a reading the reader was not sure of. It is the list of what is left to look at: a page
    leaves it when its marks are confirmed or its lines corrected.
  - **A reading that is right can be confirmed, and its mark goes.** On the whole screen the label of a picked line that
    carries the mark has a tick beside the pencil. “Text is right” — a pill of the page, and at the lower left in “Review the
    text” — confirms every marked line of the page at once.
  - A confirmation belongs to what the line says: the page stays one that is read, and after its pages are made anew a line
    that reads the same stays confirmed, while one that reads otherwise is marked again. It falls with a retake.
  - “Undo” takes a confirmation back; “Read the text again” throws it away with everything else set by hand.
  - Confirmed lines no longer count towards “Reads badly”.
  - The confirmations travel in Export / Import with the books.

## 0.11.2+000 — 2026-12-24

### 白い熊 走査

- 0.11.2+000 (checked on the PC, not seen on the device before the build; 白い熊, 2026-12-24):
  - **The pages of a book have one size in the PDF.** A page has more or fewer points depending on how large the book stood
    in its shot — the phone held higher or lower —, and every point counted as 1/300 inch: pages of one shape, cut alike,
    came out between 100 and 147 mm wide in “Antická atletika”, between 98 and 196 mm in “Olympijský mýtus”. Each page is
    now as fine as its page stands high against the book's usual page, and comes out at the book's size; no picture is
    changed for it. Pages with a larger block, colour pages and covers keep a size of their own, to the same scale.
  - A page taken again by itself comes out at the book's size again; since 0.9.0+000 it had come out larger wherever it
    showed a strip of the facing page.
  - Nothing is made anew: a book only needs exporting again.

## 0.11.1+000 — 2026-12-24

### 白い熊 走査

- 0.11.1+000 (not seen on the device before the build; 白い熊, 2026-12-24: “This is a big problem.”):
  - **Print at the rim of a page is no longer cleaned away.** Page numbers at the foot, the first letters of a title, the
    starts and ends of lines at the fold were lost on page after page of “Olympijský mýtus” and “Antická atletika”, and
    differently from one making of the same shot to the next. Three things are behind it:
    - **The page's edge is found on the paper, not at the fingertips.** Where a hand holds the page along its foot, the book's
      outline ended at the fingers and the page's lower edge was laid through the last line of print. The outline is now moved
      out to the paper's edge, and the edge follows the paper between and beside the fingers.
    - **Letters that stand in a row are print, wherever they stand.** On the rim of the page's area and beyond it they stay,
      and the area grows to hold them. The table, the shade of the fold, the edges of the pages underneath and the facing
      page's letters are cleaned away as before.
    - **Words beside a thumb stay.** A hand is taken wider than the skin, and with it went the words of the line it holds;
      now only what touches the skin itself goes.
  - **The fold no longer runs slanted across the print.** Where the fold lies in its own shade, the line was at times laid
    from one page into the other: a page came out narrower and slanted, or with the facing page's edge as lines beside its
    print (page 190 of “Olympijský mýtus”).
  - The edges of the pages underneath, told by their shape, are taken out inside the cut as well.
  - Books that are here already are made anew when they are opened, and their text is read again.
  - Not solved: letters that a finger lies on are lost with the finger — the page must be taken again. A single page that is
    taken for a spread (the last page of “Antická atletika”, photographed with the book turned) is still cut in two; its
    corners can be set by hand.
  - Correction to 0.11.0+000: “Lines at the foot of a page that reach the fold are no longer lost” held for two of the three
    pages named there. On page 172 of “Antická atletika” the last line was still lost; it is whole now but for six letters
    under a thumb.

## 0.11.0+000 — 2026-12-24

### 白い熊 走査

- 0.11.0+000 (not seen on the device before the build; 白い熊, 2026-12-24):
  - **The size of a book's pages comes from its usual pages, no longer from its widest.** A page with larger print becomes
    larger by itself and changes no other. Blank, short and narrow pages keep the book's size.
  - **“Use this size for the book”** among a page's pills cuts every text page to the size of that page, as it stands or as
    trimmed by hand; “Automatic size” takes it back. The size belongs to the book and travels with it in a backup.
  - **Pages on tinted paper are recognised** and made as colour pages, where a few pages of a book stand out by their paper.
    Books that are here already are measured once when they are opened, and only such pages are made anew.
  - The edges of the pages underneath are cleaned from blank and nearly empty pages, too.
  - **Lines at the foot of a page that reach the fold are no longer lost.** They were taken for a blot of shade, and the cut went
    through them (three pages of “Antická atletika”). The dash of a page's edge is no longer taken for the page number.

## 0.10.2+000 — 2026-12-23

### 白い熊 走査

- 0.10.2+000 (not seen on the device before the build; 白い熊, 2026-12-23):
  - **The cut leaves the same room on both sides of the print.** A page whose print was a little narrower than the
    book's had all the spare room put on one side.
  - **The edges of the pages underneath no longer count as print**, and are cleaned away beside it. These thin upright
    lines had widened the pages of a whole book. A page whose print is broken, from a blurred shot, is left as it is.
  - A few slanted pages no longer set the width of a long book.
  - Books that are here already are cut anew when they are opened; their pages are not made again.
  - **A kind set by hand — text, colour, grey — stays when the page is taken again.** It fell with the retake, and a page on
    orange paper came back black and white. A cut, a turn and an erased region still fall.
  - “Cut” is now “Trim the page”, and “Outline” is “Book's corners”.

## 0.10.1+000 — 2026-12-23

### 白い熊 走査

- 0.10.1+000 (not seen on the device before the build; 白い熊, 2026-12-23):
  - **Grey pages are recognised.** A page with a drawing in soft shades, a photograph or a shaded table is made with its
    tones and kept in grey; until now it was made a page of print, which left only its darkest edges. A kind set by hand
    still stands. Over 780 pages of the test books two were wrongly taken for grey, both of one shaken shot with a hand on it.
  - Books that are here already are measured when they are opened, and only their grey pages are made anew. A page of
    print with a cut or a text corrected by hand stays one.
  - Grey pages no longer count for the page size of the book.
  - “As a colour page” for several picked pages works on pages the app itself made grey, too.

## 0.10.0+002 — 2026-12-23

### 白い熊 走査

- 0.10.0+002 (not seen on the device before the build; 白い熊, 2026-12-23):
  - **A pill carried back to a place it once had stays there.** The drop was compared with the order the pills had
    when they first stood on the screen, so such a move counted as none and the pills jumped back.
- 0.10.0+001 (not seen on the device before the build; 白い熊, 2026-12-23):
  - **A carried pill pushes the others aside**: while it floats they take the places they will have, gliding there. It
    goes past a pill once its middle has crossed that pill's, and to a row's end when carried beyond its last pill.
    0.10.0+000 showed nothing until the pill was let go.
- 0.10.0+000 (not seen on the device before the build; 白い熊, 2026-12-23):
  - **The pills of a page are put in order by hand**: a pill held and carried is dropped before or behind the pill it
    lands on. The page's tools and its shot's pills are one set; the order is the same for every page and book, is kept
    in the app's preferences and travels in Export / Import. “Previous”, “The shot” and “Next” keep their row.
  - **“Book details” opens from the book's own screen.** In 0.9.0+002 to +004 the item did nothing there: the dialog
    stood inside the branch of “Rename”. From the list of books it was wired rightly.

## 0.9.0+004 — 2026-12-23

### 白い熊 走査

- 0.9.0+004 (not seen on the device before the build; 白い熊, 2026-12-23):
  - **The pages that read badly are read first.** After a remake of a whole book the reading took about eleven minutes
    for 225 pages (the trace of 2026-12-23: 131 shots made in 208 s, then some 20 s a full page, five at a time), and
    the list of pages that read badly filled only as the reading reached each of them.
- 0.9.0+003 (not seen on the device before the build; 白い熊, 2026-12-23):
  - **The page shown stays the same page when the book's pages shift.** A retake of one page puts a shot into the
    book: until its page is made the book has a page fewer, then one more again. The pane held its page by its place,
    and now and then showed the page just taken again, with no frame in the grid.
  - **After a retake the pane goes on to the next page that passes the filter**, where the page taken again has left it.
  - **Pages that a new build makes another way are made anew when the book is opened.** They waited for the first run
    of any kind: after 0.9.0+001 the whole book went into work behind the first retake, and its list of pages that
    read badly was empty meanwhile.
- 0.9.0+002 (not seen on the device before the build; 白い熊, 2026-12-23):
  - **“Book details”** in a book's menu, on the list of books and on the book's own screen: title, author, tags,
    language, published, date, publisher — the fields Calibre keeps. They are written into the exported PDF as Calibre
    reads them (the block of XMP, and the plain title, author and keywords), and read out of a PDF that is taken in.
    Checked with Calibre's own `ebook-meta` on a file of the app's writer, and with the app's reader on a file of
    Calibre's.
  - **A retake leaves the camera at once again**, as a shot goes on at once in ordinary scanning: its page is made and
    read behind it. 0.9.0+000 held the screen until the page was read, 10 to 20 seconds. A page whose shot was taken
    again is no longer among those that read badly, from the moment of the retake.
  - **The retake's heading names the page**: “Retaking page 38 (19R)”, in a size that fits beside the picture.
  - **A page's number stands over the warning's banner** in the grid, at its right; the banner had hidden it.
- 0.9.0+001 (checked on the PC; 白い熊, 2026-12-23):
  - **The last letters of a left page's lines are no longer lost at the fold.** A page that bulges over the fold throws
    its shade short of it; the fold was found in that shade, through the ends of the lines, and where it was found
    beside them the cleaning of the page's rim wiped what lay nearer to the fold than 2 in 100 of the page's width. The
    fold now lies in the band without print between the two pages, away from the print where the band has the room —
    in both passes. On 白い熊's book of 103 shots the fold moved in 26. Every book's pages are made anew when it is
    opened.
  - The price: a right page whose fold moved may show the thin line of the gutter's shade at its inner edge.
- 0.9.0+000 (not seen on the device before the build; 白い熊, 2026-12-23):
  - **A wide margin on one side of every page is gone.** Marks along the fold — specks, the thin line of shade — had
    widened the block of print of a few pages, and the widest page set the size of the whole book. A part of a page
    that stands apart towards the fold now counts as print only where it is wide enough and holds enough ink, and the
    book's width is one that several pages share. On 白い熊's book of 194 text pages the margins went from 0.017 left
    and 0.098 right of the page's height to 0.033 and 0.036.
  - **A picture is not told as blurred.** The blur measure judges print only: a shot that is mostly a drawing, a
    photograph or a cover gets no verdict (“–”). A spread of a grey drawing had been refused at eight takes.
  - **“As one page” on a page of a spread**, and “As two pages” to take it back: two facing pages that are one picture.
  - **“Outline” on a page** leads straight to the outline of its shot, where each corner is carried by itself — for a
    page or a flap that was shot askew.
  - **A retake waits until its page is read.** Where it reads badly the camera stays open and says so; the next press
    takes it again, “Keep it” leaves. (Taken out again in 0.9.0+002.)
  - **One page taken again by itself ends at the fold**: a strip of the facing page in the shot is left out. Its cut
    lines had been read with the page.
  - **Such a page comes out at the book's page size in the PDF**: it counts as finer by as much as it is larger.
  - **The page says when it no longer belongs to the filtered pages** — a retake that reads well now stays in view.
  - **The camera says how many pages the book has**, and under it, smaller, how many shots.

## 0.8.0+001 — 2026-12-23

### 白い熊 走査

- 0.8.0+001 (not seen on the device before the build; 白い熊, 2026-12-23):
  - **A retake that comes out blurred or burnt out says so and waits**, as any shot does: the camera stays open, the
    next press takes it again in the same place, and “Keep it” leaves with the shot as it is. Before, the retake
    closed after its one shot, and a blurred picture took the old one's place unsaid — on a shot's own screen too.
  - **The shot and side under a page's number in the grid** are larger and stand clear of the edge of their box.
- 0.8.0+000 (not seen on the device before the build; 白い熊, 2026-12-23):
  - **A page in the grid of pages says its place in the book**, and under it, smaller, the shot and the side it came
    from (“38” over “22L”).
  - **“Retake” on a page.** For a page of a spread it takes that page alone again: the new shot gives this page, the
    old shot keeps the page beside it, and both originals stay. The new shot may show the spread again — its side is
    taken — or the one page alone. The page keeps its place in the book.
  - **“Retake both L and R pages”** beside it puts one new shot in the place of the old one, as “Retake” on a shot's
    own screen does. A page that is a shot by itself has “Retake” alone.
  - Deleting one of two shots that share a spread this way makes the other one give both its pages again.

## 0.7.1+000 — 2026-12-23

### 白い熊 走査

- 0.7.1+000 (not seen on the device before the build; 白い熊, 2026-12-23):
  - **Sharp pages on coloured, textured paper are no longer told as blurred.** A cover and three flaps of grey print
    on mottled orange paper buzzed at every take and stood as blurred in the review, sharp as they were. The measure
    of the print's edges took the paper's level from the brightest point near the print — on such paper a speck far
    above the paper itself. It now takes the brightest spot of five points a side. Over the test books the sharp
    shots come to 0.35 and above, the blurred ones stay at 0.29 and under; the limit stays at 0.32, and so does what
    is set for it on the UI page.
  - **The shots already in a book are measured anew** when the book is opened, so that their marks follow the new
    measure.
  - **A swipe on the whole screen turns the page again.** A swipe that took longer than a hold was taken for a hold
    on the page (“Add a line here”) and did nothing.

## 0.7.0+001 — 2026-12-21

### 白い熊 走査

- 0.7.0+001 (not seen on the device before the build; 白い熊, 2026-12-21):
  - **The end of an import names the books**, by title: those added, and those that are here already and were left
    as they are.
  - **A book that is already here can come in as a copy.** The panel has the switch “Import books that are already
    here as copies”, off unless switched on: such a book then comes in beside the one here, with “(from the backup)”
    in its title, and nothing on the phone is overwritten. Renaming a book does not make room for the one in the
    backup — a book is told by its id, not by its title.
- 0.7.0+000 (not seen on the device before the build; 白い熊, 2026-12-21):
  - **A book's row says how much room its data take**, and the line above the list of books what all of them take
    together. The colour is the new role “Book: size of its data”.
  - **The books travel in Export / Import**, as two new parts beside the settings, each shown with its size: “The
    books” — the shots, their small copies, what was set by hand, corrected text, the order of the list — and “The
    books' pages as made and the text read”, which only goes together with the first; a book taken in without it has
    its pages made again. An import only adds books: one that is there already is left as it is, and the end says how
    many were added and how many left. While a backup with books runs, the panel says how far it has come and keeps
    the screen on; none is started while a book is in work.
  - The part of the settings also carries the switches of the diagnostics, and its name says what it holds (capture,
    export, text review, diagnostics switches).

## 0.6.0+001 — 2026-12-21

### 白い熊 走査

- 0.6.0+001 (not seen on the device before the build): “Undo” is a pill that says so, at the lower right of the page on
  the whole screen and of the text in “Review the text” (白い熊, 2026-12-21) — no longer a round arrow at the top.
- 0.6.0+000 (seen by 白い熊 on the device: Czech, “Undo” and “Reads badly” work; 2026-12-21):
  - **Czech.** The whole app is translated into Czech (573 strings), and Czech is offered in the app's own choice of
    language. From now on every string gets its Czech with its Japanese.
  - **“Undo” for a page's text.** A round button on the whole screen and in “Review the text”, shown while there is
    something to take back: the last thing done by hand — a line corrected, taken out, added or fitted — is undone, step
    by step, as far back as the app was started. With the box open it first gives up what the box says. “Read the
    text again” still throws everything away at once.
  - **A page that reads badly is marked.** Where the reader doubted 40 in 100 of a page's lines or more, the page says
    “Reads badly” in the grid, is framed like a page of a blurred shot, and the filter head has “Reads badly” among its
    marks. It was meant as a warning for a page that stood up steeply in its shot; measured over the test books, the
    book's outline does not tell such a page from any other, but its reading does (ordinary pages 5 to 16 in 100,
    the bad ones 44 to 63). It comes with the reading, so it cannot vibrate at the shot.
  - **A page number or a running head is read apart from the columns**: where it stands above or below all of a page's
    columns it is read before or after them, not at the end of the column it stands under. Checked on the PC over 61
    pages of the test books: 54 keep their order, in 7 a page number moved to its place.

## 0.5.1+003 — 2026-12-21

### 白い熊 走査

- 0.5.1+003 (not seen on the device before the build): **what was read is told by light and shade.** In 0.5.1+002 the
  frames were yellow lines on white paper and poorly seen (白い熊, 2026-12-21). While a line is picked, a veil now lies
  over the page except where a line was read: the lines stand white, and whatever the reader missed is print on grey;
  a line taken out lies under the veil. The picked line's frame and its rings are yellow edged in black. The faint
  frames of the other lines are gone.
- 0.5.1+002 (not seen on the device before the build; 白い熊, 2026-12-21), the lines on the whole screen:
  - **A tap on a line picks it** and no longer opens the box: its frame is shown, what was read of it stands in a label
    above it — beside it where it runs downwards —, and the frames of all the page's lines are shown faint, so that a
    missing line and a wrong reading are seen without the keyboard. A line set by hand keeps its own colour. A pencil at
    the end of the label opens the box for correcting. A tap beside the lines lets go.
  - **A line the reader missed is added by holding a finger on its place**: a menu offers “Add a line here”, and the
    app puts the frame there itself — as high as the page's lines, as long as the lines above and below it; a column
    where the page's lines run downwards — and opens the box. Left empty, the line is gone again.
  - **A picked line is fitted to its print by a ring at each end**: carried, that end moves — the line becomes longer,
    shorter, or leans. A line is not carried as a whole, and the reading order is not changed by hand.
  - **“As read” in “Review the text”**: while a line says something else than was read, a small pill over its beginning
    — beside its top where it runs downwards — puts back what was read.
  - A line added or fitted counts as corrected by hand: kept with the page's given text, and gone only with a retake
    or “Read the text again”.
- 0.5.1+000 and 0.5.1+001 (delivered, superseded): “Add a line” as a pill and a round button, the frame drawn with a
  drag; rings and dragging on the open box. In +000 neither rings nor line moved — on the whole screen the pull-up of
  the pills took every drag up or down first; it now rests while a line is picked or open.

## 0.5.0+004 — 2026-12-20

### 白い熊 走査

- 0.5.0+004: **in “Review the text” what is tapped is what opens.** In 0.5.0+003 a tap on the first line still opened
  the second (白い熊, 2026-12-20). Every line in sight is now a place of its own that takes the tap, laid exactly where
  the line is drawn, in both halves; the line is no longer worked out from where on the half the tap fell.
- 0.5.0+003 (not seen on the device before the build):
  - **A tap opens the line it fell on.** In 0.5.0+002 a tap on the first line opened the third (白い熊, 2026-12-20): the
    window had no rule for the keyboard, so the system pushed the whole screen up by itself, over the app's own making
    room, and the taps fell two lines off. The window is now resized for the keyboard (`adjustResize`) and nothing else.
  - **The arrows lead from line to line** in “Review the text”: up and down where the lines run along; left to the next
    column and right to the one before where they run downwards. What the line says is kept on the way.
- 0.5.0+002: in “Review the text” a line is corrected where it stands in the text (白い熊, 2026-12-20: “we should edit
  directly in the bottom window”): the tapped line becomes a field at its own place and size, without the box and its
  pills. A tap elsewhere or the keyboard's own end keeps it; a line emptied is taken out. On the whole screen the box
  over the line stays.

## 0.5.0+001 — 2026-12-20

### 白い熊 走査

- 0.0.1+000 (the first build after the release; 白い熊 chose the step 0.0.1):
  - **The black camera picture has a cause, and it is taken away.** 白い熊 left the black picture on the screen, and the
    camera service was read while it lasted: the phone's rear camera “0” is three lenses under one name, and had gone
    over to the ultra-wide, its macro lens, when something came nearer than the main lens can focus (the focus ran to its
    nearest point at 16:15:40). From there the app got black frames, 30 a second — which is why the watch for frames that
    stop never fired —, and the phone did not go back. The shot taken then is black, and its EXIF says 1.95 mm where the
    shot before says 5.75. The app now opens the main lens as a camera of its own (the phone's “2”), which has nothing
    to go over to. Where that does not start or gives no frame, the camera of all lenses is bound after all; a frame
    through another lens then has it bound again, and no shot is taken meanwhile.
  - **A shot in which no book was found can be deleted in the grid of pages**: it has “Select” and “Delete” in its menu,
    can be picked by a tap like a page, and goes with “Delete the selected”. Before, its menu had only “Open” (白い熊: the
    black shot “can't be deleted now”).
  - On the phone the main lens does open by itself: the trace of the next session says “camera 2 (the main lens by itself),
    focal length 5.75 mm”. Whether the picture now stays through a whole shoot is 白い熊's to say.
- 0.0.1+001:
  - **A burnt-out shot is told at once, and the exposure is measured again.** The exposure is held from about a second
    after the camera opens — in 白い熊's “English” on the dark cover (1/25 s, ISO 721) —, and every white page after it
    was burnt out: 82 to 84 in 100 of the paper at the limit in red and green, the paper yellow, the print olive and
    thinned, the book a book of colour pages. Every shot's middle is now measured behind the shutter
    (`Sharpness.burnt`); with 30 in 100 or more at the limit (good shots stay under 15) the phone vibrates twice as for a
    blurred shot, the next press takes the shot again (“Too bright — the next press takes it again”; “Keep it” leaves
    it), the exposure is measured anew at once, and the trace gets a line. Not checked on the phone.
  - **A book of plain print is no longer taken for a book of colour pages because of its cover's flap.** In 白い熊's
    “Japanese vertical” the purple flap of the jacket lay under every right page, inside the book's outline: 3 in 100
    of each right page were coloured, and the middle page of the book came to 13 in 1000, over the limit of 10 — so every
    page was made as a colour page. What a book is, is now told by the colour within its pages: what lies in a page's
    rim alone does not count, nor do single coloured points. The four test books and the two new ones come out right
    on the PC (the cookbook stays a book of colour pages). A book made before this stays what it was.
- Built with 0.1.0+000 (written before it):
  - **A page that stands up no longer loses its upper corner.** In 白い熊's second “English” the left page of shot 10
    stood up steeply, and the network left its upper left corner out of the book. The outline still came right, from
    the long edges, but the page's own top edge followed the cut: the running head and the first two lines were gone,
    the third cut through. Where the mask stays far from a corner of its outline (more than 8 in 100 of the diagonal;
    ordinary shots stay under 7), the paper around the mask is now added, as it already was for an outline far from a
    rectangle. On the PC the lines are back; the four other shots of the test books it touches come out as before.
    Books made before are made anew for it (`Pipeline.FOUND_BY` 4) — which also lets “Japanese vertical” be told as
    print.
- 0.1.0+001 — the text of the pages is read (stage 6, first part). (0.1.0+000 is the same build with the `INTERNET`
  permission that ONNX Runtime's manifest brings along; it was not delivered. +001 takes the permission and the
  library's telemetry provider out.)
  - **Every page's text is read in the app, behind the making of the pages**: while the camera is open on one thread
    of low priority, giving way to every new shot; after the cut, with the camera closed, five pages at a time. The
    book is whole meanwhile — it can be looked at, corrected and exported; a correction or a new shot interrupts the
    reading, which goes on afterwards where it was. The progress says “Reading the text: page n of m”.
  - **Japanese, English, Czech, German and Russian, told by the page itself**: a page of kana and kanji is read as
    Japanese (columns or rows, furigana left out, in reading order); on any other page every line is read as Latin
    and as Cyrillic script and kept as what it is, so that a page with a Russian and a German column is read as both.
  - **The language can be set by hand**: for the book (its menu, “Language of the text”), for one page (“Language”
    under the page) and for the picked pages (“Language” in the selection's menu) — “Automatic” for the book, “As the
    book” for a page, one of the five languages, or “No text” for what is not to be read.
  - Under a page stands what was read of it: its language and the number of its lines.
  - What is read is kept beside the page's whole picture (`work/<shot>_<side>.text.json`: the lines with their place,
    their text and how sure it is). **It is not in the exported PDF yet** — that is the next build.
  - The models are in the package (149 MB: PP-OCRv6 small, PP-OCRv5 East Slavic, NDLOCR-Lite's three recognisers),
    run by ONNX Runtime 1.32.0. No network: the app still has no `INTERNET` permission.
  - A page standing up steeply no longer loses its upper lines: where the book's outline is believed but the mask
    lost a corner, the paper around it is added (`Spread.away`). Books made before are made anew when they are next
    processed.
  - In the source, not yet used: `Pdf` can lay a page's text over its picture, not drawn.
- 0.1.0+002 — the reading measured. On the phone 0.1.0+001 read a page of English in 47 s on its thread (five at a
  time: 9 s a page), ten times the PC's time.
  - Cyrillic script is looked for in a page's ten longest lines; a page that shows none is read the Latin way alone,
    instead of every line both ways.
  - With the capture's trace on, every page's reading writes its steps (finding the lines, telling the script,
    cutting out, reading) with the processor's time and the core; a book of twelve pages or more is read a quarter
    each with one, two, three and five pages at a time.
  - A page is German or Czech only where the marked letters are a fair share of its text: two “ö” in names had made
    an English page German.
  - What was read before is read anew (`Texts.READ_BY`).
- 0.1.0+003 — the reading measured again. In 0.1.0+002 a page took 15 s alone, and 30 to 45 s each with two to five at a
  time: more pages at a time gained nothing.
  - One page is read at a time.
  - A line is read the Cyrillic way only where its Latin reading is unsure or made of marks and spaces; the sample of ten
    lines is gone. The short Russian captions on German pages are back.
  - With the capture's trace on, a book of twelve pages or more is read in three parts: ONNX Runtime with four threads
    of its own, its XNNPACK engine, and five pages at a time at an ordinary priority.
- 0.1.0+004 — 0.1.0+003 fell while reading: a SIGSEGV inside ONNX Runtime's XNNPACK engine, at the first line read with
  it (with the trace on, in a book of twelve pages or more). The engine is no longer used.
  - A page is read with four threads of ONNX Runtime's own: 8 s a page in 0.1.0+003, against 12 s with one.
  - With the trace on, a book of twelve pages or more is read in three parts: that way; five pages at a time at an
    ordinary priority; two pages at a time with four threads each.
- 0.1.0+005 — lighter reading, measured. 0.1.0+004 showed five pages at a time at an ordinary priority to be the
  fastest way (6.5 s a page of text); that is how a book is read now.
  - The lines are found on a smaller picture (1120 points instead of 1600): half the time of that step, the errors
    of the checked pages within their noise.
  - With the capture's trace on, a book of twelve pages or more is read in two halves: with the Latin recogniser as it
    is, and with its convolutions in 8 bit (`ocr/latin8.onnx`, made by `.scratch/ocr/light.py`: 1.7 times as fast on
    the PC, 25 wrong characters where the other has 19 over three checked pages).
- 0.2.0+000 — the text goes into the export (stage 6, second part):
  - **The PDF carries the text of its pages**, laid over each page's picture and not drawn: it can be searched and
    copied in a reader, and the pictures in the file are what they were. Switch “Text in the PDF, to search and copy”
    in the export's dialog, on unless switched off.
  - **The text as a file beside the PDF** (`<title>.txt`, UTF-8), switch “Text as a file beside it”, off unless
    switched on: the lines put together into paragraphs, a word broken at a line's end joined, a paragraph carried
    over the end of a page, page numbers and running heads left out, furigana left out, Japanese joined without spaces.
  - The lines lie where the page's picture went: the fine turn by hand, the cut, the quarter turns. A line the cut
    leaves out, or that lies in a region made paper, is not in the text.
  - The dialog says how many pages have no text read yet; they go into the file without text.
  - The Latin recogniser with its convolutions in 8 bit is the one in the package (白い熊, 2026-12-20), the full one is
    gone: 4.4 s a page of text on the phone instead of 6.2, 25 wrong characters instead of 19 over three checked
    pages, the package 21 MB smaller than 0.1.0+005. The measuring in halves is gone.
- 0.5.0+001: in “Review the text” a page of lines that run downwards has its two halves side by side, the text on
  the left and the page on the right (白い熊, 2026-12-20), the bar between them carried sideways. The sheet is as
  high as the space there, begins at its right edge and is moved sideways.
- 0.5.0+000 (the screens not seen before the build):
  - **The page keeps its size when the keyboard comes** (白い熊, 2026-12-20: “it should keep the zoom, just move the
    visible part above the keyboard when necessary”): the picture is moved up as far as the open line needs, no
    further, and comes back when the box closes. 0.4.0+001 and +002 drew the page smaller over the keyboard.
  - **“Review the text”** (白い熊, 2026-12-20), a pill under a page: the page above, what was read of it below, with a
    bar between them that is carried up and down (a thin line with a handle, as 白い熊 Jami has it; its place is kept).
    The text below is laid out as the page is — every line where its print lies, as high as its print and drawn out
    to its length, vertical lines with their letters one under the other —, so the two halves are one sheet: a finger
    on either moves and enlarges both. No keyboard until a line is tapped, in either half; then it is corrected in its
    box, and with the keyboard closed the reading goes on. “Previous” and “Next” at the foot lead through the book
    without leaving the review; the pill between them, with the page's number, ends it.
- 0.4.0+002: a line is opened only on the whole screen — beside the grid a tap on the page, wherever it falls,
  gives the page the whole screen (白い熊, 2026-12-20); “Remove the line” is red; “OK” beside it closes the box.
- 0.4.0+001 (the screen not seen before the build):
  - **The text is corrected on the page itself** (白い熊, 2026-12-20, over 0.4.0+000: “it's very hard to see, we lose
    orientation”): no tool of its own any more. A tap on a line of the page opens it in a box of the theme's colours
    above the line — beside a line that runs downwards —, with the line framed; a tap on another line goes there, a tap
    elsewhere, the way back, a swipe to the next page or the keyboard's “Done” keeps what the box says. The page stays
    whole and can be enlarged as ever. In the box: “As read”, and “Remove the line” / “Put the line back”. A short bar
    before a line marks what the reader doubted (red) and what was set by hand (blue). “Read the text again” is a pill
    under the page, shown where the page has text set by hand or come with a PDF.
- 0.4.0+000 (the screen not seen before the build):
  - **The text of a page can be corrected, in a list of its lines** — each line's strip of the page over what it says
    (“Text” under a page). 白い熊 found it hard to see and to keep one's place in; the next build drops the list.
    What stays from it: a corrected page is kept as given text — never read over, it goes into the PDF and the text
    file as corrected, follows a new cut or turn, and falls only with a retake of its shot —, a line can be put back to
    what was read or taken out of the text, and “Read again” throws the corrections away, behind a warning.
- 0.3.0+000:
  - **A PDF of this app's making is taken in with its text** (白い熊, 2026-12-20: “export, import, export — should save
    identical”). The lines laid over each page are read out of the file and kept as the page's given text (`texts/` in
    the book); such a page is not read again, and the export writes its text back. The writer now works every line out
    from its numbers as they stand in the file — size in hundredths of a point, direction in hundredths of a degree —,
    so a file written, taken in and written again in the same quality is the same file to the last byte: checked with
    白い熊's “English” and “Japanese vertical” in all four qualities, and three times round. A file of 0.2.0+000 comes
    back with its lines within 0.07 points of where they were, and is the same from then on. The import's end says how
    many pages came with their text. Text of other programs' PDFs is not taken.
  - **A page keeps its size on paper from the first round**: its height follows the shape of the picture that goes
    into the file. A reduced colour page came back 0.08 points lower once (the cover of “English”).
  - A book whose text is still to be read is read when it is opened. In 0.2.0+000 the reading began only with
    “Process the pages”: after the install nothing was read anew, and 白い熊's export came without text and with an
    empty text file (2026-12-20).
  - A running head is left out of the text file when it stands at the top of two pages, not three.
  - **A shot counts as blurred below 32 hundredths, not 25** (the setting's default on the UI page): in four books
    from the phone exactly one shot each lay between 25 and 32 — the soft ones 白い熊 saw —, and none between 31 and 34.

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
