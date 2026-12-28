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
 * Copyright 2026 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */
package com.github.gumtreediff.gen.kotlin;

import com.github.gumtreediff.actions.EditScript;
import com.github.gumtreediff.actions.SimplifiedChawatheScriptGenerator;
import com.github.gumtreediff.actions.model.Update;
import com.github.gumtreediff.gen.TreeGenerators;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.matchers.optimal.TopDownMatcher;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.tree.TreeValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;

public class KotlinPsiTreeGeneratorTest {
    private final KotlinPsiTreeGenerator generator = new KotlinPsiTreeGenerator();

    @Test
    public void testFunctionalInterface() throws IOException {
        Tree root = generator.generateFrom().string(
                "fun interface Greeting { fun greet() }").getRoot();

        assertTrue(containsType(root, "KtClass"));
        assertTrue(containsLabel(root, "Greeting"));
        assertFalse(containsType(root, "ERROR"));
    }

    @Test
    public void testFinallyBlock() throws IOException {
        Tree root = generator.generateFrom().string(
                "fun test() { try { work() } finally { cleanup() } }").getRoot();

        assertTrue(containsType(root, "KtFinallySection"));
        assertTrue(containsLabel(root, "cleanup"));
    }

    @Test
    public void testAssignmentOperatorChanges() throws IOException {
        Tree src = generator.generateFrom().string("class Foo { fun foo() { a = b } }").getRoot();
        Tree dst = generator.generateFrom().string("class Foo { fun foo() { a += b } }").getRoot();

        assertTrue(onlyOneUpdate(src, dst));
    }

    static Stream<Arguments> provideDifferentCodes() {
        return Stream.of(
                arguments("val a = b + c", "val a = b - c"),
                arguments("val a = b", "var a = b"),
                arguments("val a = b as C", "val a = b as? C"),
                arguments("val a = b?.c", "val a = b.c"),
                arguments("val a = b!!", "val a = b"),
                arguments("class A", "object A"),
                arguments("data class A(val b: C)", "class A(val b: C)"),
                arguments("val a: B? = c", "val a: B = c"),
                arguments("val a by b", "val a = b"),
                arguments("val a = \"b\"", "val a = \"\"\"b\"\"\""),
                arguments("val a = b..c", "val a = b..<c"),
                arguments("fun f() { for (a in b) c }", "fun f() { while (a) c }"),
                arguments("fun f() { if (a) else b }", "fun f() { if (a) b }"),
                arguments("fun f(vararg a: B) {}", "fun f(a: B) {}"),
                arguments("fun f() = a", "fun f() { a }"),
                arguments("val a = { b -> c }", "val a = { b; c }"),
                arguments("val a = b[c]", "val a = b(c)"),
                arguments("class A<in T>", "class A<out T>"),
                arguments("import a.b", "import a.b as c"),
                arguments("import a.*", "import a.b"),
                arguments("val a = b === c", "val a = b == c"),
                arguments("fun f() { a = b }", "fun f() { a += b }"),
                arguments("fun f() { return@a }", "fun f() { return }"),
                arguments("// a", "// b"),
                arguments("/** a */ class B", "class B"),
                arguments("val a = ::b", "val a = b"),
                arguments("val a = \"$b\"", "val a = \"b\""),
                arguments("val a = try { b } catch (c: D) { e }", "val a = try { b } finally { e }"),
                arguments("class A { init { b } }", "class A { fun init() { b } }"),
                arguments("class A { companion object }", "class A { object B }"),
                arguments("val a = when (b) { is C -> d }", "val a = when (b) { !is C -> d }"));
    }

    @ParameterizedTest
    @MethodSource("provideDifferentCodes")
    public void testDifferentCodesHaveDifferentTrees(String src, String dst) throws IOException {
        TreeContext srcTree = generator.generateFrom().string(src);
        TreeContext dstTree = generator.generateFrom().string(dst);
        new TreeValidator().validate(srcTree);
        new TreeValidator().validate(dstTree);
        assertFalse(srcTree.getRoot().isIsomorphicTo(dstTree.getRoot()));
    }

    @Test
    public void testSourcePositions() throws IOException {
        String source = "fun test() {\n    println(\"Hello\")\n}";
        TreeContext context = generator.generateFrom().string(source);

        assertEquals(0, context.getRoot().getPos());
        assertEquals(source.length(), context.getRoot().getLength());
        for (Tree node : context.getRoot().preOrder()) {
            assertTrue(node.getPos() >= 0);
            assertTrue(node.getEndPos() <= source.length());
        }
    }

    @Test
    public void testPsiGeneratorIsDefaultAndTreeSitterRemainsAvailable() {
        TreeGenerators generators = TreeGenerators.getInstance();

        assertEquals("kotlin-psi", generators.find("Example.kt").id);
        assertNotNull(generators.findById("kotlin-treesitter-ng"));
        // By priority, not by the order of their ids.
        assertTrue(generators.findById("kotlin-psi").priority
                < generators.findById("kotlin-treesitter-ng").priority);
    }

    @Test
    public void testGradleScript() throws IOException {
        String script = "plugins { java }\n\nval v = \"1\"\ndependencies { implementation(\"a:b:$v\") }\n";
        Tree root = new KotlinScriptPsiTreeGenerator().generateFrom().string(script).getRoot();

        assertTrue(containsType(root, "KtScript"));
        assertTrue(containsLabel(root, "implementation"));
        assertFalse(containsType(root, "ERROR"));
        // A regular file does not accept statements at the top level.
        assertTrue(containsType(generator.generateFrom().string(script).getRoot(), "ERROR"));
    }

    @Test
    public void testScriptGeneratorIsDefaultForScripts() {
        TreeGenerators generators = TreeGenerators.getInstance();

        assertEquals("kotlin-script-psi", generators.find("build.gradle.kts").id);
        assertEquals("kotlin-script-psi", generators.find("script.main.kts").id);
    }

    private static boolean containsType(Tree root, String type) {
        for (Tree node : root.preOrder()) {
            if (node.getType().name.equals(type)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsLabel(Tree root, String label) {
        for (Tree node : root.preOrder()) {
            if (node.getLabel().equals(label)) {
                return true;
            }
        }
        return false;
    }

    private static boolean onlyOneUpdate(Tree src, Tree dst) {
        TopDownMatcher matcher = new TopDownMatcher();
        MappingStore mappings = matcher.match(src, dst);
        EditScript actions = new SimplifiedChawatheScriptGenerator().computeActions(mappings);
        return actions.size() == 1 && actions.get(0) instanceof Update;
    }
}
