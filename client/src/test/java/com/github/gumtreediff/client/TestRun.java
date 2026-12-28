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

package com.github.gumtreediff.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TestRun {
    @TempDir
    Path dir;

    private String a;
    private String b;

    @BeforeEach
    void createFiles() throws IOException {
        a = Files.writeString(dir.resolve("a.json"), "{\"a\": 1}").toString();
        b = Files.writeString(dir.resolve("b.json"), "[1, 2]").toString();
    }

    @Test
    void showsAllCommandsWithoutCommand() {
        CommandRun run = CommandRun.of();
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("Missing command."));
        assertThat(run.err, containsString("parse"));
        assertThat(run.err, containsString("list"));
    }

    @Test
    void suggestsCommandsForUnknownCommand() {
        CommandRun run = CommandRun.of("lst", "clients");
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("Did you mean: gumtree list"));
    }

    @Test
    void showsOnlyTheHelpOfTheCommand() {
        CommandRun run = CommandRun.of("parse", "--help");
        assertEquals(0, run.exitCode, run.toString());
        assertThat(run.out, containsString("Usage: gumtree parse"));
        assertThat(run.out, not(containsString("Commands:")));
    }

    @Test
    void listsItemsCaseInsensitively() {
        CommandRun run = CommandRun.of("list", "Clients");
        assertEquals(0, run.exitCode, run.toString());
        assertThat(run.out, containsString("parse: "));
    }

    @Test
    void listsMatcherAndSystemProperties() {
        CommandRun run = CommandRun.of("list", "properties");
        assertEquals(0, run.exitCode, run.toString());
        assertThat(run.out, containsString("bu_minsim"));
        assertThat(run.out, containsString("gt.srcml.path"));
    }

    @Test
    void rejectsUnknownListItem() {
        CommandRun run = CommandRun.of("list", "foo");
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("expected one of [MATCHERS, GENERATORS, PROPERTIES, CLIENTS]"));
        assertThat(run.err, containsString("Run 'gumtree list --help'"));
    }

    @Test
    void rejectsUnknownOption() {
        CommandRun run = CommandRun.of("parse", "-z", a);
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("Unknown option: '-z'"));
    }

    @Test
    void rejectsUnknownFormat() {
        CommandRun run = CommandRun.of("parse", "-f", "foo", a);
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("Invalid value for option '-f'"));
        assertThat(run.err, containsString("JSON"));
    }

    @Test
    void readsItsXmlFormat() throws IOException {
        Path xml = dir.resolve("a.gxml");
        CommandRun write = CommandRun.of("parse", "-f", "xml", "-o", xml.toString(), a);
        assertEquals(0, write.exitCode, write.toString());
        CommandRun read = CommandRun.of("parse", xml.toString());
        assertEquals(0, read.exitCode, read.toString());
        assertEquals(CommandRun.of("parse", a).out, read.out);
    }

    @Test
    void rejectsMissingFile() {
        CommandRun run = CommandRun.of("parse", dir.resolve("missing.json").toString());
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("No such file"));
    }

    @Test
    void rejectsUnknownGenerator() {
        CommandRun run = CommandRun.of("parse", "-g", "nope", a);
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("Unknown tree generator 'nope'"));
    }

    @Test
    void parsesWithCaseInsensitiveFormat() {
        CommandRun run = CommandRun.of("parse", "-f", "Json", a);
        assertEquals(0, run.exitCode, run.toString());
        assertThat(run.out, containsString("\"root\""));
    }

    @Test
    void printsEveryParsedFile() {
        CommandRun run = CommandRun.of("parse", a, b);
        assertEquals(0, run.exitCode, run.toString());
        long roots = run.out.lines().filter(line -> !line.isEmpty() && !line.startsWith(" ")).count();
        assertEquals(2, roots, run.toString());
    }

    @Test
    void writesEveryParsedFileInOutputDirectory() throws IOException {
        Path output = dir.resolve("out");
        CommandRun run = CommandRun.of("parse", "-f", "json", "-o", output.toString(), a, b);
        assertEquals(0, run.exitCode, run.toString());
        assertThat(Files.readString(output.resolve("a.json.json")), containsString("\"root\""));
        assertThat(Files.readString(output.resolve("b.json.json")), containsString("\"root\""));
    }

    @Test
    void writesParsedFileInOutputFile() throws IOException {
        Path output = dir.resolve("a.txt");
        CommandRun run = CommandRun.of("parse", "-o", output.toString(), a);
        assertEquals(0, run.exitCode, run.toString());
        assertTrue(Files.size(output) > 0);
    }

    @Test
    void rejectsFilesWrittenToTheSameOutput() throws IOException {
        Files.createDirectories(dir.resolve("sub"));
        String other = Files.writeString(dir.resolve("sub").resolve("a.json"), "{}").toString();
        CommandRun run = CommandRun.of("parse", "-o", dir.resolve("out").toString(), a, other);
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("would be written to"));
    }

    @Test
    void acceptsGlobalOptionsAfterTheCommand() {
        CommandRun run = CommandRun.of("parse", "-v", "-C", "gt.test.property", "set", a);
        assertEquals(0, run.exitCode, run.toString());
        assertThat(run.out, containsString("Working directory"));
        assertEquals("set", System.getProperty("gt.test.property"));
    }

    @Test
    void acceptsGlobalOptionsBeforeTheCommand() {
        CommandRun run = CommandRun.of("-v", "parse", a);
        assertEquals(0, run.exitCode, run.toString());
        assertThat(run.out, containsString("Working directory"));
    }

    @Test
    void reportsFailuresWithoutStackTrace() throws IOException {
        String invalid = Files.writeString(dir.resolve("invalid.json"), "{\"a\": ").toString();
        CommandRun run = CommandRun.of("parse", invalid);
        assertEquals(1, run.exitCode, run.toString());
        assertThat(run.err, containsString("Error while running 'parse'"));
        assertThat(run.err, not(containsString("\tat ")));
    }

    @Test
    void reportsFailuresWithStackTraceInVerboseMode() throws IOException {
        String invalid = Files.writeString(dir.resolve("invalid.json"), "{\"a\": ").toString();
        CommandRun run = CommandRun.of("-v", "parse", invalid);
        assertEquals(1, run.exitCode, run.toString());
        assertThat(run.err, containsString("\tat "));
    }
}
