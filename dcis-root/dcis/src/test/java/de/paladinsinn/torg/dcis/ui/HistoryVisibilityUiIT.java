/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.Persona;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.stream.Stream;

import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The role matrix of the history entries (ADR-053, ADR-058): which entry types a persona sees in the History tab of an
 * operative and of a report.
 *
 * <p>The expected results come from {@code _data-objects-history.adoc} and from {@code HistoryService}: {@code public}
 * entries are visible to everyone who may open the data object, {@code private} entries to {@code ADMIN},
 * {@code JUDGE}, {@code ORGA}, the creator of the entry, and the user who controls the data object, and
 * {@code secret} entries to {@code ADMIN}, {@code JUDGE}, and {@code ORGA} only. The controller of an operative is its
 * owner (handler A), the controller of the report is its commander. {@link DcisUiData} lets the controller create the
 * entries, so this class adds one {@code private} entry per data object that a user creates who does not control it,
 * to tell the creator from the controller. Each type appears in rows that show it and in rows that hide it; a row
 * checks the {@code public} entry of the same list first, so an absent entry is not an empty list.</p>
 *
 * <p>A report is not public: the anonymous visitor is led to the home page with the notification that a login is needed
 * ({@code web-home.adoc}), and a handler without a confirmed operative on the report gets only the registration page
 * with its basic data. Both have no history of it ({@code _data-objects-reports.adoc}).</p>
 */
class HistoryVisibilityUiIT extends DcisUiTestSupport {
    private static final String HISTORY_TAB = "#dcis-tab-history";
    private static final String HISTORY = "#dcis-history";
    private static final String ENTRY_TEXT = HISTORY + " td.torg-history-text";
    private static final String PUBLIC = "public";
    private static final String PRIVATE = "private";
    private static final String SECRET = "secret";
    private static final String OPERATIVE_KIND = "operative";
    private static final String REPORT_KIND = "report";
    /** The manual {@code private} entry of handler B on the operative of handler A: creator, but not controller. */
    private static final String PRIVATE_OF_HANDLER_B = "SYN-UI private entry of handler B on the operative";
    /** The manual {@code private} entry of handler A on the report: creator, but not controller. */
    private static final String PRIVATE_OF_HANDLER_A = "SYN-UI private entry of handler A on the report";

    @BeforeAll
    static void insertEntriesOfOtherCreators(@Autowired final JdbcTemplate jdbc) {
        // Removed with the UI data: the id starts with the prefix of the UI data.
        insertPrivateEntry(jdbc, "9a000000-0000-4000-8007-000000000021", "OPERATIVE", DcisUiData.OPERATIVE_A1,
                DcisUiData.PROFILE_HANDLER_B, PRIVATE_OF_HANDLER_B);
        insertPrivateEntry(jdbc, "9a000000-0000-4000-8007-000000000022", "REPORT", DcisUiData.REPORT,
                DcisUiData.PROFILE_HANDLER_A, PRIVATE_OF_HANDLER_A);
    }

    private static void insertPrivateEntry(final JdbcTemplate jdbc, final String id, final String ownerType,
                                           final UUID owner, final UUID creator, final String data) {
        OffsetDateTime created = OffsetDateTime.of(2026, 1, 5, 12, 0, 0, 0, ZoneOffset.UTC);
        jdbc.update("INSERT INTO history_entry (id, owner_type, owner_id, creator_profile_id, type, data, created,"
                        + " modified) VALUES (?::uuid, ?, ?, ?, 'PRIVATE', ?, ?, ?)",
                id, ownerType, owner, creator, data, created, created);
    }

    private static Stream<Arguments> rows(final Object[][] personasAndVisibleTypes) {
        return Stream.of(personasAndVisibleTypes).flatMap(row -> Stream.of(PUBLIC, PRIVATE, SECRET)
                .map(type -> Arguments.of(row[0], type, ((String) row[1]).contains(type))));
    }

    static Stream<Arguments> operativeEntries() {
        // Handler A owns and created the entries of the operative; handler B created one private entry.
        return rows(new Object[][] {
                {DcisPersonas.ANONYMOUS, PUBLIC},
                {DcisPersonas.HANDLER_A, PUBLIC + PRIVATE},
                {DcisPersonas.HANDLER_B, PUBLIC},
                {DcisPersonas.COMMANDER, PUBLIC},
                {DcisPersonas.ORGA, PUBLIC + PRIVATE + SECRET},
                {DcisPersonas.JUDGE, PUBLIC + PRIVATE + SECRET},
                {DcisPersonas.ADMIN, PUBLIC + PRIVATE + SECRET}});
    }

    @ParameterizedTest(name = "{0}: {1} entry of the operative shown = {2}")
    @MethodSource
    void operativeEntries(final Persona persona, final String type, final boolean expected) {
        Page page = openHistory(persona, "/operative/" + DcisUiData.OPERATIVE_A1);

        assertEntry(page, OPERATIVE_KIND, "SYN-UI " + type + " entry of the operative", expected);
    }

