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

import com.github.gumtreediff.gen.TreeGenerator;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.tree.TypeSet;
import org.treesitter.*;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Converts a tree-sitter tree into a GumTree tree in a single tree cursor traversal.
 * Positions and lengths are UTF-16 offsets (the offsets of Java strings), converted from the UTF-8 byte
 * offsets of tree-sitter, and labels are the source text of the nodes.
 */
public abstract class AbstractTreeSitterNgGenerator extends TreeGenerator {

    private static final Map<Class<?>, RuleTables> TABLES = new ConcurrentHashMap<>();

    @Override
    protected TreeContext generate(Reader r) throws IOException {
        StringBuilder sb = new StringBuilder();
        char[] buf = new char[8192];
        int n;
        while ((n = r.read(buf)) != -1) {
            sb.append(buf, 0, n);
        }
        String content = sb.toString();
        if (content.isEmpty())
            return emptyContext();

        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        // one char per byte means that the byte offsets are already char offsets
        int[] charOffsets = bytes.length == content.length() ? null : charOffsets(content, bytes.length);
        RuleTables tables = TABLES.computeIfAbsent(getClass(),
                generator -> new RuleTables(rules(), getTreeSitterLanguage()));
        try (TSParser parser = new TSParser()) {
            parser.setLanguage(getTreeSitterLanguage());
            try (TSTree tree = parse(parser, bytes)) {
                return generateFromTreeSitterTree(content, charOffsets, tables, tree);
            }
        }
    }

    /**
     * Parses the UTF-8 bytes of the content. TSParser.parseString drops the U+FEFF characters of its input,
     * which shifts the byte offsets of all the nodes after them.
     */
    private static TSTree parse(TSParser parser, byte[] bytes) throws IOException {
        byte[] readBuffer = new byte[bytes.length];
        TSTree tree = parser.parse(readBuffer, null, (buffer, offset, position) -> {
            int length = Math.min(buffer.length, bytes.length - offset);
            if (length <= 0)
                return 0;
            System.arraycopy(bytes, offset, buffer, 0, length);
            return length;
        }, TSInputEncoding.TSInputEncodingUTF8);
        if (tree == null)
            throw new IOException("tree-sitter could not parse the content");
        return tree;
    }

    /**
     * Computes the char (UTF-16) offset of each UTF-8 byte offset of the content, as encoded by
     * String.getBytes, which replaces an unpaired surrogate with a single byte.
     */
    private static int[] charOffsets(String content, int byteLength) {
        int[] offsets = new int[byteLength + 1];
        int byteOffset = 0;
        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            int length;
            if (c < 0x80)
                length = 1;
            else if (c < 0x800)
                length = 2;
            else if (Character.isHighSurrogate(c) && i + 1 < content.length()
                    && Character.isLowSurrogate(content.charAt(i + 1)))
                length = 4;
            else if (Character.isSurrogate(c))
                length = 1;
            else
                length = 3;
            Arrays.fill(offsets, byteOffset, byteOffset + length, i);
            byteOffset += length;
            if (length == 4)
                i++;
        }
        offsets[byteOffset] = content.length();
        return offsets;
    }

    private static int charOffset(int[] charOffsets, int byteOffset) {
        return charOffsets == null ? byteOffset : charOffsets[byteOffset];
    }

    /**
     * Traverses the tree-sitter tree with a tree cursor. Reading a value from a tree-sitter node is much slower
     * than applying the rules, so only the needed values are read.
     */
    private static TreeContext generateFromTreeSitterTree(
            String content, int[] charOffsets, RuleTables tables, TSTree tree) {
        TreeContext context = new TreeContext();
        Deque<Tree> ancestors = new ArrayDeque<>();
        Deque<RuleTables.Action[]> ancestorActions = new ArrayDeque<>();
        RuleTables.Action[] actions = tables.rootActions();
        try (TSTreeCursor cursor = new TSTreeCursor(tree.getRootNode())) {
            while (true) {
                TSNode node = cursor.currentNode();
                int symbol = node.getSymbol();
                RuleTables.Action action = RuleTables.get(actions, symbol);
                if (!action.ignored()) {
                    int start = charOffset(charOffsets, node.getStartByte());
                    int end = charOffset(charOffsets, node.getEndByte());
                    Tree gumTree = context.createTree(action.type());
                    gumTree.setPos(start);
                    gumTree.setLength(end - start);
                    if (ancestors.isEmpty())
                        context.setRoot(gumTree);
                    else
                        ancestors.peek().addChild(gumTree);
                    if (!isFlattened(action, cursor) && cursor.gotoFirstChild()) {
                        ancestors.push(gumTree);
                        ancestorActions.push(actions);
                        actions = tables.childrenActions(symbol);
                        continue;
                    }
                    // only the leaves and the flattened nodes have a label
                    gumTree.setLabel(content.substring(start, end));
                }
                while (ancestors.isEmpty() || !cursor.gotoNextSibling()) {
                    if (ancestors.isEmpty())
                        return context;
                    cursor.gotoParent();
                    ancestors.pop();
                    actions = ancestorActions.pop();
                }
            }
        }
    }

    private static boolean isFlattened(RuleTables.Action action, TSTreeCursor cursor) {
        if (!action.flattened() || action.parts() == null || !cursor.gotoFirstChild())
            return action.flattened();
        boolean hasPart = RuleTables.get(action.parts(), cursor.currentNode().getSymbol());
        while (!hasPart && cursor.gotoNextSibling())
            hasPart = RuleTables.get(action.parts(), cursor.currentNode().getSymbol());
        cursor.gotoParent();
        return !hasPart;
    }

    protected abstract TSLanguage getTreeSitterLanguage();

    /**
     * The rules that adapt the trees of the language, none by default.
     */
    protected TreeSitterRules rules() {
        return new TreeSitterRules();
    }

    private TreeContext emptyContext() {
        TreeContext ctx = new TreeContext();
        Tree root = ctx.createTree(TypeSet.type("empty_root"));
        root.setPos(0);
        root.setLength(0);
        ctx.setRoot(root);
        return ctx;
    }
}
