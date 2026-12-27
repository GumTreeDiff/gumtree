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
 * Copyright 2018 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.gen.javaparser;

import static com.github.gumtreediff.tree.TypeSet.type;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import com.github.gumtreediff.gen.SyntaxException;
import com.github.gumtreediff.tree.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

public class TestJavaParserGenerator {
    public static final String COMPILATION_UNIT = "CompilationUnit";

    static Stream<Arguments> provideStringAndExpectedLength() {
        return Stream.of(
                arguments(COMPILATION_UNIT, 12,
                        "package foo.bar; public class Foo { public int foo; }"),
                arguments(COMPILATION_UNIT, 37, // Java 5
                        "public class Foo<A> { public List<A> foo; public void foo() "
                                + "{ for (A f : foo) { System.out.println(f); } } }"),
                arguments(COMPILATION_UNIT, 23, // Java 8
                        "public class Foo {\n"
                                + "\tpublic void foo() {\n"
                                + "\t\tnew ArrayList<Object>().stream().forEach(a -> {});\n"
                                + "\t}\n"
                                + "}"));
    }

    @ParameterizedTest
    @MethodSource("provideStringAndExpectedLength")
    public void testSimpleSyntax(String expectedRootType, int expectedSize, String input) throws IOException {
        Tree tree = new JavaParserGenerator().generateFrom().string(input).getRoot();
        assertEquals(type(expectedRootType), tree.getType());
        assertEquals(expectedSize, tree.getMetrics().size);
    }

    @Test
    public void testRange() throws IOException {
        String input = "public class Foo {}";
        Tree tree = new JavaParserGenerator().generateFrom().string(input).getRoot();
        assertEquals(0,tree.getPos());
        assertEquals(19,tree.getLength());
        assertEquals(0, tree.getChild("0.0").getPos()); // modifier pos
        assertEquals(6, tree.getChild("0.0").getLength()); // modifier length
        assertEquals(13, tree.getChild("0.1").getPos()); // identifier pos
        assertEquals(3, tree.getChild("0.1").getLength()); // identifier length
    }

    @Test
    public void testLambdaExpressionDepth() throws IOException {
        String input = "class Foo { void foo() { bar(foo1 -> bar1, foo2 -> bar2); } }";
        Tree root = new JavaParserGenerator().generateFrom().string(input).getRoot();
        List<Tree> lambdas = new ArrayList<>();
        for (Tree node : root.preOrder())
            if (node.getType() == type("LambdaExpr"))
                lambdas.add(node);

        assertEquals(2, lambdas.size());
        assertSame(lambdas.get(0).getParent(), lambdas.get(1).getParent());
        assertEquals(type("MethodCallExpr"), lambdas.get(0).getParent().getType());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "record Foo(int a) { Foo { check(a); } }",
        "sealed interface Foo permits Bar { }",
        "class Foo { String s = \"\"\"\n    text\"\"\"; }",
        "class Foo { int f(Object o) { return switch (o) { case Bar(var a) when a > 1 -> 1; default -> 2; }; } }",
        "class Foo { void f(Object o) { if (o instanceof String s) g(s); } }",
        "class Foo { Foo() { check(); super(); } }"
    })
    public void testRecentJava(String input) throws IOException {
        assertEquals(input.length(), new JavaParserGenerator().generateFrom().string(input).getRoot().getLength());
    }

    static Stream<Arguments> provideDifferentCodes() {
        return Stream.of(
                expressions("a + b", "a - b"),
                expressions("a == b", "a != b"),
                expressions("a = b", "a += b"),
                expressions("a++", "a--"),
                expressions("a++", "++a"),
                expressions("-a", "~a"),
                expressions("Foo::bar", "Foo::baz"),
                arguments("import foo.Bar;", "import static foo.Bar;"),
                arguments("import foo.Bar;", "import foo.Bar.*;"),
                arguments("module foo { }", "open module foo { }"),
                arguments("class Foo { }", "interface Foo { }"),
                arguments("class Foo extends Bar { }", "class Foo implements Bar { }"),
                arguments("class Foo extends Bar implements Baz { }", "class Foo implements Bar, Baz { }"),
                arguments("class Foo implements Bar { }", "class Foo permits Bar { }"),
                arguments("class Foo { { bar(); } }", "class Foo { static { bar(); } }"),
                arguments("class Foo { void bar(int a) { } }", "class Foo { void bar(int... a) { } }"),
                arguments("class Foo { Bar<? extends A> a; }", "class Foo { Bar<? super A> a; }"),
                arguments("class Foo { Foo() { this(); } }", "class Foo { Foo() { super(); } }"),
                statements("switch (a) { case 1: bar(); }", "switch (a) { case 1 -> bar(); }"),
                statements("switch (a) { case null -> bar(); }", "switch (a) { case null, default -> bar(); }"));
    }

    private static Arguments expressions(String src, String dst) {
        return statements("bar(" + src + ");", "bar(" + dst + ");");
    }

    private static Arguments statements(String src, String dst) {
        return arguments("class Foo { void foo() { " + src + " } }", "class Foo { void foo() { " + dst + " } }");
    }

    @ParameterizedTest
    @MethodSource("provideDifferentCodes")
    public void testDifferentCodesHaveDifferentTrees(String src, String dst) throws IOException {
        Tree srcTree = new JavaParserGenerator().generateFrom().string(src).getRoot();
        Tree dstTree = new JavaParserGenerator().generateFrom().string(dst).getRoot();
        assertFalse(srcTree.isIsomorphicTo(dstTree), srcTree.toTreeString());
    }

    @Test
    public void testInheritedTypes() throws IOException {
        String input = "class Foo extends A implements B, C { }";
        Tree declaration = new JavaParserGenerator().generateFrom().string(input).getRoot().getChild(0);
        Tree extended = declaration.getChild(1);
        assertEquals(type("ExtendedTypes"), extended.getType());
        assertEquals(1, extended.getChildren().size());
        assertEquals("A", input.substring(extended.getPos(), extended.getEndPos()));

        Tree implemented = declaration.getChild(2);
        assertEquals(type("ImplementedTypes"), implemented.getType());
        assertEquals(2, implemented.getChildren().size());
        assertEquals("B, C", input.substring(implemented.getPos(), implemented.getEndPos()));
    }

    @Test
    public void testBadSyntax() {
        String input = "public clas Foo {}";
        assertThrows(SyntaxException.class, () -> {
            TreeContext ct = new JavaParserGenerator().generateFrom().string(input);
        });
    }
}
