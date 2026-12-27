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

package com.github.gumtreediff.client.diff;

import com.github.gumtreediff.client.diff.AlignedDiff.Change;
import com.github.gumtreediff.client.diff.AlignedDiff.End;
import com.github.gumtreediff.client.diff.AlignedDiff.Kind;
import com.github.gumtreediff.client.diff.AlignedDiff.Range;
import com.github.gumtreediff.client.diff.AlignedDiff.Row;
import com.github.gumtreediff.client.diff.AlignedDiff.Side;
import com.github.gumtreediff.client.diff.AlignedDiff.Stop;
import com.github.gumtreediff.utils.SequenceAlgorithms;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes the rows of an aligned diff for an HTML table, with a row for each pair of lines. The
 * long runs of unchanged rows are either left out or in their own body, that the script of the
 * page folds.
 */
final class HtmlDiffTable {
    /** Unchanged rows that stay visible around the changes. */
    private static final int CONTEXT_ROWS = 3;
    /** Fewer rows are not worth folding. */
    private static final int MIN_FOLDED_ROWS = 5;
    /** The changed characters are only marked in the updates whose texts are not longer than this. */
    private static final int MAX_MARKED_LENGTH = 200;

    private final AlignedDiff diff;
    /** The sides to show: only one when the file does not exist on the other one. */
    private final List<Side> sides;
    private final boolean withAllLines;
    private final Map<Change, Integer> ids = new IdentityHashMap<>();
    private final BitSet srcMarks;
    private final BitSet dstMarks;
    private final StringBuilder html = new StringBuilder();

    HtmlDiffTable(AlignedDiff diff, List<Side> sides, boolean withAllLines) {
        this.diff = diff;
        this.sides = sides;
        this.withAllLines = withAllLines;
        srcMarks = new BitSet();
        dstMarks = new BitSet();
        for (Side side : Side.values())
            for (Change change : diff.changes(side))
                if (change.src() != null && change.dst() != null && ids.putIfAbsent(change, ids.size()) == null
                        && change.kind() == Kind.UPDATE)
                    markUpdatedCharacters(change);
    }

    /** Returns the bodies of the table. */
    String write() {
        int[] stopEnds = new int[diff.rows.size()];
        BitSet visible = visibleRows(stopEnds);
        List<SideWriter> writers = sides.stream().map(SideWriter::new).toList();
        int row = 0;
        while (row < diff.rows.size()) {
            boolean folded = !visible.get(row);
            int end = folded ? visible.nextSetBit(row) : visible.nextClearBit(row);
            if (end < 0 || end > diff.rows.size())
                end = diff.rows.size();
            if (folded) {
                String text = end - row + " unchanged lines";
                html.append(withAllLines ? "<tbody class=\"unfold\">" : "<tbody class=\"omitted\">")
                        .append("<tr><td colspan=\"").append(2 * sides.size()).append("\">")
                        .append(withAllLines ? "<button type=\"button\">" + text + "</button>"
                                : text + " (not included)")
                        .append("</td></tr></tbody>\n");
                if (!withAllLines) {
                    row = end;
                    continue;
                }
            }
            html.append(folded ? "<tbody class=\"folded\">\n" : "<tbody>\n");
            for (; row < end; row++) {
                html.append(stopEnds[row] == 0 ? "<tr>" : "<tr data-stop=\"" + stopEnds[row] + "\">");
                for (SideWriter writer : writers)
                    writer.writeCells(diff.rows.get(row));
                html.append("</tr>\n");
            }
            html.append("</tbody>\n");
        }
        return html.toString();
    }

    /**
     * Finds the rows to show: the changed ones, including those that only differ by their layout
     * or by something the tree ignores, and their context. Also gives, for each row where a stop
     * starts, the number of rows down to its last change.
     */
    private BitSet visibleRows(int[] stopEnds) {
        int count = diff.rows.size();
        BitSet changed = new BitSet(count);
        for (int row = 0; row < count; row++)
            if (!diff.isUnchanged(diff.rows.get(row)))
                changed.set(row);
        for (Stop stop : diff.stops) {
            stopEnds[stop.row()] = stop.lastRow() - stop.row() + 1;
            for (End end : stop.ends())
                changed.set(end.row(), end.lastRow() + 1);
        }

        BitSet visible = new BitSet(count);
        for (int row = changed.nextSetBit(0); row >= 0; row = changed.nextSetBit(row + 1))
            visible.set(Math.max(0, row - CONTEXT_ROWS), Math.min(count, row + CONTEXT_ROWS + 1));
        for (int row = visible.nextClearBit(0); row < count; row = visible.nextClearBit(row)) {
            int end = visible.nextSetBit(row);
            if (end < 0)
                end = count;
            if (end - row < MIN_FOLDED_ROWS)
                visible.set(row, end);
            row = end;
        }
        return visible;
    }

