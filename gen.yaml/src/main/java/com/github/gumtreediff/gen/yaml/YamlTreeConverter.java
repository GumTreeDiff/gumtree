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

package com.github.gumtreediff.gen.yaml;

import com.github.gumtreediff.tree.DefaultTree;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.Type;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.common.ScalarStyle;
import org.snakeyaml.engine.v2.events.*;
import org.snakeyaml.engine.v2.exceptions.Mark;
import org.snakeyaml.engine.v2.parser.Parser;
import org.snakeyaml.engine.v2.parser.ParserImpl;
import org.snakeyaml.engine.v2.scanner.StreamReader;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.github.gumtreediff.tree.TypeSet.type;

/**
 * Converts the events of SnakeYAML to a tree. The root is a {@code YamlStream}, that contains the documents of the
 * file. SnakeYAML does not give the comments and the directives: they are read between the nodes.
 */
final class YamlTreeConverter {
    private static final Pattern PROPERTY = Pattern.compile("[&!]\\S*");
    private static final Pattern COMMENT_OR_DIRECTIVE =
            Pattern.compile("(?<comment>(?<=^|\\s)#.*)|(?<directive>^%.*)", Pattern.MULTILINE);

    private static final Set<Type> PROPERTIES = Set.of(type("YamlAnchor"), type("YamlTag"));

    private final String source;
    private final Parser parser;
    /** The Java offset of each code point, or null when they are the same. */
    private final int[] offsets;

    YamlTreeConverter(String source, LoadSettings settings) {
        this.source = source;
        this.parser = new ParserImpl(settings, new StreamReader(settings, new StringReader(source)));
        this.offsets = offsets(source);
    }

    Tree convert() {
        Tree root = createTree("YamlStream", Tree.NO_LABEL, 0, source.length());
        parser.next();
        while (!parser.checkEvent(Event.ID.StreamEnd)) {
            Tree document = createTree("YamlDocument", Tree.NO_LABEL, start(parser.next()), 0);
            document.addChild(convertNode("YamlValue"));
            setEnd(document, Math.max(end(parser.next()), document.getChild(0).getEndPos()));
            root.addChild(document);
        }
        addCommentsAndDirectives(root);
        return root;
    }

    /** Converts the next node, whose type is the given one if it is a scalar or an alias. */
    private Tree convertNode(String scalarType) {
        Event event = parser.next();
        return switch (event) {
            case AliasEvent alias -> createTree(scalarType, source.substring(start(alias), end(alias)),
                    start(alias), end(alias));
            case ScalarEvent scalar -> convertScalar(scalar, scalarType);
            case SequenceStartEvent sequence -> {
                Tree tree = createTree("YamlSequence", Tree.NO_LABEL, start(sequence), 0);
                addProperties(tree, sequence, sequence.getTag(), end(sequence));
                while (!parser.checkEvent(Event.ID.SequenceEnd))
                    tree.addChild(convertNode("YamlValue"));
                endCollection(tree, sequence);
                yield tree;
            }
            case MappingStartEvent mapping -> {
                Tree tree = createTree("YamlHash", Tree.NO_LABEL, start(mapping), 0);
                addProperties(tree, mapping, mapping.getTag(), end(mapping));
                while (!parser.checkEvent(Event.ID.MappingEnd))
                    tree.addChild(convertTuple());
                endCollection(tree, mapping);
                yield tree;
            }
            default -> throw new IllegalStateException("Unexpected event " + event);
        };
    }

    private Tree convertTuple() {
        Tree key = convertNode("YamlTupleKey");
        if (!key.getType().equals(type("YamlTupleKey"))) {
            Tree collection = key;
            key = createTree("YamlTupleKey", Tree.NO_LABEL, collection.getPos(), collection.getEndPos());
            key.addChild(collection);
        }
        Tree value = convertNode("YamlValue");
        Tree tuple = createTree("YamlTuple", Tree.NO_LABEL, key.getPos(), Math.max(key.getEndPos(), value.getEndPos()));
        tuple.addChild(key);
        tuple.addChild(value);
        return tuple;
    }

