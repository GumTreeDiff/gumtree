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

/**
 * Standalone HTML page showing a diff side by side, with its style and script
 * embedded so that it can be opened anywhere, offline.
 */
public final class HtmlDiffView {

    private HtmlDiffView() {}

    public static HtmlTag build(File srcFile, File dstFile, Diff diff) throws IOException {
        var builder = new HtmlDiffBuilder(srcFile, dstFile, diff);
        builder.produce();
        return html(
            head(
                meta().withCharset("utf-8"),
                meta().withName("viewport").withContent("width=device-width, initial-scale=1.0"),
                title(srcFile.getName() + " → " + dstFile.getName() + " · GumTree"),
                style(rawHtml(readResource("htmldiff/htmldiff.css")))
            ),
            body(
                header(
                    span(span().withClass("del"), text(" deleted")),
                    span(span().withClass("add"), text(" added")),
                    span(span().withClass("mv"), text(" moved")),
                    span(span().withClass("upd"), text(" updated")),
                    span("Click a moved or updated node to show its counterpart · n: next change · Esc: clear")
                            .withClass("help")
                ).withClass("legend"),
                main(
                    div(
                        h2(srcFile.getName()),
                        pre(rawHtml(builder.getSrcDiff()))
                    ).withClass("pane"),
                    div(
                        h2(dstFile.getName()),
                        pre(rawHtml(builder.getDstDiff()))
                    ).withClass("pane")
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
