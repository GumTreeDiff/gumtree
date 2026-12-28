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
import com.github.gumtreediff.client.Client;
import com.github.gumtreediff.gen.TreeGenerators;
import com.github.gumtreediff.matchers.ConfigurationOptions;
import com.github.gumtreediff.matchers.GumtreeProperties;
import com.github.gumtreediff.matchers.Matchers;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A client computing the diff between a source and a destination, with the options common to
 * all the diff clients.
 */
public abstract class AbstractDiffClient extends Client {
    @Option(names = "-m", paramLabel = "<matcher>",
            description = "Id of the matcher to use (see 'gumtree list matchers').")
    protected String matcherId;

    @Option(names = "-g", paramLabel = "<generator>",
            description = "Id of the tree generator to use (see 'gumtree list generators').")
    protected String treeGeneratorId;

    @Option(names = "-x", paramLabel = "<command>",
            description = "Command producing the trees, of the form COMMAND $FILE.")
    protected String command;

    @Option(names = "-M", arity = "2", paramLabel = "<property> <value>", hideParamSyntax = true,
            description = "Set a matcher property (repeatable, see 'gumtree list properties').")
    private List<String> matcherProperties = new ArrayList<>();

    @Parameters(index = "0", paramLabel = "<src>", description = "The source file or directory.")
    protected String srcPath;

    @Parameters(index = "1", paramLabel = "<dst>", description = "The destination file or directory.")
    protected String dstPath;

    /** The matcher properties set with {@code -M}. */
    protected final GumtreeProperties properties = new GumtreeProperties();

    @Override
    protected void validate() {
        for (int i = 0; i + 1 < matcherProperties.size(); i += 2)
            properties.put(configurationOption(matcherProperties.get(i)), matcherProperties.get(i + 1));

        if (matcherId != null && Matchers.getInstance().findById(matcherId) == null)
            throw usageError("Unknown matcher %s (see 'gumtree list matchers').",
                    Matchers.getInstance().describeUnknownId(matcherId));

        if (treeGeneratorId != null && TreeGenerators.getInstance().findById(treeGeneratorId) == null)
            throw usageError("Unknown tree generator %s (see 'gumtree list generators').",
                    TreeGenerators.getInstance().describeUnknownId(treeGeneratorId));

        if (!Files.exists(Paths.get(srcPath)))
            throw usageError("No such file or directory: %s", srcPath);

        if (!Files.exists(Paths.get(dstPath)))
            throw usageError("No such file or directory: %s", dstPath);
    }

    private ConfigurationOptions configurationOption(String name) {
        try {
            return ConfigurationOptions.valueOf(name);
        } catch (IllegalArgumentException e) {
            throw usageError("Unknown matcher property '%s', expected one of %s.",
                    name, Arrays.toString(ConfigurationOptions.values()));
        }
    }

    public Diff getDiff() throws IOException {
        return getDiff(srcPath, dstPath);
    }

    public Diff getDiff(String src, String dst) throws IOException {
        return getDiff(src, dst, matcherId);
    }

    protected Diff getDiff(String src, String dst, String matcherId) throws IOException {
        if (command == null)
            return Diff.compute(src, dst, treeGeneratorId, matcherId, properties);
        else
            return Diff.computeWithCommand(src, dst, command, matcherId, properties);
    }
}
