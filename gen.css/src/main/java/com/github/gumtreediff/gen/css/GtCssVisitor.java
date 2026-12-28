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
 * Copyright 2016 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.gen.css;

import com.github.gumtreediff.io.LineReader;
import com.github.gumtreediff.tree.DefaultTree;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.tree.TypeSet;
import com.helger.css.CSSSourceLocation;
import com.helger.css.ICSSSourceLocationAware;
import com.helger.css.ICSSWriterSettings;
import com.helger.css.decl.*;
import com.helger.css.decl.visit.ICSSVisitor;
import com.helger.css.writer.CSSWriterSettings;
import jakarta.annotation.Nonnull;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converts a style sheet to a tree. The text before the block of an at-rule, such as {@code @media print}, is a
 * {@code Prelude}. The comments, the charset and the declarations that ph-css
 * does not understand are left out by ph-css, and read between the nodes.
 */
public class GtCssVisitor implements ICSSVisitor {
    private static final String COMMENT = "/\\*[\\s\\S]*?\\*/";
    private static final String STRING =
            "\"[^\"\\\\]*+(?:\\\\[\\s\\S][^\"\\\\]*+)*+\""
            + "|'[^'\\\\]*+(?:\\\\[\\s\\S][^'\\\\]*+)*+'";
    private static final Pattern LEFT_OUT = Pattern.compile(
            "(?<comment>" + COMMENT + ")|(?<charset>@charset\\s[^;]*;)|(?<skipped>[^\\s{};:,][^{};]*+)");
    /** The braces and semicolons, after skipping the comments, the strings and the addresses. */
    private static final Pattern DELIMITER = Pattern.compile(
            COMMENT + "|" + STRING + "|url\\([^)]*\\)|(?<delimiter>[{};])");

    private final TreeContext ctx = new TreeContext();
    private final ArrayDeque<Tree> trees = new ArrayDeque<>();
    private final LineReader lr;
    private final String source;
    private final ICSSWriterSettings settings = new CSSWriterSettings();

    public GtCssVisitor(CascadingStyleSheet sheet, LineReader lr, String source) {
        this.lr = lr;
        this.source = source;
        Tree root = createTree(sheet, Tree.NO_LABEL, 0, source.length());
        ctx.setRoot(root);
        trees.push(root);
    }

    public TreeContext getTreeContext() {
        return ctx;
    }

    private static Tree createTree(Object node, String label, int start, int end) {
        return createTree(node.getClass().getName(), label, start, end);
    }

    private static Tree createTree(String type, String label, int start, int end) {
        Tree tree = new DefaultTree(TypeSet.type(type), label);
        tree.setPos(start);
        tree.setLength(end - start);
        return tree;
    }

    private int start(ICSSSourceLocationAware node) {
        CSSSourceLocation location = node.getSourceLocation();
        return lr.offsetFor(location.getFirstTokenBeginLineNumber(), location.getFirstTokenBeginColumnNumber());
    }

    private int end(ICSSSourceLocationAware node) {
        CSSSourceLocation location = node.getSourceLocation();
        // The end column points to the last character.
        int end = lr.offsetFor(location.getLastTokenEndLineNumber(), location.getLastTokenEndColumnNumber() + 1);
        while (Character.isWhitespace(source.charAt(end - 1)))
            end--;
        return end;
    }

    private Tree add(ICSSSourceLocationAware node, String label) {
        Tree tree = createTree(node, label, start(node), end(node));
        trees.peek().addChild(tree);
        return tree;
    }

    private String text(int start, int end) {
        return source.substring(start, end).strip().replaceAll("\\s+", " ");
    }

    /** Opens an at-rule, and adds the text before its block. */
    private void openRule(Object rule, int start) {
        Matcher matcher = DELIMITER.matcher(source);
        int position = start;
        int preludeEnd = source.length();
        int depth = 0;
        while (matcher.find(position)) {
            position = matcher.end();
            String delimiter = matcher.group("delimiter");
            if (delimiter == null)
                continue;
            if (depth == 0 && preludeEnd == source.length())
                preludeEnd = matcher.start();
            if (delimiter.equals("{"))
                depth++;
            else if (delimiter.equals("}"))
                depth--;
            if (depth <= 0)
                break;
        }
        while (Character.isWhitespace(source.charAt(preludeEnd - 1)))
            preludeEnd--;
        Tree tree = createTree(rule, Tree.NO_LABEL, start, position);
        tree.addChild(createTree("Prelude", text(start, preludeEnd), start, preludeEnd));
        trees.peek().addChild(tree);
        trees.push(tree);
    }

    private void closeRule() {
        trees.pop();
    }

    @Override
    public void begin() {}

    @Override
    public void end() {
        complete(ctx.getRoot());
    }

    /** Sorts the children by position, and adds what is left out between them. */
    private void complete(Tree tree) {
        List<Tree> sorted = new ArrayList<>(tree.getChildren());
        sorted.sort(Comparator.comparingInt(Tree::getPos));
        List<Tree> children = new ArrayList<>();
        int position = tree.getPos();
        for (Tree child : sorted) {
            addLeftOut(children, position, child.getPos());
            children.add(child);
            if (!child.isLeaf())
                complete(child);
            position = child.getEndPos();
        }
        addLeftOut(children, position, tree.getEndPos());
        tree.setChildren(children);
    }

