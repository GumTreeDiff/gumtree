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
 * along with GumTree. If not, see <http://www.gnu.org/licenses/>.
 *
 * Copyright 2022 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */
package com.github.gumtreediff.gen.treesitterng;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

public class AbstractTreeSitterNgGeneratorTest {
    private final PythonTreeSitterNgTreeGenerator generator = new PythonTreeSitterNgTreeGenerator();

    @Test
    public void testLfOffsetConsistency() throws IOException {
        // Line 1: "x = 1\n" (5 chars + 1 LF = 6 bytes)
        // Line 2: "y = 2"
        String content = "x = 1\ny = 2";
        TreeContext ctx = generator.generateFrom().string(content);

        // Find the second assignment (y = 2)
        // Root (module) -> children[1] (expression_statement)
        Tree yAssignment = ctx.getRoot().getChild(1);
        assertEquals("expression_statement", yAssignment.getType().name);
        assertEquals(6, yAssignment.getPos(), "Line 2 should start at byte offset 6 for LF content");
    }

    @Test
    public void testCrlfOffsetConsistency() throws IOException {
        // Line 1: "x = 1\r\n" (5 chars + 2 CRLF = 7 bytes)
        // Line 2: "y = 2"
        String content = "x = 1\r\ny = 2";
        TreeContext ctx = generator.generateFrom().string(content);

        Tree yAssignment = ctx.getRoot().getChild(1);
        assertEquals("expression_statement", yAssignment.getType().name);
        assertEquals(7, yAssignment.getPos(), "Line 2 should start at byte offset 7 for CRLF content");
    }

    @Test
    public void testMultiByteOffsetConsistency() throws IOException {
        // Line 1: "# 🐍\n"
        // '#' (1) + ' ' (1) + '🐍' (2 UTF-16 chars, surrogate pair) + '\n' (1) = 5 chars total
        // Line 2: "x = 1"
        // Offsets must be char-based (UTF-16 code units) to match how the rest of GumTree
        // (e.g. AbstractJdtVisitor, AlignedDiff) indexes source text, not UTF-8 bytes.
        String content = "# 🐍\nx = 1";
        TreeContext ctx = generator.generateFrom().string(content);

        Tree xAssignment = ctx.getRoot().getChild(1);
        assertEquals("expression_statement", xAssignment.getType().name);
        assertEquals(5, xAssignment.getPos(),
                "Line 2 should start at char offset 5 after a surrogate-pair emoji and LF");
    }

    @Test
    public void testMultiByteOffsetOnSameLine() throws IOException {
        // 'é' is 2 UTF-8 bytes but 1 char, so y is at char offset 9 (byte offset 10)
        String content = "s = \"é\"; y = 1";
        TreeContext ctx = generator.generateFrom().string(content);
        assertSourceRanges(content, ctx.getRoot());
        Tree y = findFirst(ctx.getRoot(), "identifier", "y");
        assertNotNull(y);
        assertEquals(9, y.getPos());
        assertEquals(content.length(), ctx.getRoot().getEndPos());
    }

    @Test
    public void testSurrogatePairOffsetOnSameLine() throws IOException {
        // '🐍' is 4 UTF-8 bytes but 2 chars
        String content = "s = \"🐍\"; y = 1";
        TreeContext ctx = generator.generateFrom().string(content);
        assertSourceRanges(content, ctx.getRoot());
        assertEquals(10, findFirst(ctx.getRoot(), "identifier", "y").getPos());
    }

    @Test
    public void testMultiLineLabel() throws IOException {
        String content = "def f():\n    x = \"\"\"first\n    second\"\"\"\n";
        TreeContext ctx = generator.generateFrom().string(content);
        assertSourceRanges(content, ctx.getRoot());
        Tree string = findFirst(ctx.getRoot(), "string", null);
        assertNotNull(string);
        assertEquals("\"\"\"first\n    second\"\"\"", string.getLabel());
    }

    @Test
    public void testMultiLineLabelCrlf() throws IOException {
        String content = "def f():\r\n    x = \"\"\"é\r\n    second\"\"\"\r\n";
        TreeContext ctx = generator.generateFrom().string(content);
        assertSourceRanges(content, ctx.getRoot());
        assertEquals("\"\"\"é\r\n    second\"\"\"", findFirst(ctx.getRoot(), "string", null).getLabel());
    }

    @Test
    public void testByteOrderMark() throws IOException {
        // tree-sitter-ng TSParser.parseString drops U+FEFF, which shifted all the following nodes
        String content = "﻿x = 1\ny = 2";
        TreeContext ctx = generator.generateFrom().string(content);
        assertSourceRanges(content, ctx.getRoot());
        assertEquals(1, findFirst(ctx.getRoot(), "identifier", "x").getPos());
        assertEquals(7, findFirst(ctx.getRoot(), "identifier", "y").getPos());
    }

    @Test
    public void testFlattenedAndAncestorRules() throws IOException {
        // the rules ignore parentheses, commas and = inside default_parameter
        String content = "def g(a=1):\n    print(f\"a {b} c\", 'é')\n";
        TreeContext ctx = generator.generateFrom().string(content);
        assertSourceRanges(content, ctx.getRoot());
        // only the strings that contain code keep their children
        assertTrue(findFirst(ctx.getRoot(), "string", "'é'").isLeaf());
        Tree string = findFirst(ctx.getRoot(), "string", "");
        assertEquals("string_start", string.getChild(0).getType().name);
        assertEquals("a ", string.getChild(1).getLabel());
        assertEquals("b", string.getChild("2.0").getLabel());
        assertEquals(" c", string.getChild(3).getLabel());
        assertNull(findFirst(ctx.getRoot(), "(", null));
        assertNull(findFirst(ctx.getRoot(), ",", null));
        Tree defaultParameter = findFirst(ctx.getRoot(), "default_parameter", null);
        assertEquals(2, defaultParameter.getChildren().size());
    }

    private static void assertSourceRanges(String content, Tree root) {
        for (Tree t : root.preOrder()) {
            assertTrue(t.getPos() >= 0 && t.getEndPos() <= content.length(), t.toString());
            if (t.isLeaf() && !t.getLabel().isEmpty())
                assertEquals(content.substring(t.getPos(), t.getEndPos()), t.getLabel(), t.toString());
        }
    }

    private static Tree findFirst(Tree root, String type, String label) {
        for (Tree t : root.preOrder())
            if (t.getType().name.equals(type) && (label == null || label.equals(t.getLabel())))
                return t;
        return null;
    }
}
