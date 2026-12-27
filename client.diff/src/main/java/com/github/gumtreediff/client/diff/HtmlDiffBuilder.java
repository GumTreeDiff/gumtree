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

package com.github.gumtreediff.client.diff;

import com.github.gumtreediff.actions.Diff;
import com.github.gumtreediff.actions.NodeChange;
import com.github.gumtreediff.utils.SequenceAlgorithms;
import com.github.gumtreediff.tree.Tree;

import java.io.*;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class HtmlDiffBuilder {

    private static final String SRC_MV_SPAN = "<span class=\"%s\" id=\"move-src-%d\">";
    private static final String DST_MV_SPAN = "<span class=\"%s\" id=\"move-dst-%d\">";
    private static final String ADD_DEL_SPAN = "<span class=\"%s\">";
    private static final String UPD_SPAN = "<span class=\"cupd\">";
    private static final String ID_SPAN = "<span class=\"marker\" id=\"mapping-%d\"></span>";
    private static final String END_SPAN = "</span>";

    private String srcDiff;

    private String dstDiff;

    private File fSrc;

    private File fDst;

    private Diff diff;

    public HtmlDiffBuilder(File fSrc, File fDst, Diff diff) {
        this.fSrc = fSrc;
        this.fDst = fDst;
        this.diff = diff;
    }

    public void produce() throws IOException {
        Map<Tree, Integer> mappingIds = new HashMap<>();

        int uId = 1;
        int mId = 1;

        TagIndex ltags = new TagIndex();
        for (NodeChange change : diff.srcChanges()) {
            Tree t = change.node();
            ltags.addStartTag(t.getPos(), String.format(ID_SPAN, uId++));
            if (change.kind() == NodeChange.Kind.DELETED) {
                ltags.addTags(t.getPos(), String.format(ADD_DEL_SPAN, "token del"), t.getEndPos(), END_SPAN);
                continue;
            }
            mappingIds.put(change.counterpart(), mId);
            ltags.addTags(t.getPos(), String.format(SRC_MV_SPAN, mappedClass(change), mId++),
                    t.getEndPos(), END_SPAN);
            if (change.kind() == NodeChange.Kind.UPDATED)
                for (int[] hunk : SequenceAlgorithms.hunks(t.getLabel(), change.counterpart().getLabel()))
                    ltags.addTags(t.getPos() + hunk[0], UPD_SPAN, t.getPos() + hunk[1], END_SPAN);
        }

        TagIndex rtags = new TagIndex();
        for (NodeChange change : diff.dstChanges()) {
            Tree t = change.node();
            rtags.addStartTag(t.getPos(), String.format(ID_SPAN, uId++));
            if (change.kind() == NodeChange.Kind.INSERTED) {
                rtags.addTags(t.getPos(), String.format(ADD_DEL_SPAN, "token add"), t.getEndPos(), END_SPAN);
                continue;
            }
            rtags.addTags(t.getPos(), String.format(DST_MV_SPAN, mappedClass(change), mappingIds.get(t)),
                    t.getEndPos(), END_SPAN);
            if (change.kind() == NodeChange.Kind.UPDATED)
                for (int[] hunk : SequenceAlgorithms.hunks(change.counterpart().getLabel(), t.getLabel()))
                    rtags.addTags(t.getPos() + hunk[2], UPD_SPAN, t.getPos() + hunk[3], END_SPAN);
        }

        StringWriter w1 = new StringWriter();
        BufferedReader r = Files.newBufferedReader(fSrc.toPath(), Charset.forName("UTF-8"));
        int cursor = 0;

        while (r.ready()) {
            char cr = (char) r.read();
            w1.append(ltags.getEndTags(cursor));
            w1.append(ltags.getStartTags(cursor));
            append(cr, w1);
            cursor++;
        }
        w1.append(ltags.getEndTags(cursor));
        r.close();
        srcDiff = w1.toString();

        StringWriter w2 = new StringWriter();
        r = Files.newBufferedReader(fDst.toPath(), Charset.forName("UTF-8"));
        cursor = 0;

        while (r.ready()) {
            char cr = (char) r.read();
            w2.append(rtags.getEndTags(cursor));
            w2.append(rtags.getStartTags(cursor));
            append(cr, w2);
            cursor++;
        }
        w2.append(rtags.getEndTags(cursor));
        r.close();

        dstDiff = w2.toString();
    }

    private static String mappedClass(NodeChange change) {
        return change.kind() == NodeChange.Kind.MOVED ? "token mv" : "token upd";
    }

    public String getSrcDiff() {
        return srcDiff;
    }

    public String getDstDiff() {
        return dstDiff;
    }

    private static void append(char cr, Writer w) throws IOException {
        if (cr == '<') w.append("&lt;");
        else if (cr == '>') w.append("&gt;");
        else if (cr == '&') w.append("&amp;");
        else w.append(cr);
    }

    private static class TagIndex {

        private Map<Integer, List<String>> startTags;

        private Map<Integer, List<String>> endTags;

        public TagIndex() {
            startTags = new HashMap<Integer, List<String>>();
            endTags = new HashMap<Integer, List<String>>();
        }

        public void addTags(int pos, String startTag, int endPos, String endTag) {
            addStartTag(pos, startTag);
            addEndTag(endPos, endTag);
        }

        public void addStartTag(int pos, String tag) {
            if (!startTags.containsKey(pos)) startTags.put(pos, new ArrayList<String>());
            startTags.get(pos).add(tag);
        }

        public void addEndTag(int pos, String tag) {
            if (!endTags.containsKey(pos)) endTags.put(pos, new ArrayList<String>());
            endTags.get(pos).add(tag);
        }

        public String getEndTags(int pos) {
            if (!endTags.containsKey(pos)) return "";
            StringBuilder b = new StringBuilder();
            for (String s: endTags.get(pos)) b.append(s);
            return b.toString();
        }

        public String getStartTags(int pos) {
            if (!startTags.containsKey(pos))
                return "";
            StringBuilder b = new StringBuilder();
            for (String s: startTags.get(pos))
                b.append(s);
            return b.toString();
        }

    }
}
