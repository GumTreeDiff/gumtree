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

function getEditorOptions(text) {
    return {
        value: text,
        readOnly: true,
        language: getLanguage(),
        automaticLayout: true,
        fontFamily: codeFontFamily(),
        fontSize: codeFontSize(),
        // Ligatures would hide which characters changed (!= drawn as one symbol).
        fontLigatures: false,
        scrollBeyondLastLine: false,
        // Scroll synchronization assumes that every line has the same height: folding
        // a block on one side would shift everything below it.
        folding: false,
        lineDecorationsWidth: 0,
        glyphMargin: false,
        minimap: {
            enabled: false,
        },
    };
}

function getLanguage() {
    let extension = config.file.split('.').pop().toLowerCase();
    if (extension == "java")
        return "java";
    else if (extension == "js")
        return "javascript";
    else if (extension == "rb")
        return "ruby";
    else if (extension == "css")
        return "css";
    else if (extension == "py")
        return "python";
    else if (extension == "cs")
        return "csharp";
    else if (extension == "r")
        return "r";
    else if (extension == "php")
        return "php";
    else if (extension == "c" || extension == "h" || extension == "cpp")
        return "cpp";
    else if (extension == "ts")
        return "typescript";
    else if (extension == "rs")
        return "rust";
    else if (extension == "kt")
        return "kotlin";
    else if (extension == "xml")
        return "xml";
    else if (extension == "yaml")
        return "yaml";
    else if (extension == "go")
        return "go";
    else if (extension == "ml")
        return "ocaml";
    else
        return undefined;
}

// Color of a tree-diff.css variable (--gt-inserted, --gt-moved, ...) in the current theme.
// The variables hold light-dark() values, so they are resolved by the browser on an element.
function cssColor(name) {
    const probe = document.createElement("span");
    probe.style.color = "var(--gt-" + name + ")";
    document.body.appendChild(probe);
    const color = getComputedStyle(probe).color;
    probe.remove();
    return color;
}

// Flags the ranges that are not nested in another changed range. AST node
// ranges are either nested or disjoint.
function markOutermost(ranges) {
    const sorted = [...ranges].sort((a, b) => a.from - b.from || b.to - a.to);
    let end = -1;
    for (const range of sorted) {
        range.outermost = range.to > end;
        end = Math.max(end, range.to);
    }
}

// Only outermost changes are marked in the overview ruler, to keep it readable.
// colors maps each kind of change to its ruler color.
function getDecoration(range, pos, endPos, colors) {
    const options = {
        className: range.kind,
        zIndex: range.index,
    };
    if (range.outermost)
        options.overviewRuler = { color: colors[range.kind] };
    return {
        range: new monaco.Range(pos.lineNumber, pos.column, endPos.lineNumber, endPos.column),
        options,
    };
}

// Merges the lines of the outermost changes of one side into blocks of
// consecutive lines (1-based, inclusive), the stops of change navigation.
function computeChangeBlocks(ranges, model) {
    const spans = ranges.filter(range => range.outermost)
        .map(range => [model.getPositionAt(range.from).lineNumber, model.getPositionAt(range.to).lineNumber])
        .sort((a, b) => a[0] - b[0]);
    const blocks = [];
    for (const [start, end] of spans) {
        const last = blocks[blocks.length - 1];
        if (last && start <= last.end + 1)
            last.end = Math.max(last.end, end);
        else
            blocks.push({ start, end });
    }
    return blocks;
}

// Scroll synchronization. GumTree mappings are not monotonic (moves), so the
// two sides are aligned on the largest set of anchor lines (pairs of mapped,
// non-moved leaves) that keeps the same order on both sides, and positions
// between two anchors are interpolated linearly.

// True while one editor is scrolled programmatically, so that its scroll
// event is not propagated back to the other editor.
let scrollLock = false;

function withoutScrollSync(action) {
    scrollLock = true;
    try {
        action();
    } finally {
        scrollLock = false;
    }
}

