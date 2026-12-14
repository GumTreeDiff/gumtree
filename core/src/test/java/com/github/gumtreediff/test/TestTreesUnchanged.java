/*
 * This file is part of GumTree.
 *
 * GumTree is free software: you can redistribute it and/or modify it under the
 * terms of the GNU Lesser General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option)
 * any later version.
 *
 * GumTree is distributed in the hope that it will be useful, but WITHOUT ANY
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS
 * FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public License for
 * more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with GumTree. If not, see <http://www.gnu.org/licenses/>.
 *
 * Copyright 2026 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.github.gumtreediff.actions.ChawatheScriptGenerator;
import com.github.gumtreediff.actions.EditScript;
import com.github.gumtreediff.actions.EditScriptGenerator;
import com.github.gumtreediff.actions.InsertDeleteChawatheScriptGenerator;
import com.github.gumtreediff.actions.SimplifiedChawatheScriptGenerator;
import com.github.gumtreediff.actions.cost.EditCost;
import com.github.gumtreediff.actions.cost.NodeEditCost;
import com.github.gumtreediff.actions.cost.PerceivedEditCost;
import com.github.gumtreediff.actions.model.Action;
import com.github.gumtreediff.matchers.Mapping;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.matchers.Matcher;
import com.github.gumtreediff.matchers.Matchers;
import com.github.gumtreediff.matchers.optimal.zs.ZsMatcher;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.tree.TreeMetrics;
import com.github.gumtreediff.tree.Type;
import com.github.gumtreediff.utils.Pair;

/**
 * Checks that matching, edit script generation and edit costs leave their input trees unchanged,
 * and that running them twice on the same trees gives the same result. Several matchers are run
 * one after the other on the same trees (the benchmark, gumtree-auto), so a step that changes the
 * trees, even its own metadata or a parent link, changes the results of the next ones.
 */
public class TestTreesUnchanged {
    /**
     * The matchers that are public but not registered. TopDownMatcher is left out: it only
     * accepts trees of the same shape, and throws on any other pair.
     */
    private static final Map<String, Supplier<Matcher>> UNREGISTERED_MATCHERS = Map.of(
            "ZsMatcher", ZsMatcher::new);

    static Stream<Arguments> matchersAndFixtures() {
        List<String> matchers = new ArrayList<>();
        Matchers.getInstance().getEntries().forEach(entry -> matchers.add(entry.id));
        matchers.sort(null);
        matchers.addAll(UNREGISTERED_MATCHERS.keySet().stream().sorted().toList());

        // Each case loads its own trees, so that a change made in one case cannot leak into another.
        Map<String, Supplier<Pair<Tree, Tree>>> fixtures = new LinkedHashMap<>();
        fixtures.put("action", () -> roots(TreeLoader.getActionPair()));
        fixtures.put("gumtree", () -> roots(TreeLoader.getGumtreePair()));
        fixtures.put("zs", () -> roots(TreeLoader.getZsCustomPair()));
        fixtures.put("zs-slide", () -> roots(TreeLoader.getZsSlidePair()));
        fixtures.put("dummy", () -> roots(TreeLoader.getDummyPair()));
        fixtures.put("cd", () -> roots(TreeLoader.getCdCustomPair()));
        fixtures.put("bottom-up", TreeLoader::getBottomUpPair);
        // Everything is mapped, which takes paths the other pairs do not.
        fixtures.put("identical", () -> new Pair<>(TreeLoader.getDummySrc(), TreeLoader.getDummySrc()));
        // The edit script generators copy the source but use the destination as is: a change
        // made on one side would show on the other.
        fixtures.put("same-object", () -> {
            Tree tree = TreeLoader.getDummySrc();
            return new Pair<>(tree, tree);
        });

        return matchers.stream().flatMap(matcher -> fixtures.entrySet().stream()
                .map(fixture -> Arguments.of(matcher, fixture.getKey(), fixture.getValue())));
    }

    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource("matchersAndFixtures")
    void pipelineLeavesTreesAndMappingsUnchanged(String matcherId, String fixture,
            Supplier<Pair<Tree, Tree>> trees) {
        Pair<Tree, Tree> pair = trees.get();
        Tree src = pair.first;
        Tree dst = pair.second;
        List<NodeState> srcBefore = snapshot(src);
        List<NodeState> dstBefore = snapshot(dst);

        MappingStore mappings = matcher(matcherId).match(src, dst);
        assertUnchanged("match", srcBefore, src, dstBefore, dst);
        // Mapping compares its nodes by identity: a mapping added, removed or redirected shows up.
        Set<Mapping> mappingsBefore = new HashSet<>(mappings.asSet());

        // Generators and costs have no registry: add a new implementation to these lists.
        for (EditScriptGenerator generator : List.of(new ChawatheScriptGenerator(),
                new SimplifiedChawatheScriptGenerator(), new InsertDeleteChawatheScriptGenerator())) {
            generator.computeActions(mappings);
            String step = generator.getClass().getSimpleName();
            assertUnchanged(step, srcBefore, src, dstBefore, dst);
            assertEquals(mappingsBefore, mappings.asSet(), "After " + step + ", the mappings changed");
        }

        for (EditCost cost : List.of(new NodeEditCost(), new PerceivedEditCost())) {
            cost.of(mappings);
            String step = cost.getClass().getSimpleName();
            assertUnchanged(step, srcBefore, src, dstBefore, dst);
            assertEquals(mappingsBefore, mappings.asSet(), "After " + step + ", the mappings changed");
        }
    }

    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource("matchersAndFixtures")
    void pipelineGivesTheSameResultTwice(String matcherId, String fixture, Supplier<Pair<Tree, Tree>> trees) {
        Pair<Tree, Tree> pair = trees.get();
        MappingStore first = matcher(matcherId).match(pair.first, pair.second);
        EditScript firstScript = new SimplifiedChawatheScriptGenerator().computeActions(first);
        MappingStore second = matcher(matcherId).match(pair.first, pair.second);
        EditScript secondScript = new SimplifiedChawatheScriptGenerator().computeActions(second);

        assertEquals(first.asSet(), second.asSet(), "The second run gave different mappings");
        // Action.equals only compares the nodes: the strings also compare the targets and positions.
        assertEquals(describe(firstScript), describe(secondScript), "The second run gave a different edit script");
    }

