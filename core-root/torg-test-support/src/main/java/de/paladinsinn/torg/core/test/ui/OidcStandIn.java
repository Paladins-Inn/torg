/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import com.nimbusds.oauth2.sdk.OAuth2Error;
import com.nimbusds.oauth2.sdk.TokenRequest;
import no.nav.security.mock.oauth2.MockOAuth2Server;
import no.nav.security.mock.oauth2.OAuth2Config;
import no.nav.security.mock.oauth2.OAuth2Exception;
import no.nav.security.mock.oauth2.token.DefaultOAuth2TokenCallback;
import no.nav.security.mock.oauth2.token.OAuth2TokenCallback;
import no.nav.security.mock.oauth2.token.OAuth2TokenProvider;

import java.net.InetAddress;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * The identity provider of the UI tests (ADR-058): {@code mock-oauth2-server} as a library in the test JVM.
 *
 * <p>The stand-in listens on a free port of the loopback interface. Application and browser reach it under the same
 * {@code localhost} URL, so the issuer of the tokens matches the issuer that the application expects. The
 * authorisation endpoint has no login page: it answers every authorisation request with a code at once. The token
 * endpoint then issues the tokens of the persona from {@link #prepareLogin(Persona, String)}, with the nonce of the
 * authorisation request in the ID token, as the OIDC client of Spring Security demands.</p>
 *
 * <p>A prepared login is no queue entry: one reference holds the persona of the next logins. A later
 * {@link #prepareLogin(Persona, String)} replaces it, so a login that a test prepares but never uses cannot sign in
 * the next test as the wrong persona. A token request without a prepared login fails with {@code invalid_grant}.
 * Prepare a login only while no login runs.</p>
 */
public final class OidcStandIn implements AutoCloseable {
    private static final String TYPE_HEADER = "JWT";
    private static final long TOKEN_EXPIRY_SECONDS = 3600;

    private final String issuerId;
    private final PreparedLogin login;
    private final MockOAuth2Server server;

    /**
     * Starts the stand-in on a free port of the loopback interface.
     *
     * @param issuerId      the last path segment of the issuer URI
     * @param serverFactory creates the server from its configuration, for example {@code MockOAuth2Server::new}
     */
    OidcStandIn(String issuerId, Function<OAuth2Config, MockOAuth2Server> serverFactory) {
        this.issuerId = issuerId;
        login = new PreparedLogin(issuerId);
        server = serverFactory.apply(
                new OAuth2Config(false, null, null, false, new OAuth2TokenProvider(), Set.of(login)));
        server.start(InetAddress.getLoopbackAddress(), 0);
    }

    /**
     * @param issuerId the last path segment of the issuer URI, for example {@code ui-test}
     * @return a started stand-in; the caller closes it
     */
    public static OidcStandIn start(String issuerId) {
        return new OidcStandIn(issuerId, MockOAuth2Server::new);
    }

    /**
     * @return the issuer URI {@code http://localhost:<port>/<issuerId>}; its discovery document lies below
     *         {@code /.well-known/openid-configuration}
     */
    public String issuerUri() {
        return "http://localhost:" + server.baseUrl().port() + "/" + issuerId;
    }

    /**
     * Prepares the next logins: every token request issues tokens with the claims {@code sub},
     * {@code preferred_username}, {@code name}, and {@code groups} of the persona and the audience {@code clientId},
     * until the next call replaces the persona. The anonymous persona cancels a prepared login, so that the next token
     * request fails.
     *
     * @param persona  the persona that signs in
     * @param clientId the client id of the application, the audience of the tokens
     * @throws NullPointerException if a persona with a subject has no user name or no display name
     */
    public void prepareLogin(Persona persona, String clientId) {
        if (persona.isAnonymous()) {
            login.cancel();
            return;
        }
        login.prepare(new DefaultOAuth2TokenCallback(issuerId, persona.subject(), TYPE_HEADER, List.of(clientId),
                Map.of("preferred_username", persona.userName(),
                        "name", persona.displayName(),
                        "groups", persona.groups()),
                TOKEN_EXPIRY_SECONDS));
    }

    /**
     * Stops the server.
     */
    @Override
    public void close() {
        server.shutdown();
    }

    /**
     * The one token callback of the issuer: it issues the claims of the prepared login and fails without one.
     */
    static final class PreparedLogin implements OAuth2TokenCallback {
        private final String issuerId;
        private final AtomicReference<OAuth2TokenCallback> prepared = new AtomicReference<>();

        /**
         * @param issuerId the issuer whose token requests the callback answers
         */
        PreparedLogin(String issuerId) {
            this.issuerId = issuerId;
        }

        void prepare(OAuth2TokenCallback callback) {
            prepared.set(callback);
        }

        void cancel() {
            prepared.set(null);
        }

        @Override
        public String issuerId() {
            return issuerId;
        }

        @Override
        public String subject(TokenRequest tokenRequest) {
            return current().subject(tokenRequest);
        }

        @Override
        public String typeHeader(TokenRequest tokenRequest) {
            return current().typeHeader(tokenRequest);
        }

        @Override
        public List<String> audience(TokenRequest tokenRequest) {
            return current().audience(tokenRequest);
        }

        @Override
        public Map<String, Object> addClaims(TokenRequest tokenRequest) {
            return current().addClaims(tokenRequest);
        }

        @Override
        public long tokenExpiry() {
            return current().tokenExpiry();
        }

        private OAuth2TokenCallback current() {
            OAuth2TokenCallback callback = prepared.get();
            if (callback == null) {
                String message = "no login prepared for the issuer '" + issuerId + "'";
                throw new OAuth2Exception(OAuth2Error.INVALID_GRANT.setDescription(message), message);
            }
            return callback;
        }
    }
}
