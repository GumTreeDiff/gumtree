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
import org.treesitter.TreeSitterPhp;

@Register(id = "php-treesitter-ng", accept = "\\.php$", priority = Registry.Priority.MAXIMUM)
public final class PhpTreeSitterNgTreeGenerator extends AbstractTreeSitterNgGenerator {
    public static final TSLanguage PHP_TREE_SITTER_LANGUAGE = new TreeSitterPhp();

    @Override
    protected TSLanguage getTreeSitterLanguage() {
        return PHP_TREE_SITTER_LANGUAGE;
    }

    @Override
    protected TreeSitterRules rules() {
        return new TreeSitterRules()
                .ignoreTokens("(", ")", "{", "}", ",", ";", ":", "]", "->", "::", "=>", "$", "if", "else",
                        "elseif", "for", "foreach", "while", "do", "switch", "case", "break", "continue",
                        "return", "throw", "try", "catch", "finally", "new", "function", "class", "interface",
                        "extends", "as", "echo", "default", "namespace")
                .flatten("string")
                .flattenUnless("encapsed_string", "variable_name", "dynamic_variable_name",
                        "member_access_expression", "nullsafe_member_access_expression", "subscript_expression",
                        "function_call_expression", "member_call_expression", "nullsafe_member_call_expression",
                        "scoped_call_expression", "scoped_property_access_expression")
                .alias("assignment_expression", "augmented_assignment_expression")
                .inside("binary_expression", in -> in
                        .alias("binary_operator", "+", "-", "*", "/", "%", "||", "&&", "|", "^", "&", "==", "!=",
                                ">", ">=", "<=", "<", "<<", ">>", ".", "**", "===", "!==", "<>", "<=>", "??",
                                "and", "or", "xor", "instanceof"))
                .inside("unary_op_expression", in -> in.alias("unary_operator", "+", "-", "~", "!"))
                .inside("assignment_expression", in -> in.alias("assignment_operator", "="))
                .inside("augmented_assignment_expression", in -> in
                        .alias("assignment_operator", "**=", "*=", "/=", "%=", "+=", "-=", ".=", "<<=", ">>=",
                                "&=", "^=", "|=", "??="))
                .inside("update_expression", in -> in.alias("update_operator", "++", "--"))
                .inside("conditional_expression", in -> in.ignoreTokens("?"))
                .inside("property_element", in -> in.ignoreTokens("="))
                .inside("array_creation_expression", in -> in.ignoreTokens("["))
                .inside("subscript_expression", in -> in.ignoreTokens("["))
                .inside("for_statement", in -> in.keep(";"))
                .inside("namespace_use_declaration", in -> in.keep("function"))
                .inside("namespace_use_clause", in -> in.keep("function"))
                .inside("list_literal", in -> in.keep(","));
    }
}
