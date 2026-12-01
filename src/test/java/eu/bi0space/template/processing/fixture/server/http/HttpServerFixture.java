/*
 * Copyright (c) 2024 Fraunhofer IOSB, eine rechtlich nicht selbstaendige
 * Einrichtung der Fraunhofer-Gesellschaft zur Foerderung der angewandten
 * Forschung e.V.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package eu.bi0space.template.processing.fixture.server.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import org.junit.rules.ExternalResource;


/**
 * Generic HTTP service stub
 */
public class HttpServerFixture extends ExternalResource {

    private final Map<Route, Response> responses = new ConcurrentHashMap<>();

    private HttpServer server;
    private ExecutorService executor;

    @Override
    protected void before() throws IOException {
        configureEndpoints();

        server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        executor = Executors.newVirtualThreadPerTaskExecutor();
        server.setExecutor(executor);
        server.createContext("/", this::handle);
        server.start();
    }


    /**
     * Registers endpoints before the server starts.
     * Override this method in specialized fixtures.
     */
    protected void configureEndpoints() {
        // No default endpoints.
    }


    @Override
    protected void after() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        responses.clear();
    }


    public URI baseUri() {
        if (server == null) {
            throw new IllegalStateException("Fixture is not running");
        }
        return URI.create(
                "http://127.0.0.1:" + server.getAddress().getPort() + "/");
    }


    public URI uri(String path) {
        return baseUri().resolve(path);
    }


    public HttpServerFixture stub(
                                  String method,
                                  String path,
                                  int status,
                                  String contentType,
                                  String body) {

        return stub(method, path, status,
                Map.of("Content-Type", contentType), body);
    }


    public HttpServerFixture stub(
                                  String method,
                                  String path,
                                  Map<String, String> queryParams,
                                  int status,
                                  String contentType,
                                  String body) {

        if (!path.startsWith("/") || path.contains("?") || path.contains("#")) {
            throw new IllegalArgumentException(
                    "Use an absolute path without query or fragment");
        }

        responses.put(
                new Route(
                        method.toUpperCase(Locale.ROOT),
                        path,
                        Map.copyOf(queryParams)),
                new Response(
                        status,
                        Map.of("Content-Type", contentType),
                        body));

        return this;
    }


    public HttpServerFixture stub(
                                  String method,
                                  String path,
                                  int status,
                                  Map<String, String> headers,
                                  String body) {

        if (!path.startsWith("/") || path.contains("?") || path.contains("#")) {
            throw new IllegalArgumentException(
                    "Use an absolute path without query or fragment");
        }

        responses.put(
                new Route(method.toUpperCase(Locale.ROOT), path),
                new Response(status, Map.copyOf(headers), body));
        return this;
    }


    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath();

            Map<String, String> query = parseQuery(exchange.getRequestURI().getRawQuery());

            Response response = responses.get(new Route(method, path, query));

            if (response == null) {
                response = responses.getOrDefault(
                        new Route(method, path),
                        new Response(
                                404,
                                Map.of("Content-Type", "text/plain; charset=utf-8"),
                                "Not found"));
            }

            response.headers().forEach(
                    (name, value) -> exchange.getResponseHeaders().set(name, value));

            byte[] bytes = response.body().getBytes(StandardCharsets.UTF_8);
            boolean noBody = "HEAD".equals(exchange.getRequestMethod())
                    || response.status() < 200
                    || response.status() == 204
                    || response.status() == 205
                    || response.status() == 304
                    || bytes.length == 0;

            exchange.sendResponseHeaders(
                    response.status(), noBody ? -1 : bytes.length);

            if (!noBody) {
                exchange.getResponseBody().write(bytes);
            }
        }
    }


    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> result = new HashMap<>();

        if (rawQuery == null || rawQuery.isEmpty()) {
            return result;
        }

        for (String parameter: rawQuery.split("&")) {
            if (parameter.isEmpty()) {
                continue;
            }

            String[] parts = parameter.split("=", 2);
            String name = URLDecoder.decode(
                    parts[0], StandardCharsets.UTF_8);
            String value = parts.length == 2
                    ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
                    : "";

            result.computeIfAbsent(name, ignored -> value);
        }

        return result;
    }


    private record Route(
            String method,
            String path,
            Map<String, String> query) {

        private Route(String method, String path) {
            this(method, path, null);
        }

        private Route {
            if (query != null) {
                query = query.entrySet().stream()
                        .collect(Collectors.toUnmodifiableMap(
                                Map.Entry::getKey,
                                Map.Entry::getValue));
            }
        }
    }


    private record Response(
                            int status,
                            Map<String, String> headers,
                            String body) {}
}
