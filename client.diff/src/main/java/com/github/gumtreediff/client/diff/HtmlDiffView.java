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
package com.github.gumtreediff.client.diff;

import com.github.gumtreediff.client.diff.AlignedDiff.Side;
import com.github.gumtreediff.client.diff.FileEntry.Status;
import j2html.tags.DomContent;
import j2html.tags.specialized.ButtonTag;
import j2html.tags.specialized.HtmlTag;
import j2html.tags.specialized.SpanTag;
import j2html.tags.specialized.TableTag;
import j2html.tags.specialized.ThTag;

import static j2html.TagCreator.*;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Standalone HTML page showing the diffs of the changed files side by side, one below the other,
 * with its style and script embedded so that it can be opened anywhere, offline.
 */
public final class HtmlDiffView {
    private final List<FileEntry> entries;
    private final FileDiff.Differ differ;
    private final boolean withFileList;
    private final boolean withAllLines;
    /** The number of places to visit in each file. */
    private final int[] changeCounts;

    private HtmlDiffView(List<FileEntry> entries, FileDiff.Differ differ, boolean withFileList,
                         boolean withAllLines) {
        this.entries = entries;
        this.differ = differ;
        this.withFileList = withFileList;
        this.withAllLines = withAllLines;
        changeCounts = new int[entries.size()];
    }

    /**
     * Builds the page.
     *
     * @param title the title of the page
     * @param withFileList whether the page starts with the list of the files
     * @param withAllLines whether the page holds the unchanged lines far from the changes, folded
     */
    public static HtmlTag build(String title, List<FileEntry> entries, FileDiff.Differ differ,
                                boolean withFileList, boolean withAllLines) throws IOException {
        return new HtmlDiffView(entries, differ, withFileList, withAllLines).page(title);
    }

