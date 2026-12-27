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

import static com.github.gumtreediff.test.Trees.node;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.github.gumtreediff.actions.NodeChange.Kind;
import com.github.gumtreediff.actions.model.Action;
import com.github.gumtreediff.actions.model.Delete;
import com.github.gumtreediff.actions.model.Insert;
import com.github.gumtreediff.actions.model.Move;
import com.github.gumtreediff.actions.model.TreeDelete;
import com.github.gumtreediff.actions.model.TreeInsert;
import com.github.gumtreediff.actions.model.Update;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.test.MatcherCases;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.tree.TreeUtils;
import com.github.gumtreediff.utils.Pair;

public class TestNodeChanges {
    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource(MatcherCases.ALL)
    void eachActionGivesItsChanges(String matcherId, String fixture, Supplier<Pair<Tree, Tree>> trees) {
        Pair<Tree, Tree> pair = trees.get();
        MappingStore mappings = MatcherCases.matcher(matcherId).match(pair.first, pair.second);
        EditScript script = new SimplifiedChawatheScriptGenerator().computeActions(mappings);
        Diff diff = new Diff(context(pair.first), context(pair.second), mappings, script);

        assertChanges(script.asList().stream().flatMap(a -> srcChange(a, mappings)).toList(), diff.srcChanges());
        assertChanges(script.asList().stream().flatMap(a -> dstChange(a, mappings)).toList(), diff.dstChanges());
        assertInPreOrder(pair.first, diff.srcChanges());
        assertInPreOrder(pair.second, diff.dstChanges());
    }

    /** f(x) becomes g(h(x), 0): f is moved into a new call and renamed. The other nodes of that call are leaves. */
    @Test
    void changesAreInPreOrderWithTheirCounterparts() {
        Tree src = node("file", node("call", "f", node("arg", "x")), node("end"));
        Tree dst = node("file", node("new", node("name", "g"), node("call", "h", node("arg", "x")), node("arg", "0")));
        MappingStore mappings = new MappingStore(src, dst);
        mappings.addMapping(src, dst);
        mappings.addMappingRecursively(src.getChild(0), dst.getChild("0.1"));
        EditScript script = new SimplifiedChawatheScriptGenerator().computeActions(mappings);
        Diff diff = new Diff(context(src), context(dst), mappings, script);

        Tree srcCall = src.getChild(0);
        Tree dstCall = dst.getChild("0.1");
        assertEquals(List.of(
                new NodeChange(Kind.MOVED, srcCall, dstCall),
                new NodeChange(Kind.UPDATED, srcCall, dstCall),
                new NodeChange(Kind.DELETED, src.getChild(1), null)), diff.srcChanges());
        assertEquals(List.of(
                new NodeChange(Kind.INSERTED, dst.getChild(0), null),
                new NodeChange(Kind.INSERTED, dst.getChild("0.0"), null),
                new NodeChange(Kind.MOVED, dstCall, srcCall),
                new NodeChange(Kind.UPDATED, dstCall, srcCall),
                new NodeChange(Kind.INSERTED, dst.getChild("0.2"), null)), diff.dstChanges());
    }

    private static Stream<NodeChange> srcChange(Action action, MappingStore mappings) {
        Tree node = action.getNode();
        if (action instanceof Delete || action instanceof TreeDelete)
            return Stream.of(new NodeChange(Kind.DELETED, node, null));
        return mappedChange(action, node, mappings.getDstForSrc(node));
    }

    private static Stream<NodeChange> dstChange(Action action, MappingStore mappings) {
        Tree node = action.getNode();
        if (action instanceof Insert || action instanceof TreeInsert)
            return Stream.of(new NodeChange(Kind.INSERTED, node, null));
        return mappedChange(action, mappings.getDstForSrc(node), node);
    }

    private static Stream<NodeChange> mappedChange(Action action, Tree node, Tree counterpart) {
        if (action instanceof Move)
            return Stream.of(new NodeChange(Kind.MOVED, node, counterpart));
        return action instanceof Update ? Stream.of(new NodeChange(Kind.UPDATED, node, counterpart)) : Stream.of();
    }

    private static void assertChanges(List<NodeChange> expected, List<NodeChange> actual) {
        assertEquals(new HashSet<>(expected), new HashSet<>(actual));
        assertEquals(expected.size(), actual.size());
    }

    private static void assertInPreOrder(Tree root, List<NodeChange> changes) {
        Set<Tree> changed = new HashSet<>();
        changes.forEach(change -> changed.add(change.node()));
        assertEquals(TreeUtils.preOrder(root).stream().filter(changed::contains).toList(),
                changes.stream().map(NodeChange::node).distinct().toList());
    }

    private static TreeContext context(Tree root) {
        TreeContext context = new TreeContext();
        context.setRoot(root);
        return context;
    }
}
