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

    /** What to do with a node. */
    record Action(boolean ignored, boolean flattened, Type type) {
    }

    private final String[] names;
    /** The actions of the nodes, by symbol. The last one is for the syntax errors. */
    private final Action[] actions;
    /** The actions of the children of the nodes, by symbol of the parent. */
    private final Action[][] childrenActions;

    RuleTables(TreeSitterRules rules, TSLanguage language) {
        names = new String[language.symbolCount() + 1];
        for (int symbol = 0; symbol < names.length - 1; symbol++)
            names[symbol] = language.symbolName(symbol);
        names[names.length - 1] = language.symbolName(ERROR_SYMBOL);

        Action[] defaults = new Action[names.length];
        for (int symbol = 0; symbol < names.length; symbol++)
            defaults[symbol] = new Action(false, false, TypeSet.type(names[symbol]));
        actions = apply(rules, defaults);
        childrenActions = new Action[names.length][];
        Arrays.fill(childrenActions, actions);
        rules.insides().forEach((parent, insideRules) -> {
            Action[] insideActions = apply(insideRules, actions);
            // several symbols can have the same name
            for (int symbol = 0; symbol < names.length; symbol++)
                if (names[symbol].equals(parent))
                    childrenActions[symbol] = insideActions;
        });
    }

    private Action[] apply(TreeSitterRules rules, Action[] base) {
        Action[] result = new Action[names.length];
        for (int symbol = 0; symbol < names.length; symbol++) {
            String name = names[symbol];
            String alias = rules.aliases().get(name);
            boolean flattened = rules.flattened().contains(name);
            boolean kept = rules.kept().contains(name) || flattened || alias != null;
            result[symbol] = new Action(
                    rules.ignored().contains(name) || (base[symbol].ignored() && !kept),
                    base[symbol].flattened() || flattened,
                    alias == null ? base[symbol].type() : TypeSet.type(alias));
        }
        return result;
    }

    /** The actions of a root node. */
    Action[] rootActions() {
        return actions;
    }

    /** The actions of the children of a node. */
    Action[] childrenActions(int parentSymbol) {
        return get(childrenActions, parentSymbol);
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
        nodes.remove(language.symbolName(ERROR_SYMBOL));
        for (int symbol = 0; symbol < language.symbolCount(); symbol++)
            nodes.remove(language.symbolName(symbol));
        for (TreeSitterRules insideRules : rules.insides().values())
            nodes.addAll(unknownNodes(insideRules, language));
        return nodes;
    }
}
