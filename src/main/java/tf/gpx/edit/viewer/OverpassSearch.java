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

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.net.ssl.SSLException;

/**
 * Search for points of interest with an Overpass instance (plan 3d): the query as form, an own user agent (overpass-api.de
 * bans Java's default one), problems as IOException with a message for the user.
 *
 * @author thomas
 */
public final class OverpassSearch {
    /** User agent of the requests - Overpass instances want to know who asks. */
    static final String USER_AGENT = "GPXEditor (+https://github.com/ThomasDaheim/GPXEditor)";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    // with other servers left to ask, a hanging one is given up earlier
    private static final Duration TIMEOUT_NEXT = Duration.ofSeconds(10);
    // Public servers, asked one after the other as long as the user has not set an own one - each of them fails now and then:
    // on 22.12.2026 overpass.openstreetmap.fr was dead and overpass-api.de overloaded.
    // Data of Europe only: no results elsewhere, so only asked for points in Europe
    private static final String SERVER_EUROPE = "https://ovp.dresel.systems/api/interpreter";
    private static final List<String> SERVERS_WORLD = List.of(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.private.coffee/api/interpreter");
    // default stored by the first builds of plan 3d, dead - not a choice of the user
    private static final String RETIRED_SERVER = "https://overpass.openstreetmap.fr/api/interpreter";
    private static final ObjectMapper JSON = new ObjectMapper();
    // error of an HTML answer, e.g. of an instance without database
    private static final Pattern HTML_ERROR = Pattern.compile("Error</strong>:\\s*([^<]*)");
    private static final int MAX_MESSAGE = 200;
    // too many requests, bad gateway, unavailable, gateway timeout - the servers send a long text for developers with them
    private static final Set<Integer> OVERLOADED = Set.of(429, 502, 503, 504);

    private final String endpoint;
    private final HttpClient client;
    private final Duration timeout;

    /**
     * @param endpoint URL of the interpreter, e.g. "https://overpass-api.de/api/interpreter" - checked by
     *        search(), an invalid one gives its message there
     * @param client client for the requests
     */
    public OverpassSearch(final String endpoint, final HttpClient client) {
        this(endpoint, client, TIMEOUT);
    }

    // with another timeout - for tests
    OverpassSearch(final String endpoint, final HttpClient client, final Duration timeout) {
        this.endpoint = Objects.requireNonNull(endpoint).trim();
        this.client = Objects.requireNonNull(client);
        this.timeout = Objects.requireNonNull(timeout);
    }

    /**
     * @param preference server as stored in the preferences, may be {@code null}
     * @return the server the user has set, empty if GPXEditor is to choose one
     */
    public static Optional<String> ownServer(final String preference) {
        return Optional.ofNullable(preference).map(String::trim).filter(url -> !url.isEmpty() && !RETIRED_SERVER.equals(url));
    }

    /**
     * @param latitude latitude of the point to search at
     * @param longitude longitude of the point to search at
     * @return the public servers with data for this point, in the order to ask them
     */
    static List<String> publicServers(final double latitude, final double longitude) {
        // a box surely inside the data of Europe - without its edges, they get the worldwide servers
        final boolean europe = latitude >= 37.5 && latitude <= 71.5 && longitude >= -10.0 && longitude <= 27.0;
        if (!europe) {
            return SERVERS_WORLD;
        }
        // it breaks off for some seconds now and then: once more after the others
        return Stream.of(List.of(SERVER_EUROPE), SERVERS_WORLD, List.of(SERVER_EUROPE)).flatMap(List::stream).toList();
    }

    /**
     * Asks the server the user has set - only this one, it may be chosen on purpose. Without one the public servers are
     * asked one after the other until one answers.
     *
     * @param preference server as stored in the preferences, may be {@code null}
     * @param client client for the requests
     * @param overpassQuery query in Overpass QL
     * @param latitude latitude of the point to search at, chooses the public servers
     * @param longitude longitude of the point to search at, chooses the public servers
     * @return the answer of the first server that has one (JSON)
     * @throws IOException if no server has an answer - the message tells the user what happened with each of them
     */
    public static String search(final String preference, final HttpClient client, final String overpassQuery,
            final double latitude, final double longitude) throws IOException {
        final Optional<String> ownServer = ownServer(preference);
        if (ownServer.isPresent()) {
            return new OverpassSearch(ownServer.get(), client).search(overpassQuery);
        }
        return searchFirst(publicServers(latitude, longitude), client, TIMEOUT_NEXT, overpassQuery);
    }

    // the answer of the first server that has one
    static String searchFirst(final List<String> servers, final HttpClient client, final Duration timeout,
            final String overpassQuery) throws IOException {
        final IOException failed = new IOException("No Overpass server has an answer");
        for (String server : servers) {
            try {
                return new OverpassSearch(server, client, timeout).search(overpassQuery);
            } catch (IOException ex) {
                failed.addSuppressed(ex);
                if (Thread.currentThread().isInterrupted()) {
                    break;
                }
            }
        }
        throw new IOException(failed.getMessage() + ":\n" + Arrays.stream(failed.getSuppressed())
                .map(ex -> "- " + ex.getMessage()).distinct().collect(Collectors.joining("\n")), failed);
    }

    /**
     * @param overpassQuery query in Overpass QL, e.g. "[out:json];node(around:500,47.26,11.39)[amenity=cafe];out;"
     * @return the answer of the instance (JSON)
     * @throws IOException if the URL is invalid, the instance can't be reached or answers with an error - the message
     *         tells the user what happened
     */
    public String search(final String overpassQuery) throws IOException {
        final URI uri;
        final HttpRequest.Builder builder;
        try {
            uri = new URI(endpoint);
            builder = HttpRequest.newBuilder(uri);
        } catch (URISyntaxException | IllegalArgumentException ex) {
            throw new IOException("'" + endpoint + "' is not a valid URL", ex);
        }
        final HttpRequest request = builder
                .timeout(timeout)
                .header("User-Agent", USER_AGENT)
                .header("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString("data=" + URLEncoder.encode(overpassQuery, StandardCharsets.UTF_8)))
                .build();
        final HttpResponse<String> response;
        try {
            response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("Overpass search interrupted", ex);
        } catch (HttpConnectTimeoutException | ConnectException | UnknownHostException ex) {
            // Java's ConnectException has no message - "null" told the user nothing (manual check of plan 3d)
            throw new IOException("Overpass server " + uri.getHost() + " can't be reached", ex);
        } catch (HttpTimeoutException ex) {
            throw new IOException("Overpass server " + uri.getHost() + " didn't answer within " + timeout.toSeconds() + " s", ex);
        } catch (SSLException ex) {
            // e.g. an expired certificate
            throw new IOException("Overpass server " + uri.getHost() + " has no secure connection: " + ex.getMessage(), ex);
        } catch (IOException ex) {
            // Java's message is for developers, e.g. "chunked transfer encoding, state: READING_LENGTH" - kept as cause
            throw new IOException("Overpass server " + uri.getHost() + " broke off its answer", ex);
        }
        final String answer = response.body() == null ? "" : response.body();
        if (OVERLOADED.contains(response.statusCode())) {
            throw new IOException("Overpass server " + uri.getHost() + " is overloaded (HTTP " + response.statusCode() + ")");
        }
        if (response.statusCode() != 200) {
            throw new IOException("Overpass server " + uri.getHost() + " answered HTTP " + response.statusCode() + ": " + shorten(text(answer)));
        }
        final JsonNode json;
        try {
            json = JSON.readTree(answer);
        } catch (JsonProcessingException ex) {
            // e.g. an instance without database or a proxy page - both come with 200
            final Matcher htmlError = HTML_ERROR.matcher(answer);
            throw new IOException("Overpass server " + uri.getHost() + ": " + shorten(htmlError.find() ? htmlError.group(1) : text(answer)), ex);
        }
        if (json == null || !json.isObject()) {
            throw new IOException("Overpass server " + uri.getHost() + ": no JSON object - " + shorten(text(answer)));
        }
        // only the remark of the answer itself, "remark" is an OSM key in the elements as well
        final String remark = json.path("remark").asText("");
        if (remark.contains("error")) {
            throw new IOException("Overpass server " + uri.getHost() + ": " + shorten(remark));
        }
        return answer;
    }

    // HTML without tags
    private static String text(final String answer) {
        return answer.replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ").trim();
    }

    private static String shorten(final String message) {
        final String trimmed = message.trim();
        return trimmed.length() > MAX_MESSAGE ? trimmed.substring(0, MAX_MESSAGE) + "..." : trimmed;
    }
}