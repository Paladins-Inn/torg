/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.keycloak.UnconfiguredRoleAdapter;
import de.paladinsinn.torg.core.test.ui.OidcStandIn;
import de.paladinsinn.torg.core.test.ui.Persona;
import de.paladinsinn.torg.core.test.ui.UiBrowser;
import de.paladinsinn.torg.core.test.ui.UiConsent;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import de.paladinsinn.torg.core.test.ui.UiScreenshots;
import de.paladinsinn.torg.core.test.ui.UiTest;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * The base of all DCIS UI tests (ADR-058): one Spring context for all of them (ADR-050), the OIDC stand-in, the
 * browser, and the UI data.
 *
 * <p>The DCIS runs on a random port with the profile {@code sso}, so it uses its real OIDC login against the
 * {@link OidcStandIn}. The base sets the properties that the microservice Helm chart provides in production: the client
 * registration and the provider {@code sso}, the resource server, and {@code kp.sso.role-group-parent}. The Keycloak
 * Admin REST API of torg-security stays off ({@link NoKeycloakAdmin}): the stand-in is no Keycloak. Each UI test
 * class inserts the {@link DcisUiData} before its first test and removes it after its last test,
 * because the PostgreSQL container is shared with the other integration tests of the module, which expect the known
 * data of {@code dcis-data-test}.</p>
 */
@UiTest
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfiguration.class, DcisUiTestSupport.NoKeycloakAdmin.class})
@ActiveProfiles("sso")
public abstract class DcisUiTestSupport {
    /** The client id of the DCIS at the stand-in, the audience of its tokens. */
    protected static final String CLIENT_ID = "dcis";
    /** The logout form of the sidebar; only a signed-in user has it. */
    protected static final String LOGOUT_FORM = "form[action$='/logout']";
    /** The faction select box of the sidebar. */
    protected static final String FACTION_SELECT = "#dcis-faction";
    /** The button of the sidebar that switches to the chosen faction; the select box alone changes nothing. */
    protected static final String FACTION_SWITCH = "#dcis-faction-switch";
    /** The home page with the notification that a page needs a login ({@code web-home.adoc}). */
    protected static final String LOGIN_REQUIRED_HOME = "/?notice=login-required";
    /** The toast of the home page that a page needs a login; it offers a login button. */
    protected static final String LOGIN_REQUIRED_NOTICE = "#dcis-toast-container [data-torg-toast-code='login-required']";
    /** The home page with the notification that a page does not exist or may not be seen ({@code web-home.adoc}). */
    protected static final String NOT_FOUND_HOME = "/?notice=not-found";
    /** The toast of the home page that a page does not exist or may not be seen. */
    protected static final String NOT_FOUND_NOTICE = "#dcis-toast-container [data-torg-toast-code='not-found']";
    /** The start of the OIDC login, below the context path; the sign-in of a persona and the login buttons use it. */
    protected static final String LOGIN_PATH = "/oauth2/authorization/sso";

    /** The cap of {@link #walkListPages}: a list with more pages fails the walk. */
    protected static final int MAX_LIST_PAGES = 50;

    private static final String ISSUER_ID = "ui-test";
    private static final OidcStandIn STAND_IN = startStandIn();
    private static final UiScreenshots SCREENSHOTS = UiScreenshots.fromSystemProperty();
    private static final String FACTION_PATH = "/faction";

    @LocalServerPort
    private int port;

    private final List<BrowserContext> contexts = new ArrayList<>();

    private static OidcStandIn startStandIn() {
        OidcStandIn standIn = OidcStandIn.start(ISSUER_ID);
        // One stand-in for all UI tests of the JVM, like the one Spring context.
        Runtime.getRuntime().addShutdownHook(new Thread(standIn::close, "dcis-ui-oidc-stand-in-shutdown"));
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
        registry.add(registration + "scope", () -> "openid,profile,email");
        registry.add("spring.security.oauth2.client.provider.sso.issuer-uri", STAND_IN::issuerUri);
        registry.add("spring.security.oauth2.client.provider.sso.user-name-attribute", () -> "preferred_username");
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", STAND_IN::issuerUri);
        registry.add("spring.security.oauth2.resourceserver.jwt.audiences", () -> CLIENT_ID);
        // Top-level role groups such as /handler (ADR-056), whatever the environment of the build says.
        registry.add("kp.sso.role-group-parent", () -> "");
    }

