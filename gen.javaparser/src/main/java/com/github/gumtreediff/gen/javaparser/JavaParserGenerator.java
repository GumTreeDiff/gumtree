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
 * Copyright 2018 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.gen.javaparser;

import com.github.gumtreediff.gen.Register;
import com.github.gumtreediff.utils.Registry;
import com.github.gumtreediff.gen.SyntaxException;
import com.github.gumtreediff.gen.TreeGenerator;
import com.github.gumtreediff.io.LineReader;
import com.github.gumtreediff.tree.TreeContext;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseProblemException;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;

import java.io.IOException;
import java.io.Reader;

@Register(id = "java-javaparser", accept = "\\.java$", priority = Registry.Priority.HIGH)
public class JavaParserGenerator extends TreeGenerator {
    // Without it, JavaParser rejects the syntax added since Java 11.
    private static final ParserConfiguration.LanguageLevel LEVEL = ParserConfiguration.LanguageLevel.BLEEDING_EDGE;

    @Override
    public TreeContext generate(Reader r) throws IOException {
        LineReader lr = new LineReader(r);
        ParserConfiguration configuration = new ParserConfiguration().setLanguageLevel(LEVEL);
        ParseResult<CompilationUnit> result = new JavaParser(configuration).parse(lr);
        if (!result.isSuccessful())
            throw new SyntaxException(this, r, new ParseProblemException(result.getProblems()));

        JavaParserVisitor v = new JavaParserVisitor(lr);
        v.visitPreOrder(result.getResult().get());
        return v.getTreeContext();
    }
}
