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

package com.github.gumtreediff.gen.groovy;

import com.github.gumtreediff.tree.DefaultTree;
import com.github.gumtreediff.tree.Tree;
import groovyjarjarantlr4.v4.runtime.CharStreams;
import groovyjarjarantlr4.v4.runtime.Token;
import org.apache.groovy.parser.antlr4.GroovyLangLexer;

import java.util.ArrayList;
import java.util.List;

import static com.github.gumtreediff.tree.TypeSet.type;

/**
 * Adds the comments to the tree of a Groovy file, as its AST does not have them. They are given by the lexer of
 * Groovy, which tells them from the strings that contain {@code //}, such as the addresses.
 */
final class GroovyComments {
    private GroovyComments() {}

    static void add(Tree root, String text) {
        List<Tree> comments = find(text);
        if (!comments.isEmpty())
            add(root, comments);
    }

    private static List<Tree> find(String text) {
        List<Tree> comments = new ArrayList<>();
        if (text.startsWith("#!"))
            comments.add(comment(text, 0, text.lines().findFirst().orElseThrow().length()));
        GroovyLangLexer lexer = new GroovyLangLexer(CharStreams.fromString(text));
        int codePoint = 0;
        int offset = 0;
        for (Token token = lexer.nextToken(); token.getType() != Token.EOF; token = lexer.nextToken()) {
            // the comments are a kind of newline for Groovy
            if (token.getType() != GroovyLangLexer.NL || !token.getText().startsWith("/"))
                continue;
            // the lexer counts code points
            offset = text.offsetByCodePoints(offset, token.getStartIndex() - codePoint);
            codePoint = token.getStartIndex();
            comments.add(comment(text, offset, offset + token.getText().length()));
        }
        return comments;
    }

    private static Tree comment(String text, int start, int end) {
        Tree comment = new DefaultTree(type("Comment"), text.substring(start, end));
        comment.setPos(start);
        comment.setLength(end - start);
        return comment;
    }

    /** Adds each comment to the deepest node around it. The children and the comments are sorted by position. */
    private static void add(Tree tree, List<Tree> comments) {
        List<Tree> children = new ArrayList<>();
        int next = 0;
        for (Tree child : tree.getChildren()) {
            while (next < comments.size() && comments.get(next).getPos() < child.getPos())
                children.add(comments.get(next++));
            int first = next;
            while (next < comments.size() && comments.get(next).getEndPos() <= child.getEndPos())
                next++;
            // the label of a leaf already has the comments inside it
            if (first < next && !child.hasLabel())
                add(child, comments.subList(first, next));
            children.add(child);
        }
        children.addAll(comments.subList(next, comments.size()));
        tree.setChildren(children);
    }
}
