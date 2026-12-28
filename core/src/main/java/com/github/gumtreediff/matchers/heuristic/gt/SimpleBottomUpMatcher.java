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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.github.gumtreediff.matchers.*;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeUtils;
import com.github.gumtreediff.tree.Type;
import com.github.gumtreediff.utils.SequenceAlgorithms;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/**
 * The bottom-up phase of {@code gumtree-simple}. In post-order, each unmapped inner source node is
 * matched to its most similar destination candidate, and the children of matched nodes go through
 * a last chance matching. Subclasses can change how the destination of a node is chosen with
 * {@link #matchingDst(MappingStore, Tree)}.
 */
public class SimpleBottomUpMatcher implements Matcher {
    private static final double DEFAULT_SIM_THRESHOLD = Double.NaN;

    protected double simThreshold = DEFAULT_SIM_THRESHOLD;

    public SimpleBottomUpMatcher() {
    }

    @Override
    public void configure(GumtreeProperties properties) {
        simThreshold = properties.tryConfigure(ConfigurationOptions.bu_minsim, simThreshold);
    }

    @Override
    public Set<ConfigurationOptions> getApplicableOptions() {
        Set<ConfigurationOptions> options = new HashSet<>();
        options.add(ConfigurationOptions.bu_minsim);
        return options;
    }

    /** The minimum similarity of a match ({@code bu_minsim}), NaN for a threshold adapted to the sizes. */
    public double getSimThreshold() {
        return simThreshold;
    }

    @Override
    public MappingStore match(Tree src, Tree dst, MappingStore mappings) {
        Set<Tree> fullyMappedSrcs = new HashSet<>();
        Set<Tree> fullyMappedDsts = new HashSet<>();
        for (Tree t : src.postOrder()) {
            if (t.isRoot()) {
                // The roots may have different types, or be mapped to inner nodes by the subtree phase.
                if (mappings.isMappingAllowed(t, dst))
                    mappings.addMapping(t, dst);
                if (mappings.has(t, dst))
                    lastChanceMatch(mappings, t, dst);
                break;
            }
            else if (!(mappings.isSrcMapped(t) || t.isLeaf())) {
                Tree best = matchingDst(mappings, t);
                if (best != null) {
                    // First, as the last chance matching could map these nodes to others.
                    mappings.addMapping(t, best);
                    lastChanceMatch(mappings, t, best);
                }
            }
            else if (mappings.isSrcMapped(t)
                    && hasUnmappedDescendants(t, mappings::isSrcMapped, fullyMappedSrcs)
                    && hasUnmappedDescendants(mappings.getDstForSrc(t), mappings::isDstMapped, fullyMappedDsts))
                lastChanceMatch(mappings, t, mappings.getDstForSrc(t));
        }
        return mappings;
    }

    /**
     * The destination node to match an unmapped inner source node with, or null to leave it
     * unmapped: here, its best destination candidate.
     */
    protected Tree matchingDst(MappingStore mappings, Tree src) {
        return bestDstCandidate(mappings, src);
    }

    /** The destination candidate most similar to a source node, or null if none reaches the threshold. */
    protected Tree bestDstCandidate(MappingStore mappings, Tree src) {
        return bestCandidate(src, getDstCandidates(mappings, src),
            candidate -> SimilarityMetrics.chawatheSimilarity(src, candidate, mappings));
    }

    /**
     * The candidate of highest similarity with a node, at least the threshold, the first one on a
     * tie, or null if there is none.
     */
    protected Tree bestCandidate(Tree tree, List<Tree> candidates, ToDoubleFunction<Tree> similarity) {
        Tree best = null;
        var max = -1D;
        var treeSize = tree.getMetrics().size - 1;

        for (var candidate : candidates) {
            var candidateSize = candidate.getMetrics().size - 1;
            var threshold = Double.isNaN(simThreshold)
                    ? 1D / (1D + Math.log(candidateSize + treeSize))
                    : simThreshold;
            // The similarity is at most the ratio of the descendant counts: skip a candidate that cannot win.
            var bound = (double) Math.min(candidateSize, treeSize) / Math.max(candidateSize, treeSize);
            if (bound <= max || bound < threshold)
                continue;
            var sim = similarity.applyAsDouble(candidate);
            if (sim > max && sim >= threshold) {
                max = sim;
                best = candidate;
            }
        }

        return best;
    }

    protected List<Tree> getDstCandidates(MappingStore mappings, Tree src) {
        return candidates(src, mappings::getDstForSrc, mappings::isDstMapped);
    }

