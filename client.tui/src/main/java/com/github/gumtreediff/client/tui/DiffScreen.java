/*
 * This file is part of GumTree.
 *
 * GumTree is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * GumTree is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with GumTree.  If not, see <http://www.gnu.org/licenses/>.
 *
 * Copyright 2026 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.client.tui;

import com.github.gumtreediff.client.tui.AlignedDiff.Change;
import com.github.gumtreediff.client.tui.AlignedDiff.Kind;
import com.github.gumtreediff.client.tui.AlignedDiff.Range;
import com.github.gumtreediff.client.tui.AlignedDiff.Side;
import com.github.gumtreediff.client.tui.AlignedDiff.Stop;
import dev.tamboui.buffer.Buffer;
import dev.tamboui.layout.Rect;
import dev.tamboui.style.Color;
import dev.tamboui.style.Style;
import dev.tamboui.terminal.Frame;
import dev.tamboui.text.CharWidth;
import dev.tamboui.text.CharWidth.TruncatePosition;
import dev.tamboui.tui.event.KeyEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * The screen of the terminal diff: both files side by side, or one at a time in a narrow
 * terminal, with a title above and the current change below.
 */
final class DiffScreen {
    private static final int TAB_SIZE = 4;
    private static final int MIN_SPLIT_WIDTH = 80;
    private static final int HORIZONTAL_STEP = 8;
    private static final int MAX_NODE_WIDTH = 50;
    private static final Style GUTTER = Style.EMPTY.dim();

    private final AlignedDiff diff;
    private final String srcName;
    private final String dstName;
    /** Position of the file among the changed ones, or an empty string. */
    private final String position;
    /** What the user should know about this diff, or an empty string. */
    private final String notice;
    /** Help on the keys handled by the application. */
    private final String appKeys;
    /** Index of the current stop, or -1 before the first one. */
    private int current = -1;
    /** The side shown in a narrow terminal. */
    private Side side = Side.DST;
    private int top;
    private int left;
    // Size of the text areas in the last frame, to scroll by page and to reveal a change.
    private int height = 1;
    private int width = 1;

    DiffScreen(AlignedDiff diff, String srcName, String dstName, String position, String notice,
               String appKeys) {
        this.diff = diff;
        this.srcName = srcName;
        this.dstName = dstName;
        this.position = position;
        this.notice = notice;
        this.appKeys = appKeys;
    }

    /** Applies a key, and tells whether it is a known one. */
    boolean handle(KeyEvent key) {
        if (key.isChar('n'))
            visit(Math.min(current + 1, diff.stops.size() - 1));
        else if (key.isChar('p'))
            visit(Math.max(current - 1, 0));
        else if (key.isChar('m'))
            followMove();
        else if (key.isFocusNext())
            side = side == Side.SRC ? Side.DST : Side.SRC;
        else if (key.isUp() || key.isChar('k'))
            scrollTo(top - 1);
        else if (key.isDown() || key.isChar('j'))
            scrollTo(top + 1);
        else if (key.isPageUp())
            scrollTo(top - height);
        else if (key.isPageDown() || key.isChar(' '))
            scrollTo(top + height);
        else if (key.isHome() || key.isChar('g'))
            scrollTo(0);
        else if (key.isEnd() || key.isChar('G'))
            scrollTo(diff.rows.size());
        else if (key.isLeft() || key.isChar('h'))
            left = Math.max(0, left - HORIZONTAL_STEP);
        else if (key.isRight() || key.isChar('l'))
            left += HORIZONTAL_STEP;
        else
            return false;
        return true;
    }

    private void visit(int index) {
        if (index < 0 || index >= diff.stops.size())
            return;
        current = index;
        Stop stop = diff.stops.get(index);
        side = stop.side();
        if (stop.row() < top || stop.row() >= top + height)
            scrollTo(stop.row() - height / 3);
        reveal(stop);
    }

    /** Scrolls sideways only as far as needed to show a change, or its beginning when it is long. */
    private void reveal(Stop stop) {
        Range range = stop.change().range(stop.side());
        int start = columnOf(stop.side(), range.start(), range.start());
        int end = columnOf(stop.side(), range.start(), range.end());
        left = Math.max(0, Math.min(start, end - width));
        if (left > 0)
            left = Math.min(start, left + HORIZONTAL_STEP);
    }

    private void followMove() {
        if (current < 0)
            return;
        Stop other = diff.counterpart(diff.stops.get(current));
        if (other != null)
            visit(diff.stops.indexOf(other));
    }

    private void scrollTo(int row) {
        top = Math.max(0, Math.min(row, diff.rows.size() - height));
    }

    /** Column of an offset, or the end of the line of the given start when it is on another line. */
    private int columnOf(Side offsetSide, int start, int offset) {
        SourceText text = diff.text(offsetSide);
        if (text.lines().isEmpty())
            return 0;
        SourceText.Line line = text.lines().get(text.lineAt(start));
        int end = Math.min(offset - line.start(), line.text().length());
        return expandTabs(line.text().substring(0, end), 0).columns();
    }

