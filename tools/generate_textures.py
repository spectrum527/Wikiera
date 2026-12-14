#!/usr/bin/env python3
"""
Procedural pixel-art texture generator for Wikiera (wikiera).
100% original industrial blueprint & technical manual style (CC BY-SA 4.0).
Strictly follows the Wikiera GUI texture atlas UV specification.
"""

from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "assets" / "wikiera" / "textures"

# Industrial Blueprint & Technical Paper Palette
T = (0, 0, 0, 0)
OUTLINE = (20, 25, 35, 255)
SLATE_DARKEST = (16, 21, 29, 255)
SLATE_DARK = (30, 38, 51, 255)
SLATE_MID = (43, 54, 72, 255)
SLATE_LIGHT = (62, 78, 104, 255)
SLATE_HIGHLIGHT = (86, 107, 140, 255)
STEEL_BRIGHT = (132, 156, 190, 255)
STEEL_WHITE = (226, 232, 240, 255)

CYAN_DEEP = (14, 77, 107, 255)
CYAN_MID = (27, 138, 184, 255)
CYAN_BRIGHT = (56, 189, 248, 255)
CYAN_GLOW = (147, 229, 255, 255)

PAPER_BASE = (244, 240, 230, 255)
PAPER_GRID = (232, 227, 215, 255)
PAPER_SHADE = (213, 207, 192, 255)
PAPER_BORDER = (176, 169, 152, 255)

SIDEBAR_BG = (24, 31, 42, 255)
SIDEBAR_INNER_DARK = (14, 19, 27, 255)
SIDEBAR_INNER_LIGHT = (46, 58, 78, 255)

MUTED_DARK = (58, 69, 86, 255)
MUTED_LIGHT = (90, 104, 124, 255)

EMERALD_DARK = (5, 150, 105, 255)
EMERALD_BRIGHT = (52, 211, 153, 255)
EMERALD_GLOW = (167, 243, 208, 255)

AMBER_DARK = (180, 83, 9, 255)
AMBER_MID = (245, 158, 11, 255)
AMBER_BRIGHT = (252, 211, 77, 255)
AMBER_GLOW = (254, 240, 138, 255)

CRIMSON_DARK = (185, 28, 28, 255)
CRIMSON_BRIGHT = (248, 113, 113, 255)
CRIMSON_GLOW = (254, 202, 202, 255)

FLUID_DARK = (29, 78, 216, 255)
FLUID_MID = (59, 130, 246, 255)
FLUID_BRIGHT = (147, 197, 253, 255)

FLAME_RED = (234, 88, 12, 255)
FLAME_ORANGE = (251, 146, 60, 255)
FLAME_YELLOW = (253, 224, 71, 255)

BP_BG = (19, 34, 56, 255)
BP_GRID = (27, 49, 80, 255)
BP_CARD = (25, 43, 69, 255)


def px(img: Image.Image, x: int, y: int, color):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), color)


def fill_rect(img: Image.Image, x: int, y: int, w: int, h: int, color):
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            px(img, xx, yy, color)


def border_rect(img: Image.Image, x: int, y: int, w: int, h: int, color):
    for xx in range(x, x + w):
        px(img, xx, y, color)
        px(img, xx, y + h - 1, color)
    for yy in range(y, y + h):
        px(img, x, yy, color)
        px(img, x + w - 1, yy, color)


def bevel_rect(img: Image.Image, x: int, y: int, w: int, h: int, top_left, bottom_right):
    for xx in range(x, x + w - 1):
        px(img, xx, y, top_left)
    for yy in range(y, y + h - 1):
        px(img, x, yy, top_left)
    for xx in range(x + 1, x + w):
        px(img, xx, y + h - 1, bottom_right)
    for yy in range(y + 1, y + h):
        px(img, x + w - 1, yy, bottom_right)


def draw_pattern(img: Image.Image, ox: int, oy: int, rows: list[str], palette: dict):
    for r, line in enumerate(rows):
        for c, ch in enumerate(line):
            col = palette.get(ch)
            if col is not None:
                px(img, ox + c, oy + r, col)


# Tiny crisp 3x5 / 4x5 uppercase pixel font for blueprint diagrams
FONT_3X5 = {
    "A": ["010", "101", "111", "101", "101"],
    "B": ["110", "101", "110", "101", "110"],
    "C": ["011", "100", "100", "100", "011"],
    "D": ["110", "101", "101", "101", "110"],
    "E": ["111", "100", "110", "100", "111"],
    "F": ["111", "100", "110", "100", "100"],
    "G": ["011", "100", "101", "101", "011"],
    "H": ["101", "101", "111", "101", "101"],
    "I": ["111", "010", "010", "010", "111"],
    "J": ["001", "001", "001", "101", "010"],
    "K": ["101", "101", "110", "101", "101"],
    "L": ["100", "100", "100", "100", "111"],
    "M": ["101", "111", "111", "101", "101"],
    "N": ["110", "101", "101", "101", "101"],
    "O": ["010", "101", "101", "101", "010"],
    "P": ["110", "101", "110", "100", "100"],
    "p": ["000", "110", "101", "110", "100"],
    "Q": ["010", "101", "101", "111", "011"],
    "R": ["110", "101", "110", "101", "101"],
    "S": ["011", "100", "010", "001", "110"],
    "T": ["111", "010", "010", "010", "010"],
    "U": ["101", "101", "101", "101", "111"],
    "V": ["101", "101", "101", "101", "010"],
    "W": ["101", "101", "111", "111", "101"],
    "X": ["101", "101", "010", "101", "101"],
    "Y": ["101", "101", "010", "010", "010"],
    "Z": ["111", "001", "010", "100", "111"],
    "0": ["111", "101", "101", "101", "111"],
    "1": ["010", "110", "010", "010", "111"],
    "2": ["110", "001", "010", "100", "111"],
    "3": ["110", "001", "010", "001", "110"],
    "4": ["101", "101", "111", "001", "001"],
    "5": ["111", "100", "110", "001", "110"],
    "6": ["011", "100", "111", "101", "111"],
    "7": ["111", "001", "010", "010", "010"],
    "8": ["111", "101", "111", "101", "111"],
    "9": ["111", "101", "111", "001", "110"],
    "-": ["000", "000", "111", "000", "000"],
    "/": ["001", "001", "010", "100", "100"],
    ":": ["000", "010", "000", "010", "000"],
    ".": ["000", "000", "000", "000", "010"],
    ">": ["100", "010", "001", "010", "100"],
    " ": ["000", "000", "000", "000", "000"],
}


