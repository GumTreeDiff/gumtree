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
    static final Shortcut QUIT = new Shortcut("q", "Quit");
    static final Shortcut TOP = new Shortcut("t", "Top");
    static final Shortcut BOTTOM = new Shortcut("b", "Bottom");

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
            link().withRel("stylesheet").withHref("/dist/gumtree.css"),
            script().withSrc("/dist/page.js"),
            join((Object[]) extras)
        );
    }

    /** Bar of controls at the top of a page, right-aligned except for a leading .legend. */
    static DomContent toolbar(DomContent... items) {
        return nav(items).withClass("toolbar");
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
        return button("◐ Auto").withId("theme").withType("button").withClasses("btn", "secondary");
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
                form(button("Close").withClasses("btn", "secondary")).withMethod("dialog").withClass("actions")
            ).withId("help")
        );
    }

    /**
     * Settings button and dialog choosing the matcher and tree generator, posted to /settings,
     * which redirects to returnTo. The button shows the non-default choices, which the dialog
     * can reset at once.
     */
    static DomContent settings(String matcherId, String generatorId, String returnTo) {
        List<String> custom = new ArrayList<>();
        if (matcherId != null)
            custom.add(matcherId);
        if (generatorId != null)
            custom.add(generatorId);
        return join(
            button(
                text("⚙ Settings"),
                iff(!custom.isEmpty(), span(String.join(" · ", custom)).withClass("note"))
            ).withType("button").withClass("btn").attr("data-dialog", "settings")
                    .withTitle("Matcher and tree generator"),
            dialog(
                h2("Settings"),
                form(
                    input().withType("hidden").withName("returnTo").withValue(returnTo),
                    label(text("Matcher"), select(Matchers.getInstance().getEntries(), matcherId, "matcher")),
                    label(text("Tree generator"),
                            select(TreeGenerators.getInstance().getEntries(), generatorId, "generator")),
                    div(
                        button("Reset to defaults").withType("submit").withName("reset").withValue("true")
                                .withClasses("btn", "secondary", "start").withCondDisabled(custom.isEmpty()),
                        button("Cancel").withType("submit").withClasses("btn", "secondary").attr("formmethod", "dialog")
                                .attr("formnovalidate"),
                        button("Apply").withType("submit").withClass("btn")
                    ).withClass("actions")
                ).withAction("/settings").withMethod("post")
            ).withId("settings")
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
