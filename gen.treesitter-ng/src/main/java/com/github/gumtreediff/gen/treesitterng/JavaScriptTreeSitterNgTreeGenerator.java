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
import org.treesitter.TreeSitterJavascript;

@Register(id = "js-treesitter-ng", accept = "\\.(js|jsx|mjs|cjs)$", priority = Registry.Priority.HIGH)
public final class JavaScriptTreeSitterNgTreeGenerator extends AbstractTreeSitterNgGenerator {
    public static final TSLanguage JAVASCRIPT_TREE_SITTER_LANGUAGE = new TreeSitterJavascript();

    @Override
    protected TSLanguage getTreeSitterLanguage() {
        return JAVASCRIPT_TREE_SITTER_LANGUAGE;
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
                .inside("field_definition", in -> in.ignoreTokens("="))
                .inside("lexical_declaration", in -> in.alias("declaration_kind", "const", "let"))
                .inside("jsx_opening_element", in -> in.ignoreTokens("<", ">"))
                .inside("jsx_closing_element", in -> in.ignoreTokens("</", ">"))
                .inside("jsx_self_closing_element", in -> in.ignoreTokens("<", "/>"))
                .inside("jsx_attribute", in -> in.ignoreTokens("="));
    }
}
