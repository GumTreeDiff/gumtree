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

package com.github.gumtreediff.gen.groovy;

import com.github.gumtreediff.gen.Register;
import com.github.gumtreediff.gen.SyntaxException;
import com.github.gumtreediff.gen.TreeGenerator;
import com.github.gumtreediff.io.LineReader;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.utils.Registry;
import org.codehaus.groovy.control.CompilationFailedException;
import org.codehaus.groovy.control.SourceUnit;

import java.io.IOException;
import java.io.Reader;
import java.io.StringWriter;

/**
 * Tree generator for Groovy code, including Gradle build files, using the parser of Apache Groovy.
 * The code is only parsed: nothing is resolved, transformed or run.
 */
@Register(id = "groovy-apache", accept = {"\\.groovy$", "\\.gradle$"}, priority = Registry.Priority.MAXIMUM)
public class GroovyTreeGenerator extends TreeGenerator {
    @Override
    public TreeContext generate(Reader r) throws IOException {
        LineReader lr = new LineReader(r);
        StringWriter source = new StringWriter();
        lr.transferTo(source);
        String text = source.toString();
        try {
            SourceUnit unit = SourceUnit.create("source.groovy", text);
            unit.parse();
            unit.completePhase();
            unit.nextPhase();
            unit.convert();
            return new GroovyTreeVisitor(text, lr).build(unit.getAST());
        }
        catch (CompilationFailedException e) {
            throw new SyntaxException(this, r, e);
        }
    }
}
