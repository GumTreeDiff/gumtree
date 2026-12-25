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

// The merged trees, computed by AlignedTrees.java. The rows are in preorder, and only the
// visible ones have elements, since a file can have tens of thousands of nodes.
const data = JSON.parse(document.getElementById("tree-data").textContent);
const SIDES = ["left", "right"];

const rows = data.rows.map(([depth, change, updated, src, dst, other], index) => {
    const node = array => array && { type: array[0], label: array[1], from: array[2], to: array[3] };
    let kind = null;
    if (src === null || dst === null)
        kind = other >= 0 ? "moved" : src === null ? "inserted" : "deleted";
    else if (updated)
        kind = "updated";
    return { index, depth, change, updated, kind, nodes: [node(src), node(dst)], other, parent: -1,
        end: 0, changes: 0, expanded: false };
});

// Links the rows: parent, end of the subtree (exclusive) and number of changes below.
function linkRows() {
    const ancestors = [];
    for (const row of rows) {
        while (ancestors.length > row.depth) ancestors.pop().end = row.index;
        row.parent = row.depth > 0 ? ancestors[row.depth - 1].index : -1;
        ancestors.push(row);
    }
    for (const row of ancestors) row.end = rows.length;
    for (let i = rows.length - 1; i >= 0; i--) {
        const row = rows[i];
        if (row.parent >= 0) rows[row.parent].changes += row.changes + (row.change ? 1 : 0);
    }
}

linkRows();
const changes = rows.filter(row => row.change);
// Opened on the path to each change, or on the first levels when there is none.
for (const row of rows) row.expanded = changes.length > 0 ? row.changes > 0 : row.depth < 2;

const tree = document.getElementById("tree");
const container = document.getElementById("tree-rows");
const details = document.getElementById("node-details");
const changesOnly = document.getElementById("changes-only");
let visible = [];
let selected = null;
// Set once the editors are created.
let showInCode = () => {};
// Contents of both files, once loaded.
let texts = null;

const isExpandable = row => row.end > row.index + 1;
const onlyChanges = () => changesOnly.getAttribute("aria-checked") === "true";
const rowHeight = () => Math.round(codeFontSize() * 1.6);

function hasVisibleChildren(row) {
    return isExpandable(row) && (!onlyChanges() || row.changes > 0);
}

function computeVisible() {
    visible = [];
    for (let i = 0; i < rows.length;) {
        const row = rows[i];
        if (onlyChanges() && !row.change && row.changes === 0) {
            i = row.end;
            continue;
        }
        row.position = visible.length;
        visible.push(row);
        i = row.expanded ? i + 1 : row.end;
    }
}

function element(tag, className, text) {
    const result = document.createElement(tag);
    result.className = className;
    if (text !== undefined) result.textContent = text;
    return result;
}

function renderCell(row, side) {
    const node = row.nodes[side];
    if (node === null) return element("div", "tree-cell absent");
    const cell = element("div", "tree-cell");
    cell.dataset.side = side;
    cell.style.paddingLeft = row.depth * 1.1 + 0.2 + "em";
    const symbol = !hasVisibleChildren(row) ? "" : row.expanded ? "▾" : "▸";
    cell.append(element("span", "tree-toggle", symbol));
    const name = element("span", "tree-node", node.type);
    if (row.kind !== null) name.classList.add(row.kind);
    if (row.kind !== null && !row.change) name.classList.add("follows");
    if (node.label !== "") {
        // One line, and a bounded one: a label can be a whole comment.
        const label = node.label.slice(0, 200).replace(/\s+/g, " ");
        name.append(" ", element("span", row.updated ? "label updated" : "label", label));
    }
    name.title = describeNode(node);
    cell.append(name);
    // The code of a collapsed node, which its type alone does not identify.
    if (texts !== null && node.label === "" && isExpandable(row) && !row.expanded)
        cell.append(element("span", "tree-excerpt",
            texts[side].slice(node.from, Math.min(node.to, node.from + 200)).replace(/\s+/g, " ")));
    if (hasVisibleChildren(row) && !row.expanded) {
        const hidden = row.end - row.index - 1;
        cell.append(element("span", "tree-hidden", hidden + (hidden === 1 ? " node" : " nodes")
            + (row.changes > 0 ? ", " + row.changes + (row.changes === 1 ? " change" : " changes") : "")));
    }
    return cell;
}

