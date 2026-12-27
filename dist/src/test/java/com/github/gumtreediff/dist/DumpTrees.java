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

import com.github.gumtreediff.gen.Register;
import com.github.gumtreediff.gen.TreeGenerator;
import com.github.gumtreediff.gen.TreeGenerators;
import com.github.gumtreediff.io.TreeIoUtils;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * Parses each sample with all the generators that accept it, and writes each tree in its own file.
 * {@link TestMinimizedJar} runs it with different class paths.
 */
public final class DumpTrees {
    private DumpTrees() {
    }

    /**
     * Takes the folder of the samples and the one to write the trees to.
     */
    public static void main(String[] args) throws IOException {
        List<Path> samples;
        try (Stream<Path> files = Files.list(Path.of(args[0]))) {
            samples = files.sorted().toList();
        }

        for (var entry : TreeGenerators.getInstance().getEntries()) {
            // The srcML generators need the srcml program.
            if (entry.id.endsWith("-srcml"))
                continue;
            TreeGenerator generator = entry.instantiate(null);
            String[] accept = generator.getClass().getAnnotation(Register.class).accept();
            boolean parsed = false;
            for (Path sample : samples) {
                String file = sample.toString();
                if (Arrays.stream(accept).noneMatch(regex -> file.matches("(?s).*(" + regex + ").*")))
                    continue;
                parsed = true;
                Files.writeString(Path.of(args[1], entry.id + " on " + sample.getFileName()), tree(entry.id, file));
            }
            if (!parsed)
                Files.writeString(Path.of(args[1], entry.id), "No sample for this generator");
        }
    }

    private static String tree(String generator, String file) {
        try {
            return TreeIoUtils.toXml(TreeGenerators.getInstance().getTree(file, generator)).toString();
        } catch (Exception | LinkageError e) {
            StringWriter trace = new StringWriter();
            e.printStackTrace(new PrintWriter(trace));
            return trace.toString();
        }
    }
}
