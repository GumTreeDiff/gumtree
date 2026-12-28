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

import com.github.gumtreediff.gen.TreeGenerator;
import org.atteo.classindex.ClassIndex;
import org.junit.jupiter.api.Test;
import org.treesitter.TSLanguage;
import org.treesitter.TSSymbolType;

import java.lang.reflect.Modifier;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class TreeSitterRulesTest {
    private static final TSLanguage PYTHON = new PythonTreeSitterNgTreeGenerator().getTreeSitterLanguage();

    @Test
    public void testRulesOnlyNameNodesOfTheGrammars() throws ReflectiveOperationException {
        int languages = 0;
        for (Class<? extends TreeGenerator> generatorClass : ClassIndex.getSubclasses(TreeGenerator.class)) {
            if (Modifier.isAbstract(generatorClass.getModifiers()))
                continue;
            if (generatorClass.getDeclaredConstructor().newInstance() instanceof AbstractTreeSitterNgGenerator g) {
                assertEquals(Set.of(), RuleTables.unknownNodes(g.rules(), g.getTreeSitterLanguage()),
                        generatorClass.getSimpleName());
                languages++;
            }
        }
        assertTrue(languages >= 18, languages + " languages");
    }

    @Test
    public void testNamesWithSpaces() {
        RuleTables tables = tables(new TreeSitterRules().alias("operator", "not in"));
        assertEquals("operator", action(tables.rootTable().actions(), "not in").type().name);
        assertEquals("in", action(tables.rootTable().actions(), "in").type().name);
    }

    @Test
    public void testRulesInsideAParentWin() {
        RuleTables tables = tables(new TreeSitterRules()
                .ignore(":", "in")
                .alias("general", "+", "-")
                .inside("slice", in -> in.keep(":").ignore("-").alias("special", "+", "in")));
        RuleTables.Action[] general = children(tables, "module").actions();
        assertTrue(action(general, ":").ignored());
        assertTrue(action(general, "in").ignored());
        assertEquals("general", action(general, "+").type().name);
        assertFalse(action(general, "-").ignored());

        RuleTables.Action[] slice = children(tables, "slice").actions();
        assertFalse(action(slice, ":").ignored());
        assertFalse(action(slice, "in").ignored());
        assertEquals("special", action(slice, "in").type().name);
        assertEquals("special", action(slice, "+").type().name);
        assertTrue(action(slice, "-").ignored());
    }

    @Test
    public void testIgnoredTokens() {
        // lambda is a keyword and the node that contains it
        RuleTables tables = tables(new TreeSitterRules().ignoreTokens("lambda"));
        int ignored = 0;
        int kept = 0;
        for (int symbol = 0; symbol < PYTHON.symbolCount(); symbol++) {
            if (PYTHON.symbolName(symbol).equals("lambda")) {
                if (RuleTables.get(tables.rootTable().actions(), symbol).ignored())
                    ignored++;
                else
                    kept++;
            }
        }
        assertEquals(1, ignored);
        assertTrue(kept >= 1);
        assertEquals(Set.of("call"),
                RuleTables.unknownNodes(new TreeSitterRules().ignoreTokens("call", "lambda"), PYTHON));
    }

    @Test
    public void testFlattenUnless() {
        RuleTables tables = tables(new TreeSitterRules().flatten("list").flattenUnless("string", "interpolation"));
        RuleTables.Action string = action(tables.rootTable().actions(), "string");
        assertTrue(string.flattened());
        assertTrue(RuleTables.get(string.parts(), symbol("interpolation")));
        assertFalse(RuleTables.get(string.parts(), symbol("string_content")));
        assertNull(action(tables.rootTable().actions(), "list").parts());
        assertEquals(Set.of("no_node", "no_part"),
                RuleTables.unknownNodes(new TreeSitterRules().flattenUnless("no_node", "no_part"), PYTHON));
        assertThrows(IllegalArgumentException.class,
                () -> new TreeSitterRules().flatten("string").flattenUnless("string", "interpolation"));
    }

    @Test
    public void testNestedInside() {
        RuleTables tables = tables(new TreeSitterRules().ignoreTokens(",")
                .inside("call", in -> in.inside("list", list -> list.keep(",")))
                .inside("tuple", in -> in.keep(",")));
        assertTrue(action(children(tables, "list").actions(), ",").ignored());
        RuleTables.Table call = children(tables, "call");
        assertTrue(action(call.actions(), ",").ignored());
        RuleTables.Table list = tables.childrenTable(call, symbol("list"));
        assertFalse(action(list.actions(), ",").ignored());
        // further down, the rules of the language apply again
        assertTrue(action(tables.childrenTable(list, symbol("list")).actions(), ",").ignored());
        assertFalse(action(tables.childrenTable(list, symbol("tuple")).actions(), ",").ignored());
    }

    @Test
    public void testIgnoreTokenAndFlattenNodeWithSameName() {
        RuleTables tables = tables(new TreeSitterRules().ignoreTokens("lambda").flatten("lambda"));
        for (int symbol = 0; symbol < PYTHON.symbolCount(); symbol++)
            if (PYTHON.symbolName(symbol).equals("lambda")) {
                boolean token = PYTHON.symbolType(symbol) == TSSymbolType.TSSymbolTypeAnonymous;
                assertEquals(token, RuleTables.get(tables.rootTable().actions(), symbol).ignored());
            }
        assertThrows(IllegalArgumentException.class, () -> new TreeSitterRules().ignore("lambda").flatten("lambda"));
    }

    @Test
    public void testSyntaxErrorsHaveAnAction() {
        RuleTables tables = tables(new TreeSitterRules().ignore("ERROR"));
        assertTrue(RuleTables.get(tables.rootTable().actions(), 65535).ignored());
        assertSame(tables.rootTable(), tables.childrenTable(tables.rootTable(), 65535));
    }

    @Test
    public void testMistakes() {
        TreeSitterRules rules = new TreeSitterRules().ignore("nope", "(").inside("no_parent", in -> in.ignore("no"));
        assertEquals(Set.of("nope", "no_parent", "no"), RuleTables.unknownNodes(rules, PYTHON));
        assertThrows(IllegalStateException.class, () -> new TreeSitterRules().keep("("));
        assertThrows(IllegalArgumentException.class, () -> new TreeSitterRules().alias("a", "+").alias("b", "+"));
        assertThrows(IllegalArgumentException.class, () -> new TreeSitterRules().alias("a", "+").ignore("+"));
        assertThrows(IllegalArgumentException.class,
                () -> new TreeSitterRules().inside("call", in -> in).inside("call", in -> in));
    }

    private static RuleTables.Table children(RuleTables tables, String parent) {
        return tables.childrenTable(tables.rootTable(), symbol(parent));
    }

    private static RuleTables tables(TreeSitterRules rules) {
        return new RuleTables(rules, PYTHON);
    }

    private static RuleTables.Action action(RuleTables.Action[] actions, String name) {
        return RuleTables.get(actions, symbol(name));
    }

    private static int symbol(String name) {
        for (int symbol = 0; symbol < PYTHON.symbolCount(); symbol++)
            if (PYTHON.symbolName(symbol).equals(name))
                return symbol;
        throw new IllegalArgumentException(name);
    }
}