function renderRow(row, height) {
    const result = element("div", "tree-row");
    result.dataset.index = row.index;
    result.id = "tree-row-" + row.index;
    result.style.top = row.position * height + "px";
    result.style.height = height + "px";
    result.setAttribute("role", "treeitem");
    result.setAttribute("aria-level", row.depth + 1);
    result.setAttribute("aria-selected", String(row === selected));
    if (hasVisibleChildren(row)) result.setAttribute("aria-expanded", String(row.expanded));
    if (row === selected) result.classList.add("selected");
    if (selected !== null && selected.other === row.index) result.classList.add("other");
    result.append(renderCell(row, 0), renderCell(row, 1));
    return result;
}

function renderRows() {
    const height = rowHeight();
    const first = Math.max(0, Math.floor(tree.scrollTop / height) - 10);
    const last = Math.min(visible.length, Math.ceil((tree.scrollTop + tree.clientHeight) / height) + 10);
    container.replaceChildren(...visible.slice(first, last).map(row => renderRow(row, height)));
    if (selected !== null) tree.setAttribute("aria-activedescendant", "tree-row-" + selected.index);
    else tree.removeAttribute("aria-activedescendant");
}

// Redraws after a change of the visible rows, or of their height.
function refresh() {
    computeVisible();
    container.style.height = visible.length * rowHeight() + "px";
    renderRows();
}

const quoted = label => label === "" ? "" : ' "' + label + '"';
const describeNode = node => node.type + quoted(node.label) + " [" + node.from + ", " + node.to + "]";

function describe(row) {
    if (row.kind === "deleted") return "Deleted, no mapping: " + describeNode(row.nodes[0]);
    if (row.kind === "inserted") return "Added, no mapping: " + describeNode(row.nodes[1]);
    const [src, dst] = nodesOf(row);
    const status = row.kind !== "moved" ? (row.updated ? "Updated" : "Unchanged")
        : (row.change ? "Moved" : "Moved with its parent") + (row.updated ? " and updated" : "");
    return status + ": " + describeNode(src) + " → " + describeNode(dst)
        + (row.kind === "moved" ? " (m: other position)" : "");
}

// Both nodes of a mapping, also from one position of a moved node.
function nodesOf(row) {
    return row.other < 0 ? row.nodes : row.nodes.map((node, side) => node ?? rows[row.other].nodes[side]);
}

function reveal(row) {
    // With only the changes shown, a node without any may be hidden: all the nodes are needed.
    if (onlyChanges() && !row.change && row.changes === 0) changesOnly.setAttribute("aria-checked", "false");
    for (let parent = row.parent; parent >= 0; parent = rows[parent].parent) rows[parent].expanded = true;
    refresh();
    const height = rowHeight(), top = row.position * height;
    if (top < tree.scrollTop || top + height > tree.scrollTop + tree.clientHeight)
        tree.scrollTop = top - tree.clientHeight / 3;
    renderRows();
}

function select(row, inCode = true) {
    selected = row;
    if (row === null) {
        details.textContent = "Select a node to see its mapping.";
        renderRows();
    } else {
        details.textContent = describe(row);
        reveal(row);
    }
    details.title = details.textContent;
    showInCode(row, inCode);
}

function toggle(row, expanded) {
    if (!hasVisibleChildren(row) || row.expanded === expanded) return;
    row.expanded = expanded;
    // The selection does not stay on a hidden node.
    if (!expanded && selected !== null && selected.index > row.index && selected.index < row.end) select(row);
    refresh();
}

// Next or previous change after the selected node, wrapping around.
function jump(direction) {
    if (changes.length === 0) return;
    const current = selected === null ? (direction > 0 ? -1 : rows.length) : selected.index;
    const next = direction > 0 ? changes.find(row => row.index > current) ?? changes[0]
        : changes.findLast(row => row.index < current) ?? changes[changes.length - 1];
    select(next);
}

function step(direction) {
    const position = selected === null ? (direction > 0 ? 0 : visible.length - 1) : selected.position + direction;
    if (position >= 0 && position < visible.length) select(visible[position]);
}

function collapseOrGoToParent() {
    if (selected === null) return;
    if (selected.expanded && hasVisibleChildren(selected)) toggle(selected, false);
    else if (selected.parent >= 0) select(rows[selected.parent]);
}

