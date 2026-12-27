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


package com.github.gumtreediff.actions;

import com.github.gumtreediff.tree.Tree;

/**
 * A change of a node, as given by {@link Diff#srcChanges()} and {@link Diff#dstChanges()}.
 *
 * @param node the changed node, which stands for its whole subtree when the action of the edit
 *             script does
 * @param counterpart the node it is mapped to in the other tree, null if it is deleted or inserted
 */
public record NodeChange(Kind kind, Tree node, Tree counterpart) {
    public enum Kind { DELETED, INSERTED, MOVED, UPDATED }
}
