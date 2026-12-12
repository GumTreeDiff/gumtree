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

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.BindException;
import java.net.InetSocketAddress;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A small HTTP server for webdiff, on top of the JDK's {@code com.sun.net.httpserver}: it
 * routes requests by method and path, where a path segment written {@code :name} is a
 * parameter, and serves the files of a classpath folder for the GET requests no route takes.
 */
public final class WebServer {
    /** Answers a request. */
    @FunctionalInterface
    public interface Handler {
        Response handle(Request request) throws Exception;
    }

    /**
     * A request: its path parameters, and its parameters from the query string and the
     * form-encoded body, the query string first when both have one.
     */
    public static final class Request {
        private final Map<String, String> pathParams;
        private final Map<String, String> params;

        Request(Map<String, String> pathParams, Map<String, String> params) {
            this.pathParams = pathParams;
            this.params = params;
        }

        /** The path parameter of the given name (without its colon). */
        public String pathParam(String name) {
            return pathParams.get(name);
        }

        /** The query or form parameter of the given name, or null. */
        public String param(String name) {
            return params.get(name);
        }
    }

    /** A response: status, content type, extra headers and body. */
    public static final class Response {
        private final int status;
        private final String contentType;
        private final byte[] body;
        private final Map<String, String> headers = new LinkedHashMap<>();

        private Response(int status, String contentType, byte[] body) {
            this.status = status;
            this.contentType = contentType;
            this.body = body;
        }

        public static Response html(String html) {
            return new Response(200, "text/html; charset=utf-8", html.getBytes(StandardCharsets.UTF_8));
        }

        public static Response text(String text) {
            return new Response(200, "text/plain; charset=utf-8", text.getBytes(StandardCharsets.UTF_8));
        }

        public static Response bytes(String contentType, byte[] body) {
            return new Response(200, contentType, body);
        }

        /** An error, with a plain text message. */
        public static Response error(int status, String message) {
            return new Response(status, "text/plain; charset=utf-8", message.getBytes(StandardCharsets.UTF_8));
        }

        /** A redirection to the given location (302 Found, so that a POST is followed by a GET). */
        public static Response redirect(String location) {
            return new Response(302, null, new byte[0]).header("Location", location);
        }

        public Response header(String name, String value) {
            headers.put(name, value);
            return this;
        }
    }

    private record Route(String method, String[] segments, Handler handler) {}

    private final List<Route> routes = new ArrayList<>();
    private final String staticFolder;
    private HttpServer server;
    private ExecutorService executor;

    /**
     * Creates a server.
     *
     * @param staticFolder the classpath folder of the static files, like {@code /web}
     */
    public WebServer(String staticFolder) {
        this.staticFolder = staticFolder.endsWith("/")
                ? staticFolder.substring(0, staticFolder.length() - 1) : staticFolder;
    }

    public WebServer get(String path, Handler handler) {
        routes.add(new Route("GET", segments(path), handler));
        return this;
    }

    public WebServer post(String path, Handler handler) {
        routes.add(new Route("POST", segments(path), handler));
        return this;
    }

    /**
     * Starts listening on all the interfaces (so that webdiff works from a container).
     *
     * @param port the port, or 0 for any free one
     * @throws IOException if the server cannot listen on the port
     */
    public void start(int port) throws IOException {
        try {
            server = HttpServer.create(new InetSocketAddress(port), 0);
        }
        catch (BindException e) {
            throw new BindException("Could not listen on port " + port + ": " + e.getMessage());
        }
        executor = Executors.newVirtualThreadPerTaskExecutor();
        server.setExecutor(executor);
        server.createContext("/", this::serve);
        server.start();
    }

    /** The port the server listens on. */
    public int port() {
        return server.getAddress().getPort();
    }

    public void stop() {
        server.stop(0);
        executor.shutdownNow();
    }

    private void serve(HttpExchange exchange) throws IOException {
        try (exchange) {
            Response response;
            try {
                response = respond(exchange);
            }
            catch (NumberFormatException | IndexOutOfBoundsException e) {
                // A file id that is not a number or not one of the compared files.
                response = Response.error(404, "Not found.");
            }
            catch (Exception e) {
                e.printStackTrace();
                response = Response.error(500, "Internal server error.");
            }
            send(exchange, response);
        }
    }

