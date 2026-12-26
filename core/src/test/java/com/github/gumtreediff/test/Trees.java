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

import com.github.gumtreediff.tree.DefaultTree;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TypeSet;

/** Builds trees inline, so that a test shows its input: {@code node("r", node("a"), node("b", "foo"))}. */
public final class Trees {
    private Trees() {}

    public static Tree node(String type, String label, Tree... children) {
        Tree tree = new DefaultTree(TypeSet.type(type), label);
        for (Tree child : children)
            tree.addChild(child);
        return tree;
    }

    public static Tree node(String type, Tree... children) {
        return node(type, Tree.NO_LABEL, children);
    }

    /** Sets the position of the root of a tree, and returns the tree. */
    public static Tree at(int pos, int length, Tree tree) {
        tree.setPos(pos);
        tree.setLength(length);
        return tree;
    }
}
