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

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * How similar two node labels are, between 0 and 1: two numbers are always similar (changing a
 * constant is a typical edit), otherwise the best of the overlap of their words (identifiers split on
 * case changes, digits and punctuation, like {@code getName} and {@code getFullName}) and of their
 * character trigrams (for strings and other text).
 */
public final class LabelSimilarity {
    /** An integer or decimal number, in any of the usual notations of programming languages. */
    private static final Pattern NUMBER = Pattern.compile(
            "[-+]?(0[xX][0-9a-fA-F_]+|[0-9][0-9_]*(\\.[0-9_]*)?([eE][-+]?[0-9]+)?)[lLfFdD]?");

    /** Where a label splits into words: anything not a letter or digit, case changes, digits. */
    private static final Pattern WORD_BOUNDARY = Pattern.compile(String.join("|",
            "[^A-Za-z0-9]+", "(?<=[a-z])(?=[A-Z])", "(?<=[A-Z])(?=[A-Z][a-z])",
            "(?<=[A-Za-z])(?=[0-9])", "(?<=[0-9])(?=[A-Za-z])"));

    private LabelSimilarity() {}

    /**
     * Computes the similarity of two labels.
     *
     * @param label1 the first label
     * @param label2 the second label
     * @return the similarity, between 0 and 1
     */
    public static double of(String label1, String label2) {
        if (label1.equals(label2))
            return 1;
        if (isNumber(label1) && isNumber(label2))
            return 1;
        return Math.max(jaccard(words(label1), words(label2)), dice(trigrams(label1), trigrams(label2)));
    }

    private static boolean isNumber(String label) {
        return NUMBER.matcher(label).matches();
    }

    /** The lowercase words of a label: split on case changes, digits and anything not a letter. */
    static Set<String> words(String label) {
        Set<String> words = new HashSet<>();
        for (String part : WORD_BOUNDARY.split(label))
            if (!part.isEmpty())
                words.add(part.toLowerCase());
        return words;
    }

    private static Map<String, Integer> trigrams(String label) {
        String padded = "  " + label.toLowerCase() + "  ";
        Map<String, Integer> grams = new HashMap<>();
        for (int i = 0; i + 3 <= padded.length(); i++)
            grams.merge(padded.substring(i, i + 3), 1, Integer::sum);
        return grams;
    }

    private static double jaccard(Set<String> a, Set<String> b) {
        if (a.isEmpty() && b.isEmpty())
            return 0;
        Set<String> common = new HashSet<>(a);
        common.retainAll(b);
        return (double) common.size() / (a.size() + b.size() - common.size());
    }

    private static double dice(Map<String, Integer> a, Map<String, Integer> b) {
        int common = 0;
        int total = 0;
        for (var e : a.entrySet()) {
            common += Math.min(e.getValue(), b.getOrDefault(e.getKey(), 0));
            total += e.getValue();
        }
        for (int count : b.values())
            total += count;
        return total == 0 ? 0 : 2D * common / total;
    }
}
