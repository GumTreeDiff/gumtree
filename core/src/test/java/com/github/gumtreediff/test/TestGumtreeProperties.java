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
 * Copyright 2011-2016 Jean-Rémy Falleri <jr.falleri@gmail.com>
 * Copyright 2011-2016 Floréal Morandat <florealm@gmail.com>
 */
package com.github.gumtreediff.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.github.gumtreediff.matchers.CompositeMatchers;
import com.github.gumtreediff.matchers.CompositeMatchers.CompositeMatcher;
import com.github.gumtreediff.matchers.ConfigurationOptions;
import com.github.gumtreediff.matchers.GumtreeProperties;
import com.github.gumtreediff.matchers.Matcher;
import com.github.gumtreediff.matchers.Matchers;
import com.github.gumtreediff.matchers.heuristic.XyBottomUpMatcher;
import com.github.gumtreediff.matchers.heuristic.gt.AbstractSubtreeMatcher;
import com.github.gumtreediff.matchers.heuristic.gt.GreedyBottomUpMatcher;
import com.github.gumtreediff.matchers.heuristic.gt.GreedySubtreeMatcher;
import com.github.gumtreediff.matchers.heuristic.gt.HybridBottomUpMatcher;
import com.github.gumtreediff.matchers.heuristic.gt.PqGramBottomUpMatcher;
import com.github.gumtreediff.matchers.heuristic.gt.SimpleBottomUpMatcher;
import com.github.gumtreediff.matchers.heuristic.gt.StableBottomUpMatcher;

class TestGumtreeProperties {
    @Test
    void testBottomUpMatcher() {
        XyBottomUpMatcher matcher = new XyBottomUpMatcher();
        double originalValue = 0.5;
        assertEquals(originalValue, matcher.getSimThreshold());

        final double localth = 0.888888;
        GumtreeProperties customProperties = new GumtreeProperties();
        customProperties.put(ConfigurationOptions.xy_minsim, localth);
        matcher.configure(customProperties);
        assertEquals(localth, matcher.getSimThreshold(), 0);

        GumtreeProperties noPropertyProperties = new GumtreeProperties();

        matcher.configure(noPropertyProperties);
        assertEquals(originalValue, matcher.getSimThreshold(), 0);

        Set<ConfigurationOptions> options = matcher.getApplicableOptions();
        assertEquals(1, options.size());
        assertTrue(options.contains(ConfigurationOptions.xy_minsim));
    }

    @Test
    void testStableBottomUpMatcherThreshold() {
        com.github.gumtreediff.matchers.heuristic.gt.StableBottomUpMatcher matcher =
                new com.github.gumtreediff.matchers.heuristic.gt.StableBottomUpMatcher();
        matcher.configure(new GumtreeProperties());
        assertEquals(0, matcher.getSimThreshold());
        GumtreeProperties properties = new GumtreeProperties();
        properties.put(ConfigurationOptions.bu_minsim, Double.NaN);
        matcher.configure(properties);
        assertTrue(Double.isNaN(matcher.getSimThreshold()));
    }

    @Test
    void testGreedyBottomUpMatcher() {
        GreedyBottomUpMatcher matcher = new GreedyBottomUpMatcher();
        GumtreeProperties properties = new GumtreeProperties();
        final double anotherValue = 0.99;

        properties.put(ConfigurationOptions.bu_minsim, anotherValue);
        matcher.configure(properties);
        assertEquals(anotherValue, matcher.getSimThreshold(), 0);

        final Integer nl = 1000;
        properties.put(ConfigurationOptions.bu_minsize, nl);
        matcher.configure(properties);
        assertEquals(nl, matcher.getSizeThreshold());

        Set<ConfigurationOptions> options = matcher.getApplicableOptions();
        assertEquals(2, options.size());
        assertTrue(options.contains(ConfigurationOptions.bu_minsim));
        assertTrue(options.contains(ConfigurationOptions.bu_minsize));
    }

    @Test
    void testHybridBottomUpMatcher() {
        HybridBottomUpMatcher matcher = new HybridBottomUpMatcher();
        GumtreeProperties properties = new GumtreeProperties();

        properties.put(ConfigurationOptions.bu_minsim, 0.42);
        properties.put(ConfigurationOptions.bu_minsize, 7);
        matcher.configure(properties);
        assertEquals(0.42, matcher.getSimThreshold(), 0);
        assertEquals(7, matcher.getSizeThreshold());

        assertEquals(Set.of(ConfigurationOptions.bu_minsim, ConfigurationOptions.bu_minsize),
                matcher.getApplicableOptions());
    }

    @Test
    void testSimpleBottomUpMatchersAcceptTheirSimilarityThreshold() {
        for (SimpleBottomUpMatcher matcher : List.of(new SimpleBottomUpMatcher(), new StableBottomUpMatcher(),
                new PqGramBottomUpMatcher(), new HybridBottomUpMatcher())) {
            matcher.setOption(ConfigurationOptions.bu_minsim, 0.42);
            assertEquals(0.42, matcher.getSimThreshold(), 0, matcher.getClass().getSimpleName());
        }
        assertTrue(new CompositeMatchers.StableGumtree().getApplicableOptions()
                .contains(ConfigurationOptions.bu_minsim));
    }

