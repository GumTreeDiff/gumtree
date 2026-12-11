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
import j2html.tags.specialized.HtmlTag;

import static j2html.TagCreator.*;

import java.io.File;
import java.io.IOException;

public class EditScriptView {

    public static HtmlTag build(File srcFile, File dstFile, Diff diff,
                                String selectedMatcherId, String selectedGeneratorId, int id) throws IOException {
        String returnTo = "/edit-script/" + id;
        return html(
            Page.head(),
            body(
                div(
                    Page.toolbar(
                        Page.settings(selectedMatcherId, selectedGeneratorId, returnTo),
                        Page.theme(),
                        Page.help(Page.TOP, Page.BOTTOM, Page.LIST, Page.QUIT),
                        Page.navigation(true)
                    ),
                    h1(join("Edit script ", small(srcFile.getName() + " → " + dstFile.getName()))),
                    pre(ActionsIoUtils.toText(diff.src, diff.editScript, diff.mappings).toString())
                            .withClass("edit-script")
                ).withClass("page")
            )
        ).withLang("en");
    }
}