    private HtmlTag page(String title) throws IOException {
        List<DomContent> files = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++)
            files.add(file(entries.get(i), i));
        return html(
            head(
                meta().withCharset("utf-8"),
                meta().withName("viewport").withContent("width=device-width, initial-scale=1.0"),
                title(title + " · GumTree"),
                style(rawHtml(readResource("htmldiff/htmldiff.css"))),
                // Without the script, for instance where it is blocked, nothing is folded.
                script(rawHtml("document.documentElement.classList.add('scripted')"))
            ),
            body(
                header(
                    div(
                        iff(withFileList, command("list", "l", "Back to the list of files", "List ", "")),
                        div(
                            command("previous", "p", "Previous change", "‹ ", ""),
                            span().withId("position").withClass("position"),
                            command("next", "n", "Next change", "", " ›")
                        ).withClass("group"),
                        iff(withFileList, div(
                            command("previous-file", "P", "Previous file", "‹ ", ""),
                            span().withId("file-position").withClass("position"),
                            command("next-file", "N", "Next file", "", " ›")
                        ).withClass("group")),
                        command("other-side", "m", "Go to the other side of a moved or updated node, or click it",
                                "Other side ", ""),
                        command("unfold", "u", "Unfold or fold the unchanged lines", "Unfold all ", "")
                    ).withClass("controls"),
                    div(
                        span("deleted").withClass("del"),
                        span("inserted").withClass("add"),
                        span("moved").withClass("mv"),
                        span("updated").withClass("upd")
                    ).withClass("legend")
                ),
                iff(withFileList, fileList()),
                each(files.stream()),
                script(rawHtml(readResource("htmldiff/htmldiff.js")))
            )
        ).withLang("en");
    }

    /** A button showing its key. */
    private static ButtonTag command(String id, String key, String description, String before, String after) {
        return button(span(before), kbd(key), span(after)).withType("button").withId(id).withTitle(description);
    }

    private DomContent fileList() {
        List<DomContent> items = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            FileEntry entry = entries.get(i);
            boolean isRenamed = entry.src() != null && entry.dst() != null
                    && !entry.srcName().equals(entry.dstName());
            items.add(li(a(
                status(entry),
                span(
                    iff(isRenamed, span(path(entry.srcName()), text(" → "))),
                    path(entry.dst() == null ? entry.srcName() : entry.dstName())
                ).withClass("path"),
                iff(!entry.note().isEmpty(), span(entry.note()).withClass("note").withTitle("Similarity")),
                iff(entry.binary(), span("binary").withClass("note")),
                iff(changeCounts[i] > 0, span(count(changeCounts[i], "change")).withClass("changes"))
            ).withHref("#file-" + i)));
        }
        List<String> counts = new ArrayList<>();
        for (Status status : Status.values()) {
            long count = entries.stream().filter(entry -> entry.status() == status).count();
            if (count > 0)
                counts.add(count + " " + status.name().toLowerCase(Locale.ROOT));
        }
        return nav(
            h1(text(entries.isEmpty() ? "No changed files" : count(entries.size(), "changed file")),
                    span(String.join(", ", counts)).withClass("note")),
            iff(!entries.isEmpty(), ul(each(items.stream())))
        );
    }

    private static String count(int count, String name) {
        return count + " " + name + (count == 1 ? "" : "s");
    }

    /** A path, whose folders are less visible than the name of the file. */
    private static DomContent path(String path) {
        int nameIndex = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\')) + 1;
        return each(span(path.substring(0, nameIndex)).withClass("folder"),
                span(path.substring(nameIndex)).withClass("name"));
    }

    private static SpanTag status(FileEntry entry) {
        String name = entry.status().name();
        return span(name.substring(0, 1)).withClasses("status", name.toLowerCase(Locale.ROOT))
                .withTitle(name.toLowerCase(Locale.ROOT));
    }

    private TableTag file(FileEntry entry, int index) throws IOException {
        List<Side> sides = new ArrayList<>();
        if (entry.src() != null)
            sides.add(Side.SRC);
        if (entry.dst() != null)
            sides.add(Side.DST);

        String notice = "";
        DomContent content;
        if (entry.binary())
            content = message("Binary file", sides);
        else if (entry.status() == Status.MOVED)
            content = message("Moved without changes", sides);
        else {
            FileDiff file = FileDiff.of(entry, differ);
            notice = file.notice();
            changeCounts[index] = file.diff().stops.size();
            if (notice.isEmpty() && file.diff().stops.isEmpty() && sides.size() == 2)
                notice = "no change in the syntax tree";
            content = file.diff().rows.isEmpty() ? message("Empty file", sides)
                    : rawHtml(new HtmlDiffTable(file.diff(), sides, withAllLines).write());
        }

        List<DomContent> tabs = new ArrayList<>();
        for (Side side : sides)
            tabs.add(tab(entry, side, side == sides.getFirst(), side == sides.getLast() ? notice : ""));
        return table(
            colgroup(each(sides, side -> each(col().withClass("number"), col()))),
            thead(tr(each(tabs.stream()))),
            content
        ).withId("file-" + index);
    }

    private static DomContent message(String text, List<Side> sides) {
        return tbody(tr(td(text).attr("colspan", 2 * sides.size()))).withClass("omitted");
    }

    /** The name of a file. In a list, the first one has its status and a button hiding it. */
    private ThTag tab(FileEntry entry, Side side, boolean isFirst, String notice) {
        String path = side == Side.SRC ? entry.srcName() : entry.dstName();
        return th(div(
            iff(isFirst && withFileList, button().withType("button").withClass("collapse").withTitle("Hide or show this file")),
            span(
                iff(isFirst && withFileList, status(entry)),
                // A long path is cut at the end of its folders, to keep the name of the file.
                path(path)
            ).withClass("tab").withTitle(path),
            iff(!notice.isEmpty(), span(notice).withClass("notice"))
        ).withClass("tabs")).attr("colspan", 2);
    }

    private static String readResource(String name) {
        try (InputStream in = HtmlDiffView.class.getClassLoader().getResourceAsStream(name)) {
            if (in == null)
                throw new IllegalStateException("Missing resource " + name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
