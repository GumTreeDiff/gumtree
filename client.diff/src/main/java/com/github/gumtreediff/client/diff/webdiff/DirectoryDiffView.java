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

package com.github.gumtreediff.client.diff.webdiff;

import com.github.gumtreediff.gen.TreeGenerators;
import com.github.gumtreediff.utils.Pair;
import com.github.gumtreediff.io.DirectoryComparator;

import j2html.tags.DomContent;
import j2html.tags.Tag;
import j2html.tags.specialized.HtmlTag;
import j2html.utils.EscapeUtil;

import java.io.File;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static j2html.TagCreator.*;

public class DirectoryDiffView {

    public static HtmlTag build(DirectoryComparator comparator) {
        return html(
            Page.head(script().withSrc("/dist/dragdrop.js").attr("defer", "defer")),
            body(
                div(
                    Page.toolbar(Page.theme(), Page.help(Page.TOP, Page.BOTTOM, Page.QUIT), Page.navigation(false)),
                    div(
                        card("Modified files", comparator.getModifiedFiles().size(), null,
                            ModifiedFiles.build(comparator.getModifiedFiles(), comparator)),
                        iff(!comparator.getDeletedFiles().isEmpty() && !comparator.getAddedFiles().isEmpty(),
                            p(text("Renamed or moved files? Drag a deleted file onto an added one, "
                                    + "or the other way around, to compare them."))
                                    .withClass("pair-hint")),
                        card("Deleted files", comparator.getDeletedFiles().size(), "deleted",
                            draggableFiles(comparator.getDeletedFiles(), comparator.getSrc(), "deleted")),
                        card("Added files", comparator.getAddedFiles().size(), "added",
                            draggableFiles(comparator.getAddedFiles(), comparator.getDst(), "added"))
                    ).withClass("cards")
                ).withClasses("page", "narrow")
            )).withLang("en");
    }

    /** A card listing files, with a muted heading and a short note instead of the list when there are none. */
    private static Tag card(String title, int count, String kind, DomContent files) {
        return section(
            h2(text(title + " "), span(String.valueOf(count)).withClass("count")),
            count > 0 ? files : p("No " + title.toLowerCase()).withClass("empty-note")
        ).withClasses("card", kind, iff(count == 0, "empty"));
    }

    private static class ModifiedFiles {

        public static Tag build(List<Pair<File, File>> files, DirectoryComparator comparator) {
            return table(
                tbody(
                    each(files, (id, file) -> {
                        String srcRelPath = comparator.getSrc().toAbsolutePath()
                                .relativize(file.first.toPath().toAbsolutePath()).toString();
                        String dstRelPath = comparator.getDst().toAbsolutePath()
                                .relativize(file.second.toPath().toAbsolutePath()).toString();
                        boolean isRenamed = !srcRelPath.equals(dstRelPath);
                        boolean hasTree = TreeGenerators.getInstance().hasGeneratorForFile(file.first.getAbsolutePath());
                        // The file name opens the best view available.
                        String best = (hasTree ? "/tree-diff/" : "/text-diff/") + id;
                        return tr(
                            td(
                                a(isRenamed
                                    ? join(path(srcRelPath), span(" → ").withClass("arrow"), path(dstRelPath))
                                    : path(srcRelPath)
                                ).withHref(best).withClass("file-link")
                            ),
                            td(
                                iff(isRenamed,
                                    button("Unpair").withType("button").withClass("btn")
                                            .withTitle("Show them as a deleted and an added file again")
                                            .attr("onclick", "unpairFiles(" + id + ")")),
                                div(
                                    treeView("Tree diff", "/tree-diff/" + id, hasTree, true),
                                    a("Text diff").withHref("/text-diff/" + id).withClass("btn"),
                                    treeView("Edit script", "/edit-script/" + id, hasTree, false)
                                ).withClass("btn-group")
                            ).withClass("actions")
                        );
                    })
                )
            ).withClass("files");
        }

        /**
         * Link to a view computed from the trees of the files, or the same button disabled
         * when no tree generator handles them, so that the button groups stay aligned.
         */
        private static DomContent treeView(String label, String href, boolean hasTree, boolean primary) {
            if (hasTree)
                return a(label).withHref(href).withClasses("btn", iff(primary, "primary"));
            return span(label).withClasses("btn", "disabled").attr("aria-disabled", "true")
                    .withTitle("No tree generator handles this type of file");
        }
    }

    /**
     * A relative path, its folder dimmed so that the file names stand out. Long paths
     * may wrap after each separator.
     */
    private static DomContent path(String relPath) {
        int slash = relPath.lastIndexOf(File.separatorChar);
        String[] folders = relPath.substring(0, slash + 1).split("(?<=" + Pattern.quote(File.separator) + ")");
        return span(
            // Each folder followed by a line break opportunity (join would add spaces between them).
            iff(slash >= 0, span(each(List.of(folders), folder -> rawHtml(EscapeUtil.escape(folder) + "<wbr>")))
                    .withClass("dir")),
            span(relPath.substring(slash + 1)).withClass("name")
        ).withClass("file-path");
    }

    /** Deleted or added files, which can be dragged onto each other to pair them. */
    private static Tag draggableFiles(Set<File> files, Path root, String side) {
        return table(
            tbody(
                each(files, file -> {
                    String relPath = root.relativize(file.toPath()).toString();
                    return tr(
                        td(span("⠿").withClass("handle").attr("aria-hidden", "true"), path(relPath)),
                        td(
                            a("View").withHref("/view/" + side + "?path=" + URLEncoder.encode(relPath,
                                    StandardCharsets.UTF_8)).withClass("btn").attr("draggable", "false")
                        ).withClass("actions")
                    ).attr("draggable", "true")
                     .attr("data-path", relPath)
                     .attr("data-side", side)
                     .withClass("draggable-file");
                })
            )
        ).withClass("files");
    }
}
