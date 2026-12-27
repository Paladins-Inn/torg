/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The frame of the DCIS pages in a real browser (ADR-020, ADR-024, ADR-044, ADR-058, concept
 * {@code accessability.adoc}): the language bar of flags, the own profile on the button with the name, the faction selection
 * above the user block, the one live region that announces a swapped list, and the tile of a deleted briefing that
 * its commander may not open: it stays on the list and shows the toast not-found in the brand colour with an error
 * mark at the tile.
 */
class FrameUiIT extends DcisUiTestSupport {
    /** A deleted briefing of the commander; {@link DcisUiData#remove} deletes it by its id prefix. */
    private static final UUID DELETED_BRIEFING = UUID.fromString(DcisUiData.ID_PREFIX + "0000-4000-8004-000000000901");
    private static final String LIVE = "#dcis-live";
    private static final String LANGUAGE_BAR = ".dcis-language-bar";
    /** The dark brand colour --dcis-brand-bg (#1b2432) of the INFO toast. */
    private static final String BRAND_BG = "rgb(27, 36, 50)";

    @BeforeAll
    static void insertDeletedBriefing(@Autowired final JdbcTemplate jdbc) {
        jdbc.update("INSERT INTO dcis_briefing (id, version, created, modified, deleted, mission_id, faction_slug,"
                        + " commander_profile_id, session_date, location) VALUES (?, 0, ?::timestamptz,"
                        + " ?::timestamptz, ?::timestamptz, ?, ?, ?, ?::timestamptz, ?)",
                DELETED_BRIEFING, "2026-01-01T00:00:00Z", "2026-01-02T00:00:00Z", "2026-01-02T00:00:00Z",
                DcisUiData.MISSION, DcisUiData.FACTION_SLUG, DcisUiData.PROFILE_COMMANDER, "2026-02-15T18:00:00Z",
                "SYN-UI-Deleted Table");
    }

    @Test
    void theLanguageBarSwitchesTheLanguageOfThePage() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, "/operative");
        Locator german = page.locator(LANGUAGE_BAR + " a[hreflang='de']");
        assertThat(german.locator("img")).hasAttribute("alt", "Deutsch");

        german.click();
        page.waitForURL(url -> url.contains("lang=de"));

        assertThat(page.locator("html")).hasAttribute("lang", "de");
        assertThat(page.locator(LANGUAGE_BAR + " a[hreflang='de']")).hasAttribute("aria-current", "true");
        assertThat(page.locator(LANGUAGE_BAR + " a[aria-current]")).hasCount(1);
    }

    @Test
    void theOwnProfileIsTheButtonWithTheNameAndTheFactionStandsAboveIt() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, "/operative");
        Locator user = page.locator("#dcis-own-profile");
        assertThat(user).containsText(DcisPersonas.COMMANDER.displayName());

        double faction = page.locator(FACTION_SELECT).boundingBox().y;
        assertThat(faction).isLessThan(user.boundingBox().y);
        assertThat(user.boundingBox().y).isLessThan(page.locator(LOGOUT_FORM).boundingBox().y);

        user.click();
        // The shared profile page of torg-security opens in the DCIS layout (ADR-064).
        page.waitForURL(url -> url.contains("/user-profile/"));
        assertThat(page.locator("#dcis-main")).containsText(DcisPersonas.COMMANDER.userName());
    }

    @Test
    void theLiveRegionIsEmptyAtLoadAndAnnouncesTheFilteredList() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, "/operative");
        assertThat(page.locator(LIVE)).hasText("");
        assertThat(page.locator("[aria-live]")).hasCount(1);

        page.locator("#filter-q").fill(DcisUiData.OPERATIVE_A1_NAME);
        page.locator("#filter-q").press("Enter");
        page.waitForURL(url -> url.contains("q="));

        assertThat(page.locator(LIVE)).hasText(Pattern.compile("^\\d+ operatives found$"));
    }

    @Test
    void theTileOfADeletedBriefingShowsTheToastInPlaceForItsCommander() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, "/briefings?includeDeleted=true");
        String list = page.url();
        Locator tile = page.locator("a.stretched-link[href$='/briefings/" + DELETED_BRIEFING + "']");
        LayoutRules.assertVisible(tile);

        tile.click();

        Locator toast = page.locator(NOT_FOUND_NOTICE);
        LayoutRules.assertVisible(toast);
        assertThat(page.url()).isEqualTo(list);
        assertThat(toast.evaluate("el => getComputedStyle(el).backgroundColor")).isEqualTo(BRAND_BG);
        assertThat(toast).not().hasAttribute("role", Pattern.compile(".*"));
        Locator mark = page.locator(".dcis-error-mark[data-dcis-error-mark='not-found']");
        LayoutRules.assertVisible(mark);
        assertThat(tile).hasAttribute("aria-describedby", mark.getAttribute("id"));
        assertThat(page.locator(LIVE)).containsText("does not exist");

        // a second click replaces the mark instead of adding one
        tile.click();
        assertThat(page.locator(".dcis-error-mark")).hasCount(1);
    }

    @Test
    void anErrorMarkOfAFilledPlaceGoesIntoThatPlace() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, "/operative");

        Object inside = page.evaluate("() => { const place = document.getElementById('dcis-results');"
                + " const mark = window.dcis.markError(document.getElementById('filter-q'), place, 'not-found');"
                + " return mark.parentElement === place && place.firstElementChild === mark"
                + " && !document.getElementById('filter-q').hasAttribute('aria-invalid'); }");
        Object field = page.evaluate("() => { const input = document.getElementById('filter-q');"
                + " const mark = window.dcis.markError(input, null, 'not-found');"
                + " return input.getAttribute('aria-invalid') === 'true'"
                + " && input.getAttribute('aria-describedby') === mark.id; }");
        Object unknown = page.evaluate("() => window.dcis.notice('no-such-code') === null"
                + " && window.dcis.markError(document.body, null, 'not-found') === null");

        assertThat(inside).isEqualTo(true);
        assertThat(field).isEqualTo(true);
        assertThat(unknown).isEqualTo(true);
    }
}
