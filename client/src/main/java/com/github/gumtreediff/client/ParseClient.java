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

package com.github.gumtreediff.client;

import com.github.gumtreediff.gen.TreeGenerators;
import com.github.gumtreediff.io.TreeIoUtils;
import com.github.gumtreediff.tree.TreeContext;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Register(name = "parse", description = "Parse files and dump the resulting trees.")
public class ParseClient extends Client {
    @Option(names = "-f", paramLabel = "<format>",
            description = "Output format: ${COMPLETION-CANDIDATES} (default: ${DEFAULT-VALUE}). "
                    + "GumTree can read XML back, but not COMPACTXML, which has no positions.")
    OutputFormat format = OutputFormat.TEXT;

    @Option(names = "-o", paramLabel = "<path>", description = "Output file, or directory when parsing "
            + "several files, where each tree goes to the file name plus the format extension "
            + "(default: standard output).")
    Path output;

    @Option(names = "-g", paramLabel = "<generator>", description = "Id of the tree generator to use.")
    String generator;

    @Option(names = "-x", paramLabel = "<command>",
            description = "Command producing the tree, of the form COMMAND $FILE.")
    String command;

    @Parameters(arity = "1..*", paramLabel = "<file>", description = "The files to parse.")
    List<String> files;

    @Override
    protected void validate() {
        if (generator != null && TreeGenerators.getInstance().findById(generator) == null)
            throw usageError("Unknown tree generator %s (see 'gumtree list generators').",
                    TreeGenerators.getInstance().describeUnknownId(generator));
        for (String file : files)
            if (!Files.isRegularFile(Paths.get(file)))
                throw usageError("No such file: %s", file);
        if (output != null && files.size() > 1) {
            if (Files.exists(output) && !Files.isDirectory(output))
                throw usageError("The output must be a directory when parsing several files: %s", output);
            Map<String, String> outputs = new HashMap<>();
            for (String file : files) {
                String previous = outputs.put(outputName(file), file);
                if (previous != null)
                    throw usageError("Both %s and %s would be written to %s.",
                            previous, file, output.resolve(outputName(file)));
            }
        }
    }

    @Override
    public void run() throws Exception {
        if (output == null) {
            for (String file : files) {
                // Printed as a string: the serializers close the stream they write to.
                String tree = format.getSerializer(getTreeContext(file)).toString();
                System.out.print(tree);
                if (!tree.endsWith("\n"))
                    System.out.println();
            }
        }
        else if (files.size() == 1)
            format.getSerializer(getTreeContext(files.get(0))).writeTo(output.toFile());
        else {
            Files.createDirectories(output);
            for (String file : files)
                format.getSerializer(getTreeContext(file)).writeTo(output.resolve(outputName(file)).toFile());
        }
    }

    private String outputName(String file) {
        return Paths.get(file).getFileName() + "." + format.extension;
    }

    private TreeContext getTreeContext(String file) throws IOException {
        if (command == null)
            return TreeGenerators.getInstance().getTree(file, generator);
        else
            return TreeGenerators.getInstance().getTreeFromCommand(file, command);
    }

    enum OutputFormat {
        JSON("json") {
            @Override
            TreeIoUtils.TreeSerializer getSerializer(TreeContext ctx) {
                return TreeIoUtils.toJson(ctx);
            }
        },
        XML("xml") {
            @Override
            TreeIoUtils.TreeSerializer getSerializer(TreeContext ctx) {
                return TreeIoUtils.toXml(ctx);
            }
        },
        COMPACTXML("xml") {
            @Override
            TreeIoUtils.TreeSerializer getSerializer(TreeContext ctx) {
                return TreeIoUtils.toCompactXml(ctx);
            }
        },
        DOT("dot") {
            @Override
            TreeIoUtils.TreeSerializer getSerializer(TreeContext ctx) {
                return TreeIoUtils.toDot(ctx);
            }
        },
        LISP("lisp") {
            @Override
            TreeIoUtils.TreeSerializer getSerializer(TreeContext ctx) {
                return TreeIoUtils.toLisp(ctx);
            }
        },
        TEXT("txt") {
            @Override
            TreeIoUtils.TreeSerializer getSerializer(TreeContext ctx) {
                return TreeIoUtils.toText(ctx);
            }
        };

        final String extension;

        OutputFormat(String extension) {
            this.extension = extension;
        }

        abstract TreeIoUtils.TreeSerializer getSerializer(TreeContext ctx);
    }
}
