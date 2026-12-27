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

import com.github.gumtreediff.actions.Diff;
import com.github.gumtreediff.actions.NodeChange;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.SequenceAlgorithms;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A diff laid out side by side, independently of how it is displayed: the lines of both files
 * aligned in rows, the kind of change of each character, and the places to visit.
 */
public final class AlignedDiff {
    /** A stop only holds the changes starting within this number of rows, so that they show together. */
    public static final int MAX_STOP_ROWS = 20;

    public enum Side { SRC, DST }

    public enum Kind { DELETE, INSERT, UPDATE, MOVE }

    /** Offsets of a node in its file. */
    public record Range(int start, int end) {
        public static Range of(Tree tree) {
            return new Range(tree.getPos(), tree.getEndPos());
        }

        public boolean contains(int offset) {
            return start <= offset && offset < end;
        }
    }

    /** A changed node, whose range is null on the side where it does not exist. */
    public record Change(Kind kind, String node, Range src, Range dst) {
        public Range range(Side side) {
            return side == Side.SRC ? src : dst;
        }
    }

    /** Lines shown next to each other, -1 standing for a filler. */
    public record Row(int src, int dst) {
        public int line(Side side) {
            return side == Side.SRC ? src : dst;
        }
    }

    /** One side of a change, with its first and last rows. */
    public record End(Change change, Side side, int row, int lastRow) {
        public Range range() {
            return change.range(side);
        }
    }

    /**
     * A place to visit: the changes of both sides on consecutive rows. A run of changed rows has
     * several stops when changes start too far from its beginning to be seen from there.
     *
     * @param ends the ends of the changes that start there, from top to bottom
     */
    public record Stop(List<End> ends) {
        public int row() {
            return ends.getFirst().row();
        }

        /** The row where the last change starts. */
        public int lastRow() {
            return ends.getLast().row();
        }

        public List<Change> changes() {
            return ends.stream().map(End::change).distinct().toList();
        }

        /** The end of a change that is there, or null. */
        public End endOf(Change change) {
            return ends.stream().filter(end -> end.change() == change).findFirst().orElse(null);
        }
    }

    public final SourceText src;
    public final SourceText dst;
    public final List<Row> rows = new ArrayList<>();
    public final List<Stop> stops = new ArrayList<>();
    private final List<Change> changes = new ArrayList<>();
    /** The changes that exist in the destination, a node coming before the ones nested in it. */
    private final List<Change> dstChanges = new ArrayList<>();
    private final Kind[] srcKinds;
    private final Kind[] dstKinds;
    private final int[] srcRows;
    private final int[] dstRows;

    /** Lays out a tree diff. */
    public AlignedDiff(String srcText, String dstText, Diff diff) {
        this(new SourceText(srcText), new SourceText(dstText), srcText.length(), dstText.length());
        alignLines(new LineAnchors(src, dst, diff).find());
        collectChanges(diff);
        collectStops();
    }

    /** Lays out a diff of the lines, for the files that have no tree. */
    public AlignedDiff(String srcText, String dstText) {
        this(new SourceText(srcText), new SourceText(dstText), srcText.length(), dstText.length());
        alignLines(List.of());
        collectLineChanges();
        collectStops();
    }

    private AlignedDiff(SourceText src, SourceText dst, int srcLength, int dstLength) {
        this.src = src;
        this.dst = dst;
        srcKinds = new Kind[srcLength];
        dstKinds = new Kind[dstLength];
        srcRows = new int[src.lines().size()];
        dstRows = new int[dst.lines().size()];
    }

    public SourceText text(Side side) {
        return side == Side.SRC ? src : dst;
    }

    /** The changes that exist on a side, a node coming before the ones nested in it. */
    public List<Change> changes(Side side) {
        return side == Side.SRC ? changes.stream().filter(change -> change.src() != null).toList()
                : Collections.unmodifiableList(dstChanges);
    }

    /** Whether a row shows the same text on both sides. */
    public boolean isUnchanged(Row row) {
        return row.src() >= 0 && row.dst() >= 0
                && src.lines().get(row.src()).text().equals(dst.lines().get(row.dst()).text());
    }

