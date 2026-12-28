/*
 * This file is part of GumTree.
 *
 * GumTree is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with GumTree.  If not, see <http://www.gnu.org/licenses/>.
 *
 * Copyright 2026 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */
package com.github.gumtreediff.gen.cdt;

import com.github.gumtreediff.gen.TreeGenerator;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.tree.TreeValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;

public class CdtTreeGeneratorTest {
    @Test
    public void testC() throws IOException {
        String source = "int main() { return 0; }";
        TreeContext context = new CCdtTreeGenerator().generateFrom().string(source);

        assertTrue(context.getRoot().getMetrics().size > 1);
        assertEquals(source.length(), context.getRoot().getLength());
        assertTrue(context.toString().contains("CASTFunctionDefinition"));
    }

    @Test
    public void testCpp() throws IOException {
        String source = "class Widget { public: int value() { return 1; } };";
        TreeContext context = new CppCdtTreeGenerator().generateFrom().string(source);

        assertTrue(context.getRoot().getMetrics().size > 1);
        assertEquals(source.length(), context.getRoot().getLength());
        assertTrue(context.toString().contains("CPPASTCompositeTypeSpecifier"));
    }

    static Stream<Arguments> provideDifferentCodes() {
        return Stream.of(
                arguments(new CCdtTreeGenerator(), "int a = b + c;", "int a = b - c;"),
                arguments(new CCdtTreeGenerator(), "int a = -b;", "int a = +b;"),
                arguments(new CCdtTreeGenerator(), "int a = b.c;", "int a = b->c;"),
                arguments(new CCdtTreeGenerator(), "struct A { int b; };", "union A { int b; };"),
                arguments(new CCdtTreeGenerator(), "typedef struct A { int b; } c;", "struct A { int b; } c;"),
                arguments(new CCdtTreeGenerator(), "const A b;", "A b;"),
                arguments(new CCdtTreeGenerator(), "int f(int a);", "int f(int a, ...);"),
                arguments(new CCdtTreeGenerator(), "void f() { for (; a; ) ; }", "void f() { for (; ; a) ; }"),
                arguments(new CCdtTreeGenerator(), "#define A 1\nint b;", "#define A 2\nint b;"),
                arguments(new CCdtTreeGenerator(), "#include <a.h>\nint b;", "#include <c.h>\nint b;"),
                arguments(new CCdtTreeGenerator(), "#ifdef A\nint b;\n#endif\nint c;",
                        "#ifdef A\nint d;\n#endif\nint c;"),
                arguments(new CCdtTreeGenerator(), "// a\nint b;", "// c\nint b;"),
                arguments(new CppCdtTreeGenerator(), "class A { int b; };", "struct A { int b; };"),
                arguments(new CppCdtTreeGenerator(), "class A : public B { };", "class A : private B { };"),
                arguments(new CppCdtTreeGenerator(), "struct A { void f() const; };", "struct A { void f(); };"),
                arguments(new CppCdtTreeGenerator(), "struct A { A() = default; };", "struct A { A() = delete; };"),
                arguments(new CppCdtTreeGenerator(), "struct A { virtual void f(); };",
                        "struct A { virtual void f() = 0; };"),
                arguments(new CppCdtTreeGenerator(), "void f() { delete a; }", "void f() { delete[] a; }"),
                arguments(new CppCdtTreeGenerator(), "auto a = static_cast<B>(c);", "auto a = dynamic_cast<B>(c);"),
                arguments(new CppCdtTreeGenerator(), "auto a = [=] {};", "auto a = [&] {};"),
                arguments(new CppCdtTreeGenerator(), "int a = ::b::c;", "int a = b::c;"),
                arguments(new CppCdtTreeGenerator(), "enum class A { B };", "enum A { B };"));
    }

    @ParameterizedTest
    @MethodSource("provideDifferentCodes")
    public void testDifferentCodesHaveDifferentTrees(TreeGenerator generator, String src, String dst)
            throws IOException {
        assertFalse(parse(generator, src).isIsomorphicTo(parse(generator, dst)));
    }

    @Test
    public void testSkippedCode() throws IOException {
        Tree root = parse(new CCdtTreeGenerator(),
                "#if 0\nint a;\n#if 1\nint b;\n#endif\nint c;\n#else\nint d;\n#endif\n");
        assertEquals(List.of("Directive", "SkippedCode", "Directive", "CASTSimpleDeclaration", "Directive"),
                root.getChildren().stream().map(child -> child.getType().name).toList());
        assertEquals("int a;\n#if 1\nint b;\n#endif\nint c;", root.getChild(1).getLabel());
    }

    @Test
    public void testMacroCall() throws IOException {
        Tree root = parse(new CCdtTreeGenerator(), "#define M(a) (a + a)\nint b = 1 - M(2);\nint f(int);");
        List<Tree> calls = StreamSupport.stream(root.preOrder().spliterator(), false)
                .filter(tree -> tree.getType().name.equals("MacroCall")).toList();
        assertEquals(List.of("M(2)"), calls.stream().map(Tree::getLabel).toList());
        assertEquals(3, calls.getFirst().getParent().getChildren().size());
    }

    @Test
    public void testLongTokens() throws IOException {
        String text = "a\\\n".repeat(20_000);
        Tree root = parse(new CCdtTreeGenerator(), "// " + text + "\n#define A " + text + "\nint b;");
        assertEquals(3, root.getChildren().size());
    }

    private static Tree parse(TreeGenerator generator, String source) throws IOException {
        TreeContext context = generator.generateFrom().string(source);
        new TreeValidator().validate(context);
        return context.getRoot();
    }
}
