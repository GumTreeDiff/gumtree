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

package com.github.gumtreediff.actions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.github.gumtreediff.actions.model.Action;
import com.github.gumtreediff.actions.model.Delete;
import com.github.gumtreediff.actions.model.Insert;
import com.github.gumtreediff.actions.model.Move;
import com.github.gumtreediff.actions.model.TreeDelete;
import com.github.gumtreediff.actions.model.TreeInsert;
import com.github.gumtreediff.actions.model.Update;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.test.MatcherCases;
import com.github.gumtreediff.test.ScriptReplay;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeUtils;
import com.github.gumtreediff.utils.Pair;

/**
 * Checks what the scripts of each generator of the Chawathe family must contain, on the mappings
 * of any matcher. What any generator must do is in {@link TestEditScriptGeneratorProperties}.
 */
public class TestChawatheScripts {
    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource(MatcherCases.ALL)
    void chawatheTurnsTheSourceIntoTheDestination(String matcherId, String fixture,
            Supplier<Pair<Tree, Tree>> trees) {
        assertReplayGivesTheDestination(new ChawatheScriptGenerator(), match(matcherId, trees));
    }

    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource(MatcherCases.ALL)
    void chawatheFollowsTheMappings(String matcherId, String fixture, Supplier<Pair<Tree, Tree>> trees) {
        MappingStore mappings = match(matcherId, trees);
        Map<Class<? extends Action>, List<Tree>> expected = Map.of(
                Delete.class, nodes(mappings.src).stream().filter(t -> !mappings.isSrcMapped(t)).toList(),
                Insert.class, nodes(mappings.dst).stream().filter(t -> !mappings.isDstMapped(t)).toList(),
                Update.class, mappings.asSet().stream()
                        .filter(m -> !m.first.getLabel().equals(m.second.getLabel())).map(m -> m.first).toList());

        EditScript script = new ChawatheScriptGenerator().computeActions(mappings);

        expected.forEach((type, nodes) ->
                assertEquals(count(nodes), count(nodesOf(script, type)), type.getSimpleName()));
        List<Tree> moved = nodesOf(script, Move.class);
        assertTrue(moved.stream().allMatch(mappings::isSrcMapped), "An unmapped node is moved");
        assertEquals(new HashSet<>(moved).size(), moved.size(), "A node is moved twice");
    }

    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource(MatcherCases.ALL)
    void simplifiedTurnsTheSourceIntoTheDestination(String matcherId, String fixture,
            Supplier<Pair<Tree, Tree>> trees) {
        assertReplayGivesTheDestination(new SimplifiedChawatheScriptGenerator(), match(matcherId, trees));
    }

    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource(MatcherCases.ALL)
    void simplifiedGroupsTheWholeSubtrees(String matcherId, String fixture, Supplier<Pair<Tree, Tree>> trees) {
        MappingStore mappings = match(matcherId, trees);
        Map<Tree, Class<? extends Action>> expected = new HashMap<>();
        expected.putAll(grouped(mappings.src, mappings::isSrcMapped, Delete.class, TreeDelete.class));
        expected.putAll(grouped(mappings.dst, mappings::isDstMapped, Insert.class, TreeInsert.class));

        EditScript script = new ChawatheScriptGenerator().computeActions(mappings);
        EditScript simplified = new SimplifiedChawatheScriptGenerator().computeActions(mappings);

        // toMap fails when a node has two actions.
        assertEquals(expected, simplified.asList().stream().filter(a -> !isMoveOrUpdate(a))
                .collect(Collectors.toMap(Action::getNode, Action::getClass)));
        assertEquals(script.asList().stream().filter(TestChawatheScripts::isMoveOrUpdate).toList(),
                simplified.asList().stream().filter(TestChawatheScripts::isMoveOrUpdate).toList());
    }

    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource(MatcherCases.ALL)
    void insertDeleteTurnsTheSourceIntoTheDestination(String matcherId, String fixture,
            Supplier<Pair<Tree, Tree>> trees) {
        assertReplayGivesTheDestination(new InsertDeleteChawatheScriptGenerator(), match(matcherId, trees));
    }

    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource(MatcherCases.ALL)
    void insertDeleteOnlyInsertsAndDeletes(String matcherId, String fixture, Supplier<Pair<Tree, Tree>> trees) {
        for (Action action : new InsertDeleteChawatheScriptGenerator().computeActions(match(matcherId, trees)))
            assertTrue(action instanceof Insert || action instanceof TreeInsert
                    || action instanceof Delete || action instanceof TreeDelete, action::toString);
    }

    private static void assertReplayGivesTheDestination(EditScriptGenerator generator, MappingStore mappings) {
        Tree result = ScriptReplay.run(mappings.src, generator.computeActions(mappings));
        assertEquals(describe(mappings.dst), describe(result));
    }

    private static MappingStore match(String matcherId, Supplier<Pair<Tree, Tree>> trees) {
        Pair<Tree, Tree> pair = trees.get();
        return MatcherCases.matcher(matcherId).match(pair.first, pair.second);
    }

    /**
     * The type of the action expected on each node of a tree. The largest subtrees without any
     * mapped node have a single action, on their root. The other unmapped nodes have their own.
     */
    private static Map<Tree, Class<? extends Action>> grouped(Tree root, Predicate<Tree> isMapped,
            Class<? extends Action> onNode, Class<? extends Action> onTree) {
        Map<Tree, Class<? extends Action>> actions = new HashMap<>();
        for (Tree t : nodes(root))
            if (!isMapped.test(t) && (t == root || !isWhole(t.getParent(), isMapped)))
                actions.put(t, isWhole(t, isMapped) && !t.isLeaf() ? onTree : onNode);
        return actions;
    }

    private static boolean isWhole(Tree tree, Predicate<Tree> isMapped) {
        return nodes(tree).stream().noneMatch(isMapped);
    }

    private static boolean isMoveOrUpdate(Action action) {
        return action instanceof Move || action instanceof Update;
    }

    private static List<Tree> nodesOf(EditScript script, Class<? extends Action> type) {
        return script.asList().stream().filter(type::isInstance).map(Action::getNode).toList();
    }

    /** How many times each node is there. */
    private static Map<Tree, Integer> count(List<Tree> nodes) {
        Map<Tree, Integer> counts = new HashMap<>();
        nodes.forEach(node -> counts.merge(node, 1, Integer::sum));
        return counts;
    }

    private static List<Tree> nodes(Tree tree) {
        return TreeUtils.preOrder(tree);
    }

    /** The types, labels and shape of a tree, without the positions, which the actions do not carry. */
    private static String describe(Tree tree) {
        return tree.getType() + ":" + tree.getLabel()
                + tree.getChildren().stream().map(TestChawatheScripts::describe).toList();
    }
}
