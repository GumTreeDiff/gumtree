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

import com.github.gumtreediff.gen.TreeGenerators;
import com.github.gumtreediff.io.DirectoryComparator;
import com.github.gumtreediff.utils.Pair;
import j2html.tags.DomContent;

import java.io.File;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static j2html.TagCreator.*;

/**
 * Links from the page of a changed file to the previous and next ones, in the order of the file
 * list. The binary files that no page shows are skipped.
 */
final class FileNavigation {

    /** Page of a changed file, identified by its new version, or its old one when it is deleted. */
    private record Entry(File file, String path, String url) {}

    private static final String DEFAULT_VIEW = "code-diff";

    private static final Set<String> VIEWS = Set.of(DEFAULT_VIEW, "tree-diff", "text-diff");

    private FileNavigation() {}

    /** The view given by the "view" parameter of a page, or the default one when missing or unknown. */
    static String chosenView(String parameter) {
        return parameter != null && VIEWS.contains(parameter) ? parameter : DEFAULT_VIEW;
    }

    /** Indicates if a modified file can be parsed, and so has a code diff and a tree diff. */
    static boolean hasTree(Pair<File, File> pair) {
        return TreeGenerators.getInstance().hasGeneratorForFile(pair.first.getAbsolutePath());
    }

    /** Adds the chosen view to the address of a page that does not have it, for its own file buttons. */
    private static String withView(String url, String view) {
        if (view.equals(DEFAULT_VIEW))
            return url;
        return url + (url.contains("?") ? "&" : "?") + "view=" + view;
    }

    /**
     * Previous and next file buttons, around the position of the given file, or nothing when there
     * is no other file. The modified files are opened in the given view when it applies to them, and
     * the other pages receive it so that it is used again after them.
     */
    static DomContent build(DirectoryComparator comparator, File current, String view) {
        List<Entry> entries = entries(comparator, view);
        int index = 0;
        while (index < entries.size() && !entries.get(index).file().equals(current))
            index++;
        if (entries.size() < 2 || index == entries.size())
            return null;
        return div(
            link("←", "previous-file", "Previous file (P)", index > 0 ? entries.get(index - 1) : null),
            span((index + 1) + " / " + entries.size()).withClasses("btn", "position"),
            link("→", "next-file", "Next file (N)",
                    index < entries.size() - 1 ? entries.get(index + 1) : null)
        ).withClasses("btn-group", "file-navigation");
    }

    /** A button opening an entry, disabled when it is null. */
    private static DomContent link(String label, String id, String title, Entry entry) {
        if (entry == null)
            return span(label).withClass("btn").attr("aria-disabled", "true").withTitle(title);
        return a(label).withId(id).withHref(entry.url()).withClass("btn").withTitle(title + ": " + entry.path())
                .attr("aria-label", title + ": " + entry.path());
    }

    private static List<Entry> entries(DirectoryComparator comparator, String view) {
        List<Entry> entries = new ArrayList<>();
        List<Pair<File, File>> modified = comparator.getModifiedFiles();
        for (int id = 0; id < modified.size(); id++)
            add(entries, comparator.getDst(), modified.get(id).second, modifiedUrl(comparator, id, view));
        for (Pair<File, File> pair : comparator.getMovedFiles())
            addSingle(entries, comparator, comparator.getDst(), pair.second, "moved", view);
        addSingles(entries, comparator, comparator.getDeletedFiles(), comparator.getSrc(), "deleted", view);
        addSingles(entries, comparator, comparator.getAddedFiles(), comparator.getDst(), "added", view);
        return entries;
    }

    private static void addSingles(List<Entry> entries, DirectoryComparator comparator, Set<File> files,
                                   Path root, String side, String view) {
        for (File file : files)
            addSingle(entries, comparator, root, file, side, view);
    }

    private static void addSingle(List<Entry> entries, DirectoryComparator comparator, Path root, File file,
                                  String side, String view) {
        String url = singleUrl(comparator, side, file, WebDiff.displayPath(root, file));
        add(entries, root, file, url == null ? null : withView(url, view));
    }

    private static void add(List<Entry> entries, Path root, File file, String url) {
        if (url != null)
            entries.add(new Entry(file, WebDiff.displayPath(root, file), url));
    }

    /**
     * Page of a modified file: the given view (code-diff, tree-diff or text-diff) when it
     * applies, the best one otherwise, or null for the binary files that no page shows.
     */
    static String modifiedUrl(DirectoryComparator comparator, int id, String view) {
        Pair<File, File> pair = comparator.getModifiedFiles().get(id);
        if (comparator.isBinary(pair.first) || comparator.isBinary(pair.second))
            return ImageView.isImage(pair.first) && ImageView.isImage(pair.second)
                    ? withView("/image-diff/" + id, view) : null;
        return hasTree(pair) ? "/" + view + "/" + id : withView("/text-diff/" + id, view);
    }

    /**
     * Page of a deleted, added or moved file, given its path relative to its folder, or null for
     * the binary files that no page shows.
     */
    static String singleUrl(DirectoryComparator comparator, String side, File file, String relPath) {
        String query = side + "?path=" + URLEncoder.encode(relPath, StandardCharsets.UTF_8);
        if (!comparator.isBinary(file))
            return "/view/" + query;
        return ImageView.isImage(file) ? "/image/" + query : null;
    }
}