function expandOrGoToChild() {
    if (selected === null || !hasVisibleChildren(selected)) return;
    if (!selected.expanded) toggle(selected, true);
    else step(1);
}

function setupTree() {
    let pending = false;
    tree.addEventListener("scroll", () => {
        if (pending) return;
        pending = true;
        requestAnimationFrame(() => { pending = false; renderRows(); });
    });
    new ResizeObserver(renderRows).observe(tree);
    onCodeFontChange(refresh);
    container.addEventListener("click", event => {
        const target = event.target.closest(".tree-row");
        if (target === null) return;
        const row = rows[target.dataset.index];
        if (event.target.closest(".tree-toggle") !== null && hasVisibleChildren(row)) toggle(row, !row.expanded);
        else select(row);
    });
    container.addEventListener("dblclick", event => {
        const target = event.target.closest(".tree-row");
        if (target === null || event.target.closest(".tree-toggle") !== null) return;
        const row = rows[target.dataset.index];
        toggle(row, !row.expanded);
    });
    changesOnly.addEventListener("click", () => {
        changesOnly.setAttribute("aria-checked", String(!onlyChanges()));
        if (selected !== null && onlyChanges() && !selected.change && selected.changes === 0) select(null);
        refresh();
        if (selected !== null) reveal(selected);
    });
    document.getElementById("next-change").addEventListener("click", () => jump(1));
    document.getElementById("previous-change").addEventListener("click", () => jump(-1));

    const anywhere = {
        n: () => jump(1),
        p: () => jump(-1),
        m: () => { if (selected !== null && selected.other >= 0) select(rows[selected.other]); },
        Escape: () => select(null),
    };
    const inTree = {
        ArrowDown: () => step(1),
        ArrowUp: () => step(-1),
        ArrowLeft: collapseOrGoToParent,
        ArrowRight: expandOrGoToChild,
    };
    document.addEventListener("keydown", event => {
        if (event.defaultPrevented || event.ctrlKey || event.metaKey || event.altKey) return;
        if (document.querySelector("dialog[open]") !== null) return;
        const inEditor = event.target.closest(".monaco-editor") !== null;
        // The search field of the editors is a text field like any other.
        if (event.target.closest("input, select, .find-widget")) return;
        if (event.target.closest("textarea") && !inEditor) return;
        const action = anywhere[event.key] ?? (inEditor ? undefined : inTree[event.key]);
        if (action === undefined) return;
        event.preventDefault();
        action();
    });
}

