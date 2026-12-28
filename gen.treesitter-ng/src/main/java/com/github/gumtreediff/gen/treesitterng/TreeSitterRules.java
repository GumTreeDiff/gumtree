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
 * Copyright 2021 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */
package com.github.gumtreediff.gen.treesitterng;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * How the tree-sitter trees of a language are turned into GumTree trees. The nodes are designated by their whole
 * name in the tree-sitter grammar, such as {@code "not in"}.
 */
public final class TreeSitterRules {
    private final boolean inside;
    private final Set<String> ignored = new HashSet<>();
    private final Set<String> ignoredTokens = new HashSet<>();
    private final Set<String> kept = new HashSet<>();
    private final Set<String> flattened = new HashSet<>();
    private final Map<String, Set<String>> flattenedUnless = new HashMap<>();
    private final Map<String, String> aliases = new HashMap<>();
    private final Map<String, TreeSitterRules> insides = new HashMap<>();

    public TreeSitterRules() {
        this(false);
    }

    private TreeSitterRules(boolean inside) {
        this.inside = inside;
    }

    /**
     * Leaves out these nodes, with their children.
     */
    public TreeSitterRules ignore(String... nodes) {
        ignored.addAll(List.of(nodes));
        return check();
    }

    /**
     * Leaves out these keywords and punctuation marks. A node can have the same name as a keyword, such as the
     * lambdas of Python, and is not affected.
     */
    public TreeSitterRules ignoreTokens(String... tokens) {
        ignoredTokens.addAll(List.of(tokens));
        return check();
    }

    /**
     * Keeps these nodes in spite of the rules of the language, which ignore them. Only for the rules of
     * {@link #inside}.
     */
    public TreeSitterRules keep(String... nodes) {
        if (!inside)
            throw new IllegalStateException("Nodes can only be kept inside a parent");
        kept.addAll(List.of(nodes));
        return check();
    }

    /**
     * Removes the children of these nodes, and gives them their source text as a label.
     */
    public TreeSitterRules flatten(String... nodes) {
        flattened.addAll(List.of(nodes));
        return check();
    }

    /**
     * Flattens a node unless one of these parts is among its direct children. This is for the strings that can
     * contain code: the plain ones are flattened, and the others keep their code as nodes.
     */
    public TreeSitterRules flattenUnless(String node, String... parts) {
        if (flattenedUnless.put(node, Set.of(parts)) != null)
            throw new IllegalArgumentException("Node flattened twice: " + node);
        return check();
    }

    /**
     * Gives a type to these nodes, in place of their name.
     */
    public TreeSitterRules alias(String type, String... nodes) {
        for (String node : nodes)
            if (aliases.put(node, type) != null)
                throw new IllegalArgumentException("Node with two aliases: " + node);
        return check();
    }

    /**
     * Adds rules for the direct children of a node, which win over the rules of the language.
     */
    public TreeSitterRules inside(String parent, UnaryOperator<TreeSitterRules> rules) {
        if (inside)
            throw new IllegalStateException("The rules inside a parent only apply to its direct children");
        if (insides.put(parent, rules.apply(new TreeSitterRules(true))) != null)
            throw new IllegalArgumentException("Parent with two sets of rules: " + parent);
        return this;
    }

    private TreeSitterRules check() {
        Set<String> allIgnored = new HashSet<>(ignored);
        allIgnored.addAll(ignoredTokens);
        for (Set<String> others : List.of(kept, aliases.keySet()))
            if (!Collections.disjoint(allIgnored, others))
                throw new IllegalArgumentException("Ignored node with another rule, among " + others);
        // a keyword has no children to remove, so the flattened node is another one with the same name
        for (Set<String> others : List.of(flattened, flattenedUnless.keySet()))
            if (!Collections.disjoint(ignored, others))
                throw new IllegalArgumentException("Ignored node with another rule, among " + others);
        if (!Collections.disjoint(flattened, flattenedUnless.keySet()))
            throw new IllegalArgumentException("Node flattened twice, among " + flattened);
        return this;
    }

    Set<String> ignored() {
        return ignored;
    }

    Set<String> ignoredTokens() {
        return ignoredTokens;
    }

    Set<String> kept() {
        return kept;
    }

    Set<String> flattened() {
        return flattened;
    }

    Map<String, Set<String>> flattenedUnless() {
        return flattenedUnless;
    }

    Map<String, String> aliases() {
        return aliases;
    }

    Map<String, TreeSitterRules> insides() {
        return insides;
    }
}
