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

package com.github.gumtreediff.client.diff;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The text of a file, split into lines that keep their offsets in the file.
 */
public final class SourceText {
    /** A line, without its terminator, starting at the given offset. */
    public record Line(int start, String text) {}

    private final List<Line> lines = new ArrayList<>();

    public SourceText(String text) {
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '\n' && c != '\r')
                continue;
            lines.add(new Line(start, text.substring(start, i)));
            if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n')
                i++;
            start = i + 1;
        }
        // No extra line after a final newline.
        if (start < text.length())
            lines.add(new Line(start, text.substring(start)));
    }

    public List<Line> lines() {
        return Collections.unmodifiableList(lines);
    }

    /** Text of the first line of a range that is not blank, or an empty string. */
    public String excerpt(int start, int end) {
        for (int i = lineAt(start); i < lines.size() && lines.get(i).start() < end; i++) {
            Line line = lines.get(i);
            int from = Math.max(0, Math.min(start - line.start(), line.text().length()));
            int to = Math.min(end - line.start(), line.text().length());
            if (from < to && !line.text().substring(from, to).isBlank())
                return line.text().substring(from, to).strip();
        }
        return "";
    }

    /** Index of the line containing an offset, or 0 when there is no line. */
    public int lineAt(int offset) {
        int low = 0;
        int high = lines.size() - 1;
        while (low < high) {
            int middle = (low + high + 1) >>> 1;
            if (lines.get(middle).start() <= offset)
                low = middle;
            else
                high = middle - 1;
        }
        return low;
    }
}
