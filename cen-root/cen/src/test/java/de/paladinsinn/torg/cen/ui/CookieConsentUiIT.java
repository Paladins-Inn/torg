/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.Persona;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/** The consent dialog and the cookie settings in the pages of Core Earth News (ADR-058, ADR-067). */
class CookieConsentUiIT extends CenUiTestSupport {
    private static final Persona EDITOR = new Persona("syn-cookie-editor", "syn-cookie-editor", "SYN Cookie Editor",
            List.of("/cen/editor"));
    private static final String DIALOG = "#torg-cookies";
    /** The contrast of the text of an element to the first opaque background behind it (WCAG 2.1, 1.4.3). */
    private static final String CONTRAST = "e => { const c = s => s.match(/[0-9.]+/g).map(Number);"
            + " const l = v => { const p = v.slice(0, 3).map(x => x / 255)"
            + ".map(x => x <= 0.03928 ? x / 12.92 : ((x + 0.055) / 1.055) ** 2.4);"
            + " return 0.2126 * p[0] + 0.7152 * p[1] + 0.0722 * p[2]; };"
            + " let b = e; let g = c(getComputedStyle(b).backgroundColor);"
            + " while (g.length === 4 && g[3] < 1 && b.parentElement) {"
            + " b = b.parentElement; g = c(getComputedStyle(b).backgroundColor); }"
            + " const f = l(c(getComputedStyle(e).color)); const h = l(g);"
            + " return (Math.max(f, h) + 0.05) / (Math.min(f, h) + 0.05); }";
    private static final String TEXTS = " :is(h2, h3, p, a, strong, code, button, .torg-cookies-always)";

    @Autowired
    private JdbcTemplate jdbc;

    @AfterEach
    void removeProfiles() {
        jdbc.update("DELETE FROM torg_user_profile WHERE user_name LIKE 'syn-cookie-%'");
    }

    private Page firstVisit() {
        return firstVisit(DESKTOP);
    }

    private Page firstVisit(final UiDevice device) {
        Page page = open(device, "/");
        page.context().clearCookies();
        page.navigate(url("/"));
        return page;
    }

    private static List<String> cookies(final Page page) {
        return page.context().cookies().stream().map(cookie -> cookie.name).toList();
    }

    private static void decide(final Page page, final String choice) {
        page.locator(DIALOG + " button[value='" + choice + "']").click();
        assertThat(page.locator(DIALOG)).hasCount(0);
    }

    private static void assertReadable(final Page page, final String area) {
        for (Locator text : page.locator(area + TEXTS).all()) {
            assertThat(((Number) text.evaluate(CONTRAST)).doubleValue()).as(text.textContent())
                    .isGreaterThanOrEqualTo(4.5);
        }
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theFirstVisitSetsNothingAndLocksThePage(final UiDevice device) {
        Page page = firstVisit(device);

        assertThat(page.locator(DIALOG)).isVisible();
        assertThat(page.evaluate("() => document.querySelector('#torg-cookies').matches(':modal')")).isEqualTo(true);
        assertThat(cookies(page)).isEmpty();
        LayoutRules.assertInsideViewport(page.locator(DIALOG));
        assertReadable(page, DIALOG);
        screenshots().capture(page, "cen", "cookies", "dialog", "anonymous", device);

        page.navigate(url("/articles/data-protection"));
        assertThat(page.locator(DIALOG)).hasCount(0);
    }

    @Test
    void onlyNecessaryKeepsTheChoiceWithoutASession() {
        Page page = firstVisit();

        decide(page, "necessary");
        page.reload();

        assertThat(page.locator(DIALOG)).hasCount(0);
        assertThat(cookies(page)).containsExactly("TORG_CONSENT");
    }

    @Test
    void aVisitorWithoutProfileChangesTheChoiceThroughTheFooter() {
        Page page = firstVisit();
        decide(page, "all");
        page.waitForFunction("() => document.cookie.includes('TORG_TZ=')");

        page.locator("footer a[href*='/torg/cookies']").click();
        assertThat(page.locator(DIALOG)).isVisible();
        page.locator("#torg-cookies-dialog-time-zone").uncheck();
        decide(page, "selection");

        assertThat(page.context().cookies()).filteredOn(cookie -> cookie.name.equals("TORG_CONSENT"))
                .extracting(cookie -> cookie.value).containsExactly("1.lang");
        assertThat(cookies(page)).doesNotContain("TORG_TZ");
    }

    @Test
    void aUserWithAProfileChangesTheChoiceInTheTabOfTheProfile() {
        Page page = signIn(EDITOR, DESKTOP, "/");

        page.locator("footer a[href*='/torg/cookies']").click();

        assertThat(page.locator("#torg-up-tab-cookies")).hasAttribute("aria-selected", "true");
        assertThat(page.locator(DIALOG)).hasCount(0);
        assertThat(page.locator("#torg-cookies-page-language")).isChecked();
        assertReadable(page, "#torg-up-pane-cookies");
        assertThat(((Number) page.locator("#torg-up-tab-cookies").evaluate(CONTRAST)).doubleValue())
                .isGreaterThanOrEqualTo(4.5);
        screenshots().capture(page, "cen", "cookies", "profile", "user", DESKTOP);
        page.locator("#torg-up-pane-cookies button[value='necessary']").click();
        assertThat(page.locator("#torg-cookies-page-language")).not().isChecked();
        assertThat(page.context().cookies()).filteredOn(cookie -> cookie.name.equals("TORG_CONSENT"))
                .extracting(cookie -> cookie.value).containsExactly("1");
    }
}
