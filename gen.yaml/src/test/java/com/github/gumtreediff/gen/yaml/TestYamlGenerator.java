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

package com.github.gumtreediff.gen.yaml;

import com.github.gumtreediff.gen.SyntaxException;
import com.github.gumtreediff.tree.*;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.tree.TreeValidator;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.github.gumtreediff.tree.TypeSet.type;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.params.provider.Arguments.arguments;

public class TestYamlGenerator {
    @Test
    public void testSimpleSyntax() throws IOException {
        String input = "name: Build, Test and Deploy GumTree\n"
                + "\n"
                + "on:\n"
                + "  push:\n"
                +  "    branches: [ main ]\n"
                + "    tags:\n"
                + "      - 'v*'\n"
                + "  pull_request:\n"
                + "    branches: [ main ]\n"
                + "  schedule:\n"
                + "    - cron: '59 23 * * SUN'\n"
                + "  workflow_dispatch:\n"
                + "\n"
                + "jobs:\n"
                + "  build-test-deploy:\n"
                + "    runs-on: ubuntu-latest\n"
                + "    container: gumtreediff/gumtree:latest\n"
                + "    environment: MavenCentral\n"
                + "    if: \"!(contains(github.event.head_commit.message, '[no ci]') "
                + "|| startsWith(github.event.head_commit.message, 'doc'))\"\n"
                + "    steps:\n"
                + "      - name: checkout gumtree\n"
                + "        uses: actions/checkout@v2\n"
                + "        with:\n"
                + "          submodules: recursive\n"
                + "      - name: retrieve gumtree version\n"
                + "        id: version\n"
                + "        run: echo \"::set-output name=version::$(cat build.gradle "
                + "| grep \"projectsVersion =\" | cut -f 2 -d \"'\")\"\n"
                + "        shell: bash";
        Tree t = new YamlTreeGenerator().generateFrom().string(input).getRoot();
        assertEquals(84, t.getMetrics().size);
    }

    @Test
    public void testPositionsAfterEmoji() throws IOException {
        String input = "# 😀\na: [\"😀\", foo]\nb: bar\n";
        Tree root = new YamlTreeGenerator().generateFrom().string(input).getRoot();
        List<String> leaves = new ArrayList<>();
        for (Tree t : root.preOrder())
            if (t.isLeaf())
                leaves.add(input.substring(t.getPos(), t.getEndPos()));
        assertEquals(List.of("# 😀", "a", "\"😀\"", "foo", "b", "bar"), leaves);
    }

    @Test
    public void testSyntaxError() throws IOException {
        String input = "- name: Checkout code\n"
                + "    uses: actions/checkout@v2";
        Assertions.assertThrows(SyntaxException.class,
                () -> new YamlTreeGenerator().generateFrom().string(input));
    }

    @Test
    public void testAliasesAreValues() throws IOException {
        Tree hash = parse("a: *x\nb: c\nd: e").getChild(0).getChild(0);
        assertEquals(List.of("a", "b", "d"),
                hash.getChildren().stream().map(tuple -> tuple.getChild(0).getLabel()).toList());
        assertEquals("*x", hash.getChild(0).getChild(1).getLabel());
    }

    @Test
    public void testDocuments() throws IOException {
        assertEquals(2, parse("--- a\n...\n---\nb: c\n").getChildren().size());
        assertEquals(0, parse("").getChildren().size());
    }

    @Test
    public void testCommentsBelongToTheirBlock() throws IOException {
        Tree hash = parse("a:\n  b: c # d\n  # e\n# f\ng: h").getChild(0).getChild(0);
        assertEquals(List.of("YamlTuple", "YamlComment", "YamlTuple"),
                hash.getChildren().stream().map(child -> child.getType().name).toList());
        assertEquals("# f", hash.getChild(1).getLabel());
    }

    static Stream<Arguments> provideDifferentCodes() {
        return Stream.of(
                arguments("a: b", "a: c"),
                arguments("a: 1", "a: \"1\""),
                arguments("a: b", "a: 'b'"),
                arguments("a: &b c", "a: &d c"),
                arguments("a: &b c", "a: c"),
                arguments("a: &x 1\nb: &y 2\nc: *x", "a: &x 1\nb: &y 2\nc: *y"),
                arguments("a: !!str 1", "a: !!int 1"),
                arguments("a: !b c", "a: c"),
                arguments("a: # b\n  c", "a: # d\n  c"),
                arguments("# a\nb: c", "# d\nb: c"),
                arguments("a: |\n  b", "a: >\n  b"),
                arguments("a: |\n  b\n", "a: |-\n  b\n"),
                arguments("a: [b]", "a: {b: }"),
                arguments("a: ", "a: \"\""),
                arguments("a: ~", "a: null"),
                arguments("--- a\n--- b", "--- a\n--- c"),
                arguments("a: 1\n---\nb: 2", "a: 1\n---\nb: 3"),
                arguments("a: &x {b: c}\nd:\n  <<: *x\n  e: f", "a: &x {b: c}\nd:\n  e: f"),
                arguments("? [a, b]\n: c", "? [a, d]\n: c"),
                arguments("%YAML 1.2\n---\na", "%YAML 1.1\n---\na"),
                arguments("- *a", "- *b"),
                arguments("&a b: c", "&d b: c"));
    }

    @ParameterizedTest
    @MethodSource("provideDifferentCodes")
    public void testDifferentCodesHaveDifferentTrees(String src, String dst) throws IOException {
        assertFalse(parse(src).isIsomorphicTo(parse(dst)));
    }

    private static Tree parse(String input) throws IOException {
        TreeContext context = new YamlTreeGenerator().generateFrom().string(input);
        new TreeValidator().validate(context);
        return context.getRoot();
    }
}
