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
 * along with GumTree. If not, see <http://www.gnu.org/licenses/>.
 *
 * Copyright 2026 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */
package com.github.gumtreediff.dist;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The jar of the distribution leaves out the classes of the libraries that nothing refers to. Checks that the
 * generators still build the same trees as with the complete libraries.
 */
public class TestMinimizedJar {
    private static final String TEST_CLASSES = System.getProperty("gumtree.dist.testClasses");
    private static final String SAMPLES = System.getProperty("gumtree.dist.samples");
    private static final String JAR = System.getProperty("gumtree.dist.jar");

    @TempDir
    static Path expected;

    @TempDir
    static Path actual;

    @TempDir
    static Path logs;

    @BeforeAll
    static void dumpTrees() throws Exception {
        Process complete = dump(System.getProperty("java.class.path"), expected);
        Process minimized = dump(TEST_CLASSES + File.pathSeparator + JAR, actual);
        assertEquals(0, complete.waitFor(), Files.readString(logs.resolve(expected.getFileName())));
        assertEquals(0, minimized.waitFor(), Files.readString(logs.resolve(actual.getFileName())));
    }

    @Test
    void doesNotWarnAboutLogging() throws IOException {
        String errors = Files.readString(logs.resolve(actual.getFileName()));
        assertFalse(errors.contains("SLF4J"), errors);
    }

    private static Process dump(String classPath, Path output) throws IOException {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        return new ProcessBuilder(java, "--enable-native-access=ALL-UNNAMED", "-cp", classPath,
                DumpTrees.class.getName(), SAMPLES, output.toString()).inheritIO()
                .redirectError(logs.resolve(output.getFileName()).toFile()).start();
    }

    static List<String> trees() throws IOException {
        return list(expected);
    }

    private static List<String> list(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(file -> file.getFileName().toString()).sorted().toList();
        }
    }

    @Test
    void hasTheSameGenerators() throws IOException {
        assertEquals(list(expected), list(actual));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("trees")
    void buildsTheSameTree(String name) throws IOException {
        String tree = Files.readString(expected.resolve(name));
        assertTrue(tree.startsWith("<?xml"), tree);
        assertEquals(tree, Files.readString(actual.resolve(name)));
    }
}