    /**
     * The candidates of a node in the other tree: the unmapped ancestors, of the node's type, of the
     * nodes its descendants are mapped to, except the root.
     *
     * @param tree the node
     * @param mapped the node of the other tree a node is mapped to, or null
     * @param isMappedInOtherTree tells whether a node of the other tree is mapped
     */
    protected static List<Tree> candidates(Tree tree, Function<Tree, Tree> mapped,
                                           Predicate<Tree> isMappedInOtherTree) {
        List<Tree> seeds = new ArrayList<>();
        for (Tree c : tree.preOrder()) {
            if (c == tree)
                continue;
            Tree m = mapped.apply(c);
            if (m != null)
                seeds.add(m);
        }
        List<Tree> candidates = new ArrayList<>();
        Set<Tree> visited = new HashSet<>();
        for (var seed : seeds) {
            while (seed.getParent() != null) {
                var parent = seed.getParent();
                if (visited.contains(parent))
                    break;
                visited.add(parent);
                if (parent.getType() == tree.getType() && !isMappedInOtherTree.test(parent) && !parent.isRoot())
                    candidates.add(parent);
                seed = parent;
            }
        }

        return candidates;
    }

    protected void lastChanceMatch(MappingStore mappings, Tree src, Tree dst) {
        lcsEqualMatching(mappings, src, dst);
        lcsStructureMatching(mappings, src, dst);
        histogramMatching(mappings, src, dst);
    }

    protected void lcsEqualMatching(MappingStore mappings, Tree src, Tree dst) {
        List<Tree> unmappedSrcChildren = new ArrayList<>();
        for (Tree c : src.getChildren())
            if (!mappings.isSrcMapped(c))
                unmappedSrcChildren.add(c);

        List<Tree> unmappedDstChildren = new ArrayList<>();
        for (Tree c : dst.getChildren())
            if (!mappings.isDstMapped(c))
                unmappedDstChildren.add(c);

        List<int[]> lcs = SequenceAlgorithms.longestCommonSubsequenceWithIsomorphism(
                unmappedSrcChildren, unmappedDstChildren);
        for (int[] x : lcs) {
            var t1 = unmappedSrcChildren.get(x[0]);
            var t2 = unmappedDstChildren.get(x[1]);
            if (mappings.areSrcsUnmapped(TreeUtils.preOrder(t1)) && mappings.areDstsUnmapped(
                    TreeUtils.preOrder(t2)))
                mappings.addMappingRecursively(t1, t2);
        }
    }

    protected void lcsStructureMatching(MappingStore mappings, Tree src, Tree dst) {
        List<Tree> unmappedSrcChildren = new ArrayList<>();
        for (Tree c : src.getChildren())
            if (!mappings.isSrcMapped(c))
                unmappedSrcChildren.add(c);

        List<Tree> unmappedDstChildren = new ArrayList<>();
        for (Tree c : dst.getChildren())
            if (!mappings.isDstMapped(c))
                unmappedDstChildren.add(c);

        List<int[]> lcs = commonStructures(unmappedSrcChildren, unmappedDstChildren);
        for (int[] x : lcs) {
            var t1 = unmappedSrcChildren.get(x[0]);
            var t2 = unmappedDstChildren.get(x[1]);
            if (mappings.areSrcsUnmapped(
                    TreeUtils.preOrder(t1)) && mappings.areDstsUnmapped(TreeUtils.preOrder(t2)))
                mappings.addMappingRecursively(t1, t2);
        }
    }

    /** The pairs of indexes of the nodes of same structure to match, in the order of both lists. */
    protected List<int[]> commonStructures(List<Tree> srcs, List<Tree> dsts) {
        return SequenceAlgorithms.longestCommonSubsequenceWithIsostructure(srcs, dsts);
    }

    protected void histogramMatching(MappingStore mappings, Tree src, Tree dst) {
        Map<Type, List<Tree>> srcHistogram = new HashMap<>();
        for (var c :  src.getChildren()) {
            if (mappings.isSrcMapped(c))
                continue;
            srcHistogram.putIfAbsent(c.getType(), new ArrayList<>());
            srcHistogram.get(c.getType()).add(c);
        }

        Map<Type, List<Tree>> dstHistogram = new HashMap<>();
        for (var c : dst.getChildren()) {
            if (mappings.isDstMapped(c))
                continue;
            dstHistogram.putIfAbsent(c.getType(), new ArrayList<>());
            dstHistogram.get(c.getType()).add(c);
        }

        for (Type t : srcHistogram.keySet()) {
            if (dstHistogram.containsKey(t) && srcHistogram.get(t).size() == 1 && dstHistogram.get(t).size() == 1) {
                var srcChild = srcHistogram.get(t).get(0);
                var dstChild = dstHistogram.get(t).get(0);
                mappings.addMapping(srcChild, dstChild);
                lastChanceMatch(mappings, srcChild, dstChild);
            }
        }
    }

    /**
     * Tells whether a descendant of a tree is unmapped. Mappings are only added, so a subtree whose
     * descendants are all mapped stays so: it is remembered, and not visited again.
     */
    protected static boolean hasUnmappedDescendants(Tree tree, Predicate<Tree> isMapped, Set<Tree> fullyMapped) {
        for (Tree child : tree.getChildren()) {
            if (!isMapped.test(child))
                return true;
            if (!fullyMapped.contains(child) && hasUnmappedDescendants(child, isMapped, fullyMapped))
                return true;
        }
        fullyMapped.add(tree);
        return false;
    }
}
