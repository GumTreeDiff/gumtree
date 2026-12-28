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
import org.treesitter.TreeSitterPython;

@Register(id = "python-treesitter-ng", accept = "\\.py$", priority = Registry.Priority.MAXIMUM)
public final class PythonTreeSitterNgTreeGenerator extends AbstractTreeSitterNgGenerator {
    public static final TSLanguage PYTHON_TREE_SITTER_LANGUAGE = new TreeSitterPython();

    @Override
    protected TSLanguage getTreeSitterLanguage() {
        return PYTHON_TREE_SITTER_LANGUAGE;
    }

    @Override
    protected TreeSitterRules rules() {
        return new TreeSitterRules()
                .ignoreTokens("(", ")", "{", "}", "[", "]", ".", ":", ",", "def", "for", "in", "if", "with",
                        "return", "class", "while", "elif", "else", "try", "except", "finally", "pass", "break",
                        "continue", "import", "raise", "lambda", "assert", "del", "global", "nonlocal")
                .ignore("string_end")
                .flattenUnless("string", "interpolation")
                .flatten("string_content", "format_specifier", "import_prefix")
                .alias("comparison_operator_literal", "==", "<=", ">=", "!=", "<", ">", "<>", "is", "is not",
                        "not in")
                .alias("logical_operator_literal", "and", "or")
                .alias("assignment", "augmented_assignment")
                .alias("assignment_operator_literal", "=", "-=", "+=", "*=", "/=", "//=", "%=", "**=", "@=", "&=",
                        "|=", "^=", ">>=", "<<=")
                .inside("binary_operator", in -> in
                        .alias("arithmetic_operator_literal", "+", "-", "*", "/", "//", "%", "**", "@")
                        .alias("bitwise_operator_literal", "&", "|", "^", "<<", ">>"))
                .inside("unary_operator", in -> in.alias("unary_operator_literal", "+", "-", "~"))
                .inside("comparison_operator", in -> in.alias("comparison_operator_literal", "in"))
                .inside("slice", in -> in.keep(":"))
                .inside("default_parameter", in -> in.ignoreTokens("="))
                .inside("typed_default_parameter", in -> in.ignoreTokens("="))
                .inside("keyword_argument", in -> in.ignoreTokens("="))
                .inside("wildcard_import", in -> in.ignoreTokens("*"))
                .inside("import_from_statement", in -> in.ignoreTokens("from"))
                .inside("not_operator", in -> in.ignoreTokens("not"))
                .inside("list_splat", in -> in.ignoreTokens("*"))
                .inside("dictionary_splat", in -> in.ignoreTokens("**"))
                .inside("list_splat_pattern", in -> in.ignoreTokens("*"))
                .inside("dictionary_splat_pattern", in -> in.ignoreTokens("**"))
                .inside("await", in -> in.ignoreTokens("await"))
                .inside("decorator", in -> in.ignoreTokens("@"));
    }
}
