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
 * Copyright 2020 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.client.diff.webdiff;

import com.github.gumtreediff.actions.Diff;
import com.github.gumtreediff.actions.TreeClassifier;
import com.github.gumtreediff.tree.Tree;
import j2html.tags.DomContent;
import j2html.tags.specialized.HtmlTag;

import java.io.File;

import static j2html.TagCreator.*;

public class TreeDiffView {

    /** srcPath and dstPath are the paths of the files shown to the user. */
    public static HtmlTag build(File srcFile, File dstFile, String srcPath, String dstPath, Diff diff, int id,
                                String selectedMatcherId, String selectedGeneratorId, DomContent fileNavigation) {
        String returnTo = "/tree-diff/" + id;
        return html(
            Page.head(link().withRel("stylesheet").withHref("/dist/tree-diff.css")),
            body(
                div(
                    Page.toolbar(
                        div(
                            legendEntry("deleted", "deleted"),
                            legendEntry("inserted", "added"),
                            legendEntry("moved", "moved"),
                            legendEntry("updated", "updated")
                        ).withClass("legend"),
                        fileNavigation,
                        div(
                            button("↑ Prev").withId("previous-change").withType("button").withClass("btn")
                                    .withTitle("Previous change (p)"),
                            button("↓ Next").withId("next-change").withType("button").withClass("btn")
                                    .withTitle("Next change (n)")
                        ).withClass("btn-group"),
                        button(span().withClass("track"), text("Sync scroll"))
                                .withId("sync-scroll").withType("button").withClass("switch")
                                .attr("role", "switch").attr("aria-checked", "true")
                                .withTitle("Scroll both sides together, aligned on the unmoved code"),
                        Page.settings(selectedMatcherId, selectedGeneratorId, returnTo, true),
                        Page.theme(),
                        Page.help(
                            new Page.Shortcut("n", "Next change"),
                            new Page.Shortcut("p", "Previous change"),
                            Page.TOP, Page.BOTTOM,
                            new Page.Shortcut("Esc", "Clear the selected node"),
                            Page.SEARCH, Page.SEARCH_NEXT,
                            Page.NEXT_FILE, Page.PREVIOUS_FILE, Page.LIST, Page.QUIT),
                        Page.navigation(true)
                    ),
                    div(
                        div(
                            Page.paneHeader("Before", srcPath, srcFile),
                            div().withId("left-container").withClass("editor")
                        ).withClass("pane"),
                        div(
                            Page.paneHeader("After", dstPath, dstFile),
                            div().withId("right-container").withClass("editor")
                        ).withClass("pane")
                    ).withClass("panes")
                ).withClasses("page", "fill"),
                script("config = { file: \"" + srcFile.getName() + "\", left: " + getLeftJsConfig(diff, id)
                        + ", right: " + getRightJsConfig(diff, id)
                        + ", mappings: " + getMappingsJsConfig(diff)
                        + " anchors: " + getAnchorsJsConfig(diff) + "};"),
                script().withSrc("/monaco/min/vs/loader.js"),
                script().withSrc("/dist/tree-diff.js")
            )
        ).withLang("en");
    }

    private static DomContent legendEntry(String kind, String label) {
        return span(span().withClasses("swatch", kind), text(label));
    }

    private static String getLeftJsConfig(Diff diff, int id) {
        TreeClassifier c = diff.createRootNodesClassifier();
        StringBuilder b = new StringBuilder();
        b.append("{");
        b.append("url:").append("\"/left/" + id + "\"").append(",");
        b.append("ranges: [");
        for (Tree t: diff.src.getRoot().preOrder()) {
            if (c.getMovedSrcs().contains(t))
                appendRange(b, t, "moved");
            if (c.getUpdatedSrcs().contains(t))
                appendRange(b, t, "updated");
            if (c.getDeletedSrcs().contains(t))
                appendRange(b, t, "deleted");
        }
        b.append("]").append(",");
        b.append("}");
        return b.toString();
    }

    private static String getRightJsConfig(Diff diff, int id) {
        TreeClassifier c = diff.createRootNodesClassifier();
        StringBuilder b = new StringBuilder();
        b.append("{");
        b.append("url:").append("\"/right/" + id + "\"").append(",");
        b.append("ranges: [");
        for (Tree t: diff.dst.getRoot().preOrder()) {
            if (c.getMovedDsts().contains(t))
                appendRange(b, t, "moved");
            if (c.getUpdatedDsts().contains(t))
                appendRange(b, t, "updated");
            if (c.getInsertedDsts().contains(t))
                appendRange(b, t, "inserted");
        }
        b.append("]").append(",");
        b.append("}");
        return b.toString();
    }

    private static String getMappingsJsConfig(Diff diff) {
        TreeClassifier c = diff.createRootNodesClassifier();
        StringBuilder b = new StringBuilder();
        b.append("[");
        for (Tree t: diff.src.getRoot().preOrder()) {
            if (c.getMovedSrcs().contains(t) || c.getUpdatedSrcs().contains(t)) {
                Tree d = diff.mappings.getDstForSrc(t);
                b.append(String.format("[%s, %s, %s, %s], ", t.getPos(), t.getEndPos(), d.getPos(), d.getEndPos()));
            }
        }
        b.append("]").append(",");
        return b.toString();
    }

    /**
     * Start offsets of the mapped leaves that are not part of a move, as
     * [srcPos, dstPos] pairs. The client turns them into line anchors to
     * synchronize the scrolling of both editors.
     */
    private static String getAnchorsJsConfig(Diff diff) {
        TreeClassifier c = diff.createAllNodeClassifier();
        StringBuilder b = new StringBuilder();
        b.append("[");
        for (Tree t: diff.src.getRoot().preOrder()) {
            if (t.isLeaf() && diff.mappings.isSrcMapped(t) && !c.getMovedSrcs().contains(t)) {
                Tree d = diff.mappings.getDstForSrc(t);
                b.append("[").append(t.getPos()).append(",").append(d.getPos()).append("],");
            }
        }
        b.append("]");
        return b.toString();
    }

    private static void appendRange(StringBuilder b, Tree t, String kind) {
        b.append("{")
                .append("from: ").append(t.getPos())
                .append(",").append("to: ").append(t.getEndPos()).append(",")
                .append("index: ").append(t.getMetrics().depth).append(",")
                .append("kind: ").append("\"" + kind + "\"").append(",")
                .append("}").append(",");
    }
}
