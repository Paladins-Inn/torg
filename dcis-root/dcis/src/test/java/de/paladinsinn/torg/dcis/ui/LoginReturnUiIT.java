/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Page;
import org.junit.jupiter.api.Test;

import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The return after the OIDC login of the DCIS (ADR-043, ADR-064): the login link of the sidebar returns to the page
 * that showed it, the login button of the notification returns to the page that needed the login, and a login without
 * a page of origin leads every user, administrators included, to the home page.
 */
class LoginReturnUiIT extends DcisUiTestSupport {
    private static final String SIDEBAR_LOGIN = "aside a[href*='" + LOGIN_PATH + "']";

    @Test
    void theLoginLinkOfTheSidebarReturnsToThePageThatShowedIt() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, "/operative?q=syn");
        assertThat(page.locator(SIDEBAR_LOGIN).getAttribute("href"))
                .isEqualTo(LOGIN_PATH + "?returnTo=%2Foperative%3Fq%3Dsyn");

        prepareLogin(DcisPersonas.HANDLER_A);
        page.locator(SIDEBAR_LOGIN).click();
        page.waitForURL(target -> target.equals(url("/operative?q=syn")));

        assertThat(page.locator(LOGOUT_FORM).count()).isEqualTo(1);
    }

    @Test
    void theLoginButtonOfTheNotificationReturnsToThePageThatNeededTheLogin() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, "/operative/new");
        // The page that needed the login leads to the home page, whose notification offers the login.
        page.locator(LOGIN_REQUIRED_NOTICE).waitFor();

        prepareLogin(DcisPersonas.HANDLER_A);
        page.locator(LOGIN_REQUIRED_NOTICE + " a[href$='" + LOGIN_PATH + "']").click();
        page.waitForURL(target -> target.startsWith(url("/operative/new")));

        assertThat(page.locator(LOGOUT_FORM).count()).isEqualTo(1);
    }

    @Test
    void withoutAPageOfOriginEveryUserLandsOnTheHomePage() {
        Page admin = open(DcisPersonas.ANONYMOUS, DESKTOP, "/");
        Page handler = open(DcisPersonas.ANONYMOUS, DESKTOP, "/");

        prepareLogin(DcisPersonas.ADMIN);
        admin.navigate(url(LOGIN_PATH));
        assertThat(admin.url()).isEqualTo(url("/"));

        prepareLogin(DcisPersonas.HANDLER_A);
        handler.navigate(url(LOGIN_PATH));
        assertThat(handler.url()).isEqualTo(url("/"));
    }
}
