package shiroikuma.sosa.sk

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import shiroikuma.sosa.R

/** The sections of the UI page a role, a measure or a font is set in. */
enum class SkGroup { FOUNDATION, TEXT, BUTTONS, SWITCHES, DIALOGS, MENUS, LISTS, BARS, TOASTS, BOOKS, CAPTURE, SHOTS, FILTERS, FILES, SHARE, SECTION_ICONS }

/**
 * The role table. The two primaries and the colours that carry a meaning are written in [Sk], once,
 * and nowhere else in the app: everything the app draws reads a role.
 */
enum class SkRole(val key: String, val group: SkGroup, val default: Int, @StringRes val label: Int) {
    // Foundation
    ACCENT("accent", SkGroup.FOUNDATION, Sk.YELLOW, R.string.sk_role_accent),
    GROUND("ground", SkGroup.FOUNDATION, Sk.BLACK, R.string.sk_role_ground),
    SELECTED_GROUND("selected_ground", SkGroup.FOUNDATION, Sk.SELECTED, R.string.sk_role_selected_ground),
    SELECTED_TEXT("selected_text", SkGroup.FOUNDATION, Sk.YELLOW, R.string.sk_role_selected_text),
    WARNING("warning", SkGroup.FOUNDATION, Sk.RED, R.string.sk_role_warning),
    PROGRESS("progress", SkGroup.FOUNDATION, Sk.YELLOW, R.string.sk_role_progress),

    // Text
    TEXT_HEADING("text_heading", SkGroup.TEXT, Sk.YELLOW, R.string.sk_role_text_heading),
    TEXT_BODY("text_body", SkGroup.TEXT, Sk.YELLOW, R.string.sk_role_text_body),
    TEXT_NOTE("text_note", SkGroup.TEXT, Sk.DIM_GOLD, R.string.sk_role_text_note),
    TEXT_UNSET("text_unset", SkGroup.TEXT, Sk.RED, R.string.sk_role_text_unset),
    FIELD_FRAME("field_frame", SkGroup.TEXT, Sk.YELLOW, R.string.sk_role_field_frame),
    FIELD_TEXT("field_text", SkGroup.TEXT, Sk.YELLOW, R.string.sk_role_field_text),
    FIELD_CURSOR("field_cursor", SkGroup.TEXT, Sk.YELLOW, R.string.sk_role_field_cursor),
    SELECTION_HANDLE("selection_handle", SkGroup.TEXT, Sk.YELLOW, R.string.sk_role_selection_handle),

    // Buttons
    PILL_FRAME("pill_frame", SkGroup.BUTTONS, Sk.YELLOW, R.string.sk_role_pill_frame),
    PILL_TEXT("pill_text", SkGroup.BUTTONS, Sk.YELLOW, R.string.sk_role_pill_text),
    PILL_GROUND("pill_ground", SkGroup.BUTTONS, Sk.BLACK, R.string.sk_role_pill_ground),
    PILL_DESTRUCTIVE("pill_destructive", SkGroup.BUTTONS, Sk.RED, R.string.sk_role_pill_destructive),
    ICON_BUTTON("icon_button", SkGroup.BUTTONS, Sk.YELLOW, R.string.sk_role_icon_button),

    // Switches and selection marks
    SWITCH_ON("switch_on", SkGroup.SWITCHES, Sk.YELLOW, R.string.sk_role_switch_on),
    SWITCH_OFF("switch_off", SkGroup.SWITCHES, Sk.SWITCH_OFF, R.string.sk_role_switch_off),
    MARK_ON("mark_on", SkGroup.SWITCHES, Sk.YELLOW, R.string.sk_role_mark_on),
    MARK_OFF("mark_off", SkGroup.SWITCHES, Sk.SWITCH_OFF, R.string.sk_role_mark_off),
    CHIP_ON("chip_on", SkGroup.SWITCHES, Sk.YELLOW, R.string.sk_role_chip_on),
    CHIP_OFF("chip_off", SkGroup.SWITCHES, Sk.SWITCH_OFF, R.string.sk_role_chip_off),
    CHIP_GROUND("chip_ground", SkGroup.SWITCHES, Sk.BLACK, R.string.sk_role_chip_ground),
    SLIDER_ACTIVE("slider_active", SkGroup.SWITCHES, Sk.YELLOW, R.string.sk_role_slider_active),
    SLIDER_TRACK("slider_track", SkGroup.SWITCHES, Sk.SWITCH_OFF, R.string.sk_role_slider_track),

    // Dialogs
    DIALOG_GROUND("dialog_ground", SkGroup.DIALOGS, Sk.BLACK, R.string.sk_role_dialog_ground),
    DIALOG_FRAME("dialog_frame", SkGroup.DIALOGS, Sk.YELLOW, R.string.sk_role_dialog_frame),
    DIALOG_TITLE("dialog_title", SkGroup.DIALOGS, Sk.YELLOW, R.string.sk_role_dialog_title),
    DIALOG_TEXT("dialog_text", SkGroup.DIALOGS, Sk.YELLOW, R.string.sk_role_dialog_text),

