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


package com.github.gumtreediff.actions.model;

import static com.github.gumtreediff.test.Trees.node;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.github.gumtreediff.tree.Tree;

public class TestAction {
    private final Tree parent = node("t");
    private final Tree node = node("a");

    @Test
    void equalActionsAreFoundInAHashSet() {
        assertEquals(actions(), actions());
        for (int i = 0; i < actions().size(); i++)
            assertEquals(actions().get(i).hashCode(), actions().get(i).hashCode());

        Set<Action> set = new HashSet<>(actions());
        set.addAll(actions());
        assertEquals(new HashSet<>(actions()), set);
        assertEquals(actions().size(), set.size());
    }

    @Test
    void actionsDifferByTypeNodeAndDetails() {
        assertNotEquals(new Delete(node), new TreeDelete(node));
        assertNotEquals(new Delete(node), new Delete(node("a")));
        assertNotEquals(new Insert(node, parent, 0), new Insert(node, parent, 1));
        assertNotEquals(new Insert(node, parent, 0), new Insert(node, node("t"), 0));
        assertNotEquals(new Update(node, "x"), new Update(node, "y"));
    }

    /** One action of each type, created anew at each call. */
    private List<Action> actions() {
        return List.of(new Insert(node, parent, 0), new TreeInsert(node, parent, 0), new Move(node, parent, 0),
                new Delete(node), new TreeDelete(node), new Update(node, "x"));
    }
}
