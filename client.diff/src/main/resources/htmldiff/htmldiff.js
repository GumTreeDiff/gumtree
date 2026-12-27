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

// Behavior of the standalone page produced by the htmldiff client. There is a table for each file.
(() => {
    "use strict";

    const byId = id => document.getElementById(id);
    const tables = [...document.querySelectorAll("table")];

    // The part of the window hidden by the sticky headers above the rows of a table.
    const headerBottom = () => document.querySelector("header").getBoundingClientRect().bottom;
    const rowsTop = table => headerBottom() + table.tHead.getBoundingClientRect().height;

    // Runs an action that changes the height of the page, keeping an element where it is.
    const keepInPlace = (element, action) => {
        const before = element?.getBoundingClientRect().top;
        action();
        if (element) window.scrollBy({ top: element.getBoundingClientRect().top - before, behavior: "instant" });
    };

    // Folding of the unchanged lines.

    const folds = [...document.querySelectorAll(".unfold")];
    const isAllUnfolded = () => folds.every(fold => fold.classList.contains("opened"));
    const updateUnfoldButton = () => {
        byId("unfold").firstElementChild.textContent = isAllUnfolded() ? "Fold all " : "Unfold all ";
        // The lines may be left out of the page.
        byId("unfold").hidden = folds.length === 0;
    };
    const toggleFolds = () => {
        const opened = !isAllUnfolded();
        const firstRow = [...document.querySelectorAll("tbody:not(.unfold, .folded) > tr")]
            .find(row => row.offsetParent !== null
                && row.getBoundingClientRect().bottom > rowsTop(row.closest("table")));
        keepInPlace(firstRow, () => folds.forEach(fold => fold.classList.toggle("opened", opened)));
        updateUnfoldButton();
    };
    byId("unfold").addEventListener("click", toggleFolds);

    // Hiding of the files.

    const show = table => table.classList.remove("collapsed");
    const toggleFile = table => {
        table.classList.toggle("collapsed");
        // Its header was sticking to the top: go back to where it is now.
        if (table.getBoundingClientRect().top < headerBottom())
            table.scrollIntoView({ block: "start", behavior: "instant" });
    };

    // Navigation from change to change. The number of rows of a stop is in data-stop.

    const stops = [...document.querySelectorAll("tr[data-stop]")];
    let current = -1;
    // The file of the current change, or the one visited last when it has no change.
    let currentFile = null;
    const positionIn = (index, elements, name) => elements.length === 0 ? `no ${name}`
        : `${name} ${index < 0 ? "–" : index + 1} / ${elements.length}`;
    const updatePosition = () => {
        byId("position").textContent = positionIn(current, stops, "change");
        ["previous", "next", "other-side"].forEach(id => { byId(id).disabled = stops.length === 0; });
        // There is no list when two files are compared.
        if (byId("list") === null) return;
        byId("file-position").textContent = positionIn(tables.indexOf(currentFile), tables, "file");
        ["list", "previous-file", "next-file"].forEach(id => { byId(id).disabled = tables.length === 0; });
    };
    // Scrolls to show an element one third down, unless it is already in view.
    const reveal = element => {
        const { top, bottom } = element.getBoundingClientRect();
        // The positions are not whole pixels, hence the margin.
        if (top >= rowsTop(element.closest("table")) - 1 && bottom <= window.innerHeight + 1) return;
        const distance = top - window.innerHeight / 3;
        // Smooth scrolling is slow over a long distance.
        const behavior = Math.abs(distance) < 2 * window.innerHeight ? "smooth" : "instant";
        window.scrollBy({ top: distance, behavior });
    };
    const clearCurrent = () =>
        document.querySelectorAll("tr.current").forEach(row => row.classList.remove("current"));
    const setCurrent = index => {
        clearCurrent();
        current = index;
        currentFile = stops[index].closest("table");
        let row = stops[index];
        for (let i = 0; i < Number(stops[index].dataset.stop); i++) {
            row.classList.add("current");
            // The rows of a stop are never folded, so they are in the same body.
            row = row.nextElementSibling;
        }
        updatePosition();
    };
    // The changes and the files are visited in a cycle.
    const nextIndex = (index, length) => (index + 1) % length;
    const previousIndex = (index, length) => (index <= 0 ? length : index) - 1;
    const visit = index => {
        if (stops.length === 0) return;
        clearSelection();
        setCurrent(index);
        show(stops[index].closest("table"));
        reveal(stops[index]);
    };
    const visitPrevious = () => visit(previousIndex(current, stops.length));
    const visitNext = () => visit(nextIndex(current, stops.length));
    byId("previous").addEventListener("click", visitPrevious);
    byId("next").addEventListener("click", visitNext);

    // Goes to the beginning of a file, on its first change when it has one.
    const visitFile = table => {
        if (!table) return;
        currentFile = table;
        clearSelection();
        show(table);
        table.scrollIntoView({ block: "start", behavior: "instant" });
        const first = stops.findIndex(stop => table.contains(stop));
        if (first >= 0) {
            setCurrent(first);
            reveal(stops[first]);
            return;
        }
        // No change here: the next one is in the files below.
        const following = stops.findIndex(stop =>
            table.compareDocumentPosition(stop) & Node.DOCUMENT_POSITION_FOLLOWING);
        clearCurrent();
        current = (following < 0 ? stops.length : following) - 1;
        updatePosition();
    };
    // The current file while a part of it is in view, else the one at the top of the window, or -1
    // above the first one.
    const fileInView = () => {
        const { top, bottom } = currentFile?.getBoundingClientRect() ?? { top: 0, bottom: 0 };
        if (bottom > headerBottom() && top < window.innerHeight) return tables.indexOf(currentFile);
        return tables.findLastIndex(table => table.getBoundingClientRect().top <= headerBottom() + 1);
    };
    const visitPreviousFile = () => visitFile(tables[previousIndex(fileInView(), tables.length)]);
    const visitNextFile = () => visitFile(tables[nextIndex(fileInView(), tables.length)]);
    byId("previous-file")?.addEventListener("click", visitPreviousFile);
    byId("next-file")?.addEventListener("click", visitNextFile);
    document.querySelectorAll("nav a").forEach(link => link.addEventListener("click", event => {
        if (event.ctrlKey || event.metaKey || event.shiftKey) return;
        event.preventDefault();
        visitFile(byId(link.hash.slice(1)));
    }));

    // Goes back to the list, on the current file: Enter opens it again.
    const goToList = () => {
        if (document.querySelector("nav") === null || tables.length === 0) return;
        window.scrollTo({ top: 0, behavior: "instant" });
        const table = currentFile ?? tables[0];
        [...document.querySelectorAll("nav a")].find(link => link.hash === `#${table.id}`)?.focus();
    };
    byId("list")?.addEventListener("click", goToList);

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
    // The ids of the nodes are those of their table.
    const partsOf = (table, id, side) => [...table.querySelectorAll(`.${side} [data-c="${id}"]`)];
    // Selects a node and goes to one of its sides, which becomes the current change.
    const goTo = (table, id, side) => {
        clearSelection();
        [...partsOf(table, id, "src"), ...partsOf(table, id, "dst")].forEach(part => part.classList.add("selected"));
        selected = { table, id, side };
        const target = partsOf(table, id, side)[0];
        if (!target) return;
        const row = target.closest("tr").rowIndex;
        const stop = stops.findLastIndex(stop => stop.closest("table") === table && stop.rowIndex <= row);
        if (stop >= 0) setCurrent(stop);
        show(table);
        reveal(target);
    };
    // Goes to the other side of the selected node, or of the first node of the current change
    // that has its other side elsewhere.
    const goToOtherSide = () => {
        if (selected !== null) {
            goTo(selected.table, selected.id, otherSide(selected.side));
            return;
        }
        if (current < 0) return;
        const table = stops[current].closest("table");
        const nodes = [...table.querySelectorAll("tr.current [data-c]")]
            .filter(part => partsOf(table, part.dataset.c, sideOf(part))[0] === part);
        const isElsewhere = part => !partsOf(table, part.dataset.c, otherSide(sideOf(part)))[0]
            ?.closest("tr").classList.contains("current");
        const node = nodes.find(isElsewhere) ?? nodes[0];
        if (node) goTo(table, node.dataset.c, otherSide(sideOf(node)));
    };
    byId("other-side").addEventListener("click", goToOtherSide);
    tables.forEach(table => table.addEventListener("click", event => {
        if (event.target.closest(".collapse") !== null) {
            toggleFile(table);
            return;
        }
        const fold = event.target.closest(".unfold");
        if (fold !== null) {
            fold.classList.add("opened");
            updateUnfoldButton();
            return;
        }
        if (!window.getSelection().isCollapsed) return;
        const node = event.target.closest("[data-c]");
        if (node === null) clearSelection();
        else goTo(table, node.dataset.c, otherSide(sideOf(node)));
    }));

    // Selecting text only selects it on the side where it starts.
    document.addEventListener("mousedown", event => {
        const cell = event.target.closest(".src, .dst");
        if (cell !== null) document.body.dataset.selecting = cell.className;
    });

    document.addEventListener("keydown", event => {
        if (event.ctrlKey || event.metaKey || event.altKey) return;
        if (event.key === "Escape") clearSelection();
        else if (event.key === "n") visitNext();
        else if (event.key === "p") visitPrevious();
        else if (event.key === "N") visitNextFile();
        else if (event.key === "P") visitPreviousFile();
        else if (event.key === "l") goToList();
        else if (event.key === "m") goToOtherSide();
        else if (event.key === "u" && folds.length > 0) toggleFolds();
    });

    updateUnfoldButton();
    updatePosition();
})();