    /** Kind of the innermost change covering an offset, or null. */
    public Kind kindAt(Side side, int offset) {
        return side == Side.SRC ? srcKinds[offset] : dstKinds[offset];
    }

    /** Index of another stop where a change has an end, or -1. */
    public int otherStop(Change change, Stop stop) {
        for (int i = 0; i < stops.size(); i++)
            if (stops.get(i) != stop && stops.get(i).endOf(change) != null)
                return i;
        return -1;
    }

    /** Puts the anchors on the same rows, and the identical lines between them. */
    private void alignLines(List<Row> anchors) {
        int srcLine = 0;
        int dstLine = 0;
        for (Row anchor : anchors) {
            alignIdenticalLines(srcLine, anchor.src(), dstLine, anchor.dst());
            addRow(anchor.src(), anchor.dst());
            srcLine = anchor.src() + 1;
            dstLine = anchor.dst() + 1;
        }
        alignIdenticalLines(srcLine, srcRows.length, dstLine, dstRows.length);
    }

    private void alignIdenticalLines(int srcStart, int srcLimit, int dstStart, int dstLimit) {
        // The last lines first, so that the blank lines stay with the code that follows them.
        int srcEnd = srcLimit;
        int dstEnd = dstLimit;
        while (srcEnd > srcStart && dstEnd > dstStart
                && src.lines().get(srcEnd - 1).text().equals(dst.lines().get(dstEnd - 1).text())) {
            srcEnd--;
            dstEnd--;
        }
        int srcLine = srcStart;
        int dstLine = dstStart;
        for (int[] match : SequenceAlgorithms.longestCommonSubsequence(src.lines().subList(srcStart, srcEnd),
                dst.lines().subList(dstStart, dstEnd), (a, b) -> a.text().equals(b.text()))) {
            addRows(srcLine, srcStart + match[0], dstLine, dstStart + match[1]);
            addRow(srcStart + match[0], dstStart + match[1]);
            srcLine = srcStart + match[0] + 1;
            dstLine = dstStart + match[1] + 1;
        }
        addRows(srcLine, srcEnd, dstLine, dstEnd);
        addRows(srcEnd, srcLimit, dstEnd, dstLimit);
    }

    private void addRows(int srcLine, int srcEnd, int dstLine, int dstEnd) {
        while (srcLine < srcEnd || dstLine < dstEnd)
            addRow(srcLine < srcEnd ? srcLine++ : -1, dstLine < dstEnd ? dstLine++ : -1);
    }

    private void addRow(int srcLine, int dstLine) {
        if (srcLine >= 0)
            srcRows[srcLine] = rows.size();
        if (dstLine >= 0)
            dstRows[dstLine] = rows.size();
        rows.add(new Row(srcLine, dstLine));
    }

    private void collectChanges(Diff diff) {
        // In pre-order, so that the changes nested in a node are painted over it.
        Map<NodeChange, Change> srcChanges = new HashMap<>();
        for (NodeChange change : diff.srcChanges())
            srcChanges.put(change, addChange(kind(change), change.node(), change.counterpart()));
        for (NodeChange change : diff.dstChanges()) {
            paint(dstKinds, Range.of(change.node()), kind(change));
            dstChanges.add(change.kind() == NodeChange.Kind.INSERTED
                    ? addChange(Kind.INSERT, null, change.node())
                    : srcChanges.get(new NodeChange(change.kind(), change.counterpart(), change.node())));
        }
    }

    private void collectStops() {
        List<End> ends = new ArrayList<>();
        for (Change change : changes)
            for (Side side : Side.values()) {
                Range range = change.range(side);
                if (range != null)
                    ends.add(new End(change, side, rowAt(side, range.start()),
                            rowAt(side, Math.max(range.start(), range.end() - 1))));
            }
        ends.sort(Comparator.comparingInt(End::row).thenComparing(End::side)
                .thenComparingInt(end -> end.range().start()));

        List<End> stop = List.of();
        int lastRow = 0;
        for (End end : ends) {
            if (stop.isEmpty() || end.row() > lastRow + 1 || end.row() - stop.getFirst().row() >= MAX_STOP_ROWS) {
                stop = new ArrayList<>();
                stops.add(new Stop(stop));
            }
            stop.add(end);
            lastRow = Math.max(lastRow, end.lastRow());
        }
    }

