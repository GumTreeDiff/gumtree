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
 * Copyright 2023 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.gen.xml;

import com.github.gumtreediff.gen.Register;
import com.github.gumtreediff.gen.TreeGenerator;
import com.github.gumtreediff.tree.DefaultTree;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.utils.Registry;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import org.jsoup.parser.Parser;

import java.io.IOException;
import java.io.Reader;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.github.gumtreediff.tree.TypeSet.type;

/**
 * The root is always an {@code xml-document}, as an element can be preceded by a declaration, a doctype or comments.
 * The names of the elements and of the attributes are leaves of two different types, so that an element is never
 * matched to an attribute.
 */
@Register(id = "xml-jsoup", accept = {"\\.xml$"}, priority = Registry.Priority.MAXIMUM)
public class XmlTreeGenerator extends TreeGenerator {
    private static final Pattern ATTRIBUTE_VALUE = Pattern.compile("\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>\"']+)");

    @Override
    public TreeContext generate(Reader r) throws IOException {
        String source = r.readAllAsString();
        Parser parser = Parser.xmlParser();
        parser.setTrackPosition(true);
        Document document = Jsoup.parse(source, "", parser);

        TreeContext ctx = new TreeContext();
        Tree root = createTree("xml-document", Tree.NO_LABEL, 0, source.length());
        ctx.setRoot(root);
        addChildren(root, document, source);
        return ctx;
    }

    private static void addChildren(Tree parent, Node node, String source) {
        for (Node child : node.childNodes()) {
            Tree tree = asTree(child, source);
            if (tree == null)
                continue;
            parent.addChild(tree);
            addChildren(tree, child, source);
        }
    }

    /** Returns null for the spaces between the elements. */
    private static Tree asTree(Node node, String source) {
        int start = node.sourceRange().startPos();
        int end = node.sourceRange().endPos();
        return switch (node) {
            case Element element -> asTree(element, source, start, end);
            case CDataNode data -> createTree("xml-cdata", data.getWholeText(), start, end);
            case TextNode text -> {
                String label = text.text().strip();
                // a byte order mark can precede the document
                yield label.isEmpty() || label.equals("\uFEFF") ? null : createTree("xml-text", label, start, end);
            }
            case Comment ignored -> createTree("xml-comment", source.substring(start, end), start, end);
            case DocumentType ignored -> createTree("xml-doctype", source.substring(start, end), start, end);
            default -> createTree("xml-instruction", source.substring(start, end), start, end);
        };
    }

    private static Tree asTree(Element element, String source, int start, int startTagEnd) {
        // an element without an end tag ends with its start tag, or its last child
        int end = Math.max(startTagEnd, element.endSourceRange().endPos());
        Tree tree = createTree("xml-element", Tree.NO_LABEL, start, end);
        int nameStart = start + 1;
        tree.addChild(createTree("xml-element-name", element.tagName(), nameStart,
                nameStart + element.tagName().length()));
        for (Attribute attribute : element.attributes())
            tree.addChild(asTree(attribute, source, startTagEnd));
        return tree;
    }

    private static Tree asTree(Attribute attribute, String source, int startTagEnd) {
        int start = attribute.sourceRange().nameRange().startPos();
        int nameEnd = attribute.sourceRange().nameRange().endPos();
        Tree tree = createTree("xml-attribute", Tree.NO_LABEL, start, nameEnd);
        tree.addChild(createTree("xml-attribute-name", attribute.getKey(), start, nameEnd));
        // jsoup leaves the quotes out of the value
        Matcher value = ATTRIBUTE_VALUE.matcher(source).region(nameEnd, startTagEnd);
        if (value.lookingAt()) {
            tree.addChild(createTree("xml-attribute-value", attribute.getValue(), value.start(1), value.end()));
            tree.setLength(value.end() - start);
        }
        return tree;
    }

    private static Tree createTree(String type, String label, int start, int end) {
        Tree tree = new DefaultTree(type(type), label);
        tree.setPos(start);
        tree.setLength(end - start);
        return tree;
    }
}
