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

package com.github.gumtreediff.client.diff.webdiff;

import com.github.gumtreediff.actions.Diff;
import com.github.gumtreediff.client.Option;
import com.github.gumtreediff.client.Register;
import com.github.gumtreediff.client.diff.AbstractDiffClient;
import com.github.gumtreediff.gen.TreeGenerators;
import com.github.gumtreediff.utils.Registry;
import com.github.gumtreediff.io.DirectoryComparator;
import com.github.gumtreediff.utils.Pair;
import com.github.gumtreediff.matchers.Matchers;

import j2html.tags.DomContent;
import spark.Spark;

import java.io.File;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Pattern;

import static spark.Spark.*;

@Register(description = "Web diff client", options = WebDiff.WebDiffOptions.class, priority = Registry.Priority.HIGH)
public class WebDiff extends AbstractDiffClient<WebDiff.WebDiffOptions> {
    private static final Pattern SETTINGS_RETURN_PATH =
            Pattern.compile("^/(tree-diff/\\d+|edit-script/\\d+)$");

    private volatile String selectedMatcherId;
    private volatile String selectedGeneratorId;

    public WebDiff(String[] args) {
        super(args);
        selectedMatcherId = opts.matcherId;
        selectedGeneratorId = opts.command == null ? opts.treeGeneratorId : null;
    }

    public static class WebDiffOptions extends AbstractDiffClient.DiffOptions {
        public static final int DEFAULT_PORT = 4567;
        public static final int DEFAULT_RENAME_THRESHOLD = 50;
        public int port = DEFAULT_PORT;
        /** Minimum similarity, in percents, of the renamed files paired automatically; -1 disables it. */
        public int renameThreshold = DEFAULT_RENAME_THRESHOLD;

        @Override
        public Option[] values() {
            return Option.Context.addValue(super.values(),
                    new Option("--port", String.format("Set server port (default to %d).", DEFAULT_PORT), 1) {
                        @Override
                        protected void process(String name, String[] args) {
                            int p = Integer.parseInt(args[0]);
                            if (p > 0)
                                port = p;
                            else
                                System.err.printf("Invalid port number (%s), using %d.\n", args[0], port);
                        }
                    },
                    new Option("--no-renames", "Do not pair moved or renamed files automatically.", 0) {
                        @Override
                        protected void process(String name, String[] args) {
                            renameThreshold = -1;
                        }
                    },
                    new Option("--rename-threshold", String.format("Minimum similarity, in percents, of the "
                            + "edited files paired as renamed (default to %d).", DEFAULT_RENAME_THRESHOLD), 1) {
                        @Override
                        protected void process(String name, String[] args) {
                            int threshold = Integer.parseInt(args[0]);
                            if (threshold >= 1 && threshold <= 100)
                                renameThreshold = threshold;
                            else
                                System.err.printf("Invalid rename threshold (%s), using %d.\n", args[0],
                                        renameThreshold);
                        }
                    }
            );
        }
    }

    @Override
    protected WebDiffOptions newOptions() {
        return new WebDiffOptions();
    }

    @Override
    public void run() {
        DirectoryComparator comparator = new DirectoryComparator(opts.srcPath, opts.dstPath);
        comparator.compare();
        if (opts.renameThreshold > 0) {
            try {
                comparator.detectRenames(opts.renameThreshold);
            }
            catch (IOException e) {
                System.err.println("Could not detect renamed files: " + e.getMessage());
            }
        }
        configureSpark(comparator, opts.port);
        Spark.awaitInitialization();
        System.out.println(String.format("Starting server: %s:%d.", "http://127.0.0.1", opts.port));
    }

