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

import com.github.gumtreediff.tree.Type;
import com.github.gumtreediff.tree.TypeSet;
import org.treesitter.TSLanguage;
import org.treesitter.TSSymbolType;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * The rules of a language resolved for each symbol (node type number) of its grammar, so that converting a node
 * only reads arrays.
 */
final class RuleTables {
    /** The symbol of the syntax errors, which is not one of the symbols of the grammar. */
    private static final int ERROR_SYMBOL = 65535;

    /** What to do with a node. The parts, by symbol, prevent it from being flattened. They can be null. */
    record Action(boolean ignored, boolean flattened, boolean[] parts, Type type) {
    }

    /**
     * What to do with the nodes found in the same place.
     *
     * @param actions the actions of the nodes, by symbol. The last one is for the syntax errors
     * @param insides the tables of the children of the nodes that have their own rules, by symbol, or else null
     */
    record Table(Action[] actions, Table[] insides) {
    }

    private final String[] names;
    /** Whether the symbols are keywords or punctuation marks. */
    private final boolean[] tokens;
    /** The rules of the language, for all the nodes that no {@code inside} rule concerns. */
    private final Table general;

    RuleTables(TreeSitterRules rules, TSLanguage language) {
        names = new String[language.symbolCount() + 1];
        tokens = new boolean[names.length];
        for (int symbol = 0; symbol < names.length - 1; symbol++) {
            names[symbol] = language.symbolName(symbol);
            tokens[symbol] = isToken(language, symbol);
        }
        names[names.length - 1] = language.symbolName(ERROR_SYMBOL);

        Action[] defaults = new Action[names.length];
        for (int symbol = 0; symbol < names.length; symbol++)
            defaults[symbol] = new Action(false, false, null, TypeSet.type(names[symbol]));
        Action[] actions = apply(rules, defaults);
        general = new Table(actions, insides(rules, actions));
    }

    /** The tables of the parents that have rules, by symbol. These rules start from the general actions. */
    private Table[] insides(TreeSitterRules rules, Action[] generalActions) {
        Table[] insides = new Table[names.length];
        rules.insides().forEach((parent, insideRules) -> {
            Table inside = new Table(apply(insideRules, generalActions), insides(insideRules, generalActions));
            // several symbols can have the same name
            for (int symbol = 0; symbol < names.length; symbol++)
                if (names[symbol].equals(parent))
                    insides[symbol] = inside;
        });
        return insides;
    }

    private Action[] apply(TreeSitterRules rules, Action[] base) {
        Action[] result = new Action[names.length];
        for (int symbol = 0; symbol < names.length; symbol++) {
            String name = names[symbol];
            String alias = rules.aliases().get(name);
            Set<String> parts = rules.flattenedUnless().get(name);
            boolean flattened = rules.flattened().contains(name) || parts != null;
            boolean kept = rules.kept().contains(name) || flattened || alias != null;
            result[symbol] = new Action(
                    rules.ignored().contains(name) || (tokens[symbol] && rules.ignoredTokens().contains(name))
                            || (base[symbol].ignored() && !kept),
                    base[symbol].flattened() || flattened,
                    flattened ? symbols(parts) : base[symbol].parts(),
                    alias == null ? base[symbol].type() : TypeSet.type(alias));
        }
        return result;
    }

    private static boolean isToken(TSLanguage language, int symbol) {
        return language.symbolType(symbol) == TSSymbolType.TSSymbolTypeAnonymous;
    }

    private boolean[] symbols(Set<String> nodes) {
        if (nodes == null)
            return null;
        boolean[] symbols = new boolean[names.length];
        for (int symbol = 0; symbol < names.length; symbol++)
            symbols[symbol] = nodes.contains(names[symbol]);
        return symbols;
    }

    /** The table of a root node. */
    Table rootTable() {
        return general;
    }

    /** The table of the children of a node, which is itself in the given table. */
    Table childrenTable(Table table, int parentSymbol) {
        Table inside = get(table.insides(), parentSymbol);
        if (inside == null)
            inside = get(general.insides(), parentSymbol);
        return inside == null ? general : inside;
    }

    /** Whether a symbol is marked. */
    static boolean get(boolean[] symbols, int symbol) {
        return symbols[symbol == ERROR_SYMBOL ? symbols.length - 1 : symbol];
    }

    /** The element of a table for a symbol. */
    static <T> T get(T[] table, int symbol) {
        return table[symbol == ERROR_SYMBOL ? table.length - 1 : symbol];
    }

    /** The nodes of the rules that the grammar does not have. */
    static Set<String> unknownNodes(TreeSitterRules rules, TSLanguage language) {
        Set<String> nodes = new TreeSet<>();
        for (Collection<String> named : List.of(rules.ignored(), rules.kept(), rules.flattened(),
                rules.aliases().keySet(), rules.insides().keySet()))
            nodes.addAll(named);
        rules.flattenedUnless().forEach((node, parts) -> {
            nodes.add(node);
            nodes.addAll(parts);
        });
        nodes.remove(language.symbolName(ERROR_SYMBOL));
        for (int symbol = 0; symbol < language.symbolCount(); symbol++)
            nodes.remove(language.symbolName(symbol));
        Set<String> tokens = new TreeSet<>(rules.ignoredTokens());
        for (int symbol = 0; symbol < language.symbolCount(); symbol++)
            if (isToken(language, symbol))
                tokens.remove(language.symbolName(symbol));
        nodes.addAll(tokens);
        for (TreeSitterRules insideRules : rules.insides().values())
            nodes.addAll(unknownNodes(insideRules, language));
        return nodes;
    }
}
