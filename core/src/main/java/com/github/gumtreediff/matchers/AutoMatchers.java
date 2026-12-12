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
 * Copyright 2024 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */


package com.github.gumtreediff.matchers;

import com.github.gumtreediff.actions.SimplifiedChawatheScriptGenerator;
import com.github.gumtreediff.matchers.heuristic.gt.GreedySubtreeMatcher;
import com.github.gumtreediff.matchers.heuristic.gt.SimpleMarriageBottomUpMatcher;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Registry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

public class AutoMatchers {
    /** The values of {@code st_minprio} tried, in the order used to break ties. */
    private static final int[] MIN_PRIORITIES = {5, 4, 3, 2, 1};

    /** The values of {@code bu_minsim} tried, in the order used to break ties. */
    private static final double[] MIN_SIMILARITIES = {0.1, 0.3, 0.5, 0.7, 0.9};

    /**
     * Runs {@code gumtree-simple-stable} with several values of {@code st_minprio} and
     * {@code bu_minsim}, in parallel, and keeps the mappings giving the shortest edit script.
     * On a tie, the first configuration of {@link #propertiesForSimple()} wins, so the result
     * does not depend on the thread scheduling.
     *
     * <p>Two shortcuts give the same result faster. The top-down phase only depends on
     * {@code st_minprio}, so it runs once per value and its mappings are copied for each value of
     * {@code bu_minsim}. And the configurations often end up with the same mappings: the edit
     * script, the costly part, is computed once for each distinct set of mappings.
     */
    @Register(id = "gumtree-simple-auto", priority = Registry.Priority.HIGH)
    public static class SimpleGumtreeAuto implements Matcher {
        /** The mappings of a configuration, and its rank in {@link #propertiesForSimple()}. */
        private record Candidate(MappingStore mappings, Set<Mapping> mappingSet, int rank) {}

        @Override
        public MappingStore match(Tree src, Tree dst, MappingStore mappings) {
            // The metrics are computed on first access: compute them before the threads share the trees.
            src.getMetrics();
            dst.getMetrics();

            List<MappingStore> topDownMappings = IntStream.range(0, MIN_PRIORITIES.length).parallel()
                    .mapToObj(p -> {
                        GumtreeProperties properties = new GumtreeProperties();
                        properties.put(ConfigurationOptions.st_minprio, MIN_PRIORITIES[p]);
                        Matcher topDown = new GreedySubtreeMatcher();
                        topDown.configure(properties);
                        return topDown.match(src, dst, new MappingStore(src, dst));
                    }).toList();

            int configurations = MIN_SIMILARITIES.length * MIN_PRIORITIES.length;
            List<Candidate> candidates = IntStream.range(0, configurations).parallel().mapToObj(rank -> {
                GumtreeProperties properties = new GumtreeProperties();
                properties.put(ConfigurationOptions.bu_minsim, MIN_SIMILARITIES[rank / MIN_PRIORITIES.length]);
                Matcher bottomUp = new SimpleMarriageBottomUpMatcher();
                bottomUp.configure(properties);
                MappingStore candidate = bottomUp.match(src, dst,
                        new MappingStore(topDownMappings.get(rank % MIN_PRIORITIES.length)));
                return new Candidate(candidate, new HashSet<>(candidate.asSet()), rank);
            }).toList();

            // The first candidate of each distinct set of mappings, in rank order.
            Map<Set<Mapping>, Candidate> distinct = new LinkedHashMap<>();
            for (Candidate candidate : candidates)
                distinct.putIfAbsent(candidate.mappingSet(), candidate);

            return distinct.values().parallelStream()
                    .map(candidate -> Map.entry(candidate,
                            new SimplifiedChawatheScriptGenerator().computeActions(candidate.mappings()).size()))
                    .min(Comparator.<Map.Entry<Candidate, Integer>>comparingInt(Map.Entry::getValue)
                            .thenComparingInt(entry -> entry.getKey().rank()))
                    .orElseThrow().getKey().mappings();
        }
    }

    /**
     * The configurations tried by {@link SimpleGumtreeAuto}, in the order used to break ties.
     */
    static List<GumtreeProperties> propertiesForSimple() {
        List<GumtreeProperties> properties = new ArrayList<>();
        for (double minSim : MIN_SIMILARITIES) {
            for (int minPrio : MIN_PRIORITIES) {
                GumtreeProperties prop = new GumtreeProperties();
                prop.put(ConfigurationOptions.st_minprio, minPrio);
                prop.put(ConfigurationOptions.bu_minsim, minSim);
                properties.add(prop);
            }
        }
        return properties;
    }
}
