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

package com.github.gumtreediff.actions.cost;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.github.gumtreediff.matchers.Mapping;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.test.MatcherCases;
import com.github.gumtreediff.test.TreeSnapshot;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Pair;

/**
 * Checks the properties that any edit cost must have, on the mappings of any matcher.
 * The costs have no registry: add a new one to the list below.
 */
public class TestEditCostProperties {
    private static final List<EditCost> COSTS = List.of(new NodeEditCost(), new PerceivedEditCost());

    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource(MatcherCases.ALL)
    void treesAndMappingsAreLeftUnchanged(String matcherId, String fixture, Supplier<Pair<Tree, Tree>> trees) {
        Pair<Tree, Tree> pair = trees.get();
        MappingStore mappings = MatcherCases.matcher(matcherId).match(pair.first, pair.second);
        TreeSnapshot treesBefore = new TreeSnapshot(pair);
        // Mapping compares its nodes by identity: a mapping added, removed or redirected shows up.
        Set<Mapping> mappingsBefore = new HashSet<>(mappings.asSet());

        for (EditCost cost : COSTS) {
            cost.of(mappings);
            String step = cost.getClass().getSimpleName();
            treesBefore.assertUnchangedAfter(step);
            assertEquals(mappingsBefore, mappings.asSet(), "After " + step + ", the mappings changed");
        }
    }
}