def draw_pixel_text(img: Image.Image, x: int, y: int, text: str, color, scale: int = 1):
    cx = x
    for ch in text:
        glyph = FONT_3X5.get(ch, FONT_3X5.get(ch.upper(), FONT_3X5[" "]))
        for r, row in enumerate(glyph):
            for c, bit in enumerate(row):
                if bit == "1":
                    fill_rect(img, cx + c * scale, y + r * scale, scale, scale, color)
        cx += (3 + 1) * scale
    return cx


def build_wiki_frame() -> Image.Image:
    """
    §4.3 textures/gui/wiki_frame.png (256x256):
    - (0, 0) 48x48: 9-slice outer industrial slate-steel bezel (16px corners/edges + 16px center)
    - (64, 0) 48x48: 9-slice dark recessed sidebar container
    - (128, 0) 48x48: 9-slice warm technical-paper / blueprint reading card surface
    - (0, 64) 64x20: Active top book tab (steel + cyan top highlight bar)
    - (64, 64) 64x20: Inactive top book tab (darker slate)
    - (128, 64) 8x24: Scrollbar thumb (steel grip)
    """
    img = Image.new("RGBA", (256, 256), T)

    # 1. Outer industrial slate-steel bezel at (0, 0) 48x48
    # Keep middle 16px band (16..31) uniform along stretch axes for clean 9-slice!
    fill_rect(img, 0, 0, 48, 48, SLATE_MID)
    border_rect(img, 0, 0, 48, 48, OUTLINE)
    bevel_rect(img, 1, 1, 46, 46, SLATE_HIGHLIGHT, SLATE_DARKEST)
    bevel_rect(img, 2, 2, 44, 44, SLATE_LIGHT, SLATE_DARK)
    # Recessed inner well starting at (6, 6) size 36x36
    border_rect(img, 6, 6, 36, 36, SLATE_DARKEST)
    bevel_rect(img, 7, 7, 34, 34, OUTLINE, SLATE_LIGHT)
    fill_rect(img, 8, 8, 32, 32, SLATE_DARK)
    # Subtle cyan technical accent lines in the 16px corners
    for cx, cy, dx, dy in [(3, 3, 1, 1), (44, 3, -1, 1), (3, 44, 1, -1), (44, 44, -1, -1)]:
        px(img, cx, cy, STEEL_BRIGHT)
        px(img, cx + dx, cy, SLATE_DARKEST)
        px(img, cx, cy + dy, SLATE_DARKEST)
        # Cyan bracket inside corner
        for k in range(3):
            px(img, cx + dx * (5 + k), cy + dy * 5, CYAN_MID)
            px(img, cx + dx * 5, cy + dy * (5 + k), CYAN_MID)
        px(img, cx + dx * 5, cy + dy * 5, CYAN_BRIGHT)

    # 2. Dark recessed sidebar container at (64, 0) 48x48
    ox, oy = 64, 0
    fill_rect(img, ox, oy, 48, 48, SIDEBAR_BG)
    border_rect(img, ox, oy, 48, 48, OUTLINE)
    bevel_rect(img, ox + 1, oy + 1, 46, 46, SIDEBAR_INNER_DARK, SIDEBAR_INNER_LIGHT)
    bevel_rect(img, ox + 2, oy + 2, 44, 44, SLATE_DARKEST, SLATE_MID)
    # Corner subtle blueprint dots (inside 16px corners)
    for rx, ry in [(5, 5), (42, 5), (5, 42), (42, 42)]:
        px(img, ox + rx, oy + ry, CYAN_DEEP)

    # 3. Warm technical-paper / blueprint reading card surface at (128, 0) 48x48
    ox, oy = 128, 0
    fill_rect(img, ox, oy, 48, 48, PAPER_BASE)
    border_rect(img, ox, oy, 48, 48, SLATE_DARKEST)
    bevel_rect(img, ox + 1, oy + 1, 46, 46, PAPER_BORDER, PAPER_SHADE)
    border_rect(img, ox + 2, oy + 2, 44, 44, PAPER_GRID)
    # Delicate blueprint corner registration ticks (inside 16px corners)
    for cx, cy, dx, dy in [(5, 5, 1, 1), (42, 5, -1, 1), (5, 42, 1, -1), (42, 42, -1, -1)]:
        px(img, ox + cx, oy + cy, CYAN_MID)
        px(img, ox + cx + dx, oy + cy, CYAN_BRIGHT)
        px(img, ox + cx, oy + cy + dy, CYAN_BRIGHT)

    # 4. Active top book tab at (0, 64) 64x20
    ox, oy = 0, 64
    fill_rect(img, ox + 1, oy + 1, 62, 19, SLATE_MID)
    # Top outline with 1px chamfered corners
    for x in range(2, 62):
        px(img, ox + x, oy, OUTLINE)
    px(img, ox + 1, oy + 1, OUTLINE)
    px(img, ox + 62, oy + 1, OUTLINE)
    for y in range(2, 20):
        px(img, ox, oy + y, OUTLINE)
        px(img, ox + 63, oy + y, OUTLINE)
    # Bright cyan top highlight bar (2px)
    fill_rect(img, ox + 2, oy + 1, 60, 2, CYAN_BRIGHT)
    fill_rect(img, ox + 10, oy + 1, 44, 1, CYAN_GLOW)
    # Side steel bevels
    for y in range(3, 20):
        px(img, ox + 1, oy + y, SLATE_HIGHLIGHT)
        px(img, ox + 62, oy + y, SLATE_DARK)
    # Subtle lighter inner body
    fill_rect(img, ox + 2, oy + 3, 60, 17, (50, 63, 84, 255))
    # Tiny corner rivets
    px(img, ox + 4, oy + 5, STEEL_BRIGHT)
    px(img, ox + 59, oy + 5, STEEL_BRIGHT)

    # 5. Inactive top book tab at (64, 64) 64x20
    ox, oy = 64, 64
    fill_rect(img, ox + 1, oy + 3, 62, 17, SLATE_DARK)
    for x in range(2, 62):
        px(img, ox + x, oy + 2, OUTLINE)
    px(img, ox + 1, oy + 3, OUTLINE)
    px(img, ox + 62, oy + 3, OUTLINE)
    for y in range(4, 20):
        px(img, ox, oy + y, OUTLINE)
        px(img, ox + 63, oy + y, OUTLINE)
    for x in range(2, 62):
        px(img, ox + x, oy + 3, SLATE_LIGHT)
    for y in range(4, 19):
        px(img, ox + 1, oy + y, SLATE_MID)
        px(img, ox + 62, oy + y, SLATE_DARKEST)
    # Bottom separation shadow
    for x in range(1, 63):
        px(img, ox + x, oy + 19, SLATE_DARKEST)

    # 6. Scrollbar thumb at (128, 64) 8x24
    ox, oy = 128, 64
    fill_rect(img, ox + 1, oy + 1, 6, 22, SLATE_LIGHT)
    # Chamfered outline
    for x in range(1, 7):
        px(img, ox + x, oy, OUTLINE)
        px(img, ox + x, oy + 23, OUTLINE)
    for y in range(1, 23):
        px(img, ox, oy + y, OUTLINE)
        px(img, ox + 7, oy + y, OUTLINE)
    # Bevels
    for y in range(1, 23):
        px(img, ox + 1, oy + y, SLATE_HIGHLIGHT)
        px(img, ox + 6, oy + y, SLATE_DARK)
    for x in range(1, 7):
        px(img, ox + x, oy + 1, STEEL_BRIGHT)
        px(img, ox + x, oy + 22, SLATE_DARKEST)
    # Three grip ridges with cyan center highlight
    for gy in (9, 12, 15):
        fill_rect(img, ox + 2, oy + gy, 4, 1, SLATE_DARKEST)
        fill_rect(img, ox + 2, oy + gy - 1, 4, 1, STEEL_BRIGHT)
    fill_rect(img, ox + 3, oy + 11, 2, 1, CYAN_BRIGHT)

    return img


