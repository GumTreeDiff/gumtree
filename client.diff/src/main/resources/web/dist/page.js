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

// Behavior shared by all webdiff pages: dialogs and keyboard shortcuts.

// Buttons with data-dialog="id" open the dialog with that id. A click on the
// backdrop, outside the dialog box, closes it (Escape is handled by the browser).
document.addEventListener("click", event => {
    const opener = event.target.closest("[data-dialog]");
    if (opener !== null) {
        document.getElementById(opener.dataset.dialog).showModal();
        return;
    }
    if (event.target instanceof HTMLDialogElement) {
        const box = event.target.getBoundingClientRect();
        const inside = event.clientX >= box.left && event.clientX <= box.right
            && event.clientY >= box.top && event.clientY <= box.bottom;
        if (!inside) event.target.close();
    }
});

// q quits, l goes back to the file list, t / b scroll the page to its top / bottom
// (editor pages handle t / b themselves), ? shows the shortcuts.
document.addEventListener("keydown", event => {
    if (event.defaultPrevented || event.ctrlKey || event.metaKey || event.altKey) return;
    if (document.querySelector("dialog[open]") !== null) return;
    const target = event.target;
    // Leave form fields alone, except the hidden text area of the read-only Monaco editors.
    if (target.closest && target.closest("input, select, textarea") && !target.closest(".monaco-editor")) return;
    const actions = {
        q: () => window.location = "/quit",
        l: () => window.location = "/list",
        t: () => window.scrollTo({ top: 0, behavior: "smooth" }),
        b: () => window.scrollTo({ top: document.documentElement.scrollHeight, behavior: "smooth" }),
        "?": () => document.getElementById("help")?.showModal(),
    };
    const action = actions[event.key];
    if (action === undefined) return;
    // Also keeps the read-only Monaco editors from reacting to the typed character.
    event.preventDefault();
    action();
});
