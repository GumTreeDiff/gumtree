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
 * Copyright 2016 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.gen.css;

import com.github.gumtreediff.gen.SyntaxException;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import org.junit.jupiter.api.Test;

import java.io.*;

import static org.junit.jupiter.api.Assertions.*;

public class TestCssTreeGenerator {
    @Test
    public void testSimple() throws Exception {
        String input = "@import url(\"bluish.css\") projection, tv;\n"
                + "body {\n"
                + "\tfont-size: 11pt;\n"
                + "}\n"
                + "ul li {\n"
                + "\tbackground-color: black;\n"
                + "}";
        TreeContext ctx = new CssTreeGenerator().generateFrom().string(input);
        Tree tree = ctx.getRoot();
        assertEquals(10, tree.getMetrics().size);
    }

    @Test
    public void testPositions() throws Exception {
        String input = "body {\n"
                + "\tfont-family: Helvetica, sans-serif;\n"
                + "}\n"
                + "\n"
                + "ul li {\n"
                + "  color: black;\n"
                + "}\n";
        TreeContext ctx = new CssTreeGenerator().generateFrom().string(input);
        Tree root = ctx.getRoot();
        assertEquals(0, root.getPos());
        Tree body = root.getChild(0);
        assertEquals("body {\n\tfont-family: Helvetica, sans-serif;\n}", text(input, body));
        assertEquals("body", text(input, body.getChild(0)));
        assertEquals("font-family: Helvetica, sans-serif", text(input, body.getChild(1)));
        assertEquals("Helvetica, sans-serif", text(input, body.getChild(1).getChild(0)));
        Tree ul = root.getChild(1);
        assertEquals("ul li", text(input, ul.getChild(0)));
        assertEquals("color", text(input, ul.getChild(1)).substring(0, 5));
        assertEquals("black", text(input, ul.getChild(1).getChild(0)));
    }

    @Test
    public void testEmptyStyleSheet() throws Exception {
        Tree root = new CssTreeGenerator().generateFrom().string("").getRoot();
        assertEquals(0, root.getPos());
        assertEquals(0, root.getLength());
    }

    private static String text(String input, Tree tree) {
        return input.substring(tree.getPos(), tree.getEndPos());
    }

    @Test
    public void badSyntax() {
        String input = ".foo \"toto {\nfont-size: 11pt;\n}";
        assertThrows(SyntaxException.class, () -> new CssTreeGenerator().generateFrom().string(input));
    }
}