    // Menus
    MENU_GROUND("menu_ground", SkGroup.MENUS, Sk.BLACK, R.string.sk_role_menu_ground),
    MENU_FRAME("menu_frame", SkGroup.MENUS, Sk.YELLOW, R.string.sk_role_menu_frame),
    MENU_LABEL("menu_label", SkGroup.MENUS, Sk.YELLOW, R.string.sk_role_menu_label),
    MENU_DIVIDER("menu_divider", SkGroup.MENUS, Sk.DARK_ACCENT, R.string.sk_role_menu_divider),
    ICON_VIEW("icon_view", SkGroup.MENUS, Sk.YELLOW, R.string.sk_role_icon_view),
    ICON_CALL("icon_call", SkGroup.MENUS, Sk.GREEN, R.string.sk_role_icon_call),
    ICON_MESSAGE("icon_message", SkGroup.MENUS, Sk.HEAVY_BLUE, R.string.sk_role_icon_message),
    ICON_CONTACT("icon_contact", SkGroup.MENUS, Sk.LIGHT_BLUE, R.string.sk_role_icon_contact),
    ICON_SHARE("icon_share", SkGroup.MENUS, Sk.ORANGE, R.string.sk_role_icon_share),
    ICON_BLOCK("icon_block", SkGroup.MENUS, Sk.ROSE, R.string.sk_role_icon_block),
    ICON_DELETE("icon_delete", SkGroup.MENUS, Sk.RED, R.string.sk_role_icon_delete),

    // Lists, cards and the page's own lines
    CARD_GROUND("card_ground", SkGroup.LISTS, Sk.BLACK, R.string.sk_role_card_ground),
    CARD_FRAME("card_frame", SkGroup.LISTS, Sk.YELLOW, R.string.sk_role_card_frame),
    LIST_PRIMARY("list_primary", SkGroup.LISTS, Sk.YELLOW, R.string.sk_role_list_primary),
    LIST_SECONDARY("list_secondary", SkGroup.LISTS, Sk.DIM_GOLD, R.string.sk_role_list_secondary),
    LIST_DIVIDER("list_divider", SkGroup.LISTS, Sk.DARK_ACCENT, R.string.sk_role_list_divider),
    ROW_RULE("row_rule", SkGroup.LISTS, Sk.DIM_GOLD, R.string.sk_role_row_rule),
    CHIP_FRAME("chip_frame", SkGroup.LISTS, Sk.YELLOW, R.string.sk_role_chip_frame),
    CHIP_TEXT("chip_text", SkGroup.LISTS, Sk.YELLOW, R.string.sk_role_chip_text),

    // Bars: the system's two, and the title bar of a page
    BAR_STATUS("bar_status", SkGroup.BARS, Sk.BLACK, R.string.sk_role_bar_status),
    BAR_NAVIGATION("bar_navigation", SkGroup.BARS, Sk.BLACK, R.string.sk_role_bar_navigation),
    BAR_TOP_GROUND("bar_top_ground", SkGroup.BARS, Sk.BLACK, R.string.sk_role_bar_top_ground),
    BAR_TOP_TITLE("bar_top_title", SkGroup.BARS, Sk.YELLOW, R.string.sk_role_bar_top_title),

    // Toasts
    TOAST_GROUND("toast_ground", SkGroup.TOASTS, Sk.BLACK, R.string.sk_role_toast_ground),
    TOAST_FRAME("toast_frame", SkGroup.TOASTS, Sk.YELLOW, R.string.sk_role_toast_frame),
    TOAST_TEXT("toast_text", SkGroup.TOASTS, Sk.YELLOW, R.string.sk_role_toast_text),

    // ---- The app's own surfaces. A new surface gets its group in SkGroup, its roles here and its
    // ---- section on the UI page in the same change.

    // The list of books and a book's own screen: each icon in the colour of what it stands for
    BOOK_UI_ICON("book_ui_icon", SkGroup.BOOKS, Sk.ORANGE, R.string.sk_role_book_ui_icon),
    BOOK_NEW_ICON("book_new_icon", SkGroup.BOOKS, Sk.GREEN, R.string.sk_role_book_new_icon),
    BOOK_ICON("book_icon", SkGroup.BOOKS, Sk.HEAVY_BLUE, R.string.sk_role_book_icon),
    BOOK_COVER_FRAME("book_cover_frame", SkGroup.BOOKS, Sk.HEAVY_BLUE, R.string.sk_role_book_cover_frame),
    BOOK_DATE("book_date", SkGroup.BOOKS, Sk.LIGHT_BLUE, R.string.sk_role_book_date),
    BOOK_SHOTS("book_shots", SkGroup.BOOKS, Sk.GREEN, R.string.sk_role_book_shots),
    BOOK_BLURRED("book_blurred", SkGroup.BOOKS, Sk.RED, R.string.sk_role_book_blurred),
    BOOK_SIZE("book_size", SkGroup.BOOKS, Sk.VIOLET, R.string.sk_role_book_size),
    BOOK_CAPTURE_ICON("book_capture_icon", SkGroup.BOOKS, Sk.GREEN, R.string.sk_role_book_capture_icon),

