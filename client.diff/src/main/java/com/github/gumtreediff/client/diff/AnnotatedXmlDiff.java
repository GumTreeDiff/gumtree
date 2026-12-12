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
import com.github.gumtreediff.utils.Registry;
import com.github.gumtreediff.io.TreeIoUtils;
import com.github.gumtreediff.client.Register;
import picocli.CommandLine.Option;

@Register(name = "axmldiff", description = "Dump annotated xml tree",
        priority = Registry.Priority.LOW)
public class AnnotatedXmlDiff extends AbstractDiffClient {
    @Option(names = "--src", description = "Dump the source tree (default).")
    boolean dumpSrc;

    @Option(names = "--dst", description = "Dump the destination tree.")
    boolean dumpDst;

    @Override
    protected void validate() {
        super.validate();
        if (dumpSrc && dumpDst)
            throw usageError("Options --src and --dst are mutually exclusive.");
    }

    @Override
    public void run() throws Exception {
        Diff diff = getDiff();
        TreeIoUtils.toAnnotatedXml(!dumpDst
                            ? diff.src
                            : diff.dst, !dumpDst, diff.mappings
        ).writeTo(System.out);
    }
}
