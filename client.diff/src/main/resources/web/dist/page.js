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

// Theme: "auto" (follows the system), "light" or "dark", chosen with the theme button,
// remembered by the browser and applied as data-theme on the root element. This script
// runs in the head, so the theme is applied before the page is drawn.
const THEMES = { auto: "◐ Auto", light: "☀ Light", dark: "☾ Dark" };
const systemDark = window.matchMedia("(prefers-color-scheme: dark)");

function storedTheme() {
    try {
        const theme = localStorage.getItem("gumtree-theme");
        return theme in THEMES ? theme : "auto";
    } catch (e) {
        return "auto"; // storage disabled
    }
}

function applyTheme(theme) {
    if (theme === "auto")
        delete document.documentElement.dataset.theme;
    else
        document.documentElement.dataset.theme = theme;
    const button = document.getElementById("theme");
    if (button !== null) {
        button.textContent = THEMES[theme];
        button.title = "Theme: " + theme + (theme === "auto" ? " (follows the system)" : "") + ". Click to change.";
    }
    document.dispatchEvent(new Event("gumtree-theme-change"));
}

function isDark() {
    const theme = document.documentElement.dataset.theme;
    return theme === "dark" || (theme !== "light" && systemDark.matches);
}

// Calls back when the displayed theme may have changed, by the button or by the system.
function onThemeChange(callback) {
    document.addEventListener("gumtree-theme-change", callback);
    systemDark.addEventListener("change", callback);
}

applyTheme(storedTheme());
document.addEventListener("DOMContentLoaded", () => applyTheme(storedTheme()));

document.addEventListener("click", event => {
    if (event.target.closest("#theme") === null) return;
    const names = Object.keys(THEMES);
    const current = document.documentElement.dataset.theme ?? "auto";
    const next = names[(names.indexOf(current) + 1) % names.length];
    try {
        localStorage.setItem("gumtree-theme", next);
    } catch (e) {
        // storage disabled: the choice lasts until the page is left
    }
    applyTheme(next);
});

// Code font: one of the fonts bundled in /fonts/fonts.css, or the system monospace font,
// and its size, chosen in the settings dialog, remembered by the browser and applied, before
// the page is drawn, as the --gt-font-code and --gt-font-size-code variables of the root element.
const FONTS = {
    "jetbrains-mono": "JetBrains Mono",
    "fira-code": "Fira Code",
    "roboto-mono": "Roboto Mono",
    "inconsolata": "Inconsolata",
    "system": null,
};
const DEFAULT_FONT = "jetbrains-mono";
const SYSTEM_MONOSPACE = 'ui-monospace, Menlo, Monaco, Consolas, "DejaVu Sans Mono", monospace';
// Sizes in pixels, as offered in the settings.
const FONT_SIZES = [10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 22, 24];
const DEFAULT_FONT_SIZE = 13;
let currentFont = stored("gumtree-font", font => font in FONTS, DEFAULT_FONT);
let currentFontSize = Number(stored("gumtree-font-size", size => FONT_SIZES.includes(Number(size)), DEFAULT_FONT_SIZE));

// Value remembered by the browser under key, or the default when missing or invalid.
function stored(key, valid, defaultValue) {
    try {
        const value = localStorage.getItem(key);
        return value !== null && valid(value) ? value : defaultValue;
    } catch (e) {
        return defaultValue; // storage disabled
    }
}

function remember(key, value) {
    try {
        localStorage.setItem(key, value);
    } catch (e) {
        // storage disabled: the choice lasts until the page is left
    }
}

// CSS font-family of the code, falling back to the system monospace font.
function codeFontFamily() {
    const name = FONTS[currentFont];
    return name === null ? SYSTEM_MONOSPACE : '"' + name + '", ' + SYSTEM_MONOSPACE;
}

// Size of the code font, in pixels.
function codeFontSize() {
    return currentFontSize;
}

// Resolves once the code font is loaded, so that editors measure its characters.
function codeFontReady() {
    const name = FONTS[currentFont];
    return name === null ? Promise.resolve() : document.fonts.load('1em "' + name + '"').catch(() => {});
}

function applyFont() {
    const root = document.documentElement.style;
    root.setProperty("--gt-font-code", codeFontFamily());
    root.setProperty("--gt-font-size-code", currentFontSize + "px");
    const fontSelect = document.getElementById("code-font");
    if (fontSelect !== null)
        fontSelect.value = currentFont;
    const sizeSelect = document.getElementById("code-font-size");
    if (sizeSelect !== null)
        sizeSelect.value = String(currentFontSize);
    document.dispatchEvent(new Event("gumtree-font-change"));
}

// Calls back when the code font or its size changed, once the font is loaded.
function onCodeFontChange(callback) {
    document.addEventListener("gumtree-font-change", () => codeFontReady().then(callback));
}

applyFont();
document.addEventListener("DOMContentLoaded", applyFont);

document.addEventListener("change", event => {
    if (event.target.id === "code-font") {
        currentFont = event.target.value;
        remember("gumtree-font", currentFont);
    } else if (event.target.id === "code-font-size") {
        currentFontSize = Number(event.target.value);
        remember("gumtree-font-size", currentFontSize);
    } else {
        return;
    }
    applyFont();
});

