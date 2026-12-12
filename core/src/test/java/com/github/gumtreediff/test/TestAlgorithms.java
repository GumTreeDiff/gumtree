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
 * Copyright 2016 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.test;

import com.github.gumtreediff.utils.SequenceAlgorithms;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.hamcrest.CoreMatchers.hasItem;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;

public class TestAlgorithms {

    @Test
    public void testLcss() {
        // Exemple coming from:
        // http://www.geeksforgeeks.org/dynamic-programming-set-4-longest-common-subsequence/
        List<int[]> indexes = SequenceAlgorithms.longestCommonSubsequence("ABCDGH", "AEDFHR");
        assertThat(indexes.size(), is(3));
        assertThat(indexes, hasItem(new int[] {0, 0}));
        assertThat(indexes, hasItem(new int[] {3, 2}));
        assertThat(indexes, hasItem(new int[] {5, 4}));
    }

    @Test
    public void testLcs() {
        String lcs = SequenceAlgorithms.longestCommonSequence("FUTUR", "CHUTE");
        assertThat(lcs, is("UT"));
    }
}
