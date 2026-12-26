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
 * Copyright 2019 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.matchers;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.DefaultTree;
import com.github.gumtreediff.tree.TypeSet;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.github.gumtreediff.test.Trees.node;
import static org.junit.jupiter.api.Assertions.*;

public class TestMappingStore {
    private final Tree src = node("t", node("a", node("b")), node("a"));
    private final Tree dst = node("t", node("a", node("b")), node("a"));
    private final Tree src0 = src.getChild(0);
    private final Tree src1 = src.getChild(1);
    private final Tree dst0 = dst.getChild(0);
    private final Tree dst1 = dst.getChild(1);
    private final MappingStore ms = new MappingStore(src, dst);

    @Test
    void newStoreIsEmpty() {
        assertMappings(ms);
        assertFalse(ms.isSrcMapped(src));
        assertFalse(ms.isDstMapped(dst));
        assertFalse(ms.has(src, dst));
    }

    @Test
    void addedMappingIsFoundFromBothNodes() {
        ms.addMapping(src0, dst1);
        assertMappings(ms, new Mapping(src0, dst1));
        assertTrue(ms.isSrcMapped(src0));
        assertTrue(ms.isDstMapped(dst1));
        assertTrue(ms.has(src0, dst1));
        assertFalse(ms.has(src0, dst0));
    }

    @Test
    void sameMappingCanBeAddedAgain() {
        ms.addMapping(src0, dst0);
        ms.addMapping(src0, dst0);
        assertMappings(ms, new Mapping(src0, dst0));
    }

    @Test
    void mappedSourceCannotBeMappedToAnotherNode() {
        ms.addMapping(src0, dst0);
        assertThrows(IllegalArgumentException.class, () -> ms.addMapping(src0, dst1));
        assertMappings(ms, new Mapping(src0, dst0));
    }

    @Test
    void mappedDestinationCannotBeMappedToAnotherNode() {
        ms.addMapping(src0, dst0);
        assertThrows(IllegalArgumentException.class, () -> ms.addMapping(src1, dst0));
        assertMappings(ms, new Mapping(src0, dst0));
    }

    @Test
    void twoMappedNodesCannotBeMappedTogether() {
        ms.addMapping(src0, dst0);
        ms.addMapping(src1, dst1);
        assertThrows(IllegalArgumentException.class, () -> ms.addMapping(src0, dst1));
        assertMappings(ms, new Mapping(src0, dst0), new Mapping(src1, dst1));
    }

    @Test
    void recursiveMappingIncludesTheDescendants() {
        ms.addMappingRecursively(src0, dst0);
        assertMappings(ms, new Mapping(src0, dst0), new Mapping(src0.getChild(0), dst0.getChild(0)));
    }

    @Test
    void removedMappingIsNoLongerFound() {
        ms.addMapping(src0, dst0);
        ms.addMapping(src1, dst1);
        ms.removeMapping(src0, dst0);
        assertMappings(ms, new Mapping(src1, dst1));
        ms.addMapping(src0, dst0);
        assertMappings(ms, new Mapping(src0, dst0), new Mapping(src1, dst1));
    }

    @Test
    void removingNodesNotMappedTogetherHasNoEffect() {
        ms.addMapping(src0, dst0);
        ms.addMapping(src1, dst1);
        ms.removeMapping(src0, dst1);
        ms.removeMapping(src, dst);
        assertMappings(ms, new Mapping(src0, dst0), new Mapping(src1, dst1));
    }

    @Test
    void nodesAreUnmappedOnlyIfNoneIsMapped() {
        ms.addMapping(src0, dst0);
        assertFalse(ms.areBothUnmapped(src0, dst0));
        assertFalse(ms.areBothUnmapped(src0, dst1));
        assertFalse(ms.areBothUnmapped(src1, dst0));
        assertTrue(ms.areBothUnmapped(src1, dst1));
        assertFalse(ms.areSrcsUnmapped(List.of(src1, src0)));
        assertTrue(ms.areSrcsUnmapped(List.of(src1, src)));
        assertFalse(ms.areDstsUnmapped(List.of(dst1, dst0)));
        assertTrue(ms.areDstsUnmapped(List.of(dst1, dst)));
    }

    @Test
    void mappingIsAllowedBetweenUnmappedNodesOfTheSameType() {
        assertTrue(ms.isMappingAllowed(src0, dst1));
        assertFalse(ms.isMappingAllowed(src0, dst));
        ms.addMapping(src0, dst0);
        assertFalse(ms.isMappingAllowed(src0, dst1));
        assertFalse(ms.isMappingAllowed(src1, dst0));
    }

    @Test
    void unmappedDescendantsDoNotIncludeTheNodeItself() {
        assertTrue(ms.hasUnmappedSrcChildren(src0));
        assertTrue(ms.hasUnmappedDstChildren(dst0));
        ms.addMapping(src0.getChild(0), dst0.getChild(0));
        assertFalse(ms.hasUnmappedSrcChildren(src0));
        assertFalse(ms.hasUnmappedDstChildren(dst0));
    }

    @Test
    void copyIsIndependent() {
        ms.addMapping(src0, dst0);
        MappingStore copy = new MappingStore(ms);
        assertSame(src, copy.src);
        assertSame(dst, copy.dst);
        copy.addMapping(src1, dst1);
        assertMappings(ms, new Mapping(src0, dst0));
        assertMappings(copy, new Mapping(src0, dst0), new Mapping(src1, dst1));
    }

    /** The store contains exactly these mappings, in both directions. */
    private void assertMappings(MappingStore store, Mapping... expected) {
        assertEquals(Set.of(expected), store.asSet());
        assertEquals(expected.length, store.size());
        for (Tree t : src.preOrder())
            if (store.isSrcMapped(t))
                assertSame(t, store.getSrcForDst(store.getDstForSrc(t)));
            else
                assertNull(store.getDstForSrc(t));
        for (Tree t : dst.preOrder())
            if (store.isDstMapped(t))
                assertSame(t, store.getDstForSrc(store.getSrcForDst(t)));
            else
                assertNull(store.getSrcForDst(t));
    }

    @Test
    public void testMultiMappingStore() {
        MultiMappingStore ms = new MultiMappingStore();
        Tree t1 = new DefaultTree(TypeSet.type("foo"));
        Tree t2 = new DefaultTree(TypeSet.type("foo"));
        ms.addMapping(t1, t2);
        assertEquals(1, ms.size());
        assertTrue(ms.has(t1, t2));
        assertTrue(ms.isSrcUnique(t1));
        assertTrue(ms.isDstUnique(t2));
        Tree t3 = new DefaultTree(TypeSet.type("foo"));
        Tree t4 = new DefaultTree(TypeSet.type("foo"));
        ms.addMapping(t3, t4);
        assertEquals(2, ms.size());
        assertTrue(ms.has(t3, t4));
        assertTrue(ms.isSrcUnique(t3));
        assertTrue(ms.isDstUnique(t4));
        ms.addMapping(t1, t4);
        assertEquals(3, ms.size());
        assertTrue(ms.has(t1, t4));
        assertFalse(ms.isSrcUnique(t1));
        assertFalse(ms.isDstUnique(t4));
        assertTrue(ms.isSrcUnique(t3));
        assertTrue(ms.isDstUnique(t2));
        ms.removeMapping(t1, t4);
        assertEquals(2, ms.size());
        assertTrue(ms.isSrcUnique(t1));
        assertTrue(ms.isDstUnique(t2));
        assertTrue(ms.isSrcUnique(t3));
        assertTrue(ms.isDstUnique(t4));
    }
}
