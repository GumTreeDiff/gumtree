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

import dev.tamboui.buffer.Buffer;
import dev.tamboui.style.Style;
import dev.tamboui.text.CharWidth;
import dev.tamboui.text.CharWidth.TruncatePosition;

/**
 * The title and status bars of the screens.
 */
final class Bars {
    static final Style STYLE = Style.EMPTY.reversed();

    private Bars() {}

    /** Draws a text, cut at the given place when it is too long, over the whole width of the bar. */
    static void render(Buffer buffer, int x, int y, int width, String text, TruncatePosition cut) {
        if (width < 1)
            return;
        String shown = " " + CharWidth.truncateWithEllipsis(text, width - 1, cut);
        buffer.setString(x, y, shown + " ".repeat(Math.max(0, width - CharWidth.of(shown))), STYLE);
    }
}