// Turns [leftOffset, rightOffset] pairs into a list of {left, right} 0-based
// line anchors, strictly increasing on both sides, maximizing the number of
// supporting leaves (weighted longest increasing subsequence).
function computeLineAnchors(offsetPairs, leftModel, rightModel) {
    const weights = new Map();
    for (const [leftOffset, rightOffset] of offsetPairs) {
        const left = leftModel.getPositionAt(leftOffset).lineNumber - 1;
        const right = rightModel.getPositionAt(rightOffset).lineNumber - 1;
        const key = left + ":" + right;
        weights.set(key, (weights.get(key) || 0) + 1);
    }
    const pairs = [...weights].map(([key, weight]) => {
        const [left, right] = key.split(":").map(Number);
        return { left, right, weight };
    });
    pairs.sort((a, b) => a.left - b.left || a.right - b.right);

    // Fenwick tree over right lines holding the index of the best chain end.
    const size = rightModel.getLineCount() + 1;
    const fenwick = new Array(size + 1).fill(-1);
    const score = new Array(pairs.length);
    const previous = new Array(pairs.length);
    const better = (i, j) => j < 0 || (i >= 0 && score[i] > score[j]);
    const bestBefore = (right) => { // best chain ending on a right line < right
        let best = -1;
        for (let i = right; i > 0; i -= i & -i)
            if (better(fenwick[i], best)) best = fenwick[i];
        return best;
    };
    const record = (right, index) => {
        for (let i = right + 1; i <= size; i += i & -i)
            if (better(index, fenwick[i])) fenwick[i] = index;
    };
    for (let start = 0; start < pairs.length;) {
        let end = start;
        while (end < pairs.length && pairs[end].left === pairs[start].left) end++;
        // Pairs on the same left line cannot chain together: query them all first.
        for (let i = start; i < end; i++) {
            previous[i] = bestBefore(pairs[i].right);
            score[i] = pairs[i].weight + (previous[i] >= 0 ? score[previous[i]] : 0);
        }
        for (let i = start; i < end; i++) record(pairs[i].right, i);
        start = end;
    }

    let last = -1;
    for (let i = 0; i < pairs.length; i++)
        if (better(i, last)) last = i;
    const anchors = [];
    for (let i = last; i >= 0; i = previous[i]) anchors.push(pairs[i]);
    anchors.reverse();

    // Pin the file starts and ends together when that keeps anchors strictly increasing.
    if (anchors.length === 0 || (anchors[0].left > 0 && anchors[0].right > 0))
        anchors.unshift({ left: 0, right: 0 });
    const leftEnd = leftModel.getLineCount(), rightEnd = rightModel.getLineCount();
    const tail = anchors[anchors.length - 1];
    if (tail.left < leftEnd && tail.right < rightEnd)
        anchors.push({ left: leftEnd, right: rightEnd });
    return anchors;
}

// Interpolates a scroll position of one side between the scroll points.
function mapScroll(position, points, from, to) {
    if (position <= points[0][from]) return points[0][to];
    const last = points[points.length - 1];
    if (position >= last[from]) return last[to];
    let low = 0, high = points.length - 1; // points[low][from] <= position < points[high][from]
    while (high - low > 1) {
        const mid = (low + high) >> 1;
        if (points[mid][from] <= position) low = mid; else high = mid;
    }
    const a = points[low], b = points[high];
    return a[to] + (position - a[from]) * (b[to] - a[to]) / (b[from] - a[from]);
}

function maxScrollTop(editor) {
    return Math.max(0, editor.getScrollHeight() - editor.getLayoutInfo().height);
}

// Turns line anchors into pairs of scroll positions displaying each anchor
// in the middle of both viewports, framed by the start and end of both files.
// Interpolating between these points is monotonic, so the other side never
// scrolls backwards, and lines matched one-to-one stay level on both sides.
function computeScrollPoints(anchors, leftEditor, rightEditor) {
    const leftMax = maxScrollTop(leftEditor), rightMax = maxScrollTop(rightEditor);
    const lineHeight = leftEditor.getOption(monaco.editor.EditorOption.lineHeight);
    const middle = Math.min(leftEditor.getLayoutInfo().height, rightEditor.getLayoutInfo().height) / 2;
    const points = [{ left: 0, right: 0 }];
    for (const anchor of anchors) {
        const left = anchor.left * lineHeight - middle;
        const right = anchor.right * lineHeight - middle;
        if (left > 0 && right > 0 && left < leftMax && right < rightMax)
            points.push({ left, right });
    }
    points.push({ left: leftMax, right: rightMax });
    return points;
}

