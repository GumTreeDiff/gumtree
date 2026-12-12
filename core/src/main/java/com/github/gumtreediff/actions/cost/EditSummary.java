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
import com.github.gumtreediff.actions.model.Move;
import com.github.gumtreediff.actions.model.Update;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.Tree;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The changes that mappings describe, grouped the way a reader sees them, for cost functions to
 * weigh: blocks of deleted and inserted nodes, blocks of moved subtrees with their context, and
 * updated nodes with what makes them plausible.
 *
 * <p>A block of deleted (inserted) nodes is a run of consecutive siblings that are the roots of
 * deleted (inserted) regions, with the unmapped nodes under them: a region stops at mapped nodes,
 * which are moved elsewhere. A block of moves is a run of consecutive sibling subtrees moved
 * together to consecutive positions under the same parent.
 */
public final class EditSummary {
    /**
     * A block of deleted or inserted nodes.
     *
     * @param roots the roots of the regions, consecutive siblings
     * @param size the number of deleted or inserted nodes in the block
     */
    public record Block(List<Tree> roots, int size) {}

    /**
     * A block of moved subtrees.
     *
     * @param roots the source roots of the moved subtrees, consecutive siblings
     * @param size the number of nodes moved
     * @param outOfDeletion whether the subtrees leave a deleted node (their source parent is deleted)
     * @param intoInsertion whether the subtrees land in an inserted node (their destination parent is
     *     inserted)
     * @param reorder whether the subtrees stay under the same parent, only changing their order
     */
    public record MoveBlock(List<Tree> roots, int size, boolean outOfDeletion, boolean intoInsertion,
                            boolean reorder) {}

    /**
     * An updated node.
     *
     * @param src the source node
     * @param dst the destination node
     * @param anchored whether the node stays in place: its parent is mapped to the destination's
     *     parent, and a neighbor sibling is mapped to the corresponding neighbor, or both are only
     *     children
     * @param labelSimilarity the {@link LabelSimilarity similarity} of the two labels
     */
    public record UpdatedNode(Tree src, Tree dst, boolean anchored, double labelSimilarity) {}

    private final List<Block> deletions;
    private final List<Block> insertions;
    private final List<MoveBlock> moves;
    private final List<UpdatedNode> updates;

    private EditSummary(List<Block> deletions, List<Block> insertions, List<MoveBlock> moves,
                        List<UpdatedNode> updates) {
        this.deletions = deletions;
        this.insertions = insertions;
        this.moves = moves;
        this.updates = updates;
    }

    public List<Block> deletions() {
        return deletions;
    }

    public List<Block> insertions() {
        return insertions;
    }

    public List<MoveBlock> moves() {
        return moves;
    }

    public List<UpdatedNode> updates() {
        return updates;
    }

    /**
     * Summarizes the changes described by the given mappings.
     *
     * @param mappings the mappings between two trees
     * @return the summary
     */
    public static EditSummary of(MappingStore mappings) {
        List<Tree> moved = new ArrayList<>();
        List<UpdatedNode> updates = new ArrayList<>();
        for (Action action : new ChawatheScriptGenerator().computeActions(mappings)) {
            if (action instanceof Move)
                moved.add(action.getNode());
            else if (action instanceof Update) {
                Tree src = action.getNode();
                Tree dst = mappings.getDstForSrc(src);
                updates.add(new UpdatedNode(src, dst, anchored(src, dst, mappings),
                        LabelSimilarity.of(src.getLabel(), dst.getLabel())));
            }
        }
        return new EditSummary(blocks(mappings.src, mappings::isSrcMapped),
                blocks(mappings.dst, mappings::isDstMapped), moveBlocks(moved, mappings), updates);
    }

    private static List<Block> blocks(Tree root, Predicate<Tree> isMapped) {
        // The roots of the unmapped regions, by parent.
        Map<Tree, List<Tree>> rootsByParent = new IdentityHashMap<>();
        List<Tree> parents = new ArrayList<>();
        for (Tree t : root.preOrder()) {
            if (isMapped.test(t) || !(t.isRoot() || isMapped.test(t.getParent())))
                continue;
            Tree parent = t.getParent();
            if (!rootsByParent.containsKey(parent))
                parents.add(parent);
            rootsByParent.computeIfAbsent(parent, k -> new ArrayList<>()).add(t);
        }
        List<Block> blocks = new ArrayList<>();
        for (Tree parent : parents) {
            List<Tree> roots = rootsByParent.get(parent);
            List<Tree> run = new ArrayList<>();
            for (Tree t : roots) {
                if (!run.isEmpty() && position(t) != position(run.get(run.size() - 1)) + 1) {
                    blocks.add(block(run, isMapped));
                    run = new ArrayList<>();
                }
                run.add(t);
            }
            blocks.add(block(run, isMapped));
        }
        return blocks;
    }

