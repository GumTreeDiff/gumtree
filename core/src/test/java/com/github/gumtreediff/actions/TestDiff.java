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


package com.github.gumtreediff.actions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TestDiff {
    @TempDir
    Path dir;

    @Test
    void rejectsUnknownMatcher() throws IOException {
        String file = Files.writeString(dir.resolve("a.gxml"), "<tree type=\"a\"/>").toString();
        assertEquals(1, Diff.compute(file, file, null, null).mappings.size());
        assertEquals("Unknown matcher 'nope'.", assertThrows(IllegalArgumentException.class,
                () -> Diff.compute(file, file, null, "nope")).getMessage());
        assertEquals("Unknown matcher 'gumtree-simple-stable', now named 'gumtree-mutual'.",
                assertThrows(IllegalArgumentException.class,
                        () -> Diff.compute(file, file, null, "gumtree-simple-stable")).getMessage());
    }
}