    // The capture screen
    CAPTURE_ARROW("capture_arrow", SkGroup.CAPTURE, Sk.YELLOW, R.string.sk_role_capture_arrow),
    CAPTURE_SHUTTER_FRAME("capture_shutter_frame", SkGroup.CAPTURE, Sk.YELLOW, R.string.sk_role_capture_shutter_frame),
    CAPTURE_SHUTTER_GROUND("capture_shutter_ground", SkGroup.CAPTURE, Sk.BLACK, R.string.sk_role_capture_shutter_ground),
    CAPTURE_SHUTTER_BUSY("capture_shutter_busy", SkGroup.CAPTURE, Sk.SWITCH_OFF, R.string.sk_role_capture_shutter_busy),
    CAPTURE_TEXT("capture_text", SkGroup.CAPTURE, Sk.YELLOW, R.string.sk_role_capture_text),
    CAPTURE_FOCUSED("capture_focused", SkGroup.CAPTURE, Sk.GREEN, R.string.sk_role_capture_focused),
    CAPTURE_SEARCHING("capture_searching", SkGroup.CAPTURE, Sk.ORANGE, R.string.sk_role_capture_searching),
    CAPTURE_PREVIEW_FRAME("capture_preview_frame", SkGroup.CAPTURE, Sk.DARK_ACCENT, R.string.sk_role_capture_preview_frame),

    // The grid of shots and the single shot
    SHOT_FRAME("shot_frame", SkGroup.SHOTS, Sk.DARK_ACCENT, R.string.sk_role_shot_frame),
    SHOT_NUMBER("shot_number", SkGroup.SHOTS, Sk.YELLOW, R.string.sk_role_shot_number),
    SHOT_SHARP("shot_sharp", SkGroup.SHOTS, Sk.GREEN, R.string.sk_role_shot_sharp),
    SHOT_BLURRED("shot_blurred", SkGroup.SHOTS, Sk.RED, R.string.sk_role_shot_blurred),
    SHOT_GROUND("shot_ground", SkGroup.SHOTS, Sk.BLACK, R.string.sk_role_shot_ground),
    // The review: the marks of a page, and the frame of the cut that is set by hand
    PAGE_HAND("page_hand", SkGroup.SHOTS, Sk.LIGHT_BLUE, R.string.sk_role_page_hand),
    PAGE_OUT("page_out", SkGroup.SHOTS, Sk.ORANGE, R.string.sk_role_page_out),
    PAGE_AT("page_at", SkGroup.SHOTS, Sk.YELLOW, R.string.sk_role_page_at),
    PAGE_PAIR("page_pair", SkGroup.SHOTS, Sk.VIOLET, R.string.sk_role_page_pair),
    CUT_FRAME("cut_frame", SkGroup.SHOTS, Sk.YELLOW, R.string.sk_role_cut_frame),
    CUT_CASING("cut_casing", SkGroup.SHOTS, Sk.BLACK, R.string.sk_role_cut_casing),
    CUT_SHADE("cut_shade", SkGroup.SHOTS, Sk.BLACK, R.string.sk_role_cut_shade),

    // Filters: the head of a list that is narrowed, and the kinds of page the review tells apart
    FILTER_ON("filter_on", SkGroup.FILTERS, Sk.YELLOW, R.string.sk_role_filter_on),
    FILTER_OFF("filter_off", SkGroup.FILTERS, Sk.DARK_ACCENT, R.string.sk_role_filter_off),
    FILTER_GLOW("filter_glow", SkGroup.FILTERS, Sk.YELLOW, R.string.sk_role_filter_glow),
    FILTER_BADGE("filter_badge", SkGroup.FILTERS, Sk.YELLOW, R.string.sk_role_filter_badge),
    FILTER_COUNT("filter_count", SkGroup.FILTERS, Sk.YELLOW, R.string.sk_role_filter_count),
    KIND_USUAL("kind_usual", SkGroup.FILTERS, Sk.GREEN, R.string.sk_role_kind_usual),
    KIND_SHORT("kind_short", SkGroup.FILTERS, Sk.CYAN, R.string.sk_role_kind_short),
    KIND_EMPTY("kind_empty", SkGroup.FILTERS, Sk.VIOLET, R.string.sk_role_kind_empty),
    KIND_COLOUR("kind_colour", SkGroup.FILTERS, Sk.ORANGE, R.string.sk_role_kind_colour),
    KIND_TIGHT("kind_tight", SkGroup.FILTERS, Sk.ROSE, R.string.sk_role_kind_tight),
    KIND_WHOLE("kind_whole", SkGroup.FILTERS, Sk.HEAVY_BLUE, R.string.sk_role_kind_whole),
    KIND_HAND("kind_hand", SkGroup.FILTERS, Sk.LIGHT_BLUE, R.string.sk_role_kind_hand),
    KIND_NONE("kind_none", SkGroup.FILTERS, Sk.RED, R.string.sk_role_kind_none),

