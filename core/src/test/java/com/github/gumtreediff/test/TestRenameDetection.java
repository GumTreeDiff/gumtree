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

package com.github.gumtreediff.test;

import com.github.gumtreediff.io.DirectoryComparator;
import com.github.gumtreediff.utils.Pair;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.OptionalInt;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

public class TestRenameDetection {

    @TempDir
    Path dir;

    private Path left;

    private Path right;

    @BeforeEach
    public void setUp() {
        left = dir.resolve("left");
        right = dir.resolve("right");
    }

    @Test
    public void identicalFileIsMoved() throws IOException {
        write(left.resolve("a/Foo.java"), lines(10, "line"));
        write(right.resolve("b/Foo.java"), lines(10, "line"));
        DirectoryComparator cmp = compare(50);
        assertEquals(List.of("a/Foo.java -> b/Foo.java"), pairs(cmp.getMovedFiles()));
        assertTrue(cmp.getModifiedFiles().isEmpty());
        assertTrue(cmp.getDeletedFiles().isEmpty());
        assertTrue(cmp.getAddedFiles().isEmpty());
    }

    @Test
    public void similarFileIsModifiedWithItsSimilarity() throws IOException {
        write(left.resolve("Old.java"), lines(10, "line"));
        write(right.resolve("New.java"), lines(8, "line") + "changed 1\nchanged 2\n");
        DirectoryComparator cmp = compare(50);
        assertEquals(List.of("Old.java -> New.java"), pairs(cmp.getModifiedFiles()));
        assertEquals(OptionalInt.of(80), cmp.getSimilarity(cmp.getModifiedFiles().get(0)));
        assertTrue(cmp.getMovedFiles().isEmpty());
    }

    @Test
    public void filesBelowThresholdStayDeletedAndAdded() throws IOException {
        write(left.resolve("Old.java"), lines(10, "line"));
        write(right.resolve("New.java"), lines(4, "line") + lines(6, "other"));
        DirectoryComparator cmp = compare(50);
        assertTrue(cmp.getModifiedFiles().isEmpty());
        assertEquals(1, cmp.getDeletedFiles().size());
        assertEquals(1, cmp.getAddedFiles().size());
    }

    @Test
    public void mostSimilarFileWins() throws IOException {
        write(left.resolve("Old.java"), lines(10, "line"));
        write(right.resolve("Close.java"), lines(9, "line") + "x\n");
        write(right.resolve("Far.java"), lines(6, "line") + lines(4, "y"));
        DirectoryComparator cmp = compare(50);
        assertEquals(List.of("Old.java -> Close.java"), pairs(cmp.getModifiedFiles()));
        assertEquals(List.of("Far.java"), names(cmp.getAddedFiles()));
    }

    @Test
    public void similarFilesNeedTheSameExtension() throws IOException {
        write(left.resolve("Old.java"), lines(10, "line"));
        write(right.resolve("New.kt"), lines(9, "line") + "x\n");
        DirectoryComparator cmp = compare(50);
        assertTrue(cmp.getModifiedFiles().isEmpty());
    }

    @Test
    public void lineEndingsAndBlankLinesDoNotCount() throws IOException {
        write(left.resolve("Old.txt"), lines(10, "line"));
        write(right.resolve("New.txt"), lines(10, "line").replace("\n", "\r\n\r\n"));
        DirectoryComparator cmp = compare(50);
        assertEquals(OptionalInt.of(100), cmp.getSimilarity(cmp.getModifiedFiles().get(0)));
    }

    @Test
    public void ambiguousIdenticalFilesArePairedByNameOnly() throws IOException {
        String content = lines(10, "same");
        write(left.resolve("a/One.txt"), content);
        write(left.resolve("a/Two.txt"), content);
        write(right.resolve("b/One.txt"), content);
        write(right.resolve("b/Three.txt"), content);
        DirectoryComparator cmp = compare(50);
        assertEquals(List.of("a/One.txt -> b/One.txt"), pairs(cmp.getMovedFiles()));
        assertEquals(List.of("Two.txt"), names(cmp.getDeletedFiles()));
        assertEquals(List.of("Three.txt"), names(cmp.getAddedFiles()));
    }

    @Test
    public void emptyAndTinyFilesAreNotPairedByCoincidence() throws IOException {
        write(left.resolve("empty.py"), "");
        write(right.resolve("other.py"), "");
        write(left.resolve("tiny.py"), "pass\n");
        write(right.resolve("tiny.txt"), "pass\n");
        write(left.resolve("README"), "hello\n");
        write(right.resolve("LICENSE"), "hello\n");
        DirectoryComparator cmp = compare(50);
        assertTrue(cmp.getMovedFiles().isEmpty());
        assertEquals(3, cmp.getDeletedFiles().size());
        assertEquals(3, cmp.getAddedFiles().size());
    }

