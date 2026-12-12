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

import com.github.gumtreediff.matchers.MappingStore;

/**
 * A cost of the changes as a reader perceives them, computed on their {@link EditSummary}. It favors
 * few, large, coherent changes, while not letting one deletion and one insertion of everything pass
 * for a good diff:
 *
 * <ul>
 *   <li>a block of deleted or inserted nodes costs {@code block + node * size};</li>
 *   <li>a block of moves costs {@code move} ({@code reorder} if the subtrees only change their order
 *   under the same parent), plus {@code outOfDeletion} if it leaves a deleted node and
 *   {@code intoInsertion} if it lands in an inserted one. As moving saves deleting and inserting the
 *   moved nodes, a move only pays when it is large enough, the more so when it salvages a fragment
 *   from a deletion into an insertion;</li>
 *   <li>an update costs {@code update} plus, the less plausible it is, up to the cost of deleting and
 *   inserting the node. Its plausibility is half for being anchored in place, half for the
 *   similarity of the labels.</li>
 * </ul>
 */
public final class PerceivedEditCost implements EditCost {
    /**
     * The weights of the cost.
     *
     * @param block the cost of a block of deleted or inserted nodes
     * @param node the cost of each deleted or inserted node
     * @param move the cost of a block of moves to another parent
     * @param reorder the cost of a block of moves that only reorders subtrees under the same parent
     * @param outOfDeletion the additional cost of moves out of a deleted node
     * @param intoInsertion the additional cost of moves into an inserted node
     * @param update the cost of the most plausible update
     */
    public record Weights(double block, double node, double move, double reorder, double outOfDeletion,
                          double intoInsertion, double update) {
        /**
         * The default weights. The node weight balances the two: lower, the cost rewards replacing
         * large parts of the trees (around 0.3 and below, a search minimizing it makes coarser diffs
         * than gumtree-stable alone); higher, it comes down to counting the changed nodes. In a blind
         * comparison of diffs chosen with 0.5 and 1, 0.5 was preferred on 7 of 8 files.
         */
        public static final Weights DEFAULT = new Weights(1, 0.5, 1, 0.5, 1, 1, 0.25);
    }

    private final Weights weights;

    public PerceivedEditCost() {
        this(Weights.DEFAULT);
    }

    public PerceivedEditCost(Weights weights) {
        this.weights = weights;
    }

    @Override
    public double of(MappingStore mappings) {
        return of(EditSummary.of(mappings));
    }

    /**
     * Computes the cost of summarized changes.
     *
     * @param summary the changes
     * @return the cost, lower is better
     */
    public double of(EditSummary summary) {
        double cost = 0;
        for (EditSummary.Block b : summary.deletions())
            cost += weights.block() + weights.node() * b.size();
        for (EditSummary.Block b : summary.insertions())
            cost += weights.block() + weights.node() * b.size();
        for (EditSummary.MoveBlock m : summary.moves()) {
            cost += m.reorder() ? weights.reorder() : weights.move();
            if (m.outOfDeletion())
                cost += weights.outOfDeletion();
            if (m.intoInsertion())
                cost += weights.intoInsertion();
        }
        double replacement = 2 * (weights.block() + weights.node());
        for (EditSummary.UpdatedNode u : summary.updates()) {
            double plausibility = (u.anchored() ? 0.5 : 0) + 0.5 * u.labelSimilarity();
            cost += weights.update() + (1 - plausibility) * replacement;
        }
        return cost;
    }
}
