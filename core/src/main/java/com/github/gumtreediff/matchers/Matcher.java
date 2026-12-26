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

import org.atteo.classindex.IndexSubclasses;

import com.github.gumtreediff.tree.Tree;

/**
 * Interface for matchers that produce mappings between the nodes of a src and
 * dst AST.
 *
 * <p>Matchers only read the trees: they must not change them, including their metadata and
 * parent links, and must give the same mappings when run again on the same trees. Several
 * matchers can run one after the other, or in parallel, on the same trees.
 * {@code TestMatcherProperties} checks this for the registered matchers.
 *
 * @see MappingStore
 * @see Tree
 */
@IndexSubclasses
public interface Matcher extends Configurable {
    /**
     * Compute and return the mappings between a provided src and dst AST.
     * The mappings are added as a side effect in the provided mapping store.
     * The provided mapping store is return as well to allow chaining.
     * The mapping store is the only thing a matcher changes.
     *
     * @throws IllegalArgumentException if the matcher maps a node that the provided mappings
     *     already map to another node: not all matchers work around the provided mappings.
     */
    MappingStore match(Tree src, Tree dst, MappingStore mappings);

    /**
     * Utility method that compute and return the mappings between a provided 
     * src and dst AST in a new mapping store.
     * 
     * @see #match(Tree, Tree, MappingStore) 
     */
    default MappingStore match(Tree src, Tree dst) {
        return match(src, dst, new MappingStore(src, dst));
    }
}