    static Stream<Arguments> creatorOfAnOperativeEntry() {
        return Stream.of(
                // The creator sees the own private entry, without controlling the operative.
                Arguments.of(DcisPersonas.HANDLER_B, true),
                // The controller sees it as well, and the managers.
                Arguments.of(DcisPersonas.HANDLER_A, true),
                Arguments.of(DcisPersonas.ADMIN, true),
                Arguments.of(DcisPersonas.COMMANDER, false),
                Arguments.of(DcisPersonas.ANONYMOUS, false));
    }

    @ParameterizedTest(name = "{0}: private entry of handler B on the operative shown = {1}")
    @MethodSource
    void creatorOfAnOperativeEntry(final Persona persona, final boolean expected) {
        Page page = openHistory(persona, "/operative/" + DcisUiData.OPERATIVE_A1);

        assertEntry(page, OPERATIVE_KIND, PRIVATE_OF_HANDLER_B, expected);
    }

    static Stream<Arguments> reportEntries() {
        // The commander controls the report and created its entries; handler A sees it as handler of a confirmed
        // operative and created one private entry.
        return rows(new Object[][] {
                {DcisPersonas.HANDLER_A, PUBLIC},
                {DcisPersonas.COMMANDER, PUBLIC + PRIVATE},
                {DcisPersonas.ORGA, PUBLIC + PRIVATE + SECRET},
                {DcisPersonas.JUDGE, PUBLIC + PRIVATE + SECRET},
                {DcisPersonas.ADMIN, PUBLIC + PRIVATE + SECRET}});
    }

    @ParameterizedTest(name = "{0}: {1} entry of the report shown = {2}")
    @MethodSource
    void reportEntries(final Persona persona, final String type, final boolean expected) {
        Page page = openHistory(persona, "/reports/" + DcisUiData.REPORT);

        assertEntry(page, REPORT_KIND, "SYN-UI " + type + " entry of the report", expected);
    }

    /**
     * The rows show who sees the private entry of handler A on the report. The case that the entry stays hidden is
     * covered by the row {@code HANDLER_A / private = false} of {@code reportEntries}: handler A does not see the
     * private entries of the commander, who created them.
     */
    static Stream<Arguments> creatorOfAReportEntry() {
        return Stream.of(
                // The creator sees the own private entry, without controlling the report.
                Arguments.of(DcisPersonas.HANDLER_A, true),
                // The controller sees it as well, and the managers.
                Arguments.of(DcisPersonas.COMMANDER, true),
                Arguments.of(DcisPersonas.ORGA, true));
    }

    @ParameterizedTest(name = "{0}: private entry of handler A on the report shown = {1}")
    @MethodSource
    void creatorOfAReportEntry(final Persona persona, final boolean expected) {
        Page page = openHistory(persona, "/reports/" + DcisUiData.REPORT);

        assertEntry(page, REPORT_KIND, PRIVATE_OF_HANDLER_A, expected);
    }

    @Test
    void handlerWithoutRegistrationSeesNoHistoryOfTheReport() {
        // Handler B has no confirmed operative on the report, so the page offers only the registration of an operative
        // with the basic data of the report (ReportVisibility).
        Page page = open(DcisPersonas.HANDLER_B, DESKTOP, "/reports/" + DcisUiData.REPORT);

        LayoutRules.assertVisible(page.getByText(DcisUiData.REPORT_NAME));
        LayoutRules.assertAbsent(page.locator(HISTORY_TAB));
        LayoutRules.assertAbsent(page.locator(ENTRY_TEXT));
    }

    @Test
    void anonymousVisitorGetsTheLoginNoticeInsteadOfTheReport() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, "/reports/" + DcisUiData.REPORT);

        // The notification is the known entry of the home page; its twin is a row of CommanderActivitiesUiIT.
        LayoutRules.assertVisible(page.locator(LOGIN_REQUIRED_NOTICE));
        // dcis.js removes the parameter notice from the address once the page shows the notification.
        assertThat(page.url()).as("the final page").isEqualTo(url("/"));
        LayoutRules.assertAbsent(page.getByText(DcisUiData.REPORT_NAME));
        LayoutRules.assertAbsent(page.locator(HISTORY_TAB));
        LayoutRules.assertAbsent(page.locator(ENTRY_TEXT));
    }

    private Page openHistory(final Persona persona, final String path) {
        Page page = open(persona, DESKTOP, path);
        page.locator(HISTORY_TAB).click();
        // The tab loads the fragment with HTMX, once.
        LayoutRules.assertVisible(page.locator(HISTORY));
        return page;
    }

    private static void assertEntry(final Page page, final String kind, final String text, final boolean expected) {
        // The public entry of the same list is the known entry that proves that the list is loaded.
        LayoutRules.assertVisible(entry(page, "SYN-UI public entry of the " + kind));
        Locator gated = entry(page, text);
        if (expected) {
            LayoutRules.assertVisible(gated);
        } else {
            LayoutRules.assertAbsent(gated);
        }
    }

    private static Locator entry(final Page page, final String text) {
        return page.locator(ENTRY_TEXT).filter(new Locator.FilterOptions().setHasText(text));
    }
}