    private Response respond(HttpExchange exchange) throws Exception {
        String method = exchange.getRequestMethod();
        String[] path = segments(exchange.getRequestURI().getPath());
        for (Route route : routes) {
            if (!route.method.equals(method))
                continue;
            Map<String, String> pathParams = match(route.segments, path);
            if (pathParams != null)
                return route.handler.handle(new Request(pathParams, params(exchange)));
        }
        if (method.equals("GET")) {
            Response file = staticFile(path);
            if (file != null)
                return file;
        }
        return Response.error(404, "Not found.");
    }

    private static Map<String, String> match(String[] pattern, String[] path) {
        if (pattern.length != path.length)
            return null;
        Map<String, String> params = new HashMap<>();
        for (int i = 0; i < pattern.length; i++) {
            if (pattern[i].startsWith(":"))
                params.put(pattern[i].substring(1), path[i]);
            else if (!pattern[i].equals(path[i]))
                return null;
        }
        return params;
    }

    private static Map<String, String> params(HttpExchange exchange) throws IOException {
        Map<String, String> params = new HashMap<>();
        parseForm(exchange.getRequestURI().getRawQuery(), params);
        String type = exchange.getRequestHeaders().getFirst("Content-Type");
        if (type != null && type.startsWith("application/x-www-form-urlencoded")) {
            try (InputStream body = exchange.getRequestBody()) {
                parseForm(new String(body.readAllBytes(), StandardCharsets.UTF_8), params);
            }
        }
        return params;
    }

    private static void parseForm(String form, Map<String, String> params) {
        if (form == null || form.isEmpty())
            return;
        for (String pair : form.split("&")) {
            int equals = pair.indexOf('=');
            String name = equals < 0 ? pair : pair.substring(0, equals);
            String value = equals < 0 ? "" : pair.substring(equals + 1);
            params.putIfAbsent(URLDecoder.decode(name, StandardCharsets.UTF_8),
                    URLDecoder.decode(value, StandardCharsets.UTF_8));
        }
    }

    /** The static file at the given path, or null if there is none. */
    private Response staticFile(String[] path) throws IOException, URISyntaxException {
        if (path.length == 0)
            return null;
        for (String segment : path) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..") || segment.contains("\\"))
                return null;
        }
        String name = String.join("/", path);
        URL url = WebServer.class.getResource(staticFolder + "/" + name);
        if (url == null)
            return null;
        // Opening a folder of the classpath would list its content.
        if (url.getProtocol().equals("file") && !Files.isRegularFile(Path.of(url.toURI())))
            return null;
        URLConnection connection = url.openConnection();
        if (connection instanceof java.net.JarURLConnection jar && jar.getJarEntry().isDirectory())
            return null;
        try (InputStream in = connection.getInputStream()) {
            return Response.bytes(contentType(path[path.length - 1]), in.readAllBytes());
        }
    }

    private static String contentType(String fileName) {
        String extension = fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase();
        return switch (extension) {
            case "html" -> "text/html; charset=utf-8";
            case "js", "mjs" -> "text/javascript; charset=utf-8";
            case "css" -> "text/css; charset=utf-8";
            case "json", "map" -> "application/json; charset=utf-8";
            case "svg" -> "image/svg+xml";
            case "png" -> "image/png";
            case "ttf" -> "font/ttf";
            case "woff" -> "font/woff";
            case "woff2" -> "font/woff2";
            case "txt" -> "text/plain; charset=utf-8";
            default -> "application/octet-stream";
        };
    }

    private static void send(HttpExchange exchange, Response response) throws IOException {
        if (response.contentType != null)
            exchange.getResponseHeaders().set("Content-Type", response.contentType);
        response.headers.forEach((name, value) -> exchange.getResponseHeaders().set(name, value));
        boolean empty = response.body.length == 0 || exchange.getRequestMethod().equals("HEAD");
        exchange.sendResponseHeaders(response.status, empty ? -1 : response.body.length);
        if (!empty) {
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(response.body);
            }
        }
    }

    private static String[] segments(String path) {
        String trimmed = path.startsWith("/") ? path.substring(1) : path;
        return trimmed.isEmpty() ? new String[0] : trimmed.split("/", -1);
    }
}
