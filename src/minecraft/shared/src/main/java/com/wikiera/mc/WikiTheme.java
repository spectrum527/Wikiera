package com.wikiera.mc;

/**
 * Industrial Blueprint / Engineering Manual palette and atlas UV constants
 * aligned strictly with the Wikiera GUI texture UV specification.
 */
public final class WikiTheme {

    // --- Core Palette (Industrial Slate + Blueprint Cyan + Technical Paper) ---
    public static final int BACKDROP_DIM = 0xB8080D14;
    public static final int FRAME_BG = 0xFF1A222E;
    public static final int FRAME_BORDER = 0xFF334155;
    public static final int TOPBAR_BG = 0xFF131A24;
    public static final int TOPBAR_DIVIDER = 0xFF283548;

    public static final int SIDEBAR_BG = 0xFF141B26;
    public static final int SIDEBAR_ROW_HOVER = 0xFF1F2B3D;
    public static final int SIDEBAR_ROW_ACTIVE = 0xFF1B344A;
    public static final int SIDEBAR_TEXT = 0xFFD2DCE8;
    public static final int SIDEBAR_TEXT_MUTED = 0xFF8899AD;
    public static final int SIDEBAR_TEXT_ACTIVE = 0xFF7DD3FC;

    public static final int CONTENT_BG = 0xFFF4F6FA;
    public static final int CONTENT_CARD_BG = 0xFFE9EEF5;
    public static final int CONTENT_CARD_BORDER = 0xFFC4D0DF;
    public static final int CONTENT_TEXT = 0xFF1E293B;
    public static final int CONTENT_TEXT_MUTED = 0xFF526277;
    public static final int CONTENT_HEADING = 0xFF0F172A;
    public static final int CONTENT_DIVIDER = 0xFFCBD5E1;

    public static final int ACCENT_DEFAULT = 0xFF38BDF8;
    public static final int LINK_COLOR = 0xFF0284C7;
    public static final int LINK_HOVER = 0xFF0369A1;
    public static final int KEY_BADGE_BG = 0xFF1E293B;
    public static final int KEY_BADGE_BORDER = 0xFF475569;
    public static final int KEY_BADGE_TEXT = 0xFFF8FAFC;

    // Callout styles: info, tip, warning, danger
    public static final int CALLOUT_INFO_BG = 0xFFE0F2FE;
    public static final int CALLOUT_INFO_BORDER = 0xFF0284C7;
    public static final int CALLOUT_TIP_BG = 0xFFDCFCE7;
    public static final int CALLOUT_TIP_BORDER = 0xFF16A34A;
    public static final int CALLOUT_WARN_BG = 0xFFFEF3C7;
    public static final int CALLOUT_WARN_BORDER = 0xFFD97706;
    public static final int CALLOUT_DANGER_BG = 0xFFFEE2E2;
    public static final int CALLOUT_DANGER_BORDER = 0xFFDC2626;

    // Code block
    public static final int CODE_BG = 0xFF0F172A;
    public static final int CODE_HEADER_BG = 0xFF1E293B;
    public static final int CODE_BORDER = 0xFF334155;
    public static final int CODE_TEXT = 0xFFE2E8F0;
    public static final int CODE_LINENO = 0xFF64748B;

    // Table
    public static final int TABLE_HEADER_BG = 0xFF1E293B;
    public static final int TABLE_HEADER_TEXT = 0xFFF1F5F9;
    public static final int TABLE_ROW_EVEN = 0xFFFFFFFF;
    public static final int TABLE_ROW_ODD = 0xFFF1F5F9;
    public static final int TABLE_BORDER = 0xFFCBD5E1;

    // Search & buttons
    public static final int BTN_BG = 0xFF1E293B;
    public static final int BTN_HOVER = 0xFF2B3B52;
    public static final int BTN_ACTIVE = 0xFF0C4A6E;
    public static final int BTN_BORDER = 0xFF3E5068;
    public static final int SEARCH_BG = 0xFF0D131C;
    public static final int SEARCH_DROPDOWN_BG = 0xFF111824;
    public static final int SCROLL_TRACK = 0x330F172A;
    public static final int SCROLL_THUMB = 0xFF64748B;

