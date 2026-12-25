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
 * Copyright 2022 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.client.diff.swingdiff;

import com.github.gumtreediff.io.DirectoryComparator;
import com.github.gumtreediff.utils.Pair;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Path;
import java.util.Collection;
import java.util.OptionalInt;
import java.util.Vector;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The changed files of two compared folders. A double click or the Enter key opens a modified file.
 */
public class DirectoryPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    static final String OPEN_ACTION = "open";

    private static final Color ADDED_COLOR = new Color(0, 128, 0);
    private static final Color DELETED_COLOR = new Color(190, 0, 0);

    private final transient DirectoryComparator comparator;

    /**
     * Creates the panel.
     *
     * @param comparator the folders, already compared
     * @param opener called with the modified files to open
     */
    public DirectoryPanel(DirectoryComparator comparator, Consumer<Pair<File, File>> opener) {
        super(new GridLayout(0, 1));
        this.comparator = comparator;

        if (!comparator.getModifiedFiles().isEmpty())
            openOnDemand(addList("Modified", comparator.getModifiedFiles(), this::modifiedLabel, null), opener);
        if (!comparator.getMovedFiles().isEmpty())
            addList("Moved", comparator.getMovedFiles(), this::pairLabel, null);
        if (!comparator.getAddedFiles().isEmpty())
            addList("Added", comparator.getAddedFiles(),
                    file -> relativePath(comparator.getDst(), file), ADDED_COLOR);
        if (!comparator.getDeletedFiles().isEmpty())
            addList("Deleted", comparator.getDeletedFiles(),
                    file -> relativePath(comparator.getSrc(), file), DELETED_COLOR);
        if (getComponentCount() == 0)
            add(new JLabel("No changed files", SwingConstants.CENTER));

        setPreferredSize(new Dimension(1024, 768));
    }

    private <T> JList<T> addList(String title, Collection<T> files, Function<T, String> label, Color color) {
        JList<T> list = new JList<>(new Vector<>(files));
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            @SuppressWarnings("unchecked")
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                setText(label.apply((T) value));
                if (color != null && !isSelected)
                    setForeground(color);
                return this;
            }
        });
        JScrollPane pane = new JScrollPane(list);
        pane.setBorder(BorderFactory.createTitledBorder(title + " (" + files.size() + ")"));
        add(pane);
        return list;
    }

    private static <T> void openOnDemand(JList<T> list, Consumer<T> opener) {
        list.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), OPEN_ACTION);
        list.getActionMap().put(OPEN_ACTION, new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                T selected = list.getSelectedValue();
                if (selected != null)
                    opener.accept(selected);
            }
        });
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int index = list.locationToIndex(e.getPoint());
                // A click below the last file is given the index of this file.
                if (e.getClickCount() == 2 && index >= 0
                        && list.getCellBounds(index, index).contains(e.getPoint()))
                    opener.accept(list.getModel().getElementAt(index));
            }
        });
    }

    private String modifiedLabel(Pair<File, File> files) {
        OptionalInt similarity = comparator.getSimilarity(files);
        return pairLabel(files) + (similarity.isPresent() ? " (" + similarity.getAsInt() + "%)" : "");
    }

    private String pairLabel(Pair<File, File> files) {
        String src = relativePath(comparator.getSrc(), files.first);
        String dst = relativePath(comparator.getDst(), files.second);
        return src.equals(dst) ? src : src + " → " + dst;
    }

    private static String relativePath(Path root, File file) {
        return root.toAbsolutePath().relativize(file.toPath().toAbsolutePath()).toString();
    }
}
