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
 * Copyright 2017 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.client.diff;

import com.github.gumtreediff.client.Register;
import com.github.gumtreediff.io.DirectoryComparator;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static j2html.TagCreator.document;

@Register(name = "htmldiff", description = "Dump the diff of two files or folders as a single HTML page.")
public class HtmlDiff extends AbstractDiffClient {
    @Option(names = "-o", paramLabel = "<file>", description = "Output file (default: standard output).")
    String output;

    @Option(names = "--no-far-lines", description = "Leave out the unchanged lines far from the changes, "
            + "which are folded otherwise, to make the page smaller.")
    boolean noFarLines;

    @Mixin
    private RenameOptions renames;

    @Override
    protected void validate() {
        super.validate();
        renames.validate();
        if (Files.isDirectory(Path.of(srcPath)) != Files.isDirectory(Path.of(dstPath)))
            throw usageError("Cannot compare a file with a folder: %s and %s", srcPath, dstPath);
    }

    @Override
    public void run() throws IOException {
        DirectoryComparator comparator = renames.compare(srcPath, dstPath);
        List<FileEntry> entries = FileEntry.of(comparator);
        String title = new File(srcPath).getName() + " → " + new File(dstPath).getName();
        String page = document(HtmlDiffView.build(title, entries, this::getDiff,
                comparator.isDirMode(), !noFarLines));
        if (output == null)
            System.out.println(page);
        else
            Files.writeString(Path.of(output), page);
    }
}
