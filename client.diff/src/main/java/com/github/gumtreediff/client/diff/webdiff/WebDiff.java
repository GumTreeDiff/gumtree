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
import com.github.gumtreediff.client.Register;
import com.github.gumtreediff.client.diff.AbstractDiffClient;
import com.github.gumtreediff.gen.TreeGenerators;
import com.github.gumtreediff.utils.Registry;
import com.github.gumtreediff.io.DirectoryComparator;
import com.github.gumtreediff.utils.Pair;
import com.github.gumtreediff.matchers.Matchers;
import com.github.gumtreediff.client.diff.webdiff.WebServer.Response;

import j2html.tags.DomContent;
import picocli.CommandLine.Option;

import java.io.File;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

@Register(description = "Web diff client", priority = Registry.Priority.HIGH)
public class WebDiff extends AbstractDiffClient {
    public static final int DEFAULT_PORT = 4567;
    public static final int DEFAULT_RENAME_THRESHOLD = 50;
    private static final Pattern SETTINGS_RETURN_PATH =
            Pattern.compile("^/(tree-diff/\\d+|edit-script/\\d+)$");

    private volatile String selectedMatcherId;
    private volatile String selectedGeneratorId;

    @Option(names = "--port", paramLabel = "<port>", description = "Server port (default: ${DEFAULT-VALUE}).")
    int port = DEFAULT_PORT;

    @Option(names = "--no-renames", description = "Do not pair moved or renamed files automatically.")
    boolean noRenames;

    @Option(names = "--rename-threshold", paramLabel = "<percent>", description = "Minimum similarity, in "
            + "percents, of the edited files paired as renamed (default: ${DEFAULT-VALUE}).")
    int renameThreshold = DEFAULT_RENAME_THRESHOLD;

    @Override
    protected void validate() {
        super.validate();
        if (port < 1 || port > 65535)
            throw usageError("Invalid port number: %d.", port);
        if (renameThreshold < 1 || renameThreshold > 100)
            throw usageError("Invalid rename threshold: %d, expected a percentage between 1 and 100.",
                    renameThreshold);
    }

    @Override
    public void run() throws IOException {
        selectedMatcherId = matcherId;
        selectedGeneratorId = command == null ? treeGeneratorId : null;
        DirectoryComparator comparator = new DirectoryComparator(srcPath, dstPath);
        comparator.compare();
        if (!noRenames) {
            try {
                comparator.detectRenames(renameThreshold);
            }
            catch (IOException e) {
                System.err.println("Could not detect renamed files: " + e.getMessage());
            }
        }
        createServer(comparator).start(port);
        System.out.println(String.format("Starting server: %s:%d.", "http://127.0.0.1", port));
    }

