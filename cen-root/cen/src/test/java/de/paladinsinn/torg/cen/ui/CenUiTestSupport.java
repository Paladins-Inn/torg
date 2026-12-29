/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.ui;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import de.paladinsinn.torg.cen.CenNewsData;
import de.paladinsinn.torg.cen.NoKeycloakAdmin;
import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.core.test.ui.OidcStandIn;
import de.paladinsinn.torg.core.test.ui.Persona;
import de.paladinsinn.torg.core.test.ui.UiBrowser;
import de.paladinsinn.torg.core.test.ui.UiConsent;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import de.paladinsinn.torg.core.test.ui.UiScreenshots;
import de.paladinsinn.torg.core.test.ui.UiTest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.ArrayList;
import java.util.List;

/**
 * The base of the UI tests of Core Earth News (ADR-058): one Spring context on a random port for all of them
 * (ADR-050), the browser, the OIDC stand-in, and the synthetic news of {@link CenNewsData}. The pages of the readers are
 * public; the editors sign in through the real OIDC login against the {@link OidcStandIn}. Each UI test class inserts the news before its first test and removes them after
 * its last test, because the PostgreSQL container is shared with the other integration tests of the module.
 */
@UiTest
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfiguration.class, NoKeycloakAdmin.class})
public abstract class CenUiTestSupport {
    private static final String CLIENT_ID = "cen";
    private static final OidcStandIn STAND_IN = startStandIn();
    private static final UiScreenshots SCREENSHOTS = UiScreenshots.fromSystemProperty();

    @LocalServerPort
    private int port;

    private final List<BrowserContext> contexts = new ArrayList<>();

    private static OidcStandIn startStandIn() {
        OidcStandIn standIn = OidcStandIn.start("ui-test");
        // One stand-in for all UI tests of the JVM, like the one Spring context.
        Runtime.getRuntime().addShutdownHook(new Thread(standIn::close, "cen-ui-oidc-stand-in-shutdown"));
        return standIn;
    }

    @DynamicPropertySource
    static void sso(final DynamicPropertyRegistry registry) {
        String registration = "spring.security.oauth2.client.registration.sso.";
        registry.add(registration + "provider", () -> "sso");
        registry.add(registration + "client-id", () -> CLIENT_ID);
        registry.add(registration + "client-secret", () -> "ui-secret");
        registry.add(registration + "authorization-grant-type", () -> "authorization_code");
        registry.add(registration + "scope", () -> "openid,profile");
        registry.add("spring.security.oauth2.client.provider.sso.issuer-uri", STAND_IN::issuerUri);
        registry.add("spring.security.oauth2.client.provider.sso.user-name-attribute", () -> "preferred_username");
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", STAND_IN::issuerUri);
        registry.add("kp.sso.role-group-parent", () -> "cen");
    }

    @BeforeAll
    static void insertNews(@Autowired final JdbcTemplate jdbc) {
        // A UI test class that ended without its clean-up must not block the next one.
        CenNewsData.remove(jdbc);
        CenNewsData.insert(jdbc);
    }

    @AfterAll
    static void removeNews(@Autowired final JdbcTemplate jdbc) {
        CenNewsData.remove(jdbc);
    }

    @AfterEach
    void closeContexts() {
        contexts.forEach(BrowserContext::close);
        contexts.clear();
    }

    /**
     * Opens a page as an anonymous reader in a new browser context on the device.
     *
     * @param device the device.
     * @param path   the path of the page, for example {@code /?faction=delphi-council}.
     * @return the page; the browser context is closed after the test.
     */
    protected Page open(final UiDevice device, final String path) {
        BrowserContext context = UiBrowser.shared().newContext(device);
        contexts.add(context);
        // The consent dialog would cover every page (ADR-067).
        UiConsent.allowAll(context, url("/"));
        Page page = context.newPage();
        page.navigate(url(path));
        return page;
    }

    /**
     * Opens a page as an editor: a new browser context on the device, the OIDC login of the persona, and then the page.
     *
     * @param persona the editor.
     * @param device  the device.
     * @param path    the path of the page, for example {@code /editor}.
     * @return the page; the browser context is closed after the test.
     */
    protected Page signIn(final Persona persona, final UiDevice device, final String path) {
        STAND_IN.prepareLogin(persona, CLIENT_ID);
        Page page = open(device, "/oauth2/authorization/sso");
        page.navigate(url(path));
        return page;
    }

    /**
     * Signs another editor in on the same page, so in the same tab, without a page for a signed-out visitor in between.
     *
     * @param page    the page of the editor before.
     * @param persona the next editor.
     * @param path    the path of the page to open then.
     */
    protected void signInAgain(final Page page, final Persona persona, final String path) {
        STAND_IN.prepareLogin(persona, CLIENT_ID);
        page.navigate(url("/oauth2/authorization/sso"));
        page.navigate(url(path));
    }

    /**
     * @param page     the page.
     * @param severity the severity, for example {@code success}.
     * @param text     a part of the text.
     * @return the toast with the text (ADR-024).
     */
    protected static Locator toast(final Page page, final String severity, final String text) {
        return page.locator("#cen-toasts .torg-toast-" + severity).filter(new Locator.FilterOptions().setHasText(text));
    }

    /**
     * @param path the path of a page.
     * @return the URL of the page in the running application.
     */
    protected String url(final String path) {
        return "http://localhost:" + port + path;
    }

    /**
     * @return the writer of the screenshots for the user documentation.
     */
    protected UiScreenshots screenshots() {
        return SCREENSHOTS;
    }
}
