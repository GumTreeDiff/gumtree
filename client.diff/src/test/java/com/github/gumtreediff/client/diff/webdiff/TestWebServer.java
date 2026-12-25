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

import com.github.gumtreediff.io.DirectoryComparator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TestWebServer {
    @TempDir
    Path dir;

    private WebServer server;
    private final HttpClient client = HttpClient.newHttpClient();

    @BeforeEach
    void startServer() throws IOException {
        Path src = Files.createDirectories(dir.resolve("src"));
        Path dst = Files.createDirectories(dir.resolve("dst"));
        Files.writeString(src.resolve("a.json"), "{\"a\": 1}");
        Files.writeString(dst.resolve("a.json"), "{\"a\": 1, \"b\": [2]}");
        Files.writeString(src.resolve("old.json"), "{\"deleted\": true}");
        Files.writeString(dst.resolve("new.json"), "{\"added\": \"é\"}");
        DirectoryComparator comparator = new DirectoryComparator(src.toString(), dst.toString());
        comparator.compare();
        server = new WebDiff().createServer(comparator);
        server.start(0);
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    private HttpResponse<String> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(uri(path)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> postForm(String path, String form) throws Exception {
        return client.send(HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + server.port() + path);
    }

    @Test
    void redirectsRootToFileList() throws Exception {
        HttpResponse<String> response = get("/");
        assertEquals(302, response.statusCode());
        assertEquals("/list", response.headers().firstValue("Location").orElseThrow());
    }

    @Test
    void servesPages() throws Exception {
        for (String path : new String[] {"/list", "/code-diff/0", "/tree-diff/0", "/text-diff/0"}) {
            HttpResponse<String> response = get(path);
            assertEquals(200, response.statusCode(), path);
            assertThat(path, response.headers().firstValue("Content-Type").orElseThrow(), startsWith("text/html"));
            assertThat(path, response.body(), containsString("<html"));
        }
    }

    @Test
    void linksTheViewsOfAFile() throws Exception {
        for (String view : new String[] {"code-diff", "tree-diff", "text-diff"}) {
            String page = get("/" + view + "/0").body();
            for (String other : new String[] {"code-diff", "tree-diff", "text-diff"})
                assertThat(page, containsString("href=\"/" + other + "/0\""));
            assertThat(page, containsString("aria-current=\"page\""));
        }
        assertThat(get("/view/deleted?path=old.json").body(), not(containsString("aria-current")));
    }

    @Test
    void escapesLabelsInTreeData() throws Exception {
        Files.writeString(dir.resolve("dst").resolve("a.json"), "{\"a\": \"</script>\"}");
        String page = get("/tree-diff/0").body();
        assertThat(page, containsString("\\u003c/script\\u003e"));
    }

    @Test
    void linksToPreviousAndNextFiles() throws Exception {
        for (String view : new String[] {"code-diff", "text-diff", "tree-diff"}) {
            String modified = get("/" + view + "/0").body();
            assertThat(modified, containsString("1 / 3"));
            String chosen = view.equals("code-diff") ? "" : "&amp;view=" + view;
            assertThat(modified, containsString(
                    "id=\"next-file\" href=\"/view/deleted?path=old.json" + chosen + "\""));
            assertThat(modified, not(containsString("id=\"previous-file\"")));
        }
        String added = "href=\"/view/added?path=new.json\"";
        String middle = get("/view/deleted?path=old.json").body();
        assertThat(middle, containsString("id=\"previous-file\" href=\"/code-diff/0\""));
        assertThat(middle, containsString("id=\"next-file\" " + added));
        String deleted = "href=\"/view/deleted?path=old.json\"";
        String last = get("/view/added?path=new.json").body();
        assertThat(last, containsString("id=\"previous-file\" " + deleted));
        assertThat(last, not(containsString("id=\"next-file\"")));
    }

    @Test
    void keepsTheViewInNextFile() throws Exception {
        for (String name : new String[] {"b.json", "c.txt", "d.json"}) {
            Files.writeString(dir.resolve("src").resolve(name), "[1]");
            Files.writeString(dir.resolve("dst").resolve(name), "[2]");
        }
        server.stop();
        DirectoryComparator comparator = new DirectoryComparator(dir.resolve("src").toString(),
                dir.resolve("dst").toString());
        comparator.compare();
        server = new WebDiff().createServer(comparator);
        server.start(0);
        for (String view : new String[] {"code-diff", "text-diff", "tree-diff"})
            assertThat(get("/" + view + "/0").body(),
                    containsString("id=\"next-file\" href=\"/" + view + "/1\""));
        // No tree for a text file.
        assertThat(get("/code-diff/1").body(), containsString("id=\"next-file\" href=\"/text-diff/2\""));
        assertThat(get("/text-diff/2").body(), containsString("id=\"next-file\" href=\"/code-diff/3\""));
        // The chosen view is used again after the files that do not have it.
        for (String view : new String[] {"text-diff", "tree-diff"}) {
            assertThat(get("/" + view + "/1").body(),
                    containsString("id=\"next-file\" href=\"/text-diff/2?view=" + view + "\""));
            assertThat(get("/text-diff/2?view=" + view).body(),
                    containsString("id=\"next-file\" href=\"/" + view + "/3\""));
            assertThat(get("/view/deleted?path=old.json&view=" + view).body(),
                    containsString("id=\"previous-file\" href=\"/" + view + "/3\""));
        }
        assertThat(get("/text-diff/2?view=unknown").body(),
                containsString("id=\"next-file\" href=\"/code-diff/3\""));
    }

    @Test
    void servesFileContents() throws Exception {
        HttpResponse<String> left = get("/left/0");
        assertEquals(200, left.statusCode());
        assertEquals("{\"a\": 1}", left.body());
        assertEquals("{\"a\": 1, \"b\": [2]}", get("/right/0").body());
        HttpResponse<String> added = get("/file/added?path=new.json");
        assertEquals("{\"added\": \"é\"}", added.body());
        assertThat(added.headers().firstValue("Content-Type").orElseThrow(), startsWith("text/plain"));
        assertEquals(404, get("/file/added?path=a.json").statusCode());
    }

    @Test
    void servesRawFilesWithoutSniffing() throws Exception {
        HttpResponse<String> response = get("/raw/deleted?path=old.json");
        assertEquals(200, response.statusCode());
        assertEquals("nosniff", response.headers().firstValue("X-Content-Type-Options").orElseThrow());
        assertThat(response.headers().firstValue("Content-Disposition").orElseThrow(),
                containsString("old.json"));
    }

    @Test
    void servesStaticFiles() throws Exception {
        HttpResponse<String> response = get("/dist/page.js");
        assertEquals(200, response.statusCode());
        assertThat(response.headers().firstValue("Content-Type").orElseThrow(), startsWith("text/javascript"));
        assertEquals("image/svg+xml", get("/dist/logo.svg").headers().firstValue("Content-Type").orElseThrow());
        assertEquals(404, get("/dist/").statusCode());
        assertEquals(404, get("/dist").statusCode());
        assertEquals(404, get("/dist/missing.js").statusCode());
        assertEquals(404, get("/dist/%2e%2e/dist/page.js").statusCode());
    }

    @Test
    void answersNotFoundForUnknownFiles() throws Exception {
        assertEquals(404, get("/code-diff/42").statusCode());
        assertEquals(404, get("/code-diff/abc").statusCode());
        assertEquals(404, get("/nowhere").statusCode());
    }

    @Test
    void readsSettingsFromFormBody() throws Exception {
        HttpResponse<String> response = postForm("/settings", "returnTo=%2Ftree-diff%2F0&matcher=gumtree-simple");
        assertEquals(302, response.statusCode());
        assertEquals("/tree-diff/0", response.headers().firstValue("Location").orElseThrow());
        assertEquals(400, postForm("/settings", "returnTo=%2Fquit").statusCode());
        HttpResponse<String> unknown = postForm("/settings", "returnTo=%2Ftree-diff%2F0&matcher=nope");
        assertEquals(400, unknown.statusCode());
        assertThat(unknown.body(), containsString("Unknown matcher: nope"));
    }

    @Test
    void pairsFilesFromQueryString() throws Exception {
        HttpResponse<String> response = postForm("/pair-files?src=old.json&dst=new.json", "");
        assertEquals(302, response.statusCode());
        assertEquals(200, get("/left/1").statusCode());
        assertEquals(302, postForm("/unpair-files?id=1", "").statusCode());
        assertEquals(404, get("/left/1").statusCode());
    }
}
