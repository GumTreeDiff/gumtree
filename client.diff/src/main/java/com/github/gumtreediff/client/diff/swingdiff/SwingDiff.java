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
 * Copyright 2019 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.client.diff.swingdiff;

import com.github.gumtreediff.actions.Diff;
import com.github.gumtreediff.client.Register;
import com.github.gumtreediff.client.diff.AbstractDiffClient;
import com.github.gumtreediff.client.diff.RenameOptions;
import com.github.gumtreediff.io.DirectoryComparator;
import com.github.gumtreediff.utils.Pair;
import picocli.CommandLine.Mixin;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.Cursor;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;

@Register(description = "A swing diff client")
public final class SwingDiff extends AbstractDiffClient {
    @Mixin
    private RenameOptions renames;

    /** Whether a diff is being computed, only used in the event thread. */
    private boolean loading = false;

    @Override
    protected void validate() {
        super.validate();
        renames.validate();
        if (Files.isDirectory(Path.of(srcPath)) != Files.isDirectory(Path.of(dstPath)))
            throw usageError("Cannot compare a file with a folder: %s and %s", srcPath, dstPath);
    }

    @Override
    public void run() throws IOException {
        // Computed before opening a window, so that a failure is reported on the command line.
        DirectoryComparator comparator = renames.compare(srcPath, dstPath);
        if (comparator.isDirMode())
            SwingUtilities.invokeLater(() -> showFolders(comparator));
        else {
            Pair<File, File> files = comparator.getModifiedFiles().get(0);
            Diff diff = computeDiff(comparator, files);
            SwingUtilities.invokeLater(() -> showDiff(files, diff, JFrame.EXIT_ON_CLOSE));
        }
    }

    private Diff computeDiff(DirectoryComparator comparator, Pair<File, File> files) throws IOException {
        if (comparator.isBinary(files.first) || comparator.isBinary(files.second))
            throw new IOException("Cannot show the diff of binary files");
        return getDiff(files.first.getPath(), files.second.getPath());
    }

    private void showFolders(DirectoryComparator comparator) {
        JFrame frame = new JFrame();
        show(frame, "GumTree: " + srcPath + " → " + dstPath,
                new DirectoryPanel(comparator, files -> open(frame, comparator, files)), JFrame.EXIT_ON_CLOSE);
    }

    /** Computes a diff in the background, then shows it in its own window. */
    private void open(JFrame parent, DirectoryComparator comparator, Pair<File, File> files) {
        if (loading)
            return;
        loading = true;
        parent.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<Diff, Void>() {
            @Override
            protected Diff doInBackground() throws IOException {
                return computeDiff(comparator, files);
            }

            @Override
            protected void done() {
                loading = false;
                parent.setCursor(null);
                try {
                    showDiff(files, get(), JFrame.DISPOSE_ON_CLOSE);
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    String message = cause.getMessage() == null ? cause.toString() : cause.getMessage();
                    JOptionPane.showMessageDialog(parent, message, "Cannot show the diff",
                            JOptionPane.ERROR_MESSAGE);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    private static void showDiff(Pair<File, File> files, Diff diff, int closeOperation) {
        show(new JFrame(), files.first.getName() + " → " + files.second.getName(),
                new MappingsPanel(files.first.getPath(), files.second.getPath(), diff), closeOperation);
    }

    private static void show(JFrame frame, String title, JComponent content, int closeOperation) {
        frame.setTitle(title);
        frame.setDefaultCloseOperation(closeOperation);
        frame.add(content);
        frame.pack();
        frame.setVisible(true);
    }
}
