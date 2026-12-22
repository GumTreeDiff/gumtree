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

package com.github.gumtreediff.io;

import com.github.gumtreediff.utils.Pair;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

public class DirectoryComparator {

    private Path src;

    private Path dst;

    private List<Pair<File, File>> modifiedFiles;

    private Set<File> deletedFiles;

    private Set<File> addedFiles;

    /** Files moved or renamed without changes, found by {@link #detectRenames(int)}. */
    private final List<Pair<File, File>> movedFiles = new ArrayList<>();

    /** Similarity, in percents, of the modified files paired by {@link #detectRenames(int)}. */
    private final Map<Pair<File, File>, Integer> similarities = new HashMap<>();

    private final Map<File, Boolean> binaryFiles = new ConcurrentHashMap<>();

    private boolean dirMode = true;

    public DirectoryComparator(String src, String dst) {
        this.src = Paths.get(src);
        this.dst = Paths.get(dst);

        if (!Files.exists(this.src))
            throw new IllegalArgumentException("File " + this.src + " does not exist.");
        if (!Files.exists(this.dst))
            throw new IllegalArgumentException("File " + this.dst + " does not exist.");
        if ((Files.isDirectory(this.src) && Files.isRegularFile(this.dst))
                || (Files.isRegularFile(this.src) && Files.isDirectory(this.dst)))
            throw new IllegalArgumentException("File " + this.src + " and " + this.dst
                + "are not of the same type (file and folder).");

        modifiedFiles = new ArrayList<>();
        // Sorted by path, like the modified files.
        addedFiles = new TreeSet<>();
        deletedFiles = new TreeSet<>();

        if (!(Files.isDirectory(this.src) || Files.isDirectory(this.dst))) {
            this.modifiedFiles.add(new Pair<>(this.src.toFile(), this.dst.toFile()));

            this.src = this.src.toAbsolutePath().getParent(); // avoid null parents
            this.dst = this.dst.toAbsolutePath().getParent(); // avoid null parents
            this.dirMode = false;
        }
    }

    public void compare() {
        if (!dirMode)
            return;

        AllFilesVisitor vSrc = new AllFilesVisitor(src);
        AllFilesVisitor vDst = new AllFilesVisitor(dst);
        try {
            Files.walkFileTree(src, vSrc);
            Files.walkFileTree(dst, vDst);

            Set<String> addedFiles = new HashSet<>();
            addedFiles.addAll(vDst.files);
            addedFiles.removeAll(vSrc.files);
            for (String file : addedFiles)
                this.addedFiles.add(toDstFile(file));

            Set<String> deletedFiles = new HashSet<>();
            deletedFiles.addAll(vSrc.files);
            deletedFiles.removeAll(vDst.files);
            for (String file : deletedFiles)
                this.deletedFiles.add(toSrcFile(file));

            Set<String> commonFiles = new TreeSet<>();
            commonFiles.addAll(vSrc.files);
            commonFiles.retainAll(vDst.files);

            for (String file : commonFiles)
                if (hasChanged(file, file))
                    modifiedFiles.add(new Pair<>(toSrcFile(file), toDstFile(file)));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /**
     * Pairs the deleted files moved or renamed into added files (see {@link RenameDetector}), to be
     * called after {@link #compare()}. Identical files become moved files, similar ones (at least
     * threshold percents similar) modified files, sorted by path with the others.
     */
    public void detectRenames(int threshold) throws IOException {
        if (!dirMode)
            return;
        for (RenameDetector.Rename rename : RenameDetector.detect(deletedFiles, addedFiles, threshold)) {
            deletedFiles.remove(rename.src());
            addedFiles.remove(rename.dst());
            Pair<File, File> pair = new Pair<>(rename.src(), rename.dst());
            if (rename.identical())
                movedFiles.add(pair);
            else {
                modifiedFiles.add(pair);
                similarities.put(pair, rename.similarity());
            }
        }
        Comparator<Pair<File, File>> byPath = Comparator.comparing(pair -> pair.first);
        modifiedFiles.sort(byPath.thenComparing(pair -> pair.second));
        movedFiles.sort(byPath.thenComparing(pair -> pair.second));
    }

    /** Files moved or renamed without changes, sorted by path. */
    public List<Pair<File, File>> getMovedFiles() {
        return movedFiles;
    }

    /** Similarity, in percents, of a modified pair found by {@link #detectRenames(int)}; empty for the others. */
    public OptionalInt getSimilarity(Pair<File, File> pair) {
        Integer similarity = similarities.get(pair);
        return similarity == null ? OptionalInt.empty() : OptionalInt.of(similarity);
    }

    /** Whether a file looks binary (a NUL byte in its first 8 KB, as git decides), remembered. */
    public boolean isBinary(File file) {
        return binaryFiles.computeIfAbsent(file, f -> {
            try {
                return RenameDetector.isBinary(f);
            }
            catch (IOException e) {
                return false;
            }
        });
    }

    public Path getSrc() {
        return src;
    }

    public Path getDst() {
        return dst;
    }

    public boolean isDirMode() {
        return dirMode;
    }

    public List<Pair<File, File>> getModifiedFiles() {
        return modifiedFiles;
    }

    public Set<File> getDeletedFiles() {
        return deletedFiles;
    }

    public Set<File> getAddedFiles() {
        return addedFiles;
    }

    public void pairFiles(File srcFile, File dstFile) {
        if (!deletedFiles.remove(srcFile))
            throw new IllegalArgumentException("File " + srcFile + " is not in the deleted files set.");
        if (!addedFiles.remove(dstFile))
            throw new IllegalArgumentException("File " + dstFile + " is not in the added files set.");
        modifiedFiles.add(new Pair<>(srcFile, dstFile));
    }

    public void unpairFiles(int id) {
        if (id < 0 || id >= modifiedFiles.size())
            throw new IllegalArgumentException("Invalid pair id: " + id);
        Pair<File, File> pair = modifiedFiles.remove(id);
        similarities.remove(pair);
        deletedFiles.add(pair.first);
        addedFiles.add(pair.second);
    }

    private File toSrcFile(String s) {
        return new File(src.toFile(), s);
    }

    private File toDstFile(String s) {
        return new File(dst.toFile(), s);
    }

    public boolean hasChanged(String s1, String s2) throws IOException {
        return Files.mismatch(toSrcFile(s1).toPath(), toDstFile(s2).toPath()) != -1;
    }

    public static class AllFilesVisitor extends SimpleFileVisitor<Path> {

        private Set<String> files = new HashSet<>();

        private Path root;

        public AllFilesVisitor(Path root) {
            this.root = root;
        }

        @Override
        public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
            if (!file.getFileName().toString().startsWith("."))
                files.add(root.relativize(file).toString());
            return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
            return (dir.getFileName().toString().startsWith("."))
                    ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
        }

    }

}
