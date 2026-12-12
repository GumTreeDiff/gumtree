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

package com.github.gumtreediff.matchers;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeMetrics;
import com.github.gumtreediff.tree.TreeUtils;

import java.util.Iterator;

public class SimilarityMetrics {
    private SimilarityMetrics() {}

    public static double chawatheSimilarity(Tree src, Tree dst, MappingStore mappings) {
        int max = Math.max(descendantCount(src), descendantCount(dst));
        return (double) numberOfMappedDescendants(src, dst, mappings) / (double) max;
    }

    public static double overlapSimilarity(Tree src, Tree dst, MappingStore mappings) {
        int min = Math.min(descendantCount(src), descendantCount(dst));
        return (double) numberOfMappedDescendants(src, dst, mappings) / (double) min;
    }

    public static double diceSimilarity(Tree src, Tree dst, MappingStore mappings) {
        return diceCoefficient(numberOfMappedDescendants(src, dst, mappings),
                descendantCount(src), descendantCount(dst));
    }

    public static double jaccardSimilarity(Tree src, Tree dst, MappingStore mappings) {
        return jaccardIndex(numberOfMappedDescendants(src, dst, mappings),
                descendantCount(src), descendantCount(dst));
    }

    public static double diceCoefficient(int commonElementsNb, int leftElementsNb, int rightElementsNb) {
        return 2D * commonElementsNb / (leftElementsNb + rightElementsNb);
    }

    public static double jaccardIndex(int commonElementsNb, int leftElementsNb, int rightElementsNb) {
        double denominator = (leftElementsNb + rightElementsNb - commonElementsNb);
        double res = commonElementsNb / denominator;
        return res;
    }

    /** The number of descendants of the given tree, from its metrics. */
    private static int descendantCount(Tree tree) {
        return tree.getMetrics().size - 1;
    }

    /**
     * Tells whether a tree is a descendant of another one of the same tree. A subtree takes the
     * positions just before its root's in the post-order of the metrics.
     */
    private static boolean isDescendant(Tree tree, Tree ancestor) {
        TreeMetrics ancestorMetrics = ancestor.getMetrics();
        int position = tree.getMetrics().position;
        return position < ancestorMetrics.position && position > ancestorMetrics.position - ancestorMetrics.size;
    }

    private static int numberOfMappedDescendants(Tree src, Tree dst, MappingStore mappings) {
        int mappedDescendants = 0;
        Iterator<Tree> srcDescendants = TreeUtils.preOrderIterator(src);
        srcDescendants.next();
        while (srcDescendants.hasNext()) {
            Tree dstForSrcDescendant = mappings.getDstForSrc(srcDescendants.next());
            if (dstForSrcDescendant != null && isDescendant(dstForSrcDescendant, dst))
                mappedDescendants++;
        }

        return mappedDescendants;
    }
}
