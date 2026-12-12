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
import java.util.Arrays;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.Pattern;

import static j2html.TagCreator.*;

public class DirectoryDiffView {

    private static final String SEPARATOR = Pattern.quote(File.separator);

    public static HtmlTag build(DirectoryComparator comparator) {
        List<Pair<File, File>> moved = comparator.getMovedFiles();
        return html(
            Page.head(script().withSrc("/dist/dragdrop.js").attr("defer", "defer")),
            body(
                div(
                    Page.toolbar(Page.brand(), Page.theme(), Page.help(Page.TOP, Page.BOTTOM, Page.QUIT),
                            Page.navigation(false)),
                    div(
                        card("Modified files", comparator.getModifiedFiles().size(), null,
                            ModifiedFiles.build(comparator.getModifiedFiles(), comparator)),
                        iff(!moved.isEmpty(),
                            card("Moved or renamed files", moved.size(), "moved", movedFiles(moved, comparator))),
                        iff(!comparator.getDeletedFiles().isEmpty() && !comparator.getAddedFiles().isEmpty(),
                            p(text("Renamed or moved files? Drag a deleted file onto an added one, "
                                    + "or the other way around, to compare them."))
                                    .withClass("pair-hint")),
                        card("Deleted files", comparator.getDeletedFiles().size(), "deleted",
                            draggableFiles(comparator.getDeletedFiles(), comparator.getSrc(), "deleted", comparator)),
                        card("Added files", comparator.getAddedFiles().size(), "added",
                            draggableFiles(comparator.getAddedFiles(), comparator.getDst(), "added", comparator))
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
                        String srcRelPath = relativePath(comparator.getSrc(), file.first);
                        String dstRelPath = relativePath(comparator.getDst(), file.second);
                        boolean isRenamed = !srcRelPath.equals(dstRelPath);
                        boolean hasTree = TreeGenerators.getInstance().hasGeneratorForFile(file.first.getAbsolutePath());
                        boolean hasText = !comparator.isBinary(file.first) && !comparator.isBinary(file.second);
                        boolean isImage = !hasText && ImageView.isImage(file.first) && ImageView.isImage(file.second);
                        DomContent path = isRenamed ? renamedPath(srcRelPath, dstRelPath) : path(srcRelPath);
                        OptionalInt similarity = comparator.getSimilarity(file);
                        // The file name opens the best view available.
                        String best = hasTree && hasText ? "/tree-diff/" + id : hasText ? "/text-diff/" + id
                                : isImage ? "/image-diff/" + id : null;
                        return tr(
                            td(
                                best == null ? path : a(path).withHref(best).withClass("file-link"),
                                iff(isRenamed, badge(renameKind(srcRelPath, dstRelPath), null)),
                                similarity.isPresent() ? badge(similarity.getAsInt() + "%",
                                        "Similarity of their lines, which paired them automatically") : null,
                                iff(!hasText, badge(isImage ? "image" : "binary", null))
                            ),
                            td(
                                iff(isRenamed,
                                    button("Unpair").withType("button").withClass("btn")
                                            .withTitle("Show them as a deleted and an added file again")
                                            .attr("onclick", "unpairFiles(" + id + ")")),
                                views(id, hasTree, hasText, isImage)
                            ).withClass("actions")
                        );
                    })
                )
            ).withClass("files");
        }

