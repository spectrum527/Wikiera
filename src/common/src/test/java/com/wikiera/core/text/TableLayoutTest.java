package com.wikiera.core.text;

import static org.junit.jupiter.api.Assertions.*;

import com.wikiera.core.model.WikiBlock;

import org.junit.jupiter.api.Test;

import java.util.List;

class TableLayoutTest {
    private final TextMetrics font =
            new TextMetrics() {
                public int fontWidth(String text) {
                    return text.codePoints().map(c -> c < 128 ? 5 : 9).sum();
                }

                public int lineHeight() {
                    return 9;
                }

                public String plainSubstrByWidth(String text, int width) {
                    int end = 0;
                    while (end < text.length()) {
                        int point = text.codePointAt(end);
                        width -= point < 128 ? 5 : 9;
                        if (width < 0) {
                            break;
                        }
                        end += Character.charCount(point);
                    }
                    return text.substring(0, end);
                }
            };

    @Test
    void tankTableKeepsBothColumnsAndExpandsEachRowIndependently() {
        var header = List.of("参数项", "数值与规则");
        var shortRow = List.of("流体容量", "24,000 mB");
        var label = List.of("主动传输间隔与上限", "每 8 刻执行 1 次，单槽按数量传输 100 / 400 / 1,000 mB");
        var warning = List.of("拆卸注意", "破坏或拆下储罐会掉落已安装的升级，但内部留存液体会清空，搬迁前需先排空");
        var table = new WikiBlock.Table(header, List.of(shortRow, label, warning));
        for (int width : new int[] {128, 234, 326, 540}) {
            var layout = new TableLayout(font, table, width);
            assertEquals(width, layout.columnWidth(0) + layout.columnWidth(1));
            for (int i = -1; i < table.rows().size(); i++) {
                var values = i < 0 ? header : table.rows().get(i);
                var row = i < 0 ? layout.header() : layout.row(i);
                for (int c = 0; c < values.size(); c++) {
                    var lines = row.cells().get(c);
                    assertEquals(
                            values.get(c).replace(" ", ""),
                            String.join("", lines).replace(" ", ""));
                    for (String line : lines) {
                        assertTrue(font.fontWidth(line) <= layout.columnWidth(c) - 8);
                    }
                    assertTrue(row.height() >= lines.size() * row.lineStep() + 4);
                }
            }
            assertEquals(16, layout.row(0).height());
            if (width == 326) {
                assertEquals(28, layout.row(2).height());
            }
            if (width == 128) {
                assertTrue(layout.row(1).cells().get(0).size() > 1);
            }
        }
    }

    @Test
    void wrapsEnglishWordsLongIdsExplicitBreaksAndSupplementaryCharacters() {
        assertEquals(List.of("Power", "supply"), font.wrapText("Power supply", 40));
        assertEquals(List.of("item_", "name"), font.wrapText("item_name", 25));
        assertEquals(List.of("a", "", "b", ""), font.wrapText("a\r\n\nb\n", 20));
        assertEquals(List.of("𠀀", "甲"), font.wrapText("𠀀甲", 2));
    }

    @Test
    void measuresResolvedLabelsAndExplicitLinesInsteadOfMarkup() {
        var table =
                new WikiBlock.Table(
                        List.of("Name", "Value"),
                        List.of(List.of("§<link;mhera:tank;Tank>", "first line\nsecond line")));
        var layout = new TableLayout(font, table, 100, RichTextParser::toPlainText);
        assertEquals(List.of("Tank"), layout.row(0).cells().get(0));
        assertEquals(28, layout.row(0).height());
        assertTrue(layout.columnWidth(0) < layout.columnWidth(1));
    }

    @Test
    void narrowRaggedTablesKeepTheLastColumnAndWrapTheHeader() {
        var headers = List.of("Voltage tier", "Maximum voltage", "A", "B", "C");
        var table =
                new WikiBlock.Table(
                        headers, List.of(List.of("1", "32 EU/p", "", "", "", "D"), List.of()));
        var layout = new TableLayout(font, table, 109);
        assertEquals(6, layout.columns());
        int width = 0;
        for (int i = 0; i < layout.columns(); i++) {
            width += layout.columnWidth(i);
        }
        assertEquals(109, width);
        assertTrue(layout.header().height() > 16);
        assertEquals(16, layout.row(1).height());
        assertEquals(
                0, new TableLayout(font, new WikiBlock.Table(List.of(), List.of()), 128).columns());
    }
}