    // The file dialog: what it is open for, the directories, and the files that cannot be taken
    FILE_SURROUND("file_surround", SkGroup.FILES, Sk.SURROUND, R.string.sk_role_file_surround),
    FILE_SAVE("file_save", SkGroup.FILES, Sk.ORANGE, R.string.sk_role_file_save),
    FILE_OPEN("file_open", SkGroup.FILES, Sk.LIGHT_BLUE, R.string.sk_role_file_open),
    FILE_DIRECTORY("file_directory", SkGroup.FILES, Sk.HEAVY_BLUE, R.string.sk_role_file_directory),
    FILE_NAME("file_name", SkGroup.FILES, Sk.LIGHT_BLUE, R.string.sk_role_file_name),
    FILE_BOX_FRAME("file_box_frame", SkGroup.FILES, Sk.DARK_ACCENT, R.string.sk_role_file_box_frame),
    FILE_MARK("file_mark", SkGroup.FILES, Sk.YELLOW, R.string.sk_role_file_mark),
    FILE_BACK("file_back", SkGroup.FILES, Sk.SWITCH_OFF, R.string.sk_role_file_back),
    FILE_TOOL("file_tool", SkGroup.FILES, Sk.YELLOW, R.string.sk_role_file_tool),
    FILE_ROW_LINE("file_row_line", SkGroup.FILES, Sk.ROW_LINE, R.string.sk_role_file_row_line),
    FILE_GRIP("file_grip", SkGroup.FILES, Sk.YELLOW, R.string.sk_role_file_grip),
    SEARCH_NAME("search_name", SkGroup.FILES, Sk.ROSE, R.string.sk_role_search_name),
    SEARCH_TAGS("search_tags", SkGroup.FILES, Sk.LIGHT_BLUE, R.string.sk_role_search_tags),
    SEARCH_REGEX("search_regex", SkGroup.FILES, Sk.ORANGE, R.string.sk_role_search_regex),
    SEARCH_HOW("search_how", SkGroup.FILES, Sk.HEAVY_BLUE, R.string.sk_role_search_how),
    FOUND_KINDS("found_kinds", SkGroup.FILES, Sk.HEAVY_BLUE, R.string.sk_role_found_kinds),
    FOUND_CODES("found_codes", SkGroup.FILES, Sk.YELLOW, R.string.sk_role_found_codes),
    FOUND_YEARS("found_years", SkGroup.FILES, Sk.ORANGE, R.string.sk_role_found_years),
    FOUND_DIRECTORIES("found_directories", SkGroup.FILES, Sk.WHITE, R.string.sk_role_found_directories),
    FOUND_PICTURES("found_pictures", SkGroup.FILES, Sk.LIGHT_BLUE, R.string.sk_role_found_pictures),
    FOUND_VIDEOS("found_videos", SkGroup.FILES, Sk.ROSE, R.string.sk_role_found_videos),
    FOUND_AUDIO("found_audio", SkGroup.FILES, Sk.ORANGE, R.string.sk_role_found_audio),
    FOUND_DOCUMENTS("found_documents", SkGroup.FILES, Sk.YELLOW, R.string.sk_role_found_documents),
    FOUND_ARCHIVES("found_archives", SkGroup.FILES, Sk.SWITCH_OFF, R.string.sk_role_found_archives),
    FOUND_APPS("found_apps", SkGroup.FILES, Sk.RED, R.string.sk_role_found_apps),
    FOUND_OTHER("found_other", SkGroup.FILES, Sk.GREY, R.string.sk_role_found_other),

    // Section icons: what kind of thing a section of the page is
    SHARE_GRIP("share_grip", SkGroup.SHARE, Sk.YELLOW, R.string.sk_role_share_grip),
    SHARE_LINE("share_line", SkGroup.SHARE, Sk.DARK_ACCENT, R.string.sk_role_share_line),
    SHARE_TILE("share_tile", SkGroup.SHARE, Sk.DARK_ACCENT, R.string.sk_role_share_tile),
    SHARE_CAUTION("share_caution", SkGroup.SHARE, Sk.ORANGE, R.string.sk_role_share_caution),
    COUNT_TEXT("count_text", SkGroup.SHARE, Sk.DIM_GOLD, R.string.sk_role_count_text),
    COUNT_GROUND("count_ground", SkGroup.SHARE, Sk.BLACK, R.string.sk_role_count_ground),

