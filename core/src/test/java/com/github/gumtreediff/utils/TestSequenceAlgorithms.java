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

package com.github.gumtreediff.utils;

import com.github.gumtreediff.test.SampleTrees;
import com.github.gumtreediff.tree.Tree;
import org.junit.jupiter.api.Test;
import static com.github.gumtreediff.test.Trees.node;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

public class TestSequenceAlgorithms {
    @Test
    public void testStringLcss() {
        String s1 = "abcdefg";
        String s2 = "agcefd";
        List<int[]> idx = SequenceAlgorithms.longestCommonSubsequence(s1, s2);
        assertArrayEquals(new int[][] { {0, 0}, {2, 2}, {4, 3}, {5, 4} }, idx.toArray());

        List<int[]> hunks = SequenceAlgorithms.hunks(s1, s2);
        assertArrayEquals(new int[][] { {0, 1, 0, 1}, {2, 3, 2, 3}, {4, 6, 3, 5} }, hunks.toArray());
    }

    @Test
    public void testStringLcssOfAnotherExample() {
        // https://www.geeksforgeeks.org/dynamic-programming-set-4-longest-common-subsequence/
        List<int[]> idx = SequenceAlgorithms.longestCommonSubsequence("ABCDGH", "AEDFHR");
        assertArrayEquals(new int[][] { {0, 0}, {3, 2}, {5, 4} }, idx.toArray());
    }

    @Test
    public void testITreeLcss() {
        List<Tree> l1 = List.of(node("a"), node("b"), node("c"), node("d"), node("e"), node("f"), node("g"));
        List<Tree> l2 = List.of(node("a"), node("g"), node("c"), node("e"), node("f"), node("d"));
        List<int[]> idx = SequenceAlgorithms.longestCommonSubsequenceWithTypeAndLabel(l1, l2);
        assertArrayEquals(new int[][] { {0, 0}, {2, 2}, {4, 3}, {5, 4} }, idx.toArray());
    }

    @Test
    public void testITreeLcssIsomorphism() {
        Pair<Tree, Tree> trees = SampleTrees.getActionPair();
        Tree t1 = trees.first;
        Tree t2 = trees.second;
        List<int[]> idx =
                SequenceAlgorithms.longestCommonSubsequenceWithIsomorphism(t1.getChildren(), t2.getChildren());

        assertArrayEquals(new int[][] { {1, 0} }, idx.toArray());
    }

    @Test
    public void testIsostructureAndLabels() {
        List<Tree> l1 = List.of(call("check", "a"), call("check", "b"));
        List<Tree> l2 = List.of(call("log", "n"), call("check", "x"), call("check", "y"));
        assertArrayEquals(new int[][] { {0, 0}, {1, 1} },
                SequenceAlgorithms.longestCommonSubsequenceWithIsostructure(l1, l2).toArray());
        assertArrayEquals(new int[][] { {0, 1}, {1, 2} },
                SequenceAlgorithms.longestCommonSubsequenceWithIsostructureAndLabels(l1, l2).toArray());
    }

    @Test
    public void testLabelsNeverReduceTheNumberOfPairs() {
        // pairing the two calls to check would leave the others alone
        List<Tree> l1 = List.of(call("check", "a"), call("b", "c"), call("d", "e"));
        List<Tree> l2 = List.of(call("f", "g"), call("h", "i"), call("check", "a"));
        assertArrayEquals(new int[][] { {0, 0}, {1, 1}, {2, 2} },
                SequenceAlgorithms.longestCommonSubsequenceWithIsostructureAndLabels(l1, l2).toArray());
    }

    private static Tree call(String name, String argument) {
        return node("call", node("name", name), node("string", argument));
    }

    @Test
    public void testLcs() {
        String s1 = "abcdefg";
        String s2 = "agcefd";
        String lcs = SequenceAlgorithms.longestCommonSequence(s1, s2);
        assertEquals("ef", lcs);
        assertEquals("UT", SequenceAlgorithms.longestCommonSequence("FUTUR", "CHUTE"));
    }

    @Test
    public void testMyersLcsOfEmptyLists() {
        assertTrue(SequenceAlgorithms.longestCommonSubsequence(List.of(), List.of(1, 2), Object::equals).isEmpty());
        assertTrue(SequenceAlgorithms.longestCommonSubsequence(List.of(1, 2), List.of(), Object::equals).isEmpty());
    }

    @Test
    public void testMyersLcs() {
        List<int[]> idx = SequenceAlgorithms.longestCommonSubsequence(chars("abcdefg"), chars("agcefd"),
                Character::equals);
        assertEquals(4, idx.size());
        assertValidSubsequence(chars("abcdefg"), chars("agcefd"), idx);
    }

    @Test
    public void testMyersLcsCallsThePredicateInOrder() {
        // The predicate takes an element of the first list, then one of the second.
        List<String> s0 = List.of("a", "bb", "ccc", "dddd");
        List<Integer> s1 = List.of(1, 3, 4, 2);
        List<int[]> idx = SequenceAlgorithms.longestCommonSubsequence(s0, s1, (s, n) -> s.length() == n);
        assertArrayEquals(new int[][] { {0, 0}, {2, 1}, {3, 2} }, idx.toArray());
    }

    private static List<Character> chars(String s) {
        List<Character> chars = new ArrayList<>();
        for (char c : s.toCharArray())
            chars.add(c);
        return chars;
    }

    private static <T> void assertValidSubsequence(List<T> s0, List<T> s1, List<int[]> idx) {
        for (int k = 0; k < idx.size(); k++) {
            assertEquals(s0.get(idx.get(k)[0]), s1.get(idx.get(k)[1]));
            if (k > 0) {
                assertTrue(idx.get(k)[0] > idx.get(k - 1)[0]);
                assertTrue(idx.get(k)[1] > idx.get(k - 1)[1]);
            }
        }
    }
}
