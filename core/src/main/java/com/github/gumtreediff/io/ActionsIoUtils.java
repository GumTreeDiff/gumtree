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
 * Copyright 2011-2015 Jean-Rémy Falleri <jr.falleri@gmail.com>
 * Copyright 2011-2015 Floréal Morandat <florealm@gmail.com>
 */

package com.github.gumtreediff.io;

import com.github.gumtreediff.actions.EditScript;
import com.github.gumtreediff.actions.model.*;
import com.github.gumtreediff.io.TreeIoUtils.AbstractSerializer;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.google.gson.stream.JsonWriter;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import java.io.IOException;
import java.io.Writer;

public final class ActionsIoUtils {

    private ActionsIoUtils() {
    }

    public static ActionSerializer toText(TreeContext sctx, EditScript actions,
                                          MappingStore mappings) throws IOException {
        return new ActionSerializer(sctx, mappings, actions) {

            @Override
            protected ActionFormatter newFormatter(TreeContext ctx, Writer writer) throws Exception {
                return new TextFormatter(ctx, writer);
            }
        };
    }

    public static ActionSerializer toXml(TreeContext sctx, EditScript actions,
                                         MappingStore mappings) throws IOException {
        return new ActionSerializer(sctx, mappings, actions) {

            @Override
            protected ActionFormatter newFormatter(TreeContext ctx, Writer writer) throws Exception {
                return new XmlFormatter(ctx, writer);
            }
        };
    }

    public static ActionSerializer toJson(TreeContext sctx, EditScript actions,
                                              MappingStore mappings) throws IOException {
        return new ActionSerializer(sctx, mappings, actions) {

            @Override
            protected ActionFormatter newFormatter(TreeContext ctx, Writer writer) throws Exception {
                return new JsonFormatter(ctx, writer);
            }
        };
    }

    public abstract static class ActionSerializer extends AbstractSerializer {
        final TreeContext context;
        final MappingStore mappings;
        final EditScript actions;

        ActionSerializer(TreeContext context, MappingStore mappings, EditScript actions) {
            this.context = context;
            this.mappings = mappings;
            this.actions = actions;
        }

        protected abstract ActionFormatter newFormatter(TreeContext ctx, Writer writer) throws Exception;

        @Override
        public void writeTo(Writer writer) throws Exception {
            ActionFormatter fmt = newFormatter(context, writer);
            // Start the output
            fmt.startOutput();

            // Write the matches, in the order of the source tree as a mapping store has no order
            fmt.startMatches();
            for (Tree src : mappings.src.preOrder())
                if (mappings.isSrcMapped(src))
                    fmt.match(src, mappings.getDstForSrc(src));
            fmt.endMatches();

            // Write the actions
            fmt.startActions();
            for (Action a : actions) {
                if (a instanceof Move) {
                    Move m = (Move) a;
                    fmt.moveAction(m, m.getNode(), m.getParent(), m.getPosition());
                } else if (a instanceof Update) {
                    Update u = (Update) a;
                    Tree dst = mappings.getDstForSrc(u.getNode());
                    fmt.updateAction(u, u.getNode(), dst);
                } else if (a instanceof Insert) {
                    Insert ins = (Insert) a;
                    Tree dst = a.getNode();
                    if (dst.isRoot())
                        fmt.insertRoot(ins, ins.getNode());
                    else
                        fmt.insertAction(ins, ins.getNode(), ins.getParent(), ins.getPosition());
                } else if (a instanceof Delete) {
                    Delete del = (Delete) a;
                    fmt.deleteAction(del, del.getNode());
                } else if (a instanceof TreeInsert) {
                    TreeInsert ins = (TreeInsert) a;
                    fmt.insertTreeAction(ins, ins.getNode(), ins.getParent(), ins.getPosition());
                } else if (a instanceof  TreeDelete) {
                    TreeDelete del = (TreeDelete) a;
                    fmt.deleteTreeAction(del, del.getNode());
                }

            }
            fmt.endActions();

            // Finish up
            fmt.endOutput();
        }
    }

    interface ActionFormatter {
        void startOutput() throws Exception;

        void endOutput() throws Exception;

        void startMatches() throws Exception;

