package com.erawiki.core.text;

/**
 * Immutable Minecraft-compatible text styling state derived from {@code §} formatting codes.
 *
 * @param colorCode vanilla color code character ({@code '0'-'9'}, {@code 'a'-'f'}), or {@code '\0'} for default color
 * @param bold whether bold ({@code §l}) is active
 * @param italic whether italic ({@code §o}) is active
 * @param underlined whether underline ({@code §n}) is active
 * @param strikethrough whether strikethrough ({@code §m}) is active
 * @param obfuscated whether obfuscated ({@code §k}) is active
 */
public record TextStyle(
        char colorCode,
        boolean bold,
        boolean italic,
        boolean underlined,
        boolean strikethrough,
        boolean obfuscated) {

    /** Default unstyled state. */
    public static final TextStyle EMPTY = new TextStyle('\0', false, false, false, false, false);

    /** Returns {@code true} if an explicit color code is set. */
    public boolean hasColor() {
        return colorCode != '\0';
    }

    /** Returns {@code true} if no color or formatting flags are active. */
    public boolean isEmpty() {
        return colorCode == '\0' && !bold && !italic && !underlined && !strikethrough && !obfuscated;
    }

    /**
     * Checks whether the character is a valid vanilla {@code §} formatting code.
     *
     * @param raw character following {@code §}
     * @return {@code true} if valid color, format, or reset code
     */
    public static boolean isFormattingCode(char raw) {
        char c = Character.toLowerCase(raw);
        return (c >= '0' && c <= '9')
                || (c >= 'a' && c <= 'f')
                || c == 'k'
                || c == 'l'
                || c == 'm'
                || c == 'n'
                || c == 'o'
                || c == 'r';
    }

    /**
     * Applies a vanilla {@code §} formatting code following Minecraft rules:
     * color codes reset active formatting flags; {@code r} resets everything.
     *
     * @param raw character following {@code §}
     * @return updated immutable {@link TextStyle}
     */
    public TextStyle applyCode(char raw) {
        char c = Character.toLowerCase(raw);
        if ((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f')) {
            return new TextStyle(c, false, false, false, false, false);
        }
        return switch (c) {
            case 'k' -> new TextStyle(colorCode, bold, italic, underlined, strikethrough, true);
            case 'l' -> new TextStyle(colorCode, true, italic, underlined, strikethrough, obfuscated);
            case 'm' -> new TextStyle(colorCode, bold, italic, underlined, true, obfuscated);
            case 'n' -> new TextStyle(colorCode, bold, italic, true, strikethrough, obfuscated);
            case 'o' -> new TextStyle(colorCode, bold, true, underlined, strikethrough, obfuscated);
            case 'r' -> EMPTY;
            default -> this;
        };
    }

    /**
     * Converts a vanilla color code ({@code '0'-'9'}, {@code 'a'-'f'}) to its 24-bit RGB value,
     * or returns {@code defaultRgb} if unset.
     */
    public int resolveRgb(int defaultRgb) {
        return switch (colorCode) {
            case '0' -> 0x000000;
            case '1' -> 0x0000AA;
            case '2' -> 0x00AA00;
            case '3' -> 0x00AAAA;
            case '4' -> 0xAA0000;
            case '5' -> 0xAA00AA;
            case '6' -> 0xFFAA00;
            case '7' -> 0xAAAAAA;
            case '8' -> 0x555555;
            case '9' -> 0x5555FF;
            case 'a' -> 0x55FF55;
            case 'b' -> 0x55FFFF;
            case 'c' -> 0xFF5555;
            case 'd' -> 0xFF55FF;
            case 'e' -> 0xFFFF55;
            case 'f' -> 0xFFFFFF;
            default -> defaultRgb;
        };
    }
}
