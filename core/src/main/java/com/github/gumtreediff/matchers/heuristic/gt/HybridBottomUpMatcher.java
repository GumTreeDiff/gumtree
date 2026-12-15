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

package com.github.gumtreediff.matchers.heuristic.gt;

import com.github.gumtreediff.matchers.ConfigurationOptions;
import com.github.gumtreediff.matchers.GumtreeProperties;
import com.github.gumtreediff.matchers.Mapping;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.matchers.optimal.zs.ZsMatcher;
import com.github.gumtreediff.tree.Tree;

import java.util.Set;

/**
 * The bottom-up phase of {@code gumtree-hybrid}: the bottom-up phase of {@code gumtree-simple},
 * except that the last chance matching of two nodes uses the optimal Zhang-Shasha algorithm when
 * both their subtrees have fewer than {@code bu_minsize} nodes: the hybrid recovery, Algorithm 3 of
 * Falleri and Martinez, <i>Fine-grained, accurate and scalable source differencing</i>, ICSE 2024.
 */
public class HybridBottomUpMatcher extends SimpleBottomUpMatcher {
    private static final int DEFAULT_SIZE_THRESHOLD = 20;

    protected int sizeThreshold = DEFAULT_SIZE_THRESHOLD;

    @Override
    public void configure(GumtreeProperties properties) {
        super.configure(properties);
        sizeThreshold = properties.tryConfigure(ConfigurationOptions.bu_minsize, sizeThreshold);
    }

    /** The subtree size below which the last chance matching is optimal ({@code bu_minsize}). */
    public int getSizeThreshold() {
        return sizeThreshold;
    }

    @Override
    public Set<ConfigurationOptions> getApplicableOptions() {
        Set<ConfigurationOptions> options = super.getApplicableOptions();
        options.add(ConfigurationOptions.bu_minsize);
        return options;
    }

    @Override
    protected void lastChanceMatch(MappingStore mappings, Tree src, Tree dst) {
        if (Math.max(src.getMetrics().size, dst.getMetrics().size) < sizeThreshold)
            optimalLastChanceMatch(mappings, src, dst);
        else
            super.lastChanceMatch(mappings, src, dst);
    }

    /** Adds the mappings of the Zhang-Shasha algorithm between the two subtrees that are allowed. */
    protected void optimalLastChanceMatch(MappingStore mappings, Tree src, Tree dst) {
        MappingStore zsMappings = new ZsMatcher().match(src, dst, new MappingStore(src, dst));
        for (Mapping candidate : zsMappings)
            if (mappings.isMappingAllowed(candidate.first, candidate.second))
                mappings.addMapping(candidate.first, candidate.second);
    }
}
