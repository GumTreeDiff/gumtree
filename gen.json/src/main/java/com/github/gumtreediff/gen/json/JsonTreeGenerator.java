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
 * Copyright 2025 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.gen.json;

import com.fasterxml.jackson.core.*;
import com.github.gumtreediff.gen.Register;
import com.github.gumtreediff.gen.SyntaxException;
import com.github.gumtreediff.utils.Registry;
import com.github.gumtreediff.gen.TreeGenerator;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;

import java.io.*;
import java.util.Stack;

import static com.github.gumtreediff.tree.TypeSet.type;

@Register(id = "json-jackson", accept = {"\\.json"}, priority = Registry.Priority.MAXIMUM)
public class JsonTreeGenerator extends TreeGenerator {
    private String text;

    private Stack<Tree> trees;

    @Override
    public TreeContext generate(Reader r) throws IOException {
        TreeContext ctx = new TreeContext();
        trees = new Stack<>();
        text = r.readAllAsString();
        JsonFactory factory = JsonFactory.builder().build();
        JsonParser p = factory.createParser(text);
        try {
            JsonToken tk = p.nextToken();
            while (tk != null) {
                consumeToken(tk, p, ctx);
                tk = p.nextToken();
            }
            if (ctx.getRoot() == null)
                throw new IllegalArgumentException("The file has no JSON value");
        }
        catch (Exception e) {
            throw new SyntaxException(this, r, e);
        }

        p.close();

        return ctx;
    }

    public void consumeToken(JsonToken tk, JsonParser p, TreeContext ctx) throws IOException {
        int pos = (int) p.currentTokenLocation().getCharOffset();
        switch (tk) {
            case START_OBJECT -> trees.push(addTree(ctx, "Object", Tree.NO_LABEL, pos));
            case START_ARRAY -> trees.push(addTree(ctx, "Array", Tree.NO_LABEL, pos));
            case END_OBJECT, END_ARRAY -> endValue(trees.pop(), pos + 1);
            case FIELD_NAME -> {
                trees.push(addTree(ctx, "FieldDefinition", Tree.NO_LABEL, pos));
                Tree field = addTree(ctx, "Field", p.currentName(), pos);
                field.setLength(endOfString(pos) - pos);
            }
            default -> {
                // Jackson reads a string lazily: its end is known only after getting its text.
                p.getText();
                int end = (int) p.currentLocation().getCharOffset();
                // The source text keeps the quotes, which tell "1" from 1.
                endValue(addTree(ctx, "Value", text.substring(pos, end), pos), end);
            }
        }
    }

    private Tree addTree(TreeContext ctx, String type, String label, int pos) {
        Tree tree = ctx.createTree(type(type), label);
        tree.setPos(pos);
        if (trees.empty()) {
            if (ctx.getRoot() != null)
                throw new IllegalArgumentException("Several values in the file");
            ctx.setRoot(tree);
        }
        else
            tree.setParentAndUpdateChildren(trees.peek());
        return tree;
    }

    /** Ends a value, and the field definition it belongs to if any. */
    private void endValue(Tree value, int end) {
        value.setLength(end - value.getPos());
        if (!trees.empty() && trees.peek().getType().equals(type("FieldDefinition"))) {
            Tree definition = trees.pop();
            definition.setLength(end - definition.getPos());
        }
    }

    /**
     * Finds the end of a field name, that Jackson does not give because it has already read the
     * colon and the start of the value.
     */
    private int endOfString(int start) {
        int end = start + 1;
        while (text.charAt(end) != '"')
            end += text.charAt(end) == '\\' ? 2 : 1;
        return end + 1;
    }
}
