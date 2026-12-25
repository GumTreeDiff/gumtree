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

package com.github.gumtreediff.client.diff.webdiff;

import com.github.gumtreediff.actions.Diff;
import com.github.gumtreediff.tree.Tree;
import com.google.gson.stream.JsonWriter;
import j2html.tags.DomContent;
import j2html.tags.specialized.HtmlTag;

import java.io.File;
import java.io.IOException;
import java.io.StringWriter;

import static j2html.TagCreator.*;

/** The trees of both files, side by side with their mapped nodes on the same row, above the code. */
public class TreeDiffView {

    /** srcPath and dstPath are the paths of the files shown to the user. */
    public static HtmlTag build(File srcFile, File dstFile, String srcPath, String dstPath, Diff diff, int id,
                                String selectedMatcherId, String selectedGeneratorId,
                                DomContent fileNavigation) throws IOException {
        return html(
            Page.head(
                link().withRel("stylesheet").withHref("/dist/code-diff.css"),
                link().withRel("stylesheet").withHref("/dist/tree-diff.css")),
            body(
                div(
                    Page.toolbar(
                        Page.changeLegend(),
                        Page.views(id, "tree-diff"),
                        fileNavigation,
                        div(
                            button("↑ Prev").withId("previous-change").withType("button").withClass("btn")
                                    .withTitle("Previous change (p)"),
                            button("↓ Next").withId("next-change").withType("button").withClass("btn")
                                    .withTitle("Next change (n)")
                        ).withClass("btn-group"),
                        button(span().withClass("track"), text("Changes only"))
                                .withId("changes-only").withType("button").withClass("switch")
                                .attr("role", "switch").attr("aria-checked", "false")
                                .withTitle("Hide the nodes without any change below them"),
                        Page.settings(selectedMatcherId, selectedGeneratorId, "/tree-diff/" + id),
                        Page.theme(),
                        Page.help(
                            new Page.Shortcut("n", "Next change"),
                            new Page.Shortcut("p", "Previous change"),
                            new Page.Shortcut("↑ / ↓", "Previous / next node"),
                            new Page.Shortcut("← / →", "Collapse / expand the node"),
                            new Page.Shortcut("m", "Other position of a moved node"),
                            new Page.Shortcut("Esc", "Clear the selected node"),
                            Page.TOP, Page.BOTTOM,
                            Page.SEARCH, Page.SEARCH_NEXT,
                            Page.NEXT_FILE, Page.PREVIOUS_FILE, Page.LIST, Page.QUIT),
                        Page.navigation(true)
                    ),
                    div(
                        div(
                            Page.paneHeader("Before", srcPath, srcFile),
                            Page.paneHeader("After", dstPath, dstFile)
                        ).withClass("tree-headers"),
                        div(div().withId("tree-rows"))
                                .withId("tree").withClass("scroll-area").attr("tabindex", "0")
                                .attr("role", "tree").attr("aria-label", "Trees of both files"),
                        div("Select a node to see its mapping.").withId("node-details").attr("aria-live", "polite")
                    ).withClasses("pane", "tree-pane"),
                    div(
                        div(div().withId("left-container").withClass("editor")).withClass("pane"),
                        div(div().withId("right-container").withClass("editor")).withClass("pane")
                    ).withClass("panes")
                ).withClasses("page", "fill"),
                script(rawHtml(json(srcFile, diff, id))).withId("tree-data").withType("application/json"),
                script().withSrc("/monaco/min/vs/loader.js"),
                script().withSrc("/dist/tree-diff.js")
            )
        ).withLang("en");
    }

    /**
     * The data of the page. A row is an array: depth, whether a change starts there, whether the
     * label is updated, source node, destination node, and row of the other position of a moved
     * node or -1. A node is null or an array: type, label, start and end offsets.
     */
    private static String json(File file, Diff diff, int id) throws IOException {
        AlignedTrees trees = new AlignedTrees(diff);
        StringWriter out = new StringWriter();
        JsonWriter json = new JsonWriter(out);
        json.setHtmlSafe(true); // no </script> in the labels
        json.beginObject();
        json.name("file").value(file.getName());
        json.name("left").value("/left/" + id);
        json.name("right").value("/right/" + id);
        json.name("rows").beginArray();
        for (AlignedTrees.Row row : trees.rows()) {
            json.beginArray();
            json.value(row.depth()).value(row.change()).value(row.updated());
            writeNode(json, row.src());
            writeNode(json, row.dst());
            json.value(trees.otherRow(row));
            json.endArray();
        }
        json.endArray();
        json.endObject();
        return out.toString();
    }

    private static void writeNode(JsonWriter json, Tree node) throws IOException {
        if (node == null) {
            json.nullValue();
            return;
        }
        json.beginArray();
        json.value(node.getType().name).value(node.getLabel()).value(node.getPos()).value(node.getEndPos());
        json.endArray();
    }
}
