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
 * Copyright 2011-2015 Jean-Rémy Falleri <jr.falleri@gmail.com>
 * Copyright 2011-2015 Floréal Morandat <florealm@gmail.com>
 */

package com.github.gumtreediff.test;

import com.github.gumtreediff.matchers.Mapping;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.matchers.heuristic.XyBottomUpMatcher;
import com.github.gumtreediff.tree.DefaultTree;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TypeSet;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

public class TestXyMatcher {
    private static Tree node(String type, Tree... children) {
        Tree tree = new DefaultTree(TypeSet.type(type));
        for (Tree child : children)
            tree.addChild(child);
        return tree;
    }

    @Test
    public void testLastChanceMatchingKeepsMappingsOneToOne() {
        // The destination a is already mapped from the source a inside b: when matching the
        // children of the roots, it must not be mapped from the other source a too.
        Tree src = node("r", node("a"), node("b", node("a")));
        Tree dst = node("r", node("a"), node("b"));
        MappingStore mappings = new MappingStore(src, dst);
        mappings.addMapping(src.getChild("1.0"), dst.getChild(0));
        new XyBottomUpMatcher().match(src, dst, mappings);
        for (Mapping mapping : mappings)
            assertSame(mapping.first, mappings.getSrcForDst(mapping.second), mapping.toString());
        assertFalse(mappings.isSrcMapped(src.getChild(0)));
    }

    @Test
    public void testBreaksTiesInSourceOrder() {
        // Both destination a nodes are as similar to the source a: the first one, in the
        // order of the source descendants, wins. The trees are built again on each run, so
        // that a choice depending on their hash codes would show up.
        for (int run = 0; run < 50; run++) {
            Tree src = node("r", node("a", node("x"), node("y")));
            Tree dst = node("r", node("a", node("x")), node("a", node("y")));
            MappingStore mappings = new MappingStore(src, dst);
            mappings.addMapping(src.getChild("0.0"), dst.getChild("0.0"));
            mappings.addMapping(src.getChild("0.1"), dst.getChild("1.0"));
            new XyBottomUpMatcher().match(src, dst, mappings);
            assertSame(dst.getChild(0), mappings.getDstForSrc(src.getChild(0)));
        }
    }
}
