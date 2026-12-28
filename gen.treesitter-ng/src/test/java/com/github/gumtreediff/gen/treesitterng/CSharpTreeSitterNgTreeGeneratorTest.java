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

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class CSharpTreeSitterNgTreeGeneratorTest {
    private final CSharpTreeSitterNgTreeGenerator generator = new CSharpTreeSitterNgTreeGenerator();

    @Test
    public void testClass() throws IOException {
        TreeContext ctx = generator.generateFrom().string("class A { void F() {} }");
        assertEquals("compilation_unit", ctx.getRoot().getType().name);
    }

    @Test
    public void testHandlesCSharpFilesOnly() {
        TreeGenerators generators = TreeGenerators.getInstance();
        assertEquals("cs-treesitter", generators.find("Program.cs").id);
        assertEquals("c-treesitter", generators.find("main.c").id);
    }

    @Test
    void givesTheNewNameOfARenamedGenerator() {
        UnsupportedOperationException e = assertThrows(UnsupportedOperationException.class,
                () -> TreeGenerators.getInstance().getTree("Program.cs", "cs-treesitter-ng"));
        assertEquals("Unknown tree generator 'cs-treesitter-ng', now named 'cs-treesitter'.", e.getMessage());
    }
}
