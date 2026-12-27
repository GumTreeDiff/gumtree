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

import com.github.gumtreediff.client.diff.AlignedDiff;
import com.github.gumtreediff.client.diff.AlignedDiff.Change;
import com.github.gumtreediff.client.diff.AlignedDiff.End;
import com.github.gumtreediff.client.diff.AlignedDiff.Kind;
import com.github.gumtreediff.client.diff.AlignedDiff.Range;
import com.github.gumtreediff.client.diff.AlignedDiff.Side;
import com.github.gumtreediff.client.diff.AlignedDiff.Stop;
import com.github.gumtreediff.client.diff.SourceText;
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
    /** The change whose other end was reached last, to go back to the first one, or null. */
    private Change followed;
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
            visit(Math.min(current + 1, diff.stops.size() - 1), null);
        else if (key.isChar('p'))
            visit(Math.max(current - 1, 0), null);
        else if (key.isChar('m'))
            goToOtherSide();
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

    /** Goes to a stop, on a given change or on its first one when it is null. */
    private void visit(int index, Change change) {
        if (index < 0 || index >= diff.stops.size())
            return;
        current = index;
        followed = change;
        Stop stop = diff.stops.get(index);
        // Its changes must all show, with some context above when there is room.
        if (stop.row() < top || stop.lastRow() >= top + height)
            scrollTo(Math.max(stop.row() - height / 3, Math.min(stop.row(), stop.lastRow() - height + 1)));
        End end = change == null ? stop.ends().getFirst() : stop.endOf(change);
        side = end.side();
        reveal(end);
    }

    /** Scrolls sideways only as far as needed to show a change, or its beginning when it is long. */
    private void reveal(End changeEnd) {
        Range range = changeEnd.range();
        int start = columnOf(changeEnd.side(), range.start(), range.start());
        int end = columnOf(changeEnd.side(), range.start(), range.end());
        left = Math.max(0, Math.min(start, end - width));
        if (left > 0)
            left = Math.min(start, left + HORIZONTAL_STEP);
    }

    /** Goes to the other end of the first change that has one at another stop, or back. */
    private void goToOtherSide() {
        if (current < 0)
            return;
        Stop stop = diff.stops.get(current);
        for (Change change : followed != null ? List.of(followed) : stop.changes()) {
            int other = diff.otherStop(change, stop);
            if (other >= 0) {
                visit(other, change);
                return;
            }
        }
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
        return isCurrent(offsetSide, offset) ? style.reversed() : style;
    }

    /** Whether an offset is in one of the changes of the current stop, including their other ends. */
    private boolean isCurrent(Side offsetSide, int offset) {
        if (current < 0)
            return false;
        for (End end : diff.stops.get(current).ends()) {
            Range range = end.change().range(offsetSide);
            if (range != null && range.contains(offset))
                return true;
        }
        return false;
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
        else
            parts.add((current + 1) + "/" + diff.stops.size() + "  " + describe(diff.stops.get(current)));
        if (!notice.isEmpty())
            parts.add(notice);
        parts.add((diff.stops.isEmpty() ? "" : "n/p change  m other end  ") + appKeys);
        return String.join("  |  ", parts);
    }

    /** The change of a stop, or its first line and the number of changes of each kind. */
    private String describe(Stop stop) {
        List<Change> changes = stop.changes();
        if (changes.size() == 1) {
            Change change = changes.getFirst();
            String node = CharWidth.truncateWithEllipsis(change.node(), MAX_NODE_WIDTH, TruncatePosition.END);
            return change.kind().name().toLowerCase() + " " + lines(change) + "  " + node;
        }
        List<String> counts = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            long count = changes.stream().filter(change -> change.kind() == kind).count();
            if (count > 0)
                counts.add(count + " " + pastTense(kind));
        }
        End first = stop.ends().getFirst();
        return lineNumber(first.side(), first.range()) + "  " + String.join(", ", counts);
    }

    private static String pastTense(Kind kind) {
        return switch (kind) {
            case DELETE -> "deleted";
            case INSERT -> "inserted";
            case UPDATE -> "updated";
            case MOVE -> "moved";
        };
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
