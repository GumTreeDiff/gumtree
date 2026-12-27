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

import com.github.gumtreediff.client.diff.FileEntry;
import dev.tamboui.layout.Rect;
import dev.tamboui.style.Color;
import dev.tamboui.style.Style;
import dev.tamboui.terminal.Frame;
import dev.tamboui.text.CharWidth;
import dev.tamboui.text.CharWidth.TruncatePosition;
import dev.tamboui.tui.event.KeyEvent;

import java.util.List;

/**
 * The list of the changed files of two folders.
 */
final class FileListScreen {
    private final List<FileEntry> entries;
    private final String title;
    private int selected;
    private int top;
    private int height = 1;

    FileListScreen(List<FileEntry> entries, String title) {
        this.entries = entries;
        this.title = title;
    }

    int selected() {
        return selected;
    }

    void select(int index) {
        selected = Math.max(0, Math.min(index, entries.size() - 1));
    }

    /** Applies a key that moves the selection, and tells whether it is a known one. */
    boolean handle(KeyEvent key) {
        if (key.isUp() || key.isChar('k') || key.isChar('p'))
            select(selected - 1);
        else if (key.isDown() || key.isChar('j') || key.isChar('n'))
            select(selected + 1);
        else if (key.isPageUp())
            select(selected - height);
        else if (key.isPageDown() || key.isChar(' '))
            select(selected + height);
        else if (key.isHome() || key.isChar('g'))
            select(0);
        else if (key.isEnd() || key.isChar('G'))
            select(entries.size() - 1);
        else
            return false;
        return true;
    }

    void render(Frame frame) {
        Rect area = frame.area();
        if (area.height() < 3 || area.width() < 6)
            return;
        height = area.height() - 2;
        top = Math.max(selected - height + 1, Math.min(top, selected));
        top = Math.max(0, Math.min(top, entries.size() - height));
        Bars.render(frame.buffer(), 0, 0, area.width(), title, TruncatePosition.START);
        for (int y = 0; y < height && top + y < entries.size(); y++) {
            FileEntry entry = entries.get(top + y);
            Style style = top + y == selected ? Style.EMPTY.reversed() : Style.EMPTY;
            frame.buffer().setString(1, y + 1, entry.status().name().substring(0, 1), color(entry).bold());
            frame.buffer().setString(3, y + 1, CharWidth.truncateWithEllipsis(entry.describe(),
                    area.width() - 3, TruncatePosition.START), style);
        }
        String status = entries.isEmpty() ? "No changed files  |  q quit"
                : "file " + (selected + 1) + "/" + entries.size() + "  "
                + entries.get(selected).status().name().toLowerCase() + "  |  j/k select  Enter open  q quit";
        Bars.render(frame.buffer(), 0, area.height() - 1, area.width(), status, TruncatePosition.END);
    }

    private static Style color(FileEntry entry) {
        return Style.EMPTY.fg(switch (entry.status()) {
            case MODIFIED -> Color.YELLOW;
            case RENAMED, MOVED -> Color.BLUE;
            case DELETED -> Color.RED;
            case ADDED -> Color.GREEN;
        });
    }
}