// Palette of the change colors (gumtree.css), chosen in the settings,
// remembered by the browser and applied as data-diff-colors on the root element. A change
// is announced like a theme change, so that the editors redraw their change colors.
const DIFF_COLORS = ["classic", "soft", "ocean", "colorblind"];
let currentDiffColors = stored("gumtree-diff-colors", colors => DIFF_COLORS.includes(colors), "classic");

function applyDiffColors() {
    if (currentDiffColors === "classic")
        delete document.documentElement.dataset.diffColors;
    else
        document.documentElement.dataset.diffColors = currentDiffColors;
    const select = document.getElementById("diff-colors");
    if (select !== null)
        select.value = currentDiffColors;
    document.dispatchEvent(new Event("gumtree-theme-change"));
}

applyDiffColors();
document.addEventListener("DOMContentLoaded", applyDiffColors);

document.addEventListener("change", event => {
    if (event.target.id !== "diff-colors") return;
    currentDiffColors = event.target.value;
    remember("gumtree-diff-colors", currentDiffColors);
    applyDiffColors();
});

// Options shared by the read-only Monaco editors of the diff views: the code font, and no
// editing aids that would compete with the change colors around the cursor.
function readOnlyCodeOptions() {
    return {
        readOnly: true,
        // Follows the size of its container, for instance when the window is resized.
        automaticLayout: true,
        fontFamily: codeFontFamily(),
        fontSize: codeFontSize(),
        // Ligatures would hide which characters changed (!= drawn as one symbol).
        fontLigatures: false,
        occurrencesHighlight: "off",
        selectionHighlight: false,
        renderLineHighlight: "none",
        matchBrackets: "never",
    };
}

// Makes ⌘F / Ctrl+F open Monaco's search in the last focused of the given editors (the
// first one by default) even when the focus is elsewhere in the page: the browser's own
// search would miss the lines that Monaco does not render.
function searchInMonacoFromAnywhere(editors) {
    let last = editors[0];
    editors.forEach(editor => editor.onDidFocusEditorText(() => last = editor));
    document.addEventListener("keydown", event => {
        if (event.key.toLowerCase() !== "f" || !(event.metaKey || event.ctrlKey) || event.altKey || event.shiftKey) return;
        // Inside an editor, Monaco handles the shortcut itself; in a dialog, leave it to the browser.
        if (event.target.closest(".monaco-editor, dialog") !== null) return;
        event.preventDefault();
        last.focus();
        last.getAction("actions.find").run();
    });
}

// Makes the given Monaco editors use the code font and size, also when they change.
function followCodeFontInMonaco(editors) {
    onCodeFontChange(() => {
        editors.forEach(editor => editor.updateOptions({ fontFamily: codeFontFamily(), fontSize: codeFontSize() }));
        monaco.editor.remeasureFonts();
    });
}

// Color of a gumtree.css variable (--gt-inserted, --gt-moved, ...) in the current theme, as rgb().
// The variables hold light-dark() values, so they are resolved by the browser on an element.
function cssColor(name) {
    const probe = document.createElement("span");
    probe.style.color = "var(--gt-" + name + ")";
    document.body.appendChild(probe);
    const color = getComputedStyle(probe).color;
    probe.remove();
    return color;
}

// Same as cssColor, as #rrggbb followed by the given alpha (two hex digits), the form Monaco's themes need.
function cssHexColor(name, alpha = "") {
    const [r, g, b] = cssColor(name).match(/\d+/g);
    return "#" + [r, g, b].map(c => Number(c).toString(16).padStart(2, "0")).join("") + alpha;
}

// Makes the Monaco editors follow the theme, and the palette of the change colors, which change
// together. Called by the editor pages once Monaco is loaded, with a function giving Monaco's
// theme colors overridden by the page (see https://code.visualstudio.com/api/references/theme-color).
function followColorSchemeInMonaco(themeColors = () => ({})) {
    const apply = () => {
        monaco.editor.defineTheme("gumtree", {
            base: isDark() ? "vs-dark" : "vs", inherit: true, rules: [], colors: themeColors(),
        });
        monaco.editor.setTheme("gumtree");
    };
    apply();
    onThemeChange(apply);
}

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

// Images of the image view: their dimensions shown under them once loaded. The load event
// does not bubble, hence the capture.
document.addEventListener("load", event => {
    const image = event.target;
    if (!(image instanceof HTMLImageElement) || !image.classList.contains("image")) return;
    const dimensions = image.parentElement.querySelector(".dimensions");
    if (dimensions !== null)
        dimensions.textContent = image.naturalWidth + " × " + image.naturalHeight + " px · ";
}, true);

// Element scrolled by t / b: the page's .scroll-area if it has one, the window otherwise.
function scrollArea() {
    return document.querySelector(".scroll-area") ?? window;
}

// q quits, l goes back to the file list, N / P open the next / previous file, t / b scroll the page to its top / bottom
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
        // The links are missing on the last / first file.
        N: () => document.getElementById("next-file")?.click(),
        P: () => document.getElementById("previous-file")?.click(),
        // Instant: a smooth scroll would take seconds through a long edit script.
        t: () => scrollArea().scrollTo({ top: 0 }),
        b: () => scrollArea().scrollTo({ top: scrollArea() === window ? document.documentElement.scrollHeight
            : scrollArea().scrollHeight }),
        "?": () => document.getElementById("help")?.showModal(),
    };
    const action = actions[event.key];
    if (action === undefined) return;
    // Also keeps the read-only Monaco editors from reacting to the typed character.
    event.preventDefault();
    action();
});
