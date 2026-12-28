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
 * Copyright 2026 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */
package com.github.gumtreediff.gen.treesitterng;

import com.github.gumtreediff.gen.Register;
import com.github.gumtreediff.utils.Registry;
import org.treesitter.TSLanguage;
import org.treesitter.TreeSitterHaskell;

@Register(id = "haskell-treesitter-ng", accept = "\\.hs$", priority = Registry.Priority.MAXIMUM)
public final class HaskellTreeSitterNgTreeGenerator extends AbstractTreeSitterNgGenerator {
    public static final TSLanguage HASKELL_TREE_SITTER_LANGUAGE = new TreeSitterHaskell();

    @Override
    protected TSLanguage getTreeSitterLanguage() {
        return HASKELL_TREE_SITTER_LANGUAGE;
    }

    @Override
    protected TreeSitterRules rules() {
        return new TreeSitterRules()
                .ignoreTokens("(", ")", "[", "]", "{", "}", ",", ";", "`", ".", "|", "=", "->", "→", "<-", "←", "::",
                        "∷", "=>", "⇒", "@", "\\", "module", "import", "as", "where", "case", "of", "if", "then",
                        "else", "let", "in", "do", "class", "instance", "data", "type", "deriving", "forall", "∀")
                .flatten("module", "qualified", "prefix_id", "infix_id", "operator", "prefix_tuple", "prefix_list",
                        "prefix_unboxed_tuple", "field_name", "wildcard")
                .alias("operator", "constructor_operator", "infix_id")
                .alias("variable", "field_name")
                .inside("fixity", in -> in.alias("associativity", "infixl", "infixr", "infix"))
                .inside("pattern_synonym", in -> in.ignoreTokens("pattern"))
                .inside("equation", in -> in.keep("<-", "←"))
                .inside("type_family", in -> in.ignoreTokens("family").keep("where"))
                .inside("data_family", in -> in.ignoreTokens("family"))
                .inside("newtype", in -> in.ignoreTokens("newtype"))
                .inside("strict_field", in -> in.ignoreTokens("!"))
                .inside("lazy_field", in -> in.ignoreTokens("~"))
                .inside("strict", in -> in.ignoreTokens("!"))
                .inside("irrefutable", in -> in.ignoreTokens("~"))
                .inside("negation", in -> in.ignoreTokens("-"))
                .inside("unboxed_sum", in -> in.keep("|"))
                .inside("declarations", in -> in.alias("function", "bind"))
                .inside("class_declarations", in -> in.alias("function", "bind"))
                .inside("instance_declarations", in -> in.alias("function", "bind"))
                .inside("local_binds", in -> in.alias("function", "bind"));
    }
}
