/*
 * Copyright (c) 2014ff Thomas Feuster
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * 1. Redistributions of source code must retain the above copyright
 *    notice, this list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright
 *    notice, this list of conditions and the following disclaimer in the
 *    documentation and/or other materials provided with the distribution.
 * 3. The name of the author may not be used to endorse or promote products
 *    derived from this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE AUTHOR ``AS IS'' AND ANY EXPRESS OR
 * IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES
 * OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED.
 * IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR ANY DIRECT, INDIRECT,
 * INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT
 * NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE,
 * DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY
 * THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF
 * THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package tf.gpx.edit.viewer;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * The search for points of interest with Overpass (plan 3d) - against a local server, no network.
 *
 * @author thomas
 */
public class TestOverpassSearch {
    private static final String QUERY = "[out:json];node(around:500.0,47.26,11.39)[amenity=cafe];out;";

    private HttpServer server;
    private final AtomicReference<String> contentType = new AtomicReference<>();
    private final AtomicReference<String> userAgent = new AtomicReference<>();
    private final AtomicReference<String> body = new AtomicReference<>();

    // a server answering every request with this status, content type and text
    private OverpassSearch serve(final int status, final String type, final String answer) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/interpreter", exchange -> {
            contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            userAgent.set(exchange.getRequestHeaders().getFirst("User-Agent"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            final byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", type);
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        return new OverpassSearch("http://127.0.0.1:" + server.getAddress().getPort() + "/api/interpreter",
                HttpClient.newHttpClient());
    }

    @AfterEach
    public void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    public void sendsFormAndUserAgent() throws IOException {
        serve(200, "application/json", "{\"elements\": []}").search(QUERY);
        Assertions.assertTrue(contentType.get().startsWith("application/x-www-form-urlencoded"), contentType.get());
        Assertions.assertEquals("data=" + URLEncoder.encode(QUERY, StandardCharsets.UTF_8), body.get());
        // the Java default user agent is banned by overpass-api.de
        Assertions.assertTrue(userAgent.get().startsWith("GPXEditor"), userAgent.get());
    }

    @Test
    public void returnsJson() throws IOException {
        final String json = "{\"elements\": [{\"type\": \"node\", \"id\": 1, \"lat\": 47.26, \"lon\": 11.39}]}";
        Assertions.assertEquals(json, serve(200, "application/json", json).search(QUERY));
    }

    @Test
    public void overpassErrorShowsMessage() throws IOException {
        final IOException tooMany = Assertions.assertThrows(IOException.class,
                () -> serve(429, "text/plain", "rate limited").search(QUERY));
        Assertions.assertTrue(tooMany.getMessage().contains("429"), tooMany.getMessage());
        stopServer();

        final IOException timeout = Assertions.assertThrows(IOException.class,
                () -> serve(200, "application/json", "{\"elements\": [], \"remark\": \"runtime error: Query timed out\"}").search(QUERY));
        Assertions.assertTrue(timeout.getMessage().contains("Query timed out"), timeout.getMessage());
        stopServer();

        // an instance without database answers 200 with an HTML page
        final IOException html = Assertions.assertThrows(IOException.class,
                () -> serve(200, "text/html; charset=utf-8", "<html><body><p><strong style=\"color:#FF0000\">Error</strong>:"
                        + " runtime error: open64: 2 No such file or directory </p></body></html>").search(QUERY));
        Assertions.assertTrue(html.getMessage().contains("runtime error: open64"), html.getMessage());
    }

    @Test
    public void notJsonShowsMessage() throws IOException {
        // review of plan 3d: a proxy or maintenance page with 200 went to the map, JSON.parse failed there unseen
        final IOException page = Assertions.assertThrows(IOException.class,
                () -> serve(200, "text/html", "<html><body><h1>Down for maintenance</h1></body></html>").search(QUERY));
        Assertions.assertTrue(page.getMessage().contains("Down for maintenance"), page.getMessage());
    }

    @Test
    public void remarkTagInResultKept() throws IOException {
        // "remark" is an OSM key too - only the remark of the answer itself is an Overpass error
        final String json = "{\"elements\": [{\"type\": \"node\", \"id\": 1, \"tags\": {\"remark\": \"survey error 5 m\"}}]}";
        Assertions.assertEquals(json, serve(200, "application/json", json).search(QUERY));
    }

    @Test
    public void unreachableServer() throws IOException {
        final OverpassSearch search = serve(200, "application/json", "{}");
        stopServer();
        server = null;
        final IOException unreachable = Assertions.assertThrows(IOException.class, () -> search.search(QUERY));
        // manual check of plan 3d: the message was "null" (ConnectException has none)
        Assertions.assertTrue(unreachable.getMessage().contains("can't be reached")
                && unreachable.getMessage().contains("127.0.0.1"), unreachable.getMessage());
    }

    @Test
    public void slowServerShowsMessage() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/interpreter", exchange -> {
            try {
                Thread.sleep(2000);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });
        server.start();
        final OverpassSearch search = new OverpassSearch("http://127.0.0.1:" + server.getAddress().getPort() + "/api/interpreter",
                HttpClient.newHttpClient(), Duration.ofMillis(200));
        final IOException slow = Assertions.assertThrows(IOException.class, () -> search.search(QUERY));
        Assertions.assertTrue(slow.getMessage().contains("didn't answer within"), slow.getMessage());
    }

    @Test
    public void nextServerAskedAfterFailures() throws IOException {
        // 22.12.2026: the only server didn't answer - the public ones fail often, but rarely all at once
        final String json = "{\"elements\": []}";
        final AtomicInteger asked = new AtomicInteger();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/bad", exchange -> {
            asked.incrementAndGet();
            exchange.sendResponseHeaders(502, -1);
            exchange.close();
        });
        server.createContext("/good", exchange -> {
            asked.incrementAndGet();
            exchange.sendResponseHeaders(200, json.length());
            exchange.getResponseBody().write(json.getBytes(StandardCharsets.UTF_8));
            exchange.close();
        });
        server.start();
        final String base = "http://127.0.0.1:" + server.getAddress().getPort();
        final HttpClient client = HttpClient.newHttpClient();
        final Duration timeout = Duration.ofSeconds(5);
        Assertions.assertEquals(json, OverpassSearch.searchFirst(List.of(base + "/bad", base + "/good", base + "/bad"), client, timeout, QUERY));
        Assertions.assertEquals(2, asked.get());

        // all fail: the message names each of them
        final IOException none = Assertions.assertThrows(IOException.class,
                () -> OverpassSearch.searchFirst(List.of(base + "/bad", "https://overpass example"), client, timeout, QUERY));
        Assertions.assertTrue(none.getMessage().contains("HTTP 502") && none.getMessage().contains("not a valid URL"), none.getMessage());
    }

    @Test
    public void brokenOffAnswerReadable() throws IOException {
        // manual check of plan 3d: "chunked transfer encoding, state: READING_LENGTH"
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/interpreter", exchange -> {
            // announces more than it sends
            exchange.sendResponseHeaders(200, 1000);
            exchange.getResponseBody().write("{\"elements\": [".getBytes(StandardCharsets.UTF_8));
            exchange.getResponseBody().flush();
            exchange.close();
        });
        server.start();
        final String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/api/interpreter";
        final IOException broken = Assertions.assertThrows(IOException.class,
                () -> new OverpassSearch(url, HttpClient.newHttpClient()).search(QUERY));
        Assertions.assertEquals("Overpass server 127.0.0.1 broke off its answer", broken.getMessage());

        // asked twice, the same message only once
        final IOException twice = Assertions.assertThrows(IOException.class,
                () -> OverpassSearch.searchFirst(List.of(url, url), HttpClient.newHttpClient(), Duration.ofSeconds(5), QUERY));
        Assertions.assertEquals(2, twice.getMessage().split("broke off its answer", -1).length, twice.getMessage());
    }

    @Test
    public void regionalServerOnlyInItsRegion() {
        // it has no data elsewhere: the user would see "nothing found" instead of the results of another server
        final String europe = "https://ovp.dresel.systems/api/interpreter";
        final List<String> servers = OverpassSearch.publicServers(47.71, 11.75);
        Assertions.assertEquals(europe, servers.get(0));
        // 22.12.2026: broke off for some seconds and answered again - asked a second time after the others
        Assertions.assertEquals(europe, servers.get(servers.size() - 1));
        Assertions.assertTrue(servers.size() > 2, servers.toString());
        Assertions.assertFalse(OverpassSearch.publicServers(40.71, -74.0).contains(europe));
        Assertions.assertFalse(OverpassSearch.publicServers(36.8, 10.18).contains(europe));
        Assertions.assertFalse(OverpassSearch.publicServers(40.71, -74.0).isEmpty());
    }

    @Test
    public void ownServerOnlyIfSetByUser() {
        Assertions.assertEquals(Optional.empty(), OverpassSearch.ownServer(null));
        Assertions.assertEquals(Optional.empty(), OverpassSearch.ownServer(" "));
        // the first default of plan 3d, stored with the preferences - dead
        Assertions.assertEquals(Optional.empty(), OverpassSearch.ownServer("https://overpass.openstreetmap.fr/api/interpreter"));
        Assertions.assertEquals(Optional.of("https://overpass.open"), OverpassSearch.ownServer(" https://overpass.open "));
        // asked alone, its message reaches the user
        final IOException own = Assertions.assertThrows(IOException.class,
                () -> OverpassSearch.search("https://overpass example", HttpClient.newHttpClient(), QUERY, 47.26, 11.39));
        Assertions.assertTrue(own.getMessage().contains("not a valid URL"), own.getMessage());
    }

    @Test
    public void invalidUrlShowsMessage() {
        final IOException invalid = Assertions.assertThrows(IOException.class,
                () -> new OverpassSearch("https://overpass example", HttpClient.newHttpClient()).search(QUERY));
        Assertions.assertTrue(invalid.getMessage().contains("not a valid URL"), invalid.getMessage());
    }
}