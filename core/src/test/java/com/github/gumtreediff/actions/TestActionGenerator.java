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

package com.github.gumtreediff.actions;

import com.github.gumtreediff.actions.model.*;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.test.SampleTrees;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Pair;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.github.gumtreediff.test.Trees.node;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

public class TestActionGenerator {
    @Test
    public void testLeavesTheTreesUnchanged() {
        Pair<Tree, Tree> trees = SampleTrees.getActionPair();
        Tree src = trees.first;
        Tree dst = trees.second;
        MappingStore ms = new MappingStore(src, dst);
        ms.addMapping(src.getChild(1), dst.getChild(0));
        final String srcBefore = src.toTreeString();
        final String dstBefore = dst.toTreeString();
        new ChawatheScriptGenerator().computeActions(ms);
        new SimplifiedChawatheScriptGenerator().computeActions(ms);
        // Matchers and later scripts rely on the roots being roots.
        assertTrue(src.isRoot());
        assertTrue(dst.isRoot());
        assertEquals(srcBefore, src.toTreeString());
        assertEquals(dstBefore, dst.toTreeString());
    }

    @Test
    public void testWithActionExample() {
        Pair<Tree, Tree> trees = SampleTrees.getActionPair();
        Tree src = trees.first;
        Tree dst = trees.second;
        MappingStore ms = new MappingStore(src, dst);
        ms.addMapping(src, dst);
        ms.addMapping(src.getChild(1), dst.getChild(0));
        ms.addMapping(src.getChild("1.0"), dst.getChild("0.0"));
        ms.addMapping(src.getChild("1.1"), dst.getChild("0.1"));
        ms.addMapping(src.getChild(0), dst.getChild(1).getChild(0));
        ms.addMapping(src.getChild("0.0"), dst.getChild("1.0.0"));
        ms.addMapping(src.getChild(4), dst.getChild(3));
        ms.addMapping(src.getChild("4.0"), dst.getChild("3.0.0.0"));
        EditScript actions = new SimplifiedChawatheScriptGenerator().computeActions(ms);
        assertEquals(10, actions.size());

        assertEquals(new Update(src, "z"), actions.get(0));

        Action a = actions.get(1);
        assertTrue(a instanceof Insert);
        Insert i = (Insert) a;
        assertEquals("h", i.getNode().getLabel());
        assertEquals("a", i.getParent().getLabel());
        assertEquals(2, i.getPosition());

        a = actions.get(2);
        assertTrue(a instanceof TreeInsert);
        TreeInsert ti = (TreeInsert) a;
        assertEquals("x", ti.getNode().getLabel());
        assertEquals("a", ti.getParent().getLabel());
        assertEquals(3, ti.getPosition());

        a = actions.get(3);
        assertTrue(a instanceof Move);
        Move m = (Move) a;
        assertEquals("e", m.getNode().getLabel());
        assertEquals("h", m.getParent().getLabel());
        assertEquals(0, m.getPosition());

        a = actions.get(4);
        assertTrue(a instanceof Insert);
        Insert i2 = (Insert) a;
        assertEquals("u", i2.getNode().getLabel());
        assertEquals("j", i2.getParent().getLabel());
        assertEquals(0, i2.getPosition());

        a = actions.get(5);
        assertTrue(a instanceof Update);
        Update u = (Update) a;
        assertEquals("f", u.getNode().getLabel());
        assertEquals("y", u.getValue());

        a = actions.get(6);
        assertTrue(a instanceof Insert);
        Insert i3 = (Insert) a;
        assertEquals("v", i3.getNode().getLabel());
        assertEquals("u", i3.getParent().getLabel());
        assertEquals(0, i3.getPosition());

        a = actions.get(7);
        assertTrue(a instanceof Move);
        Move m2 = (Move) a;
        assertEquals("k", m2.getNode().getLabel());
        assertEquals("v", m2.getParent().getLabel());
        assertEquals(0, m2.getPosition());

        a = actions.get(8);
        assertTrue(a instanceof TreeDelete);
        TreeDelete td = (TreeDelete) a;
        assertEquals("g", td.getNode().getLabel());

        a = actions.get(9);
        assertTrue(a instanceof Delete);
        Delete d = (Delete) a;
        assertEquals("i", d.getNode().getLabel());
    }

    @Test
    public void testWithUnmappedRoot() {
        Tree src = node("foo");
        Tree dst = node("bar");
        MappingStore ms = new MappingStore(src, dst);
        EditScript actions = new SimplifiedChawatheScriptGenerator().computeActions(ms);
        assertEquals(2, actions.size());
    }