function setupScrollSync(leftEditor, rightEditor, anchors) {
    const button = document.getElementById("sync-scroll");
    let enabled = true;
    let points = null, layoutKey = null;
    const scrollPoints = () => { // recomputed when the layout changes
        const key = [leftEditor, rightEditor].map(e => e.getScrollHeight() + "/" + e.getLayoutInfo().height).join(",");
        if (key !== layoutKey) {
            points = computeScrollPoints(anchors, leftEditor, rightEditor);
            layoutKey = key;
        }
        return points;
    };
    const sync = (source, target, from, to) => {
        if (!enabled || scrollLock) return;
        const top = mapScroll(source.getScrollTop(), scrollPoints(), from, to);
        withoutScrollSync(() => target.setScrollTop(top));
    };
    leftEditor.onDidScrollChange(e => { if (e.scrollTopChanged) sync(leftEditor, rightEditor, "left", "right"); });
    rightEditor.onDidScrollChange(e => { if (e.scrollTopChanged) sync(rightEditor, leftEditor, "right", "left"); });
    button.addEventListener("click", () => {
        enabled = !enabled;
        button.setAttribute("aria-checked", String(enabled));
        if (enabled) sync(leftEditor, rightEditor, "left", "right");
    });
    return scrollPoints;
}

// Keyboard navigation: n / p jump to the next / previous change, t / b to the
// top / bottom of both files. Changes of both sides are ordered by the left
// scroll position at which scroll synchronization would show them.
function setupNavigation(leftEditor, rightEditor, leftBlocks, rightBlocks, scrollPoints) {
    // Read at each use: it follows the font size chosen in the settings.
    const lineHeight = () => leftEditor.getOption(monaco.editor.EditorOption.lineHeight);
    // Scroll position showing a block start one third down the viewport.
    const revealTop = (editor, block) =>
        Math.max(0, Math.min(maxScrollTop(editor), (block.start - 1) * lineHeight() - editor.getLayoutInfo().height / 3));
    const stops = () => {
        const points = scrollPoints();
        const all = [
            ...leftBlocks.map(block => ({ editor: leftEditor, top: revealTop(leftEditor, block), key: revealTop(leftEditor, block) })),
            ...rightBlocks.map(block => {
                const top = revealTop(rightEditor, block);
                return { editor: rightEditor, top, key: mapScroll(top, points, "right", "left") };
            }),
        ].sort((a, b) => a.key - b.key || (a.editor === leftEditor ? -1 : 1));
        // Changes displayed together (e.g. both sides of an update) form a single stop.
        const merged = [];
        for (const stop of all)
            if (merged.length === 0 || stop.key - merged[merged.length - 1].key >= 3 * lineHeight())
                merged.push(stop);
        return merged;
    };
    // Successive presses step through stops even when the scroll position
    // cannot move (changes near the end); any other scroll restarts from it.
    let lastIndex = -1, lastTop = null;
    const jump = direction => {
        const list = stops();
        if (list.length === 0) return;
        const current = leftEditor.getScrollTop();
        let index;
        if (current === lastTop && lastIndex >= 0)
            index = lastIndex + direction;
        else if (direction > 0)
            index = list.findIndex(stop => stop.key > current + 1);
        else
            index = list.findLastIndex(stop => stop.key < current - 1);
        if (index < 0 || index >= list.length) index = direction > 0 ? 0 : list.length - 1; // wrap around
        list[index].editor.setScrollTop(list[index].top);
        lastIndex = index;
        lastTop = leftEditor.getScrollTop();
    };
    const edge = toTop => {
        for (const editor of [leftEditor, rightEditor])
            withoutScrollSync(() => editor.setScrollTop(toTop ? 0 : maxScrollTop(editor)));
    };
    const actions = { n: () => jump(1), p: () => jump(-1), t: () => edge(true), b: () => edge(false) };
    document.getElementById("next-change").addEventListener("click", actions.n);
    document.getElementById("previous-change").addEventListener("click", actions.p);
    for (const editor of [leftEditor, rightEditor])
        editor.onKeyDown(event => {
            const action = actions[event.browserEvent.key];
            if (!action || event.ctrlKey || event.metaKey || event.altKey) return;
            event.preventDefault();
            event.stopPropagation();
            action();
        });
    document.addEventListener("keydown", event => {
        const action = actions[event.key];
        if (!action || event.ctrlKey || event.metaKey || event.altKey) return;
        if (event.target.closest(".monaco-editor, input, select, textarea, dialog")) return;
        event.preventDefault();
        action();
    });
}

