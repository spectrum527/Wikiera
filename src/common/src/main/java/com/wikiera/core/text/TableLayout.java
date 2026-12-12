package com.wikiera.core.text;

import com.wikiera.core.model.WikiBlock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;

/** Measures headers and body rows with the same font, padding and wrapping rules. */
public final class TableLayout {
    public static final int PADDING = 4;
    private final TextMetrics font;
    private final int[] widths;
    private final List<String> header;
    private final List<List<String>> rows;

    /** Allocates the available width, keeping short columns intact before wrapping longer ones. */
    public TableLayout(TextMetrics font, WikiBlock.Table table, int width) {
        this(font, table, width, UnaryOperator.identity());
    }

    /** Resolves inline labels once so measuring and painting use identical text. */
    public TableLayout(
            TextMetrics font, WikiBlock.Table table, int width, UnaryOperator<String> label) {
        this.font = font;
        int columns = table.headers().size();
        for (List<String> row : table.rows()) {
            columns = Math.max(columns, row.size());
        }
        widths = new int[columns];
        Arrays.fill(widths, 32);
        header = measure(table.headers(), label);
        rows = new ArrayList<>(table.rows().size());
        for (List<String> row : table.rows()) {
            rows.add(measure(row, label));
        }
        // Share the remaining space among the columns that still need it. A fixed minimum
        // per column would push the last columns outside the viewport at high GUI scales.
        int[] sorted = widths.clone();
        Arrays.sort(sorted);
        int remaining = width;
        for (int i = 0; i < columns; i++) {
            int share = remaining / (columns - i);
            if (sorted[i] >= share) {
                for (int c = 0; c < columns; c++) {
                    widths[c] = Math.min(widths[c], share);
                }
                break;
            }
            remaining -= sorted[i];
        }
        int spare = width - Arrays.stream(widths).sum();
        for (int c = 0; c < columns; c++) {
            int extra = spare / (columns - c);
            widths[c] += extra;
            spare -= extra;
        }
    }

    private List<String> measure(List<String> cells, UnaryOperator<String> label) {
        List<String> display = cells;
        for (int i = 0; i < cells.size(); i++) {
            String original = cells.get(i);
            String text = label.apply(original);
            if (!text.equals(original)) {
                if (display == cells) {
                    display = new ArrayList<>(cells);
                }
                display.set(i, text);
            }
            int natural =
                    text.indexOf('\n') < 0
                            ? font.fontWidth(text)
                            : text.lines().mapToInt(font::fontWidth).max().orElse(0);
            widths[i] = Math.max(widths[i], natural + 2 * PADDING);
        }
        return display;
    }

    /** Returns the number of columns, including any missing from the header. */
    public int columns() {
        return widths.length;
    }

    /** Width in pixels including both horizontal margins. */
    public int columnWidth(int column) {
        return widths[column];
    }

    /** Wrapped cell lines and the full row height, including borders and padding. */
    public record Row(List<List<String>> cells, int lineStep, int height) {}

    /** Wrapped column headings. */
    public Row header() {
        return wrap(header);
    }

    /** Wrapped data row at a zero-based index. */
    public Row row(int index) {
        return wrap(rows.get(index));
    }

    /**
     * Sizes a row to its tallest cell, keeping the original 16 pixels for a standard single line.
     */
    private Row wrap(List<String> values) {
        List<List<String>> cells = new ArrayList<>(values.size());
        int lines = 1;
        for (int c = 0; c < values.size(); c++) {
            List<String> wrapped =
                    font.wrapText(values.get(c), Math.max(1, widths[c] - 2 * PADDING));
            cells.add(wrapped);
            lines = Math.max(lines, wrapped.size());
        }
        int step = font.lineHeight() + 3;
        return new Row(cells, step, lines * step + 4);
    }
}