    SEC_BASE("sec_base", SkGroup.SECTION_ICONS, Sk.YELLOW, R.string.sk_role_sec_base),
    SEC_CONTROLS("sec_controls", SkGroup.SECTION_ICONS, Sk.GREEN, R.string.sk_role_sec_controls),
    SEC_WORDS("sec_words", SkGroup.SECTION_ICONS, Sk.LIGHT_BLUE, R.string.sk_role_sec_words),
    SEC_FRAME("sec_frame", SkGroup.SECTION_ICONS, Sk.HEAVY_BLUE, R.string.sk_role_sec_frame),
    SEC_REACH("sec_reach", SkGroup.SECTION_ICONS, Sk.ORANGE, R.string.sk_role_sec_reach),
    SEC_WARN("sec_warn", SkGroup.SECTION_ICONS, Sk.RED, R.string.sk_role_sec_warn),
    SEC_FLASH("sec_flash", SkGroup.SECTION_ICONS, Sk.ROSE, R.string.sk_role_sec_flash),
}

/** How a measure is counted and shown. */
enum class SkUnit { DP_HUNDREDTHS, DP, SP, PERCENT, WEIGHT, MS }

/** Every measure the page sets with a slider. Frame widths go down to 0. */
enum class SkSize(val key: String, val group: SkGroup, val default: Int, val min: Int, val max: Int, val step: Int, val unit: SkUnit, @StringRes val label: Int) {
    TEXT_SCALE("text_scale", SkGroup.TEXT, 100, 70, 160, 5, SkUnit.PERCENT, R.string.sk_size_text_scale),
    TEXT_WEIGHT("text_weight", SkGroup.TEXT, 400, 100, 900, 100, SkUnit.WEIGHT, R.string.sk_size_text_weight),
    HEADING_SIZE("heading_size", SkGroup.TEXT, 20, 12, 36, 1, SkUnit.SP, R.string.sk_size_heading_size),
    HEADING_WEIGHT("heading_weight", SkGroup.TEXT, 700, 100, 900, 100, SkUnit.WEIGHT, R.string.sk_size_heading_weight),
    LABEL_SIZE("label_size", SkGroup.TEXT, 16, 10, 28, 1, SkUnit.SP, R.string.sk_size_label_size),
    NOTE_SIZE("note_size", SkGroup.TEXT, 13, 8, 24, 1, SkUnit.SP, R.string.sk_size_note_size),

    PILL_MAIN("pill_main", SkGroup.BUTTONS, 300, 0, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_pill_main),
    PILL_REGULAR("pill_regular", SkGroup.BUTTONS, 125, 0, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_pill_regular),
    PILL_ROUNDNESS("pill_roundness", SkGroup.BUTTONS, 100, 0, 100, 5, SkUnit.PERCENT, R.string.sk_size_pill_roundness),

    SWITCH_OUTLINE("switch_outline", SkGroup.SWITCHES, 200, 0, 600, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_switch_outline),

    DIALOG_FRAME("dialog_frame_width", SkGroup.DIALOGS, 125, 0, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_dialog_frame),
    DIALOG_RADIUS("dialog_radius", SkGroup.DIALOGS, 20, 0, 40, 1, SkUnit.DP, R.string.sk_size_dialog_radius),

    MENU_FRAME("menu_frame_width", SkGroup.MENUS, 125, 0, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_menu_frame),

    CARD_FRAME("card_frame_width", SkGroup.LISTS, 125, 0, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_card_frame),
    CARD_RADIUS("card_radius", SkGroup.LISTS, 20, 0, 40, 1, SkUnit.DP, R.string.sk_size_card_radius),
    DIVIDER("divider_width", SkGroup.LISTS, 100, 0, 400, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_divider),
    INDENT("indent", SkGroup.LISTS, 28, 8, 56, 2, SkUnit.DP, R.string.sk_size_indent),
    ROW_PADDING("row_padding", SkGroup.LISTS, 2, 0, 16, 1, SkUnit.DP, R.string.sk_size_row_padding),
    GROUP_SPACING("group_spacing", SkGroup.LISTS, 14, 0, 40, 1, SkUnit.DP, R.string.sk_size_group_spacing),

    TOAST_FRAME("toast_frame_width", SkGroup.TOASTS, 125, 0, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_toast_frame),