    @Test
    public void testWithActionExampleNoMove() {
        Pair<Tree, Tree> trees = SampleTrees.getActionPair();
        Tree src = trees.first;
        Tree dst = trees.second;
        MappingStore ms = new MappingStore(src, dst);
        ms.addMapping(src, dst);
        ms.addMapping(src.getChild(1), dst.getChild(0));
        ms.addMapping(src.getChild(1).getChild(0), dst.getChild(0).getChild(0));
        ms.addMapping(src.getChild(1).getChild(1), dst.getChild(0).getChild(1));
        ms.addMapping(src.getChild(0), dst.getChild(1).getChild(0));
        ms.addMapping(src.getChild(0).getChild(0), dst.getChild(1).getChild(0).getChild(0));
        ms.addMapping(src.getChild(4), dst.getChild(3));
        ms.addMapping(src.getChild(4).getChild(0), dst.getChild(3).getChild(0).getChild(0).getChild(0));

        EditScript actions = new InsertDeleteChawatheScriptGenerator().computeActions(ms);

        // The label of the root changes: nothing can be kept without an update.
        assertEquals(List.of(new TreeInsert(dst, null, 0), new TreeDelete(src)), actions.asList());
    }

    @Test
    public void testInsertDeleteReplacesMovesAndUpdates() {
        Tree src = node("o", node("a"), node("b", node("c")), node("d", "1"));
        Tree dst = node("o", node("b", node("c"), node("a")), node("d", "2"));
        MappingStore ms = new MappingStore(src, dst);
        ms.addMapping(src, dst);
        ms.addMapping(src.getChild(0), dst.getChild("0.1"));
        ms.addMapping(src.getChild(1), dst.getChild(0));
        ms.addMapping(src.getChild("1.0"), dst.getChild("0.0"));
        ms.addMapping(src.getChild(2), dst.getChild(1));

        EditScript actions = new InsertDeleteChawatheScriptGenerator().computeActions(ms);

        assertEquals(4, actions.size());
        assertThat(actions, hasItems(
                new Delete(src.getChild(0)),
                new Insert(dst.getChild("0.1"), src.getChild(1), 1),
                new Delete(src.getChild(2)),
                new Insert(dst.getChild(1), src, 2)
        ));
    }

    @Test
    public void testWithZsCustomExample() {
        Pair<Tree, Tree> trees = SampleTrees.getZsCustomPair();
        Tree src = trees.first;
        Tree dst = trees.second;
        MappingStore ms = new MappingStore(src, dst);
        ms.addMapping(src, dst.getChild(0));
        ms.addMapping(src.getChild(0), dst.getChild("0.0"));
        ms.addMapping(src.getChild(1), dst.getChild("0.1"));
        ms.addMapping(src.getChild("1.0"), dst.getChild("0.1.0"));
        ms.addMapping(src.getChild("1.2"), dst.getChild("0.1.2"));
        ms.addMapping(src.getChild("1.3"), dst.getChild("0.1.3"));

        EditScript actions = new ChawatheScriptGenerator().computeActions(ms);
        assertEquals(5, actions.size());
        assertThat(actions, hasItems(
                new Insert(dst, null, 0),
                new Move(src, dst, 0),
                new Insert(dst.getChild("0.1.1"), src.getChild("1"), 1),
                new Update(src.getChild("1.3"), "r2"),
                new Delete(src.getChild("1.1"))
        ));

        actions = new SimplifiedChawatheScriptGenerator().computeActions(ms);
        assertEquals(5, actions.size());
        assertThat(actions, hasItems(
                new Insert(dst, null, 0),
                new Move(src, dst, 0),
                new Insert(dst.getChild("0.1.1"), src.getChild("1"), 1),
                new Update(src.getChild("1.3"), "r2"),
                new Delete(src.getChild("1.1"))
        ));



        actions = new InsertDeleteChawatheScriptGenerator().computeActions(ms);
        // The root moves: nothing can be kept without a move.
        assertEquals(List.of(new TreeInsert(dst, null, 0), new TreeDelete(src)), actions.asList());
    }

    @Test
    void testAlignChildren() {
        Tree t1 = node("root", node("a"), node("b"));
        Tree t2 = node("root", node("b"), node("a"));
        MappingStore mp = new MappingStore(t1, t2);
        mp.addMapping(t1, t2);
        mp.addMapping(t1.getChild(0), t2.getChild(1));
        mp.addMapping(t1.getChild(1), t2.getChild(0));

        EditScript actions =  new ChawatheScriptGenerator().computeActions(mp);

        assertEquals(1, actions.size());
    }

    @Test
    void testAlignChildrenOfAWideNode() {
        // The children were aligned with a table of (n + 1)^2 ints, 900 MB here.
        int n = 15_000;
        Tree t1 = node("root");
        Tree t2 = node("root");
        for (int i = 0; i < n; i++) {
            t1.addChild(node("a", Integer.toString(i)));
            t2.addChild(node("a", Integer.toString((i + 1) % n)));
        }
        MappingStore mp = new MappingStore(t1, t2);
        mp.addMapping(t1, t2);
        for (int i = 0; i < n; i++)
            mp.addMapping(t1.getChild(i), t2.getChild((i - 1 + n) % n));

        EditScript actions = new ChawatheScriptGenerator().computeActions(mp);

        assertEquals(1, actions.size());
        Move move = (Move) actions.get(0);
        assertEquals("0", move.getNode().getLabel());
        assertEquals(n - 1, move.getPosition());
    }
}
