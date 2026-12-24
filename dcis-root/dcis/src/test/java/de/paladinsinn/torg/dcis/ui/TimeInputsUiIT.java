/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The time inputs of the DCIS in a real browser (ADR-044, ADR-058, concept {@code accessability.adoc}): the time zone
 * script stores the zone of the browser, the period picker fills its fields with the quick picks and announces the end
 * of the mission through the one live region, and the time zone select of the briefing form becomes searchable.
 */
class TimeInputsUiIT extends DcisUiTestSupport {
    private static final String LIVE = "#dcis-live";
    private static final String END = "#f-period-end";

    @Test
    void theTimeZoneScriptStoresTheZoneOfTheBrowser() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, "/operative");

        page.waitForFunction("() => document.cookie.includes('TORG_TZ=')");

        assertThat((String) page.evaluate("() => decodeURIComponent(document.cookie.split('; ')"
                + ".find(c => c.startsWith('TORG_TZ=')).substring(8))"))
                .isEqualTo((String) page.evaluate("() => Intl.DateTimeFormat().resolvedOptions().timeZone"));
    }

    @Test
    void theQuickPicksFillThePeriodAndTheEndIsAnnounced() {
        Page page = open(DcisPersonas.ORGA, DESKTOP, "/missions/new");
        page.locator("#f-start").fill("2027-01-31");
        Locator quick = page.locator("[data-period-quick]");
        assertThat(quick).hasCount(4);
        assertThat(quick.first()).isVisible();

        page.locator("[data-period-quick][data-weeks='2']").click();

        assertThat(page.locator("#f-period-months")).hasValue("0");
        assertThat(page.locator("#f-period-weeks")).hasValue("2");
        assertThat(page.locator("#f-period-days")).hasValue("0");
        assertThat(page.locator(END)).containsText("2027");
        assertThat(page.locator(END)).containsText("14");
        assertThat(page.locator(LIVE)).hasText(page.locator(END).textContent());
    }

    @Test
    void theEndFollowsTheFieldsLikeTheServerAndIsUnknownWithoutPeriod() {
        Page page = open(DcisPersonas.ORGA, DESKTOP, "/missions/new");
        page.locator("#f-start").fill("2027-01-31");
        page.locator("#f-period-months").fill("1");
        page.locator("#f-period-weeks").fill("");
        page.locator("#f-period-days").fill("");
        page.locator("#f-period-days").dispatchEvent("change");

        // 31 January plus one month is the last day of February, like java.time.LocalDate#plus(Period).
        assertThat(page.locator(END)).containsText("28");
        assertThat(page.locator(END)).containsText("Feb");
        assertThat((String) page.evaluate("() => window.dcisPeriodPicker.end('2027-01-31', 1, 0, 0)"
                + ".toISOString()")).startsWith("2027-02-28");
        assertThat(page.evaluate("() => window.dcisPeriodPicker.end('2027-01-31', 0, 0, 0)")).isNull();
        assertThat(page.evaluate("() => window.dcisPeriodPicker.end('', 1, 0, 0)")).isNull();

        page.locator("#f-period-months").fill("0");
        page.locator("#f-period-months").dispatchEvent("change");
        assertThat(page.locator(END)).hasText(page.locator(END).getAttribute("data-unknown"));
    }

    @Test
    void theTimeZoneSelectOfTheBriefingFormIsSearchable() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, "/briefings/new");

        assertThat(page.locator("#f-minute option")).hasCount(13);
        assertThat(page.locator("#f-time-zone-ts-control")).isVisible();
        // The minute select has twelve entries and stays native; hour and zone have more than twenty.
        assertThat(page.locator("#f-minute + .ts-wrapper")).hasCount(0);
    }
}
