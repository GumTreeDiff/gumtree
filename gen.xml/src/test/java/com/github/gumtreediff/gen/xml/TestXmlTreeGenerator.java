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
 * Copyright 2023 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.gen.xml;

import com.github.gumtreediff.tree.*;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.tree.TreeValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.params.provider.Arguments.arguments;

public class TestXmlTreeGenerator {
    @Test
    public void testSimpleSyntax() throws IOException {
        String input = "<students>\n"
                + "    <list>Students list</list>\n"
                + "    <student name=\"foo\"/>\n"
                + "    <student name=\"bar\"/>\n"
                + "    <student name=\"baz\"/>\n"
                + "</student>";
        Tree t = new XmlTreeGenerator().generateFrom().string(input).getRoot();
        assertEquals(List.of("list", "student", "student", "student"),
                t.getChild(0).getChildren().stream().skip(1).map(child -> child.getChild(0).getLabel()).toList());
    }

    @Test
    public void testXmlDeclaration() throws IOException {
        String input = "<?xml version=\"1.0\" encoding=\"utf-8\"?><root><foo arg=\"bar\"/><baz></baz></root>";
        Tree t = new XmlTreeGenerator().generateFrom().string(input).getRoot();
        assertEquals(List.of("xml-instruction", "xml-element"),
                t.getChildren().stream().map(child -> child.getType().name).toList());
    }

    @Test
    public void testPositions() throws IOException {
        String input = "<?xml version=\"1.0\"?>\n<!-- a -->\n<b c=\"d\" e=\"\">f<g/><![CDATA[h]]></b>\n";
        assertEquals(List.of(input, "<?xml version=\"1.0\"?>", "<!-- a -->",
                "<b c=\"d\" e=\"\">f<g/><![CDATA[h]]></b>", "b", "c=\"d\"", "c", "\"d\"",
                "e=\"\"", "e", "\"\"", "f", "<g/>", "g", "<![CDATA[h]]>"),
                texts(parse(input), input));
    }

    static Stream<Arguments> provideDifferentCodes() {
        return Stream.of(
                arguments("<a>b</a>", "<a>c</a>"),
                arguments("<a b=\"c\"/>", "<a b=\"d\"/>"),
                arguments("<a b=\"c\"/>", "<a d=\"c\"/>"),
                arguments("<a><!-- b --></a>", "<a><!-- c --></a>"),
                arguments("<a><![CDATA[b]]></a>", "<a><![CDATA[c]]></a>"),
                arguments("<a><![CDATA[b]]></a>", "<a>b</a>"),
                arguments("<a><?b c?></a>", "<a><?b d?></a>"),
                arguments("<?xml version=\"1.0\"?><a/>", "<?xml version=\"1.1\"?><a/>"),
                arguments("<!DOCTYPE a><a/>", "<!DOCTYPE b><a/>"),
                arguments("<!-- a --><b/>", "<!-- c --><b/>"),
                arguments("<a><b/>c</a>", "<a>c<b/></a>"),
                arguments("<a><b/></a>", "<a b=\"\"/>"),
                arguments("<a b/>", "<a b=\"\"/>"),
                arguments("<a:b/>", "<c:b/>"),
                arguments("<a>&lt;</a>", "<a>&gt;</a>"),
                arguments("<a>&b;</a>", "<a>&c;</a>"),
                arguments("<script>a</script>", "<script>b</script>"),
                arguments("<a/>", "<A/>"));
    }

    @ParameterizedTest
    @MethodSource("provideDifferentCodes")
    public void testDifferentCodesHaveDifferentTrees(String src, String dst) throws IOException {
        assertFalse(parse(src).isIsomorphicTo(parse(dst)));
    }

    private static Tree parse(String input) throws IOException {
        TreeContext context = new XmlTreeGenerator().generateFrom().string(input);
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
