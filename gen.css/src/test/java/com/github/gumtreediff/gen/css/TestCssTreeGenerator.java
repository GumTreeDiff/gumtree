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
import com.github.gumtreediff.tree.TreeValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.params.provider.Arguments.arguments;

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
        assertEquals(12, tree.getMetrics().size);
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
        assertEquals("Helvetica, sans-serif", text(input, body.getChild(1).getChild(1)));
        Tree ul = root.getChild(1);
        assertEquals("ul li", text(input, ul.getChild(0)));
        assertEquals("color", text(input, ul.getChild(1)).substring(0, 5));
        assertEquals("black", text(input, ul.getChild(1).getChild(1)));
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

    @Test
    public void testLeftOutText() throws Exception {
        String input = "@charset \"a\"; @media print /* b */ { /* c */ d { e: f !important } }"
                + "@page { g: h; @top-left { i: j } }";
        assertEquals(List.of(input, "@charset \"a\";",
                "@media print /* b */ { /* c */ d { e: f !important } }", "@media print /* b */", "/* c */",
                "d { e: f !important }", "d", "e: f !important", "e", "f !important",
                "@page { g: h; @top-left { i: j } }", "@page", "g: h", "g", "h",
                "@top-left { i: j }", "@top-left", "i: j", "i", "j"),
                texts(parse(input), input));
    }

    static Stream<Arguments> provideDifferentCodes() {
        return Stream.of(
                arguments("a { b: c }", "a { b: d }"),
                arguments("a { b: c }", "a { b: c !important }"),
                arguments("@media print { a { b: c } }", "@media screen { a { b: c } }"),
                arguments("@media print { a { b: c } }", "a { b: c }"),
                arguments("@media print { a { b: c } } d { e: f }", "@media print { a { b: c } d { e: f } }"),
                arguments("@font-face { a: b }", "@font-face { a: c }"),
                arguments("@font-face { a: b }", "@page { a: b }"),
                arguments("@page :first { a: b }", "@page :left { a: b }"),
                arguments("@page { @top-left { a: b } }", "@page { @top-right { a: b } }"),
                arguments("@keyframes a { from { b: c } }", "@keyframes d { from { b: c } }"),
                arguments("@keyframes a { from { b: c } }", "@keyframes a { to { b: c } }"),
                arguments("@supports (a: b) { c { d: e } }", "@supports (a: f) { c { d: e } }"),
                arguments("@layer a { b { c: d } }", "@layer e { b { c: d } }"),
                arguments("@layer a;", "@layer b;"),
                arguments("@namespace a url(b);", "@namespace a url(c);"),
                arguments("@import \"a\";", "@import \"b\";"),
                arguments("@import \"a\" print;", "@import \"a\" screen;"),
                arguments("@charset \"a\"; b { c: d }", "@charset \"e\"; b { c: d }"),
                arguments("@property --a { syntax: \"b\"; inherits: true }",
                        "@property --a { syntax: \"c\"; inherits: true }"),
                arguments("@container (a: b) { c { d: e } }", "@container (a: f) { c { d: e } }"),
                arguments("@viewport { a: b }", "@viewport { a: c }"),
                arguments("a { b: c; d { e: f } }", "a { b: c; d { e: g } }"),
                arguments("a { b: c; & d { e: f } }", "a { b: c; & g { e: f } }"),
                arguments("/* a */ b { c: d }", "/* e */ b { c: d }"),
                arguments("a b { c: d }", "a > b { c: d }"),
                arguments("a { b: \"c\" }", "a { b: 'c' }"),
                arguments("a { b: #fff }", "a { b: #000 }"),
                arguments("a { *b: c }", "a { b: c }"),
                arguments("a { *b: c; d: e }", "a { *b: c; d: f }"),
                arguments("a { --b: c }", "a { --b: d }"),
                arguments("a:not(b) { c: d }", "a:is(b) { c: d }"));
    }

    @ParameterizedTest
    @MethodSource("provideDifferentCodes")
    public void testDifferentCodesHaveDifferentTrees(String src, String dst) throws IOException {
        assertFalse(parse(src).isIsomorphicTo(parse(dst)));
    }

    private static Tree parse(String input) throws IOException {
        TreeContext context = new CssTreeGenerator().generateFrom().string(input);
        new TreeValidator().validate(context);
        return context.getRoot();
    }

    private static List<String> texts(Tree root, String input) {
        List<String> texts = new ArrayList<>();
        for (Tree tree : root.preOrder())
            texts.add(input.substring(tree.getPos(), tree.getEndPos()));
        return texts;
    }
}
