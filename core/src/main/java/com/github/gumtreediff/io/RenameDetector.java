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

package com.github.gumtreediff.io;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Finds the deleted files that were moved or renamed into added files, in two passes, like git:
 * <ol>
 *   <li>identical files, compared byte for byte (binary files included), paired when the match is
 *   unique, or unique among the files with the same name;</li>
 *   <li>similar text files with the same extension, paired greedily by decreasing similarity
 *   above a threshold. The similarity is the Dice coefficient of their lines, counted with
 *   repetitions: {@code 2 * common lines / (lines of A + lines of B)}, blank lines ignored.</li>
 * </ol>
 * Lines found in many of the compared files, like license headers, are ignored by the second pass.
 * Empty files are never paired, files of fewer than {@link #SMALL_FILE_LINES} lines only by the
 * first pass and with a file of the same kind, and files without extension only with a file of the
 * same name, so that files are not paired by coincidence. The second pass also skips binary files
 * (a NUL byte in their first 8 KB), files over {@link #MAX_SIMILARITY_SIZE} bytes and identical
 * files that the first pass found ambiguous, and is skipped altogether above
 * {@link #MAX_SIMILARITY_PAIRS} candidate pairs.
 */
final class RenameDetector {

    /** A deleted file found in an added file: identical, or with the given similarity in percents. */
    record Rename(File src, File dst, boolean identical, int similarity) {}

    static final int SMALL_FILE_LINES = 3;

    static final long MAX_SIMILARITY_SIZE = 1 << 20;

    static final long MAX_SIMILARITY_PAIRS = 1_000_000;

    static final double COMMON_LINE_SHARE = 0.05;

    static final int COMMON_LINE_MIN_FILES = 4;

    private static final int BINARY_PROBE_SIZE = 8192;

    private final Map<File, int[]> lines = new HashMap<>();

    /** Files with identical copies that the first pass could not pair: the second would only guess. */
    private final Set<File> ambiguous = new HashSet<>();

    private RenameDetector() {}

    /** Renames from the deleted files to the added files, similar ones above threshold (in percents). */
    static List<Rename> detect(Collection<File> deleted, Collection<File> added, int threshold)
            throws IOException {
        RenameDetector detector = new RenameDetector();
        List<File> srcs = new ArrayList<>(deleted);
        List<File> dsts = new ArrayList<>(added);
        List<Rename> renames = detector.identical(srcs, dsts);
        for (Rename rename : renames) {
            srcs.remove(rename.src());
            dsts.remove(rename.dst());
        }
        renames.addAll(detector.similar(srcs, dsts, threshold));
        return renames;
    }

    /** Whether a file looks binary: a NUL byte in its first 8 KB, as git decides. */
    static boolean isBinary(File file) throws IOException {
        try (InputStream in = Files.newInputStream(file.toPath())) {
            byte[] start = in.readNBytes(BINARY_PROBE_SIZE);
            for (byte b : start)
                if (b == 0)
                    return true;
            return false;
        }
    }

    private List<Rename> identical(List<File> srcs, List<File> dsts) throws IOException {
        // Only files whose size is found on both sides are read, each once, to compute its digest.
        Map<Long, List<File>> srcsBySize = bySize(srcs);
        Map<Long, List<File>> dstsBySize = bySize(dsts);
        List<Rename> renames = new ArrayList<>();
        for (Map.Entry<Long, List<File>> entry : srcsBySize.entrySet()) {
            List<File> sameSizeDsts = dstsBySize.get(entry.getKey());
            if (entry.getKey() == 0 || sameSizeDsts == null)
                continue;
            Map<String, List<File>> srcsByDigest = byDigest(entry.getValue());
            Map<String, List<File>> dstsByDigest = byDigest(sameSizeDsts);
            for (Map.Entry<String, List<File>> group : srcsByDigest.entrySet()) {
                List<File> sameDsts = dstsByDigest.get(group.getKey());
                if (sameDsts != null)
                    pairIdentical(group.getValue(), sameDsts, renames);
            }
        }
        return renames;
    }

    /** Pairs identical files: a unique match, or else the unique matches by file name. */
    private void pairIdentical(List<File> srcs, List<File> dsts, List<Rename> renames) throws IOException {
        if (srcs.size() == 1 && dsts.size() == 1) {
            addIdentical(srcs.get(0), dsts.get(0), renames);
            return;
        }
        Set<File> paired = new HashSet<>();
        for (File src : srcs) {
            List<File> sameNameDsts = dsts.stream().filter(dst -> dst.getName().equals(src.getName())).toList();
            long sameNameSrcs = srcs.stream().filter(other -> other.getName().equals(src.getName())).count();
            if (sameNameDsts.size() == 1 && sameNameSrcs == 1 && addIdentical(src, sameNameDsts.get(0), renames)) {
                paired.add(src);
                paired.add(sameNameDsts.get(0));
            }
        }
        for (File file : srcs)
            if (!paired.contains(file))
                ambiguous.add(file);
        for (File file : dsts)
            if (!paired.contains(file))
                ambiguous.add(file);
    }

    /** Pairs two identical files, unless they are tiny and of different kinds; returns whether it did. */
    private boolean addIdentical(File src, File dst, List<Rename> renames) throws IOException {
        if (lineCount(src) < SMALL_FILE_LINES && !sameKind(src, dst))
            return false;
        renames.add(new Rename(src, dst, true, 100));
        return true;
    }

    private List<Rename> similar(List<File> srcs, List<File> dsts, int threshold) throws IOException {
        Map<String, List<File>> srcsByExtension = byExtension(textFiles(srcs));
        Map<String, List<File>> dstsByExtension = byExtension(textFiles(dsts));
        long pairs = 0;
        for (Map.Entry<String, List<File>> entry : srcsByExtension.entrySet())
            pairs += (long) entry.getValue().size() * dstsByExtension.getOrDefault(entry.getKey(), List.of()).size();
        if (pairs > MAX_SIMILARITY_PAIRS)
            return List.of();
        Map<File, int[]> distinctive = distinctiveLines(srcsByExtension, dstsByExtension);

        List<Rename> candidates = new ArrayList<>();
        for (Map.Entry<String, List<File>> entry : srcsByExtension.entrySet())
            for (File src : entry.getValue())
                for (File dst : dstsByExtension.getOrDefault(entry.getKey(), List.of())) {
                    int[] a = distinctive.get(src);
                    int[] b = distinctive.get(dst);
                    // Like the first pass: no tiny files, no pairing of README with LICENSE.
                    if (a.length < SMALL_FILE_LINES || b.length < SMALL_FILE_LINES || !sameKind(src, dst))
                        continue;
                    int total = a.length + b.length;
                    // The best possible similarity, when all the lines of the smaller file are common.
                    if (total == 0 || 200L * Math.min(a.length, b.length) / total < threshold)
                        continue;
                    int similarity = (int) (200L * common(a, b) / total);
                    if (similarity >= threshold)
                        candidates.add(new Rename(src, dst, false, similarity));
                }

        // Greedy assignment, the most similar first; ties go to the same file name, then the closest path.
        candidates.sort(Comparator.comparingInt(Rename::similarity).reversed()
                .thenComparing(rename -> !rename.src().getName().equals(rename.dst().getName()))
                .thenComparing(rename -> -commonPrefix(rename.src().getPath(), rename.dst().getPath()))
                .thenComparing(rename -> rename.src().getPath())
                .thenComparing(rename -> rename.dst().getPath()));
        Set<File> pairedSrcs = new HashSet<>();
        Set<File> pairedDsts = new HashSet<>();
        List<Rename> renames = new ArrayList<>();
        for (Rename candidate : candidates)
            if (!pairedSrcs.contains(candidate.src()) && !pairedDsts.contains(candidate.dst())) {
                pairedSrcs.add(candidate.src());
                pairedDsts.add(candidate.dst());
                renames.add(candidate);
            }
        return renames;
    }

    /**
     * The lines of each file without the boilerplate: the lines found in more than
     * {@link #COMMON_LINE_SHARE} of the files (and in more than {@link #COMMON_LINE_MIN_FILES} files),
     * like license headers, common imports or closing braces, which would make unrelated files similar.
     */
    private Map<File, int[]> distinctiveLines(Map<String, List<File>> srcs, Map<String, List<File>> dsts)
            throws IOException {
        List<File> files = new ArrayList<>();
        srcs.values().forEach(files::addAll);
        dsts.values().forEach(files::addAll);
        Map<Integer, Integer> fileCounts = new HashMap<>();
        for (File file : files) {
            int[] hashes = lines(file);
            for (int i = 0; i < hashes.length; i++)
                if (i == 0 || hashes[i] != hashes[i - 1])
                    fileCounts.merge(hashes[i], 1, Integer::sum);
        }
        int limit = Math.max(COMMON_LINE_MIN_FILES, (int) (files.size() * COMMON_LINE_SHARE));
        Map<File, int[]> distinctive = new HashMap<>();
        for (File file : files)
            distinctive.put(file, Arrays.stream(lines(file)).filter(hash -> fileCounts.get(hash) <= limit).toArray());
        return distinctive;
    }

    /** The files that can be compared line by line: neither empty, too large, binary nor ambiguous. */
    private List<File> textFiles(List<File> files) throws IOException {
        List<File> text = new ArrayList<>();
        for (File file : files)
            if (file.length() > 0 && file.length() <= MAX_SIMILARITY_SIZE && !ambiguous.contains(file)
                    && !isBinary(file))
                text.add(file);
        return text;
    }

    /**
     * Sorted hashes of the non-blank lines of a file, read as bytes so that any encoding works,
     * a trailing carriage return ignored.
     */
    private int[] lines(File file) throws IOException {
        int[] hashes = lines.get(file);
        if (hashes != null)
            return hashes;
        byte[] content = Files.readAllBytes(file.toPath());
        int[] found = new int[16];
        int count = 0;
        int start = 0;
        for (int i = 0; i <= content.length; i++) {
            if (i < content.length && content[i] != '\n')
                continue;
            int end = i;
            if (end > start && content[end - 1] == '\r')
                end--;
            if (!isBlank(content, start, end)) {
                if (count == found.length)
                    found = Arrays.copyOf(found, count * 2);
                found[count++] = hash(content, start, end);
            }
            start = i + 1;
        }
        hashes = Arrays.copyOf(found, count);
        Arrays.sort(hashes);
        lines.put(file, hashes);
        return hashes;
    }

    private static boolean isBlank(byte[] content, int start, int end) {
        for (int i = start; i < end; i++)
            if (content[i] != ' ' && content[i] != '\t')
                return false;
        return true;
    }

    private static int hash(byte[] content, int start, int end) {
        int hash = 1;
        for (int i = start; i < end; i++)
            hash = 31 * hash + content[i];
        return hash;
    }

    /** Number of common elements of two sorted arrays, counted with repetitions. */
    private static int common(int[] a, int[] b) {
        int common = 0;
        int i = 0;
        int j = 0;
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) {
                common++;
                i++;
                j++;
            }
            else if (a[i] < b[j])
                i++;
            else
                j++;
        }
        return common;
    }

    private static int lineCount(File file) throws IOException {
        int count = 0;
        try (InputStream in = Files.newInputStream(file.toPath())) {
            byte[] buffer = new byte[BINARY_PROBE_SIZE];
            int read;
            while ((read = in.read(buffer)) > 0 && count < SMALL_FILE_LINES)
                for (int i = 0; i < read; i++)
                    if (buffer[i] == '\n')
                        count++;
        }
        return count;
    }

    /** Same extension, and same name for files without extension (like README and LICENSE). */
    private static boolean sameKind(File a, File b) {
        String extension = extension(a);
        return extension.equals(extension(b)) && (!extension.isEmpty() || a.getName().equals(b.getName()));
    }

    private static String extension(File file) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(dot + 1) : "";
    }

    private static int commonPrefix(String a, String b) {
        int i = 0;
        while (i < a.length() && i < b.length() && a.charAt(i) == b.charAt(i))
            i++;
        return i;
    }

    private static Map<Long, List<File>> bySize(List<File> files) {
        Map<Long, List<File>> groups = new TreeMap<>();
        for (File file : files)
            groups.computeIfAbsent(file.length(), size -> new ArrayList<>()).add(file);
        return groups;
    }

    private static Map<String, List<File>> byExtension(List<File> files) {
        Map<String, List<File>> groups = new TreeMap<>();
        for (File file : files)
            groups.computeIfAbsent(extension(file), extension -> new ArrayList<>()).add(file);
        return groups;
    }

    private static Map<String, List<File>> byDigest(List<File> files) throws IOException {
        Map<String, List<File>> groups = new TreeMap<>();
        for (File file : files)
            groups.computeIfAbsent(digest(file), digest -> new ArrayList<>()).add(file);
        return groups;
    }

    private static String digest(File file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream in = new DigestInputStream(Files.newInputStream(file.toPath()), digest)) {
                in.transferTo(OutputStream.nullOutputStream());
            }
            return HexFormat.of().formatHex(digest.digest());
        }
        catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", e);
        }
    }
}
