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

import com.github.gumtreediff.gen.TreeGenerators;
import com.github.gumtreediff.matchers.Matchers;
import com.github.gumtreediff.utils.Registry;
import j2html.TagCreator;
import j2html.tags.DomContent;
import j2html.tags.specialized.HeadTag;
import j2html.tags.specialized.HtmlTag;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static j2html.TagCreator.*;

/**
 * Building blocks shared by the webdiff pages, styled by /dist/gumtree.css. Their
 * dialogs and keyboard shortcuts are handled by /dist/page.js.
 */
final class Page {

    private Page() {}

    /** Keyboard shortcut listed in the help dialog. */
    record Shortcut(String key, String description) {}

    static final Shortcut LIST = new Shortcut("l", "Back to the file list");
    static final Shortcut NEXT_FILE = new Shortcut("N (⇧n)", "Next file");
    static final Shortcut PREVIOUS_FILE = new Shortcut("P (⇧p)", "Previous file");
    static final Shortcut QUIT = new Shortcut("q", "Quit");
    static final Shortcut TOP = new Shortcut("t", "Top");
    static final Shortcut BOTTOM = new Shortcut("b", "Bottom");
    /** Search in Monaco editors, opened from anywhere in the page by page.js. */
    static final Shortcut SEARCH = new Shortcut("⌘F / Ctrl+F", "Search in the last clicked side");
    static final Shortcut SEARCH_NEXT = new Shortcut("Enter / ⇧Enter", "Next / previous match, Esc to close");

    /** Renders a page as an HTML5 document, so that browsers use standards mode. */
    static String render(HtmlTag page) {
        return document(page);
    }

    /** Page head with the shared stylesheet and script, followed by the given extras. */
    static HeadTag head(DomContent... extras) {
        // TagCreator is named explicitly: an unqualified head(...) would call this method.
        return TagCreator.head(
            meta().withCharset("utf-8"),
            meta().withName("viewport").withContent("width=device-width, initial-scale=1.0"),
            title("GumTree"),
            link().withRel("icon").withType("image/svg+xml").withHref("/dist/logo.svg"),
            link().withRel("stylesheet").withHref("/fonts/fonts.css"),
            link().withRel("stylesheet").withHref("/dist/gumtree.css"),
            script().withSrc("/dist/page.js"),
            join((Object[]) extras)
        );
    }

    /** Header bar of a code pane: the side ("Before" / "After") and the file path, the full path as tooltip. */
    static DomContent paneHeader(String side, String path, File file) {
        return div(span(side).withClass("side"), span(path).withClass("path"))
                .withClass("pane-header").withTitle(file.getAbsolutePath());
    }

    /** Header bar of a pane showing both files: their path once if it is the same, both otherwise. */
    static DomContent paneHeader(String srcPath, String dstPath, File srcFile, File dstFile) {
        return paneHeader(null, srcPath, dstPath, srcFile, dstFile);
    }

    /** Same as {@link #paneHeader(String, String, File, File)}, led by the given label when not null. */
    static DomContent paneHeader(String label, String srcPath, String dstPath, File srcFile, File dstFile) {
        String title = srcFile.getAbsolutePath() + " → " + dstFile.getAbsolutePath();
        DomContent paths = span(srcPath).withClass("path");
        if (!srcPath.equals(dstPath))
            paths = join(
                span("Before").withClass("side"), paths,
                span("→"),
                span("After").withClass("side"), span(dstPath).withClass("path"));
        return div(iff(label != null, span(label).withClass("side")), paths)
                .withClass("pane-header").withTitle(title);
    }

