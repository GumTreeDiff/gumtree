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
 * Copyright 2020 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.client.diff.webdiff;

import j2html.tags.DomContent;
import j2html.tags.specialized.HtmlTag;

import java.io.File;

import static j2html.TagCreator.*;

public class TextDiffView {

    /**
     * srcPath and dstPath are the paths of the files shown to the user, and hasTree tells whether
     * the files have the other views.
     */
    public static HtmlTag build(File srcFile, File dstFile, String srcPath, String dstPath, int id,
                                boolean hasTree, DomContent fileNavigation) {
        return build(Page.paneHeader(srcPath, dstPath, srcFile, dstFile), srcFile.getName(),
                "left: { url: \"/left/" + id + "\" }, right: { url: \"/right/" + id + "\" }",
                hasTree ? Page.views(id, "text-diff") : null, fileNavigation);
    }

    /**
     * A single file read from url, under the given header: a deleted (kind "deleted") or added
     * (kind "added") file is tinted with its change color, a moved one (kind "moved") is not.
     */
    public static HtmlTag buildSingle(File file, DomContent header, String kind, String url,
                                      DomContent fileNavigation) {
        return build(header, file.getName(),
                "single: { kind: \"" + jsString(kind) + "\", url: \"" + jsString(url) + "\" }", null, fileNavigation);
    }

    /** sources is the rest of the page's config object: the urls of the files to show. */
    private static HtmlTag build(DomContent header, String fileName, String sources, DomContent views,
                                 DomContent fileNavigation) {
        return html(
            Page.head(),
            body(
                div(
                    Page.toolbar(views, fileNavigation, Page.settings(true), Page.theme(),
                            Page.help(Page.SEARCH, Page.SEARCH_NEXT, Page.NEXT_FILE, Page.PREVIOUS_FILE, Page.LIST, Page.QUIT),
                            Page.navigation(true)),
                    div(
                        div(
                            header,
                            div().withId("container").withClass("editor")
                        ).withClass("pane")
                    ).withClass("panes")
                ).withClasses("page", "fill"),
                script("config = { file: \"" + jsString(fileName) + "\", " + sources + " };"),
                script().withSrc("/monaco/min/vs/loader.js"),
                script().withSrc("/dist/text-diff.js")
            )
        ).withLang("en");
    }

    private static String jsString(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
