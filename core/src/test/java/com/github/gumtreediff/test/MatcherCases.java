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

package com.github.gumtreediff.test;

import static com.github.gumtreediff.test.Trees.node;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.params.provider.Arguments;

import com.github.gumtreediff.matchers.Matcher;
import com.github.gumtreediff.matchers.Matchers;
import com.github.gumtreediff.matchers.optimal.zs.ZsMatcher;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Pair;

/** Every matcher on every pair of trees, for the tests of properties that hold in all cases. */
public final class MatcherCases {
    /** The method giving the cases, for {@code @MethodSource}. */
    public static final String ALL = "com.github.gumtreediff.test.MatcherCases#all";

    /**
     * The matchers that are public but not registered. TopDownMatcher is left out: it only
     * accepts trees of the same shape, and throws on any other pair.
     */
    private static final Map<String, Supplier<Matcher>> UNREGISTERED_MATCHERS = Map.of(
            "ZsMatcher", ZsMatcher::new);

    private static final int RANDOM_PAIRS = 50;

    private MatcherCases() {}

    /** The cases: the ID of a matcher, the name of a pair of trees, and a supplier building the pair. */
    public static Stream<Arguments> all() {
        List<String> matchers = new ArrayList<>();
        Matchers.getInstance().getEntries().forEach(entry -> matchers.add(entry.id));
        matchers.sort(null);
        matchers.addAll(UNREGISTERED_MATCHERS.keySet().stream().sorted().toList());

        // Each case builds its own trees, so that a change made in one case cannot leak into another.
        Map<String, Supplier<Pair<Tree, Tree>>> fixtures = new LinkedHashMap<>();
        fixtures.put("action", SampleTrees::getActionPair);
        fixtures.put("gumtree", SampleTrees::getGumtreePair);
        fixtures.put("zs", SampleTrees::getZsCustomPair);
        fixtures.put("zs-slide", SampleTrees::getZsSlidePair);
        fixtures.put("dummy", SampleTrees::getDummyPair);
        fixtures.put("cd", SampleTrees::getCdCustomPair);
        fixtures.put("bottom-up", SampleTrees::getBottomUpPair);
        // Everything is mapped, which takes paths the other pairs do not.
        fixtures.put("identical", () -> new Pair<>(SampleTrees.getDummySrc(), SampleTrees.getDummySrc()));
        // The edit script generators copy the source but use the destination as is: a change
        // made on one side would show on the other.
        fixtures.put("same-object", () -> {
            Tree tree = SampleTrees.getDummySrc();
            return new Pair<>(tree, tree);
        });
        // The whole source is copied under different parents: a root has no parent to compare.
        fixtures.put("root-copies", () -> new Pair<>(node("o", node("k")),
                node("a", node("o", node("k")), node("a", node("o", node("k"))))));
        fixtures.put("root-copies-reversed", () -> new Pair<>(
                node("a", node("o", node("k")), node("a", node("o", node("k")))), node("o", node("k"))));
        fixtures.put("root-types", () -> new Pair<>(node("o", node("k", "a"), node("v")),
                node("a", node("k", "a"), node("v"))));
        fixtures.put("root-labels", () -> new Pair<>(node("o", "a"), node("o", "b")));
        // The roots are not mapped, and a node is deleted inside a subtree that moves.
        fixtures.put("root-types-deletion", () -> new Pair<>(
                node("o", node("p", node("k", "a"), node("k", "b"), node("v", "c"))),
                node("a", node("p", node("k", "a"), node("k", "b")))));
        // The Zhang-Shasha algorithm maps the matched nodes to others: found from random trees.
        fixtures.put("last-chance-classic", () -> new Pair<>(
                node("t3", "l2", node("t1", "l3",
                        node("t2", node("t3"), node("t0", "l0"), node("t1", "l0")),
                        node("t1", node("t2", "l0"), node("t1", "l2"), node("t2", "l1")))),
                node("t3", "l2", node("t1",
                        node("t2", "l0"), node("t1", "l2"), node("t2", "l1"),
                        node("t2", node("t3"), node("t0", "l0"), node("t1", "l0"))))));
        fixtures.put("last-chance-hybrid", () -> new Pair<>(
                node("t2", "l1", node("t1",
                        node("t3", "l0", node("t0"), node("t1")),
                        node("t1", node("t3", "l2"), node("t2", node("t3"))))),
                node("t2", "l1", node("t1",
                        node("t3", "l2"),
                        node("t2", node("t3", "l0", node("t0"), node("t1")))))));
        for (int seed = 0; seed < RANDOM_PAIRS; seed++) {
            int s = seed;
            fixtures.put("random-" + seed, () -> RandomTrees.pair(s));
        }

        return matchers.stream().flatMap(matcher -> fixtures.entrySet().stream()
                .map(fixture -> Arguments.of(matcher, fixture.getKey(), fixture.getValue())));
    }

    /** A new matcher, from the ID given by a case. */
    public static Matcher matcher(String id) {
        Supplier<Matcher> unregistered = UNREGISTERED_MATCHERS.get(id);
        return unregistered != null ? unregistered.get() : Matchers.getInstance().getMatcher(id);
    }
}
