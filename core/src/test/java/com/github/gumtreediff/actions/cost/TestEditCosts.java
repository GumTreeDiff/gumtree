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


package com.github.gumtreediff.actions.cost;

import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.DefaultTree;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TypeSet;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TestEditCosts {
    private static Tree node(String type, String label, Tree... children) {
        Tree tree = new DefaultTree(TypeSet.type(type), label);
        for (Tree child : children)
            tree.addChild(child);
        return tree;
    }

    private static Tree node(String type, Tree... children) {
        return node(type, Tree.NO_LABEL, children);
    }

    @Test
    public void testLabelSimilarity() {
        assertEquals(Set.of("get", "full", "name", "2"), LabelSimilarity.words("getFullName_2"));
        assertEquals(Set.of("http", "server"), LabelSimilarity.words("HTTPServer"));
        assertEquals(1, LabelSimilarity.of("42", "0x1F"));
        assertTrue(LabelSimilarity.of("getName", "getFullName") >= 0.5);
        assertTrue(LabelSimilarity.of("i", "buffer") < 0.2);
    }

    @Test
    public void testConsecutiveDeletionsFormOneBlock() {
        Tree src = node("r", node("a"), node("b", node("x")), node("c"), node("d"));
        Tree dst = node("r", node("a"), node("d"));
        MappingStore ms = new MappingStore(src, dst);
        ms.addMapping(src, dst);
        ms.addMapping(src.getChild(0), dst.getChild(0));
        ms.addMapping(src.getChild(3), dst.getChild(1));
        EditSummary summary = EditSummary.of(ms);
        assertEquals(1, summary.deletions().size());
        assertEquals(3, summary.deletions().get(0).size());
        assertTrue(summary.insertions().isEmpty());
    }

    @Test
    public void testMoveContext() {
        // The leaf x leaves the deleted d and lands in the inserted i.
        Tree src = node("r", node("a"), node("d", node("x", "v")));
        Tree dst = node("r", node("a"), node("i", node("x", "v")));
        MappingStore ms = new MappingStore(src, dst);
        ms.addMapping(src, dst);
        ms.addMapping(src.getChild(0), dst.getChild(0));
        ms.addMapping(src.getChild("1.0"), dst.getChild("1.0"));
        EditSummary summary = EditSummary.of(ms);
        assertEquals(1, summary.moves().size());
        EditSummary.MoveBlock move = summary.moves().get(0);
        assertTrue(move.outOfDeletion());
        assertTrue(move.intoInsertion());
        assertFalse(move.reorder());
        // Salvaging the leaf costs more than leaving it inside the deletion and the insertion.
        MappingStore unsalvaged = new MappingStore(src, dst);
        unsalvaged.addMapping(src, dst);
        unsalvaged.addMapping(src.getChild(0), dst.getChild(0));
        PerceivedEditCost cost = new PerceivedEditCost();
        assertTrue(cost.of(ms) > cost.of(unsalvaged));
    }

    @Test
    public void testUpdatePlausibility() {
        PerceivedEditCost cost = new PerceivedEditCost();
        double plausible = cost.of(updateOf("getName", "getFullName"));
        double implausible = cost.of(updateOf("i", "buffer"));
        assertTrue(plausible < implausible);
        assertTrue(EditSummary.of(updateOf("i", "buffer")).updates().get(0).anchored());
    }

    /** The mappings of r(x, label1) and r(x, label2), all nodes mapped in place. */
    private static MappingStore updateOf(String label1, String label2) {
        Tree src = node("r", node("x"), node("name", label1));
        Tree dst = node("r", node("x"), node("name", label2));
        MappingStore ms = new MappingStore(src, dst);
        ms.addMappingRecursively(src, dst);
        return ms;
    }

    @Test
    public void testFineDiffCostsLessThanReplacingEverything() {
        Tree src = node("r", node("m", node("s", "a"), node("s", "b"), node("s", "c"), node("s", "d")));
        Tree dst = node("r", node("m", node("s", "a"), node("s", "b"), node("s", "x"), node("s", "d")));
        MappingStore fine = new MappingStore(src, dst);
        fine.addMappingRecursively(src, dst);
        MappingStore everything = new MappingStore(src, dst);
        everything.addMapping(src, dst);
        PerceivedEditCost cost = new PerceivedEditCost();
        assertTrue(cost.of(fine) < cost.of(everything));
        assertEquals(1, new NodeEditCost().of(fine));
    }
}