    private static Kind kind(NodeChange change) {
        return switch (change.kind()) {
            case DELETED -> Kind.DELETE;
            case INSERTED -> Kind.INSERT;
            case MOVED -> Kind.MOVE;
            case UPDATED -> Kind.UPDATE;
        };
    }

    /** Adds a change for each run of rows whose lines differ. */
    private void collectLineChanges() {
        int row = 0;
        while (row < rows.size()) {
            int start = row;
            while (row < rows.size() && !isUnchanged(rows.get(row)))
                row++;
            if (row > start)
                addLineChange(start, row);
            else
                row++;
        }
    }

    private void addLineChange(int startRow, int endRow) {
        Range srcRange = lineRange(Side.SRC, startRow, endRow);
        Range dstRange = lineRange(Side.DST, startRow, endRow);
        Kind kind = srcRange == null ? Kind.INSERT : dstRange == null ? Kind.DELETE : Kind.UPDATE;
        if (srcRange != null)
            paint(srcKinds, srcRange, kind);
        if (dstRange != null)
            paint(dstKinds, dstRange, kind);
        Change change = new Change(kind, count(endRow - startRow), srcRange, dstRange);
        changes.add(change);
        if (dstRange != null)
            dstChanges.add(change);
    }

    /** Range of the lines of a side in some rows, or null when they are all fillers. */
    private Range lineRange(Side side, int startRow, int endRow) {
        int first = rows.get(startRow).line(side);
        if (first < 0)
            return null;
        int last = first;
        for (int row = startRow + 1; row < endRow && rows.get(row).line(side) >= 0; row++)
            last = rows.get(row).line(side);
        SourceText.Line line = text(side).lines().get(last);
        return new Range(text(side).lines().get(first).start(), line.start() + line.text().length());
    }

    private static String count(int lines) {
        return lines == 1 ? "1 line" : lines + " lines";
    }

    private Change addChange(Kind kind, Tree srcTree, Tree dstTree) {
        Change change = new Change(kind,
                srcTree != null ? describe(srcTree, src) : describe(dstTree, dst),
                srcTree == null ? null : Range.of(srcTree), dstTree == null ? null : Range.of(dstTree));
        if (srcTree != null)
            paint(srcKinds, change.src(), kind);
        changes.add(change);
        return change;
    }

    private int rowAt(Side side, int offset) {
        int[] sideRows = side == Side.SRC ? srcRows : dstRows;
        return sideRows.length == 0 ? 0 : sideRows[text(side).lineAt(offset)];
    }

    private static void paint(Kind[] kinds, Range range, Kind kind) {
        int end = Math.min(range.end(), kinds.length);
        if (range.start() < end)
            Arrays.fill(kinds, range.start(), end, kind);
    }

    /**
     * Describes a node by its type and its label, the name it declares or uses, or else the
     * beginning of its text.
     */
    private static String describe(Tree tree, SourceText text) {
        String label = tree.getLabel();
        for (Tree child : tree.getChildren()) {
            if (!label.isBlank())
                break;
            if (isName(child))
                label = child.getLabel();
        }
        if (label.isBlank())
            label = text.excerpt(tree.getPos(), tree.getEndPos());
        label = label.strip().replaceAll("\\s+", " ");
        return label.isEmpty() ? tree.getType().name : tree.getType().name + ": " + label;
    }

    /** Whether a node is a name, like SimpleName or identifier, and not the name of a type. */
    private static boolean isName(Tree tree) {
        String type = tree.getType().name.toLowerCase();
        return (type.endsWith("name") || type.endsWith("identifier")) && !type.contains("type");
    }
}