    /**
     * The GumTree logo and name, leading a toolbar: two trees whose roots and inner nodes are
     * matched, the outer subtree of the left one deleted and that of the right one inserted, and
     * a leaf moved from one to the other. Inlined, unlike the favicon, so that its colors follow
     * the page theme (.logo in gumtree.css).
     */
    static DomContent brand() {
        return div(
            rawHtml("<svg class=\"logo\" viewBox=\"0 0 128 128\" aria-hidden=\"true\" fill=\"none\" "
                + "stroke-linecap=\"round\" stroke-linejoin=\"round\">"
                + "<path class=\"tree\" stroke-width=\"8\" d=\"M34 30L18 66M34 30L50 66M18 66L14 98M18 66L32 98"
                + "M94 30L78 66M94 30L110 66M110 66L96 98M110 66L114 98\"/>"
                + "<path class=\"map\" stroke-width=\"5\" stroke-dasharray=\"4 7\" d=\"M42 30Q64 16 86 30"
                + "M58 66Q64 72 70 66M40 100Q64 116 88 100\"/>"
                + "<g class=\"node\"><circle cx=\"34\" cy=\"30\" r=\"10\"/><circle cx=\"50\" cy=\"66\" r=\"10\"/>"
                + "<circle cx=\"94\" cy=\"30\" r=\"10\"/><circle cx=\"78\" cy=\"66\" r=\"10\"/></g>"
                + "<g class=\"del\"><circle cx=\"18\" cy=\"66\" r=\"10\"/><circle cx=\"14\" cy=\"100\" r=\"9\"/></g>"
                + "<g class=\"ins\"><circle cx=\"110\" cy=\"66\" r=\"10\"/><circle cx=\"114\" cy=\"100\" r=\"9\"/></g>"
                + "<g class=\"mv\"><circle cx=\"32\" cy=\"100\" r=\"9\"/><circle cx=\"96\" cy=\"100\" r=\"9\"/></g>"
                + "</svg>"),
            h1("gumtree")
        ).withClass("brand");
    }

    /** Legend of the change colors, leading a toolbar. */
    static DomContent changeLegend() {
        return div(
            legendEntry("deleted", "deleted"),
            legendEntry("inserted", "added"),
            legendEntry("moved", "moved"),
            legendEntry("updated", "updated")
        ).withClass("legend");
    }

    private static DomContent legendEntry(String kind, String label) {
        return span(span().withClasses("swatch", kind), text(label));
    }

    /** Bar of controls at the top of a page, right-aligned except for a leading .legend or .brand. */
    static DomContent toolbar(DomContent... items) {
        return nav(items).withClass("toolbar");
    }

    /** Links between the views of a modified file, given the current one (code-diff, tree-diff or text-diff). */
    static DomContent views(int id, String current) {
        return div(
            view("Code", "code-diff", id, current),
            view("Tree", "tree-diff", id, current),
            view("Text", "text-diff", id, current)
        ).withClasses("btn-group", "views");
    }

    private static DomContent view(String label, String view, int id, String current) {
        return a(label).withHref("/" + view + "/" + id).withClass("btn").withTitle(label + " diff")
                .condAttr(view.equals(current), "aria-current", "page");
    }

    /** Back to the file list (when back is true) and Quit buttons. */
    static DomContent navigation(boolean back) {
        return div(
            iff(back, a("Back").withHref("/list").withClass("btn").withTitle("Back to the file list (l)")),
            a("Quit").withHref("/quit").withClasses("btn", "danger").withTitle("Quit (q)")
        ).withClass("btn-group");
    }

    /** Button cycling between the automatic, light and dark themes, labeled by page.js. */
    static DomContent theme() {
        return button("◐ Auto").withId("theme").withType("button").withClass("btn");
    }

    /** Help button and dialog listing the given shortcuts, followed by the shared ones (also opened by ?). */
    static DomContent help(Shortcut... shortcuts) {
        List<Shortcut> all = new ArrayList<>(List.of(shortcuts));
        all.add(new Shortcut("?", "This help"));
        return join(
            button("?").withType("button").withClass("btn").withTitle("Keyboard shortcuts (?)")
                    .attr("data-dialog", "help").attr("aria-label", "Keyboard shortcuts"),
            dialog(
                h2("Keyboard shortcuts"),
                dl(each(all, shortcut -> join(dt(kbd(shortcut.key())), dd(shortcut.description())))),
                form(button("Close").withClass("btn")).withMethod("dialog").withClass("actions")
            ).withId("help")
        );
    }

    /** Code fonts offered in the settings, as page.js keys and labels (bundled in /fonts/fonts.css). */
    private static final List<String[]> CODE_FONTS = List.of(
        new String[] {"jetbrains-mono", "JetBrains Mono"},
        new String[] {"fira-code", "Fira Code"},
        new String[] {"roboto-mono", "Roboto Mono"},
        new String[] {"inconsolata", "Inconsolata"},
        new String[] {"system", "System monospace font"}
    );

