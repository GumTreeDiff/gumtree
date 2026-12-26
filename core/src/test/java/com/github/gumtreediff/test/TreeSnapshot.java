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

package com.github.gumtreediff.test;

import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeMetrics;
import com.github.gumtreediff.tree.Type;
import com.github.gumtreediff.utils.Pair;

/** The state of a pair of trees at some point, to check that a later step leaves them unchanged. */
public final class TreeSnapshot {
    private final Pair<Tree, Tree> trees;
    private final List<NodeState> src;
    private final List<NodeState> dst;

    public TreeSnapshot(Pair<Tree, Tree> trees) {
        this.trees = trees;
        this.src = snapshot(trees.first);
        this.dst = snapshot(trees.second);
    }

    /** Fails if the trees are no longer in the state of this snapshot, naming the step that was run. */
    public void assertUnchangedAfter(String step) {
        assertUnchanged(step, "source", src, snapshot(trees.first));
        assertUnchanged(step, "destination", dst, snapshot(trees.second));
    }

    /** What a step could change in a node: its content, its links and its metrics. */
    private record NodeState(Tree node, Type type, String label, int pos, int length, Tree parent,
            List<Tree> children, Map<String, Object> metadata, int size, int height, int hash,
            int structureHash, int depth, int position) {
    }

    /**
     * The state of every node, in pre-order. Reading the metrics computes them if needed, so that
     * they are computed before the first step and a recomputation on changed trees shows up.
     * Trees do not override equals, so the nodes, parents and children are compared by identity.
     */
    private static List<NodeState> snapshot(Tree root) {
        List<NodeState> states = new ArrayList<>();
        for (Tree t : root.preOrder()) {
            TreeMetrics m = t.getMetrics();
            Map<String, Object> metadata = new LinkedHashMap<>();
            for (Iterator<Map.Entry<String, Object>> it = t.getMetadata(); it.hasNext(); ) {
                Map.Entry<String, Object> entry = it.next();
                metadata.put(entry.getKey(), entry.getValue());
            }
            states.add(new NodeState(t, t.getType(), t.getLabel(), t.getPos(), t.getLength(), t.getParent(),
                    List.copyOf(t.getChildren()), metadata, m.size, m.height, m.hash, m.structureHash,
                    m.depth, m.position));
        }
        return states;
    }

    private static void assertUnchanged(String step, String side, List<NodeState> before, List<NodeState> after) {
        for (int i = 0; i < Math.min(before.size(), after.size()); i++) {
            if (!before.get(i).equals(after.get(i))) {
                fail(String.format("After %s, the %s node %s changed:%n  before: %s%n  after:  %s",
                        step, side, path(before.get(i).node()), before.get(i), after.get(i)));
            }
        }
        if (before.size() != after.size()) {
            fail(String.format("After %s, the %s tree has %d nodes instead of %d",
                    step, side, after.size(), before.size()));
        }
    }

    /** The path of a node from its root, as accepted by Tree.getChild(String), or "root". */
    private static String path(Tree node) {
        List<String> positions = new ArrayList<>();
        for (Tree t = node; t.getParent() != null; t = t.getParent()) {
            positions.addFirst(Integer.toString(t.positionInParent()));
        }
        return positions.isEmpty() ? "root" : String.join(".", positions);
    }
}
