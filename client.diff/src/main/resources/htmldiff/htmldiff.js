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

// Behavior of the standalone page produced by the htmldiff client.
(() => {
    "use strict";

    // Moved and updated nodes are spans with ids move-src-N and move-dst-N.
    const counterpart = element => document.getElementById(
        element.id.startsWith("move-src") ? element.id.replace("src", "dst") : element.id.replace("dst", "src"));

    // Scrolls the pane containing the element to show it one third down.
    const reveal = element => {
        const pane = element.closest("pre");
        const offset = element.getBoundingClientRect().top - pane.getBoundingClientRect().top;
        pane.scrollTo({ top: pane.scrollTop + offset - pane.clientHeight / 3, behavior: "smooth" });
    };

    const clearSelection = () =>
        document.querySelectorAll(".selected").forEach(element => element.classList.remove("selected"));

    // Clicking a moved or updated node selects it with its counterpart; clicking it again,
    // or anywhere else, clears the selection.
    document.addEventListener("click", event => {
        const node = event.target.closest(".mv, .upd");
        const wasSelected = node !== null && node.classList.contains("selected");
        clearSelection();
        if (node === null || wasSelected) return;
        node.classList.add("selected");
        const other = counterpart(node);
        if (other !== null) {
            other.classList.add("selected");
            reveal(other);
        }
    });

    // n: next change (markers mapping-1, mapping-2, ...), wrapping around. Esc: clear selection.
    let current = 0;
    document.addEventListener("keydown", event => {
        if (event.ctrlKey || event.metaKey || event.altKey) return;
        if (event.key === "Escape") {
            clearSelection();
        } else if (event.key === "n") {
            current = document.getElementById("mapping-" + (current + 1)) !== null ? current + 1 : 1;
            const marker = document.getElementById("mapping-" + current);
            if (marker !== null) reveal(marker);
        }
    });
})();
