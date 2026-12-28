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
import org.treesitter.TreeSitterJava;

@Register(id = "java-treesitter-ng", accept = "\\.java$", priority = Registry.Priority.HIGH)
public final class JavaTreeSitterNgTreeGenerator extends AbstractTreeSitterNgGenerator {
    public static final TSLanguage JAVA_TREE_SITTER_LANGUAGE = new TreeSitterJava();

    @Override
    protected TSLanguage getTreeSitterLanguage() {
        return JAVA_TREE_SITTER_LANGUAGE;
    }

    @Override
    protected TreeSitterRules rules() {
        return new TreeSitterRules()
                .ignoreTokens(";", ".", ",", "{", "}", "(", ")", "[", "]", "import", "return", "for", "if",
                        "else", "while", "break", "yield", "do", "throw", "new", "package", "continue", "switch",
                        "case", "try", "catch", "finally", "throws", "extends", "implements", "assert", "->")
                .flatten("scoped_identifier", "integral_type", "floating_point_type", "array_type",
                        "generic_type", "scoped_type_identifier", "type_parameter", "string_literal",
                        "dimensions")
                .alias("affectation_operator", "+=", "-=", "*=", "/=", "=", "|=", "&=", "^=", "%=", "<<=", ">>=",
                        ">>>=")
                .alias("arithmetic_operator", "-", "+", "/", "*", "%")
                .alias("comparison_operator", "==", "<=", ">=", "!=")
                .alias("logical_operator", "&&", "||")
                .alias("increment_operator", "++", "--")
                .alias("bitwise_operator", "&", "|", "^", "<<", ">>", ">>>")
                .alias("identifier", "scoped_identifier")
                .alias("visibility", "public", "protected", "private")
                .alias("type_declaration", "class_declaration", "interface_declaration", "enum_declaration")
                .alias("type", "integral_type", "floating_point_type", "type_identifier", "array_type",
                        "generic_type", "void_type", "boolean_type", "scoped_type_identifier")
                .alias("for_statement", "enhanced_for_statement")
                .alias("type_keyword", "class", "interface", "enum")
                .alias("type_body", "class_body", "interface_body", "enum_body")
                .inside("type_parameters", in -> in.ignoreTokens("<", ">"))
                .inside("type_arguments", in -> in.ignoreTokens("<", ">"))
                .inside("binary_expression", in -> in.alias("comparison_operator", "<", ">"))
                .inside("enhanced_for_statement", in -> in.alias("for_iterated", ":"))
                .inside("ternary_expression", in -> in.ignoreTokens("?", ":"))
                .inside("instanceof_expression", in -> in.ignoreTokens("instanceof"))
                .inside("variable_declarator", in -> in.ignoreTokens("="))
                .inside("element_value_pair", in -> in.ignoreTokens("="))
                .inside("marker_annotation", in -> in.ignoreTokens("@"))
                .inside("annotation", in -> in.ignoreTokens("@"))
                .inside("switch_block_statement_group", in -> in.ignoreTokens(":"))
                .inside("for_statement", in -> in.keep(";"));
    }
}
