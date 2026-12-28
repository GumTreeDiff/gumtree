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
import org.treesitter.TreeSitterRust;

@Register(id = "rust-treesitter-ng", accept = "\\.rs$", priority = Registry.Priority.HIGH)
public final class RustTreeSitterNgTreeGenerator extends AbstractTreeSitterNgGenerator {
    public static final TSLanguage RUST_TREE_SITTER_LANGUAGE = new TreeSitterRust();

    @Override
    protected TSLanguage getTreeSitterLanguage() {
        return RUST_TREE_SITTER_LANGUAGE;
    }

    @Override
    protected TreeSitterRules rules() {
        return new TreeSitterRules()
                .ignoreTokens(";", ".", ",", "(", ")", "{", "}", "[", "]", "::", ":", "fn", "->", "if", "else",
                        "for", "while", "loop", "match", "return", "break", "continue", "let", "struct", "enum",
                        "impl", "trait", "mod", "use", "where")
                .flatten("string_literal", "raw_string_literal", "scoped_identifier", "visibility_modifier",
                        "line_comment", "block_comment")
                .alias("identifier", "scoped_identifier")
                .alias("assignment_expression", "compound_assignment_expr")
                .inside("binary_expression", in -> in
                        .alias("binary_operator", "+", "-", "*", "/", "%", "||", "&&", "|", "^", "&", "==", "!=",
                                ">", ">=", "<=", "<", "<<", ">>"))
                .inside("unary_expression", in -> in.alias("unary_operator", "-", "*", "!"))
                .inside("assignment_expression", in -> in.alias("assignment_operator", "="))
                .inside("compound_assignment_expr", in -> in
                        .alias("assignment_operator", "*=", "/=", "%=", "+=", "-=", "<<=", ">>=", "&=", "^=",
                                "|="))
                .inside("let_declaration", in -> in.ignoreTokens("="))
                .inside("const_item", in -> in.ignoreTokens("const", "="))
                .inside("static_item", in -> in.ignoreTokens("static", "="))
                .inside("type_item", in -> in.ignoreTokens("type", "="))
                .inside("match_arm", in -> in.ignoreTokens("=>"))
                .inside("type_arguments", in -> in.ignoreTokens("<", ">"))
                .inside("type_parameters", in -> in.ignoreTokens("<", ">"))
                .inside("array_expression", in -> in.keep(";"))
                .inside("token_tree", in -> in
                        .keep(";", ".", ",", "::", ":", "fn", "->", "[", "{", "if", "else", "for", "while",
                                "loop", "match", "return", "break", "continue", "let", "struct", "enum", "impl",
                                "trait", "mod", "use", "where"))
                .inside("token_tree_pattern", in -> in
                        .keep(";", ".", ",", "::", ":", "fn", "->", "[", "{", "if", "else", "for", "while",
                                "loop", "match", "return", "break", "continue", "let", "struct", "enum", "impl",
                                "trait", "mod", "use", "where"))
                .inside("token_repetition", in -> in
                        .keep(";", ".", ",", "::", ":", "fn", "->", "[", "{", "if", "else", "for", "while",
                                "loop", "match", "return", "break", "continue", "let", "struct", "enum", "impl",
                                "trait", "mod", "use", "where"))
                .inside("token_repetition_pattern", in -> in
                        .keep(";", ".", ",", "::", ":", "fn", "->", "[", "{", "if", "else", "for", "while",
                                "loop", "match", "return", "break", "continue", "let", "struct", "enum", "impl",
                                "trait", "mod", "use", "where"));
    }
}
