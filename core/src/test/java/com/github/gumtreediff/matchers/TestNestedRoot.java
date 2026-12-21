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

package com.github.gumtreediff.matchers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.github.gumtreediff.actions.ChawatheScriptGenerator;
import com.github.gumtreediff.actions.model.Action;
import com.github.gumtreediff.actions.model.Delete;
import com.github.gumtreediff.actions.model.Insert;
import com.github.gumtreediff.tree.DefaultTree;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TypeSet;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** The whole tree of a version is nested in the other version, under a root of the same type. */
public class TestNestedRoot {
    static Stream<Matcher> matchers() {
        return Stream.of(new CompositeMatchers.MutualGumtree(), new CompositeMatchers.SimpleGumtree(),
                new CompositeMatchers.HybridGumtree(), new CompositeMatchers.PqGumtree(),
                new CompositeMatchers.ClassicGumtree(), new CompositeMatchers.XyMatcher(),
                new AutoMatchers.AutoGumtree());
    }

    @ParameterizedTest
    @MethodSource("matchers")
    public void testWrappedRoot(Matcher matcher) {
        Tree src = inner();
        Tree dst = wrapped();
        MappingStore mappings = matcher.match(src, dst);
        assertOneToOne(mappings);
        assertSame(dst.getChild(1), mappings.getDstForSrc(src));
        assertNull(mappings.getSrcForDst(dst));
        assertEquals(List.of(2L, 0L), insertsAndDeletes(mappings));
    }

    @ParameterizedTest
    @MethodSource("matchers")
    public void testUnwrappedRoot(Matcher matcher) {
        Tree src = wrapped();
        Tree dst = inner();
        MappingStore mappings = matcher.match(src, dst);
        assertOneToOne(mappings);
        assertSame(dst, mappings.getDstForSrc(src.getChild(1)));
        assertNull(mappings.getDstForSrc(src));
        assertEquals(List.of(0L, 2L), insertsAndDeletes(mappings));
    }

    private static Tree inner() {
        return node("object", "", node("key", "a"), node("value", "1"));
    }

    private static Tree wrapped() {
        return node("object", "", node("key", "b"), inner());
    }

    private static Tree node(String type, String label, Tree... children) {
        Tree tree = new DefaultTree(TypeSet.type(type), label);
        for (Tree child : children)
            tree.addChild(child);
        return tree;
    }

    private static void assertOneToOne(MappingStore mappings) {
        for (Tree t : mappings.src.preOrder())
            if (mappings.isSrcMapped(t))
                assertSame(t, mappings.getSrcForDst(mappings.getDstForSrc(t)));
        for (Tree t : mappings.dst.preOrder())
            if (mappings.isDstMapped(t))
                assertSame(t, mappings.getDstForSrc(mappings.getSrcForDst(t)));
    }

    private static List<Long> insertsAndDeletes(MappingStore mappings) {
        List<Action> actions = new ChawatheScriptGenerator().computeActions(mappings).asList();
        return List.of(actions.stream().filter(a -> a instanceof Insert).count(),
                actions.stream().filter(a -> a instanceof Delete).count());
    }
}