    private static Matcher matcher(String id) {
        Supplier<Matcher> unregistered = UNREGISTERED_MATCHERS.get(id);
        return unregistered != null ? unregistered.get() : Matchers.getInstance().getMatcher(id);
    }

    private static Pair<Tree, Tree> roots(Pair<TreeContext, TreeContext> contexts) {
        return new Pair<>(contexts.first.getRoot(), contexts.second.getRoot());
    }

    private static List<String> describe(EditScript script) {
        return script.asList().stream().map(Action::toString).toList();
    }

    /** What a step could change in a node: its content, its links and its metrics. */
    private record NodeState(Tree node, Type type, String label, int pos, int length, Tree parent,
            List<Tree> children, Map<String, Object> metadata, int size, int height, int hash,
            int structureHash, int depth, int position) {
    }

    /**
     * The state of every node, in pre-order. Reading the metrics computes them if needed, so that
     * they are computed before the first step and a recomputation on changed trees shows up.
     * Trees do not override equals, so the nodes, parents and children are compared by identity.
     */
    private static List<NodeState> snapshot(Tree root) {
        List<NodeState> states = new ArrayList<>();
        for (Tree t : root.preOrder()) {
            TreeMetrics m = t.getMetrics();
            Map<String, Object> metadata = new LinkedHashMap<>();
            for (Iterator<Map.Entry<String, Object>> it = t.getMetadata(); it.hasNext(); ) {
                Map.Entry<String, Object> entry = it.next();
                metadata.put(entry.getKey(), entry.getValue());
            }
            states.add(new NodeState(t, t.getType(), t.getLabel(), t.getPos(), t.getLength(), t.getParent(),
                    List.copyOf(t.getChildren()), metadata, m.size, m.height, m.hash, m.structureHash,
                    m.depth, m.position));
        }
        return states;
    }

    private static void assertUnchanged(String step, List<NodeState> srcBefore, Tree src,
            List<NodeState> dstBefore, Tree dst) {
        assertUnchanged(step, "source", srcBefore, snapshot(src));
        assertUnchanged(step, "destination", dstBefore, snapshot(dst));
    }

    private static void assertUnchanged(String step, String side, List<NodeState> before, List<NodeState> after) {
        for (int i = 0; i < Math.min(before.size(), after.size()); i++) {
            if (!before.get(i).equals(after.get(i))) {
                fail(String.format("After %s, the %s node %s changed:%n  before: %s%n  after:  %s",
                        step, side, path(before.get(i).node()), before.get(i), after.get(i)));
            }
        }
        if (before.size() != after.size()) {
            fail(String.format("After %s, the %s tree has %d nodes instead of %d",
                    step, side, after.size(), before.size()));
        }
    }

    /** The path of a node from its root, as accepted by Tree.getChild(String), or "root". */
    private static String path(Tree node) {
        List<String> positions = new ArrayList<>();
        for (Tree t = node; t.getParent() != null; t = t.getParent()) {
            positions.addFirst(Integer.toString(t.positionInParent()));
        }
        return positions.isEmpty() ? "root" : String.join(".", positions);
    }
}
