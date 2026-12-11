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

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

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
                            iff(comparator.getModifiedFiles().size() > 0,
                                ModifiedFiles.build(comparator.getModifiedFiles(), comparator))),
                        card("Deleted files", comparator.getDeletedFiles().size(), "deleted",
                            iff(comparator.getDeletedFiles().size() > 0,
                                draggableFiles(comparator.getDeletedFiles(), comparator.getSrc(), "deleted"))),
                        card("Added files", comparator.getAddedFiles().size(), "added",
                            iff(comparator.getAddedFiles().size() > 0,
                                draggableFiles(comparator.getAddedFiles(), comparator.getDst(), "added")))
                    ).withClass("cards")
                ).withClasses("page", "narrow")
            )).withLang("en");
    }

    private static Tag card(String title, int count, String kind, DomContent content) {
        return section(
            h2(text(title + " "), span(String.valueOf(count)).withClass("count")),
            content
        ).withClass(kind == null ? "card" : "card " + kind);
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
                        return tr(
                            td(
                                isRenamed
                                    ? join(text(srcRelPath), rawHtml(" &rarr; "), text(dstRelPath))
                                    : text(srcRelPath)
                            ),
                            td(
                                div(
                                    iff(TreeGenerators.getInstance().hasGeneratorForFile(file.first.getAbsolutePath()),
                                            a("Tree diff").withHref("/tree-diff/" + id).withClasses("btn", "primary")),
                                    a("Text diff").withHref("/text-diff/" + id).withClass("btn"),
                                    a("Edit script").withHref("/edit-script/" + id).withClass("btn")
                                ).withClass("btn-group"),
                                iff(isRenamed,
                                    button("unpair").withType("button").withClasses("btn", "warning")
                                            .attr("onclick", "unpairFiles(" + id + ")"))
                            ).withClass("actions")
                        );
                    })
                )
            ).withClass("files");
        }
    }

    /** Deleted or added files, which can be dragged onto each other to pair them. */
    private static Tag draggableFiles(Set<File> files, Path root, String side) {
        return table(
            tbody(
                each(files, file -> {
                    String relPath = root.relativize(file.toPath()).toString();
                    return tr(
                        td(relPath)
                    ).attr("draggable", "true")
                     .attr("data-path", relPath)
                     .attr("data-side", side)
                     .withClass("draggable-file");
                })
            )
        ).withClass("files");
    }
}