    // Capture: how long the shutter waits for the continuous autofocus before it shoots anyway, and
    // below which share of a project's middle sharpness a shot counts as blurred.
    FOCUS_WAIT("focus_wait", SkGroup.CAPTURE, 600, 0, 2000, 50, SkUnit.MS, R.string.sk_size_focus_wait),
    CAPTURE_ARROW_SIZE("capture_arrow_size", SkGroup.CAPTURE, 40, 24, 96, 4, SkUnit.DP, R.string.sk_size_capture_arrow),
    BLUR_EDGE("blur_edge", SkGroup.SHOTS, 32, 15, 40, 1, SkUnit.WEIGHT, R.string.sk_size_blur_edge),
    BLUR_SHARE("blur_share", SkGroup.SHOTS, 50, 10, 90, 5, SkUnit.PERCENT, R.string.sk_size_blur_share),
    SHOT_CELL("shot_cell", SkGroup.SHOTS, 104, 64, 200, 4, SkUnit.DP, R.string.sk_size_shot_cell),

    // Filters
    FILTER_ON_FRAME("filter_on_frame", SkGroup.FILTERS, 300, 50, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_filter_on_frame),
    FILTER_OFF_FRAME("filter_off_frame", SkGroup.FILTERS, 125, 50, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_filter_off_frame),
    FILTER_GLOW("filter_glow", SkGroup.FILTERS, 100, 0, 200, 10, SkUnit.PERCENT, R.string.sk_size_filter_glow),
    FILTER_BAR("filter_bar", SkGroup.FILTERS, 6, 2, 24, 1, SkUnit.DP, R.string.sk_size_filter_bar),
    FILTER_BAR_CHOSEN("filter_bar_chosen", SkGroup.FILTERS, 10, 2, 24, 1, SkUnit.DP, R.string.sk_size_filter_bar_chosen),
    FILTER_DIM("filter_dim", SkGroup.FILTERS, 38, 10, 100, 2, SkUnit.PERCENT, R.string.sk_size_filter_dim),
    FILTER_BADGE("filter_badge", SkGroup.FILTERS, 18, 12, 32, 1, SkUnit.DP, R.string.sk_size_filter_badge),
    FILTER_CHIP("filter_chip", SkGroup.FILTERS, 34, 24, 56, 1, SkUnit.DP, R.string.sk_size_filter_chip),

}

/** The settable fonts. A value is an id of [SkFonts]. */
enum class SkFont(val key: String, @StringRes val label: Int, val default: String = SkFonts.SYSTEM) {
    TEXT("text", R.string.sk_font_text),
    HEADING("heading", R.string.sk_font_heading),
}

/** The values written once: the two primaries, and the colours that carry a meaning. */
object Sk {
    const val YELLOW = 0xFFFFFF00.toInt()
    const val WHITE = 0xFFFFFFFF.toInt()
    const val GREY = 0xFF9E9E9E.toInt()
    const val BLACK = 0xFF000000.toInt()
    const val SURROUND = 0xB3000000.toInt()
    const val DIM_GOLD = 0xFFC8C800.toInt()
    const val DARK_ACCENT = 0xFFB3B300.toInt()
    const val SWITCH_OFF = 0xFF8C8C00.toInt()
    const val SELECTED = 0xFF333300.toInt()
    const val RED = 0xFFFF0000.toInt()
    const val GREEN = 0xFF00A550.toInt()
    const val LIGHT_BLUE = 0xFF00B0FF.toInt()
    const val HEAVY_BLUE = 0xFF0066FF.toInt()
    const val ORANGE = 0xFFFF8000.toInt()
    const val ROSE = 0xFFFF3D7F.toInt()
    const val FAINT = 0xFF1C1C00.toInt()
    /** The accent mixed 30 in 100 into the ground. */
    const val ROW_LINE = 0xFF4D4D00.toInt()
    const val OLIVE = 0xFF5C5C00.toInt()
    const val CYAN = 0xFF00B8D4.toInt()
    const val VIOLET = 0xFF966EE6.toInt()
}

/**
 * The store behind the UI page: every role, measure and font, the page's own arrangement and the
 * app's language, in one preferences file ("shiroikuma_ui"), mirrored into Compose state so that
 * a change is drawn at once.
 */
object SkUi {
    const val PREFS = "shiroikuma_ui"

    /** The app's own state — the focus mode, the lamp — lives in a file of its own. */
    const val APP_PREFS = "shiroikuma_sosa"

    private const val RECENT = "recent_colors"
    private const val ORDER = "section_order"
    private const val OPEN = "sections_open"
    const val LANGUAGE = "app_language"
    private const val EXPORT_DIR = "export_dir"
    private const val FILTERS = "filter_layout"
    private const val DIAG_KEEP_DAYS = "diag_keep_days"
    private const val FILES_REFUSED = "files_refused"
    private const val RECENT_MAX = 12

