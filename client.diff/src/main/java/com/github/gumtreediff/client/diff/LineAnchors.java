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
import com.github.gumtreediff.client.diff.AlignedDiff.Row;
import com.github.gumtreediff.tree.Tree;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds the lines of two files to show next to each other, those where the same mapped nodes start
 * or end. As a line is only shown once and in order, not all of them can be: the nodes that have not
 * moved come first, then the moved ones.
 */
final class LineAnchors {
    /** Weight of a node that has not moved, more than all the moved ones together. */
    private static final long UNMOVED = 1L << 32;

    private final SourceText src;
    private final SourceText dst;
    private final Diff diff;
    private final Map<Row, Long> weights = new HashMap<>();

    LineAnchors(SourceText src, SourceText dst, Diff diff) {
        this.src = src;
        this.dst = dst;
        this.diff = diff;
    }

    /** The anchors, both of their lines being in increasing order. */
    List<Row> find() {
        if (src.lines().isEmpty() || dst.lines().isEmpty())
            return List.of();
        weighLines();
        return heaviestChain();
    }

    private void weighLines() {
        Set<Tree> moved = new HashSet<>();
        for (NodeChange change : diff.srcChanges())
            if (change.kind() == NodeChange.Kind.MOVED)
                moved.add(change.node());
        for (Tree srcNode : diff.src.getRoot().preOrder()) {
            // The nodes of a moved subtree have moved with it.
            if (moved.contains(srcNode.getParent()))
                moved.add(srcNode);
            Tree dstNode = diff.mappings.getDstForSrc(srcNode);
            if (dstNode == null || srcNode.getLength() == 0 || dstNode.getLength() == 0)
                continue;
            long weight = moved.contains(srcNode) ? 1 : UNMOVED;
            addWeight(srcNode.getPos(), dstNode.getPos(), weight);
            addWeight(srcNode.getEndPos() - 1, dstNode.getEndPos() - 1, weight);
        }
    }

    private void addWeight(int srcOffset, int dstOffset, long weight) {
        weights.merge(new Row(src.lineAt(srcOffset), dst.lineAt(dstOffset)), weight, Long::sum);
    }

    /** The heaviest set of rows where the lines of both sides increase. */
    private List<Row> heaviestChain() {
        List<Row> candidates = new ArrayList<>(weights.keySet());
        // The rows of a source line come from the last one, so that none follows another.
        candidates.sort(Comparator.comparingInt(Row::src).thenComparing(Row::dst, Comparator.reverseOrder()));
        // A Fenwick tree, giving the heaviest chain that ends before a destination line.
        Chain[] heaviest = new Chain[dst.lines().size() + 1];
        for (Row row : candidates) {
            Chain previous = null;
            for (int i = row.dst(); i > 0; i -= i & -i)
                previous = heavier(previous, heaviest[i]);
            Chain chain = new Chain(row, previous, weights.get(row) + (previous == null ? 0 : previous.weight()));
            for (int i = row.dst() + 1; i < heaviest.length; i += i & -i)
                heaviest[i] = heavier(heaviest[i], chain);
        }
        Chain best = null;
        for (int i = heaviest.length - 1; i > 0; i -= i & -i)
            best = heavier(best, heaviest[i]);
        List<Row> rows = new ArrayList<>();
        for (Chain chain = best; chain != null; chain = chain.previous())
            rows.add(chain.last());
        return rows.reversed();
    }

    private static Chain heavier(Chain first, Chain second) {
        return first == null || (second != null && second.weight() > first.weight()) ? second : first;
    }

    private record Chain(Row last, Chain previous, long weight) {}
}
