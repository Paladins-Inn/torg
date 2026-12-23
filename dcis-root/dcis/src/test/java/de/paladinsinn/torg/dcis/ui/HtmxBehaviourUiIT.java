/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.Route;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The htmx behaviour of the DCIS pages in a real browser (ADR-021, ADR-058): back to a filtered list shows the whole
 * page again, a new date of a report reloads the tile of the chosen note, but a failed reload of the options does
 * not, and an htmx request after the end of the session leads to the home page with the login notice.
 */
class HtmxBehaviourUiIT extends DcisUiTestSupport {
    private static final String OPERATIVE = "/operative/";
    private static final String NOTE_TILE = "/reports/note-tile";
    /** The visible Tom Select control of the note select box. */
    private static final String NOTE_CONTROL = "#f-note + .ts-wrapper";
    /** How long the test waits for a tile request that must not come. */
    private static final double QUIET_MILLIS = 1000;

    @Test
    void backToTheUnfilteredListShowsTheWholePage() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, "/operative");
        LayoutRules.assertVisible(tile(page, DcisUiData.OPERATIVE_B1.toString()));

        // The filter form pushes its URL into the history of the browser; the marker proves that htmx, not a page
        // load of the browser, did both steps.
        page.evaluate("() => { window.dcisMarker = 'same-document'; }");
        page.locator("#filter-q").fill(DcisUiData.OPERATIVE_A1_NAME);
        page.locator("#filter-q").press("Enter");
        page.waitForURL(url -> url.contains("q="));
        LayoutRules.assertVisible(tile(page, DcisUiData.OPERATIVE_A1.toString()));
        LayoutRules.assertAbsent(tile(page, DcisUiData.OPERATIVE_B1.toString()));

        // htmx loads the list again on back and swaps it into the whole body: the full page, not the fragment.
        page.goBack();
        page.waitForURL(url -> !url.contains("q="));
        LayoutRules.assertVisible(tile(page, DcisUiData.OPERATIVE_B1.toString()));
        assertThat(page.locator("#dcis-main")).hasCount(1);
        assertThat(page.locator("#dcis-results")).hasCount(1);
        assertThat(page.locator("form.dcis-filter")).hasCount(1);
        assertThat(page.evaluate("() => window.dcisMarker")).isEqualTo("same-document");
    }

    @Test
    void aNewDateOfTheReportReloadsTheNoteTile() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, "/reports/new");
        // The note select box is searchable (ADR-034): the visible control stands for the hidden select box. Change
        // of this old test approved by the user on 2026-12-23.
        LayoutRules.assertVisible(page.locator(NOTE_CONTROL));

        // The date reloads the options of the note; after that swap the note select reloads its tile.
        Request tile = page.waitForRequest(request -> request.url().contains(NOTE_TILE),
                () -> page.locator("#f-date").fill("2026-12-01T10:00"));

        assertThat(tile.method()).isEqualTo("GET");
    }

    @Test
    void aFailedReloadOfTheNoteOptionsKeepsTheNoteTile() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, "/reports/new");
        // The note select box is searchable (ADR-034): the visible control stands for the hidden select box. Change
        // of this old test approved by the user on 2026-12-23.
        LayoutRules.assertVisible(page.locator(NOTE_CONTROL));
        page.route("**/reports/note-options**", route -> route.fulfill(new Route.FulfillOptions().setStatus(500)));
        List<String> tiles = new CopyOnWriteArrayList<>();
        page.onRequest(request -> {
            if (request.url().contains(NOTE_TILE)) {
                tiles.add(request.url());
            }
        });

        // The options request fails, so htmx swaps nothing and the note select must not reload its tile.
        Response options = page.waitForResponse(response -> response.url().contains("/reports/note-options"),
                () -> page.locator("#f-date").fill("2026-12-01T10:00"));
        page.waitForTimeout(QUIET_MILLIS);

        assertThat(options.status()).isEqualTo(500);
        assertThat(tiles).isEmpty();
    }

    @Test
    void anHtmxRequestWithoutSessionLeadsToTheHomePageWithTheLoginNotice() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, "/reports/" + DcisUiData.REPORT);
        LayoutRules.assertVisible(page.getByText(DcisUiData.REPORT_NAME).first());
        List<Response> answers = new CopyOnWriteArrayList<>();
        page.onResponse(response -> {
            if (response.request().headers().containsKey("hx-request")) {
                answers.add(response);
            }
        });

        // The session ends: the browser forgets its cookies. The History tab then sends an htmx request.
        page.context().clearCookies();
        Response home = page.waitForResponse(response -> response.url().equals(url(LOGIN_REQUIRED_HOME)),
                () -> page.locator("#dcis-tab-history").click());

        // The DCIS answers the htmx request with 401 and HX-Redirect, which htmx follows even though the layout
        // default swaps nothing for a 4xx answer; the browser loads the whole home page with the notice.
        assertThat(answers).as("the htmx requests").isNotEmpty();
        Response refused = answers.get(0);
        assertThat(refused.status()).isEqualTo(401);
        assertThat(refused.headers().get("hx-redirect")).isEqualTo(LOGIN_REQUIRED_HOME);
        assertThat(home.status()).isEqualTo(200);
        LayoutRules.assertVisible(page.locator(LOGIN_REQUIRED_NOTICE));
        assertThat(page.locator("#dcis-tab-history")).hasCount(0);
    }

    private static Locator tile(final Page page, final String operative) {
        return page.locator("a.dcis-tile[href$='" + OPERATIVE + operative + "']");
    }
}
