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
 * Copyright 2019 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.actions;

import com.github.gumtreediff.actions.model.*;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.Tree;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A script generator, based upon the Chawathe algorithm,
 * that makes use of deleted and inserted subtrees actions.
 *
 * @see ChawatheScriptGenerator
 */
public class SimplifiedChawatheScriptGenerator implements EditScriptGenerator {
    @Override
    public EditScript computeActions(MappingStore ms) {
        EditScript actions = new ChawatheScriptGenerator().computeActions(ms);
        return simplify(actions);
    }

    private static EditScript simplify(EditScript actions) {
        // Chawathe inserts the parents before their children, and deletes them after.
        Set<Tree> addedTrees = wholeSubtrees(actions.asList().reversed(), Insert.class);
        Set<Tree> deletedTrees = wholeSubtrees(actions.asList(), Delete.class);

        EditScript simplified = new EditScript();
        for (Action a : actions) {
            Tree t = a.getNode();
            if (a instanceof Insert insert && addedTrees.contains(t)) {
                if (!addedTrees.contains(t.getParent()))
                    simplified.add(t.isLeaf() ? a : new TreeInsert(t, insert.getParent(), insert.getPosition()));
            } else if (a instanceof Delete && deletedTrees.contains(t)) {
                if (!deletedTrees.contains(t.getParent()))
                    simplified.add(t.isLeaf() ? a : new TreeDelete(t));
            } else
                simplified.add(a);
        }
        return simplified;
    }

    /**
     * The nodes that have an action of the given type, as well as all their descendants.
     * The actions on the children of a node must come before the action on the node.
     */
    private static Set<Tree> wholeSubtrees(List<Action> actions, Class<? extends Action> type) {
        Set<Tree> trees = new HashSet<>();
        for (Action a : actions)
            if (type.isInstance(a) && trees.containsAll(a.getNode().getChildren()))
                trees.add(a.getNode());
        return trees;
    }
}
