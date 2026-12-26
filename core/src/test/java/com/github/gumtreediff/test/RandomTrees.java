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
 * Copyright 2026 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.test;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Pair;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static com.github.gumtreediff.test.Trees.node;

/**
 * Builds a random tree and an edited version of it. There are few types and labels, so that
 * many nodes look alike and the matchers have to choose between them.
 */
public final class RandomTrees {
    private static final int MAX_DEPTH = 5;

    private final Random random;

    private List<Tree> srcNodes;

    private RandomTrees(long seed) {
        random = new Random(seed);
    }

    /** The same seed always gives the same trees, built again on each call. */
    public static Pair<Tree, Tree> pair(long seed) {
        return new RandomTrees(seed).pair();
    }

    private Pair<Tree, Tree> pair() {
        Tree src = tree(0);
        srcNodes = new ArrayList<>();
        src.preOrder().forEach(srcNodes::add);
        return new Pair<>(src, edit(src));
    }

    private Tree tree(int depth) {
        Tree tree = node(type(), label());
        int children = depth == MAX_DEPTH ? 0 : random.nextInt(depth == 0 ? 2 : 0, 5);
        for (int i = 0; i < children; i++)
            tree.addChild(tree(depth + 1));
        return tree;
    }

    /** Copies a tree with random updates, deletions, insertions, copies and reorderings. */
    private Tree edit(Tree tree) {
        List<Tree> children = new ArrayList<>();
        for (Tree child : tree.getChildren()) {
            Tree edited = edit(child);
            if (chance(5)) // Delete the node, but keep its children.
                children.addAll(edited.getChildren());
            else if (chance(5)) // Insert a parent.
                children.add(node(type(), label(), edited));
            else
                children.add(edited);
        }
        if (chance(5)) // Insert a copy of a part of the source.
            children.add(srcNodes.get(random.nextInt(srcNodes.size())).deepCopy());
        if (chance(5))
            Collections.shuffle(children, random);
        return node(chance(3) ? type() : tree.getType().name, chance(10) ? label() : tree.getLabel(),
                children.toArray(new Tree[0]));
    }

    private boolean chance(int percent) {
        return random.nextInt(100) < percent;
    }

    private String type() {
        return "t" + random.nextInt(4);
    }

    private String label() {
        return random.nextBoolean() ? Tree.NO_LABEL : "l" + random.nextInt(4);
    }
}