        void match(Tree srcNode, Tree destNode) throws Exception;

        void endMatches() throws Exception;

        void startActions() throws Exception;

        void insertRoot(Insert action, Tree node) throws Exception;

        void insertAction(Insert action, Tree node, Tree parent, int index) throws Exception;

        void insertTreeAction(TreeInsert action, Tree node, Tree parent, int index) throws Exception;

        void moveAction(Move action, Tree src, Tree dst, int index) throws Exception;

        void updateAction(Update action, Tree src, Tree dst) throws Exception;

        void deleteAction(Delete action, Tree node) throws Exception;

        void deleteTreeAction(TreeDelete action, Tree node) throws Exception;

        void endActions() throws Exception;
    }

    static class XmlFormatter implements ActionFormatter {
        final TreeContext context;
        final XMLStreamWriter writer;

        XmlFormatter(TreeContext context, Writer w) throws XMLStreamException {
            XMLOutputFactory f = XMLOutputFactory.newInstance();
            writer = new IndentingXMLStreamWriter(f.createXMLStreamWriter(w));
            this.context = context;
        }

        @Override
        public void startOutput() throws XMLStreamException {
            writer.writeStartDocument();
        }

        @Override
        public void endOutput() throws XMLStreamException {
            writer.writeEndDocument();
        }

        @Override
        public void startMatches() throws XMLStreamException {
            writer.writeStartElement("matches");
        }

        @Override
        public void match(Tree srcNode, Tree destNode) throws XMLStreamException {
            writer.writeEmptyElement("match");
            writer.writeAttribute("src", srcNode.toString());
            writer.writeAttribute("dest", destNode.toString());
        }

        @Override
        public void endMatches() throws XMLStreamException {
            writer.writeEndElement();
        }

        @Override
        public void startActions() throws XMLStreamException {
            writer.writeStartElement("actions");
        }

        @Override
        public void insertRoot(Insert action, Tree node) throws Exception {
            start(action, node);
            end(node);
        }

        @Override
        public void insertAction(Insert action, Tree node, Tree parent, int index) throws Exception {
            start(action, node);
            writeTarget(parent, index);
            end(node);
        }

        @Override
        public void insertTreeAction(TreeInsert action, Tree node, Tree parent, int index) throws Exception {
            start(action, node);
            writeTarget(parent, index);
            end(node);
        }

        @Override
        public void moveAction(Move action, Tree src, Tree dst, int index) throws XMLStreamException {
            start(action, src);
            writeTarget(dst, index);
            end(src);
        }

        @Override
        public void updateAction(Update action, Tree src, Tree dst) throws XMLStreamException {
            start(action, src);
            writer.writeAttribute("label", dst.getLabel());
            end(src);
        }

        @Override
        public void deleteAction(Delete action, Tree node) throws Exception {
            start(action, node);
            end(node);
        }

        @Override
        public void deleteTreeAction(TreeDelete action, Tree node) throws Exception {
            start(action, node);
            end(node);
        }

        @Override
        public void endActions() throws XMLStreamException {
            writer.writeEndElement();
        }

        /** Nothing is written for an action on the root, which has no parent. */
        private void writeTarget(Tree parent, int index) throws XMLStreamException {
            if (parent == null)
                return;
            writer.writeAttribute("parent", parent.toString());
            writer.writeAttribute("at", Integer.toString(index));
        }

        private void start(Action action, Tree src) throws XMLStreamException {
            writer.writeEmptyElement(action.getName());
            writer.writeAttribute("tree", src.toString());
        }

        private void end(Tree node) throws XMLStreamException {
//            writer.writeEndElement();
        }
    }

    static class TextFormatter implements ActionFormatter {
        final Writer writer;
        final TreeContext context;

        public TextFormatter(TreeContext ctx, Writer writer) {
            this.context = ctx;
            this.writer = writer;
        }

        @Override
        public void startOutput() throws Exception {
        }

        @Override
        public void endOutput() throws Exception {
        }

        @Override
        public void startMatches() throws Exception {
        }

        @Override
        public void match(Tree srcNode, Tree destNode) throws Exception {
            write(String.format("===\nmatch\n---\n%s\n%s", toS(srcNode), toS(destNode)));
        }

