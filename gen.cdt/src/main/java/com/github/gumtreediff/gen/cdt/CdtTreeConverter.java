/*
 * This file is part of GumTree.
 *
 * GumTree is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with GumTree.  If not, see <http://www.gnu.org/licenses/>.
 *
 * Copyright 2026 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */
package com.github.gumtreediff.gen.cdt;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.tree.TypeSet;
import org.eclipse.cdt.core.dom.ast.IASTBinaryExpression;
import org.eclipse.cdt.core.dom.ast.IASTEnumerationSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTFieldReference;
import org.eclipse.cdt.core.dom.ast.IASTFileLocation;
import org.eclipse.cdt.core.dom.ast.IASTForStatement;
import org.eclipse.cdt.core.dom.ast.IASTNode;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorElifStatement;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorElseStatement;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorEndifStatement;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorIfStatement;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorIfdefStatement;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorIfndefStatement;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorMacroExpansion;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorStatement;
import org.eclipse.cdt.core.dom.ast.IASTTranslationUnit;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTDeleteExpression;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTLambdaExpression;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTQualifiedName;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converts the AST of Eclipse CDT. This AST keeps the operators and most of the keywords as properties of the nodes,
 * and leaves out the comments, the directives and the code that the preprocessor skips. They are found in the source,
 * between the children of the nodes, and added as leaves unless they only repeat the type of their parent. A macro
 * call is a leaf: CDT replaces it by nodes that are not in the source, all at the position of the call.
 */
final class CdtTreeConverter {
    // each repeated group starts with a rare character, as Java uses the stack for each repetition
    private static final Pattern TOKEN = Pattern.compile(
            "(?<comment>//[^\\r\\n\\\\]*+(?:\\\\(?:\\R|.)[^\\r\\n\\\\]*+)*+|/\\*[\\s\\S]*?\\*/)"
            + "|(?<directive>(?<=^|\\n|\\r)[ \\t]*#[^\\r\\n\\\\/]*+"
            + "(?:(?://.*|/\\*[\\s\\S]*?\\*/|/|\\\\(?:\\R|.))[^\\r\\n\\\\/]*+)*+)"
            + "|(?<literal>\"[^\"\\\\]*+(?:\\\\[\\s\\S][^\"\\\\]*+)*+\"|'[^'\\\\]*+(?:\\\\[\\s\\S][^'\\\\]*+)*+'"
            + "|\\.?\\d(?:[eEpP][+-]|[\\w.'])*+)"
            + "|(?<word>[\\p{L}_$][\\w$]*+)"
            + "|(?<operator><=>|<<=|>>=|->\\*|\\.\\.\\.|->|\\.\\*|::|\\+\\+|--|&&|\\|\\||<<|>>"
            + "|[-+*/%&|^<>=!]=|\\S)");

    /** What the types of the nodes already say. */
    private static final Set<String> REPEATED = Set.of("(", ")", "{", "}", "[", "]", ",", ";", ":", "?", "=", "<", ">",
            ">>", ".", "return", "if", "else", "while", "for", "do", "switch", "case", "goto", "try", "catch", "new",
            "template", "namespace", "using");

    private final TreeContext context = new TreeContext();
    private final String source;
    /** The ends of the parts of the source that the preprocessor skips, by start. */
    private final Map<Integer, Integer> skipped = new HashMap<>();
    /** The ends of the macro calls, by start. */
    private final Map<Integer, Integer> macroCalls = new HashMap<>();

    CdtTreeConverter(String source) {
        this.source = source;
    }

    TreeContext convert(IASTTranslationUnit unit) {
        findSkippedCode(unit);
        for (IASTPreprocessorMacroExpansion call : unit.getMacroExpansions()) {
            IASTFileLocation location = call.getFileLocation();
            if (location != null)
                macroCalls.put(location.getNodeOffset(), location.getNodeOffset() + location.getNodeLength());
        }
        Tree root = createTree(unit, 0, source.length());
        context.setRoot(root);
        return context;
    }

    private void findSkippedCode(IASTTranslationUnit unit) {
        Deque<Integer> branches = new ArrayDeque<>();
        for (IASTPreprocessorStatement s : unit.getAllPreprocessorStatements()) {
            IASTFileLocation location = s.getFileLocation();
            if (location == null)
                continue;
            boolean closes = s instanceof IASTPreprocessorElifStatement || s instanceof IASTPreprocessorElseStatement
                    || s instanceof IASTPreprocessorEndifStatement;
            if (closes && !branches.isEmpty()) {
                int start = branches.pop();
                if (start != -1)
                    skipped.put(start, lineStart(location.getNodeOffset()));
            }
            Boolean taken = isTaken(s);
            if (taken != null)
                branches.push(taken ? -1 : directiveEnd(location.getNodeOffset()));
        }
    }

