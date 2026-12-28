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
 * along with GumTree. If not, see <http://www.gnu.org/licenses/>.
 *
 * Copyright 2022 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.gen.treesitterng;

import com.github.gumtreediff.gen.Register;
import com.github.gumtreediff.utils.Registry;
import org.treesitter.TSLanguage;
import org.treesitter.TreeSitterCSharp;

@Register(id = "cs-treesitter-ng", accept = "\\.cs$", priority = Registry.Priority.HIGH)
public class CSharpTreeSitterNgTreeGenerator extends AbstractTreeSitterNgGenerator {
    private static final TSLanguage CSHARP_TREE_SITTER_LANGUAGE = new TreeSitterCSharp();

    @Override
    protected TSLanguage getTreeSitterLanguage() {
        return CSHARP_TREE_SITTER_LANGUAGE;
    }

    @Override
    protected TreeSitterRules rules() {
        return new TreeSitterRules()
                .ignoreTokens("(", ")", "{", "}", "[", "]", ",", ";", ":", ".", "=>", "if", "else", "for",
                        "foreach", "while", "do", "switch", "case", "break", "continue", "return", "throw", "try",
                        "catch", "finally", "new", "class", "struct", "interface", "enum", "namespace", "yield",
                        "typeof")
                .flatten("string_literal", "character_literal", "interpolation_format_clause")
                .flattenUnless("interpolated_string_expression", "interpolation")
                .inside("binary_expression", in -> in
                        .alias("binary_operator", "+", "-", "*", "/", "%", "||", "&&", "|", "^", "&", "==", "!=",
                                ">", ">=", "<=", "<", "<<", ">>", "??"))
                .inside("prefix_unary_expression", in -> in
                        .alias("unary_operator", "!", "~", "-", "+", "++", "--", "&", "*", "^"))
                .inside("postfix_unary_expression", in -> in.alias("unary_operator", "++", "--", "!"))
                .inside("assignment_expression", in -> in
                        .alias("assignment_operator", "=", "*=", "/=", "%=", "+=", "-=", "<<=", ">>=", "&=", "^=",
                                "|=", "??=", ">>>="))
                .inside("conditional_expression", in -> in.ignoreTokens("?"))
                .inside("variable_declarator", in -> in.ignoreTokens("="))
                .inside("type_argument_list", in -> in.ignoreTokens("<", ">"))
                .inside("type_parameter_list", in -> in.ignoreTokens("<", ">"))
                .inside("await_expression", in -> in.ignoreTokens("await"))
                .inside("using_directive", in -> in.ignoreTokens("using"))
                .inside("for_statement", in -> in.keep(";"))
                .inside("type_parameter_constraint", in -> in.keep("class", "struct"))
                .inside("array_rank_specifier", in -> in.keep(","))
                .inside("record_declaration", in -> in.keep("struct"));
    }
}