    /** Marks the characters that differ in an update, unless its texts have little in common. */
    private void markUpdatedCharacters(Change change) {
        String srcText = text(Side.SRC, change.src());
        String dstText = text(Side.DST, change.dst());
        int length = Math.max(srcText.length(), dstText.length());
        if (length == 0 || length > MAX_MARKED_LENGTH)
            return;
        List<int[]> common = SequenceAlgorithms.longestCommonSubsequence(srcText, dstText);
        if (common.size() * 2 < length)
            return;
        srcMarks.set(change.src().start(), change.src().start() + srcText.length());
        dstMarks.set(change.dst().start(), change.dst().start() + dstText.length());
        for (int[] match : common) {
            srcMarks.clear(change.src().start() + match[0]);
            dstMarks.clear(change.dst().start() + match[1]);
        }
    }

    /** The text of a node that is on one line, or an empty string. */
    private String text(Side side, Range range) {
        SourceText text = diff.text(side);
        if (text.lines().isEmpty())
            return "";
        SourceText.Line line = text.lines().get(text.lineAt(range.start()));
        int start = range.start() - line.start();
        int end = range.end() - line.start();
        return start <= end && end <= line.text().length() ? line.text().substring(start, end) : "";
    }

    /** Writes the cells of a side, from its first row to its last one. */
    private final class SideWriter {
        private final Side side;
        private final BitSet marks;
        private final List<Change> changes;
        private int next;
        /** The changes covering the current position, a node coming before the ones nested in it. */
        private List<Change> covering = new ArrayList<>();

        SideWriter(Side side) {
            this.side = side;
            marks = side == Side.SRC ? srcMarks : dstMarks;
            // The sort is stable: a node stays before the ones nested in it that start with it.
            changes = diff.changes(side).stream()
                    .sorted((a, b) -> Integer.compare(a.range(side).start(), b.range(side).start())).toList();
        }

        void writeCells(Row row) {
            int index = row.line(side);
            if (index < 0) {
                html.append("<td class=\"no\"></td><td class=\"no\"></td>");
                return;
            }
            html.append("<td data-n=\"").append(index + 1).append("\"></td><td class=\"")
                    .append(side == Side.SRC ? "src" : "dst").append("\">");
            writeLine(diff.text(side).lines().get(index));
            html.append("</td>");
        }

        private void writeLine(SourceText.Line line) {
            String text = line.text();
            // The changes are not painted over the indentation, nor over the spaces ending the line.
            int first = text.length() - text.stripLeading().length();
            int last = text.stripTrailing().length();
            List<Change> open = List.of();
            boolean marked = false;
            for (int i = 0; i < text.length(); i++) {
                int offset = line.start() + i;
                List<Change> wanted = i >= first && i < last ? changesAt(offset) : List.of();
                boolean mark = marks.get(offset);
                if (mark != marked || !wanted.equals(open)) {
                    if (marked)
                        html.append("</b>");
                    switchTo(open, wanted);
                    if (mark)
                        html.append("<b>");
                    open = wanted;
                    marked = mark;
                }
                append(text.charAt(i));
            }
            if (marked)
                html.append("</b>");
            switchTo(open, List.of());
        }

        /** Returns the changes covering an offset, which must not be before the one of the last call. */
        private List<Change> changesAt(int offset) {
            boolean starts = next < changes.size() && changes.get(next).range(side).start() <= offset;
            boolean ends = false;
            for (Change change : covering)
                ends |= change.range(side).end() <= offset;
            if (!starts && !ends)
                return covering;
            List<Change> updated = new ArrayList<>(covering);
            for (; next < changes.size() && changes.get(next).range(side).start() <= offset; next++)
                updated.add(changes.get(next));
            updated.removeIf(change -> change.range(side).end() <= offset);
            covering = updated;
            return updated;
        }

        /** Closes and opens the elements, keeping those that both lists start with. */
        private void switchTo(List<Change> open, List<Change> wanted) {
            int kept = 0;
            while (kept < open.size() && kept < wanted.size() && open.get(kept) == wanted.get(kept))
                kept++;
            html.append("</span>".repeat(open.size() - kept));
            for (Change change : wanted.subList(kept, wanted.size())) {
                html.append("<span class=\"").append(cssClass(change.kind()));
                Integer id = ids.get(change);
                if (id != null)
                    html.append("\" data-c=\"").append(id);
                html.append("\">");
            }
        }
    }

    private static String cssClass(Kind kind) {
        return switch (kind) {
            case DELETE -> "del";
            case INSERT -> "add";
            case UPDATE -> "upd";
            case MOVE -> "mv";
        };
    }

    private void append(char c) {
        switch (c) {
            case '<' -> html.append("&lt;");
            case '>' -> html.append("&gt;");
            case '&' -> html.append("&amp;");
            default -> html.append(c);
        }
    }
}
