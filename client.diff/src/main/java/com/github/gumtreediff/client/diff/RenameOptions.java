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

package com.github.gumtreediff.client.diff;

import com.github.gumtreediff.io.DirectoryComparator;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.Spec;

import java.io.IOException;

/**
 * The options pairing the moved and renamed files of two folders, for the clients that compare
 * folders. They are added to a client with a picocli mixin.
 */
public final class RenameOptions {
    public static final int DEFAULT_THRESHOLD = 50;

    @Spec(Spec.Target.MIXEE)
    private CommandSpec spec;

    @Option(names = "--no-renames", description = "Do not pair moved or renamed files automatically.")
    private boolean noRenames;

    @Option(names = "--rename-threshold", paramLabel = "<percent>", description = "Minimum similarity, in "
            + "percents, of the edited files paired as renamed (default: ${DEFAULT-VALUE}).")
    private int renameThreshold = DEFAULT_THRESHOLD;

    /** Reports an invalid threshold as a usage error of the client. */
    public void validate() {
        if (renameThreshold < 1 || renameThreshold > 100)
            throw new ParameterException(spec.commandLine(), String.format(
                    "Invalid rename threshold: %d, expected a percentage between 1 and 100.", renameThreshold));
    }

    /** Compares two files or folders, and pairs the renamed files unless disabled. */
    public DirectoryComparator compare(String src, String dst) {
        DirectoryComparator comparator = new DirectoryComparator(src, dst);
        comparator.compare();
        if (!noRenames) {
            try {
                comparator.detectRenames(renameThreshold);
            }
            catch (IOException e) {
                System.err.println("Could not detect renamed files: " + e.getMessage());
            }
        }
        return comparator;
    }
}
