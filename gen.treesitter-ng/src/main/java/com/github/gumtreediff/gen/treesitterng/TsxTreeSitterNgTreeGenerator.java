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
import org.treesitter.TreeSitterTsx;

@Register(id = "tsx-treesitter-ng", accept = {"\\.tsx$"}, priority = Registry.Priority.MAXIMUM)
public final class TsxTreeSitterNgTreeGenerator extends AbstractTreeSitterNgGenerator {
    public static final TSLanguage TSX_TREE_SITTER_LANGUAGE = new TreeSitterTsx();

    @Override
    protected TSLanguage getTreeSitterLanguage() {
        return TSX_TREE_SITTER_LANGUAGE;
    }

    @Override
    protected TreeSitterRules rules() {
        return new TreeSitterRules()
                .ignoreTokens("(", ")", "{", "}", "[", "]", ",", ";", ":", ".", "...", "=>", "`", "${", "if",
                        "else", "for", "while", "do", "switch", "case", "break", "continue", "return", "throw",
                        "try", "catch", "finally", "function", "class", "extends", "new", "import", "from",
                        "export", "yield", "debugger", "with")
                .flatten("string", "regex")
                .flattenUnless("template_string", "template_substitution")
                .alias("assignment_expression", "augmented_assignment_expression")
                .inside("binary_expression", in -> in
                        .alias("binary_operator", "+", "-", "*", "/", "%", "||", "&&", "|", "^", "&", "==", "!=",
                                ">", ">=", "<=", "<", "<<", ">>", "**", "===", "!==", ">>>", "??", "instanceof",
                                "in"))
                .inside("unary_expression", in -> in
                        .alias("unary_operator", "!", "~", "-", "+", "typeof", "void", "delete"))
                .inside("assignment_expression", in -> in.alias("assignment_operator", "="))
                .inside("augmented_assignment_expression", in -> in
                        .alias("assignment_operator", "+=", "-=", "*=", "/=", "%=", "^=", "&=", "|=", ">>=",
                                ">>>=", "<<=", "**=", "&&=", "||=", "??="))
                .inside("update_expression", in -> in.alias("update_operator", "++", "--"))
                .inside("ternary_expression", in -> in.ignoreTokens("?"))
                .inside("await_expression", in -> in.ignoreTokens("await"))
                .inside("switch_default", in -> in.ignoreTokens("default"))
                .inside("variable_declaration", in -> in.ignoreTokens("var"))
                .inside("variable_declarator", in -> in.ignoreTokens("="))
                .inside("assignment_pattern", in -> in.ignoreTokens("="))
                .inside("array_pattern", in -> in.keep(","))
                .inside("public_field_definition", in -> in.ignoreTokens("="))
                .inside("lexical_declaration", in -> in.alias("declaration_kind", "const", "let"))
                .inside("type_alias_declaration", in -> in.ignoreTokens("type", "="))
                .inside("interface_declaration", in -> in.ignoreTokens("interface"))
                .inside("enum_declaration", in -> in.ignoreTokens("enum"))
                .inside("type_arguments", in -> in.ignoreTokens("<", ">"))
                .inside("type_parameters", in -> in.ignoreTokens("<", ">"))
                .inside("as_expression", in -> in.ignoreTokens("as"))
                .inside("union_type", in -> in.ignoreTokens("|"))
                .inside("intersection_type", in -> in.ignoreTokens("&"))
                .inside("conditional_type", in -> in.ignoreTokens("?"))
                .inside("implements_clause", in -> in.ignoreTokens("implements"))
                .inside("jsx_opening_element", in -> in.ignoreTokens("<", ">"))
                .inside("jsx_closing_element", in -> in.ignoreTokens("</", ">"))
                .inside("jsx_self_closing_element", in -> in.ignoreTokens("<", "/>"))
                .inside("jsx_attribute", in -> in.ignoreTokens("="));
    }
}
