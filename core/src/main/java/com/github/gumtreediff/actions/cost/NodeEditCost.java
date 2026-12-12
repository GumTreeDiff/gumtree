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


package com.github.gumtreediff.actions.cost;

import com.github.gumtreediff.actions.ChawatheScriptGenerator;
import com.github.gumtreediff.actions.model.Action;
import com.github.gumtreediff.actions.model.Delete;
import com.github.gumtreediff.actions.model.Insert;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.Tree;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * The number of inserted and deleted nodes, plus the number of nodes moved or updated, a node both
 * moved and updated counting once. A moved subtree counts for its root only, so that moves are
 * rewarded over deleting and inserting the subtree, while inserting or deleting a subtree is not
 * rewarded over a finer edit script, as it is when counting the actions of a simplified script.
 */
public final class NodeEditCost implements EditCost {
    @Override
    public double of(MappingStore mappings) {
        int cost = 0;
        Set<Tree> movedOrUpdated = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Action action : new ChawatheScriptGenerator().computeActions(mappings)) {
            if (action instanceof Insert || action instanceof Delete)
                cost++;
            else
                movedOrUpdated.add(action.getNode());
        }
        return cost + movedOrUpdated.size();
    }
}
