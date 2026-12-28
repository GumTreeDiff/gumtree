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
import org.treesitter.TreeSitterCpp;

@Register(id = "cpp-treesitter-ng", accept = "\\.(C|CC|cpp|cc|cxx|H|h|hh|hpp|hxx)$")
public final class CppTreeSitterNgTreeGenerator extends AbstractTreeSitterNgGenerator {
    private static final TSLanguage CPP_TREE_SITTER_LANGUAGE = new TreeSitterCpp();

    @Override
    protected TSLanguage getTreeSitterLanguage() {
        return CPP_TREE_SITTER_LANGUAGE;
    }

    @Override
    protected TreeSitterRules rules() {
        return new TreeSitterRules()
                .ignoreTokens("(", ")", "{", "}", "[", "]", ",", ";", ":", "::", "if", "else", "for", "while",
                        "do", "switch", "case", "break", "continue", "return", "goto", "struct", "union", "enum",
                        "typedef", "sizeof", "template", "using", "namespace", "throw", "try", "catch", "new",
                        "#include", "#define", "#if", "#endif", "#else", "#elif")
                .flatten("string_literal", "char_literal", "raw_string_literal")
                .inside("binary_expression", in -> in
                        .alias("binary_operator", "+", "-", "*", "/", "%", "||", "&&", "|", "^", "&", "==", "!=",
                                ">", ">=", "<=", "<", "<<", ">>", "<=>"))
                .inside("unary_expression", in -> in.alias("unary_operator", "!", "~", "-", "+"))
                .inside("pointer_expression", in -> in.alias("unary_operator", "*", "&"))
                .inside("assignment_expression", in -> in
                        .alias("assignment_operator", "=", "*=", "/=", "%=", "+=", "-=", "<<=", ">>=", "&=", "^=",
                                "|="))
                .inside("update_expression", in -> in.alias("update_operator", "--", "++"))
                .inside("field_expression", in -> in.alias("access_operator", ".", "->", ".*"))
                .inside("field_designator", in -> in.ignoreTokens("."))
                .inside("initializer_pair", in -> in.ignoreTokens("="))
                .inside("pointer_declarator", in -> in.ignoreTokens("*"))
                .inside("abstract_pointer_declarator", in -> in.ignoreTokens("*"))
                .inside("conditional_expression", in -> in.ignoreTokens("?"))
                .inside("template_argument_list", in -> in.ignoreTokens("<", ">"))
                .inside("template_parameter_list", in -> in.ignoreTokens("<", ">"))
                .inside("using_declaration", in -> in.keep("enum", "namespace"))
                .inside("array_declarator", in -> in.keep("["))
                .inside("for_statement", in -> in.keep(";"));
    }
}