    private static Block block(List<Tree> roots, Predicate<Tree> isMapped) {
        int size = 0;
        for (Tree r : roots)
            size += unmappedRegionSize(r, isMapped);
        return new Block(List.copyOf(roots), size);
    }

    private static int unmappedRegionSize(Tree t, Predicate<Tree> isMapped) {
        int size = 1;
        for (Tree c : t.getChildren())
            if (!isMapped.test(c))
                size += unmappedRegionSize(c, isMapped);
        return size;
    }

    private static List<MoveBlock> moveBlocks(List<Tree> moved, MappingStore mappings) {
        // Group the moved subtrees by source and destination parents, in source order.
        moved.sort(Comparator.comparingInt((Tree t) -> t.getMetrics().position));
        Map<Tree, Map<Tree, List<Tree>>> groups = new IdentityHashMap<>();
        List<List<Tree>> ordered = new ArrayList<>();
        for (Tree src : moved) {
            Tree dst = mappings.getDstForSrc(src);
            List<Tree> group = groups.computeIfAbsent(src.getParent(), k -> new IdentityHashMap<>())
                    .computeIfAbsent(dst.getParent(), k -> new ArrayList<>());
            if (group.isEmpty())
                ordered.add(group);
            group.add(src);
        }
        List<MoveBlock> blocks = new ArrayList<>();
        for (List<Tree> group : ordered) {
            group.sort(Comparator.comparingInt(EditSummary::position));
            List<Tree> run = new ArrayList<>();
            for (Tree src : group) {
                if (!run.isEmpty()) {
                    Tree last = run.get(run.size() - 1);
                    boolean consecutive = position(src) == position(last) + 1
                            && position(mappings.getDstForSrc(src)) == position(mappings.getDstForSrc(last)) + 1;
                    if (!consecutive) {
                        blocks.add(moveBlock(run, mappings));
                        run = new ArrayList<>();
                    }
                }
                run.add(src);
            }
            blocks.add(moveBlock(run, mappings));
        }
        return blocks;
    }

    private static MoveBlock moveBlock(List<Tree> roots, MappingStore mappings) {
        Tree src = roots.get(0);
        Tree dst = mappings.getDstForSrc(src);
        int size = 0;
        for (Tree r : roots)
            size += r.getMetrics().size;
        boolean outOfDeletion = src.getParent() != null && !mappings.isSrcMapped(src.getParent());
        boolean intoInsertion = dst.getParent() != null && !mappings.isDstMapped(dst.getParent());
        boolean reorder = src.getParent() != null && dst.getParent() != null
                && mappings.getDstForSrc(src.getParent()) == dst.getParent();
        return new MoveBlock(List.copyOf(roots), size, outOfDeletion, intoInsertion, reorder);
    }

    private static boolean anchored(Tree src, Tree dst, MappingStore mappings) {
        if (src.getParent() == null || dst.getParent() == null)
            return src.getParent() == null && dst.getParent() == null;
        if (mappings.getDstForSrc(src.getParent()) != dst.getParent())
            return false;
        List<Tree> srcSiblings = src.getParent().getChildren();
        List<Tree> dstSiblings = dst.getParent().getChildren();
        if (srcSiblings.size() == 1 && dstSiblings.size() == 1)
            return true;
        int i = position(src);
        int j = position(dst);
        boolean left = i > 0 && j > 0 && mappings.getDstForSrc(srcSiblings.get(i - 1)) == dstSiblings.get(j - 1);
        boolean right = i + 1 < srcSiblings.size() && j + 1 < dstSiblings.size()
                && mappings.getDstForSrc(srcSiblings.get(i + 1)) == dstSiblings.get(j + 1);
        return left || right;
    }

    private static int position(Tree t) {
        return t.getParent() == null ? 0 : t.getParent().getChildPosition(t);
    }
}