    // --- Atlas UV Coordinates (wiki_widgets.png 256x256) ---
    public static final int ICON_BACK_U = 0;
    public static final int ICON_BACK_DISABLED_U = 16;
    public static final int ICON_FWD_U = 32;
    public static final int ICON_FWD_DISABLED_U = 48;
    public static final int ICON_HOME_U = 64;
    public static final int ICON_SEARCH_U = 80;
    public static final int ICON_CLEAR_U = 96;
    public static final int ICON_BOOKMARK_EMPTY_U = 112;
    public static final int ICON_BOOKMARK_FILLED_U = 128;
    public static final int ICON_SIDEBAR_U = 144;
    public static final int ICON_RECIPE_CRAFT_U = 160;
    public static final int ICON_RECIPE_USES_U = 176;
    public static final int ROW0_V = 0;

    public static final int ICON_INFO_U = 0;
    public static final int ICON_TIP_U = 16;
    public static final int ICON_WARN_U = 32;
    public static final int ICON_DANGER_U = 48;
    public static final int ICON_CHEVRON_RIGHT_U = 64;
    public static final int ICON_CHEVRON_DOWN_U = 80;
    public static final int ICON_ENERGY_BOLT_U = 96;
    public static final int ICON_FLUID_DROP_U = 112;
    public static final int ICON_LINK_U = 128;
    public static final int ICON_RELOAD_U = 144;
    public static final int ROW1_V = 16;

    // Progress bars (24x16 each, empty at v=32, filled at v=48)
    public static final int PROG_EMPTY_V = 32;
    public static final int PROG_FILLED_V = 48;
    public static final int PROG_W = 24;
    public static final int PROG_H = 16;

    // --- Atlas UV Coordinates (wiki_slots.png 256x256) ---
    public static final int SLOT_STD_U = 0;
    public static final int SLOT_HOVER_U = 20;
    public static final int SLOT_OUT_U = 40;
    public static final int SLOT_OUT_HOVER_U = 70;
    public static final int GRID_3X3_U = 0;
    public static final int GRID_3X3_V = 32;
    public static final int FLUID_GAUGE_U = 70;
    public static final int FLUID_GAUGE_V = 32;

    // --- Atlas UV Coordinates (wiki_frame.png 256x256) ---
    public static final int FRAME_OUTER_U = 0;
    public static final int FRAME_SIDEBAR_U = 64;
    public static final int FRAME_CONTENT_U = 128;
    public static final int FRAME_PATCH_SIZE = 48;
    public static final int FRAME_PATCH_BORDER = 16;

    private WikiTheme() {}

    /** Parses a {@code #RRGGBB} or {@code #AARRGGBB} hex string into an ARGB int. */
    public static int parseColor(String hex, int fallback) {
        if (hex == null || hex.isBlank()) {
            return fallback;
        }
        String s = hex.trim();
        if (s.startsWith("#")) {
            s = s.substring(1);
        } else if (s.startsWith("0x") || s.startsWith("0X")) {
            s = s.substring(2);
        }
        try {
            long parsed = Long.parseLong(s, 16);
            if (s.length() <= 6) {
                return 0xFF000000 | (int) (parsed & 0xFFFFFFL);
            }
            return (int) parsed;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    /** Returns the X atlas offset in {@code wiki_widgets.png} for a machine progress style. */
    public static int progressStyleU(String style) {
        if (style == null) {
            return 0;
        }
        switch (style.toLowerCase(java.util.Locale.ROOT)) {
            case "macerate":
                return 24;
            case "compress":
                return 48;
            case "extract":
                return 72;
            case "smelt":
                return 96;
            case "energy":
                return 120;
            default:
                return 0;
        }
    }
}
