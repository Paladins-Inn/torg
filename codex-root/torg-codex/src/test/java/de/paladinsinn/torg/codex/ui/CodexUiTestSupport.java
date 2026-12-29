/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.ui;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import de.paladinsinn.torg.codex.TestcontainersConfiguration;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.keycloak.UnconfiguredRoleAdapter;
import de.paladinsinn.torg.core.test.ui.OidcStandIn;
import de.paladinsinn.torg.core.test.ui.Persona;
import de.paladinsinn.torg.core.test.ui.UiBrowser;
import de.paladinsinn.torg.core.test.ui.UiConsent;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import de.paladinsinn.torg.core.test.ui.UiTest;
import org.junit.jupiter.api.AfterEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * The base of all Torg Codex UI tests (ADR-058): one Spring context for all of them (ADR-050), the OIDC stand-in, and
 * the browser.
 *
 * <p>The Torg Codex runs on a random port with the profile {@code sso}, so it uses its real OIDC sign-in of the admin
 * surface against the {@link OidcStandIn}. The base sets the properties that the microservice Helm chart provides in
 * production: the client registration and the provider {@code sso}, the resource server, and a synthetic key of the
 * field encryption. The Keycloak Admin REST API of torg-security stays off ({@link NoKeycloakAdmin}): the stand-in is
 * no Keycloak. The database holds the synthetic data of {@code codex-data-test}; a UI test class adds and removes its
 * own records, because the PostgreSQL container may be shared with other integration tests.</p>
 */
@UiTest
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfiguration.class, CodexUiTestSupport.NoKeycloakAdmin.class})
@ActiveProfiles("sso")
public abstract class CodexUiTestSupport {
    /** The client id of the Torg Codex at the stand-in, the audience of its tokens. */
    protected static final String CLIENT_ID = "torg-codex";
    /** The start of the OIDC sign-in of the admin surface. */
    protected static final String LOGIN_PATH = "/admin/oauth2/authorization/sso";

    private static final String ISSUER_ID = "ui-test";
    private static final String ENCRYPTION_KEY_ID = "ui";
    /** A synthetic key of the field encryption: 32 bytes, Base64; UI tests only. */
    private static final String ENCRYPTION_KEY = "dWktdGVzdC1vbmx5LWZpZWxkLWVuY3J5cHRpb24ta2U=";
    private static final OidcStandIn STAND_IN = startStandIn();

    @LocalServerPort
    private int port;

    private final List<BrowserContext> contexts = new ArrayList<>();

    private static OidcStandIn startStandIn() {
        OidcStandIn standIn = OidcStandIn.start(ISSUER_ID);
        // One stand-in for all UI tests of the JVM, like the one Spring context.
        Runtime.getRuntime().addShutdownHook(new Thread(standIn::close, "codex-ui-oidc-stand-in-shutdown"));
        return standIn;
    }

    @DynamicPropertySource
    static void sso(final DynamicPropertyRegistry registry) {
        String registration = "spring.security.oauth2.client.registration.sso.";
        registry.add(registration + "provider", () -> "sso");
        registry.add(registration + "client-id", () -> CLIENT_ID);
        registry.add(registration + "client-secret", () -> "ui-secret");
        registry.add(registration + "client-authentication-method", () -> "client_secret_post");
        registry.add(registration + "authorization-grant-type", () -> "authorization_code");
        registry.add(registration + "redirect-uri", () -> "{baseUrl}/admin/login/oauth2/code/sso");
        registry.add(registration + "scope", () -> "openid,profile,email");
        registry.add("spring.security.oauth2.client.provider.sso.issuer-uri", STAND_IN::issuerUri);
        registry.add("spring.security.oauth2.client.provider.sso.user-name-attribute", () -> "preferred_username");
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", STAND_IN::issuerUri);
        registry.add("spring.security.oauth2.resourceserver.jwt.audiences", () -> CLIENT_ID);
        registry.add("torg.encryption.current-key", () -> ENCRYPTION_KEY_ID);
        registry.add("torg.encryption.keys." + ENCRYPTION_KEY_ID, () -> ENCRYPTION_KEY);
    }

    @AfterEach
    void closeContexts() {
        contexts.forEach(BrowserContext::close);
        contexts.clear();
    }

    /**
     * Opens a page as a user does: a new browser context on the device, the OIDC sign-in of the persona unless it is
     * anonymous, and then the page.
     *
     * @param persona the persona.
     * @param device  the device.
     * @param path    the path of the page, for example {@code /admin/catalog/spells}.
     * @return the page; the browser context is closed after the test.
     */
    protected Page open(final Persona persona, final UiDevice device, final String path) {
        BrowserContext context = UiBrowser.shared().newContext(device);
        contexts.add(context);
        // The consent dialog would cover every page (ADR-067).
        UiConsent.allowAll(context, url("/"));
        Page page = context.newPage();
        // A prepared login stays in force until the next one; the anonymous persona cancels it.
        STAND_IN.prepareLogin(persona, CLIENT_ID);
        if (!persona.isAnonymous()) {
            signIn(page, persona);
        }
        page.navigate(url(path));
        return page;
    }

    /**
     * @param path the path of a page, for example {@code /admin}.
     * @return the URL of the page in the running Torg Codex.
     */
    protected String url(final String path) {
        return "http://localhost:" + port + path;
    }

    private void signIn(final Page page, final Persona persona) {
        // The stand-in answers the authorisation request with a code at once and sends the browser back to the Torg
        // Codex, which leads an editorial sign-in to the admin home page and any other one to the own profile.
        var response = page.navigate(url(LOGIN_PATH));
        String path = URI.create(page.url()).getPath();
        if (response == null || !response.ok() || !page.url().startsWith(url("/")) || path.contains("oauth2")) {
            throw new IllegalStateException("The sign-in of the persona " + persona.userName() + " failed; the browser"
                    + " shows " + page.url());
        }
    }

    /** The roles at the identity provider stay unchanged: the stand-in is no Keycloak realm (ADR-064). */
    @TestConfiguration(proxyBeanMethods = false)
    static class NoKeycloakAdmin {
        @Bean
        IdentityProviderRolePort identityProviderRolePort() {
            return new UnconfiguredRoleAdapter();
        }
    }
}
