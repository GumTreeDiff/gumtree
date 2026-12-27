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
import com.github.gumtreediff.client.diff.AlignedDiff;
import com.github.gumtreediff.client.diff.AlignedDiff.Kind;
import com.github.gumtreediff.client.diff.AlignedDiff.Row;
import com.github.gumtreediff.client.diff.AlignedDiff.Side;
import com.github.gumtreediff.client.diff.SourceText;
import dev.tamboui.buffer.Buffer;
import dev.tamboui.layout.Rect;
import dev.tamboui.terminal.Frame;
import dev.tamboui.tui.event.KeyEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TestDiffScreen {
    @TempDir
    Path dir;

    private AlignedDiff diff(String src, String dst) throws IOException {
        Path srcFile = Files.writeString(dir.resolve("src.json"), src);
        Path dstFile = Files.writeString(dir.resolve("dst.json"), dst);
        return new AlignedDiff(src, dst, Diff.compute(srcFile.toString(), dstFile.toString()));
    }

    private static String render(DiffScreen screen, int width, int height) {
        Buffer buffer = Buffer.empty(new Rect(0, 0, width, height));
        screen.render(Frame.forTesting(buffer));
        StringBuilder text = new StringBuilder();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++)
                text.append(buffer.get(x, y).symbol());
            text.append('\n');
        }
        return text.toString();
    }

    @Test
    void splitsAllLineTerminators() {
        SourceText text = new SourceText("a\r\nb\rc\n");
        assertEquals(List.of("a", "b", "c"), text.lines().stream().map(SourceText.Line::text).toList());
        assertEquals(1, text.lineAt(3));
        assertEquals(2, text.lineAt(5));
    }

    @Test
    void alignsInsertedLine() throws IOException {
        AlignedDiff diff = diff("[\n1,\n2\n]\n", "[\n1,\n3,\n2\n]\n");
        assertEquals(List.of(new Row(0, 0), new Row(1, 1), new Row(-1, 2), new Row(2, 3), new Row(3, 4)),
                diff.rows);
        assertEquals(1, diff.stops.size());
        assertEquals(2, diff.stops.get(0).row());
        assertEquals(Kind.INSERT, diff.kindAt(Side.DST, 5));
        assertNull(diff.kindAt(Side.DST, 2));
    }

    @Test
    void visitsChanges() throws IOException {
        DiffScreen screen = new DiffScreen(diff("[\n1,\n2\n]\n", "[\n1,\n3,\n2\n]\n"), "old", "new", "", "", "q quit");
        assertThat(render(screen, 100, 10), containsString("1 place to visit"));
        screen.handle(KeyEvent.ofChar('n'));
        assertThat(render(screen, 100, 10), containsString("1/1  insert L3"));
    }

    /** The rows of the stops, and the number of changes of each. */
    private static List<List<Integer>> stops(AlignedDiff diff) {
        return diff.stops.stream().map(stop -> List.of(stop.row(), stop.changes().size())).toList();
    }

    @Test
    void visitsChangesOnTouchingRowsAtOnce() throws IOException {
        AlignedDiff diff = diff("[\n1,\n2,\n3,\n4,\n5\n]\n", "[\n10, 11,\n20,\n3,\n4,\n50\n]\n");
        assertEquals(List.of(1, 5), diff.stops.stream().map(AlignedDiff.Stop::row).toList());
        DiffScreen screen = new DiffScreen(diff, "old", "new", "", "", "q quit");
        screen.handle(KeyEvent.ofChar('n'));
        assertThat(render(screen, 100, 10), containsString("1/2  L2  "));
    }

    /** An array moves to the end of a new array of 30 lines. */
    private AlignedDiff longInsertion() throws IOException {
        StringBuilder values = new StringBuilder();
        for (int i = 0; i < 30; i++)
            values.append("\"a").append(i).append("\",\n");
        return diff("[\n[\"moved\", 0],\n1,\n2,\n3\n]\n", "[\n1,\n2,\n3,\n[\n" + values + "[\"moved\", 0]\n]\n]\n");
    }

    @Test
    void stopsAgainInLongRunsOfChanges() throws IOException {
        // Row 1 is the deleted line, 5 the start of the new array, whose first 19 values are seen from there.
        assertEquals(List.of(List.of(1, 1), List.of(5, 20), List.of(25, 12)), stops(longInsertion()));
    }

    @Test
    void showsAllTheChangesOfAStop() throws IOException {
        DiffScreen screen = new DiffScreen(longInsertion(), "old", "new", "", "", "q quit");
        render(screen, 100, 24);
        screen.handle(KeyEvent.ofChar('n'));
        screen.handle(KeyEvent.ofChar('n'));
        assertThat(render(screen, 100, 24), containsString("\"a18\""));
        assertThat(render(screen, 100, 24), containsString("2/3  L5  20 inserted"));
    }

    @Test
    void goesToTheOtherEndOfAMoveAndBack() throws IOException {
        DiffScreen screen = new DiffScreen(longInsertion(), "old", "new", "", "", "q quit");
        render(screen, 100, 24);
        screen.handle(KeyEvent.ofChar('n'));
        assertThat(render(screen, 100, 24), containsString("1/3  move L2 → L36"));
        screen.handle(KeyEvent.ofChar('m'));
        assertThat(render(screen, 100, 24), containsString("3/3  L25  11 inserted, 1 moved"));
        screen.handle(KeyEvent.ofChar('m'));
        assertThat(render(screen, 100, 24), containsString("1/3  move"));
    }

    @Test
    void showsOneSideWhenNarrow() throws IOException {
        DiffScreen screen = new DiffScreen(diff("[1]", "[2]"), "old", "new", "", "", "q quit");
        assertThat(render(screen, 40, 5), not(containsString("old")));
        assertThat(render(screen, 100, 5), containsString("old"));
    }

    @Test
    void rendersWideCharactersTabsAndEmptyFrames() throws IOException {
        DiffScreen screen = new DiffScreen(diff("[\n\t\"😀é日\"]", "[\n\t\"😀日\"]"), "old", "new", "", "", "q quit");
        assertThat(render(screen, 100, 5), containsString("    \"😀"));
        for (int width = 0; width < 12; width++)
            for (int height = 0; height < 6; height++)
                render(screen, width, height);
    }

    @Test
    void acceptsIdenticalFiles() throws IOException {
        DiffScreen screen = new DiffScreen(diff("[1]", "[1]"), "old", "new", "", "", "q quit");
        for (char key : "npmGg".toCharArray())
            screen.handle(KeyEvent.ofChar(key));
        assertThat(render(screen, 100, 5), containsString("No changes"));
    }

    @Test
    void showsNameOfFileWhenPathIsLong() throws IOException {
        DiffScreen screen = new DiffScreen(diff("[1]", "[2]"), "a/".repeat(60) + "Old.java", "new", "", "", "");
        assertThat(render(screen, 100, 5), containsString("Old.java"));
    }

    @Test
    void scrollsSidewaysOnlyAsNeeded() throws IOException {
        String line = "[\"" + "x".repeat(30) + "\", 1, \"" + "y".repeat(20) + "\", ";
        DiffScreen screen = new DiffScreen(diff(line + "2]", line + "3]"), "old", "new", "", "", "");
        render(screen, 100, 5);
        screen.handle(KeyEvent.ofChar('n'));
        String text = render(screen, 100, 5);
        assertThat(text, containsString("3]"));
        assertThat(text, containsString("xxxx"));
    }

    @Test
    void diffsLinesWithoutTree() {
        AlignedDiff diff = new AlignedDiff("a\nb\nc\n", "a\nB\nB2\nc\nd\n");
        assertEquals(List.of(Kind.UPDATE, Kind.INSERT),
                diff.stops.stream().map(s -> s.changes().getFirst().kind()).toList());
        assertEquals("2 lines", diff.stops.get(0).changes().getFirst().node());
        assertEquals(Kind.UPDATE, diff.kindAt(Side.DST, 2));
        assertNull(diff.kindAt(Side.DST, 0));
        assertEquals(0, new AlignedDiff("a\n", "a\n").stops.size());
        assertEquals(1, new AlignedDiff("", "a\n\nb").stops.size());
        assertEquals(1, new AlignedDiff("a\n\nb", "").stops.size());
    }
}
