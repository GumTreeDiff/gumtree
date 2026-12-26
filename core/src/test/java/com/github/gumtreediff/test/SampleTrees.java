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
 * Copyright 2011-2015 Jean-Rémy Falleri <jr.falleri@gmail.com>
 * Copyright 2011-2015 Floréal Morandat <florealm@gmail.com>
 */

package com.github.gumtreediff.test;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Pair;

import static com.github.gumtreediff.test.Trees.at;
import static com.github.gumtreediff.test.Trees.node;

/** The trees shared by several test classes. Each call builds new ones. */
public class SampleTrees {
    private SampleTrees() {}

    public static Pair<Tree, Tree> getActionPair() {
        Tree src = node("0", "a",
                node("0", "e", node("0", "f")),
                node("0", "b", node("0", "c"), node("0", "d")),
                node("0", "g", node("0", "h")),
                node("0", "i"),
                node("0", "j", node("0", "k")));
        Tree dst = node("0", "z",
                node("0", "b", node("0", "c"), node("0", "d")),
                node("0", "h", node("0", "e", node("0", "y"))),
                node("0", "x", node("0", "w")),
                node("0", "j", node("0", "u", node("0", "v", node("0", "k")))));
        return new Pair<>(src, dst);
    }

    public static Pair<Tree, Tree> getGumtreePair() {
        Tree src = node("0", "a",
                node("0", "e", node("0", "f")),
                node("0", "b", node("0", "c"), node("0", "d")),
                node("0", "g"));
        Tree dst = node("0", "z",
                node("0", "b", node("0", "c"), node("0", "d")),
                node("1", "h", node("0", "e", node("0", "y"))),
                node("0", "g"));
        return new Pair<>(src, dst);
    }

    public static Pair<Tree, Tree> getZsCustomPair() {
        Tree src = node("0", "a",
                node("0", "b"),
                node("0", "c",
                        node("0", "d"),
                        node("0", "e"),
                        node("0", "f"),
                        node("0", "r1")));
        Tree dst = node("0", "z",
                node("0", "a",
                        node("0", "b"),
                        node("0", "c",
                                node("0", "d"),
                                node("1", "y"),
                                node("0", "f"),
                                node("0", "r2"))));
        return new Pair<>(src, dst);
    }

    public static Pair<Tree, Tree> getZsSlidePair() {
        Tree src = node("0", "6",
                node("0", "5",
                        node("0", "2", node("0", "1")),
                        node("0", "3"),
                        node("0", "4")));
        Tree dst = node("0", "6",
                node("0", "2", node("0", "1")),
                node("0", "4", node("0", "3")),
                node("0", "5"));
        return new Pair<>(src, dst);
    }

    public static Pair<Tree, Tree> getDummyPair() {
        return new Pair<>(getDummySrc(), getDummyDst());
    }

    public static Pair<Tree, Tree> getCdCustomPair() {
        Tree src = node("0", "a", node("1", "b"), node("2", "c"));
        Tree dst = node("0", "a", node("2", "c"), node("1", "b"));
        return new Pair<>(src, dst);
    }

    public static Pair<Tree, Tree> getBottomUpPair() {
        Tree src = node("td",
                node("md",
                        node("vis", "public"),
                        node("name", "foo"),
                        node("block",
                                node("s", "s1"),
                                node("s", "s2"),
                                node("s", "s3"),
                                node("s", "s4"))));
        Tree dst = node("td",
                node("md",
                        node("vis", "private"),
                        node("name", "bar"),
                        node("block",
                                node("s", "s1"),
                                node("s", "s2"),
                                node("s", "s3"),
                                node("s", "s4"),
                                node("s", "s5"))));
        return new Pair<>(src, dst);
    }

    public static Tree getDummySrc() {
        return at(0, 100, node("0", "a",
                at(0, 10, node("1", "b",
                        at(0, 5, node("3", "c")),
                        at(6, 10, node("3", "d")))),
                at(11, 89, node("2", "e"))));
    }

    public static Tree getDummyDst() {
        return node("0", "a",
                node("4", "f",
                        node("1", "b", node("3", "c"), node("3", "d"), node("5", "h"))),
                node("2", "i", node("2", "j")));
    }
}
