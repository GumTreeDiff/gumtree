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

package com.github.gumtreediff.client.diff.webdiff;

import j2html.tags.DomContent;
import j2html.tags.specialized.HtmlTag;

import java.io.File;
import java.util.Locale;
import java.util.Set;

import static j2html.TagCreator.*;

/** Images shown as they are: a modified one before and after side by side, or a single one. */
public final class ImageView {

    /** Extensions of the binary images that browsers show (SVG images are text, shown as code). */
    private static final Set<String> EXTENSIONS = Set.of("png", "jpg", "jpeg", "gif", "webp", "bmp", "ico", "avif");

    private ImageView() {}

    /** Whether a file is an image that browsers show, from its extension. */
    public static boolean isImage(File file) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        return dot > 0 && EXTENSIONS.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    /** A modified image: before and after, read from srcUrl and dstUrl. */
    public static HtmlTag build(File srcFile, File dstFile, String srcPath, String dstPath,
                                String srcUrl, String dstUrl, DomContent fileNavigation) {
        return page(
            fileNavigation,
            pane(Page.paneHeader("Before", srcPath, srcFile), srcUrl, srcFile),
            pane(Page.paneHeader("After", dstPath, dstFile), dstUrl, dstFile)
        );
    }

    /** A single image, read from url, under the given header. */
    public static HtmlTag buildSingle(File file, DomContent header, String url, DomContent fileNavigation) {
        return page(fileNavigation, pane(header, url, file));
    }

    private static HtmlTag page(DomContent fileNavigation, DomContent... panes) {
        return html(
            Page.head(),
            body(
                div(
                    Page.toolbar(fileNavigation, Page.theme(), Page.help(Page.NEXT_FILE, Page.PREVIOUS_FILE, Page.LIST, Page.QUIT),
                            Page.navigation(true)),
                    div(panes).withClass("panes")
                ).withClasses("page", "fill")
            )
        ).withLang("en");
    }

    /**
     * A pane showing an image on a checkerboard, which reveals its transparent parts, with its
     * size: dimensions (filled in by page.js once the image is loaded) and file size.
     */
    private static DomContent pane(DomContent header, String url, File file) {
        return div(
            header,
            div(
                img().withSrc(url).withAlt(file.getName()).withClass("image"),
                p(span().withClass("dimensions"), text(fileSize(file.length()))).withClass("image-info")
            ).withClass("image-area")
        ).withClass("pane");
    }

    private static String fileSize(long bytes) {
        if (bytes < 1024)
            return bytes + " B";
        if (bytes < 1024 * 1024)
            return String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024));
    }
}
