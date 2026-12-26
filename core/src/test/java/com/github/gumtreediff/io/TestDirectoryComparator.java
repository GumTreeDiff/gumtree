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

package com.github.gumtreediff.io;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class TestDirectoryComparator {
    @TempDir
    Path dir;

    private Path left;

    private Path right;

    @BeforeEach
    public void setUp() throws IOException {
        left = Files.createDirectory(dir.resolve("left"));
        right = Files.createDirectory(dir.resolve("right"));
    }

    @Test
    public void testDirectoryComparatorOnTwoFiles() throws IOException {
        Path src = left.resolve("before");
        Path dst = right.resolve("after");
        write(src, "before");
        write(dst, "after");
        DirectoryComparator cmp = new DirectoryComparator(src.toString(), dst.toString());
        cmp.compare();
        assertTrue(cmp.getModifiedFiles().size() == 1);
        assertTrue(cmp.getModifiedFiles().get(0).first.getName().equals("before"));
        assertTrue(cmp.getModifiedFiles().get(0).second.getName().equals("after"));
    }

    @Test
    public void testDirectoryComparatorOnTwoFolders() throws IOException {
        DirectoryComparator cmp = compareFolders();
        assertTrue(cmp.getModifiedFiles().size() == 1);
        assertTrue(cmp.getModifiedFiles().get(0).first.getName().equals("modified"));
        assertTrue(cmp.getModifiedFiles().get(0).second.getName().equals("modified"));
        assertTrue(cmp.getDeletedFiles().size() == 2);
        assertTrue(cmp.getAddedFiles().size() == 2);
    }

    @Test
    public void testDirectoryComparatorOnNonExistentFiles() throws IOException {
        Path file = left.resolve("file");
        write(file, "content");
        String missing = left.resolve("missing").toString();
        assertThrows(IllegalArgumentException.class, () -> new DirectoryComparator(missing, file.toString()));
        assertThrows(IllegalArgumentException.class, () -> new DirectoryComparator(file.toString(), missing));
    }

    @Test
    public void testDirectoryComparatorOnFileAndFolder() throws IOException {
        Path file = left.resolve("file");
        write(file, "content");
        assertThrows(IllegalArgumentException.class,
                () -> new DirectoryComparator(right.toString(), file.toString()));
        assertThrows(IllegalArgumentException.class,
                () -> new DirectoryComparator(file.toString(), right.toString()));
    }

    @Test
    public void testPairAndUnpairFiles() throws IOException {
        DirectoryComparator cmp = compareFolders();
        assertEquals(1, cmp.getModifiedFiles().size());
        assertEquals(2, cmp.getDeletedFiles().size());
        assertEquals(2, cmp.getAddedFiles().size());

        File srcFile = cmp.getDeletedFiles().stream()
                .filter(f -> f.getName().equals("renamedLeft")).findFirst().get();
        File dstFile = cmp.getAddedFiles().stream()
                .filter(f -> f.getName().equals("renamedRight")).findFirst().get();

        cmp.pairFiles(srcFile, dstFile);
        assertEquals(2, cmp.getModifiedFiles().size());
        assertEquals(1, cmp.getDeletedFiles().size());
        assertEquals(1, cmp.getAddedFiles().size());
        assertEquals("renamedLeft", cmp.getModifiedFiles().get(1).first.getName());
        assertEquals("renamedRight", cmp.getModifiedFiles().get(1).second.getName());

        cmp.unpairFiles(1);
        assertEquals(1, cmp.getModifiedFiles().size());
        assertEquals(2, cmp.getDeletedFiles().size());
        assertEquals(2, cmp.getAddedFiles().size());
    }

    @Test
    public void testPairFilesInvalidArguments() throws IOException {
        DirectoryComparator cmp = compareFolders();

        File validDeleted = cmp.getDeletedFiles().iterator().next();
        File validAdded = cmp.getAddedFiles().iterator().next();

        assertThrows(IllegalArgumentException.class, () ->
                cmp.pairFiles(new File("nonexistent"), validAdded));
        assertThrows(IllegalArgumentException.class, () ->
                cmp.pairFiles(validDeleted, new File("nonexistent")));
        assertThrows(IllegalArgumentException.class, () ->
                cmp.unpairFiles(-1));
        assertThrows(IllegalArgumentException.class, () ->
                cmp.unpairFiles(999));
    }

    @Test
    public void testFilesAreSortedAndHiddenFilesSkipped() throws IOException {
        for (String file : List.of("c", "a", "b/z", "b/y", ".hidden", ".git/config"))
            write(left.resolve(file), "left");
        for (String file : List.of("c", "a", "b/z", "b/y", "f", "e", "d/x", ".hidden"))
            write(right.resolve(file), "right");
        write(left.resolve("deleted2"), "same");
        write(left.resolve("deleted1"), "same");
        // Same size, different content: modified. Same content: not listed.
        write(left.resolve("b/w"), "abcd");
        write(right.resolve("b/w"), "abce");
        write(left.resolve("unchanged"), "same");
        write(right.resolve("unchanged"), "same");

        DirectoryComparator cmp = new DirectoryComparator(left.toString(), right.toString());
        cmp.compare();
        assertEquals(List.of("a", "b/w", "b/y", "b/z", "c"),
                cmp.getModifiedFiles().stream().map(pair -> relative(left, pair.first)).toList());
        assertEquals(List.of("deleted1", "deleted2"),
                cmp.getDeletedFiles().stream().map(file -> relative(left, file)).toList());
        assertEquals(List.of("d/x", "e", "f"),
                cmp.getAddedFiles().stream().map(file -> relative(right, file)).toList());
    }

    /** Compares two folders with a modified file, two deleted ones, two added ones and an unchanged one. */
    private DirectoryComparator compareFolders() throws IOException {
        write(left.resolve("same"), "same");
        write(right.resolve("same"), "same");
        write(left.resolve("modified"), "before");
        write(right.resolve("modified"), "after");
        write(left.resolve("deleted"), "deleted");
        write(right.resolve("added"), "added");
        write(left.resolve("renamedLeft"), "");
        write(right.resolve("renamedRight"), "");
        DirectoryComparator cmp = new DirectoryComparator(left.toString(), right.toString());
        cmp.compare();
        return cmp;
    }

    private static void write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private static String relative(Path root, File file) {
        return root.relativize(file.toPath()).toString().replace(File.separatorChar, '/');
    }
}