def build_wiki_slots() -> Image.Image:
    """
    §4.2 textures/gui/wiki_slots.png (256x256):
    - (0, 0) 18x18: Standard recessed industrial item slot
    - (20, 0) 18x18: Hovered/clickable item slot highlight (cyan glow border)
    - (40, 0) 26x26: Large output slot
    - (70, 0) 26x26: Large output slot hovered
    - (0, 32) 62x62: 3x3 crafting grid background frame
    - (70, 32) 18x40: Fluid gauge frame
    """
    img = Image.new("RGBA", (256, 256), T)

    def draw_std_slot(x: int, y: int, hovered: bool = False):
        if hovered:
            fill_rect(img, x, y, 18, 18, (35, 62, 84, 255))
            border_rect(img, x, y, 18, 18, CYAN_BRIGHT)
            bevel_rect(img, x + 1, y + 1, 16, 16, CYAN_MID, CYAN_DEEP)
            # Corner sparks
            for cx, cy in [(0, 0), (17, 0), (0, 17), (17, 17)]:
                px(img, x + cx, y + cy, CYAN_GLOW)
        else:
            fill_rect(img, x, y, 18, 18, (34, 43, 58, 255))
            bevel_rect(img, x, y, 18, 18, OUTLINE, SLATE_HIGHLIGHT)
            bevel_rect(img, x + 1, y + 1, 16, 16, SLATE_DARKEST, SLATE_MID)

    def draw_large_slot(x: int, y: int, hovered: bool = False):
        # Outer 26x26 industrial bezel
        fill_rect(img, x, y, 26, 26, SLATE_MID)
        border_rect(img, x, y, 26, 26, CYAN_BRIGHT if hovered else OUTLINE)
        bevel_rect(img, x + 1, y + 1, 24, 24,
                   CYAN_MID if hovered else SLATE_HIGHLIGHT,
                   CYAN_DEEP if hovered else SLATE_DARKEST)
        # Inner 18x18 recessed well at +4, +4
        draw_std_slot(x + 4, y + 4, hovered=hovered)
        # Corner rivets
        rivet_col = CYAN_GLOW if hovered else STEEL_BRIGHT
        for rx, ry in [(2, 2), (23, 2), (2, 23), (23, 23)]:
            px(img, x + rx, y + ry, rivet_col)

    # (0, 0) 18x18 standard slot
    draw_std_slot(0, 0, hovered=False)
    # (20, 0) 18x18 hovered slot
    draw_std_slot(20, 0, hovered=True)
    # (40, 0) 26x26 large output slot
    draw_large_slot(40, 0, hovered=False)
    # (70, 0) 26x26 large output slot hovered
    draw_large_slot(70, 0, hovered=True)

    # (0, 32) 62x62 3x3 crafting grid background frame
    gx, gy = 0, 32
    fill_rect(img, gx, gy, 62, 62, SLATE_MID)
    border_rect(img, gx, gy, 62, 62, OUTLINE)
    bevel_rect(img, gx + 1, gy + 1, 60, 60, SLATE_HIGHLIGHT, SLATE_DARKEST)
    bevel_rect(img, gx + 2, gy + 2, 58, 58, SLATE_LIGHT, SLATE_DARK)
    # 3x3 standard 18x18 slots at offset +4 (4 + 3*18 + 4 = 62)
    for row in range(3):
        for col in range(3):
            draw_std_slot(gx + 4 + col * 18, gy + 4 + row * 18, hovered=False)
    # Corner rivets
    for rx, ry in [(2, 2), (59, 2), (2, 59), (59, 59)]:
        px(img, gx + rx, gy + ry, STEEL_BRIGHT)

    # (70, 32) 18x40 Fluid gauge frame
    fx, fy = 70, 32
    fill_rect(img, fx, fy, 18, 40, (22, 29, 40, 255))
    border_rect(img, fx, fy, 18, 40, OUTLINE)
    bevel_rect(img, fx + 1, fy + 1, 16, 38, SLATE_DARKEST, SLATE_HIGHLIGHT)
    # Subtle vertical glass reflection on left
    for y in range(fy + 3, fy + 37):
        px(img, fx + 3, y, (42, 56, 76, 255))
    # Measurement graduation ticks on right side
    for step in range(1, 8):
        ty = fy + step * 5
        tick_len = 5 if step % 2 == 0 else 3
        col = CYAN_BRIGHT if step == 4 else STEEL_BRIGHT
        fill_rect(img, fx + 16 - tick_len, ty, tick_len, 1, col)

    return img


