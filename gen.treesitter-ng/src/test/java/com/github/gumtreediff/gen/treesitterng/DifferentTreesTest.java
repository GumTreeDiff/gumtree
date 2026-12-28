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
 * Copyright 2021 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */
package com.github.gumtreediff.gen.treesitterng;

import com.github.gumtreediff.tree.Tree;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * Checks that the rules of the languages do not hide the differences between two codes.
 */
public class DifferentTreesTest {
    static Stream<Arguments> provideDifferentCodes() {
        return Stream.of(
                arguments(new PythonTreeSitterNgTreeGenerator(), "x = a[b:]", "x = a[:b]"),
                arguments(new PythonTreeSitterNgTreeGenerator(), "x = a[b:c]", "x = a[b::c]"),
                arguments(new PythonTreeSitterNgTreeGenerator(), "from .a import b", "from ..a import b"),
                arguments(new PythonTreeSitterNgTreeGenerator(), "x = a in b", "x = a not in b"),
                arguments(new PythonTreeSitterNgTreeGenerator(), "x = lambda: a", "x = lambda: b"),
                arguments(new PythonTreeSitterNgTreeGenerator(), "x = 'a\\n'", "x = 'b\\n'"),
                arguments(new PythonTreeSitterNgTreeGenerator(), "x = f'a{b}'", "x = f'c{b}'"),
                arguments(new PythonTreeSitterNgTreeGenerator(), "x = f'{a:>1}'", "x = f'{a:>2}'"),
                arguments(new PythonTreeSitterNgTreeGenerator(), "x = f'{a}'", "x = rf'{a}'"),
                arguments(new PythonTreeSitterNgTreeGenerator(), "async def f(): pass", "def f(): pass"),
                arguments(new JavaTreeSitterNgTreeGenerator(), "class A { double a; }", "class A { float a; }"),
                arguments(new JavaTreeSitterNgTreeGenerator(), "class A { int a[]; }", "class A { int a[][]; }"),
                arguments(new JavaTreeSitterNgTreeGenerator(),
                        "class A { int[][] a = new int[1][]; }", "class A { int[][] a = new int[1][][]; }"),
                arguments(new JavaTreeSitterNgTreeGenerator(),
                        "interface A { default void f() { } }", "interface A { void f() { } }"),
                arguments(new JavaTreeSitterNgTreeGenerator(),
                        "class A { String s = \"a\\n\"; }", "class A { String s = \"b\\n\"; }"),
                arguments(new JavaScriptTreeSitterNgTreeGenerator(), "x = `a${b}`", "x = `c${b}`"),
                arguments(new JavaScriptTreeSitterNgTreeGenerator(), "const a = b", "let a = b"),
                arguments(new JavaScriptTreeSitterNgTreeGenerator(), "for (a of b) c", "for (a in b) c"),
                arguments(new JavaScriptTreeSitterNgTreeGenerator(), "const [, a] = b", "const [a] = b"),
                arguments(new JavaScriptTreeSitterNgTreeGenerator(),
                        "class A { static f() { } }", "class A { f() { } }"),
                arguments(new JavaScriptTreeSitterNgTreeGenerator(), "x = /a/g", "x = /a/i"),
                arguments(new TypeScriptTreeSitterNgTreeGenerator(), "type A = { b?: c }", "type A = { b: c }"),
                arguments(new TypeScriptTreeSitterNgTreeGenerator(), "a?.()", "a()"),
                arguments(new TypeScriptTreeSitterNgTreeGenerator(), "let a: string", "let a: number"),
                arguments(new TsxTreeSitterNgTreeGenerator(), "x = <A b=\"c\" />", "x = <A b=\"d\" />"),
                arguments(new GoTreeSitterNgTreeGenerator(), "package a; var x = b[c:]", "package a; var x = b[:c]"),
                arguments(new GoTreeSitterNgTreeGenerator(), "package a; var x = `b`", "package a; var x = `c`"),
                arguments(new GoTreeSitterNgTreeGenerator(),
                        "package a; var x <-chan b", "package a; var x chan<- b"),
                arguments(new RustTreeSitterNgTreeGenerator(),
                        "const A: &str = r#\"a\"#;", "const A: &str = r\"a\";"),
                arguments(new RustTreeSitterNgTreeGenerator(), "fn f() { a!(b.c) }", "fn f() { a!(b, c) }"),
                arguments(new RustTreeSitterNgTreeGenerator(), "fn f() { a!(for) }", "fn f() { a!(if) }"),
                arguments(new RustTreeSitterNgTreeGenerator(),
                        "const A: [u8; 3] = [1; 3];", "const A: [u8; 3] = [1, 3];"),
                arguments(new KotlinTreeSitterNgTreeGenerator(), "val x = \"a$b\"", "val x = \"c$b\""),
                arguments(new KotlinTreeSitterNgTreeGenerator(), "val x = \"a\"", "val x = \"\"\"a\"\"\""),
                arguments(new KotlinTreeSitterNgTreeGenerator(), "val x = '_'", "val x = '-'"),
                arguments(new KotlinTreeSitterNgTreeGenerator(), "val x = a?.b", "val x = a.b"),
                arguments(new OcamlTreeSitterNgTreeGenerator(), "let x = \"a\\n\"", "let x = \"b\\n\""),
                arguments(new OcamlTreeSitterNgTreeGenerator(), "let x = {|a|}", "let x = {|b|}"),
                arguments(new CTreeSitterNgTreeGenerator(), "int x = a.b;", "int x = a->b;"),
                arguments(new CTreeSitterNgTreeGenerator(), "char *x = \"a\\n\";", "char *x = \"b\\n\";"),
                arguments(new CTreeSitterNgTreeGenerator(), "static int x;", "extern int x;"),
                arguments(new CppTreeSitterNgTreeGenerator(), "enum class A { B };", "enum A { B };"),
                arguments(new CppTreeSitterNgTreeGenerator(), "auto x = R\"(a)\";", "auto x = R\"(b)\";"),
                arguments(new CSharpTreeSitterNgTreeGenerator(),
                        "class A { string s = $\"{b:0}\"; }", "class A { string s = $\"{b:1}\"; }"),
                arguments(new CSharpTreeSitterNgTreeGenerator(),
                        "class A { string s = $\"a{b}\"; }", "class A { string s = $\"c{b}\"; }"),
                arguments(new PhpTreeSitterNgTreeGenerator(), "<?php $x = \"a $b\";", "<?php $x = \"c $b\";"),
                arguments(new PhpTreeSitterNgTreeGenerator(), "<?php $x .= $a;", "<?php $x = $a;"),
                arguments(new RubyTreeSitterNgTreeGenerator(), "x = \"a #{b}\"", "x = \"c #{b}\""),
                arguments(new RubyTreeSitterNgTreeGenerator(), "x = a&.b", "x = a.b"),
                arguments(new RubyTreeSitterNgTreeGenerator(), "if a then b end", "if a then c end"),
                arguments(new RTreeSitterNgTreeGenerator(), "x <- 'a\\n'", "x <- 'b\\n'"),
                arguments(new RTreeSitterNgTreeGenerator(), "x <- a %in% b", "x <- a %of% b"),
                arguments(new SwiftTreeSitterNgTreeGenerator(), "let x = \"a \\(b)\"", "let x = \"c \\(b)\""),
                arguments(new SwiftTreeSitterNgTreeGenerator(), "struct A { }", "class A { }"),
                arguments(new SwiftTreeSitterNgTreeGenerator(), "let x = (a: b)", "let x = (a, b)"),
                arguments(new HaskellTreeSitterNgTreeGenerator(),
                        "f a = if a then b else c", "f a = if a then c else b"),
                arguments(new HaskellTreeSitterNgTreeGenerator(), "infixl 5 +", "infixr 5 +"),
                arguments(new HaskellTreeSitterNgTreeGenerator(), "x = (,)", "x = (,,)"),
                arguments(new HaskellTreeSitterNgTreeGenerator(), "pattern A = B", "pattern A <- B"),
                arguments(new HaskellTreeSitterNgTreeGenerator(), "x = M.a", "x = N.a"),
                arguments(new HaskellTreeSitterNgTreeGenerator(), "x = do { a }", "x = mdo { a }"),
                arguments(new HaskellTreeSitterNgTreeGenerator(), "data A = B !C", "data A = B C"),
                arguments(new HaskellTreeSitterNgTreeGenerator(), "x = 1", "x = \"1\""),
                arguments(new RTreeSitterNgTreeGenerator(), "x[1,]", "x[,1]"),
                arguments(new RTreeSitterNgTreeGenerator(), "x[[1,]]", "x[[,1]]"),
                arguments(new CSharpTreeSitterNgTreeGenerator(),
                        "class A<T> where T : class {}", "class A<T> where T : struct {}"),
                arguments(new CSharpTreeSitterNgTreeGenerator(), "class A { int[] a; }", "class A { int[,] a; }"),
                arguments(new CSharpTreeSitterNgTreeGenerator(), "record A(int B);", "record struct A(int B);"),
                arguments(new CSharpTreeSitterNgTreeGenerator(),
                        "class A { void F() { for (a; ; ) {} } }", "class A { void F() { for (; a; ) {} } }"),
                arguments(new PhpTreeSitterNgTreeGenerator(), "<?php use function A\\b;", "<?php use A\\b;"),
                arguments(new PhpTreeSitterNgTreeGenerator(), "<?php use A\\{function b};", "<?php use A\\{b};"),
                arguments(new PhpTreeSitterNgTreeGenerator(), "<?php [, $a] = $b;", "<?php [$a] = $b;"),
                arguments(new PhpTreeSitterNgTreeGenerator(), "<?php for ($a; ; ) {}", "<?php for (; $a; ) {}"),
                arguments(new SwiftTreeSitterNgTreeGenerator(), "if a {} else { b }", "if a { b }"),
                arguments(new JavaTreeSitterNgTreeGenerator(),
                        "class A { void f() { for (a(); ; ) {} } }", "class A { void f() { for (; a(); ) {} } }"),
                arguments(new CTreeSitterNgTreeGenerator(),
                        "void f() { for (a; ; ) {} }", "void f() { for (; a; ) {} }"),
                arguments(new CppTreeSitterNgTreeGenerator(),
                        "void f() { for (a; ; ) {} }", "void f() { for (; a; ) {} }"),
                arguments(new CMakeTreeSitterNgTreeGenerator(), "set(x \"a ${b}\")", "set(x \"c ${b}\")"),
                arguments(new CMakeTreeSitterNgTreeGenerator(), "set(x a/${b})", "set(x c/${b})"));
    }

    @ParameterizedTest
    @MethodSource("provideDifferentCodes")
    public void testDifferentCodesHaveDifferentTrees(AbstractTreeSitterNgGenerator generator, String src, String dst)
            throws IOException {
        Tree srcTree = generator.generateFrom().string(src).getRoot();
        Tree dstTree = generator.generateFrom().string(dst).getRoot();
        for (Tree tree : new Tree[] {srcTree, dstTree})
            for (Tree node : tree.preOrder())
                assertFalse(node.getType().name.equals("ERROR"), "Syntax error in " + tree.toTreeString());
        assertFalse(srcTree.isIsomorphicTo(dstTree), srcTree.toTreeString());
        assertTrue(generator.generateFrom().string(src).getRoot().isIsomorphicTo(srcTree));
    }
}