        /**
         * The views that apply to a modified file, the main one first and primary: tree diff, text
         * diff and edit script for code, the text diff alone for other text files, the image diff
         * for images, and the files as they are for other binary files.
         */
        private static DomContent views(int id, boolean hasTree, boolean hasText, boolean isImage) {
            if (hasTree && hasText)
                return div(
                    a("Tree diff").withHref("/tree-diff/" + id).withClasses("btn", "primary"),
                    a("Text diff").withHref("/text-diff/" + id).withClass("btn"),
                    a("Edit script").withHref("/edit-script/" + id).withClass("btn")
                ).withClass("btn-group");
            if (hasText)
                return a("Text diff").withHref("/text-diff/" + id).withClasses("btn", "primary");
            if (isImage)
                return a("Image diff").withHref("/image-diff/" + id).withClasses("btn", "primary");
            return div(
                a("Open old").withHref("/raw/left/" + id).withTarget("_blank").withClass("btn"),
                a("Open new").withHref("/raw/right/" + id).withTarget("_blank").withClasses("btn", "primary")
            ).withClass("btn-group");
        }
    }

    /** Files moved or renamed without changes: nothing to compare, only the file to view. */
    private static Tag movedFiles(List<Pair<File, File>> files, DirectoryComparator comparator) {
        return table(
            tbody(
                each(files, file -> {
                    String srcRelPath = relativePath(comparator.getSrc(), file.first);
                    String dstRelPath = relativePath(comparator.getDst(), file.second);
                    return tr(
                        td(renamedPath(srcRelPath, dstRelPath), badge(renameKind(srcRelPath, dstRelPath), null),
                                binaryBadge(file.second, comparator)),
                        td(viewButton("moved", file.second, dstRelPath, comparator)).withClass("actions")
                    );
                })
            )
        ).withClass("files");
    }

    /**
     * View of a single file (side deleted, added or moved): as code, as an image, or, for other
     * binary files, opened as it is by the browser.
     */
    private static DomContent viewButton(String side, File file, String relPath, DirectoryComparator comparator) {
        String query = side + "?path=" + URLEncoder.encode(relPath, StandardCharsets.UTF_8);
        if (!comparator.isBinary(file))
            return a("View").withHref("/view/" + query).withClass("btn").attr("draggable", "false");
        if (ImageView.isImage(file))
            return a("View").withHref("/image/" + query).withClass("btn").attr("draggable", "false");
        return a("Open").withHref("/raw/" + query).withTarget("_blank").withClass("btn").attr("draggable", "false")
                .withTitle("Open the file as it is");
    }

    private static String relativePath(Path root, File file) {
        return root.toAbsolutePath().relativize(file.toPath().toAbsolutePath()).toString();
    }

    /** The image or binary badge of a binary file, or nothing. */
    private static DomContent binaryBadge(File file, DirectoryComparator comparator) {
        if (!comparator.isBinary(file))
            return null;
        return badge(ImageView.isImage(file) ? "image" : "binary", null);
    }

    /** Small label after a path, with an explanation as tooltip when not null. */
    private static DomContent badge(String label, String title) {
        return span(label).withClass("badge").withCondTitle(title != null, title);
    }

    /** What changed in the path of a file: its folder, its name, or both. */
    private static String renameKind(String srcRelPath, String dstRelPath) {
        File src = new File(srcRelPath);
        File dst = new File(dstRelPath);
        boolean sameName = src.getName().equals(dst.getName());
        boolean sameFolder = String.valueOf(src.getParent()).equals(String.valueOf(dst.getParent()));
        if (sameName)
            return "moved";
        return sameFolder ? "renamed" : "moved + renamed";
    }

    /**
     * A relative path, its folder dimmed so that the file names stand out. Long paths
     * may wrap after each separator.
     */
    private static DomContent path(String relPath) {
        int slash = relPath.lastIndexOf(File.separatorChar);
        return span(
            iff(slash >= 0, folders(relPath.substring(0, slash + 1))),
            span(relPath.substring(slash + 1)).withClass("name")
        ).withClass("file-path");
    }

    /**
     * A path that changed, written like git does: the common folders around the part that changed,
     * which is emphasized between braces, as in src/{old → new}/Foo.java or src/{Foo.java → Bar.java}.
     */
    private static DomContent renamedPath(String srcRelPath, String dstRelPath) {
        String[] src = srcRelPath.split(SEPARATOR);
        String[] dst = dstRelPath.split(SEPARATOR);
        int min = Math.min(src.length, dst.length);
        int prefix = 0;
        while (prefix < min - 1 && src[prefix].equals(dst[prefix]))
            prefix++;
        int suffix = 0;
        while (suffix < min - prefix && src[src.length - 1 - suffix].equals(dst[dst.length - 1 - suffix]))
            suffix++;
        String sep = File.separator;
        String before = String.join(sep, Arrays.copyOfRange(src, prefix, src.length - suffix));
        String after = String.join(sep, Arrays.copyOfRange(dst, prefix, dst.length - suffix));
        String common = String.join(sep, Arrays.copyOfRange(src, 0, prefix));
        String[] end = Arrays.copyOfRange(src, src.length - suffix, src.length);
        return span(
            iff(prefix > 0, folders(common + sep)),
            span(
                span("{").withClass("arrow"), text(before), span(" → ").withClass("arrow"), text(after),
                span("}").withClass("arrow")
            ).withClass("change"),
            suffix == 0 ? null : span(
                end.length > 1 ? folders(sep + String.join(sep, Arrays.copyOf(end, end.length - 1)) + sep)
                        : span(sep).withClass("dir"),
                span(end[end.length - 1]).withClass("name"))
        ).withClass("file-path");
    }

    /** Dimmed folders, each followed by a line break opportunity (join would add spaces between them). */
    private static DomContent folders(String folders) {
        String[] parts = folders.split("(?<=" + SEPARATOR + ")");
        return span(each(List.of(parts), folder -> rawHtml(EscapeUtil.escape(folder) + "<wbr>"))).withClass("dir");
    }

    /** Deleted or added files, which can be dragged onto each other to pair them. */
    private static Tag draggableFiles(Set<File> files, Path root, String side, DirectoryComparator comparator) {
        return table(
            tbody(
                each(files, file -> {
                    String relPath = root.relativize(file.toPath()).toString();
                    return tr(
                        td(span("⠿").withClass("handle").attr("aria-hidden", "true"), path(relPath),
                                binaryBadge(file, comparator)),
                        td(viewButton(side, file, relPath, comparator)).withClass("actions")
                    ).attr("draggable", "true")
                     .attr("data-path", relPath)
                     .attr("data-side", side)
                     .withClass("draggable-file");
                })
            )
        ).withClass("files");
    }
}
