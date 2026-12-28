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

import com.github.gumtreediff.gen.Register;
import com.github.gumtreediff.utils.Registry;
import org.treesitter.TSLanguage;
import org.treesitter.TreeSitterOcaml;

@Register(id = "ocaml-treesitter-ng", accept = "\\.ml$", priority = Registry.Priority.MAXIMUM)
public final class OcamlTreeSitterNgTreeGenerator extends AbstractTreeSitterNgGenerator {
    public static final TSLanguage OCAML_TREE_SITTER_LANGUAGE = new TreeSitterOcaml();

    @Override
    protected TSLanguage getTreeSitterLanguage() {
        return OCAML_TREE_SITTER_LANGUAGE;
    }

    @Override
    protected TreeSitterRules rules() {
        return new TreeSitterRules()
                .ignoreTokens("(", ")", "[", "]", "{", "}", ",", ";", ".", "->", "let", "and", "=", "if", "then",
                        "else", "match", "with", "fun", "function", "module", "struct", "end", "open", "type",
                        "sig", "include", "val", "when", "begin", "while", "do", "done", "for", "as", "try", "|]",
                        "[|", "|")
                .flatten("string", "quoted_string", "character")
                .inside("or_pattern", in -> in.keep("|"))
                .inside("labeled_argument", in -> in.ignoreTokens(":"))
                .inside("typed_expression", in -> in.ignoreTokens(":"))
                .inside("typed_pattern", in -> in.ignoreTokens(":"))
                .inside("value_specification", in -> in.ignoreTokens(":"));
    }
}
