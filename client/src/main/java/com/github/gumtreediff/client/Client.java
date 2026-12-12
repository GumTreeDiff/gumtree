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

import org.atteo.classindex.IndexSubclasses;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.ArgSpec;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Model.OptionSpec;
import picocli.CommandLine.Model.PositionalParamSpec;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.Spec;

import java.io.PrintStream;
import java.util.Arrays;
import java.util.concurrent.Callable;

/**
 * A command of the GumTree command line, registered with {@link Register} and run by {@link Run}.
 *
 * <p>A client has a public no-argument constructor and declares its options and parameters
 * as fields annotated with picocli's {@code @Option} and {@code @Parameters}. Once the
 * command line is parsed, {@link #validate()} checks the values, then {@link #run()} runs
 * the client.
 */
@IndexSubclasses
@Command
public abstract class Client implements Callable<Integer> {
    @Spec
    protected CommandSpec spec;

    private boolean verbose;

    /**
     * Checks the parsed options and parameters before the client runs, and derives the
     * values that depend on several of them. Invalid input is reported by throwing
     * {@link #usageError(String, Object...)}, which shows the message and the client's usage.
     */
    protected void validate() {}

    /**
     * Runs the client, once the command line is parsed and validated.
     *
     * @throws Exception if the client fails
     */
    public abstract void run() throws Exception;

    @Override
    public final Integer call() throws Exception {
        validate();
        if (verbose)
            printConfiguration(System.out);
        run();
        return 0;
    }

    /**
     * Creates the exception reporting invalid command line input.
     *
     * @param format the message, a {@link String#format(String, Object...)} format
     * @param args the arguments of the format
     * @return the exception to throw
     */
    protected ParameterException usageError(String format, Object... args) {
        return new ParameterException(spec.commandLine(), String.format(format, args));
    }

    /**
     * Tells whether the verbose mode ({@code -v}) is on.
     *
     * @return true in verbose mode
     */
    protected boolean isVerbose() {
        return verbose;
    }

    void setVerbose(boolean verbose) {
        this.verbose = verbose;
    }

    private void printConfiguration(PrintStream out) {
        out.printf("Working directory: %s%n", System.getProperty("user.dir"));
        for (OptionSpec option : spec.options())
            if (!option.inherited() && !option.usageHelp() && !option.versionHelp())
                out.printf("%s: %s%n", option.longestName(), valueOf(option));
        for (PositionalParamSpec parameter : spec.positionalParameters())
            out.printf("%s: %s%n", parameter.paramLabel(), valueOf(parameter));
    }

    private static String valueOf(ArgSpec arg) {
        Object value = arg.getValue();
        return value instanceof Object[] array ? Arrays.toString(array) : String.valueOf(value);
    }
}