    @Test
    void testAbstractSubtreeMatcher() {
        AbstractSubtreeMatcher matcher = new GreedySubtreeMatcher();
        GumtreeProperties properties = new GumtreeProperties();
        final Integer nl = 10;

        properties.put(ConfigurationOptions.st_minprio, nl);
        matcher.configure(properties);
        assertEquals(nl, matcher.getMinPriority());

        Set<ConfigurationOptions> options = matcher.getApplicableOptions();
        assertEquals(2, options.size());
        assertTrue(options.contains(ConfigurationOptions.st_minprio));
        assertTrue(options.contains(ConfigurationOptions.st_priocalc));
    }

    @Test
    public void testCompositeMatcher() {
        CompositeMatcher composite = new CompositeMatchers.ClassicGumtree();
        List<Matcher> matchers = composite.matchers();

        Stream<Matcher> greedyMatchers = matchers.stream().filter(e -> e instanceof GreedySubtreeMatcher);
        Optional<GreedySubtreeMatcher> opGreedySubTree = greedyMatchers.map(obj -> (GreedySubtreeMatcher) obj)
                .findAny();

        assertTrue(opGreedySubTree.isPresent());

        int newMHvalue = 99999;
        assertNotEquals(newMHvalue, opGreedySubTree.get().getMinPriority());

        GumtreeProperties properties = new GumtreeProperties();
        properties.put(ConfigurationOptions.st_minprio, newMHvalue);

        composite.configure(properties);

        assertEquals(newMHvalue, opGreedySubTree.get().getMinPriority());

        Stream<Matcher> greedyBottomMatchers = matchers.stream().filter(e -> e instanceof GreedyBottomUpMatcher);

        Optional<GreedyBottomUpMatcher> opGreedyBottomUp = greedyBottomMatchers.map(obj -> (GreedyBottomUpMatcher) obj)
                .findAny();

        assertTrue(opGreedyBottomUp.isPresent());

        final int newSizeThrvalue = 989898;
        assertNotEquals(newSizeThrvalue, opGreedyBottomUp.get().getSizeThreshold());

        properties.put(ConfigurationOptions.bu_minsize, newSizeThrvalue);

        double originalSimThr = opGreedyBottomUp.get().getSimThreshold();

        composite.configure(properties);

        assertEquals(newSizeThrvalue, opGreedyBottomUp.get().getSizeThreshold());
        assertEquals(originalSimThr, opGreedyBottomUp.get().getSimThreshold());

        assertNotNull(composite.getApplicableOptions());
        assertFalse(composite.getApplicableOptions().isEmpty());

        int optionsFromGreedySubMatcher = opGreedySubTree.get().getApplicableOptions().size();
        assertEquals(2, optionsFromGreedySubMatcher);

        int optionsFromGreedyBottomUpMatcher = opGreedyBottomUp.get().getApplicableOptions().size();
        assertEquals(2, optionsFromGreedyBottomUpMatcher);

        assertEquals((optionsFromGreedySubMatcher + optionsFromGreedyBottomUpMatcher),
                composite.getApplicableOptions().size());

        assertTrue(composite.getApplicableOptions().containsAll(opGreedySubTree.get().getApplicableOptions()));
        assertTrue(composite.getApplicableOptions().containsAll(opGreedyBottomUp.get().getApplicableOptions()));
    }

    @Test
    void readingAnOptionDoesNotStoreItsDefault() {
        GumtreeProperties properties = new GumtreeProperties();
        assertEquals(0.5, properties.tryConfigure(ConfigurationOptions.bu_minsim, 0.5));
        assertNull(properties.get(ConfigurationOptions.bu_minsim));
        assertEquals(0.2, properties.tryConfigure(ConfigurationOptions.bu_minsim, 0.2));
    }

    @Test
    void readingAnOptionGivesTheValueSet() {
        GumtreeProperties properties = new GumtreeProperties();
        properties.put(ConfigurationOptions.bu_minsize, 42);
        assertEquals(42, properties.tryConfigure(ConfigurationOptions.bu_minsize, 1000));
    }

    /**
     * Webdiff configures every matcher chosen in its settings with the same properties: a matcher
     * must not leave its defaults there, or the next one takes them for values set by the user.
     */
    @Test
    void configuringAMatcherLeavesThePropertiesUnchanged() {
        GumtreeProperties properties = new GumtreeProperties();
        for (var entry : Matchers.getInstance().getEntries()) {
            Matchers.getInstance().getMatcher(entry.id).configure(properties);
            assertEquals("{}", properties.toString(), entry.id + " stored its defaults in the properties");
        }
    }
}