def build_wiki_widgets() -> Image.Image:
    """
    §4.1 textures/gui/wiki_widgets.png (256x256):
    Row 0 (y=0, 16x16 each): navigation & action icons
    Row 1 (y=16, 16x16 each): callout & status icons
    Row 2 (y=32 empty, y=48 filled, 24x16 each): 6 machine progress bars
    """
    img = Image.new("RGBA", (256, 256), T)

    # Helper palettes
    p_nav = {"#": OUTLINE, "W": STEEL_WHITE, "S": STEEL_BRIGHT, "C": CYAN_BRIGHT, "G": CYAN_GLOW}
    p_dis = {"#": OUTLINE, "W": MUTED_LIGHT, "S": MUTED_DARK, "C": MUTED_LIGHT, "G": MUTED_LIGHT}

    # --- ROW 0 (y = 0) ---
    # (0, 0) Back Arrow (normal) & (16, 0) Back Arrow (disabled)
    back_arrow = [
        "................",
        "................",
        ".......##.......",
        "......#C#.......",
        ".....#CW#.......",
        "....#CWW######..",
        "...#CWWWWWWWW#..",
        "..#GWWWWWWWWW#..",
        "...#CWWWWWWWW#..",
        "....#CWW######..",
        ".....#CW#.......",
        "......#C#.......",
        ".......##.......",
        "................",
        "................",
        "................",
    ]
    draw_pattern(img, 0, 0, back_arrow, p_nav)
    draw_pattern(img, 16, 0, back_arrow, p_dis)

    # (32, 0) Forward Arrow (normal) & (48, 0) Forward Arrow (disabled)
    fwd_arrow = [line[::-1] for line in back_arrow]
    draw_pattern(img, 32, 0, fwd_arrow, p_nav)
    draw_pattern(img, 48, 0, fwd_arrow, p_dis)

    # (64, 0) Home Icon
    home_icon = [
        "................",
        ".......##.......",
        "......#CC#......",
        ".....#CGGC#.....",
        "....#CC##CC#....",
        "...#CC#WW#CC#...",
        "..#CC#WWWW#CC#..",
        ".#CC#WWWWWW#CC#.",
        "..###W####W###..",
        "...#WW#SS#WW#...",
        "...#WW#SS#WW#...",
        "...#WW#SS#WW#...",
        "...#WW#SS#WW#...",
        "...##########...",
        "................",
        "................",
    ]
    draw_pattern(img, 64, 0, home_icon, p_nav)

    # (80, 0) Search Magnifier
    search_icon = [
        "................",
        "....######......",
        "...#CCCCCC#.....",
        "..#C#GGGG#C#....",
        "..#C#G..W#C#....",
        "..#C#....#C#....",
        "..#C#....#C#....",
        "..#C#WWWW#C#....",
        "...#CCCCCC#.....",
        "....######C#....",
        ".........#CS#...",
        "..........#CS#..",
        "...........#CS#.",
        "............###.",
        "................",
        "................",
    ]
    draw_pattern(img, 80, 0, search_icon, p_nav)

    # (96, 0) Clear X
    clear_x = [
        "................",
        "................",
        "..###......###..",
        "..#WW#....#WW#..",
        "...#WW#..#WW#...",
        "....#WW##WW#....",
        ".....#WWWW#.....",
        "......#WW#......",
        ".....#WWWW#.....",
        "....#WW##WW#....",
        "...#WW#..#WW#...",
        "..#WW#....#WW#..",
        "..###......###..",
        "................",
        "................",
        "................",
    ]
    draw_pattern(img, 96, 0, clear_x, p_nav)

    # (112, 0) Bookmark Empty & (128, 0) Bookmark Filled
    bm_empty = [
        "................",
        "...##########...",
        "...#WWWWWWWW#...",
        "...#W######W#...",
        "...#W#....#W#...",
        "...#W#....#W#...",
        "...#W#....#W#...",
        "...#W#....#W#...",
        "...#W#....#W#...",
        "...#W#....#W#...",
        "...#W#.##.#W#...",
        "...#W##WW##W#...",
        "...#WW#..#WW#...",
        "...#W#....#W#...",
        "...##......##...",
        "................",
    ]
    bm_filled = [
        "................",
        "...##########...",
        "...#GGGGGGGG#...",
        "...#GBBBBBBA#...",
        "...#GBBBBBBA#...",
        "...#GBBBBBBA#...",
        "...#GBBBBBBA#...",
        "...#GBBBBBBA#...",
        "...#GBBBBBBA#...",
        "...#GBBBBBBA#...",
        "...#GBB##BBA#...",
        "...#GB#..#BA#...",
        "...#G#....#A#...",
        "...##......##...",
        "................",
        "................",
    ]
    draw_pattern(img, 112, 0, bm_empty, p_nav)
    draw_pattern(img, 128, 0, bm_filled, {
        "#": OUTLINE, "G": AMBER_GLOW, "B": AMBER_BRIGHT, "A": AMBER_MID
    })

    # (144, 0) Sidebar Collapse/Expand
    sidebar_icon = [
        "................",
        ".##############.",
        ".#WWWWWWWWWWWW#.",
        ".#W###W#######W#",
        ".#W#C#W#.....#W#",
        ".#W#C#W#..#..#W#",
        ".#W#C#W#.##..#W#",
        ".#W#C#W####..#W#",
        ".#W#C#W#.##..#W#",
        ".#W#C#W#..#..#W#",
        ".#W#C#W#.....#W#",
        ".#W###W#######W#",
        ".#WWWWWWWWWWWW#.",
        ".##############.",
        "................",
        "................",
    ]
    draw_pattern(img, 144, 0, sidebar_icon, p_nav)

    # (160, 0) Recipe Mode: Crafting (3x3 mini grid)
    craft_icon = [
        "................",
        ".##############.",
        ".#WW#WW#WW#...#.",
        ".#WW#WW#WW#...#.",
        ".##########...#.",
        ".#WW#CC#WW#...#.",
        ".#WW#CC#WW#...#.",
        ".##########...#.",
        ".#WW#WW#WW#...#.",
        ".#WW#WW#WW#...#.",
        ".##############.",
        "....#SS##SS#....",
        "....#SS##SS#....",
        "....###..###....",
        "................",
        "................",
    ]
    # Center the 3x3 grid cleanly inside 16x16
    craft_icon = [
        "................",
        "..############..",
        "..#SS#SS#SS#.#..",
        "..#SS#SS#SS#.#..",
        "..##########.#..",
        "..#SS#CC#SS#.#..",
        "..#SS#CC#SS#.#..",
        "..##########.#..",
        "..#SS#SS#SS#.#..",
        "..#SS#SS#SS#.#..",
        "..############..",
        "....#WW##WW#....",
        "....#WW##WW#....",
        "...####..####...",
        "................",
        "................",
    ]
    # Even cleaner 3x3 crafting grid icon (13px wide centered)
    craft_icon = [
        "................",
        "................",
        "..###########...",
        "..#WW#WW#WW#....",
        "..#WW#WW#WW#....",
        "..###########...",
        "..#WW#CC#WW#....",
        "..#WW#CC#WW#....",
        "..###########...",
        "..#WW#WW#WW#....",
        "..#WW#WW#WW#....",
        "..###########...",
        ".....#SSS#......",
        "....#WWWWW#.....",
        "....#######.....",
        "................",
    ]
    draw_pattern(img, 160, 0, craft_icon, p_nav)

    # (176, 0) Recipe Mode: Uses (magnifying/arrow)
    uses_icon = [
        "................",
        "................",
        "..#####.........",
        "..#CCC#...###...",
        "..#CGC#....#W#..",
        "..#CCC#...#WW#..",
        "..#####..#WWW#..",
        ".....#####WWWW#.",
        ".....#WWWWWWWW#.",
        ".....#####WWWW#.",
        ".........#WWW#..",
        "..........#WW#..",
        "...........#W#..",
        "..........###...",
        "................",
        "................",
    ]
    draw_pattern(img, 176, 0, uses_icon, p_nav)

    # --- ROW 1 (y = 16) ---
    # (0, 16) Info (blueprint cyan 'i')
    info_icon = [
        "................",
        "....########....",
        "...#CCCCCCCC#...",
        "..#CCGGGGGGCC#..",
        ".#CCG##WW##GCC#.",
        ".#CCG##WW##GCC#.",
        ".#CCGGGGGGGGCC#.",
        ".#CCG##WW##GCC#.",
        ".#CCG##WW##GCC#.",
        ".#CCG##WW##GCC#.",
        ".#CCG##WW##GCC#.",
        ".#CC#WWWWWW#CC#.",
        "..#CCCCCCCCCC#..",
        "...#DDDDDDDD#...",
        "....########....",
        "................",
    ]
    draw_pattern(img, 0, 16, info_icon, {
        "#": OUTLINE, "C": CYAN_BRIGHT, "G": CYAN_MID, "D": CYAN_DEEP, "W": STEEL_WHITE
    })

    # (16, 16) Tip (emerald lightbulb/spark)
    tip_icon = [
        "................",
        "......####......",
        "....##EEEE##....",
        "...#EEGGGGEE#...",
        "..#EEGWWWWGEE#..",
        "..#EEGWGGWGEE#..",
        "..#EEGGGGGGEE#..",
        "...#EEGGGGEE#...",
        "....#EEEEEE#....",
        ".....#DDDD#.....",
        ".....#SSSS#.....",
        ".....#WWWW#.....",
        ".....#SSSS#.....",
        "......####......",
        "................",
        "................",
    ]
    draw_pattern(img, 16, 16, tip_icon, {
        "#": OUTLINE, "E": EMERALD_BRIGHT, "G": EMERALD_GLOW, "D": EMERALD_DARK,
        "W": STEEL_WHITE, "S": STEEL_BRIGHT
    })

    # (32, 16) Warning (amber triangle '!')
    warn_icon = [
        "................",
        ".......##.......",
        "......#AA#......",
        ".....#AGGA#.....",
        ".....#AGGA#.....",
        "....#AG##GA#....",
        "....#AG##GA#....",
        "...#AGG##GGA#...",
        "...#AGG##GGA#...",
        "..#AGGG##GGGA#..",
        "..#AGGGGGGGGA#..",
        ".#AGGGG##GGGGA#.",
        ".#AGGGG##GGGGA#.",
        ".#DDDDDDDDDDDD#.",
        "..############..",
        "................",
    ]
    draw_pattern(img, 32, 16, warn_icon, {
        "#": OUTLINE, "A": AMBER_MID, "G": AMBER_BRIGHT, "D": AMBER_DARK
    })

    # (48, 16) Danger (crimson hazard '!')
    danger_icon = [
        "................",
        "....########....",
        "...#RRRRRRRR#...",
        "..#RRGGGGGGGR#..",
        ".#RRGG####GGRR#.",
        ".#RRGG#WW#GGRR#.",
        ".#RRGG#WW#GGRR#.",
        ".#RRGG#WW#GGRR#.",
        ".#RRGG#WW#GGRR#.",
        ".#RRGG####GGRR#.",
        ".#RRGGGGGGGGRR#.",
        ".#RRGG#WW#GGRR#.",
        "..#RRG#WW#GRR#..",
        "...#DDDDDDDD#...",
        "....########....",
        "................",
    ]
    draw_pattern(img, 48, 16, danger_icon, {
        "#": OUTLINE, "R": CRIMSON_BRIGHT, "G": CRIMSON_DARK, "D": (127, 29, 29, 255), "W": STEEL_WHITE
    })

    # (64, 16) Tree Chevron Right (>)
    chev_r = [
        "................",
        "................",
        ".....##.........",
        ".....#W#........",
        ".....#WW#.......",
        ".....#WWW#......",
        ".....#WWCW#.....",
        ".....#WWCCW#....",
        ".....#WWCW#.....",
        ".....#WWW#......",
        ".....#WW#.......",
        ".....#W#........",
        ".....##.........",
        "................",
        "................",
        "................",
    ]
    draw_pattern(img, 64, 16, chev_r, p_nav)

    # (80, 16) Tree Chevron Down (v)
    chev_d = [
        "................",
        "................",
        "................",
        "................",
        "..############..",
        "..#WWWWWWWWWW#..",
        "...#WWWWWWWW#...",
        "....#WWCCWW#....",
        ".....#WCCW#.....",
        "......#CC#......",
        ".......##.......",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    draw_pattern(img, 80, 16, chev_d, p_nav)

    # (96, 16) Energy Bolt Icon (cyan/gold)
    eu_bolt = [
        "................",
        "........#####...",
        ".......#CCCC#...",
        "......#CCGG#....",
        ".....#CCGG#.....",
        "....#CCGG#####..",
        "...#CCGGGGGGC#..",
        "..#CCGGGGGGCC#..",
        "..######GGCC#...",
        ".......#GGCC#...",
        "......#GGCC#....",
        ".....#GGCC#.....",
        "....#GGCC#......",
        "....#CCC#.......",
        "....####........",
        "................",
    ]
    draw_pattern(img, 96, 16, eu_bolt, {
        "#": OUTLINE, "C": CYAN_BRIGHT, "G": AMBER_BRIGHT
    })

    # (112, 16) Fluid Drop Icon (blue)
    fluid_drop = [
        "................",
        ".......##.......",
        "......#BB#......",
        ".....#BBBB#.....",
        "....#BBLLBB#....",
        "...#BBLWWLBB#...",
        "...#BBLWLLBB#...",
        "..#BBBLBBBBBB#..",
        "..#BBBBBBBBDB#..",
        "..#BBBBBBBBDB#..",
        "..#BBBBBBBDBB#..",
        "...#BBBBBDDB#...",
        "....#BDDDDDB#...",
        ".....#######....",
        "................",
        "................",
    ]
    draw_pattern(img, 112, 16, fluid_drop, {
        "#": OUTLINE, "B": FLUID_MID, "L": FLUID_BRIGHT, "D": FLUID_DARK, "W": STEEL_WHITE
    })

    # (128, 16) Link External/Jump Icon
    link_icon = [
        "................",
        "........######..",
        "........#CCCC#..",
        ".........##CC#..",
        "..######.#CCC#..",
        "..#WWWW##CC#C#..",
        "..#W###CCC###...",
        "..#W#.#CC#......",
        "..#W#..##..#W#..",
        "..#W#......#W#..",
        "..#W#......#W#..",
        "..#W########W#..",
        "..#WWWWWWWWWW#..",
        "..############..",
        "................",
        "................",
    ]
    draw_pattern(img, 128, 16, link_icon, p_nav)

    # (144, 16) Reload Icon
    reload_icon = [
        "................",
        "................",
        "....########....",
        "...#CCCCCCCC#...",
        "..#CC######CC#..",
        "..#CC#....#CCC#.",
        "..#CC#...#CCCCC#",
        "..#CC#....#####.",
        "..#CC#..........",
        "..#CC#....##....",
        "..#CC#####CC#...",
        "...#CCCCCCCC#...",
        "....########....",
        "................",
        "................",
        "................",
    ]
    draw_pattern(img, 144, 16, reload_icon, p_nav)

    # --- ROW 2 (y = 32 empty, y = 48 filled, 24x16 each) ---
    p_empty = {"#": OUTLINE, "A": SLATE_DARK, "B": SLATE_MID, "C": SLATE_LIGHT}

    # 1. Standard Arrow (0, 32) / (0, 48)
    arrow_bar = [
        "........................",
        "........................",
        ".............##.........",
        ".............#B#........",
        ".............#BB#.......",
        "..############BBB#......",
        "..#BBBBBBBBBBBBBBB#.....",
        "..#CCCCCCCCCCCCCCCC#....",
        "..#BBBBBBBBBBBBBBB#.....",
        "..############BBB#......",
        ".............#BB#.......",
        ".............#B#........",
        ".............##.........",
        "........................",
        "........................",
        "........................",
    ]
    draw_pattern(img, 0, 32, arrow_bar, p_empty)
    draw_pattern(img, 0, 48, arrow_bar, {
        "#": OUTLINE, "B": CYAN_MID, "C": CYAN_BRIGHT
    })

    # 2. Macerator Gears (24, 32) / (24, 48)
    gear_bar = [
        "........................",
        "....##............##....",
        "..##BB##........##BB##..",
        "..#BBBB#...##...#BBBB#..",
        ".##B##B##.#BB#.##B##B##.",
        ".#BB##BB#.#CC#.#BB##BB#.",
        ".##B##B##..##..##B##B##.",
        "..#BBBB#........#BBBB#..",
        "..##BB##...##...##BB##..",
        "....##....#BB#....##....",
        ".........#CCCC#.........",
        "..........#BB#..........",
        "...........##...........",
        "........................",
        "........................",
        "........................",
    ]
    draw_pattern(img, 24, 32, gear_bar, p_empty)
    draw_pattern(img, 24, 48, gear_bar, {
        "#": OUTLINE, "B": CYAN_MID, "C": CYAN_GLOW
    })

    # 3. Compressor Pistons (48, 32) / (48, 48)
    comp_bar = [
        "........................",
        "..####################..",
        "..#BBBBBBBBBBBBBBBBBB#..",
        "..########BBBB########..",
        ".........#BBBB#.........",
        ".....##############.....",
        ".....#CCCCCCCCCCCC#.....",
        ".....##############.....",
        ".....#CCCCCCCCCCCC#.....",
        ".....##############.....",
        ".........#BBBB#.........",
        "..########BBBB########..",
        "..#BBBBBBBBBBBBBBBBBB#..",
        "..####################..",
        "........................",
        "........................",
    ]
    draw_pattern(img, 48, 32, comp_bar, p_empty)
    draw_pattern(img, 48, 48, comp_bar, {
        "#": OUTLINE, "B": STEEL_BRIGHT, "C": AMBER_BRIGHT
    })

    # 4. Extractor Tap (72, 32) / (72, 48)
    ext_bar = [
        "........................",
        "........................",
        "..############..........",
        "..#BBBBBBBBBB###........",
        "..#CCCCCCCCCCCC##.......",
        "..#BBBBBBBBBB#CC#.......",
        "..############CC#.......",
        ".............#CC#.......",
        ".............####.......",
        "..............##........",
        ".............#CC#.......",
        "............#CCCC#......",
        "............#CCCC#......",
        ".............####.......",
        "........................",
        "........................",
    ]
    draw_pattern(img, 72, 32, ext_bar, p_empty)
    draw_pattern(img, 72, 48, ext_bar, {
        "#": OUTLINE, "B": EMERALD_DARK, "C": EMERALD_BRIGHT
    })

    # 5. Smelt Flame (96, 32) / (96, 48)
    smelt_bar = [
        "........................",
        "...........##...........",
        "..........#BB#..........",
        ".........#BBBB#.........",
        "........#BBCCBB#........",
        ".......#BBCCCCBB#.......",
        "......#BBCCCCCCBB#......",
        ".....#BBCCWWWWCCBB#.....",
        ".....#BBCCWWWWCCBB#.....",
        ".....#BBCCCCCCCCBB#.....",
        "......#BBCCCCCCBB#......",
        ".......#BBBBBBBB#.......",
        "........########........",
        "....################....",
        "....#BBBBBBBBBBBBBB#....",
        "....################....",
    ]
    draw_pattern(img, 96, 32, smelt_bar, {
        "#": OUTLINE, "B": SLATE_DARK, "C": SLATE_MID, "W": SLATE_LIGHT
    })
    draw_pattern(img, 96, 48, smelt_bar, {
        "#": OUTLINE, "B": FLAME_RED, "C": FLAME_ORANGE, "W": FLAME_YELLOW
    })

    # 6. Energy Arc (120, 32) / (120, 48)
    arc_bar = [
        "........................",
        "........................",
        ".####..............####.",
        ".#AA#..............#AA#.",
        ".#AA#....##........#AA#.",
        ".#AA####BCC#..##...#AA#.",
        ".#AA#CCBB#CC##CC###AAA#.",
        ".#AA#....#CCCC#CCC#AAA#.",
        ".#AA#.....##CC##CC#AAA#.",
        ".#AA#.......##..###AAA#.",
        ".#AA#..............#AA#.",
        ".#AA#..............#AA#.",
        ".####..............####.",
        "........................",
        "........................",
        "........................",
    ]
    draw_pattern(img, 120, 32, arc_bar, {
        "#": OUTLINE, "A": SLATE_MID, "B": SLATE_DARK, "C": SLATE_LIGHT
    })
    draw_pattern(img, 120, 48, arc_bar, {
        "#": OUTLINE, "A": STEEL_BRIGHT, "B": CYAN_GLOW, "C": CYAN_BRIGHT
    })

    return img


def build_era_handbook() -> Image.Image:
    """
    §4.4 textures/item/era_handbook.png (16x16):
    Industrial slate-blue hardcover riveted manual with cyan circuit emblem & gold bookmark.
    """
    img = Image.new("RGBA", (16, 16), T)
    book = [
        "................",
        ".....#########..",
        "....#DRBBBBBB#..",
        "...#DDBSSSSSR#..",
        "..#DDBSSCSSSB#..",
        "..#DDBSCGCSSB#..",
        ".#DDBSSCCSSSB#..",
        ".#DDBSSSSCSSB#..",
        ".#DDBSSCCCSSB#..",
        ".#DDBRBBBBBRB#..",
        ".#DDDDDDDDDD#...",
        ".#DDWWWWWWWW#...",
        "..#DWWWPWWWW#...",
        "...###WYY###....",
        "......#YG#......",
        "......####......",
    ]
    draw_pattern(img, 0, 0, book, {
        "#": OUTLINE,
        "R": STEEL_BRIGHT,
        "B": SLATE_LIGHT,
        "S": SLATE_MID,
        "D": SLATE_DARK,
        "C": CYAN_BRIGHT,
        "G": CYAN_GLOW,
        "W": PAPER_BASE,
        "P": PAPER_SHADE,
        "Y": AMBER_MID,
    })
    # Gold bookmark ribbon tail highlight
    px(img, 7, 13, AMBER_BRIGHT)
    px(img, 8, 13, AMBER_MID)
    px(img, 7, 14, AMBER_GLOW)
    px(img, 8, 14, AMBER_BRIGHT)
    # Spine highlight pixels for unmistakable book binding
    px(img, 3, 4, SLATE_HIGHLIGHT)
    px(img, 2, 7, SLATE_HIGHLIGHT)
    px(img, 2, 9, SLATE_HIGHLIGHT)
    return img


def build_welcome_banner() -> Image.Image:
    """
    §4.5 textures/gui/illustrations/wiki_welcome_banner.png (240x64):
    Original industrial blueprint welcome banner for Wikiera.
    """
    w, h = 240, 64
    img = Image.new("RGBA", (w, h), BP_BG)

    # Blueprint grid (8px spacing)
    for x in range(0, w, 8):
        for y in range(0, h):
            px(img, x, y, BP_GRID)
    for y in range(0, h, 8):
        for x in range(0, w):
            px(img, x, y, BP_GRID)

    # Outer steel/cyan frame
    border_rect(img, 0, 0, w, h, OUTLINE)
    border_rect(img, 1, 1, w - 2, h - 2, CYAN_DEEP)
    border_rect(img, 3, 3, w - 6, h - 6, CYAN_MID)

    # Corner blueprint registration marks
    for cx, cy in [(6, 6), (w - 7, 6), (6, h - 7), (w - 7, h - 7)]:
        fill_rect(img, cx - 2, cy, 5, 1, CYAN_BRIGHT)
        fill_rect(img, cx, cy - 2, 1, 5, CYAN_BRIGHT)

    # Left decorative industrial emblem (gear + miniature handbook)
    ex, ey = 26, 32
    # Outer technical ring
    draw = ImageDraw.Draw(img)
    draw.ellipse((ex - 17, ey - 17, ex + 17, ey + 17), outline=CYAN_MID, width=1)
    draw.ellipse((ex - 14, ey - 14, ex + 14, ey + 14), fill=SLATE_DARK, outline=CYAN_BRIGHT, width=1)
    # 8 gear teeth
    for dx, dy in [(0, -18), (0, 18), (-18, 0), (18, 0), (-13, -13), (13, -13), (-13, 13), (13, 13)]:
        fill_rect(img, ex + dx - 1, ey + dy - 1, 3, 3, STEEL_BRIGHT)
    # Paste miniature handbook centered inside emblem
    hb = build_era_handbook()
    img.alpha_composite(hb, (ex - 8, ey - 8))

    # Decorative circuit traces extending right from emblem
    fill_rect(img, 46, 22, 16, 1, CYAN_MID)
    fill_rect(img, 46, 42, 12, 1, CYAN_MID)
    px(img, 62, 22, CYAN_GLOW)
    px(img, 58, 42, CYAN_GLOW)

    # Main Title: "WIKIERA" in crisp 2x pixel font with drop shadow
    draw_pixel_text(img, 67, 15, "WIKIERA", OUTLINE, scale=2)
    draw_pixel_text(img, 66, 14, "WIKIERA", STEEL_WHITE, scale=2)

    # Version badge next to title
    fill_rect(img, 130, 14, 34, 10, CYAN_DEEP)
    border_rect(img, 130, 14, 34, 10, CYAN_BRIGHT)
    draw_pixel_text(img, 134, 17, "V2.0.0", CYAN_GLOW, scale=1)

    # Subtitle
    draw_pixel_text(img, 66, 29, "ERA ECOSYSTEM TECHNICAL MANUAL", CYAN_BRIGHT, scale=1)

    # Horizontal divider line
    fill_rect(img, 66, 38, 156, 1, CYAN_MID)
    fill_rect(img, 66, 38, 48, 1, CYAN_GLOW)

    # Ecosystem discipline badges at bottom (MHERA / ECERA / TRERA / MNERA / CPERA)
    badges = [
        ("MHERA", CYAN_BRIGHT),
        ("ECERA", EMERALD_BRIGHT),
        ("TRERA", AMBER_BRIGHT),
        ("MNERA", (250, 204, 21, 255)),
        ("CPERA", (167, 139, 250, 255)),
    ]
    bx = 66
    for label, col in badges:
        fill_rect(img, bx, 44, 28, 10, BP_CARD)
        border_rect(img, bx, 44, 28, 10, col)
        fill_rect(img, bx + 1, 45, 2, 8, col)
        draw_pixel_text(img, bx + 5, 47, label, STEEL_WHITE, scale=1)
        bx += 32

    # Right schematic accent bars
    for i, bar_h in enumerate([10, 18, 14, 22, 12]):
        rx = 224 + (i % 2) * 4
        if i < 4:
            fill_rect(img, 172 + i * 13, 14, 10, 4, CYAN_DEEP)
            fill_rect(img, 172 + i * 13, 14, 4 + i, 4, CYAN_MID)

    return img


def build_eu_network_diagram() -> Image.Image:
    """
    §4.5 textures/gui/illustrations/eu_network_diagram.png (240x84):
    FE generator, splitter, storage and load. Keep the legacy texture ID for resource packs.
    """
    w, h = 240, 84
    img = Image.new("RGBA", (w, h), BP_BG)

    # Blueprint grid (8px)
    for x in range(0, w, 8):
        for y in range(0, h):
            px(img, x, y, BP_GRID)
    for y in range(0, h, 8):
        for x in range(0, w):
            px(img, x, y, BP_GRID)

    border_rect(img, 0, 0, w, h, OUTLINE)
    border_rect(img, 1, 1, w - 2, h - 2, CYAN_DEEP)

    # Header bar
    fill_rect(img, 2, 2, w - 4, 12, SLATE_DARK)
    fill_rect(img, 2, 13, w - 4, 1, CYAN_MID)
    draw_pixel_text(img, 8, 5, "FE POWER GRID", CYAN_GLOW, scale=1)
    draw_pixel_text(img, 148, 5, "COPPER > TIN BRANCH", EMERALD_BRIGHT, scale=1)

    # 4 Node Boxes connected by insulated cable arrows
    nodes = [
        (8, 22, 44, 34, "GENERATOR", "40 FE/t", CYAN_BRIGHT),
        (68, 22, 44, 34, "SPLITTER I", "128 FE/t", EMERALD_BRIGHT),
        (128, 22, 44, 34, "BATBOX", "160K FE", EMERALD_BRIGHT),
        (188, 22, 44, 34, "MACHINE", "8 FE/t", EMERALD_BRIGHT),
    ]

    for nx, ny, nw, nh, title, sub, accent in nodes:
        fill_rect(img, nx, ny, nw, nh, SLATE_DARK)
        border_rect(img, nx, ny, nw, nh, accent)
        fill_rect(img, nx + 1, ny + 1, nw - 2, 2, accent)
        title_x = nx + (nw - (4 * len(title) - 1)) // 2
        draw_pixel_text(img, title_x, ny + 7, title, STEEL_WHITE, scale=1)
        # Mini schematic icon strip
        fill_rect(img, nx + 5, ny + 15, nw - 10, 8, BP_BG)
        border_rect(img, nx + 5, ny + 15, nw - 10, 8, SLATE_LIGHT)
        fill_rect(img, nx + 7, ny + 17, nw - 16, 4, accent)
        # Sub-label
        sub_x = nx + (nw - (4 * len(sub) - 1)) // 2
        draw_pixel_text(img, sub_x, ny + 26, sub, accent, scale=1)

    # Connecting cables with directional flow arrows
    for cx in (52, 112, 172):
        # Cable jacket
        fill_rect(img, cx, 37, 16, 4, OUTLINE)
        fill_rect(img, cx, 38, 16, 2, CYAN_BRIGHT)
        # Arrowhead pointing right
        px(img, cx + 12, 36, CYAN_GLOW)
        px(img, cx + 13, 37, CYAN_GLOW)
        px(img, cx + 14, 38, CYAN_GLOW)
        px(img, cx + 14, 39, CYAN_GLOW)
        px(img, cx + 13, 40, CYAN_GLOW)
        px(img, cx + 12, 41, CYAN_GLOW)

    # Maximum aggregate cable throughput
    fill_rect(img, 6, 62, w - 12, 16, SLATE_DARK)
    border_rect(img, 6, 62, w - 12, 16, SLATE_LIGHT)
    draw_pixel_text(img, 12, 64, "CABLE", STEEL_WHITE)
    draw_pixel_text(img, 12, 71, "MAX FE/t", STEEL_WHITE)
    accents = [EMERALD_BRIGHT, CYAN_BRIGHT, AMBER_BRIGHT, CRIMSON_BRIGHT, FLUID_BRIGHT, EMERALD_GLOW]
    for tier, color in enumerate(accents, 1):
        center = 59 + (tier - 1) * 32
        throughput = str(128 * 4 ** (tier - 1))
        draw_pixel_text(img, center - 1, 64, str(tier), color)
        draw_pixel_text(img, center - 2 * len(throughput) + 1, 71, throughput, STEEL_WHITE)

    return img


def generate_all():
    (ASSETS / "gui" / "illustrations").mkdir(parents=True, exist_ok=True)
    (ASSETS / "item").mkdir(parents=True, exist_ok=True)

    outputs = [
        (ASSETS / "gui" / "wiki_frame.png", build_wiki_frame()),
        (ASSETS / "gui" / "wiki_widgets.png", build_wiki_widgets()),
        (ASSETS / "gui" / "wiki_slots.png", build_wiki_slots()),
        (ASSETS / "item" / "era_handbook.png", build_era_handbook()),
        (ASSETS / "gui" / "illustrations" / "wiki_welcome_banner.png", build_welcome_banner()),
        (ASSETS / "gui" / "illustrations" / "eu_network_diagram.png", build_eu_network_diagram()),
    ]
    for path, image in outputs:
        image.save(path)
        print(f"Generated {path.relative_to(ROOT)} ({image.width}x{image.height})")


if __name__ == "__main__":
    generate_all()
