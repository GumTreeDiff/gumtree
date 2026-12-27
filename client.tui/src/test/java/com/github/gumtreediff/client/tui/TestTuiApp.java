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

import com.github.gumtreediff.actions.Diff;
import com.github.gumtreediff.client.diff.FileEntry;
import com.github.gumtreediff.io.DirectoryComparator;
import dev.tamboui.buffer.Buffer;
import dev.tamboui.layout.Rect;
import dev.tamboui.terminal.Frame;
import dev.tamboui.tui.event.KeyCode;
import dev.tamboui.tui.event.KeyEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestTuiApp {
    @TempDir
    Path dir;

    private Path src;
    private Path dst;

    @BeforeEach
    void createFolders() throws IOException {
        src = Files.createDirectories(dir.resolve("src"));
        dst = Files.createDirectories(dir.resolve("dst"));
        write("a.json", "[1]", "[2]");
        write("b.bin", "\0a", "\0b");
        write("c.unknown", "one\ntwo", "one\n2");
        write("d.json", "[1", "[2");
        write("deleted.json", "{\"some\": \"content\"}", null);
        write("same.json", "[]", "[]");
        write("added.json", null, "[true, false]");
    }

    private void write(String name, String srcText, String dstText) throws IOException {
        if (srcText != null)
            Files.writeString(src.resolve(name), srcText);
        if (dstText != null)
            Files.writeString(dst.resolve(name), dstText);
    }

    private static TuiApp app(Path src, Path dst) throws IOException {
        DirectoryComparator comparator = new DirectoryComparator(src.toString(), dst.toString());
        comparator.compare();
        return new TuiApp(FileEntry.of(comparator), comparator.isDirMode() ? "title" : null, Diff::compute);
    }

    private static String render(TuiApp app) {
        Buffer buffer = Buffer.empty(new Rect(0, 0, 120, 12));
        app.render(Frame.forTesting(buffer));
        StringBuilder text = new StringBuilder();
        for (int y = 0; y < 12; y++) {
            for (int x = 0; x < 120; x++)
                text.append(buffer.get(x, y).symbol());
            text.append('\n');
        }
        return text.toString();
    }

    private static void press(TuiApp app, String keys) throws IOException {
        for (char key : keys.toCharArray())
            assertTrue(app.handle(key == '\n' ? KeyEvent.ofKey(KeyCode.ENTER) : KeyEvent.ofChar(key)));
    }

    @Test
    void listsChangedFiles() throws IOException {
        String text = render(app(src, dst));
        for (String line : List.of("M a.json", "M b.bin  (binary)", "D deleted.json", "A added.json", "file 1/6"))
            assertThat(text, containsString(line));
    }

    @Test
    void opensFilesAndReturnsToTheList() throws IOException {
        TuiApp app = app(src, dst);
        press(app, "\n");
        assertThat(render(app), containsString("file 1/6  |  1 place to visit"));
        // The binary file is skipped.
        press(app, "N");
        assertThat(render(app), containsString("file 3/6  |  1 place to visit  |  line diff: no tree generator"));
        press(app, "N");
        assertThat(render(app), containsString("line diff: cannot parse the files"));
        press(app, "NN");
        assertThat(render(app), containsString("file 6/6  |  1 place to visit"));
        press(app, "Nq");
        assertThat(render(app), containsString("file 6/6  added"));
        assertFalse(app.handle(KeyEvent.ofChar('q')));
    }

    @Test
    void doesNotOpenBinaryFiles() throws IOException {
        TuiApp app = app(src, dst);
        press(app, "j\n");
        assertThat(render(app), containsString("file 2/6  modified"));
        assertThrows(IOException.class, () -> app(src.resolve("b.bin"), dst.resolve("b.bin")));
    }

    @Test
    void opensTheOnlyFile() throws IOException {
        TuiApp app = app(src.resolve("a.json"), dst.resolve("a.json"));
        assertThat(render(app), containsString("1 place to visit"));
        press(app, "nN");
        assertFalse(app.handle(KeyEvent.ofChar('q')));
    }

    @Test
    void acceptsIdenticalFolders() throws IOException {
        TuiApp app = app(src, src);
        press(app, "jk\nG");
        assertThat(render(app), containsString("No changed files"));
    }
}
