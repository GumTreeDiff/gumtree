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
import org.treesitter.TreeSitterRuby;

@Register(id = "ruby-treesitter-ng", accept = "\\.rb$", priority = Registry.Priority.HIGH)
public final class RubyTreeSitterNgTreeGenerator extends AbstractTreeSitterNgGenerator {
    public static final TSLanguage RUBY_TREE_SITTER_LANGUAGE = new TreeSitterRuby();

    @Override
    protected TSLanguage getTreeSitterLanguage() {
        return RUBY_TREE_SITTER_LANGUAGE;
    }

    @Override
    protected TreeSitterRules rules() {
        return new TreeSitterRules()
                .ignoreTokens("(", ")", "[", "]", "{", "}", ",", ";", "def", "end", "if", "elsif", "else",
                        "unless", "while", "until", "for", "case", "when", "class", "module", "begin", "rescue",
                        "ensure", "return", "break", "next", "yield", "then", "do", "=>", "?", ":", "->", "|",
                        "\"", "`", "alias", "in")
                .flattenUnless("string", "interpolation")
                .flattenUnless("regex", "interpolation")
                .flattenUnless("delimited_symbol", "interpolation")
                .flattenUnless("subshell", "interpolation")
                .flattenUnless("heredoc_body", "interpolation")
                .alias("assignment", "operator_assignment")
                .inside("binary", in -> in
                        .alias("binary_operator", "+", "-", "*", "/", "%", "**", "||", "&&", "|", "^", "&", "==",
                                "!=", ">", ">=", "<=", "<", "<<", ">>", "===", "=~", "!~", "<=>", "and", "or"))
                .inside("unary", in -> in.alias("unary_operator", "!", "~", "-", "+", "not", "defined?"))
                .inside("operator_assignment", in -> in
                        .alias("assignment_operator", "+=", "-=", "*=", "**=", "/=", "||=", "|=", "&&=", "&=",
                                "%=", ">>=", "<<=", "^="))
                .inside("assignment", in -> in.alias("assignment_operator", "="))
                .inside("call", in -> in.alias("call_operator", ".", "&.", "::"))
                .inside("scope_resolution", in -> in.ignoreTokens("::"))
                .inside("singleton_method", in -> in.ignoreTokens("."))
                .inside("superclass", in -> in.ignoreTokens("<"))
                .inside("optional_parameter", in -> in.ignoreTokens("="))
                .inside("splat_argument", in -> in.ignoreTokens("*"))
                .inside("splat_parameter", in -> in.ignoreTokens("*"))
                .inside("hash_splat_argument", in -> in.ignoreTokens("**"))
                .inside("hash_splat_parameter", in -> in.ignoreTokens("**"))
                .inside("block_argument", in -> in.ignoreTokens("&"))
                .inside("block_parameter", in -> in.ignoreTokens("&"))
                .inside("singleton_class", in -> in.ignoreTokens("<<"))
                .inside("interpolation", in -> in.ignoreTokens("#{"));
    }
}
