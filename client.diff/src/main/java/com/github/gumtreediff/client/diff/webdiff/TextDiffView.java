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

import j2html.tags.specialized.HtmlTag;

import java.io.File;

import static j2html.TagCreator.*;

public class TextDiffView {

    /** srcPath and dstPath are the paths of the files shown to the user. */
    public static HtmlTag build(File srcFile, File dstFile, String srcPath, String dstPath, int id) {
        return html(
            Page.head(),
            body(
                div(
                    Page.toolbar(Page.settings(true), Page.theme(), Page.help(Page.SEARCH, Page.SEARCH_NEXT, Page.LIST, Page.QUIT), Page.navigation(true)),
                    div(
                        div(
                            Page.paneHeader(srcPath, dstPath, srcFile, dstFile),
                            div().withId("container").withClass("editor")
                        ).withClass("pane")
                    ).withClass("panes")
                ).withClasses("page", "fill"),
                script("config = { file: \"" + jsString(srcFile.getName()) + "\", left: " + getLeftJsConfig(id)
                        + ", right: " + getRightJsConfig(id)
                        + "};"),
                script().withSrc("/monaco/min/vs/loader.js"),
                script().withSrc("/dist/text-diff.js")
            )
        ).withLang("en");
    }

    private static String jsString(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String getLeftJsConfig(int id) {
        StringBuilder b = new StringBuilder();
        b.append("{");
        b.append("url:").append("\"/left/" + id + "\"").append(",");
        b.append("}");
        return b.toString();
    }

    private static String getRightJsConfig(int id) {
        StringBuilder b = new StringBuilder();
        b.append("{");
        b.append("url:").append("\"/right/" + id + "\"").append(",");
        b.append("}");
        return b.toString();
    }
}
