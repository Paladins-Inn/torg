/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import no.nav.security.mock.oauth2.MockOAuth2Server;
import no.nav.security.mock.oauth2.OAuth2Config;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OidcStandInTest {
    private static final String ISSUER_ID = "ui-test";
    private static final String CLIENT_ID = "dcis";
    private static final String REDIRECT_URI = "http://localhost:8080/login/oauth2/code/sso";
    private static final Persona HANDLER_A = new Persona("s-1", "ui-handler-a", "SYN-UI Handler A",
            List.of("/handler"));
    private static final Persona HANDLER_B = new Persona("s-2", "ui-handler-b", "SYN-UI Handler B",
            List.of("/handler", "/commander"));
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private OidcStandIn standIn;

    @BeforeEach
    void startStandIn() {
        standIn = OidcStandIn.start(ISSUER_ID);
    }

    @AfterEach
    void closeStandIn() {
        standIn.close();
    }

    @Test
    void issuerUriUsesLocalhost() {
        assertThat(standIn.issuerUri()).matches("^http://localhost:\\d+/ui-test$");
    }

    @Test
    void discoveryDocumentNamesTheIssuer() throws Exception {
        JsonNode discovery = discovery();

        assertThat(discovery.path("issuer").asString()).isEqualTo(standIn.issuerUri());
    }

    @Test
    void preparedLoginIssuesTheClaims() throws Exception {
        standIn.prepareLogin(HANDLER_A, CLIENT_ID);

        JsonNode claims = idTokenClaims(login("n-1"));

        assertThat(claims.path("iss").asString()).isEqualTo(standIn.issuerUri());
        assertThat(claims.path("sub").asString()).isEqualTo("s-1");
        assertThat(claims.path("preferred_username").asString()).isEqualTo("ui-handler-a");
        assertThat(claims.path("name").asString()).isEqualTo("SYN-UI Handler A");
        assertThat(strings(claims.path("groups"))).containsExactly("/handler");
        assertThat(audience(claims)).contains(CLIENT_ID);
        assertThat(claims.path("nonce").asString()).isEqualTo("n-1");
    }

    @Test
    void prepareLoginReplacesAPendingLogin() throws Exception {
        standIn.prepareLogin(HANDLER_A, CLIENT_ID);
        standIn.prepareLogin(HANDLER_B, CLIENT_ID);

        JsonNode claims = idTokenClaims(login("n-2"));

        assertThat(claims.path("sub").asString()).isEqualTo("s-2");
        assertThat(claims.path("preferred_username").asString()).isEqualTo("ui-handler-b");
        assertThat(strings(claims.path("groups"))).containsExactly("/handler", "/commander");
    }

    @Test
    void preparedLoginSignsInEveryLoginUntilItIsReplaced() throws Exception {
        standIn.prepareLogin(HANDLER_A, CLIENT_ID);

        JsonNode first = idTokenClaims(login("n-3"));
        JsonNode second = idTokenClaims(login("n-4"));

        assertThat(first.path("sub").asString()).isEqualTo("s-1");
        assertThat(second.path("sub").asString()).isEqualTo("s-1");
    }

    @Test
    void loginWithoutPreparedPersonaFails() throws Exception {
        HttpResponse<String> token = login("n-5");

        assertThat(token.statusCode()).isEqualTo(400);
        assertThat(JSON.readTree(token.body()).path("error").asString()).isEqualTo("invalid_grant");
    }

    @Test
    void anonymousPersonaCancelsAPendingLogin() throws Exception {
        standIn.prepareLogin(HANDLER_A, CLIENT_ID);
        standIn.prepareLogin(Persona.anonymous(), CLIENT_ID);

        HttpResponse<String> token = login("n-6");

        assertThat(token.statusCode()).isEqualTo(400);
        assertThat(JSON.readTree(token.body()).path("error").asString()).isEqualTo("invalid_grant");
    }

    @Test
    void closeStopsTheServer() {
        String wellKnown = standIn.issuerUri() + "/.well-known/openid-configuration";

        standIn.close();

        assertThatThrownBy(() -> get(wellKnown)).isInstanceOf(IOException.class);
    }

    @Test
    void serverHasNoInteractiveLoginAndOneCallbackForTheIssuer() {
        var config = new AtomicReference<OAuth2Config>();

        try (var own = new OidcStandIn("own-issuer", serverConfig -> {
            config.set(serverConfig);
            return new MockOAuth2Server(serverConfig);
        })) {
            assertThat(own.issuerUri()).endsWith("/own-issuer");
        }

        assertThat(config.get().getInteractiveLogin()).isFalse();
        assertThat(config.get().getTokenCallbacks())
                .singleElement()
                .satisfies(callback -> assertThat(callback.issuerId()).isEqualTo("own-issuer"));
    }

    private JsonNode discovery() throws IOException, InterruptedException {
        HttpResponse<String> response = get(standIn.issuerUri() + "/.well-known/openid-configuration");
        assertThat(response.statusCode()).isEqualTo(200);
        return JSON.readTree(response.body());
    }

    /**
     * Runs the authorization code flow as the OIDC client of Spring Security does: the authorisation request with a
     * nonce, then the token request with the code and the client secret in the basic authentication header.
     */
    private HttpResponse<String> login(String nonce) throws IOException, InterruptedException {
        JsonNode discovery = discovery();
        Map<String, String> authorization = new LinkedHashMap<>();
        authorization.put("response_type", "code");
        authorization.put("client_id", CLIENT_ID);
        authorization.put("redirect_uri", REDIRECT_URI);
        authorization.put("scope", "openid profile");
        authorization.put("state", "state-" + nonce);
        authorization.put("nonce", nonce);
        HttpResponse<String> authorize = get(discovery.path("authorization_endpoint").asString() + "?"
                + form(authorization));
        assertThat(authorize.statusCode()).isEqualTo(302);
        String code = queryParameter(authorize.headers().firstValue("Location").orElseThrow(), "code");

        Map<String, String> token = new LinkedHashMap<>();
        token.put("grant_type", "authorization_code");
        token.put("code", code);
        token.put("redirect_uri", REDIRECT_URI);
        String basic = Base64.getEncoder().encodeToString((CLIENT_ID + ":secret").getBytes(StandardCharsets.UTF_8));
        return HTTP.send(HttpRequest.newBuilder(URI.create(discovery.path("token_endpoint").asString()))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Authorization", "Basic " + basic)
                .POST(HttpRequest.BodyPublishers.ofString(form(token)))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    private static JsonNode idTokenClaims(HttpResponse<String> token) {
        assertThat(token.statusCode()).as(token.body()).isEqualTo(200);
        String idToken = JSON.readTree(token.body()).path("id_token").asString();
        String payload = idToken.split("\\.")[1];
        return JSON.readTree(new String(Base64.getUrlDecoder().decode(payload), StandardCharsets.UTF_8));
    }

    private static List<String> audience(JsonNode claims) {
        JsonNode aud = claims.path("aud");
        return aud.isArray() ? strings(aud) : List.of(aud.asString());
    }

    private static List<String> strings(JsonNode array) {
        return array.valueStream().map(JsonNode::asString).toList();
    }

    private static HttpResponse<String> get(String uri) throws IOException, InterruptedException {
        return HTTP.send(HttpRequest.newBuilder(URI.create(uri)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String form(Map<String, String> parameters) {
        return parameters.entrySet().stream()
                .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }

    private static String queryParameter(String uri, String name) {
        return Arrays.stream(URI.create(uri).getRawQuery().split("&"))
                .filter(parameter -> parameter.startsWith(name + "="))
                .map(parameter -> URLDecoder.decode(parameter.substring(name.length() + 1), StandardCharsets.UTF_8))
                .findFirst()
                .orElseThrow();
    }
}