    public void configureSpark(final DirectoryComparator comparator, int port) {
        port(port);
        staticFiles.location("/web/");
        get("/", (request, response) -> {
            if (comparator.isDirMode())
                response.redirect("/list");
            else
                response.redirect("/tree-diff/0");
            return "";
        });
        get("/list", (request, response) -> {
            return Page.render(DirectoryDiffView.build(comparator));
        });
        get("/tree-diff/:id", (request, response) -> {
            int id = Integer.parseInt(request.params(":id"));
            Pair<File, File> pair = comparator.getModifiedFiles().get(id);
            String srcPath = displayPath(comparator.getSrc(), pair.first);
            String dstPath = displayPath(comparator.getDst(), pair.second);
            String matcherId = selectedMatcherId;
            String generatorId = selectedGeneratorId;
            Diff diff = getWebDiff(pair.first.getAbsolutePath(), pair.second.getAbsolutePath(),
                    matcherId, generatorId);
            return Page.render(TreeDiffView.build(pair.first, pair.second, srcPath, dstPath,
                    diff, id, matcherId, generatorId));
        });
        get("/text-diff/:id", (request, response) -> {
            int id = Integer.parseInt(request.params(":id"));
            Pair<File, File> pair = comparator.getModifiedFiles().get(id);
            String srcPath = displayPath(comparator.getSrc(), pair.first);
            String dstPath = displayPath(comparator.getDst(), pair.second);
            return Page.render(TextDiffView.build(pair.first, pair.second, srcPath, dstPath, id));
        });
        get("/edit-script/:id", (request, response) -> {
            int id = Integer.parseInt(request.params(":id"));
            Pair<File, File> pair = comparator.getModifiedFiles().get(id);
            String srcPath = displayPath(comparator.getSrc(), pair.first);
            String dstPath = displayPath(comparator.getDst(), pair.second);
            String matcherId = selectedMatcherId;
            String generatorId = selectedGeneratorId;
            Diff diff = getWebDiff(pair.first.getAbsolutePath(), pair.second.getAbsolutePath(),
                    matcherId, generatorId);
            return Page.render(EditScriptView.build(pair.first, pair.second, srcPath, dstPath,
                    diff, matcherId, generatorId, id));
        });
        get("/left/:id", (request, response) -> {
            int id = Integer.parseInt(request.params(":id"));
            Pair<File, File> pair = comparator.getModifiedFiles().get(id);
            return readFile(pair.first.getAbsolutePath(), Charset.defaultCharset());
        });
        get("/right/:id", (request, response) -> {
            int id = Integer.parseInt(request.params(":id"));
            Pair<File, File> pair = comparator.getModifiedFiles().get(id);
            return readFile(pair.second.getAbsolutePath(), Charset.defaultCharset());
        });
        get("/view/:side", (request, response) -> {
            String side = request.params(":side");
            File file = deletedOrAddedFile(comparator, side, request.queryParams("path"));
            if (file == null) {
                response.status(404);
                return "Unknown file.";
            }
            String query = "?path=" + URLEncoder.encode(request.queryParams("path"), StandardCharsets.UTF_8);
            return Page.render(TextDiffView.buildSingle(file, singleHeader(comparator, side, file), side,
                    "/file/" + side + query));
        });
        get("/image/:side", (request, response) -> {
            String side = request.params(":side");
            File file = deletedOrAddedFile(comparator, side, request.queryParams("path"));
            if (file == null) {
                response.status(404);
                return "Unknown file.";
            }
            String query = "?path=" + URLEncoder.encode(request.queryParams("path"), StandardCharsets.UTF_8);
            return Page.render(ImageView.buildSingle(file, singleHeader(comparator, side, file),
                    "/raw/" + side + query));
        });
        get("/image-diff/:id", (request, response) -> {
            int id = Integer.parseInt(request.params(":id"));
            Pair<File, File> pair = comparator.getModifiedFiles().get(id);
            return Page.render(ImageView.build(pair.first, pair.second,
                    displayPath(comparator.getSrc(), pair.first), displayPath(comparator.getDst(), pair.second),
                    "/raw/left/" + id, "/raw/right/" + id));
        });
        get("/file/:side", (request, response) -> {
            File file = deletedOrAddedFile(comparator, request.params(":side"), request.queryParams("path"));
            if (file == null) {
                response.status(404);
                return "Unknown file.";
            }
            return readFile(file.getAbsolutePath(), Charset.defaultCharset());
        });
        // Files as they are, for images and other binary files, which the browser shows or downloads.
        get("/raw/left/:id", (request, response) ->
                rawFile(comparator.getModifiedFiles().get(Integer.parseInt(request.params(":id"))).first, response));
        get("/raw/right/:id", (request, response) ->
                rawFile(comparator.getModifiedFiles().get(Integer.parseInt(request.params(":id"))).second, response));
        get("/raw/:side", (request, response) -> {
            File file = deletedOrAddedFile(comparator, request.params(":side"), request.queryParams("path"));
            if (file == null) {
                response.status(404);
                return "Unknown file.";
            }
            return rawFile(file, response);
        });
        post("/pair-files", (request, response) -> {
            String srcPath = request.queryParams("src");
            String dstPath = request.queryParams("dst");
            File srcFile = new File(comparator.getSrc().toFile(), srcPath);
            File dstFile = new File(comparator.getDst().toFile(), dstPath);
            comparator.pairFiles(srcFile, dstFile);
            response.redirect("/list");
            return "";
        });
        post("/unpair-files", (request, response) -> {
            int id = Integer.parseInt(request.queryParams("id"));
            comparator.unpairFiles(id);
            response.redirect("/list");
            return "";
        });
        post("/settings", (request, response) -> {
            String returnTo = request.queryParams("returnTo");
            if (returnTo == null || !SETTINGS_RETURN_PATH.matcher(returnTo).matches()) {
                response.status(400);
                return "Invalid return path.";
            }

            boolean reset = request.queryParams("reset") != null;
            String matcherId = reset ? null : emptyToNull(request.queryParams("matcher"));
            if (matcherId != null && Matchers.getInstance().findById(matcherId) == null) {
                response.status(400);
                return "Unknown matcher: " + matcherId;
            }

            String generatorId = reset ? null : emptyToNull(request.queryParams("generator"));
            if (generatorId != null && TreeGenerators.getInstance().findById(generatorId) == null) {
                response.status(400);
                return "Unknown tree generator: " + generatorId;
            }

            selectedMatcherId = matcherId;
            selectedGeneratorId = generatorId;
            response.redirect(returnTo);
            return "";
        });
        get("/quit", (request, response) -> {
            System.exit(0);
            return "";
        });
    }