    /** Palettes of the change colors offered in the settings, as page.js keys and labels (in gumtree.css). */
    private static final List<String[]> DIFF_COLORS = List.of(
        new String[] {"classic", "Classic"},
        new String[] {"soft", "Soft"},
        new String[] {"ocean", "Ocean"},
        new String[] {"colorblind", "Colorblind-friendly"}
    );

    /** Code font sizes offered in the settings, in pixels (as in page.js). */
    private static final List<Integer> CODE_FONT_SIZES = List.of(10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 22, 24);

    /**
     * Settings button and dialog with only the display settings, for pages without a diff to configure,
     * also choosing the change colors when diffColors is true.
     */
    static DomContent settings(boolean diffColors) {
        return join(
            settingsButton(List.of(), "Display settings"),
            dialog(
                h2("Settings"),
                displaySettings(diffColors),
                form(div(button("Close").withClass("btn")).withClass("actions")).withMethod("dialog")
            ).withId("settings")
        );
    }

    /**
     * Settings button and dialog with the display settings, applied at once by page.js, and the
     * diff settings, the matcher and tree generator, posted to /settings, which redirects to
     * returnTo. The button shows the non-default diff settings, which the dialog can reset at once.
     */
    static DomContent settings(String matcherId, String generatorId, String returnTo) {
        List<String> custom = new ArrayList<>();
        if (matcherId != null)
            custom.add(matcherId);
        if (generatorId != null)
            custom.add(generatorId);
        return join(
            settingsButton(custom, "Display and diff settings"),
            dialog(
                h2("Settings"),
                displaySettings(true),
                section(
                    h3("Diff"),
                    form(
                        input().withType("hidden").withName("returnTo").withValue(returnTo),
                        label(text("Matcher"), select(Matchers.getInstance().getEntries(), matcherId, "matcher")),
                        label(text("Tree generator"),
                                select(TreeGenerators.getInstance().getEntries(), generatorId, "generator")),
                        div(
                            button("Reset to defaults").withType("submit").withName("reset").withValue("true")
                                    .withClasses("btn", "start").withCondDisabled(custom.isEmpty()),
                            button("Cancel").withType("submit").withClass("btn").attr("formmethod", "dialog")
                                    .attr("formnovalidate"),
                            button("Apply").withType("submit").withClasses("btn", "primary")
                        ).withClass("actions")
                    ).withAction("/settings").withMethod("post")
                )
            ).withId("settings")
        );
    }

    private static DomContent settingsButton(List<String> notes, String title) {
        return button(
            text("⚙ Settings"),
            iff(!notes.isEmpty(), span(String.join(" · ", notes)).withClass("note"))
        ).withType("button").withClass("btn").attr("data-dialog", "settings").withTitle(title);
    }

    /**
     * Display settings, outside any form: page.js applies and remembers them as soon as they change.
     * The change colors are offered when diffColors is true, on pages showing them.
     */
    private static DomContent displaySettings(boolean diffColors) {
        return section(
            h3("Display"),
            div(
                label(
                    text("Code font"),
                    TagCreator.select(each(CODE_FONTS, font -> option(font[1]).withValue(font[0]))).withId("code-font")
                ),
                label(
                    text("Size"),
                    TagCreator.select(each(CODE_FONT_SIZES, size ->
                            option(size + " px").withValue(String.valueOf(size)))).withId("code-font-size")
                )
            ).withClass("row"),
            iff(diffColors, label(
                text("Change colors"),
                TagCreator.select(each(DIFF_COLORS, colors ->
                        option(colors[1]).withValue(colors[0]))).withId("diff-colors")
            )),
            p("Applied immediately.").withClass("hint")
        );
    }

    private static DomContent select(Collection<? extends Registry<?, ?, ?>.Entry> entries,
                                     String selectedId, String name) {
        return TagCreator.select(
            option("Default").withValue("").withCondSelected(selectedId == null),
            each(entries, entry ->
                    option(entry.id).withValue(entry.id).withCondSelected(entry.id.equals(selectedId)))
        ).withName(name);
    }
}
