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

import com.github.gumtreediff.actions.Diff;
import j2html.tags.specialized.HtmlTag;

import static j2html.TagCreator.*;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Standalone HTML page showing a diff side by side, with its style and script
 * embedded so that it can be opened anywhere, offline.
 */
public final class HtmlDiffView {

    private HtmlDiffView() {}

    public static HtmlTag build(File srcFile, File dstFile, Diff diff) throws IOException {
        AlignedDiff alignedDiff = new AlignedDiff(Files.readString(srcFile.toPath()),
                Files.readString(dstFile.toPath()), diff);
        return html(
            head(
                meta().withCharset("utf-8"),
                meta().withName("viewport").withContent("width=device-width, initial-scale=1.0"),
                title(srcFile.getName() + " → " + dstFile.getName() + " · GumTree"),
                style(rawHtml(readResource("htmldiff/htmldiff.css"))),
                // Without the script, for instance where it is blocked, nothing is folded.
                script(rawHtml("document.documentElement.classList.add('scripted')"))
            ),
            body(
                header(
                    div(
                        button("‹ Previous").withType("button").withId("previous").withTitle("Previous change (p)"),
                        button("Next ›").withType("button").withId("next").withTitle("Next change (n)"),
                        span().withId("position"),
                        button("Unfold all").withType("button").withId("unfold").withTitle("Unfold or fold (u)")
                    ).withClass("controls"),
                    div(
                        span("deleted").withClass("del"),
                        span("inserted").withClass("add"),
                        span("moved").withClass("mv"),
                        span("updated").withClass("upd")
                    ).withClass("legend"),
                    span("Click a moved or updated node, or press m, to go to its other side").withClass("help")
                ),
                table(
                    colgroup(col().withClass("number"), col(), col().withClass("number"), col()),
                    thead(tr(
                        th(span(srcFile.getName()).withClass("tab")).attr("colspan", 2),
                        th(span(dstFile.getName()).withClass("tab")).attr("colspan", 2)
                    )),
                    rawHtml(new HtmlDiffTable(alignedDiff).write())
                ),
                script(rawHtml(readResource("htmldiff/htmldiff.js")))
            )
        ).withLang("en");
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
