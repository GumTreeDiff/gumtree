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

package com.github.gumtreediff.client.diff;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TestDiffClients {
    @TempDir
    Path dir;

    private String src;
    private String dst;

    @BeforeEach
    void createFiles() throws IOException {
        src = Files.writeString(dir.resolve("src.json"), "{\"a\": 1}").toString();
        dst = Files.writeString(dir.resolve("dst.json"), "{\"a\": 1, \"b\": [2]}").toString();
    }

    @Test
    void computesTextDiff() {
        CommandRun run = CommandRun.of("textdiff", src, dst);
        assertEquals(0, run.exitCode, run.toString());
        assertThat(run.out, containsString("insert-tree"));
    }

    @Test
    void infersTextDiffFormatFromOutputFile() throws IOException {
        Path output = dir.resolve("diff.json");
        CommandRun run = CommandRun.of("textdiff", "-o", output.toString(), src, dst);
        assertEquals(0, run.exitCode, run.toString());
        assertThat(Files.readString(output), startsWith("{"));
    }

    @Test
    void dotDiffLinksFollowTheSourceTree() throws IOException {
        Path file = Files.writeString(dir.resolve("list.json"), "[1, 2, 3, 4, 5, 6, 7, 8, 9, [10, 11, 12]]");
        CommandRun run = CommandRun.of("dotdiff", file.toString(), file.toString());
        assertEquals(0, run.exitCode, run.toString());
        List<String> nodes = run.out.lines().filter(line -> line.startsWith("\t\tn_src_") && line.contains("label="))
                .map(line -> line.trim().split(" ")[0]).toList();
        List<String> links = run.out.lines().filter(line -> line.contains("style=dashed"))
                .map(line -> line.trim().split(" ")[0]).toList();
        assertEquals(nodes, links);
    }

    @Test
    void acceptsMatcherProperties() {
        CommandRun run = CommandRun.of("textdiff", "-M", "bu_minsim", "0.4", "-M", "st_minprio", "2", src, dst);
        assertEquals(0, run.exitCode, run.toString());
    }

    @Test
    void rejectsUnknownMatcherProperty() {
        CommandRun run = CommandRun.of("textdiff", "-M", "nope", "1", src, dst);
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("Unknown matcher property 'nope'"));
        assertThat(run.err, containsString("bu_minsim"));
    }

    @Test
    void givesTheNewNameOfARenamedMatcher() {
        CommandRun run = CommandRun.of("textdiff", "-m", "gumtree-simple-stable", src, dst);
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("'gumtree-simple-stable', now named 'gumtree-mutual'"));
    }

    @Test
    void rejectsUnknownMatcher() {
        CommandRun run = CommandRun.of("textdiff", "-m", "nope", src, dst);
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("Unknown matcher 'nope'"));
    }

    @Test
    void rejectsMissingDestination() {
        CommandRun run = CommandRun.of("textdiff", src);
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("Missing required parameter: '<dst>'"));
        assertThat(run.err, containsString("Run 'gumtree textdiff --help'"));
    }

    @Test
    void rejectsMissingSource() {
        CommandRun run = CommandRun.of("textdiff", dir.resolve("missing.json").toString(), dst);
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("No such file or directory"));
    }

    @Test
    void rejectsDirectoriesInTextDiff() {
        CommandRun run = CommandRun.of("textdiff", dir.toString(), dst);
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("Source must be a file"));
    }

    @Test
    void rejectsUnknownOptionInsteadOfTakingItForAFile() {
        CommandRun run = CommandRun.of("textdiff", "-z", src, dst);
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("Unknown option: '-z'"));
    }

    @Test
    void acceptsOptionsAfterEndOfOptions() throws IOException {
        Path dashed = Files.writeString(dir.resolve("-dashed.json"), "{\"a\": 2}");
        CommandRun run = CommandRun.of("textdiff", "--", src, dashed.toString());
        assertEquals(0, run.exitCode, run.toString());
    }

    @Test
    void acceptsDotDiffMaximumLabelLength() {
        CommandRun run = CommandRun.of("dotdiff", "--max-label-length", "0", src, dst);
        assertEquals(0, run.exitCode, run.toString());
        assertThat(run.out, containsString("digraph G"));
    }

    @Test
    void rejectsNegativeDotDiffMaximumLabelLength() {
        CommandRun run = CommandRun.of("dotdiff", "--max-label-length", "-1", src, dst);
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("Label length must be a non-negative integer."));
    }

    @Test
    void rejectsNonIntegerDotDiffMaximumLabelLength() {
        CommandRun run = CommandRun.of("dotdiff", "--max-label-length", "x", src, dst);
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("'x' is not an int"));
    }

    @Test
    void rejectsSourceAndDestinationTogetherInAnnotatedXmlDiff() {
        CommandRun run = CommandRun.of("axmldiff", "--src", "--dst", src, dst);
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("mutually exclusive"));
    }

    @Test
    void dumpsDestinationTreeInAnnotatedXmlDiff() {
        CommandRun run = CommandRun.of("axmldiff", "--dst", src, dst);
        assertEquals(0, run.exitCode, run.toString());
        assertThat(run.out, containsString("<"));
    }

    @Test
    void rejectsInvalidWebDiffPort() {
        CommandRun run = CommandRun.of("webdiff", "--port", "0", src, dst);
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("Invalid port number: 0."));
    }

    @Test
    void rejectsInvalidWebDiffRenameThreshold() {
        CommandRun run = CommandRun.of("webdiff", "--rename-threshold", "101", src, dst);
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("Invalid rename threshold: 101"));
    }
}