    private void addLeftOut(List<Tree> children, int start, int end) {
        if (start >= end)
            return;
        Matcher matcher = LEFT_OUT.matcher(source).region(start, end);
        while (matcher.find()) {
            String type = matcher.group("comment") != null ? "Comment"
                    : matcher.group("charset") != null ? "Charset" : "SkippedCode";
            String text = matcher.group().stripTrailing();
            children.add(createTree(type, text, matcher.start(), matcher.start() + text.length()));
        }
    }

    @Override
    public void onImport(@Nonnull CSSImportRule rule) {
        add(rule, rule.getAsCSSString(settings, 0));
    }

    @Override
    public void onNamespace(@Nonnull CSSNamespaceRule rule) {
        add(rule, text(start(rule), end(rule)));
    }

    @Override
    public void onUnknownRule(@Nonnull CSSUnknownRule rule) {
        add(rule, text(start(rule), end(rule)));
    }

    @Override
    public void onDeclaration(@Nonnull CSSDeclaration declaration) {
        Tree tree = add(declaration, Tree.NO_LABEL);
        String property = declaration.getProperty();
        tree.addChild(createTree("Property", property, tree.getPos(), tree.getPos() + property.length()));
        CSSExpression expression = declaration.getExpression();
        String label = expression.getAsCSSString(settings, 0);
        if (declaration.isImportant())
            label += " !important";
        tree.addChild(createTree(expression, label, start(expression),
                declaration.isImportant() ? tree.getEndPos() : end(expression)));
    }

    @Override
    public void onPropertyRuleDeclaration(@Nonnull CSSPropertyRuleDeclaration declaration) {
        add(declaration, text(start(declaration), end(declaration)));
    }

    @Override
    public void onBeginStyleRule(@Nonnull CSSStyleRule rule) {
        trees.push(add(rule, Tree.NO_LABEL));
    }

    @Override
    public void onStyleRuleSelector(@Nonnull CSSSelector selector) {
        add(selector, selector.getAsCSSString(settings, 0));
    }

    @Override
    public void onEndStyleRule(@Nonnull CSSStyleRule rule) {
        closeRule();
    }

    @Override
    public void onBeginNestedDeclarations(@Nonnull CSSNestedDeclarations declarations) {}

    @Override
    public void onEndNestedDeclarations(@Nonnull CSSNestedDeclarations declarations) {}

    @Override
    public void onBeginPageMarginBlock(@Nonnull CSSPageMarginBlock block) {
        // ph-css does not give its position
        openRule(block, source.indexOf('@', trees.peek().getChildren().getLast().getEndPos()));
    }

    @Override
    public void onEndPageMarginBlock(@Nonnull CSSPageMarginBlock block) {
        closeRule();
    }

    @Override
    public void onBeginPageRule(@Nonnull CSSPageRule rule) {
        openRule(rule, start(rule));
    }

    @Override
    public void onEndPageRule(@Nonnull CSSPageRule rule) {
        closeRule();
    }

    @Override
    public void onBeginFontFaceRule(@Nonnull CSSFontFaceRule rule) {
        openRule(rule, start(rule));
    }

    @Override
    public void onEndFontFaceRule(@Nonnull CSSFontFaceRule rule) {
        closeRule();
    }

    @Override
    public void onBeginMediaRule(@Nonnull CSSMediaRule rule) {
        openRule(rule, start(rule));
    }

    @Override
    public void onEndMediaRule(@Nonnull CSSMediaRule rule) {
        closeRule();
    }

    @Override
    public void onBeginKeyframesRule(@Nonnull CSSKeyframesRule rule) {
        openRule(rule, start(rule));
    }

    @Override
    public void onEndKeyframesRule(@Nonnull CSSKeyframesRule rule) {
        closeRule();
    }

    @Override
    public void onBeginKeyframesBlock(@Nonnull CSSKeyframesBlock block) {
        openRule(block, start(block));
    }

    @Override
    public void onEndKeyframesBlock(@Nonnull CSSKeyframesBlock block) {
        closeRule();
    }

    @Override
    public void onBeginViewportRule(@Nonnull CSSViewportRule rule) {
        openRule(rule, start(rule));
    }

    @Override
    public void onEndViewportRule(@Nonnull CSSViewportRule rule) {
        closeRule();
    }

    @Override
    public void onBeginSupportsRule(@Nonnull CSSSupportsRule rule) {
        openRule(rule, start(rule));
    }

    @Override
    public void onEndSupportsRule(@Nonnull CSSSupportsRule rule) {
        closeRule();
    }

    @Override
    public void onBeginLayerRule(@Nonnull CSSLayerRule rule) {
        openRule(rule, start(rule));
    }

    @Override
    public void onEndLayerRule(@Nonnull CSSLayerRule rule) {
        closeRule();
    }

    @Override
    public void onBeginPropertyRule(@Nonnull CSSPropertyRule rule) {
        openRule(rule, start(rule));
    }

    @Override
    public void onEndPropertyRule(@Nonnull CSSPropertyRule rule) {
        closeRule();
    }
}
