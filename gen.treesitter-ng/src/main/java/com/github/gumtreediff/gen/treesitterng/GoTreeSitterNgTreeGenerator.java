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
import org.treesitter.TreeSitterGo;

@Register(id = "go-treesitter-ng", accept = "\\.go$", priority = Registry.Priority.MAXIMUM)
public final class GoTreeSitterNgTreeGenerator extends AbstractTreeSitterNgGenerator {
    private static final TSLanguage GO_TREE_SITTER_LANGUAGE = new TreeSitterGo();

    @Override
    protected TSLanguage getTreeSitterLanguage() {
        return GO_TREE_SITTER_LANGUAGE;
    }

    @Override
    protected TreeSitterRules rules() {
        return new TreeSitterRules()
                .ignoreTokens("(", ")", "{", "}", "[", "]", ".", ",", ";", "if", "else", "for", "return", "func",
                        "type", "var", "const", "struct", "interface", "map", "package", "import", "switch",
                        "case", "select", "go", "defer", "break", "continue", "fallthrough", "goto", "range")
                .flatten("interpreted_string_literal", "raw_string_literal")
                .inside("binary_expression", in -> in
                        .alias("binary_operator", "+", "-", "*", "/", "%", "||", "&&", "|", "^", "&", "==", "!=",
                                ">", ">=", "<=", "<", "<<", ">>", "&^"))
                .inside("unary_expression", in -> in.alias("unary_operator", "+", "-", "!", "^", "*", "&", "<-"))
                .inside("assignment_statement", in -> in
                        .alias("assignment_operator", "=", "*=", "/=", "%=", "+=", "-=", "<<=", ">>=", "&=", "^=",
                                "|=", "&^="))
                .inside("short_var_declaration", in -> in.ignoreTokens(":="))
                .inside("var_spec", in -> in.ignoreTokens("="))
                .inside("const_spec", in -> in.ignoreTokens("="))
                .inside("pointer_type", in -> in.ignoreTokens("*"))
                .inside("keyed_element", in -> in.ignoreTokens(":"))
                .inside("expression_case", in -> in.ignoreTokens(":"))
                .inside("type_case", in -> in.ignoreTokens(":"))
                .inside("default_case", in -> in.ignoreTokens("default", ":"));
    }
}