    @Test
    public void tinyFilesOfTheSameKindAreMoved() throws IOException {
        write(left.resolve("a/__init__.py"), "x = 1\n");
        write(right.resolve("b/__init__.py"), "x = 1\n");
        DirectoryComparator cmp = compare(50);
        assertEquals(List.of("a/__init__.py -> b/__init__.py"), pairs(cmp.getMovedFiles()));
    }

    @Test
    public void binaryFilesAreMovedWhenIdenticalOnly() throws IOException {
        byte[] image = new byte[4096];
        for (int i = 0; i < image.length; i++)
            image[i] = (byte) i;
        Files.createDirectories(left.resolve("img"));
        Files.createDirectories(right.resolve("pics"));
        Files.write(left.resolve("img/logo.png"), image);
        Files.write(right.resolve("pics/logo.png"), image);
        byte[] other = image.clone();
        other[100] = 42;
        Files.write(left.resolve("img/icon.png"), image.clone());
        Files.write(right.resolve("pics/badge.png"), other);
        DirectoryComparator cmp = compare(50);
        assertEquals(List.of("img/logo.png -> pics/logo.png"), pairs(cmp.getMovedFiles()));
        assertTrue(cmp.getModifiedFiles().isEmpty());
        assertTrue(cmp.isBinary(right.resolve("pics/badge.png").toFile()));
        write(right.resolve("notes.txt"), lines(3, "text"));
        assertFalse(cmp.isBinary(right.resolve("notes.txt").toFile()));
    }

    @Test
    public void detectedRenamesAreSortedWithModifiedFilesAndCanBeUnpaired() throws IOException {
        write(left.resolve("a.txt"), "a1\n");
        write(right.resolve("a.txt"), "a2\n");
        write(left.resolve("m/Old.java"), lines(10, "line"));
        write(right.resolve("m/New.java"), lines(9, "line") + "x\n");
        write(left.resolve("z.txt"), "z1\n");
        write(right.resolve("z.txt"), "z2\n");
        DirectoryComparator cmp = compare(50);
        assertEquals(List.of("a.txt -> a.txt", "m/Old.java -> m/New.java", "z.txt -> z.txt"),
                pairs(cmp.getModifiedFiles()));
        Pair<File, File> rename = cmp.getModifiedFiles().get(1);
        assertTrue(cmp.getSimilarity(rename).isPresent());
        assertFalse(cmp.getSimilarity(cmp.getModifiedFiles().get(0)).isPresent());
        cmp.unpairFiles(1);
        assertFalse(cmp.getSimilarity(rename).isPresent());
        assertEquals(List.of("Old.java"), names(cmp.getDeletedFiles()));
    }

    @Test
    public void sharedBoilerplateDoesNotMakeFilesSimilar() throws IOException {
        // Each file: the same 10-line header, then 4 lines of its own.
        String header = lines(10, "// license");
        for (int i = 0; i < 6; i++) {
            write(left.resolve("old/Old" + i + ".java"), header + lines(4, "old " + i));
            write(right.resolve("new/New" + i + ".java"), header + lines(4, "new " + i));
        }
        // A real rename among them.
        write(left.resolve("old/Kept.java"), header + lines(6, "kept"));
        write(right.resolve("new/Renamed.java"), header + lines(5, "kept") + "changed\n");
        DirectoryComparator cmp = compare(50);
        assertEquals(List.of("old/Kept.java -> new/Renamed.java"), pairs(cmp.getModifiedFiles()));
        assertEquals(6, cmp.getDeletedFiles().size());
    }

    @Test
    public void detectionIsOffUntilRequested() throws IOException {
        write(left.resolve("a/Foo.java"), lines(10, "line"));
        write(right.resolve("b/Foo.java"), lines(10, "line"));
        DirectoryComparator cmp = new DirectoryComparator(left.toString(), right.toString());
        cmp.compare();
        assertTrue(cmp.getMovedFiles().isEmpty());
        assertEquals(1, cmp.getDeletedFiles().size());
    }

    private DirectoryComparator compare(int threshold) throws IOException {
        DirectoryComparator cmp = new DirectoryComparator(left.toString(), right.toString());
        cmp.compare();
        cmp.detectRenames(threshold);
        return cmp;
    }

    private List<String> pairs(List<Pair<File, File>> pairs) {
        return pairs.stream().map(pair -> relative(left, pair.first) + " -> " + relative(right, pair.second)).toList();
    }

    private static List<String> names(Collection<File> files) {
        return files.stream().map(File::getName).toList();
    }

    private static String lines(int count, String prefix) {
        return IntStream.range(0, count).mapToObj(i -> prefix + " " + i + "\n").collect(Collectors.joining());
    }

    private static void write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private static String relative(Path root, File file) {
        return root.relativize(file.toPath()).toString().replace(File.separatorChar, '/');
    }
}
