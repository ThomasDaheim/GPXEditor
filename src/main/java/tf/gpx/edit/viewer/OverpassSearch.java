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
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
    private static final ObjectMapper JSON = new ObjectMapper();
    // error of an HTML answer, e.g. of an instance without database
    private static final Pattern HTML_ERROR = Pattern.compile("Error</strong>:\\s*([^<]*)");
    private static final int MAX_MESSAGE = 200;

    private final String endpoint;
    private final HttpClient client;
    private final Duration timeout;

    /**
     * @param endpoint URL of the interpreter, e.g. "https://overpass.openstreetmap.fr/api/interpreter" - checked by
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
        } catch (HttpTimeoutException ex) {
            throw new IOException("Overpass server " + uri.getHost() + " didn't answer within " + timeout.toSeconds() + " s", ex);
        } catch (ConnectException | UnknownHostException ex) {
            // Java's ConnectException has no message - "null" told the user nothing (manual check of plan 3d)
            throw new IOException("Overpass server " + uri.getHost() + " can't be reached", ex);
        } catch (IOException ex) {
            throw new IOException("Overpass server " + uri.getHost() + ": "
                    + (ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName()), ex);
        }
        final String answer = response.body() == null ? "" : response.body();
        if (response.statusCode() != 200) {
            throw new IOException("Overpass answered HTTP " + response.statusCode() + ": " + shorten(text(answer)));
        }
        final JsonNode json;
        try {
            json = JSON.readTree(answer);
        } catch (JsonProcessingException ex) {
            // e.g. an instance without database or a proxy page - both come with 200
            final Matcher htmlError = HTML_ERROR.matcher(answer);
            throw new IOException("Overpass error: " + shorten(htmlError.find() ? htmlError.group(1) : text(answer)), ex);
        }
        if (json == null || !json.isObject()) {
            throw new IOException("Overpass error: no JSON object - " + shorten(text(answer)));
        }
        // only the remark of the answer itself, "remark" is an OSM key in the elements as well
        final String remark = json.path("remark").asText("");
        if (remark.contains("error")) {
            throw new IOException("Overpass error: " + shorten(remark));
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