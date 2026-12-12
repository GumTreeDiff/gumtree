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
 * Copyright 2020 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.matchers;

import com.github.gumtreediff.actions.SimplifiedChawatheScriptGenerator;
import com.github.gumtreediff.test.TreeLoader;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.utils.Pair;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class TestAutoMatcher {
    private static int editScriptSize(MappingStore mappings) {
        return new SimplifiedChawatheScriptGenerator().computeActions(mappings).size();
    }

    @Test
    public void testAutoMatcherKeepsTheShortestEditScript() {
        Pair<TreeContext, TreeContext> trees = TreeLoader.getGumtreePair();
        Tree src = trees.first.getRoot();
        Tree dst = trees.second.getRoot();
        int shortest = Integer.MAX_VALUE;
        for (GumtreeProperties properties : AutoMatchers.propertiesForSimple()) {
            Matcher matcher = new CompositeMatchers.StableGumtree();
            matcher.configure(properties);
            shortest = Math.min(shortest, editScriptSize(matcher.match(src, dst)));
        }
        MappingStore mappings = new AutoMatchers.AutoGumtree().match(src, dst);
        assertEquals(shortest, editScriptSize(mappings));
    }

    @Test
    public void testAutoAndDefaultMatchersAreRegistered() {
        assertEquals(AutoMatchers.AutoGumtree.class,
                Matchers.getInstance().getMatcher("gumtree-auto").getClass());
        assertEquals(CompositeMatchers.StableGumtree.class, Matchers.getInstance().getMatcher().getClass());
    }
}
