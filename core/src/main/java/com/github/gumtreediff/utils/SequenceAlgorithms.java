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

package com.github.gumtreediff.utils;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.stream.IntStream;

import com.github.gumtreediff.tree.Tree;

public final class SequenceAlgorithms {
    private SequenceAlgorithms() {}

    /**
     * Returns the longest common subsequence between two strings, with the algorithm of Myers.
     *
     * @return a list of size 2 int arrays that corresponds
     *     to match of index in sequence 1 to index in sequence 2.
     */
    public static List<int[]> longestCommonSubsequence(String s0, String s1) {
        return longestCommonSubsequence(chars(s0), chars(s1), Character::equals);
    }

    private static List<Character> chars(String s) {
        return new AbstractList<>() {
            @Override
            public Character get(int index) {
                return s.charAt(index);
            }

            @Override
            public int size() {
                return s.length();
            }
        };
    }

    /**
     * Returns a longest common subsequence of two lists, where an element of s0 matches an element
     * of s1 when {@code equal} holds for them, in this order. It uses the algorithm of Myers, in
     * O((m + n) D) time where D is the number of unmatched elements, and O(m + n) space.
     *
     * @return a list of size 2 int arrays that corresponds
     *     to match of index in sequence 1 to index in sequence 2, in increasing order.
     */
    public static <A, B> List<int[]> longestCommonSubsequence(List<A> s0, List<B> s1,
            BiPredicate<? super A, ? super B> equal) {
        return MyersLcs.compute(s0, s1, equal);
    }

    /**
     * Returns the hunks of the longest common subsequence between s1 and s2.
     * @return the hunks as a list of int arrays of size 4 with start index and end index of sequence 1
     *     and corresponding start index and end index in sequence 2.
     */
    public static List<int[]> hunks(String s0, String s1) {
        List<int[]> lcs = longestCommonSubsequence(s0 ,s1);
        List<int[]> hunks = new ArrayList<int[]>();
        int inf0 = -1;
        int inf1 = -1;
        int last0 = -1;
        int last1 = -1;
        for (int i = 0; i < lcs.size(); i++) {
            int[] match = lcs.get(i);
            if (inf0 == -1 || inf1 == -1) {
                inf0 = match[0];
                inf1 = match[1];
            } else if (last0 + 1 != match[0] || last1 + 1 != match[1]) {
                hunks.add(new int[] {inf0, last0 + 1, inf1, last1 + 1});
                inf0 = match[0];
                inf1 = match[1];
            } else if (i == lcs.size() - 1) {
                hunks.add(new int[] {inf0, match[0] + 1, inf1, match[1] + 1});
                break;
            }
            last0 = match[0];
            last1 = match[1];
        }
        return hunks;
    }

    /**
     * Returns the longest common sequence between two strings as a string.
     */
    public static String longestCommonSequence(String s1, String s2) {
        int start = 0;
        int max = 0;
        for (int i = 0; i < s1.length(); i++) {
            for (int j = 0; j < s2.length(); j++) {
                int x = 0;
                while (s1.charAt(i + x) == s2.charAt(j + x)) {
                    x++;
                    if (((i + x) >= s1.length()) || ((j + x) >= s2.length())) break;
                }
                if (x > max) {
                    max = x;
                    start = i;
                }
            }
        }
        return s1.substring(start, (start + max));
    }

    /**
     * Returns the longest common subsequence between the two list of nodes. This version use
     *     type and label to ensure equality.
     *
     * @see Tree#hasSameTypeAndLabel(Tree)
     * @return a list of size 2 int arrays that corresponds
     *     to match of index in sequence 1 to index in sequence 2.
     */
    public static List<int[]> longestCommonSubsequenceWithTypeAndLabel(List<Tree> s0, List<Tree> s1) {
        int[][] lengths = new int[s0.size() + 1][s1.size() + 1];
        for (int i = 0; i < s0.size(); i++)
            for (int j = 0; j < s1.size(); j++)
                if (s0.get(i).hasSameTypeAndLabel(s1.get(j)))
                    lengths[i + 1][j + 1] = lengths[i][j] + 1;
                else
                    lengths[i + 1][j + 1] = Math.max(lengths[i + 1][j], lengths[i][j + 1]);

        return extractIndexes(lengths, s0.size(), s1.size());
    }

    /**
     * Returns the longest common subsequence between the two list of nodes. This version use
     *     type to ensure equality.
     *
     * @see Tree#hasSameType(Tree)
     * @return a list of size 2 int arrays that corresponds
     *     to match of index in sequence 1 to index in sequence 2.
     */
    public static List<int[]> longestCommonSubsequenceWithType(List<Tree> s0, List<Tree> s1) {
        int[][] lengths = new int[s0.size() + 1][s1.size() + 1];
        for (int i = 0; i < s0.size(); i++)
            for (int j = 0; j < s1.size(); j++)
                if (s0.get(i).hasSameType(s1.get(j)))
                    lengths[i + 1][j + 1] = lengths[i][j] + 1;
                else
                    lengths[i + 1][j + 1] = Math.max(lengths[i + 1][j], lengths[i][j + 1]);

        return extractIndexes(lengths, s0.size(), s1.size());
    }

