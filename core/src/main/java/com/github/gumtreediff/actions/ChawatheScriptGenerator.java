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
import com.github.gumtreediff.matchers.Mapping;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.FakeTree;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeUtils;
import com.github.gumtreediff.utils.SequenceAlgorithms;

import java.util.*;

/**
 * An edit script generator based upon Chawathe algorithm.
 */
public class ChawatheScriptGenerator implements EditScriptGenerator {
    private Tree cpySrc;

    private Tree origDst;

    /**
     * The parent of the destination root during the generation. Unlike the source, which is
     * copied, the destination is not attached to it: it may be shared with other threads.
     */
    private Tree dstFakeRoot;

    private MappingStore cpyMappings;

    /** The destination nodes whose source counterpart is at its final position. */
    private Set<Tree> dstInOrder;

    private EditScript actions;

    private Map<Tree, Tree> origToCopy;

    private Map<Tree, Tree> copyToOrig;

    @Override
    public EditScript computeActions(MappingStore ms) {
        initWith(ms);
        generate();
        return actions;
    }

    private void initWith(MappingStore ms) {
        this.cpySrc = ms.src.deepCopy();
        this.origDst = ms.dst;

        origToCopy = new HashMap<>();
        copyToOrig = new HashMap<>();
        Iterator<Tree> cpyTreeIterator = TreeUtils.preOrderIterator(cpySrc);
        for (Tree origTree: TreeUtils.preOrder(ms.src)) {
            Tree cpyTree = cpyTreeIterator.next();
            origToCopy.put(origTree, cpyTree);
            copyToOrig.put(cpyTree, origTree);
        }

        cpyMappings = new MappingStore(ms.src, ms.dst);
        for (Mapping m: ms)
            cpyMappings.addMapping(origToCopy.get(m.first), m.second);
    }

    private void generate() {
        Tree srcFakeRoot = new FakeTree(cpySrc);
        dstFakeRoot = new FakeTree(origDst);
        cpySrc.setParent(srcFakeRoot);

        actions = new EditScript();
        dstInOrder = new HashSet<>();

        cpyMappings.addMapping(srcFakeRoot, dstFakeRoot);

        List<Tree> bfsDst = TreeUtils.breadthFirst(origDst);
        for (Tree x: bfsDst) {
            Tree w;
            Tree y = dstParent(x);
            Tree z = cpyMappings.getSrcForDst(y);

            if (!cpyMappings.isDstMapped(x)) {
                int k = findPos(x);
                // Insertion case : insert new node.
                w = new FakeTree();
                // In order to use the real nodes from the second tree, we
                // furnish x instead of w
                Action ins = new Insert(x, copyToOrig.get(z), k);
                actions.add(ins);
                copyToOrig.put(w, x);
                cpyMappings.addMapping(w, x);
                z.insertChild(w, k);
            } else {
                w = cpyMappings.getSrcForDst(x);
                Tree v = w.getParent();
                if (!w.getLabel().equals(x.getLabel())) {
                    actions.add(new Update(copyToOrig.get(w), x.getLabel()));
                    w.setLabel(x.getLabel());
                }
                if (!z.equals(v)) {
                    int k = findPos(x);
                    Action mv = new Move(copyToOrig.get(w), copyToOrig.get(z), k);
                    actions.add(mv);
                    int oldk = w.positionInParent();
                    w.getParent().getChildren().remove(oldk);
                    z.insertChild(w, k);
                }
            }

            dstInOrder.add(x);
            alignChildren(w, x);
        }

        // From the fake root: subtrees may have moved out of the source root.
        for (Tree w : srcFakeRoot.postOrder())
            if (!cpyMappings.isSrcMapped(w))
                actions.add(new Delete(copyToOrig.get(w)));
    }

    /** Reorders the children of w that are mapped to children of x, moving as few of them as possible. */
    private void alignChildren(Tree w, Tree x) {
        for (Tree c : x.getChildren())
            dstInOrder.remove(c);

        List<Tree> s1 = new ArrayList<>();
        for (Tree c: w.getChildren())
            if (cpyMappings.isSrcMapped(c) && dstParent(cpyMappings.getDstForSrc(c)) == x)
                s1.add(c);

        List<Tree> s2 = new ArrayList<>();
        for (Tree c: x.getChildren())
            if (cpyMappings.isDstMapped(c) && cpyMappings.getSrcForDst(c).getParent() == w)
                s2.add(c);

        for (int[] match : SequenceAlgorithms.longestCommonSubsequence(s1, s2,
                (a, b) -> cpyMappings.getSrcForDst(b) == a))
            dstInOrder.add(s2.get(match[1]));

        for (Tree b : s2) { // from left to right, as findPos relies on the siblings already in order
            if (dstInOrder.contains(b))
                continue;
            Tree a = cpyMappings.getSrcForDst(b);
            w.getChildren().remove(a); // before findPos, as it shifts the positions of its siblings
            int k = findPos(b);
            actions.add(new Move(copyToOrig.get(a), copyToOrig.get(w), k));
            w.insertChild(a, k);
            dstInOrder.add(b);
        }
    }

    /** The parent of a destination node, the fake root for the destination root. */
    private Tree dstParent(Tree x) {
        return x == origDst ? dstFakeRoot : x.getParent();
    }

    /** The position to give to the counterpart of x: just after the one of its closest left sibling in order. */
    private int findPos(Tree x) {
        List<Tree> siblings = dstParent(x).getChildren();
        for (int i = siblings.indexOf(x) - 1; i >= 0; i--)
            if (dstInOrder.contains(siblings.get(i)))
                return cpyMappings.getSrcForDst(siblings.get(i)).positionInParent() + 1;

        return 0;
    }
}
