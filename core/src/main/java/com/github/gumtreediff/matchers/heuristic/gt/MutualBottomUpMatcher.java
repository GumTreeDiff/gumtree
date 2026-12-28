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
import com.github.gumtreediff.utils.SequenceAlgorithms;

import java.util.List;

/**
 * The bottom-up phase of {@code gumtree-mutual}: like {@link SimpleBottomUpMatcher}, except
 * that a source node is only matched to its best destination candidate when it is, in turn, the
 * best source candidate of that destination node: they are mutual best candidates.
 *
 * <p>This is not a stable marriage: each source node is tried once, in post-order, and one that is
 * rejected is neither matched to its next best candidate nor tried again later. This is deliberate.
 * On Java and Python files, trying the rejected nodes again changed few diffs, and often matched
 * unrelated nodes, such as two methods with nothing in common.
 *
 * <p>Its {@code bu_minsim} is 0 by default: a node is matched to its best candidate whatever their
 * similarity, the mutual choice being what keeps out the poor matches. A candidate always shares
 * a mapped descendant with the node, so a higher threshold only rejects the small nodes whose
 * children changed, and with them their ancestors. On Java and Python files, it gave diffs changing
 * 3% fewer nodes than the adaptive threshold of {@link SimpleBottomUpMatcher}, which can still be
 * chosen with a {@code bu_minsim} of NaN.
 *
 * <p>When the last chance matching can match the children of same structure in several ways, it takes the one that
 * keeps the most labels, instead of the one closest to the start.
 */
public class MutualBottomUpMatcher extends SimpleBottomUpMatcher {
    private static final double DEFAULT_SIM_THRESHOLD = 0;

    public MutualBottomUpMatcher() {
        simThreshold = DEFAULT_SIM_THRESHOLD;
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

    @Override
    protected List<int[]> commonStructures(List<Tree> srcs, List<Tree> dsts) {
        return SequenceAlgorithms.longestCommonSubsequenceWithIsostructureAndLabels(srcs, dsts);
    }

    protected List<Tree> getSrcCandidates(MappingStore mappings, Tree dst) {
        return candidates(dst, mappings::getSrcForDst, mappings::isSrcMapped);
    }
}
