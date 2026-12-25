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

package com.github.gumtreediff.client.diff.swingdiff;

import com.github.gumtreediff.actions.Diff;
import com.github.gumtreediff.client.diff.CommandRun;
import com.github.gumtreediff.io.DirectoryComparator;
import com.github.gumtreediff.utils.Pair;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.JList;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class TestSwingDiff {
    @TempDir
    Path dir;

    @Test
    void keepsTreesSynchronizedAfterDeselection() throws Exception {
        String src = write("src.json", "{\"a\": 1}");
        String dst = write("dst.json", "{\"a\": 1, \"b\": [2]}");
        Diff diff = Diff.compute(src, dst);
        SwingUtilities.invokeAndWait(() -> {
            List<JTree> trees = find(new MappingsPanel(src, dst, diff), JTree.class);
            JTree srcTree = trees.get(0);
            JTree dstTree = trees.get(1);
            srcTree.setSelectionRow(0);
            assertNotNull(dstTree.getSelectionPath());
            srcTree.clearSelection();
            dstTree.clearSelection();
            srcTree.setSelectionRow(0);
            assertNotNull(dstTree.getSelectionPath());
        });
    }

    @Test
    void opensTheSelectedFileAsOftenAsAsked() throws Exception {
        write("src/a.json", "1");
        write("dst/a.json", "2");
        List<Pair<File, File>> opened = new ArrayList<>();
        DirectoryComparator comparator = compareFolders();
        SwingUtilities.invokeAndWait(() -> {
            JList<?> list = find(new DirectoryPanel(comparator, opened::add), JList.class).get(0);
            list.setSelectedIndex(0);
            open(list);
            open(list);
            list.clearSelection();
            open(list);
        });
        Pair<File, File> files = comparator.getModifiedFiles().get(0);
        assertEquals(List.of(files, files), opened);
    }

    @Test
    void listsOnlyTheKindsOfChangesFound() throws Exception {
        write("src/old.json", "[1, 2, 3]");
        write("dst/new.json", "[1, 2, 3]");
        write("dst/added.json", "{}");
        DirectoryComparator comparator = compareFolders();
        comparator.detectRenames(50);
        SwingUtilities.invokeAndWait(() ->
                assertEquals(2, find(new DirectoryPanel(comparator, files -> { }), JList.class).size()));
    }

    @Test
    void rejectsFileComparedWithFolder() throws IOException {
        CommandRun run = CommandRun.of("swingdiff", write("a.json", "1"), dir.toString());
        assertEquals(2, run.exitCode, run.toString());
        assertThat(run.err, containsString("Cannot compare a file with a folder"));
    }

    @Test
    void failsWithoutWindowWhenNoGeneratorHandlesTheFiles() throws IOException {
        CommandRun run = CommandRun.of("swingdiff", write("a.zzz", "1"), write("b.zzz", "2"));
        assertEquals(1, run.exitCode, run.toString());
        assertThat(run.err, containsString("No generator found"));
    }

    private DirectoryComparator compareFolders() {
        DirectoryComparator comparator = new DirectoryComparator(
                dir.resolve("src").toString(), dir.resolve("dst").toString());
        comparator.compare();
        return comparator;
    }

    private String write(String name, String content) throws IOException {
        Path file = dir.resolve(name);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content).toString();
    }

    private static void open(JList<?> list) {
        list.getActionMap().get(DirectoryPanel.OPEN_ACTION)
                .actionPerformed(new ActionEvent(list, ActionEvent.ACTION_PERFORMED, null));
    }

    private static <T> List<T> find(Container container, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component component : container.getComponents()) {
            if (type.isInstance(component))
                found.add(type.cast(component));
            if (component instanceof Container child)
                found.addAll(find(child, type));
        }
        return found;
    }
}
