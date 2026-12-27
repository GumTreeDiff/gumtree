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

import com.github.gumtreediff.client.diff.FileDiff;
import com.github.gumtreediff.client.diff.FileEntry;
import dev.tamboui.terminal.Frame;
import dev.tamboui.tui.event.KeyEvent;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The terminal application: the list of the changed files, and the diff of the open one. When two
 * files are compared, there is only their diff.
 */
final class TuiApp {
    private final List<FileEntry> entries;
    private final FileDiff.Differ differ;
    /** Null when two files are compared. */
    private final FileListScreen list;
    /** The screens of the files already opened, which keep their position. */
    private final Map<Integer, DiffScreen> screens = new HashMap<>();
    /** The open diff, or null in the list. */
    private DiffScreen open;

    /** Creates the application, on the list of files when it has a title, else on the only file. */
    TuiApp(List<FileEntry> entries, String listTitle, FileDiff.Differ differ) throws IOException {
        this.entries = entries;
        this.differ = differ;
        list = listTitle == null ? null : new FileListScreen(entries, listTitle);
        if (list == null)
            open(0);
    }

    /** Applies a key, and tells whether the application goes on. */
    boolean handle(KeyEvent key) throws IOException {
        if (key.isCtrlC())
            return false;
        if (key.isChar('q')) {
            if (open == null || list == null)
                return false;
            open = null;
        } else if (open == null) {
            if (key.isConfirm() && !entries.isEmpty())
                open(list.selected());
            else
                list.handle(key);
        } else if (list != null && key.isCancel())
            open = null;
        else if (list != null && key.isChar('N'))
            openNext(1);
        else if (list != null && key.isChar('P'))
            openNext(-1);
        else
            open.handle(key);
        return true;
    }

    void render(Frame frame) {
        if (open == null)
            list.render(frame);
        else
            open.render(frame);
    }

    /** Opens the closest file in a direction, skipping the binary ones, or stays on the current one. */
    private void openNext(int step) throws IOException {
        int index = list.selected() + step;
        while (index >= 0 && index < entries.size() && entries.get(index).binary())
            index += step;
        if (index >= 0 && index < entries.size())
            open(index);
    }

    private void open(int index) throws IOException {
        FileEntry entry = entries.get(index);
        if (entry.binary()) {
            if (list == null)
                throw new IOException("cannot show the diff of binary files");
            return;
        }
        if (list != null)
            list.select(index);
        DiffScreen screen = screens.get(index);
        if (screen == null) {
            screen = load(entry, list == null ? "" : "file " + (index + 1) + "/" + entries.size());
            screens.put(index, screen);
        }
        open = screen;
    }

    private DiffScreen load(FileEntry entry, String position) throws IOException {
        FileDiff file = FileDiff.of(entry, differ);
        String keys = list == null ? "q quit" : "N/P file  q list";
        return new DiffScreen(file.diff(), entry.srcName(), entry.dstName(), position, file.notice(), keys);
    }
}
