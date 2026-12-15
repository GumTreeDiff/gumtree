/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Modified for GumTree from SequencesComparator of Apache Commons Collections
 * (org.apache.commons.collections4.sequence), by way of the port in cidiff
 * (https://github.com/labri-progress/cidiff): the algorithm is stateless, it
 * compares two lists whose elements may have different types with a predicate,
 * and it returns the matched index pairs instead of an edit script.
 */

package com.github.gumtreediff.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * Longest common subsequence of two lists, with the algorithm of Eugene W. Myers,
 * <i>An O(ND) Difference Algorithm and Its Variations</i>, Algorithmica 1(2), 1986.
 * It runs in O((m + n) D) time, where D is the number of elements outside the subsequence,
 * and O(m + n) space.
 */
final class MyersLcs<A, B> {
    private final List<A> s0;
    private final List<B> s1;
    private final BiPredicate<? super A, ? super B> equal;
    private final int[] vDown;
    private final int[] vUp;
    private final List<int[]> matches = new ArrayList<>();

    private MyersLcs(List<A> s0, List<B> s1, BiPredicate<? super A, ? super B> equal) {
        this.s0 = s0;
        this.s1 = s1;
        this.equal = equal;
        int size = s0.size() + s1.size() + 2;
        this.vDown = new int[size];
        this.vUp = new int[size];
    }

    static <A, B> List<int[]> compute(List<A> s0, List<B> s1, BiPredicate<? super A, ? super B> equal) {
        MyersLcs<A, B> lcs = new MyersLcs<>(s0, s1, equal);
        lcs.build(0, s0.size(), 0, s1.size());
        return lcs.matches;
    }

    private boolean equal(int i, int j) {
        return equal.test(s0.get(i), s1.get(j));
    }

    private void build(int start1, int end1, int start2, int end2) {
        Snake middle = middleSnake(start1, end1, start2, end2);
        if (middle == null
                || middle.start == end1 && middle.diag == end1 - end2
                || middle.end == start1 && middle.diag == start1 - start2) {
            int i = start1;
            int j = start2;
            while (i < end1 || j < end2) {
                if (i < end1 && j < end2 && equal(i, j)) {
                    matches.add(new int[] {i, j});
                    i++;
                    j++;
                }
                else if (end1 - start1 > end2 - start2)
                    i++;
                else
                    j++;
            }
        }
        else {
            build(start1, middle.start, start2, middle.start - middle.diag);
            for (int i = middle.start, j = middle.start - middle.diag; i < middle.end; i++, j++)
                matches.add(new int[] {i, j});
            build(middle.end, end1, middle.end - middle.diag, end2);
        }
    }

    private Snake middleSnake(int start1, int end1, int start2, int end2) {
        int m = end1 - start1;
        int n = end2 - start2;
        if (m == 0 || n == 0)
            return null;

        int delta = m - n;
        int sum = n + m;
        int offset = (sum % 2 == 0 ? sum : sum + 1) / 2;
        vDown[1 + offset] = start1;
        vUp[1 + offset] = end1 + 1;

        for (int d = 0; d <= offset; d++) {
            for (int k = -d; k <= d; k += 2) {
                int i = k + offset;
                if (k == -d || k != d && vDown[i - 1] < vDown[i + 1])
                    vDown[i] = vDown[i + 1];
                else
                    vDown[i] = vDown[i - 1] + 1;

                int x = vDown[i];
                int y = x - start1 + start2 - k;
                while (x < end1 && y < end2 && equal(x, y)) {
                    vDown[i] = ++x;
                    y++;
                }
                if (delta % 2 != 0 && delta - d <= k && k <= delta + d && vUp[i - delta] <= vDown[i])
                    return snake(vUp[i - delta], k + start1 - start2, end1, end2);
            }

            for (int k = delta - d; k <= delta + d; k += 2) {
                int i = k + offset - delta;
                if (k == delta - d || k != delta + d && vUp[i + 1] <= vUp[i - 1])
                    vUp[i] = vUp[i + 1] - 1;
                else
                    vUp[i] = vUp[i - 1];

                int x = vUp[i] - 1;
                int y = x - start1 + start2 - k;
                while (x >= start1 && y >= start2 && equal(x, y)) {
                    vUp[i] = x--;
                    y--;
                }
                if (delta % 2 == 0 && -d <= k && k <= d && vUp[i] <= vDown[i + delta])
                    return snake(vUp[i], k + start1 - start2, end1, end2);
            }
        }

        throw new IllegalStateException("No middle snake found");
    }

    private Snake snake(int start, int diag, int end1, int end2) {
        int end = start;
        while (end - diag < end2 && end < end1 && equal(end, end - diag))
            end++;
        return new Snake(start, end, diag);
    }

    private record Snake(int start, int end, int diag) {}
}
