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

package com.github.gumtreediff.test;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.DefaultTree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.tree.TypeSet;
import com.github.gumtreediff.utils.Pair;
import com.github.gumtreediff.utils.SequenceAlgorithms;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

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
    public void testITreeLcss() {
        List<Tree> l1 = Arrays.asList(new DefaultTree[] {
                new DefaultTree(TypeSet.type("a")),
                new DefaultTree(TypeSet.type("b")),
                new DefaultTree(TypeSet.type("c")),
                new DefaultTree(TypeSet.type("d")),
                new DefaultTree(TypeSet.type("e")),
                new DefaultTree(TypeSet.type("f")),
                new DefaultTree(TypeSet.type("g")),
        });
        List<Tree> l2 = Arrays.asList(new DefaultTree[] {
                new DefaultTree(TypeSet.type("a")),
                new DefaultTree(TypeSet.type("g")),
                new DefaultTree(TypeSet.type("c")),
                new DefaultTree(TypeSet.type("e")),
                new DefaultTree(TypeSet.type("f")),
                new DefaultTree(TypeSet.type("d"))
        });
        List<int[]> idx = SequenceAlgorithms.longestCommonSubsequenceWithTypeAndLabel(l1, l2);
        assertArrayEquals(new int[][] { {0, 0}, {2, 2}, {4, 3}, {5, 4} }, idx.toArray());
    }

    @Test
    public void testITreeLcssIsomorphism() {
        Pair<TreeContext, TreeContext> trees = TreeLoader.getActionPair();
        Tree t1 = trees.first.getRoot();
        Tree t2 = trees.second.getRoot();
        List<int[]> idx =
                SequenceAlgorithms.longestCommonSubsequenceWithIsomorphism(t1.getChildren(), t2.getChildren());

        assertArrayEquals(new int[][] { {1, 0} }, idx.toArray());
    }

    @Test
    public void testLcs() {
        String s1 = "abcdefg";
        String s2 = "agcefd";
        String lcs = SequenceAlgorithms.longestCommonSequence(s1, s2);
        assertEquals("ef", lcs);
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
    public void testMyersLcsHasTheLengthOfTheDynamicProgrammingOne() {
        Random random = new Random(42);
        for (int round = 0; round < 2000; round++) {
            String s0 = randomString(random);
            String s1 = randomString(random);
            List<int[]> idx = SequenceAlgorithms.longestCommonSubsequence(chars(s0), chars(s1), Character::equals);
            assertEquals(SequenceAlgorithms.longestCommonSubsequence(s0, s1).size(), idx.size(),
                    () -> s0 + " / " + s1);
            assertValidSubsequence(chars(s0), chars(s1), idx);
        }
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

    private static String randomString(Random random) {
        StringBuilder b = new StringBuilder();
        int length = random.nextInt(30);
        for (int i = 0; i < length; i++)
            b.append((char) ('a' + random.nextInt(4)));
        return b.toString();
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