// Innermost updated or moved node range at the given position, if any.
function innermostChangedRange(editor, position) {
    let innermost = null;
    for (const decoration of editor.getModel().getDecorationsInRange(position, editor.id, true)) {
        const kind = decoration.options.className;
        if ((kind === "updated" || kind === "moved") && (innermost === null || innermost.containsRange(decoration.range)))
            innermost = decoration.range;
    }
    return innermost;
}

// Clicking an updated or moved node highlights it with its counterpart and
// reveals the counterpart. Clicking anywhere else, or Escape, clears it.
function setupMappingSelection(leftEditor, rightEditor) {
    const editors = [leftEditor, rightEditor];
    const selections = editors.map(editor => editor.createDecorationsCollection());
    const selected = range => ({
        range,
        options: {
            className: "gumtree-selected",
            zIndex: 100000,
            overviewRuler: { color: cssColor("selected-mark"), position: monaco.editor.OverviewRulerLane.Full },
        },
    });
    const clear = () => selections.forEach(selection => selection.clear());
    editors.forEach((editor, side) => {
        const other = 1 - side;
        editor.onMouseDown(event => {
            const range = event.target.range && innermostChangedRange(editor, event.target.range);
            const mapping = range && config.mappings.find(mapping => mapping[side].equalsRange(range));
            if (!mapping) {
                clear();
                return;
            }
            selections[side].set([selected(mapping[side])]);
            selections[other].set([selected(mapping[other])]);
            withoutScrollSync(() => editors[other].revealRangeInCenter(mapping[other]));
        });
        editor.onKeyDown(event => { if (event.keyCode === monaco.KeyCode.Escape) clear(); });
    });
    document.addEventListener("keydown", event => { if (event.key === "Escape") clear(); });
}

require.config({ paths: { 'vs': '/monaco/min/vs' }});
require(['vs/editor/editor.main'], function() {
    followColorSchemeInMonaco();
    Promise.all(
        [
            fetch(config.left.url)
                .then(result => result.text())
                .then(text => codeFontReady().then(() =>
                    monaco.editor.create(document.getElementById('left-container'), getEditorOptions(text)))),
            fetch(config.right.url)
                .then(result => result.text())
                .then(text => codeFontReady().then(() =>
                    monaco.editor.create(document.getElementById('right-container'), getEditorOptions(text))))
        ]
    ).then(([leftEditor, rightEditor]) => {
        followCodeFontInMonaco([leftEditor, rightEditor]);
        config.mappings = config.mappings.map(mapping =>
            [
                monaco.Range.fromPositions(leftEditor.getModel().getPositionAt(mapping[0]), leftEditor.getModel().getPositionAt(mapping[1])),
                monaco.Range.fromPositions(rightEditor.getModel().getPositionAt(mapping[2]), rightEditor.getModel().getPositionAt(mapping[3])),
            ]);

        markOutermost(config.left.ranges);
        markOutermost(config.right.ranges);

        // Change decorations, recreated when the theme changes to update their ruler colors.
        const decorate = (editor, ranges, ids) => {
            const colors = Object.fromEntries(["deleted", "inserted", "moved", "updated"].map(kind => [kind, cssColor(kind)]));
            const model = editor.getModel();
            return editor.deltaDecorations(ids, ranges.map(range => getDecoration(
                range, model.getPositionAt(range.from), model.getPositionAt(range.to), colors)));
        };
        let leftIds = decorate(leftEditor, config.left.ranges, []);
        let rightIds = decorate(rightEditor, config.right.ranges, []);
        onThemeChange(() => {
            leftIds = decorate(leftEditor, config.left.ranges, leftIds);
            rightIds = decorate(rightEditor, config.right.ranges, rightIds);
        });

        setupMappingSelection(leftEditor, rightEditor);

        const anchors = computeLineAnchors(config.anchors, leftEditor.getModel(), rightEditor.getModel());
        const scrollPoints = setupScrollSync(leftEditor, rightEditor, anchors);
        setupNavigation(leftEditor, rightEditor,
            computeChangeBlocks(config.left.ranges, leftEditor.getModel()),
            computeChangeBlocks(config.right.ranges, rightEditor.getModel()),
            scrollPoints);
    });
});