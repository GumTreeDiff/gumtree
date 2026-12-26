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

import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.SequenceAlgorithms;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * A script generator, based upon the simplified Chawathe script generator,
 * that only uses insertions and deletions. A node that would be moved or updated
 * is deleted and inserted instead, along with its whole subtree.
 *
 * @see SimplifiedChawatheScriptGenerator
 */
public class InsertDeleteChawatheScriptGenerator implements EditScriptGenerator {
    @Override
    public EditScript computeActions(MappingStore ms) {
        return new SimplifiedChawatheScriptGenerator().computeActions(keepUnchangedNodes(ms));
    }

    /**
     * The mappings that need neither a move nor an update: the nodes are the same, their parents
     * are kept too, and they are in the same order as their kept siblings.
     */
    private static MappingStore keepUnchangedNodes(MappingStore ms) {
        MappingStore kept = new MappingStore(ms.src, ms.dst);
        if (!isUnchanged(ms, ms.src, ms.dst))
            return kept;

        kept.addMapping(ms.src, ms.dst);
        Deque<Tree> parents = new ArrayDeque<>();
        parents.add(ms.src);
        while (!parents.isEmpty()) {
            Tree parent = parents.remove();
            List<Tree> srcs = parent.getChildren();
            List<Tree> dsts = kept.getDstForSrc(parent).getChildren();
            for (int[] match : SequenceAlgorithms.longestCommonSubsequence(srcs, dsts,
                    (src, dst) -> isUnchanged(ms, src, dst))) {
                Tree src = srcs.get(match[0]);
                kept.addMapping(src, dsts.get(match[1]));
                parents.add(src);
            }
        }
        return kept;
    }

    private static boolean isUnchanged(MappingStore ms, Tree src, Tree dst) {
        return ms.getDstForSrc(src) == dst && src.hasSameTypeAndLabel(dst);
    }
}