    /** Whether the code after a directive is read, or null if the directive does not decide it. */
    private static Boolean isTaken(IASTPreprocessorStatement s) {
        return switch (s) {
            case IASTPreprocessorIfStatement i -> i.taken();
            case IASTPreprocessorIfdefStatement i -> i.taken();
            case IASTPreprocessorIfndefStatement i -> i.taken();
            case IASTPreprocessorElifStatement e -> e.taken();
            case IASTPreprocessorElseStatement e -> e.taken();
            default -> null;
        };
    }

    private int lineStart(int offset) {
        while (offset > 0 && source.charAt(offset - 1) != '\n' && source.charAt(offset - 1) != '\r')
            offset--;
        return offset;
    }

    private int directiveEnd(int offset) {
        Matcher token = TOKEN.matcher(source).useTransparentBounds(true).region(lineStart(offset), source.length());
        return token.find() ? token.end() : offset;
    }

    private Tree createTree(IASTNode node, int start, int end) {
        List<Tree> children = new ArrayList<>();
        Set<Integer> calls = new HashSet<>();
        for (IASTNode child : node.getChildren()) {
            IASTFileLocation location = child.getFileLocation();
            // the names of the unnamed parameters, for instance, are not in the source
            if (location == null || location.getNodeLength() == 0)
                continue;
            int childStart = location.getNodeOffset();
            int childEnd = childStart + location.getNodeLength();
            if (!Integer.valueOf(childEnd).equals(macroCalls.get(childStart)))
                children.add(createTree(child, childStart, childEnd));
            else if (calls.add(childStart))
                children.add(createTree("MacroCall", source.substring(childStart, childEnd), childStart, childEnd));
        }
        // the longest first, as it contains the others that start at the same place
        children.sort(Comparator.comparingInt(Tree::getPos).thenComparing(Tree::getLength, Comparator.reverseOrder()));

        String label = children.isEmpty() ? node.getRawSignature() : "";
        Tree tree = createTree(node.getClass().getSimpleName(), label == null ? "" : label, start, end);
        if (children.isEmpty() && !(node instanceof IASTTranslationUnit))
            return tree;
        int position = start;
        for (Tree child : children) {
            // already in the previous child: a macro call that starts it, or a problem reported on its last token
            if (child.getEndPos() <= position)
                continue;
            addTokens(tree, node, position, child.getPos());
            tree.addChild(child);
            position = Math.max(position, child.getEndPos());
        }
        addTokens(tree, node, position, end);
        if (!tree.isLeaf())
            tree.setLabel("");
        return tree;
    }

    private Tree createTree(String type, String label, int start, int end) {
        Tree tree = context.createTree(TypeSet.type(type), label);
        tree.setPos(start);
        tree.setLength(end - start);
        return tree;
    }

    /** Adds the tokens found between two offsets, where there is no child. */
    private void addTokens(Tree tree, IASTNode node, int start, int end) {
        if (start >= end)
            return;
        Matcher token = TOKEN.matcher(source).useTransparentBounds(true);
        int position = start;
        while (position < end) {
            Integer skippedEnd = skipped.get(position);
            if (skippedEnd != null) {
                addLeaf(tree, "SkippedCode", position, Math.min(skippedEnd, end));
                position = Math.max(skippedEnd, position + 1);
                continue;
            }
            token.region(position, end);
            if (!token.find())
                return;
            position = token.end();
            String text = token.group();
            if (token.group("comment") != null)
                addLeaf(tree, "Comment", token.start(), position);
            else if (token.group("directive") != null)
                addLeaf(tree, "Directive", token.start(), position);
            else if (token.group("literal") != null)
                addLeaf(tree, "Literal", token.start(), position);
            else if (!isRepeated(text, node, tree.isLeaf()))
                addLeaf(tree, token.group("word") != null ? "Keyword" : "Operator", token.start(), position);
        }
    }

    private static boolean isRepeated(String token, IASTNode node, boolean first) {
        if (node instanceof IASTBinaryExpression)
            return false;
        return switch (token) {
            case "." -> !(node instanceof IASTFieldReference);
            case ";" -> !(node instanceof IASTForStatement);
            case "[" -> !(node instanceof ICPPASTDeleteExpression);
            case "=" -> !(node instanceof ICPPASTLambdaExpression);
            // a name starting with :: is global
            case "::" -> node instanceof ICPPASTQualifiedName && !first;
            case "enum" -> node instanceof IASTEnumerationSpecifier;
            default -> REPEATED.contains(token);
        };
    }

    /** Adds a leaf for a part of the source, without the blanks around it. */
    private void addLeaf(Tree parent, String type, int start, int end) {
        while (start < end && Character.isWhitespace(source.charAt(start)))
            start++;
        while (start < end && Character.isWhitespace(source.charAt(end - 1)))
            end--;
        if (start < end)
            parent.addChild(createTree(type, source.substring(start, end), start, end));
    }
}