    /** The share dialog ([SkShareTargets]): the order of its pills, the hidden ones, the direct targets, what was changed on a pill. */
    const val SHARE_ORDER = "share_order"
    const val SHARE_HIDDEN = "share_hidden"
    const val SHARE_LINKS = "share_links"
    const val SHARE_EDITS = "share_edits"
    private val TEXTS = setOf(SHARE_ORDER, SHARE_HIDDEN, SHARE_LINKS, SHARE_EDITS)

    /** The longest the diagnostics are kept for when a limit is set; 0 keeps everything. */
    const val DIAG_KEEP_MAX = 90

    private var prefs: SharedPreferences? = null
    private val colors = mutableStateMapOf<SkRole, Int>()
    private val sizes = mutableStateMapOf<SkSize, Int>()
    private val fonts = mutableStateMapOf<SkFont, String>()

    /** Bumped by every change: what a theme built from the roles is remembered against. */
    var revision by mutableIntStateOf(0)
        private set

    /** Bumped when a font file is imported or removed. */
    var fontRevision by mutableIntStateOf(0)
        private set

    var recentColors by mutableStateOf<List<Int>>(emptyList())
        private set
    var sectionOrder by mutableStateOf<List<String>>(emptyList())
        private set
    var openSections by mutableStateOf<Set<String>>(emptySet())
        private set

    /** Per screen with filters: their order, the pinned ones, and how the fold-under stands ([FilterLayout]). */
    var filterLayout by mutableStateOf("")
        private set

    /** The backup directory, as a path or as the tree address Android's picker gave ([SkFiles]); empty while none is set. */
    var exportDir by mutableStateOf("")
        private set

    /** For how many days recorded diagnostics are kept; 0 keeps everything. */
    var diagKeepDays by mutableIntStateOf(0)
        private set

    private val texts = mutableStateMapOf<String, String>()

    /** One of the [TEXTS]; empty while it is not set. */
    fun text(key: String): String = texts[key].orEmpty()

    fun storeText(key: String, value: String) = storeTexts(mapOf(key to value))

    /** Several that belong together, in one write. */
    fun storeTexts(all: Map<String, String>) {
        texts.putAll(all)
        prefs?.edit()?.also { e -> all.forEach { (k, v) -> e.putString(k, v) } }?.apply()
    }

    fun storeExportDir(tree: String) {
        exportDir = tree
        prefs?.edit()?.putString(EXPORT_DIR, tree)?.apply()
    }

    /** Whether the access to all files was refused: Android's picker then comes without a question. A thing of this install, never in a backup. */
    var filesRefused by mutableStateOf(false)
        private set

    fun storeFilesRefused(refused: Boolean) {
        filesRefused = refused
        prefs?.edit()?.putBoolean(FILES_REFUSED, refused)?.apply()
    }

    fun storeDiagKeepDays(days: Int) {
        val v = days.coerceIn(0, DIAG_KEEP_MAX)
        diagKeepDays = v
        prefs?.edit()?.putInt(DIAG_KEEP_DAYS, v)?.apply()
    }

