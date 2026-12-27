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

package com.github.gumtreediff.client.diff;

import com.github.gumtreediff.io.DirectoryComparator;
import com.github.gumtreediff.utils.Pair;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * A changed file of the compared folders. A file that exists on one side only is null on the
 * other one.
 */
public record FileEntry(Status status, File src, File dst, String srcName, String dstName, String note,
                        boolean binary) {
    public enum Status { MODIFIED, RENAMED, MOVED, DELETED, ADDED }

    /** The changed files, in the order of webdiff. */
    public static List<FileEntry> of(DirectoryComparator comparator) {
        List<FileEntry> entries = new ArrayList<>();
        for (Pair<File, File> pair : comparator.getModifiedFiles()) {
            String similarity = comparator.getSimilarity(pair).isPresent()
                    ? comparator.getSimilarity(pair).getAsInt() + "%" : "";
            entries.add(create(comparator, similarity.isEmpty() ? Status.MODIFIED : Status.RENAMED,
                    pair.first, pair.second, similarity));
        }
        for (Pair<File, File> pair : comparator.getMovedFiles())
            entries.add(create(comparator, Status.MOVED, pair.first, pair.second, ""));
        for (File file : comparator.getDeletedFiles())
            entries.add(create(comparator, Status.DELETED, file, null, ""));
        for (File file : comparator.getAddedFiles())
            entries.add(create(comparator, Status.ADDED, null, file, ""));
        return entries;
    }

    private static FileEntry create(DirectoryComparator comparator, Status status, File src, File dst, String note) {
        boolean binary = src != null && comparator.isBinary(src) || dst != null && comparator.isBinary(dst);
        return new FileEntry(status, src, dst, name(comparator, comparator.getSrc(), src),
                name(comparator, comparator.getDst(), dst), note, binary);
    }

    /** Path of a file in its folder, or as it was given when two files are compared. */
    private static String name(DirectoryComparator comparator, Path root, File file) {
        if (file == null)
            return "";
        return comparator.isDirMode() ? root.relativize(file.toPath()).toString() : file.getPath();
    }

    public String describe() {
        String name = srcName.isEmpty() || srcName.equals(dstName) || dstName.isEmpty()
                ? (dstName.isEmpty() ? srcName : dstName) : srcName + " → " + dstName;
        return name + (note.isEmpty() ? "" : "  " + note) + (binary ? "  (binary)" : "");
    }
}
