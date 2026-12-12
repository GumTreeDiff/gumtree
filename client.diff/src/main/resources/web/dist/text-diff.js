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

require.config({ paths: { 'vs': '/monaco/min/vs' }});
require(['vs/editor/editor.main'], function() {
    // Changes in the colors of the palette chosen in the settings: solid on the changed
    // characters, like the tree diff, and translucent on the rest of their lines.
    followColorSchemeInMonaco(() => ({
        "diffEditor.removedTextBackground": cssHexColor("deleted"),
        "diffEditor.insertedTextBackground": cssHexColor("inserted"),
        "diffEditor.removedLineBackground": cssHexColor("deleted", "40"),
        "diffEditor.insertedLineBackground": cssHexColor("inserted", "40"),
        "diffEditorGutter.removedLineBackground": cssHexColor("deleted", "40"),
        "diffEditorGutter.insertedLineBackground": cssHexColor("inserted", "40"),
        "diffEditorOverview.removedForeground": cssHexColor("deleted"),
        "diffEditorOverview.insertedForeground": cssHexColor("inserted"),
    }));
    if (config.single)
        showSingleFile(config.single);
    else
        showDiff();
});

// Text diff of the two files, side by side.
function showDiff() {
    Promise.all([
        fetch(config.left.url).then(result => result.text()),
        fetch(config.right.url).then(result => result.text()),
        codeFontReady()
    ])
        .then(([left, right]) => {
            // The file extension in the model URIs lets Monaco pick the syntax highlighting.
            var originalModel = monaco.editor.createModel(left, undefined, monaco.Uri.file("/left/" + config.file));
            var modifiedModel = monaco.editor.createModel(right, undefined, monaco.Uri.file("/right/" + config.file));

            var diffEditor = monaco.editor.createDiffEditor(document.getElementById("container"), {
                // Read-only (by default the modified side of a diff editor can be edited),
                // resizable, with the code font and no editing aids around the cursor.
                ...readOnlyCodeOptions(),
                // Show changes of leading and trailing whitespace too, like indentation.
                ignoreTrimWhitespace: false,
                // Collapse long unchanged regions, which can be expanded on click.
                hideUnchangedRegions: { enabled: true },
            });
            // Set on each side: the diff editor ignores its originalAriaLabel and modifiedAriaLabel options.
            diffEditor.getOriginalEditor().updateOptions({ ariaLabel: "Before: " + config.file });
            diffEditor.getModifiedEditor().updateOptions({ ariaLabel: "After: " + config.file });
            followCodeFontInMonaco([diffEditor]);
            searchInMonacoFromAnywhere([diffEditor.getModifiedEditor(), diffEditor.getOriginalEditor()]);
            diffEditor.setModel({
            	original: originalModel,
            	modified: modifiedModel
            });
        });
}

// A single file (single.kind): deleted or added, every line tinted with its change color
// (gumtree.css), or moved without changes.
function showSingleFile(single) {
    Promise.all([fetch(single.url).then(result => result.text()), codeFontReady()])
        .then(([text]) => {
            var model = monaco.editor.createModel(text, undefined, monaco.Uri.file("/" + single.kind + "/" + config.file));
            var editor = monaco.editor.create(document.getElementById("container"), {
                ...readOnlyCodeOptions(),
                model: model,
                // Like the diff views, without the overview of the code on the right.
                minimap: { enabled: false },
                ariaLabel: { deleted: "Deleted: ", added: "Added: ", moved: "Moved: " }[single.kind] + config.file,
            });
            if (single.kind !== "moved")
                editor.createDecorationsCollection([{
                    range: model.getFullModelRange(),
                    options: { isWholeLine: true, className: "single-" + single.kind },
                }]);
            followCodeFontInMonaco([editor]);
            searchInMonacoFromAnywhere([editor]);
        });
}
