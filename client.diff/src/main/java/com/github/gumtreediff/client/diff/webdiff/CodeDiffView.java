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
import com.github.gumtreediff.actions.NodeChange;
import com.github.gumtreediff.tree.Tree;
import j2html.tags.DomContent;
import j2html.tags.specialized.HtmlTag;

import java.io.File;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static j2html.TagCreator.*;

/** The code of both files, colored with the changes of their trees. */
public class CodeDiffView {

    /** srcPath and dstPath are the paths of the files shown to the user. */
    public static HtmlTag build(File srcFile, File dstFile, String srcPath, String dstPath, Diff diff, int id,
                                String selectedMatcherId, String selectedGeneratorId, DomContent fileNavigation) {
        String returnTo = "/code-diff/" + id;
        return html(
            Page.head(link().withRel("stylesheet").withHref("/dist/code-diff.css")),
            body(
                div(
                    Page.toolbar(
                        Page.changeLegend(),
                        Page.views(id, "code-diff"),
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
                        Page.settings(selectedMatcherId, selectedGeneratorId, returnTo),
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
                script().withSrc("/dist/code-diff.js")
            )
        ).withLang("en");
    }

    private static String getLeftJsConfig(Diff diff, int id) {
        return getSideJsConfig("/left/" + id, diff.srcChanges());
    }

    private static String getRightJsConfig(Diff diff, int id) {
        return getSideJsConfig("/right/" + id, diff.dstChanges());
    }

    private static String getSideJsConfig(String url, List<NodeChange> changes) {
        StringBuilder b = new StringBuilder();
        b.append("{");
        b.append("url:").append("\"" + url + "\"").append(",");
        b.append("ranges: [");
        for (NodeChange change : changes)
            appendRange(b, change.node(), change.kind().name().toLowerCase(Locale.ROOT));
        b.append("]").append(",");
        b.append("}");
        return b.toString();
    }

    private static String getMappingsJsConfig(Diff diff) {
        StringBuilder b = new StringBuilder();
        b.append("[");
        Tree last = null;
        for (NodeChange change : diff.srcChanges()) {
            Tree t = change.node();
            Tree d = change.counterpart();
            // A node both moved and updated has two changes in a row, for the same ranges.
            if (d != null && t != last)
                b.append(String.format("[%s, %s, %s, %s], ", t.getPos(), t.getEndPos(), d.getPos(), d.getEndPos()));
            last = t;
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
        Set<Tree> moved = new HashSet<>();
        for (NodeChange change : diff.srcChanges())
            if (change.kind() == NodeChange.Kind.MOVED)
                change.node().preOrder().forEach(moved::add);
        StringBuilder b = new StringBuilder();
        b.append("[");
        for (Tree t: diff.src.getRoot().preOrder()) {
            if (t.isLeaf() && diff.mappings.isSrcMapped(t) && !moved.contains(t)) {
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