    private Tree convertScalar(ScalarEvent scalar, String scalarType) {
        // only the leaves have labels, so the anchor and the tag are in the label of a scalar
        Tree properties = createTree(scalarType, Tree.NO_LABEL, start(scalar), end(scalar));
        int content = addProperties(properties, scalar, scalar.getTag(), end(scalar));
        String prefix = source.substring(start(scalar), content);
        if (!prefix.isEmpty())
            prefix = prefix.strip() + " ";
        String text = source.substring(content, end(scalar)).strip();
        String label;
        // the quotes and the header of a block tell "1" from 1, and a literal block from a folded one
        if (scalar.getScalarStyle() == ScalarStyle.PLAIN)
            label = scalar.getValue();
        else if (scalar.getScalarStyle() == ScalarStyle.LITERAL || scalar.getScalarStyle() == ScalarStyle.FOLDED)
            // the value has no indentation, unlike the source
            label = text.lines().findFirst().orElse("").strip() + "\n" + scalar.getValue();
        else
            label = text;
        return createTree(scalarType, prefix + label, start(scalar), end(scalar));
    }

    /** Adds the anchor and the tag of a node, and returns where its content starts. */
    private int addProperties(Tree tree, NodeEvent event, Optional<?> tag, int end) {
        int position = tree.getPos();
        int count = (event.getAnchor().isPresent() ? 1 : 0) + (tag.isPresent() ? 1 : 0);
        Matcher matcher = PROPERTY.matcher(source).region(position, source.length());
        for (int i = 0; i < count && matcher.find(); i++) {
            String name = matcher.group().startsWith("&") ? "YamlAnchor" : "YamlTag";
            tree.addChild(createTree(name, matcher.group(), matcher.start(), matcher.end()));
            position = matcher.end();
        }
        return Math.min(position, Math.max(end, tree.getPos()));
    }

    /**
     * A block collection has no end mark: SnakeYAML ends it where the next node starts. It rather ends with its last
     * child, and the comments that follow on the same line or with its indentation.
     */
    private void endCollection(Tree tree, CollectionStartEvent start) {
        Event event = parser.next();
        if (start.isFlow()) {
            setEnd(tree, end(event));
            return;
        }
        int end = tree.getPos();
        for (Tree child : tree.getChildren())
            end = Math.max(end, child.getEndPos());
        // the anchor and the tag can be on the previous line
        int column = tree.getChildren().stream().filter(child -> !PROPERTIES.contains(child.getType()))
                .findFirst().map(child -> column(child.getPos())).orElse(0);
        Matcher matcher = COMMENT_OR_DIRECTIVE.matcher(source).region(end, Math.max(end, start(event)))
                .useTransparentBounds(true).useAnchoringBounds(false);
        while (matcher.find() && matcher.group("comment") != null
                && (column(matcher.start()) >= Math.max(1, column) || source.indexOf('\n', end) > matcher.start()))
            end = matcher.end();
        setEnd(tree, end);
    }

    private int column(int position) {
        return position - source.lastIndexOf('\n', position - 1) - 1;
    }

    private void addCommentsAndDirectives(Tree tree) {
        if (tree.isLeaf() && tree.hasLabel())
            return;
        List<Tree> children = new ArrayList<>();
        int position = tree.getPos();
        for (Tree child : tree.getChildren()) {
            addCommentsAndDirectives(children, position, child.getPos());
            children.add(child);
            addCommentsAndDirectives(child);
            position = child.getEndPos();
        }
        addCommentsAndDirectives(children, position, tree.getEndPos());
        tree.setChildren(children);
    }

    private void addCommentsAndDirectives(List<Tree> trees, int start, int end) {
        if (start >= end)
            return;
        Matcher matcher = COMMENT_OR_DIRECTIVE.matcher(source).region(start, end)
                .useTransparentBounds(true).useAnchoringBounds(false);
        while (matcher.find())
            trees.add(createTree(matcher.group("comment") != null ? "YamlComment" : "YamlDirective",
                    matcher.group().stripTrailing(), matcher.start(), matcher.end()));
    }

    private int start(Event event) {
        return offset(event.getStartMark());
    }

    private int end(Event event) {
        return offset(event.getEndMark());
    }

    private int offset(Optional<Mark> mark) {
        int index = mark.orElseThrow().getIndex();
        return offsets == null ? index : offsets[index];
    }

    /**
     * SnakeYAML counts code points, that differ from Java chars after a character outside the basic multilingual
     * plane, such as an emoji.
     */
    private static int[] offsets(String text) {
        int codePoints = text.codePointCount(0, text.length());
        if (codePoints == text.length())
            return null;
        int[] offsets = new int[codePoints + 1];
        for (int i = 0; i < codePoints; i++)
            offsets[i + 1] = text.offsetByCodePoints(offsets[i], 1);
        return offsets;
    }

    private static Tree createTree(String type, String label, int start, int end) {
        Tree tree = new DefaultTree(type(type), label);
        tree.setPos(start);
        setEnd(tree, end);
        return tree;
    }

    private static void setEnd(Tree tree, int end) {
        tree.setLength(Math.max(0, end - tree.getPos()));
    }
}
