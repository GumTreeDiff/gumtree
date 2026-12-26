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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import com.github.gumtreediff.actions.EditScript;
import com.github.gumtreediff.actions.model.Action;
import com.github.gumtreediff.actions.model.Delete;
import com.github.gumtreediff.actions.model.Insert;
import com.github.gumtreediff.actions.model.Move;
import com.github.gumtreediff.actions.model.TreeDelete;
import com.github.gumtreediff.actions.model.TreeInsert;
import com.github.gumtreediff.actions.model.Update;
import com.github.gumtreediff.tree.DefaultTree;
import com.github.gumtreediff.tree.FakeTree;
import com.github.gumtreediff.tree.Tree;

/**
 * Runs an edit script on a copy of a tree. The actions run in order, and a position refers to the
 * tree at that moment. A null parent is the fake node above the root.
 */
public final class ScriptReplay {
    private final Tree top = new FakeTree();

    /** From the nodes given by the actions, of the source or inserted, to those of the copy. */
    private final Map<Tree, Tree> copies = new HashMap<>();

    private ScriptReplay(Tree src) {
        copies.put(null, top);
        insert(src, src.deepCopy(), null, 0);
    }

    /** The tree obtained by the script. Fails if an action is not possible when its turn comes. */
    public static Tree run(Tree src, EditScript script) {
        ScriptReplay replay = new ScriptReplay(src);
        for (Action action : script)
            replay.run(action);
        assertEquals(1, replay.top.getChildren().size(), "The script does not leave a single root");
        return replay.top.getChild(0);
    }

    private void run(Action action) {
        Tree node = action.getNode();
        switch (action) {
            case Insert insert -> insert(node, new DefaultTree(node.getType(), node.getLabel()),
                    insert.getParent(), insert.getPosition());
            case TreeInsert insert -> insert(node, node.deepCopy(), insert.getParent(), insert.getPosition());
            case Update update -> copyOf(node).setLabel(update.getValue());
            case Move move -> {
                Tree copy = copyOf(node);
                detach(copy);
                copyOf(move.getParent()).insertChild(copy, move.getPosition());
            }
            case Delete _ -> {
                assertTrue(copyOf(node).isLeaf(), () -> "Deleted before its children: " + node);
                detach(copyOf(node));
            }
            case TreeDelete _ -> {
                assertTrue(copyOf(node).isIsomorphicTo(node), () -> "Deleted with other changes inside: " + node);
                detach(copyOf(node));
            }
            default -> throw new IllegalArgumentException("Unknown action " + action);
        }
    }

    private void insert(Tree node, Tree copy, Tree parent, int position) {
        copyOf(parent).insertChild(copy, position);
        register(node, copy);
    }

    private void register(Tree node, Tree copy) {
        copies.put(node, copy);
        for (int i = 0; i < copy.getChildren().size(); i++)
            register(node.getChild(i), copy.getChild(i));
    }

    private Tree copyOf(Tree node) {
        Tree copy = copies.get(node);
        assertNotNull(copy, () -> "Used before its insertion: " + node);
        return copy;
    }

    private static void detach(Tree copy) {
        copy.getParent().getChildren().remove(copy);
    }
}
