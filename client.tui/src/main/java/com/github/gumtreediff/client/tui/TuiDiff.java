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

package com.github.gumtreediff.client.tui;

import com.github.gumtreediff.client.Register;
import com.github.gumtreediff.client.diff.AbstractDiffClient;
import com.github.gumtreediff.client.diff.FileEntry;
import com.github.gumtreediff.client.diff.RenameOptions;
import com.github.gumtreediff.io.DirectoryComparator;
import dev.tamboui.tui.TuiConfig;
import dev.tamboui.tui.TuiRunner;
import dev.tamboui.tui.event.KeyEvent;
import picocli.CommandLine.Mixin;

import java.io.ByteArrayOutputStream;
import java.io.Console;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

@Register(description = "Show the diff of two files or folders in the terminal.")
public final class TuiDiff extends AbstractDiffClient {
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
    public void run() throws Exception {
        Console console = System.console();
        if (console == null || !console.isTerminal())
            throw new IOException("tuidiff needs an interactive terminal, use textdiff instead");

        DirectoryComparator comparator = renames.compare(srcPath, dstPath);
        String title = comparator.isDirMode() ? srcPath + " → " + dstPath : null;
        // What the parsers print would garble the screen: it is shown once the screen is closed.
        PrintStream stderr = System.err;
        ByteArrayOutputStream messages = new ByteArrayOutputStream();
        System.setErr(new PrintStream(messages, true, StandardCharsets.UTF_8));
        try {
            show(new TuiApp(FileEntry.of(comparator), title, this::getDiff));
        } finally {
            System.setErr(stderr);
            stderr.print(messages.toString(StandardCharsets.UTF_8));
        }
    }

    private static void show(TuiApp app) throws Exception {
        try (TuiRunner runner = TuiRunner.create(TuiConfig.builder().noTick().build())) {
            runner.run((event, r) -> {
                if (!(event instanceof KeyEvent key))
                    return false;
                try {
                    if (!app.handle(key))
                        r.quit();
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
                return true;
            }, app::render);
        }
    }
}
