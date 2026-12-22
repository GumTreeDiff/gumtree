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

import com.github.gumtreediff.actions.Diff;
import com.github.gumtreediff.actions.TreeClassifier;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.SequenceAlgorithms;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * A diff laid out side by side, independently of how it is displayed: the lines of both files
 * aligned in rows, the kind of change of each character, and the places to visit.
 */
final class AlignedDiff {
    enum Side { SRC, DST }

    enum Kind { DELETE, INSERT, UPDATE, MOVE }

    /** Offsets of a node in its file. */
    record Range(int start, int end) {
        static Range of(Tree tree) {
            return new Range(tree.getPos(), tree.getEndPos());
        }

        boolean contains(int offset) {
            return start <= offset && offset < end;
        }
    }

    /** A changed node, whose range is null on the side where it does not exist. */
    record Change(Kind kind, String node, Range src, Range dst) {
        Range range(Side side) {
            return side == Side.SRC ? src : dst;
        }
    }

    /** Lines shown next to each other, -1 standing for a filler. */
    record Row(int src, int dst) {
        int line(Side side) {
            return side == Side.SRC ? src : dst;
        }
    }

    /** One side of a change, to visit. */
    record Stop(Change change, Side side, int row) {}

    final SourceText src;
    final SourceText dst;
    final List<Row> rows = new ArrayList<>();
    final List<Stop> stops = new ArrayList<>();
    private final Kind[] srcKinds;
    private final Kind[] dstKinds;
    private final int[] srcRows;
    private final int[] dstRows;

    /** Lays out a tree diff. */
    AlignedDiff(String srcText, String dstText, Diff diff) {
        this(new SourceText(srcText), new SourceText(dstText), srcText.length(), dstText.length());
        collectChanges(diff);
    }

    /** Lays out a diff of the lines, for the files that have no tree. */
    AlignedDiff(String srcText, String dstText) {
        this(new SourceText(srcText), new SourceText(dstText), srcText.length(), dstText.length());
        collectLineChanges();
    }

    private AlignedDiff(SourceText src, SourceText dst, int srcLength, int dstLength) {
        this.src = src;
        this.dst = dst;
        srcKinds = new Kind[srcLength];
        dstKinds = new Kind[dstLength];
        srcRows = new int[src.lines().size()];
        dstRows = new int[dst.lines().size()];
        alignLines();
    }

    SourceText text(Side side) {
        return side == Side.SRC ? src : dst;
    }

    /** Kind of the innermost change covering an offset, or null. */
    Kind kindAt(Side side, int offset) {
        return side == Side.SRC ? srcKinds[offset] : dstKinds[offset];
    }

    /** The same change on the other side, or null when it has no stop there. */
    Stop counterpart(Stop stop) {
        for (Stop other : stops)
            if (other.change() == stop.change() && other.side() != stop.side())
                return other;
        return null;
    }

    private void alignLines() {
        int srcLine = 0;
        int dstLine = 0;
        for (int[] match : SequenceAlgorithms.longestCommonSubsequence(src.lines(), dst.lines(),
                (a, b) -> a.text().equals(b.text()))) {
            addRows(srcLine, match[0], dstLine, match[1]);
            addRow(match[0], match[1]);
            srcLine = match[0] + 1;
            dstLine = match[1] + 1;
        }
        addRows(srcLine, srcRows.length, dstLine, dstRows.length);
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
        TreeClassifier classifier = diff.createRootNodesClassifier();
        // In pre-order, so that the changes nested in a node are painted over it.
        for (Tree t : diff.src.getRoot().preOrder()) {
            if (classifier.getMovedSrcs().contains(t))
                addChange(Kind.MOVE, t, diff.mappings.getDstForSrc(t));
            if (classifier.getUpdatedSrcs().contains(t))
                addChange(Kind.UPDATE, t, diff.mappings.getDstForSrc(t));
            if (classifier.getDeletedSrcs().contains(t))
                addChange(Kind.DELETE, t, null);
        }
        for (Tree t : diff.dst.getRoot().preOrder()) {
            if (classifier.getMovedDsts().contains(t))
                paint(dstKinds, Range.of(t), Kind.MOVE);
            if (classifier.getUpdatedDsts().contains(t))
                paint(dstKinds, Range.of(t), Kind.UPDATE);
            if (classifier.getInsertedDsts().contains(t)) {
                paint(dstKinds, Range.of(t), Kind.INSERT);
                addChange(Kind.INSERT, null, t);
            }
        }
        stops.sort(Comparator.comparingInt(Stop::row)
                .thenComparing(Stop::side)
                .thenComparingInt(s -> s.change().range(s.side()).start()));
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

    private boolean isUnchanged(Row row) {
        return row.src() >= 0 && row.dst() >= 0
                && src.lines().get(row.src()).text().equals(dst.lines().get(row.dst()).text());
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
        stops.add(new Stop(change, srcRange != null ? Side.SRC : Side.DST, startRow));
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

    private void addChange(Kind kind, Tree srcTree, Tree dstTree) {
        Change change = new Change(kind,
                srcTree != null ? describe(srcTree, src) : describe(dstTree, dst),
                srcTree == null ? null : Range.of(srcTree), dstTree == null ? null : Range.of(dstTree));
        int srcRow = -1;
        if (srcTree != null) {
            paint(srcKinds, change.src(), kind);
            srcRow = rowAt(Side.SRC, change.src().start());
            stops.add(new Stop(change, Side.SRC, srcRow));
        }
        // Both sides are visited at once when they are next to each other.
        if (dstTree != null && rowAt(Side.DST, change.dst().start()) != srcRow)
            stops.add(new Stop(change, Side.DST, rowAt(Side.DST, change.dst().start())));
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
