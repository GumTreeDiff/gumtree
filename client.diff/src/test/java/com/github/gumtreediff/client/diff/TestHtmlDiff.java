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

import com.github.gumtreediff.actions.Diff;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TestHtmlDiff {
    @TempDir
    Path dir;

    private AlignedDiff diff(String src, String dst) throws IOException {
        Path srcFile = Files.writeString(dir.resolve("src.json"), src);
        Path dstFile = Files.writeString(dir.resolve("dst.json"), dst);
        return new AlignedDiff(src, dst, Diff.compute(srcFile.toString(), dstFile.toString()));
    }

    private String table(String src, String dst) throws IOException {
        return new HtmlDiffTable(diff(src, dst)).write();
    }

    /** The lines shown on a side, with their numbers and without their markup. */
    private static List<String> lines(String html, String side) {
        return Pattern.compile("<td data-n=\"(\\d+)\"></td><td class=\"" + side + "\">(.*?)</td>").matcher(html)
                .results().map(cell -> cell.group(1) + ":" + cell.group(2).replaceAll("<[^>]*>", "")).toList();
    }

    /** An array with an element on each line, from 0. */
    private static String array(int size) {
        return IntStream.range(0, size).mapToObj(i -> "  " + i).collect(Collectors.joining(",\n", "[\n", "\n]\n"));
    }

    @Test
    void showsAllTheLinesOfBothSides() throws IOException {
        String html = table("{\n  \"a\": \"<1> & 2\"\n}\n", "{\n  \"b\": true,\n  \"a\": \"<1> & 2\"\n}\n");
        assertEquals(List.of("1:{", "2:  \"a\": \"&lt;1&gt; &amp; 2\"", "3:}"), lines(html, "src"));
        assertEquals(List.of("1:{", "2:  \"b\": true,", "3:  \"a\": \"&lt;1&gt; &amp; 2\"", "4:}"), lines(html, "dst"));
    }

    @Test
    void marksTheCharactersThatDifferInAnUpdate() throws IOException {
        String html = table("{\"a\": 1000}", "{\"a\": 1001}");
        assertThat(html, containsString("<span class=\"upd\" data-c=\"0\">100<b>0</b></span>"));
        assertThat(html, containsString("<span class=\"upd\" data-c=\"0\">100<b>1</b></span>"));
    }

    @Test
    void doesNotPaintTheIndentation() throws IOException {
        String html = table("[\n  1\n]", "[\n  1,\n  {\n    \"a\": 2\n  }\n]");
        assertThat(html, containsString("<td class=\"dst\">  <span class=\"add\">{</span></td>"));
        assertThat(html, containsString("<td class=\"dst\">  <span class=\"add\">}</span></td>"));
    }

    @Test
    void foldsTheLinesFarFromTheChanges() throws IOException {
        String src = array(30);
        String html = table(src, src.replace("  15,\n", "  15,\n  99,\n"));
        // Three lines stay visible on both sides of line 18, which is inserted.
        assertThat(html, containsString(">14 unchanged lines<"));
        assertThat(html, containsString(">12 unchanged lines<"));
        assertEquals(2, html.split("<tbody class=\"folded\">", -1).length - 1);
        assertEquals(33, lines(html, "dst").size());
    }

    @Test
    void doesNotFoldTheLinesThatOnlyDifferByTheirLayout() throws IOException {
        String src = array(30);
        String html = table(src, src.replace("  15,\n", "     15,\n"));
        assertThat(html, not(containsString("<span")));
        assertEquals(2, html.split("<tbody class=\"folded\">", -1).length - 1);
    }

    @Test
    void doesNotFoldAFewLines() throws IOException {
        assertThat(table(array(6), array(6).replace("  0,\n", "  99,\n  0,\n")), not(containsString("unfold")));
    }

    @Test
    void linksBothSidesOfAMove() throws IOException {
        String html = table("[{\"k\": [1, 2, 3]}, 4, 5, 6]", "[4, 5, 6, {\"k\": [1, 2, 3]}]");
        assertEquals(2, html.split("<span class=\"mv\" data-c=\"0\">", -1).length - 1);
    }

    @Test
    void marksThePlacesToVisit() throws IOException {
        String src = array(30);
        String dst = src.replace("  5,\n", "  5,\n  77,\n").replace("  25,\n", "  25,\n  99,\n");
        assertEquals(2, diff(src, dst).stops.size());
        assertEquals(2, table(src, dst).split("<tr data-stop=\"1\">", -1).length - 1);
    }

    @Test
    void writesAStandalonePage() throws IOException {
        String src = Files.writeString(dir.resolve("before.json"), "{\"a\": 1}").toString();
        String dst = Files.writeString(dir.resolve("after.json"), "{\"a\": 1, \"b\": [2]}").toString();
        CommandRun run = CommandRun.of("htmldiff", src, dst);
        assertEquals(0, run.exitCode, run.toString());
        assertThat(run.out, containsString("<span class=\"tab\">before.json</span>"));
        assertThat(run.out, containsString("<span class=\"tab\">after.json</span>"));
        assertThat(run.out, not(containsString("src=")));
        assertThat(run.out, not(containsString("href=")));
    }
}
