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

    const table = document.querySelector("table");
    const byId = id => document.getElementById(id);

    // Folding of the unchanged lines.

    const folds = [...document.querySelectorAll(".unfold")];
    const isAllUnfolded = () => folds.every(fold => fold.classList.contains("opened"));
    const updateUnfoldButton = () => {
        byId("unfold").textContent = isAllUnfolded() && folds.length > 0 ? "Fold all" : "Unfold all";
        byId("unfold").disabled = folds.length === 0;
    };
    const toggleFolds = () => {
        const opened = !isAllUnfolded();
        // Keeps the first visible row where it is.
        const top = table.tHead.getBoundingClientRect().bottom;
        const row = [...table.querySelectorAll("tbody:not(.unfold, .folded) > tr")]
            .find(row => row.getBoundingClientRect().bottom > top);
        const before = row?.getBoundingClientRect().top;
        folds.forEach(fold => fold.classList.toggle("opened", opened));
        if (row) window.scrollBy(0, row.getBoundingClientRect().top - before);
        updateUnfoldButton();
    };
    byId("unfold").addEventListener("click", toggleFolds);

    // Navigation from change to change. The number of rows of a stop is in data-stop.

    const stops = [...table.querySelectorAll("tr[data-stop]")];
    let current = -1;
    const updatePosition = () => {
        byId("position").textContent = stops.length === 0 ? "no change"
            : (current < 0 ? "–" : current + 1) + " / " + stops.length;
        byId("previous").disabled = current <= 0;
        byId("next").disabled = current >= stops.length - 1;
    };
    // Scrolls to show an element one third down, unless it is already in view.
    const reveal = element => {
        const { top, bottom } = element.getBoundingClientRect();
        if (top >= table.tHead.getBoundingClientRect().bottom && bottom <= window.innerHeight) return;
        const distance = top - window.innerHeight / 3;
        // Smooth scrolling is slow over a long distance.
        const behavior = Math.abs(distance) < 2 * window.innerHeight ? "smooth" : "instant";
        window.scrollBy({ top: distance, behavior });
    };
    const setCurrent = index => {
        document.querySelectorAll("tr.current").forEach(row => row.classList.remove("current"));
        current = index;
        let row = stops[index];
        for (let i = 0; i < Number(stops[index].dataset.stop); i++) {
            row.classList.add("current");
            // The rows of a stop are never folded, so they are in the same body.
            row = row.nextElementSibling;
        }
        updatePosition();
    };
    const visit = index => {
        if (index < 0 || index >= stops.length) return;
        clearSelection();
        setCurrent(index);
        reveal(stops[index]);
    };
    byId("previous").addEventListener("click", () => visit(current - 1));
    byId("next").addEventListener("click", () => visit(current + 1));

    // A moved or updated node is selected on both sides, by a click or from the current change.
    // The side reached last is kept, to go back to the other one.

    let selected = null;
    const clearSelection = () => {
        document.querySelectorAll(".selected").forEach(element => element.classList.remove("selected"));
        selected = null;
    };
    const sideOf = part => part.closest("td").className;
    const otherSide = side => side === "src" ? "dst" : "src";
    // The elements showing a node on a side: there are several when it is on several lines.
    const partsOf = (id, side) => [...table.querySelectorAll(`.${side} [data-c="${id}"]`)];
    // Selects a node and goes to one of its sides, which becomes the current change.
    const goTo = (id, side) => {
        clearSelection();
        [...partsOf(id, "src"), ...partsOf(id, "dst")].forEach(part => part.classList.add("selected"));
        selected = { id, side };
        const target = partsOf(id, side)[0];
        if (!target) return;
        const row = target.closest("tr").rowIndex;
        setCurrent(Math.max(0, stops.findLastIndex(stop => stop.rowIndex <= row)));
        reveal(target);
    };
    // Goes to the other side of the selected node, or of the first node of the current change
    // that has its other side elsewhere.
    const goToOtherSide = () => {
        if (selected !== null) {
            goTo(selected.id, otherSide(selected.side));
            return;
        }
        const nodes = [...table.querySelectorAll("tr.current [data-c]")]
            .filter(part => partsOf(part.dataset.c, sideOf(part))[0] === part);
        const isElsewhere = part =>
            !partsOf(part.dataset.c, otherSide(sideOf(part)))[0]?.closest("tr").classList.contains("current");
        const node = nodes.find(isElsewhere) ?? nodes[0];
        if (node) goTo(node.dataset.c, otherSide(sideOf(node)));
    };
    table.addEventListener("click", event => {
        const fold = event.target.closest(".unfold");
        if (fold !== null) {
            fold.classList.add("opened");
            updateUnfoldButton();
            return;
        }
        if (!window.getSelection().isCollapsed) return;
        const node = event.target.closest("[data-c]");
        if (node === null) clearSelection();
        else goTo(node.dataset.c, otherSide(sideOf(node)));
    });

    // Selecting text only selects it on the side where it starts.
    table.addEventListener("mousedown", event => {
        const cell = event.target.closest(".src, .dst");
        if (cell !== null) table.dataset.selecting = cell.className;
    });

    document.addEventListener("keydown", event => {
        if (event.ctrlKey || event.metaKey || event.altKey) return;
        if (event.key === "Escape") clearSelection();
        else if (event.key === "n") visit(current + 1);
        else if (event.key === "p") visit(current - 1);
        else if (event.key === "m") goToOtherSide();
        else if (event.key === "u" && folds.length > 0) toggleFolds();
    });

    updateUnfoldButton();
    updatePosition();
})();
