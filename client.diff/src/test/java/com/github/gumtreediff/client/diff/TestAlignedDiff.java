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
import com.github.gumtreediff.actions.SimplifiedChawatheScriptGenerator;
import com.github.gumtreediff.client.diff.AlignedDiff.Row;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.tree.TypeSet;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class TestAlignedDiff {
    private static final String SRC = "f {\n  a\n  b\n}\n\n";

    private final TreeContext src = new TreeContext();
    private final TreeContext dst = new TreeContext();

    @Test
    void alignsTheEndsOfAnUnmovedNodeRatherThanMovedLines() {
        // a and b are extracted from f into g.
        String dstText = "f {\n  g\n}\ng {\n  a\n  b\n}\n\n";
        Tree srcRoot = root(src, SRC);
        Tree srcF = node(src, srcRoot, "f", SRC, "f {", "}");
        Tree srcA = node(src, srcF, "a", SRC, "a", "a");
        Tree srcB = node(src, srcF, "b", SRC, "b", "b");
        Tree dstRoot = root(dst, dstText);
        Tree dstF = node(dst, dstRoot, "f", dstText, "f {", "}");
        node(dst, dstF, "call", dstText, "g", "g");
        Tree dstG = node(dst, dstRoot, "g", dstText, "g {", "b\n}");
        Tree dstA = node(dst, dstG, "a", dstText, "a", "a");
        Tree dstB = node(dst, dstG, "b", dstText, "b", "b");

        assertEquals(List.of(new Row(0, 0), new Row(1, 1), new Row(2, -1), new Row(3, 2),
                        new Row(-1, 3), new Row(-1, 4), new Row(-1, 5), new Row(-1, 6), new Row(4, 7)),
                rows(SRC, dstText, srcRoot, dstRoot, srcF, dstF, srcA, dstA, srcB, dstB));
    }

    @Test
    void alignsMovedLinesWhenTheyFitBetweenTheUnmovedOnes() {
        // b goes into a new block: its line changes, but it is still between a and the end of f.
        String dstText = "f {\n  a\n  if {\n    b\n  }\n}\n\n";
        Tree srcRoot = root(src, SRC);
        Tree srcF = node(src, srcRoot, "f", SRC, "f {", "}");
        Tree srcA = node(src, srcF, "a", SRC, "a", "a");
        Tree srcB = node(src, srcF, "b", SRC, "b", "b");
        Tree dstRoot = root(dst, dstText);
        Tree dstF = node(dst, dstRoot, "f", dstText, "f {", "\n}");
        Tree dstA = node(dst, dstF, "a", dstText, "a", "a");
        Tree dstIf = node(dst, dstF, "if", dstText, "if {", "}");
        Tree dstB = node(dst, dstIf, "b", dstText, "b", "b");

        assertEquals(List.of(new Row(0, 0), new Row(1, 1), new Row(-1, 2), new Row(2, 3), new Row(-1, 4),
                        new Row(3, 5), new Row(4, 6)),
                rows(SRC, dstText, srcRoot, dstRoot, srcF, dstF, srcA, dstA, srcB, dstB));
    }

    @Test
    void alignsIdenticalLinesThatHaveNoNode() {
        String srcText = "a\n// comment\nb\n";
        String dstText = "a\n// new\n// comment\nb\n";
        Tree srcRoot = root(src, srcText);
        Tree srcB = node(src, srcRoot, "b", srcText, "b", "b");
        Tree dstRoot = root(dst, dstText);
        Tree dstB = node(dst, dstRoot, "b", dstText, "b\n", "b");

        assertEquals(List.of(new Row(0, 0), new Row(-1, 1), new Row(1, 2), new Row(2, 3)),
                rows(srcText, dstText, srcRoot, dstRoot, srcB, dstB));
    }

    @Test
    void keepsTheBlankLinesWithTheCodeThatFollowsThem() {
        String srcText = "a\n\n\nb\n";
        String dstText = "a\nc\n\nb\n";
        Tree srcRoot = root(src, srcText);
        Tree srcA = node(src, srcRoot, "a", srcText, "a", "a");
        Tree srcB = node(src, srcRoot, "b", srcText, "b", "b");
        Tree dstRoot = root(dst, dstText);
        Tree dstA = node(dst, dstRoot, "a", dstText, "a", "a");
        node(dst, dstRoot, "c", dstText, "c", "c");
        Tree dstB = node(dst, dstRoot, "b", dstText, "b", "b");

        assertEquals(List.of(new Row(0, 0), new Row(1, 1), new Row(2, 2), new Row(3, 3)),
                rows(srcText, dstText, srcRoot, dstRoot, srcA, dstA, srcB, dstB));
    }

    @Test
    void alignsEmptyFiles() {
        assertEquals(List.of(new Row(-1, 0)), rows("", "a\n", root(src, ""), root(dst, "a\n")));
    }

    private static Tree root(TreeContext context, String text) {
        Tree root = context.createTree(TypeSet.type("root"));
        root.setLength(text.length());
        context.setRoot(root);
        return root;
    }

    /** Adds a node, from the first occurrence of a text to the end of the next one of another. */
    private static Tree node(TreeContext context, Tree parent, String type, String text, String first, String last) {
        Tree node = context.createTree(TypeSet.type(type));
        node.setPos(text.indexOf(first));
        node.setLength(text.indexOf(last, node.getPos()) + last.length() - node.getPos());
        node.setParentAndUpdateChildren(parent);
        return node;
    }

    private List<Row> rows(String srcText, String dstText, Tree... mapped) {
        MappingStore mappings = new MappingStore(src.getRoot(), dst.getRoot());
        for (int i = 0; i < mapped.length; i += 2)
            mappings.addMapping(mapped[i], mapped[i + 1]);
        Diff diff = new Diff(src, dst, mappings, new SimplifiedChawatheScriptGenerator().computeActions(mappings));
        return new AlignedDiff(srcText, dstText, diff).rows;
    }
}