    @BeforeAll
    static void insertUiData(@Autowired final JdbcTemplate jdbc) {
        // A UI test class that ended without its clean-up must not block the next one.
        DcisUiData.remove(jdbc);
        DcisUiData.insert(jdbc, STAND_IN.issuerUri());
    }

    @AfterAll
    static void removeUiData(@Autowired final JdbcTemplate jdbc) {
        DcisUiData.remove(jdbc);
    }

    @AfterEach
    void closeContexts() {
        contexts.forEach(BrowserContext::close);
        contexts.clear();
    }

    /**
     * Opens a page as a user does: a new browser context on the device, the login of the persona unless it is
     * anonymous, the faction {@value DcisUiData#FACTION_SLUG} chosen with the faction select box, and then the page.
     *
     * @param persona the persona.
     * @param device  the device.
     * @param path    the path of the page, for example {@code /operative}.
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
        if (persona.isAnonymous()) {
            page.navigate(url("/"));
        } else {
            signIn(page, persona);
        }
        selectFaction(page);
        page.navigate(url(path));
        return page;
    }

    /**
     * Walks the pages of a list, one after the other, and hands each page with rows to the visitor. The page that
     * {@link #open} loaded is page 1; every further page is loaded with {@code ?page=<n>} in the same browser page. The
     * walk ends at the first page without rows, or when the visitor stops it. It fails at {@value #MAX_LIST_PAGES}
     * pages, so a list that grew beyond the cap cannot hide an entry (concept {@code testing.adoc}).
     *
     * @param page     the page of the list, as {@link #open} returned it.
     * @param listPath the path of the list without the query, for example {@code /user-profile}.
     * @param rows     the locator of the rows or tiles of a page; a page without a match ends the walk.
     * @param visitor  called with the browser page on each page that has rows; returns {@code true} to go on to the
     *                 next page and {@code false} to stop the walk.
     * @throws AssertionError if the list still has rows after {@value #MAX_LIST_PAGES} pages.
     */
    protected void walkListPages(final Page page, final String listPath, final String rows,
                                 final Predicate<Page> visitor) {
        for (int number = 1; number <= MAX_LIST_PAGES; number++) {
            if (number > 1) {
                page.navigate(url(listPath + "?page=" + number));
            }
            if (page.locator(rows).count() == 0 || !visitor.test(page)) {
                return;
            }
        }
        throw new AssertionError("The list " + listPath + " has more than " + MAX_LIST_PAGES + " pages; the walk"
                + " stopped before its end.");
    }

    /**
     * @param path the path of a page, for example {@code /operative}.
     * @return the URL of the page in the running DCIS.
     */
    protected String url(final String path) {
        return "http://localhost:" + port + path;
    }

    /**
     * Prepares the next login at the stand-in for the persona, for a test that starts the login itself, for example
     * with a login link of a page.
     *
     * @param persona the persona of the next login.
     */
    protected void prepareLogin(final Persona persona) {
        STAND_IN.prepareLogin(persona, CLIENT_ID);
    }

    /**
     * @return the writer of the screenshots for the user documentation.
     */
    protected UiScreenshots screenshots() {
        return SCREENSHOTS;
    }

    private void signIn(final Page page, final Persona persona) {
        // The login starts at its own path, not at a page that needs a login: such a page leads to the home page with a
        // notification (web-home.adoc). The stand-in answers the authorisation request with a code at once and sends
        // the browser back to the DCIS.
        page.navigate(url(LOGIN_PATH));
        if (page.locator(LOGOUT_FORM).count() != 1) {
            throw new IllegalStateException("The login of the persona " + persona.userName() + " failed; the browser"
                    + " shows " + page.url());
        }
    }

    private void selectFaction(final Page page) {
        // The select box of the sidebar changes nothing by itself (WCAG 3.2.2); the switch button sends the form. On a
        // phone and a tablet the sidebar is collapsed, so the option is chosen and the button is clicked without the
        // visibility check.
        page.waitForResponse(response -> response.url().equals(url(FACTION_PATH))
                        && "POST".equals(response.request().method()),
                () -> {
                    page.locator(FACTION_SELECT)
                            .selectOption(DcisUiData.FACTION_SLUG, new Locator.SelectOptionOptions().setForce(true));
                    page.locator(FACTION_SWITCH).dispatchEvent("click");
                });
        page.waitForLoadState();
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