    /**
     * Returns the longest common subsequence between the two list of nodes. This version use
     *     isomorphism to ensure equality.
     *
     * @see Tree#isIsomorphicTo(Tree)
     * @return a list of size 2 int arrays that corresponds
     *     to match of index in sequence 1 to index in sequence 2.
     */
    public static List<int[]> longestCommonSubsequenceWithIsomorphism(List<Tree> s0, List<Tree> s1) {
        int[][] lengths = new int[s0.size() + 1][s1.size() + 1];
        for (int i = 0; i < s0.size(); i++)
            for (int j = 0; j < s1.size(); j++)
                if (s0.get(i).isIsomorphicTo(s1.get(j)))
                    lengths[i + 1][j + 1] = lengths[i][j] + 1;
                else
                    lengths[i + 1][j + 1] = Math.max(lengths[i + 1][j], lengths[i][j + 1]);

        return extractIndexes(lengths, s0.size(), s1.size());
    }

    /**
     * Returns the longest common subsequence between the two list of nodes. This version use
     *     isomorphism to ensure equality.
     *
     * @see Tree#isIsoStructuralTo(Tree)
     * @return a list of size 2 int arrays that corresponds
     *     to match of index in sequence 1 to index in sequence 2.
     */
    public static List<int[]> longestCommonSubsequenceWithIsostructure(List<Tree> s0, List<Tree> s1) {
        int[][] lengths = new int[s0.size() + 1][s1.size() + 1];
        for (int i = 0; i < s0.size(); i++)
            for (int j = 0; j < s1.size(); j++)
                if (s0.get(i).isIsoStructuralTo(s1.get(j)))
                    lengths[i + 1][j + 1] = lengths[i][j] + 1;
                else
                    lengths[i + 1][j + 1] = Math.max(lengths[i + 1][j], lengths[i][j + 1]);

        return extractIndexes(lengths, s0.size(), s1.size());
    }

    /**
     * Returns, among the longest common subsequences of
     * {@link #longestCommonSubsequenceWithIsostructure(List, List)}, one whose pairs have the most labels in common, at
     * the same places.
     *
     * @return a list of size 2 int arrays that corresponds
     *     to match of index in sequence 1 to index in sequence 2.
     */
    public static List<int[]> longestCommonSubsequenceWithIsostructureAndLabels(List<Tree> s0, List<Tree> s1) {
        // in most cases, there is no choice to make
        if (s0.isEmpty() || s1.isEmpty())
            return new ArrayList<>();
        if (haveSameStructures(s0, s1))
            return IntStream.range(0, s0.size()).mapToObj(i -> new int[] {i, i}).toList();

        // comparing numbers is much faster than comparing labels
        Map<String, Integer> numbers = new HashMap<>();
        int[][] labels0 = new int[s0.size()][];
        int[][] labels1 = new int[s1.size()][];
        // a pair is worth more than all the labels
        long pair = 1L << Integer.SIZE;
        long[][] scores = new long[s0.size() + 1][s1.size() + 1];
        for (int i = 0; i < s0.size(); i++)
            for (int j = 0; j < s1.size(); j++) {
                long score = Math.max(scores[i + 1][j], scores[i][j + 1]);
                if (s0.get(i).isIsoStructuralTo(s1.get(j))) {
                    if (labels0[i] == null)
                        labels0[i] = labelNumbers(s0.get(i), numbers);
                    if (labels1[j] == null)
                        labels1[j] = labelNumbers(s1.get(j), numbers);
                    score = Math.max(score, scores[i][j] + pair + countEqual(labels0[i], labels1[j]));
                }
                scores[i + 1][j + 1] = score;
            }

        List<int[]> indexes = new ArrayList<>();
        for (int x = s0.size(), y = s1.size(); x != 0 && y != 0; ) {
            if (scores[x][y] == scores[x - 1][y]) x--;
            else if (scores[x][y] == scores[x][y - 1]) y--;
            else indexes.add(new int[] {--x, --y});
        }
        Collections.reverse(indexes);
        return indexes;
    }

    private static boolean haveSameStructures(List<Tree> s0, List<Tree> s1) {
        if (s0.size() != s1.size())
            return false;
        for (int i = 0; i < s0.size(); i++)
            if (!s0.get(i).isIsoStructuralTo(s1.get(i)))
                return false;
        return true;
    }

    /** The numbers of the labels of a tree, in pre-order, or 0 for a node without label. */
    private static int[] labelNumbers(Tree tree, Map<String, Integer> numbers) {
        int[] labels = new int[tree.getMetrics().size];
        int position = 0;
        for (Tree node : tree.preOrder()) {
            if (node.hasLabel()) {
                numbers.putIfAbsent(node.getLabel(), numbers.size() + 1);
                labels[position] = numbers.get(node.getLabel());
            }
            position++;
        }
        return labels;
    }

    private static int countEqual(int[] labels0, int[] labels1) {
        int equal = 0;
        for (int i = 0; i < labels0.length; i++)
            if (labels0[i] != 0 && labels0[i] == labels1[i])
                equal++;
        return equal;
    }

    private static List<int[]> extractIndexes(int[][] lengths, int length1, int length2) {
        List<int[]> indexes = new ArrayList<>();

        for (int x = length1, y = length2; x != 0 && y != 0; ) {
            if (lengths[x][y] == lengths[x - 1][y]) x--;
            else if (lengths[x][y] == lengths[x][y - 1]) y--;
            else {
                indexes.add(new int[] {x - 1, y - 1});
                x--;
                y--;
            }
        }
        Collections.reverse(indexes);
        return indexes;
    }
}
