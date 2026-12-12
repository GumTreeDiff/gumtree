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
import com.github.gumtreediff.matchers.Matchers;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.ParseResult;
import picocli.CommandLine.ScopeType;
import picocli.CommandLine.Spec;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * The entry point of the GumTree command line, whose commands are the registered {@link Client}s.
 */
@Command(name = "gumtree", synopsisSubcommandLabel = "COMMAND",
        description = "Parse source files and compute the differences between their trees.",
        commandListHeading = "%nCommands:%n",
        footer = {"", "Run 'gumtree COMMAND --help' for the options of a command."})
public class Run implements Callable<Integer> {
    @Spec
    private CommandSpec spec;

    @Option(names = "-C", arity = "2", paramLabel = "<property> <value>", hideParamSyntax = true,
            scope = ScopeType.INHERIT, description = "Set a system property (repeatable).")
    private List<String> systemProperties = new ArrayList<>();

    @Option(names = {"-v", "--verbose"}, scope = ScopeType.INHERIT,
            description = "Print the configuration in use, and the stack trace of errors.")
    private boolean verbose;

    @Option(names = {"-h", "--help"}, usageHelp = true, scope = ScopeType.INHERIT,
            description = "Display this help and exit.")
    private boolean help;

    @Override
    public Integer call() {
        throw new ParameterException(spec.commandLine(), "Missing command.");
    }

    public static void initGenerators() {
        TreeGenerators.getInstance().discoverEntries();
    }

    public static void initMatchers() {
        Matchers.getInstance().discoverEntries();
    }

    public static void initClients() {
        Clients.getInstance().discoverEntries();
    }

    /**
     * Creates the GumTree command line, with a command per registered client.
     *
     * @return the command line, ready to execute arguments
     */
    public static CommandLine commandLine() {
        CommandLine cmd = new CommandLine(new Run());
        for (Clients.ClientEntry entry : Clients.getInstance().getClientEntries()) {
            Client client;
            try {
                client = entry.newClient();
            } catch (ReflectiveOperationException e) {
                System.err.printf("Cannot instantiate command '%s', ignoring it: %s%n", entry.id, e);
                continue;
            }
            CommandLine sub = new CommandLine(client);
            sub.getCommandSpec().usageMessage().description(entry.description);
            cmd.addSubcommand(entry.id, sub);
        }
        // Set once the commands are added, so that they get these settings too.
        cmd.setCaseInsensitiveEnumValuesAllowed(true);
        cmd.setExecutionStrategy(Run::execute);
        cmd.setExecutionExceptionHandler(Run::handleExecutionException);
        cmd.setParameterExceptionHandler(Run::handleParameterException);
        return cmd;
    }

    /**
     * Runs the command line, and returns its exit code: 0 on success, 1 when the command
     * fails, and 2 for invalid arguments.
     *
     * @param args the command line arguments
     * @return the exit code
     */
    public static int execute(String... args) {
        return commandLine().execute(args);
    }

    public static void main(String[] args) {
        int exitCode = execute(args);
        // On success, keep running the threads that a client may have started (webdiff's server
        // or swingdiff's window).
        if (exitCode != 0)
            System.exit(exitCode);
    }

    private static int execute(ParseResult parseResult) {
        boolean verbose = false;
        ParseResult last = parseResult;
        // The global options are accepted before and after the command.
        for (ParseResult result = parseResult; result != null; result = result.subcommand()) {
            List<String> properties = result.matchedOptionValue("-C", List.of());
            for (int i = 0; i + 1 < properties.size(); i += 2)
                System.setProperty(properties.get(i), properties.get(i + 1));
            verbose |= result.hasMatchedOption("-v");
            last = result;
        }
        if (last.commandSpec().userObject() instanceof Client client)
            client.setVerbose(verbose);
        return new CommandLine.RunLast().execute(parseResult);
    }

    private static int handleParameterException(ParameterException e, String[] args) {
        CommandLine cmd = e.getCommandLine();
        PrintWriter err = cmd.getErr();
        err.println(e.getMessage());
        if (!CommandLine.UnmatchedArgumentException.printSuggestions(e, err)) {
            // Without a command, show them all; for a command, point to its help.
            if (cmd.getParent() == null)
                cmd.usage(err);
            else
                err.printf("Run 'gumtree %s --help' for its usage.%n", cmd.getCommandName());
        }
        err.flush();
        return cmd.getCommandSpec().exitCodeOnInvalidInput();
    }

    private static int handleExecutionException(Exception e, CommandLine cmd, ParseResult parseResult) {
        boolean verbose = false;
        for (ParseResult result = parseResult; result != null; result = result.subcommand())
            verbose |= result.hasMatchedOption("-v");
        String message = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        cmd.getErr().printf("Error while running '%s': %s%n", cmd.getCommandName(), message);
        if (verbose)
            e.printStackTrace(cmd.getErr());
        else
            cmd.getErr().println("Run it again with -v to get the stack trace.");
        cmd.getErr().flush();
        return cmd.getCommandSpec().exitCodeOnExecutionException();
    }
}
