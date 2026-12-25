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
 * Copyright 2026 Floréal Morandat <florealm@gmail.com>
 */

package com.github.gumtreediff.client.diff.webdiff;

import com.github.gumtreediff.actions.Diff;
import com.github.gumtreediff.actions.EditScript;
import com.github.gumtreediff.actions.SimplifiedChawatheScriptGenerator;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.DefaultTree;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.tree.TypeSet;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TestAlignedTrees {
    private final Tree src = node("root");
    private final Tree dst = node("root");
    private final MappingStore mappings = new MappingStore(src, dst);

    @Test
    void putsMappedNodesOnTheSameRow() {
        map(src, dst);
        map(child(src, "a"), child(dst, "a"));
        child(src, "old");
        child(dst, "new");
        map(child(src, "b"), child(dst, "c"));
        assertEquals(List.of("root = root", "  a = a", "* old -", "* - new", "* b = c"), rows());
    }

    @Test
    void marksOnlyTheRootOfADeletedOrInsertedSubtree() {
        map(src, dst);
        child(child(src, "a"), "b");
        child(child(dst, "c"), "d");
        assertEquals(List.of("root = root", "* a -", "  b -", "* - c", "  - d"), rows());
    }

    @Test
    void showsAMovedSubtreeAtBothPositions() {
        map(src, dst);
        Tree srcFrom = child(src, "from");
        Tree dstFrom = child(dst, "from");
        map(srcFrom, dstFrom);
        Tree srcMoved = child(srcFrom, "m");
        map(child(src, "to"), child(dst, "to"));
        Tree dstMoved = child(dst.getChild(1), "m");
        map(srcMoved, dstMoved);
        map(child(srcMoved, "n"), child(dstMoved, "n"));
        assertEquals(List.of("root = root", "  from = from", "* m - 5", "  n - 6",
                "  to = to", "* - m 2", "  - n 3"), rows());
    }

    @Test
    void marksANodeKeptFromADeletedParent() {
        map(src, dst);
        Tree deleted = child(src, "x");
        map(child(deleted, "k"), child(dst, "k"));
        assertEquals(List.of("root = root", "* x -", "* k - 3", "* - k 2"), rows());
    }

    @Test
    void showsBothRootsWhenTheyAreNotMapped() {
        map(child(src, "a"), child(dst, "a"));
        assertEquals(List.of("* root -", "* a - 3", "* - root", "* - a 1"), rows());
    }

    /** The rows as text: a star when a change starts there, both labels, and the row of the other position. */
    private List<String> rows() {
        EditScript script = new SimplifiedChawatheScriptGenerator().computeActions(mappings);
        AlignedTrees trees = new AlignedTrees(new Diff(context(src), context(dst), mappings, script));
        return IntStream.range(0, trees.rows().size()).mapToObj(i -> {
            AlignedTrees.Row row = trees.rows().get(i);
            String nodes = row.src() == null ? "- " + row.dst().getLabel()
                    : row.src().getLabel() + (row.dst() == null ? " -" : " = " + row.dst().getLabel());
            int other = trees.otherRow(row);
            String prefix = i == 0 && !row.change() ? "" : row.change() ? "* " : "  ";
            return prefix + nodes + (other < 0 ? "" : " " + other);
        }).toList();
    }

    private void map(Tree a, Tree b) {
        mappings.addMapping(a, b);
    }

    private static Tree child(Tree parent, String label) {
        Tree child = node(label);
        parent.addChild(child);
        return child;
    }

    private static Tree node(String label) {
        return new DefaultTree(TypeSet.type("node"), label);
    }

    private static TreeContext context(Tree root) {
        TreeContext context = new TreeContext();
        context.setRoot(root);
        return context;
    }
}
