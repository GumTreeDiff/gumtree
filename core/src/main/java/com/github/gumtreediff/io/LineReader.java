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
 * Copyright 2011-2015 Jean-Rémy Falleri <jr.falleri@gmail.com>
 * Copyright 2011-2015 Floréal Morandat <florealm@gmail.com>
 */

package com.github.gumtreediff.io;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A reader that records where the lines end while its content is read, to convert between
 * offsets and (line, column) positions. Only the content read so far can be converted.
 *
 * <p>Offsets start at 0, lines and columns start at 1. Offsets and columns count Java chars.
 * A line ends with \n, \r\n or a lone \r, and its terminator belongs to it.
 */
public class LineReader extends Reader {

    /**
     * Parent reader
     */
    private final Reader reader;

    /**
     * Current offset position of the reader
     */
    private int currentPos = 0;

    /**
     * Whether the last character read is a carriage return
     */
    private boolean afterCarriageReturn = false;

    /**
     * Offset of the last character of the line preceding each line, -1 for the first line
     */
    private final List<Integer> lines = new ArrayList<>(List.of(-1));

    /**
     * Instantiate a new LineReader
     *
     * @param parent reader
     */
    public LineReader(Reader parent) {
        reader = parent;
    }

    @Override
    public int read(char[] cbuf, int off, int len) throws IOException {
        int r = reader.read(cbuf, off, len);
        for (int i = 0; i < r; i++)
            recordCharacter(cbuf[off + i]);
        return r;
    }

    private void recordCharacter(char c) {
        if (c == '\n' && afterCarriageReturn)
            lines.set(lines.size() - 1, currentPos); // \r\n ends a single line
        else if (c == '\n' || c == '\r')
            lines.add(currentPos);
        afterCarriageReturn = c == '\r';
        currentPos++;
    }

    @Override
    public void close() throws IOException {
        reader.close();
    }

    /**
     * Converts a position given as a (line, column) into an offset. A column past the end of
     * the line is not detected.
     *
     * @param line   in the associated stream, starting at 1
     * @param column in the associated stream, starting at 1
     * @return position as offset in the stream
     * @throws IllegalArgumentException if the line has not been read or the column is less than 1
     */
    public int offsetFor(int line, int column) {
        if (line < 1 || line > lines.size())
            throw new IllegalArgumentException(
                    "Line " + line + " is not between 1 and " + lines.size());
        if (column < 1)
            throw new IllegalArgumentException("Column " + column + " is less than 1");

        return lines.get(line - 1) + column;
    }

    /**
     * Converts a position given as an offset into a (line, column) array.
     *
     * @param offset in the associated stream, up to the offset following the last character read
     * @return position as (line, column) in the stream, both starting at 1
     * @throws IllegalArgumentException if the offset is negative or has not been read
     */
    public int[] positionFor(int offset) {
        if (offset < 0 || offset > currentPos)
            throw new IllegalArgumentException(
                    "Offset " + offset + " is not between 0 and " + currentPos);

        int index = Collections.binarySearch(lines, offset);
        // The line is the number of entries strictly before the offset
        int line = index < 0 ? -index - 1 : index;
        return new int[] { line, offset - lines.get(line - 1) };
    }

}