        @Override
        public void endMatches() throws Exception {
        }

        @Override
        public void startActions() throws Exception {
        }

        @Override
        public void insertRoot(Insert action, Tree node) throws Exception {
            write(action.toString());
        }

        @Override
        public void insertAction(Insert action, Tree node, Tree parent, int index) throws Exception {
            write(action.toString());
        }

        @Override
        public void insertTreeAction(TreeInsert action, Tree node, Tree parent, int index) throws Exception {
            write(action.toString());
        }

        @Override
        public void moveAction(Move action, Tree src, Tree dst, int position) throws Exception {
            write(action.toString());
        }

        @Override
        public void updateAction(Update action, Tree src, Tree dst) throws Exception {
            write(action.toString());
        }

        @Override
        public void deleteAction(Delete action, Tree node) throws Exception {
            write(action.toString());
        }

        @Override
        public void deleteTreeAction(TreeDelete action, Tree node) throws Exception {
            write(action.toString());
        }

        @Override
        public void endActions() throws Exception {
        }

        private void write(String fmt, Object... objs) throws IOException {
            writer.append(fmt);
            writer.append("\n");
        }

        private String toS(Tree node) {
            return String.format("%s", node.toString());
        }
    }

    static class JsonFormatter implements ActionFormatter {
        private final JsonWriter writer;

        JsonFormatter(TreeContext ctx, Writer writer) {

            this.writer = new JsonWriter(writer);
            this.writer.setIndent("  ");
        }

        @Override
        public void startOutput() throws IOException {
            writer.beginObject();
        }

        @Override
        public void endOutput() throws IOException {
            writer.endObject();
        }

        @Override
        public void startMatches() throws Exception {
            writer.name("matches").beginArray();
        }

        @Override
        public void match(Tree srcNode, Tree destNode) throws Exception {
            writer.beginObject();
            writeNode("src", srcNode);
            writeNode("dest", destNode);
            writer.endObject();
        }

        @Override
        public void endMatches() throws Exception {
            writer.endArray();
        }

        @Override
        public void startActions() throws IOException {
            writer.name("actions").beginArray();
        }

        @Override
        public void insertRoot(Insert action, Tree node) throws IOException {
            start(action, node);
            end(node);
        }

        @Override
        public void insertAction(Insert action, Tree node, Tree parent, int index) throws IOException {
            start(action, node);
            writeTarget(parent, index);
            end(node);
        }

        @Override
        public void insertTreeAction(TreeInsert action, Tree node, Tree parent, int index) throws IOException {
            start(action, node);
            writeTarget(parent, index);
            end(node);
        }

        @Override
        public void moveAction(Move action, Tree src, Tree dst, int index) throws IOException {
            start(action, src);
            writeTarget(dst, index);
            end(src);
        }

        @Override
        public void updateAction(Update action, Tree src, Tree dst) throws IOException {
            start(action, src);
            writer.name("label").value(dst.getLabel());
            end(src);
        }

        @Override
        public void deleteAction(Delete action, Tree node) throws IOException {
            start(action, node);
            end(node);
        }

        @Override
        public void deleteTreeAction(TreeDelete action, Tree node) throws IOException {
            start(action, node);
            end(node);
        }

        /** Nothing is written for an action on the root, which has no parent. */
        private void writeTarget(Tree parent, int index) throws IOException {
            if (parent == null)
                return;
            writeNode("parent", parent);
            writer.name("at").value(index);
        }

        /** The label is only written for the nodes that have one. */
        private void writeNode(String name, Tree node) throws IOException {
            writer.name(name).beginObject();
            writer.name("type").value(node.getType().toString());
            if (node.hasLabel())
                writer.name("label").value(node.getLabel());
            writer.name("pos").value(node.getPos());
            writer.name("length").value(node.getLength());
            writer.endObject();
        }

        private void start(Action action, Tree src) throws IOException {
            writer.beginObject();
            writer.name("action").value(action.getName());
            writeNode("tree", src);
        }

        private void end(Tree node) throws IOException {
            writer.endObject();
        }

        @Override
        public void endActions() throws Exception {
            writer.endArray();
        }
    }
}
