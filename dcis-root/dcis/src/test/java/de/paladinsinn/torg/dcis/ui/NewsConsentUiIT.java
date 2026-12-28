/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The consent to the naming of an operative in Core Earth News in the browser (ADR-041, ADR-058): the handler confirms
 * the declaration with the keyboard and withdraws the consent, an admin withdraws it on request, and an admin holds the
 * deletion of the evidence.
 */
class NewsConsentUiIT extends DcisUiTestSupport {
    private static final String OPERATIVE = "/operative/" + DcisUiData.OPERATIVE_A1;
    private static final String SECTION = "#dcis-news-consent";
    @Autowired
    private JdbcTemplate jdbc;

    @AfterEach
    void removeTheConsent() {
        jdbc.update("DELETE FROM dcis_news_consent_evidence WHERE operative_id = ?", DcisUiData.OPERATIVE_A1);
        jdbc.update("DELETE FROM history_entry WHERE owner_id = ? AND legal", DcisUiData.OPERATIVE_A1);
        jdbc.update("UPDATE dcis_operative SET news_consent_since = NULL, news_consent_declaration = NULL WHERE id = ?",
                DcisUiData.OPERATIVE_A1);
    }

    private static void toast(final Page page, final String code) {
        LayoutRules.assertVisible(page.locator("#dcis-toast-container [data-torg-toast-code='" + code + "']"));
    }

    private Page consented(final UiDevice device) {
        Page page = open(DcisPersonas.HANDLER_A, device, OPERATIVE);
        page.locator("#dcis-news-consent-grant").click();
        page.waitForURL(url -> url.endsWith("/news-consent"));
        page.locator("#f-confirmed").check();
        page.waitForNavigation(() -> page.locator("#dcis-news-consent-submit").click());
        return page;
    }

    @ParameterizedTest(name = "{0}: the handler consents and withdraws")
    @EnumSource(UiDevice.class)
    void theHandlerConsentsAndWithdraws(final UiDevice device) {
        Page page = open(DcisPersonas.HANDLER_A, device, OPERATIVE);
        LayoutRules.assertVisible(page.locator(SECTION).getByText("Articles may not name this operative"));
        page.locator("#dcis-news-consent-grant").click();
        page.waitForURL(url -> url.endsWith("/news-consent"));
        Locator checkbox = page.locator("#f-confirmed");
        assertThat(checkbox.isChecked()).as("never selected in advance").isFalse();
        LayoutRules.assertVisible(page.locator("#dcis-declaration").getByText("I am at least 16 years old."));
        LayoutRules.assertNoHorizontalOverflow(page);

        page.waitForNavigation(() -> page.locator("#dcis-news-consent-submit").click());
        LayoutRules.assertVisible(page.locator("#dcis-errors"));
        assertThat(page.locator("#f-confirmed").getAttribute("aria-invalid")).isEqualTo("true");
        page.locator("#dcis-errors a").click();
        assertThat(page.evaluate("document.activeElement.id")).as("the error leads to its field")
                .isEqualTo("f-confirmed");
        page.keyboard().press("Space");
        page.waitForNavigation(() -> {
            page.keyboard().press("Tab");
            page.keyboard().press("Enter");
        });
        toast(page, "news-consent-granted");
        LayoutRules.assertVisible(page.locator(SECTION).getByText("Articles may name this operative."));
        LayoutRules.assertNoHorizontalOverflow(page);

        page.locator("#dcis-news-consent-withdraw").click();
        page.waitForURL(url -> url.endsWith("/withdrawal"));
        LayoutRules.assertVisible(page.getByText("Articles that are already published stay."));
        LayoutRules.assertNoHorizontalOverflow(page);
        page.waitForNavigation(() -> page.locator("#dcis-news-consent-withdraw-submit").click());
        toast(page, "news-consent-withdrawn");
        LayoutRules.assertVisible(page.locator(SECTION).getByText("Articles may not name this operative"));
    }

    @Test
    void anAdminHoldsTheEvidenceAndWithdrawsOnRequest() {
        consented(UiDevice.DESKTOP);
        Page page = open(DcisPersonas.ADMIN, UiDevice.DESKTOP, OPERATIVE);
        LayoutRules.assertAbsent(page.locator("#dcis-news-consent-grant"));
        page.locator("#dcis-news-consent-evidence").click();
        Locator evidence = page.locator(".dcis-news-consent-evidence");
        LayoutRules.assertVisible(evidence.getByText(DcisPersonas.HANDLER_A.displayName()).first());
        page.waitForNavigation(() -> evidence.locator("form button").click());
        toast(page, "news-consent-evidence-held");
        LayoutRules.assertVisible(page.locator(".dcis-news-consent-evidence form").getByText("Lift the hold"));

        page.navigate(url(OPERATIVE + "/news-consent/withdrawal"));
        page.waitForNavigation(() -> page.locator("#dcis-news-consent-withdraw-submit").click());
        LayoutRules.assertVisible(page.locator("#f-requested-error"));
        page.locator("#f-requested").check();
        page.waitForNavigation(() -> page.locator("#dcis-news-consent-withdraw-submit").click());
        toast(page, "news-consent-withdrawn");
    }

    @ParameterizedTest(name = "{0}: the evidence fits the page")
    @EnumSource(UiDevice.class)
    void theEvidenceFitsEveryDevice(final UiDevice device) {
        consented(UiDevice.DESKTOP);
        Page page = open(DcisPersonas.ADMIN, device, "/admin/news-consent-evidence?operative=" + DcisUiData.OPERATIVE_A1);
        LayoutRules.assertVisible(page.locator(".dcis-news-consent-evidence"));
        LayoutRules.assertNoHorizontalOverflow(page);
    }

    @Test
    void otherHandlersSeeNothingOfTheConsent() {
        Page page = open(DcisPersonas.HANDLER_B, UiDevice.DESKTOP, OPERATIVE);
        LayoutRules.assertVisible(page.locator("dl.dcis-facts").first());
        LayoutRules.assertAbsent(page.locator(SECTION));
    }
}