    /**
     * Creates the server of the webdiff pages, not started yet.
     *
     * @param comparator the compared files or folders
     * @return the server
     */
    public WebServer createServer(final DirectoryComparator comparator) {
        WebServer server = new WebServer("/web");
        server.get("/", request ->
                Response.redirect(comparator.isDirMode() ? "/list" : "/tree-diff/0"));
        server.get("/list", request -> Response.html(Page.render(DirectoryDiffView.build(comparator))));
        server.get("/tree-diff/:id", request -> {
            int id = Integer.parseInt(request.pathParam("id"));
            Pair<File, File> pair = comparator.getModifiedFiles().get(id);
            String srcPath = displayPath(comparator.getSrc(), pair.first);
            String dstPath = displayPath(comparator.getDst(), pair.second);
            String matcherId = selectedMatcherId;
            String generatorId = selectedGeneratorId;
            Diff diff = getWebDiff(pair.first.getAbsolutePath(), pair.second.getAbsolutePath(),
                    matcherId, generatorId);
            return Response.html(Page.render(TreeDiffView.build(pair.first, pair.second, srcPath, dstPath,
                    diff, id, matcherId, generatorId,
                    FileNavigation.build(comparator, pair.second, "tree-diff"))));
        });
        server.get("/text-diff/:id", request -> {
            int id = Integer.parseInt(request.pathParam("id"));
            Pair<File, File> pair = comparator.getModifiedFiles().get(id);
            String srcPath = displayPath(comparator.getSrc(), pair.first);
            String dstPath = displayPath(comparator.getDst(), pair.second);
            // The text diff is a choice only for the files that have other views.
            String view = FileNavigation.hasTree(pair) ? "text-diff"
                    : FileNavigation.chosenView(request.param("view"));
            return Response.html(Page.render(TextDiffView.build(pair.first, pair.second, srcPath, dstPath, id,
                    FileNavigation.build(comparator, pair.second, view))));
        });
        server.get("/edit-script/:id", request -> {
            int id = Integer.parseInt(request.pathParam("id"));
            Pair<File, File> pair = comparator.getModifiedFiles().get(id);
            String srcPath = displayPath(comparator.getSrc(), pair.first);
            String dstPath = displayPath(comparator.getDst(), pair.second);
            String matcherId = selectedMatcherId;
            String generatorId = selectedGeneratorId;
            Diff diff = getWebDiff(pair.first.getAbsolutePath(), pair.second.getAbsolutePath(),
                    matcherId, generatorId);
            return Response.html(Page.render(EditScriptView.build(pair.first, pair.second, srcPath, dstPath,
                    diff, matcherId, generatorId, id,
                    FileNavigation.build(comparator, pair.second, "edit-script"))));
        });
        server.get("/left/:id", request -> {
            int id = Integer.parseInt(request.pathParam("id"));
            return Response.text(readFile(comparator.getModifiedFiles().get(id).first));
        });
        server.get("/right/:id", request -> {
            int id = Integer.parseInt(request.pathParam("id"));
            return Response.text(readFile(comparator.getModifiedFiles().get(id).second));
        });
        server.get("/view/:side", request -> {
            String side = request.pathParam("side");
            File file = deletedOrAddedFile(comparator, side, request.param("path"));
            if (file == null)
                return Response.error(404, "Unknown file.");
            String query = "?path=" + URLEncoder.encode(request.param("path"), StandardCharsets.UTF_8);
            return Response.html(Page.render(TextDiffView.buildSingle(file, singleHeader(comparator, side, file),
                    side, "/file/" + side + query,
                    FileNavigation.build(comparator, file, FileNavigation.chosenView(request.param("view"))))));
        });
        server.get("/image/:side", request -> {
            String side = request.pathParam("side");
            File file = deletedOrAddedFile(comparator, side, request.param("path"));
            if (file == null)
                return Response.error(404, "Unknown file.");
            String query = "?path=" + URLEncoder.encode(request.param("path"), StandardCharsets.UTF_8);
            return Response.html(Page.render(ImageView.buildSingle(file, singleHeader(comparator, side, file),
                    "/raw/" + side + query,
                    FileNavigation.build(comparator, file, FileNavigation.chosenView(request.param("view"))))));
        });
        server.get("/image-diff/:id", request -> {
            int id = Integer.parseInt(request.pathParam("id"));
            Pair<File, File> pair = comparator.getModifiedFiles().get(id);
            return Response.html(Page.render(ImageView.build(pair.first, pair.second,
                    displayPath(comparator.getSrc(), pair.first), displayPath(comparator.getDst(), pair.second),
                    "/raw/left/" + id, "/raw/right/" + id,
                    FileNavigation.build(comparator, pair.second,
                            FileNavigation.chosenView(request.param("view"))))));
        });
        server.get("/file/:side", request -> {
            File file = deletedOrAddedFile(comparator, request.pathParam("side"), request.param("path"));
            if (file == null)
                return Response.error(404, "Unknown file.");
            return Response.text(readFile(file));
        });
        // Files as they are, for images and other binary files, which the browser shows or downloads.
        server.get("/raw/left/:id", request ->
                rawFile(comparator.getModifiedFiles().get(Integer.parseInt(request.pathParam("id"))).first));
        server.get("/raw/right/:id", request ->
                rawFile(comparator.getModifiedFiles().get(Integer.parseInt(request.pathParam("id"))).second));
        server.get("/raw/:side", request -> {
            File file = deletedOrAddedFile(comparator, request.pathParam("side"), request.param("path"));
            if (file == null)
                return Response.error(404, "Unknown file.");
            return rawFile(file);
        });
        server.post("/pair-files", request -> {
            File srcFile = new File(comparator.getSrc().toFile(), request.param("src"));
            File dstFile = new File(comparator.getDst().toFile(), request.param("dst"));
            comparator.pairFiles(srcFile, dstFile);
            return Response.redirect("/list");
        });
        server.post("/unpair-files", request -> {
            comparator.unpairFiles(Integer.parseInt(request.param("id")));
            return Response.redirect("/list");
        });
        server.post("/settings", request -> {
            String returnTo = request.param("returnTo");
            if (returnTo == null || !SETTINGS_RETURN_PATH.matcher(returnTo).matches())
                return Response.error(400, "Invalid return path.");

            boolean reset = request.param("reset") != null;
            String matcherId = reset ? null : emptyToNull(request.param("matcher"));
            if (matcherId != null && Matchers.getInstance().findById(matcherId) == null)
                return Response.error(400, "Unknown matcher: " + matcherId);

            String generatorId = reset ? null : emptyToNull(request.param("generator"));
            if (generatorId != null && TreeGenerators.getInstance().findById(generatorId) == null)
                return Response.error(400, "Unknown tree generator: " + generatorId);

            selectedMatcherId = matcherId;
            selectedGeneratorId = generatorId;
            return Response.redirect(returnTo);
        });
        server.get("/quit", request -> {
            System.exit(0);
            return Response.text("");
        });
        return server;
    }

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
    private static Response rawFile(File file) throws IOException {
        String type = Files.probeContentType(file.toPath());
        return Response.bytes(type != null ? type : "application/octet-stream", Files.readAllBytes(file.toPath()))
                .header("Content-Disposition", "inline; filename=\"" + file.getName().replace("\"", "") + "\"")
                // The browser must not guess another type, like HTML, from the content.
                .header("X-Content-Type-Options", "nosniff");
    }

    /** The former path of a moved file, given its new one, or null if it is not a moved file. */
    private static File movedFrom(DirectoryComparator comparator, File file) {
        return comparator.getMovedFiles().stream().filter(pair -> pair.second.equals(file))
                .map(pair -> pair.first).findFirst().orElse(null);
    }

    /** Path of a compared file relative to its compared folder, or its name when files are compared directly. */
    static String displayPath(Path root, File file) {
        String path = root.toAbsolutePath().relativize(file.toPath().toAbsolutePath()).toString();
        return path.isEmpty() ? file.getName() : path;
    }

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    private Diff getWebDiff(String src, String dst, String matcherId, String generatorId) throws IOException {
        if (generatorId != null)
            return Diff.compute(src, dst, generatorId, matcherId, properties);
        if (command != null)
            return Diff.computeWithCommand(src, dst, command, matcherId, properties);
        return Diff.compute(src, dst, null, matcherId, properties);
    }

    private static String readFile(File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), Charset.defaultCharset());
    }
}
