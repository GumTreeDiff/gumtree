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

package com.github.gumtreediff.matchers;

import java.util.*;

import com.github.gumtreediff.utils.Registry;
import com.github.gumtreediff.matchers.heuristic.XyBottomUpMatcher;
import com.github.gumtreediff.matchers.heuristic.gt.*;
import com.github.gumtreediff.tree.Tree;

/**
 * A class defining the CompositeMatcher class, which is a pipeline of matchers.
 * Using this class, several matchers are then defined.
 */
public class CompositeMatchers {
    public static class CompositeMatcher implements ConfigurableMatcher {
        protected final Matcher[] matchers;

        public CompositeMatcher(Matcher... matchers) {
            this.matchers = matchers;
        }

        @Override
        public MappingStore match(Tree src, Tree dst, MappingStore mappings) {
            for (Matcher matcher : matchers)
                mappings = matcher.match(src, dst, mappings);

            return mappings;
        }

        @Override
        public void configure(GumtreeProperties properties) {
            for (Matcher matcher : matchers)
                    matcher.configure(properties);
        }

        public List<Matcher> matchers() {
            return Arrays.asList(matchers);
        }

        @Override
        public Set<ConfigurationOptions> getApplicableOptions() {
            Set<ConfigurationOptions> allOptions = new HashSet<>();
            for (Matcher matcher : matchers)
                allOptions.addAll(matcher.getApplicableOptions());

            return allOptions;
        }
    }

    @Register(id = "gumtree-simple", priority = Registry.Priority.HIGH)
    public static class SimpleGumtree extends CompositeMatcher {
        public SimpleGumtree() {
            super(new GreedySubtreeMatcher(), new SimpleBottomUpMatcher());
        }
    }

    @Register(id = "gumtree-pq", priority = Registry.Priority.HIGH)
    public static class PqGumtree extends CompositeMatcher {
        public PqGumtree() {
            super(new GreedySubtreeMatcher(), new PqGramBottomUpMatcher());
        }
    }

    @Register(id = "gumtree-classic", priority = Registry.Priority.HIGH)
    public static class ClassicGumtree extends CompositeMatcher {
        public ClassicGumtree() {
            super(new GreedySubtreeMatcher(), new GreedyBottomUpMatcher());
        }
    }

    /**
     * The default matcher: the greedy top-down phase, then a bottom-up phase matching a node with
     * its best candidate only when it is, in turn, that candidate's best one, whatever their
     * similarity by default.
     */
    @Register(id = "gumtree-stable", priority = Registry.Priority.MAXIMUM)
    public static class StableGumtree extends CompositeMatcher {
        public StableGumtree() {
            super(new GreedySubtreeMatcher(), new StableBottomUpMatcher());
        }
    }

    @Register(id = "gumtree-hybrid")
    public static class HybridGumtree extends CompositeMatcher {
        public HybridGumtree() {
            super(new GreedySubtreeMatcher(),
                    new HybridBottomUpMatcher());
        }
    }

    @Register(id = "xy")
    public static class XyMatcher extends CompositeMatcher {
        public XyMatcher() {
            super(new GreedySubtreeMatcher(),
                    new XyBottomUpMatcher());
        }
    }
}
