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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.github.gumtreediff.test.MatcherCases;
import com.github.gumtreediff.test.TreeSnapshot;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Pair;

/**
 * Checks the properties that the mappings of any matcher must have, on any pair of trees. Which
 * nodes are mapped is a matter of quality, measured by the benchmark.
 */
public class TestMatcherProperties {
    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource(MatcherCases.ALL)
    void nodesAreMappedAtMostOnce(String matcherId, String fixture, Supplier<Pair<Tree, Tree>> trees) {
        MappingStore mappings = match(matcherId, trees.get());
        // The store has a map for each direction: a node mapped twice makes them disagree.
        for (Tree src : mappings.src.preOrder())
            if (mappings.isSrcMapped(src))
                assertSame(src, mappings.getSrcForDst(mappings.getDstForSrc(src)));
        for (Tree dst : mappings.dst.preOrder())
            if (mappings.isDstMapped(dst))
                assertSame(dst, mappings.getDstForSrc(mappings.getSrcForDst(dst)));
    }

    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource(MatcherCases.ALL)
    void mappedNodesBelongToTheTrees(String matcherId, String fixture, Supplier<Pair<Tree, Tree>> trees) {
        Pair<Tree, Tree> pair = trees.get();
        MappingStore mappings = match(matcherId, pair);
        assertSame(pair.first, mappings.src);
        assertSame(pair.second, mappings.dst);
        Set<Tree> srcs = nodes(pair.first);
        Set<Tree> dsts = nodes(pair.second);
        for (Mapping mapping : mappings) {
            assertTrue(srcs.contains(mapping.first), () -> mapping.first + " is not in the source");
            assertTrue(dsts.contains(mapping.second), () -> mapping.second + " is not in the destination");
        }
    }

    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource(MatcherCases.ALL)
    void mappedNodesHaveTheSameType(String matcherId, String fixture, Supplier<Pair<Tree, Tree>> trees) {
        for (Mapping mapping : match(matcherId, trees.get()))
            assertSame(mapping.first.getType(), mapping.second.getType(), mapping::toString);
    }

    /**
     * Several matchers are run one after the other on the same trees (the benchmark, gumtree-auto):
     * a change to the trees, even to their metadata or a parent link, would affect the next ones.
     */
    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource(MatcherCases.ALL)
    void treesAreLeftUnchanged(String matcherId, String fixture, Supplier<Pair<Tree, Tree>> trees) {
        Pair<Tree, Tree> pair = trees.get();
        TreeSnapshot before = new TreeSnapshot(pair);
        match(matcherId, pair);
        before.assertUnchangedAfter("match");
    }

    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource(MatcherCases.ALL)
    void sameTreesGiveTheSameMappings(String matcherId, String fixture, Supplier<Pair<Tree, Tree>> trees) {
        Pair<Tree, Tree> pair = trees.get();
        assertEquals(match(matcherId, pair).asSet(), match(matcherId, pair).asSet());
    }

    /** The trees are built again, so that a choice depending on their hash codes shows up. */
    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource(MatcherCases.ALL)
    void equalTreesGiveTheSameMappings(String matcherId, String fixture, Supplier<Pair<Tree, Tree>> trees) {
        assertEquals(positions(match(matcherId, trees.get())), positions(match(matcherId, trees.get())));
    }

    private static MappingStore match(String matcherId, Pair<Tree, Tree> trees) {
        return MatcherCases.matcher(matcherId).match(trees.first, trees.second);
    }

    private static Set<Tree> nodes(Tree root) {
        Set<Tree> nodes = Collections.newSetFromMap(new IdentityHashMap<>());
        root.preOrder().forEach(nodes::add);
        return nodes;
    }

    /** The mappings, with each node given by its position in the post-order of its tree. */
    private static Map<Integer, Integer> positions(MappingStore mappings) {
        Map<Integer, Integer> positions = new TreeMap<>();
        for (Mapping mapping : mappings)
            positions.put(mapping.first.getMetrics().position, mapping.second.getMetrics().position);
        return positions;
    }
}
