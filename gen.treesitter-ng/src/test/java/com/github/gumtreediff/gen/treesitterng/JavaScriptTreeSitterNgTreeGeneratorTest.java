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
 * Copyright 2024 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */
package com.github.gumtreediff.gen.treesitterng;

import com.github.gumtreediff.gen.TreeGenerators;
import com.github.gumtreediff.tree.TreeContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class JavaScriptTreeSitterNgTreeGeneratorTest {
    private final JavaScriptTreeSitterNgTreeGenerator generator = new JavaScriptTreeSitterNgTreeGenerator();

    @Test
    public void testHelloWorld() throws IOException {
        TreeContext src = generator.generateFrom().string("alert('Hello World!');");
        assertEquals(6, src.getRoot().getMetrics().size);
    }

    @ParameterizedTest
    @ValueSource(strings = {"js", "jsx", "mjs", "cjs"})
    public void testFileExtensions(String extension) {
        assertInstanceOf(JavaScriptTreeSitterNgTreeGenerator.class,
                TreeGenerators.getInstance().get("file." + extension));
    }

    @Test
    public void testJsx() throws IOException {
        TreeContext src = generator.generateFrom().string("const a = <B c={d}>e</B>;");
        assertTrue(StreamSupport.stream(src.getRoot().preOrder().spliterator(), false)
                .anyMatch(tree -> tree.getType().name.equals("jsx_element")));
    }
}