    /** Safe to call from anywhere, any number of times; the roles answer with their defaults before it. */
    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        load()
    }

    private fun load() {
        val p = prefs ?: return
        colors.clear(); sizes.clear(); fonts.clear()
        SkRole.entries.forEach { r -> if (p.contains("c_${r.key}")) colors[r] = p.getInt("c_${r.key}", r.default) }
        SkSize.entries.forEach { s -> if (p.contains("s_${s.key}")) sizes[s] = p.getInt("s_${s.key}", s.default).coerceIn(s.min, s.max) }
        SkFont.entries.forEach { f -> p.getString("f_${f.key}", null)?.let { fonts[f] = it } }
        recentColors = csv(p.getString(RECENT, "")).mapNotNull { it.toLongOrNull(16)?.toInt() }
        sectionOrder = csv(p.getString(ORDER, ""))
        openSections = csv(p.getString(OPEN, "")).toSet()
        exportDir = p.getString(EXPORT_DIR, "").orEmpty()
        filterLayout = p.getString(FILTERS, "").orEmpty()
        filesRefused = p.getBoolean(FILES_REFUSED, false)
        diagKeepDays = p.getInt(DIAG_KEEP_DAYS, 0).coerceIn(0, DIAG_KEEP_MAX)
        texts.clear()
        TEXTS.forEach { k -> p.getString(k, null)?.let { texts[k] = it } }
        revision++
    }

    private fun csv(s: String?): List<String> = s.orEmpty().split(',').filter { it.isNotBlank() }

    fun argb(role: SkRole): Int = colors[role] ?: role.default
    fun color(role: SkRole): Color = Color(argb(role))
    fun isSet(role: SkRole): Boolean = role in colors

    fun setColor(role: SkRole, argb: Int) {
        colors[role] = argb
        prefs?.edit()?.putInt("c_${role.key}", argb)?.apply()
        revision++
    }

    fun resetColor(role: SkRole) {
        colors.remove(role)
        prefs?.edit()?.remove("c_${role.key}")?.apply()
        revision++
    }

    fun resetAllColors() {
        val e = prefs?.edit()
        SkRole.entries.forEach { e?.remove("c_${it.key}") }
        e?.apply()
        colors.clear()
        revision++
    }

    fun size(size: SkSize): Int = sizes[size] ?: size.default

    /** [size] in dp, for the measures counted in dp or hundredths of one. */
    fun dp(size: SkSize): Dp = if (size.unit == SkUnit.DP_HUNDREDTHS) (size(size) / 100f).dp else size(size).dp

    fun setSize(size: SkSize, value: Int) {
        val v = value.coerceIn(size.min, size.max)
        sizes[size] = v
        prefs?.edit()?.putInt("s_${size.key}", v)?.apply()
        revision++
    }

    fun resetSize(size: SkSize) {
        sizes.remove(size)
        prefs?.edit()?.remove("s_${size.key}")?.apply()
        revision++
    }

    fun font(font: SkFont): String = fonts[font] ?: font.default

    fun setFont(font: SkFont, id: String) {
        fonts[font] = id
        prefs?.edit()?.putString("f_${font.key}", id)?.apply()
        revision++
    }

    fun fontsChanged() { fontRevision++; revision++ }

    /** Remembers [argb] as the colour chosen last: the one-tap boxes above the sliders. */
    fun rememberColor(argb: Int) {
        val next = (listOf(argb) + recentColors.filter { it != argb }).take(RECENT_MAX)
        recentColors = next
        prefs?.edit()?.putString(RECENT, next.joinToString(",") { Integer.toHexString(it) })?.apply()
    }

    fun storeSectionOrder(order: List<String>) {
        sectionOrder = order
        prefs?.edit()?.putString(ORDER, order.joinToString(","))?.apply()
    }

    fun storeFilterLayout(encoded: String) {
        filterLayout = encoded
        prefs?.edit()?.putString(FILTERS, encoded)?.apply()
    }

    fun resetFilterLayout() {
        filterLayout = ""
        prefs?.edit()?.remove(FILTERS)?.apply()
    }

    fun resetSectionOrder() {
        sectionOrder = emptyList()
        prefs?.edit()?.remove(ORDER)?.apply()
    }

    fun setSectionOpen(key: String, open: Boolean) {
        val next = if (open) openSections + key else openSections - key
        openSections = next
        prefs?.edit()?.putString(OPEN, next.joinToString(","))?.apply()
    }

    var language: String
        get() = prefs?.getString(LANGUAGE, "").orEmpty()
        set(v) { prefs?.edit()?.putString(LANGUAGE, v)?.commit() }

    /** Everything back to what a new install shows; the app's language stays. */
    fun resetEverything() {
        val p = prefs ?: return
        val language = language
        // The backup directory stays too: it is a grant of this install, not a look.
        p.edit().clear().putString(LANGUAGE, language).putString(EXPORT_DIR, exportDir).commit()
        load()
    }

    /** The whole page as JSON, for the export. */
    fun toJson(): JSONObject = JSONObject().apply {
        val p = prefs ?: return@apply
        // The backup directory is a grant of this install and means nothing on another.
        p.all.forEach { (k, v) -> if (k != EXPORT_DIR && (v is Int || v is String)) put(k, v) }
    }

    /**
     * Takes a page exported by [toJson]. A file is not trusted: only the keys this build knows are
     * read, each with the type it is stored with.
     */
    fun fromJson(json: JSONObject) {
        val p = prefs ?: return
        val e = p.edit()
        SkRole.entries.forEach { r -> "c_${r.key}".let { k -> if (json.has(k)) (json.opt(k) as? Number)?.let { e.putInt(k, it.toInt()) } else e.remove(k) } }
        SkSize.entries.forEach { s -> "s_${s.key}".let { k -> if (json.has(k)) (json.opt(k) as? Number)?.let { e.putInt(k, it.toInt().coerceIn(s.min, s.max)) } else e.remove(k) } }
        SkFont.entries.forEach { f -> "f_${f.key}".let { k -> (json.opt(k) as? String)?.let { e.putString(k, it) } ?: e.remove(k) } }
        DIAG_KEEP_DAYS.let { k -> (json.opt(k) as? Number)?.let { e.putInt(k, it.toInt().coerceIn(0, DIAG_KEEP_MAX)) } ?: e.remove(k) }
        (listOf(RECENT, ORDER, OPEN, LANGUAGE, FILTERS) + TEXTS).forEach { k -> (json.opt(k) as? String)?.let { e.putString(k, it) } }
        e.commit()
        load()
    }
}
