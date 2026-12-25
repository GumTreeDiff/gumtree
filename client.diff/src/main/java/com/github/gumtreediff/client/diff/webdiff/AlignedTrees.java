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

package com.github.gumtreediff.client.diff.webdiff;

import com.github.gumtreediff.actions.Diff;
import com.github.gumtreediff.actions.model.Action;
import com.github.gumtreediff.actions.model.Move;
import com.github.gumtreediff.tree.Tree;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Both trees of a diff merged into a single list of rows, in preorder. The mapped nodes that stay
 * in place share a row. The deleted and inserted nodes have a row of their own, and the moved ones
 * have one at each of their two positions.
 */
final class AlignedTrees {

    /**
     * A row of the merged tree.
     *
     * @param src the source node, or null
     * @param dst the destination node, or null
     * @param updated whether the node is mapped to a node with another label
     * @param change whether a change starts here, false for the nodes deleted, inserted or moved
     *               along with their parent
     */
    record Row(int depth, Tree src, Tree dst, boolean updated, boolean change) {}

    private final Diff diff;
    private final Set<Tree> movedSrcs = new HashSet<>();
    private final List<Row> rows = new ArrayList<>();
    private final Map<Tree, Integer> srcRows = new HashMap<>();
    private final Map<Tree, Integer> dstRows = new HashMap<>();

    AlignedTrees(Diff diff) {
        this.diff = diff;
        for (Action action : diff.editScript)
            if (action instanceof Move)
                movedSrcs.add(action.getNode());
        build();
    }

    List<Row> rows() {
        return rows;
    }

    /** Index of the row holding the other position of a moved node, or -1 for the other rows. */
    int otherRow(Row row) {
        if (row.src() != null && row.dst() != null)
            return -1;
        Tree other = row.src() != null ? diff.mappings.getDstForSrc(row.src()) : diff.mappings.getSrcForDst(row.dst());
        if (other == null)
            return -1;
        return row.src() != null ? dstRows.get(other) : srcRows.get(other);
    }

    private void build() {
        Tree src = diff.src.getRoot();
        Tree dst = diff.dst.getRoot();
        // An explicit stack: the trees of long expressions are deep.
        Deque<Row> stack = new ArrayDeque<>();
        if (diff.mappings.getDstForSrc(src) == dst)
            stack.push(aligned(0, src, dst));
        else {
            stack.push(new Row(0, null, dst, isUpdated(null, dst), true));
            stack.push(new Row(0, src, null, isUpdated(src, null), true));
        }
        while (!stack.isEmpty()) {
            Row row = stack.pop();
            if (row.src() != null)
                srcRows.put(row.src(), rows.size());
            if (row.dst() != null)
                dstRows.put(row.dst(), rows.size());
            rows.add(row);
            children(row).reversed().forEach(stack::push);
        }
    }

    private List<Row> children(Row parent) {
        List<Row> children = new ArrayList<>();
        int depth = parent.depth() + 1;
        List<Tree> dsts = parent.dst() == null ? List.of() : parent.dst().getChildren();
        Map<Tree, Integer> positions = new HashMap<>();
        if (parent.src() != null)
            for (int i = 0; i < dsts.size(); i++)
                positions.put(dsts.get(i), i);
        int next = 0;
        for (Tree src : parent.src() == null ? List.<Tree>of() : parent.src().getChildren()) {
            Tree dst = diff.mappings.getDstForSrc(src);
            int position = dst == null || movedSrcs.contains(src) ? -1 : positions.getOrDefault(dst, -1);
            if (position < next) {
                children.add(alone(parent, src, null));
                continue;
            }
            while (next < position)
                children.add(alone(parent, null, dsts.get(next++)));
            children.add(aligned(depth, src, dst));
            next++;
        }
        while (next < dsts.size())
            children.add(alone(parent, null, dsts.get(next++)));
        return children;
    }

    private Row aligned(int depth, Tree src, Tree dst) {
        boolean updated = isUpdated(src, dst);
        return new Row(depth, src, dst, updated, updated);
    }

    /** A row for a node on one side only. */
    private Row alone(Row parent, Tree src, Tree dst) {
        boolean updated = isUpdated(src, dst);
        boolean change = updated || !followsParent(parent, src, dst);
        return new Row(parent.depth() + 1, src, dst, updated, change);
    }

    /** Whether a node was deleted, inserted or moved along with its parent. */
    private boolean followsParent(Row parent, Tree src, Tree dst) {
        if (parent.src() != null && parent.dst() != null)
            return false;
        Tree other = src != null ? diff.mappings.getDstForSrc(src) : diff.mappings.getSrcForDst(dst);
        Tree otherParent = src != null
                ? diff.mappings.getDstForSrc(parent.src()) : diff.mappings.getSrcForDst(parent.dst());
        if (other == null)
            return otherParent == null;
        return otherParent != null && other.getParent() == otherParent
                && !movedSrcs.contains(src != null ? src : other);
    }

    private boolean isUpdated(Tree src, Tree dst) {
        Tree before = src != null ? src : diff.mappings.getSrcForDst(dst);
        Tree after = dst != null ? dst : diff.mappings.getDstForSrc(src);
        return before != null && after != null && !before.getLabel().equals(after.getLabel());
    }
}
