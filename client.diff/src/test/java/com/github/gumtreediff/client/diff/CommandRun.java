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

import com.github.gumtreediff.client.Run;
import picocli.CommandLine;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;

/**
 * Runs the GumTree command line and captures what it prints.
 */
public final class CommandRun {
    public final int exitCode;
    public final String out;
    public final String err;

    private CommandRun(int exitCode, String out, String err) {
        this.exitCode = exitCode;
        this.out = out;
        this.err = err;
    }

    public static synchronized CommandRun of(String... args) {
        CommandLine cmd = Run.commandLine();
        StringWriter cmdOut = new StringWriter();
        StringWriter cmdErr = new StringWriter();
        cmd.setOut(new PrintWriter(cmdOut, true));
        cmd.setErr(new PrintWriter(cmdErr, true));
        PrintStream stdout = System.out;
        ByteArrayOutputStream clientOut = new ByteArrayOutputStream();
        System.setOut(new PrintStream(clientOut, true, StandardCharsets.UTF_8));
        try {
            int exitCode = cmd.execute(args);
            return new CommandRun(exitCode, cmdOut + clientOut.toString(StandardCharsets.UTF_8), cmdErr.toString());
        } finally {
            System.setOut(stdout);
        }
    }

    @Override
    public String toString() {
        return String.format("exit code %d%nout: %s%nerr: %s", exitCode, out, err);
    }
}
