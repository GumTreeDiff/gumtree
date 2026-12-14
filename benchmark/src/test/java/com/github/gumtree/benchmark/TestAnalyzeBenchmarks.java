/*
 * This file is part of GumTree.
 *
 * GumTree is free software: you can redistribute it and/or modify it under the
 * terms of the GNU Lesser General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option)
 * any later version.
 *
 * GumTree is distributed in the hope that it will be useful, but WITHOUT ANY
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS
 * FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public License for
 * more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with GumTree. If not, see <http://www.gnu.org/licenses/>.
 *
 * Copyright 2026 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtree.benchmark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class TestAnalyzeBenchmarks {
    @Test
    void takesTheLatestRunOfADirectory(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("benchmark-20261214-155907009.csv"), "");
        final Path latest = Files.writeString(dir.resolve("benchmark-20261214-160850762.csv"), "");
        Files.writeString(dir.resolve("benchmark-20261212-203256496.csv"), "");
        // Other CSV files are not runs, even when their names sort last.
        Files.writeString(dir.resolve("zz-notes.csv"), "");
        Files.writeString(dir.resolve("benchmark-latest.csv"), "");
        assertEquals(latest, AnalyzeBenchmarks.latestReport(dir));
    }

    @Test
    void takesAGivenFile(@TempDir Path dir) throws IOException {
        Path older = Files.writeString(dir.resolve("benchmark-20261212-203256496.csv"), "");
        Files.writeString(dir.resolve("benchmark-20261214-160850762.csv"), "");
        assertEquals(older, AnalyzeBenchmarks.latestReport(older));
    }

    @Test
    void failsWithoutAnyRun(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("notes.csv"), "");
        assertThrows(IllegalArgumentException.class, () -> AnalyzeBenchmarks.latestReport(dir));
    }
}
