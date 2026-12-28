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
import org.treesitter.TreeSitterKotlin;

@Register(id = "kotlin-treesitter-ng", accept = "\\.kt$", priority = Registry.Priority.HIGH)
public final class KotlinTreeSitterNgTreeGenerator extends AbstractTreeSitterNgGenerator {
    public static final TSLanguage KOTLIN_TREE_SITTER_LANGUAGE = new TreeSitterKotlin();

    @Override
    protected TSLanguage getTreeSitterLanguage() {
        return KOTLIN_TREE_SITTER_LANGUAGE;
    }

    @Override
    protected TreeSitterRules rules() {
        return new TreeSitterRules()
                .ignoreTokens(";", ".", ")", "(", ":", ",", "}", "{", "$", "if", "for", "try", "catch", "finally",
                        "else", "while", "do", "when", "import", "[", "]", "${", "package")
                .flatten("character_literal")
                .flattenUnless("string_literal", "interpolated_identifier", "interpolated_expression")
                .alias("type_keyword", "class", "interface", "object")
                .alias("type_body", "class_body", "enum_class_body")
                .alias("jump_keyword", "return", "throw", "break", "continue")
                .alias("visibility_modifier", "public", "protected", "private", "internal")
                .alias("class_modifier", "sealed", "data", "inner", "enum", "annotation")
                .alias("function_modifier", "tailrec", "operator", "inline", "infix", "suspend", "external")
                .alias("inherit_modifier", "open", "abstract", "final")
                .alias("member_modifier", "override", "lateinit")
                .alias("parameter_modifier", "vararg", "noinline", "crossinline")
                .alias("platform_modifier", "expect", "actual")
                .alias("function_keyword", "fun")
                .alias("delegate_keyword", "by")
                .alias("initializer_keyword", "init")
                .alias("typealias_keyword", "typealias")
                .alias("super_expression_keyword", "super")
                .alias("constructor_keyword", "constructor")
                .alias("dynamic_keyword", "dynamic")
                .alias("comparison_operator", ">=", "!=", "==", "===", "!==")
                .alias("logical_operator", "&&", "||")
                .alias("increment_operator", "++", "--")
                .alias("bitwise_operator", "&")
                .alias("affectation_operator", "+=", "-=", "*=", "/=", "%=", "=")
                .alias("arithmetic_operator", "-", "+", "/", "*", "%")
                .alias("property_declaration_keyword", "val", "var")
                .alias("range_creation_operator", "..")
                .alias("non-null_assertion_operator", "!!")
                .alias("null_safe_call_operator", "?.")
                .alias("type_conversion_or_type_alias_keyword", "as")
                .alias("null_safe_type_conversion_keyword", "as?")
                .alias("type_check_operator", "is", "!is")
                .alias("reference_extraction_operator", "::")
                .alias("elvis_operator", "?:")
                .alias("arrow", "->")
                .alias("at", "@")
                .inside("navigation_suffix", in -> in.alias("access_operator", ".", "?.", "::"))
                .inside("setter", in -> in.ignoreTokens("set"))
                .inside("getter", in -> in.ignoreTokens("get"))
                .inside("type_arguments", in -> in.ignoreTokens("<", ">"))
                .inside("type_parameters", in -> in.ignoreTokens("<", ">"))
                .inside("comparison_expression", in -> in.alias("comparison_operator", "<", ">"))
                .inside("variance_modifier", in -> in
                        .alias("inverter_keyword", "in")
                        .alias("covariance_keyword", "out"))
                .inside("check_expression", in -> in
                        .alias("collection_contains", "in")
                        .alias("collection_not_contains", "!in"))
                .inside("range_test", in -> in
                        .alias("collection_contains", "in")
                        .alias("collection_not_contains", "!in"))
                .inside("for_statement", in -> in.alias("collection_iterated", "in"));
    }
}