    /** Path of a compared file relative to its compared folder, or its name when files are compared directly. */
    /**
     * The deleted (side "deleted"), added (side "added") or moved (side "moved", its new path) file
     * at the given path, relative to its folder, or null if there is none: only the files of these
     * lists can be read.
     */
    private static File deletedOrAddedFile(DirectoryComparator comparator, String side, String relPath) {
        if (relPath == null)
            return null;
        if (side.equals("deleted")) {
            File file = new File(comparator.getSrc().toFile(), relPath);
            return comparator.getDeletedFiles().contains(file) ? file : null;
        }
        if (side.equals("added")) {
            File file = new File(comparator.getDst().toFile(), relPath);
            return comparator.getAddedFiles().contains(file) ? file : null;
        }
        if (side.equals("moved")) {
            File file = new File(comparator.getDst().toFile(), relPath);
            return movedFrom(comparator, file) != null ? file : null;
        }
        return null;
    }

    /** Header of a page showing a single deleted, added or moved file. */
    private static DomContent singleHeader(DirectoryComparator comparator, String side, File file) {
        if (side.equals("moved")) {
            File src = movedFrom(comparator, file);
            return Page.paneHeader("Moved", displayPath(comparator.getSrc(), src),
                    displayPath(comparator.getDst(), file), src, file);
        }
        Path root = side.equals("deleted") ? comparator.getSrc() : comparator.getDst();
        return Page.paneHeader(side.equals("deleted") ? "Deleted" : "Added", displayPath(root, file), file);
    }

    /**
     * A file as it is, with its media type, shown by the browser when it can (images, PDF)
     * and downloaded otherwise.
     */
    private static byte[] rawFile(File file, spark.Response response) throws IOException {
        String type = Files.probeContentType(file.toPath());
        response.type(type != null ? type : "application/octet-stream");
        response.header("Content-Disposition", "inline; filename=\"" + file.getName().replace("\"", "") + "\"");
        // The browser must not guess another type, like HTML, from the content.
        response.header("X-Content-Type-Options", "nosniff");
        return Files.readAllBytes(file.toPath());
    }

    /** The former path of a moved file, given its new one, or null if it is not a moved file. */
    private static File movedFrom(DirectoryComparator comparator, File file) {
        return comparator.getMovedFiles().stream().filter(pair -> pair.second.equals(file))
                .map(pair -> pair.first).findFirst().orElse(null);
    }

    private static String displayPath(Path root, File file) {
        String path = root.toAbsolutePath().relativize(file.toPath().toAbsolutePath()).toString();
        return path.isEmpty() ? file.getName() : path;
    }

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    private Diff getWebDiff(String src, String dst, String matcherId, String generatorId) throws IOException {
        if (generatorId != null)
            return Diff.compute(src, dst, generatorId, matcherId, opts.properties);
        if (opts.command != null)
            return Diff.computeWithCommand(src, dst, opts.command, matcherId, opts.properties);
        return Diff.compute(src, dst, null, matcherId, opts.properties);
    }

    private static String readFile(String path, Charset encoding)  throws IOException {
        byte[] encoded = Files.readAllBytes(Paths.get(path));
        return new String(encoded, encoding);
    }
}
