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

package com.github.gumtreediff.gen.groovy;

import com.github.gumtreediff.gen.SyntaxException;
import com.github.gumtreediff.gen.TreeGenerators;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.tree.TreeValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.util.List;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.*;

public class TestGroovyTreeGenerator {
    private static Tree parse(String input) throws IOException {
        TreeContext context = new GroovyTreeGenerator().generateFrom().string(input);
        new TreeValidator().validate(context);
        for (Tree t : context.getRoot().preOrder())
            if (t.hasLabel())
                assertEquals(input.substring(t.getPos(), t.getEndPos()), t.getLabel());
        return context.getRoot();
    }

    private static List<String> labels(Tree root, String type) {
        return StreamSupport.stream(root.preOrder().spliterator(), false)
                .filter(t -> t.getType().name.equals(type)).map(Tree::getLabel).toList();
    }

    @Test
    public void testRegistration() {
        for (String file : List.of("build.gradle", "Foo.groovy"))
            assertInstanceOf(GroovyTreeGenerator.class, TreeGenerators.getInstance().get(file));
        assertFalse(TreeGenerators.getInstance().get("build.gradle.kts") instanceof GroovyTreeGenerator);
    }

    @Test
    public void testGradleDependency() throws IOException {
        Tree root = parse("dependencies {\n    implementation 'a:b:1.0'\n}\n");
        assertEquals("""
                Module [0,46]
                    MethodCallExpression [0,45]
                        ConstantExpression: dependencies [0,12]
                        ArgumentListExpression [13,45]
                            ClosureExpression [13,45]
                                MethodCallExpression [19,43]
                                    ConstantExpression: implementation [19,33]
                                    ArgumentListExpression [34,43]
                                        ConstantExpression: 'a:b:1.0' [34,43]
                """.strip(), root.toTreeString().strip());
    }

    @Test
    public void testNamedArguments() throws IOException {
        Tree root = parse("foo 'a', group: 'b', module: 'c'");
        Tree arguments = root.getChild(0).getChild(1);
        assertEquals(2, arguments.getChildren().size());
        assertEquals("NamedArguments", arguments.getChild(1).getType().name);
        assertEquals(9, arguments.getChild(1).getPos());
    }

    @Test
    public void testChainAndTrailingClosure() throws IOException {
        Tree root = parse("reports.html.required = false\ntasks.register('x', Jar) { from y }\n");
        assertEquals(0, root.getChild(0).getPos());
        assertEquals(List.of("reports", "tasks", "Jar", "y"), labels(root, "VariableExpression"));
    }

    @Test
    public void testClass() throws IOException {
        Tree root = parse("import a.B\n@C class D extends E implements F {\n  private final int g = 1\n"
                + "  D() { super(1) }\n  static String h(int i = 2) throws J { i ?: 3 }\n}\n");
        assertEquals(List.of("import a.B"), labels(root, "ImportNode"));
        assertEquals(List.of("class", "private final", "static"), labels(root, "Modifiers"));
        assertEquals(List.of("D", "g", "D", "super", "h", "i"), labels(root, "Name"));
        assertEquals(List.of("C", "E", "int", "String", "int", "J"), labels(root, "Type"));
        assertEquals(List.of("i"), labels(root, "VariableExpression"));
    }

    @Test
    public void testDeclarationsAndCatch() throws IOException {
        Tree root = parse("def a = 1\nint b = a + 2\ntry { c() } catch (X | Y e) { } catch (f) { }\n");
        assertEquals(List.of("def"), labels(root, "Modifiers"));
        assertEquals(List.of("+"), labels(root, "Operator"));
        assertEquals(List.of("X | Y e", "f"), labels(root, "CatchParameter"));
    }

    @ParameterizedTest
    @CsvSource(delimiterString = " | ", value = {
        "a?.b | a.b",
        "a*.b() | a.b()",
        "a??.b | a?.b",
        "a..b | a..<b",
        "new A[1][] | new A[1]",
        "new A() { } | new A()",
        "for (int a in b) c | for (long a in b) c",
        "for (a; ; ) { } | for (; a; ) { }",
        "for (; a; ) { } | for (; ; a) { }",
        "a: while (b) { } | while (b) { }",
        "class A extends B { } | class A implements B { }",
        "class A<T> { } | class A<T extends B> { }",
        "@A(b = 1) int c | @A(d = 1) int c",
        "// a | // b",
        "a() { /* b */ } | a() { }"
    })
    public void testDifferentCodesHaveDifferentTrees(String src, String dst) throws IOException {
        assertFalse(parse(src).isIsomorphicTo(parse(dst)));
    }

    @Test
    public void testComments() throws IOException {
        String input = "#!/usr/bin/env groovy\n// 😀\na = 'http://b' /* c */ + \"d ${e /* f */} // g\" // h\n"
                + "i = /j\\/\\/ \\/* k/\n/** l\n * m */\ndef n() {\n  o()\n  // p\n}\n";
        Tree root = parse(input);
        assertEquals(List.of("#!/usr/bin/env groovy", "// 😀", "/* c */", "/* f */", "// h",
                "/** l\n * m */", "// p"), labels(root, "Comment"));
        assertEquals("BlockStatement", StreamSupport.stream(root.preOrder().spliterator(), false)
                .filter(t -> t.getLabel().equals("// p")).findFirst().orElseThrow().getParent().getType().name);
    }

    @Test
    public void testPositionsAfterSupplementaryCharacterAndCrLf() throws IOException {
        Tree root = parse("/* " + Character.toString(0x1F600) + " */ a 'b'\r\nc \"d$e\"\r\n");
        assertEquals(List.of("a", "'b'", "c", "\"d$", "\""), labels(root, "ConstantExpression"));
    }

    @Test
    public void testEmpty() throws IOException {
        assertTrue(parse("").isLeaf());
        assertEquals(List.of("// only a comment"), labels(parse("// only a comment\n"), "Comment"));
    }

    @Test
    public void testSyntaxError() {
        assertThrows(SyntaxException.class, () -> new GroovyTreeGenerator().generateFrom().string("foo {"));
    }
}
