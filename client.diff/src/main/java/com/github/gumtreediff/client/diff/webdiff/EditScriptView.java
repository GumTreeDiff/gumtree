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

package com.github.gumtreediff.client.diff.webdiff;

import com.github.gumtreediff.actions.Diff;
import com.github.gumtreediff.io.ActionsIoUtils;
import j2html.tags.DomContent;
import j2html.tags.specialized.HtmlTag;

import static j2html.TagCreator.*;

import java.io.File;
import java.io.IOException;

public class EditScriptView {

    /** srcPath and dstPath are the paths of the files shown to the user. */
    public static HtmlTag build(File srcFile, File dstFile, String srcPath, String dstPath, Diff diff,
                                String selectedMatcherId, String selectedGeneratorId, int id,
                                DomContent fileNavigation) throws IOException {
        String returnTo = "/edit-script/" + id;
        return html(
            Page.head(),
            body(
                div(
                    Page.toolbar(
                        fileNavigation,
                        Page.settings(selectedMatcherId, selectedGeneratorId, returnTo),
                        Page.theme(),
                        Page.help(Page.TOP, Page.BOTTOM, Page.NEXT_FILE, Page.PREVIOUS_FILE, Page.LIST, Page.QUIT),
                        Page.navigation(true)
                    ),
                    div(
                        div(
                            Page.paneHeader("Edit script", srcPath, dstPath, srcFile, dstFile),
                            pre(ActionsIoUtils.toText(diff.src, diff.editScript, diff.mappings).toString())
                                    .withClasses("edit-script", "scroll-area")
                        ).withClass("pane")
                    ).withClass("panes")
                ).withClasses("page", "fill", "narrow")
            )
        ).withLang("en");
    }
}
