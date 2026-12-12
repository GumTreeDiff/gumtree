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
 * Copyright 2011-2016 Jean-Rémy Falleri <jr.falleri@gmail.com>
 * Copyright 2011-2016 Floréal Morandat <florealm@gmail.com>
 */


package com.github.gumtreediff.matchers.heuristic.gt;

import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.matchers.SimilarityMetrics;
import com.github.gumtreediff.tree.Tree;

import java.util.List;

/**
 * The bottom-up phase of {@code gumtree-simple-stable}: like {@link SimpleBottomUpMatcher}, except
 * that a source node is only matched to its best destination candidate when it is, in turn, the
 * best source candidate of that destination node (a stable marriage).
 */
public class SimpleMarriageBottomUpMatcher extends SimpleBottomUpMatcher {
    public SimpleMarriageBottomUpMatcher() {
    }

    @Override
    protected Tree matchingDst(MappingStore mappings, Tree src) {
        Tree bestDst = bestDstCandidate(mappings, src);
        return bestDst != null && bestSrcCandidate(mappings, bestDst) == src ? bestDst : null;
    }

    /** The source candidate most similar to a destination node, or null if none reaches the threshold. */
    protected Tree bestSrcCandidate(MappingStore mappings, Tree dst) {
        // The similarity is not symmetric: the source node comes first.
        return bestCandidate(dst, getSrcCandidates(mappings, dst),
            candidate -> SimilarityMetrics.chawatheSimilarity(candidate, dst, mappings));
    }

    protected List<Tree> getSrcCandidates(MappingStore mappings, Tree dst) {
        return candidates(dst, mappings::getSrcForDst, mappings::isSrcMapped);
    }
}
