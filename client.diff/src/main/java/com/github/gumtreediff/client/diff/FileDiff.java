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

import com.github.gumtreediff.actions.Diff;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * The diff of a changed file: a tree diff when both versions can be parsed, else a diff of their lines.
 *
 * @param notice why the lines are compared although the file exists on both sides, or an empty string
 */
public record FileDiff(AlignedDiff diff, String notice) {
    /** Computes the tree diff of two files. */
    @FunctionalInterface
    public interface Differ {
        Diff compute(String src, String dst) throws IOException;
    }

    /** Computes the diff of a file, which must not be binary. */
    public static FileDiff of(FileEntry entry, Differ differ) throws IOException {
        String src = read(entry.src());
        String dst = read(entry.dst());
        String notice = "";
        if (entry.status() == FileEntry.Status.MODIFIED || entry.status() == FileEntry.Status.RENAMED) {
            try {
                Diff diff = differ.compute(entry.src().getPath(), entry.dst().getPath());
                return new FileDiff(new AlignedDiff(src, dst, diff), "");
            } catch (UnsupportedOperationException e) {
                notice = "line diff: no tree generator";
            } catch (IOException | RuntimeException e) {
                notice = "line diff: cannot parse the files";
            }
        }
        return new FileDiff(new AlignedDiff(src, dst), notice);
    }

    private static String read(File file) throws IOException {
        return file == null ? "" : new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }
}