// The code: changes colored as in the code diff, and the selected node. Clicking in it selects
// the innermost node there.
function setupCode(editors) {
    const models = editors.map(editor => editor.getModel());
    const range = (side, node) =>
        monaco.Range.fromPositions(models[side].getPositionAt(node.from), models[side].getPositionAt(node.to));

    const decorations = editors.map(editor => editor.createDecorationsCollection());
    const decorate = () => decorations.forEach((collection, side) => collection.set(
        changes.filter(row => row.nodes[side] !== null).map(row => ({
            range: range(side, row.nodes[side]),
            options: {
                className: row.kind,
                zIndex: row.depth,
                overviewRuler: { color: cssColor(row.kind) },
            },
        }))));
    decorate();
    onThemeChange(decorate);

    // Fits the frame of a change to its text.
    const fitFrame = (side, { startLineNumber, startColumn, endLineNumber, endColumn }) => {
        const editor = editors[side], model = models[side];
        const visibleColumn = (lineNumber, column) => editor.getVisibleColumnFromPosition({ lineNumber, column }) - 1;
        let left = visibleColumn(startLineNumber, startColumn), right = 0;
        for (let line = startLineNumber; line <= endLineNumber; line++) {
            const first = model.getLineFirstNonWhitespaceColumn(line);
            if (first === 0) continue; // blank line
            if (line > startLineNumber) left = Math.min(left, visibleColumn(line, first));
            right = Math.max(right, visibleColumn(line, line === endLineNumber ? endColumn : model.getLineMaxColumn(line)));
        }
        const width = editor.getOption(monaco.editor.EditorOption.fontInfo).typicalHalfwidthCharacterWidth;
        const style = editor.getContainerDomNode().style;
        style.setProperty("--frame-left", left * width + "px");
        style.setProperty("--frame-width", (right - left) * width + "px");
    };

    // Where a node missing on a side would be: after the closest previous node that is on both
    // sides, or at the start of its parent.
    const missingPosition = (side, row) => {
        for (let i = row.index - 1; i >= 0; i--) {
            const previous = rows[i];
            if (previous.nodes[0] === null || previous.nodes[1] === null) continue;
            const node = previous.nodes[side];
            return models[side].getPositionAt(previous.end > row.index ? node.from : node.to);
        }
        return models[side].getPositionAt(0);
    };

    const selections = editors.map(editor => editor.createDecorationsCollection());
    showInCode = (row, scroll) => selections.forEach((selection, side) => {
        const node = row === null ? null : nodesOf(row)[side];
        if (node === null) {
            selection.clear();
            if (row !== null && (scroll === true || scroll === side))
                editors[side].revealLineInCenterIfOutsideViewport(missingPosition(side, row).lineNumber);
            return;
        }
        let nodeRange = range(side, node);
        // A node ending with a newline does not reach the next line.
        if (nodeRange.endColumn === 1 && nodeRange.endLineNumber > nodeRange.startLineNumber) {
            const last = nodeRange.endLineNumber - 1;
            nodeRange = nodeRange.setEndPosition(last, models[side].getLineMaxColumn(last));
        }
        // A change keeps its color. The other nodes are filled, below the changes they contain.
        if (row.change) fitFrame(side, nodeRange);
        selection.set([{
            range: nodeRange,
            options: {
                className: row.change ? undefined : "gumtree-selected",
                blockClassName: row.change ? "selected-frame" : undefined,
                linesDecorationsClassName: "selected-lines",
                zIndex: row.depth,
                overviewRuler: { color: cssColor("selected-mark"), position: monaco.editor.OverviewRulerLane.Full },
            },
        }]);
        // The side that was clicked does not move.
        if (scroll === true || scroll === side) {
            const start = monaco.Range.fromPositions(nodeRange.getStartPosition());
            editors[side].revealRangeInCenterIfOutsideViewport(start);
        }
    });

    // The frame follows the text sideways.
    editors.forEach(editor => {
        const place = () => {
            const style = editor.getContainerDomNode().style;
            style.setProperty("--code-left", editor.getLayoutInfo().contentLeft + "px");
            style.setProperty("--code-scroll", editor.getScrollLeft() + "px");
        };
        place();
        editor.onDidLayoutChange(place);
        editor.onDidScrollChange(place);
    });
    // The frame depends on the size of the characters, measured again by Monaco at this point.
    editors.forEach(editor => editor.onDidChangeConfiguration(event => {
        if (event.hasChanged(monaco.editor.EditorOption.fontInfo)) showInCode(selected, false);
    }));

    editors.forEach((editor, side) => editor.onMouseDown(event => {
        if (event.target.type !== monaco.editor.MouseTargetType.CONTENT_TEXT) return;
        const row = innermostRow(side, models[side].getOffsetAt(event.target.position));
        if (row !== null) select(row, 1 - side);
    }));
}

// The smallest node containing the character at an offset, the deepest one if several do.
function innermostRow(side, offset) {
    let best = null;
    for (const row of rows) {
        const node = row.nodes[side];
        if (node === null || offset < node.from || offset >= node.to) continue;
        if (best === null || node.to - node.from <= best.nodes[side].to - best.nodes[side].from) best = row;
    }
    return best;
}

setupTree();
refresh();
jump(1);
tree.focus();

require.config({ paths: { vs: "/monaco/min/vs" } });
require(["vs/editor/editor.main"], () => {
    followColorSchemeInMonaco();
    Promise.all(SIDES.map(side => fetch(data[side]).then(result => result.text()).then(text =>
        codeFontReady().then(() => monaco.editor.create(document.getElementById(side + "-container"), {
            ...readOnlyCodeOptions(),
            // Named after the file, so that Monaco picks the highlighting from its extension.
            model: monaco.editor.createModel(text, undefined, monaco.Uri.file("/" + side + "/" + data.file)),
            ariaLabel: (side === "left" ? "Before: " : "After: ") + data.file,
            scrollBeyondLastLine: false,
            minimap: { enabled: false },
        }))))
    ).then(editors => {
        followCodeFontInMonaco(editors);
        searchInMonacoFromAnywhere(editors);
        texts = editors.map(editor => editor.getModel().getValue());
        setupCode(editors);
        renderRows();
        showInCode(selected, true);
    });
});