    void render(Frame frame) {
        Rect area = frame.area();
        if (area.height() < 3 || area.width() < 1)
            return;
        height = area.height() - 2;
        // The terminal may have grown since the last scroll.
        scrollTo(top);
        if (area.width() >= MIN_SPLIT_WIDTH) {
            int half = (area.width() - 1) / 2;
            renderPane(frame.buffer(), Side.SRC, 0, half);
            for (int y = 0; y <= height; y++)
                frame.buffer().setString(half, y, "│", y == 0 ? Bars.STYLE : GUTTER);
            renderPane(frame.buffer(), Side.DST, half + 1, area.width() - half - 1);
        } else
            renderPane(frame.buffer(), side, 0, area.width());
        Bars.render(frame.buffer(), 0, area.height() - 1, area.width(), status(), TruncatePosition.END);
    }

    private void renderPane(Buffer buffer, Side paneSide, int x, int paneWidth) {
        // The end of a path, with the name of the file, matters the most.
        Bars.render(buffer, x, 0, paneWidth, paneSide == Side.SRC ? srcName : dstName, TruncatePosition.START);
        SourceText text = diff.text(paneSide);
        int digits = String.valueOf(text.lines().size()).length();
        width = Math.max(1, paneWidth - digits - 1);
        // A buffer of its own clips the lines on both sides, including half of a wide character.
        Buffer pane = Buffer.empty(new Rect(0, 0, width, height));
        for (int y = 0; y < height && top + y < diff.rows.size(); y++) {
            int line = diff.rows.get(top + y).line(paneSide);
            if (line < 0)
                continue;
            buffer.setString(x, y + 1, String.format("%" + digits + "d", line + 1), GUTTER);
            renderLine(pane, y, paneSide, text.lines().get(line));
        }
        buffer.merge(pane, x + digits + 1, 1);
    }

    private void renderLine(Buffer pane, int y, Side lineSide, SourceText.Line line) {
        String text = line.text();
        int column = 0;
        int start = 0;
        while (start < text.length() && column - left < width) {
            Style style = styleAt(lineSide, line.start() + start);
            int end = start + 1;
            while (end < text.length() && styleAt(lineSide, line.start() + end).equals(style))
                end++;
            Expanded expanded = expandTabs(text.substring(start, end), column);
            pane.setString(column - left, y, expanded.text(), style);
            column = expanded.columns();
            start = end;
        }
    }

    private Style styleAt(Side offsetSide, int offset) {
        Kind kind = diff.kindAt(offsetSide, offset);
        Style style = kind == null ? Style.EMPTY : Style.EMPTY.fg(color(kind));
        if (current >= 0) {
            Range range = diff.stops.get(current).change().range(offsetSide);
            if (range != null && range.contains(offset))
                return style.reversed();
        }
        return style;
    }

    private static Color color(Kind kind) {
        return switch (kind) {
            case DELETE -> Color.RED;
            case INSERT -> Color.GREEN;
            case UPDATE -> Color.YELLOW;
            case MOVE -> Color.BLUE;
        };
    }

    private String status() {
        List<String> parts = new ArrayList<>();
        if (!position.isEmpty())
            parts.add(position);
        if (diff.stops.isEmpty())
            parts.add("No changes");
        else if (current < 0)
            parts.add(diff.stops.size() + (diff.stops.size() == 1 ? " place to visit" : " places to visit"));
        else {
            Change change = diff.stops.get(current).change();
            String node = CharWidth.truncateWithEllipsis(change.node(), MAX_NODE_WIDTH, TruncatePosition.END);
            parts.add((current + 1) + "/" + diff.stops.size() + "  " + change.kind().name().toLowerCase()
                    + " " + lines(change) + "  " + node);
        }
        if (!notice.isEmpty())
            parts.add(notice);
        parts.add((diff.stops.isEmpty() ? "" : "n/p change  m other side  ") + appKeys);
        return String.join("  |  ", parts);
    }

    private String lines(Change change) {
        String srcLine = change.src() == null ? "" : lineNumber(Side.SRC, change.src());
        String dstLine = change.dst() == null ? "" : lineNumber(Side.DST, change.dst());
        return srcLine.isEmpty() || dstLine.isEmpty() ? srcLine + dstLine : srcLine + " → " + dstLine;
    }

    private String lineNumber(Side lineSide, Range range) {
        return "L" + (diff.text(lineSide).lineAt(range.start()) + 1);
    }

    /** A text without tabs, and the column where it ends. */
    private record Expanded(String text, int columns) {}

    private static Expanded expandTabs(String text, int column) {
        StringBuilder expanded = new StringBuilder();
        String[] parts = text.split("\t", -1);
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                int spaces = TAB_SIZE - column % TAB_SIZE;
                expanded.append(" ".repeat(spaces));
                column += spaces;
            }
            expanded.append(parts[i]);
            column += CharWidth.of(parts[i]);
        }
        return new Expanded(expanded.toString(), column);
    }
}
