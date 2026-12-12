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
import com.github.gumtreediff.actions.EditScript;
import com.github.gumtreediff.client.Register;
import com.github.gumtreediff.io.ActionsIoUtils;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.tree.TreeContext;
import picocli.CommandLine.Option;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

@Register(name = "textdiff", description = "Dump actions in a textual format.")
public class TextDiff extends AbstractDiffClient {
    @Option(names = "-f", paramLabel = "<format>", description = "Output format: ${COMPLETION-CANDIDATES} "
            + "(default: from the extension of the output file, .json or .xml, else TEXT).")
    OutputFormat format;

    @Option(names = "-o", paramLabel = "<file>", description = "Output file (default: standard output).")
    String output;

    @Override
    protected void validate() {
        super.validate();
        if (!Files.isRegularFile(Paths.get(srcPath)))
            throw usageError("Source must be a file: %s", srcPath);
        if (!Files.isRegularFile(Paths.get(dstPath)))
            throw usageError("Destination must be a file: %s", dstPath);

        if (format == null) {
            format = OutputFormat.TEXT;
            if (output != null) {
                if (output.endsWith(".json"))
                    format = OutputFormat.JSON;
                else if (output.endsWith(".xml"))
                    format = OutputFormat.XML;
            }
        }
    }

    @Override
    public void run() throws Exception {
        Diff diff = getDiff();
        ActionsIoUtils.ActionSerializer serializer = format.getSerializer(
                diff.src, diff.editScript, diff.mappings);
        if (output == null)
            serializer.writeTo(System.out);
        else
            serializer.writeTo(output);
    }

    enum OutputFormat {
        TEXT {
            @Override
            ActionsIoUtils.ActionSerializer getSerializer(TreeContext sctx, EditScript actions, MappingStore mappings)
                    throws IOException {
                return ActionsIoUtils.toText(sctx, actions, mappings);
            }
        },
        XML {
            @Override
            ActionsIoUtils.ActionSerializer getSerializer(TreeContext sctx, EditScript actions, MappingStore mappings)
                    throws IOException {
                return ActionsIoUtils.toXml(sctx, actions, mappings);
            }
        },
        JSON {
            @Override
            ActionsIoUtils.ActionSerializer getSerializer(TreeContext sctx, EditScript actions, MappingStore mappings)
                    throws IOException {
                return ActionsIoUtils.toJson(sctx, actions, mappings);
            }
        };

        abstract ActionsIoUtils.ActionSerializer getSerializer(TreeContext sctx, EditScript actions,
                                                               MappingStore mappings) throws IOException;
    }
}
