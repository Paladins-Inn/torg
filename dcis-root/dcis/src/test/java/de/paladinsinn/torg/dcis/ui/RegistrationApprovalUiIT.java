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

import java.util.UUID;
import java.util.stream.Stream;

import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;

/**
 * The mutual approval of registrations in the UI (ADR-058): the owner of the operative and the commander each consent,
 * so the confirm control is shown to the side that has not consented yet, and to {@code JUDGE} and {@code ADMIN};
 * {@code ORGA} never confirms. A confirmation writes a {@code private} entry in the history of the operative, which the
 * owner sees and another handler does not (ADR-053).
 *
 * <p>The expected results come from {@code BriefingVisibility.canConfirm}, {@code ReportQuery.awaitingOwnerConsent},
 * and the data-object pages {@code _data-objects-briefings.adoc} and {@code _data-objects-history.adoc}. This class
 * adds two briefings of the commander: one with a registration of operative A1 by its owner and of operative A2 by the
 * commander, and one with a registration of A2 by the commander that handler A confirms. It adds a report with a
 * registration of A2 by the commander: handler A may not read the report yet and gives the consent on its narrow page.
 * It also adds a {@code public} entry on A2, the known entry of its history. The rows carry the id prefix of the UI
 * data and are removed with it, together with the entries that the confirmation writes (their creator is a profile of
 * a persona).</p>
 */
class RegistrationApprovalUiIT extends DcisUiTestSupport {
    private static final String TEAM_TAB = "#dcis-tab-team";
    private static final String HISTORY_TAB = "#dcis-tab-history";
    private static final String HISTORY = "#dcis-history";
    private static final String ENTRY_TEXT = HISTORY + " td.torg-history-text";
    private static final String CREATED = "2026-01-01T00:00:00Z";

    /** The briefing with a registration of A1 by its owner and a registration of A2 by the commander. */
    private static final UUID BRIEFING_TWO_SIDES = UUID.fromString("9a000000-0000-4000-8004-000000000011");
    /** The briefing with a registration of A2 by the commander, which handler A confirms. */
    private static final UUID BRIEFING_TO_CONFIRM = UUID.fromString("9a000000-0000-4000-8004-000000000012");
    private static final UUID PUBLIC_ENTRY_OF_A2 = UUID.fromString("9a000000-0000-4000-8007-000000000031");
    /** The report with a registration of A2 by the commander: handler A may not read it yet. */
    private static final UUID REPORT_TO_CONFIRM = UUID.fromString("9a000000-0000-4000-8006-000000000011");
    private static final String REPORT_TO_CONFIRM_NAME = "SYN-UI-Report Consent";
    private static final String PUBLIC_TEXT_OF_A2 = "SYN-UI public entry of operative A2";

    @BeforeAll
    static void insertRegistrations(@Autowired final JdbcTemplate jdbc) {
        // Removed with the UI data: every id starts with the prefix of the UI data.
        insertBriefing(jdbc, BRIEFING_TWO_SIDES, "2026-02-22T18:00:00Z", "SYN-UI-Table Consents");
        insertRegistration(jdbc, BRIEFING_TWO_SIDES, DcisUiData.OPERATIVE_A1, true, false);
        insertRegistration(jdbc, BRIEFING_TWO_SIDES, DcisUiData.OPERATIVE_A2, false, true);
        insertBriefing(jdbc, BRIEFING_TO_CONFIRM, "2026-03-01T18:00:00Z", "SYN-UI-Table Confirmation");
        insertRegistration(jdbc, BRIEFING_TO_CONFIRM, DcisUiData.OPERATIVE_A2, false, true);
        jdbc.update("INSERT INTO dcis_report (id, version, created, modified, name, commander_profile_id, faction_slug,"
                        + " report_date, success) VALUES (?, 0, ?::timestamptz, ?::timestamptz, ?, ?, ?,"
                        + " ?::timestamptz, ?)",
                REPORT_TO_CONFIRM, CREATED, CREATED, REPORT_TO_CONFIRM_NAME, DcisUiData.PROFILE_COMMANDER,
                DcisUiData.FACTION_SLUG, "2026-01-23T20:00:00Z", "SUCCESS");
        jdbc.update("INSERT INTO dcis_report_participant (report_id, operative_id, status, owner_consent,"
                + " commander_consent) VALUES (?, ?, 'TENTATIVE', false, true)", REPORT_TO_CONFIRM,
                DcisUiData.OPERATIVE_A2);
        jdbc.update("INSERT INTO history_entry (id, owner_type, owner_id, creator_profile_id, type, data, created,"
                        + " modified) VALUES (?, 'OPERATIVE', ?, ?, 'PUBLIC', ?, ?::timestamptz, ?::timestamptz)",
                PUBLIC_ENTRY_OF_A2, DcisUiData.OPERATIVE_A2, DcisUiData.PROFILE_HANDLER_A, PUBLIC_TEXT_OF_A2, CREATED,
                CREATED);
    }

    private static void insertBriefing(final JdbcTemplate jdbc, final UUID id, final String sessionDate,
                                       final String location) {
        jdbc.update("INSERT INTO dcis_briefing (id, version, created, modified, mission_id, faction_slug,"
                        + " commander_profile_id, session_date, location)"
                        + " VALUES (?, 0, ?::timestamptz, ?::timestamptz, ?, ?, ?, ?::timestamptz, ?)",
                id, CREATED, CREATED, DcisUiData.MISSION, DcisUiData.FACTION_SLUG, DcisUiData.PROFILE_COMMANDER,
                sessionDate, location);
    }

    private static void insertRegistration(final JdbcTemplate jdbc, final UUID briefing, final UUID operative,
                                           final boolean ownerConsent, final boolean commanderConsent) {
        jdbc.update("INSERT INTO dcis_briefing_participant (briefing_id, operative_id, status, owner_consent,"
                + " commander_consent) VALUES (?, ?, 'TENTATIVE', ?, ?)", briefing, operative, ownerConsent,
                commanderConsent);
    }

    static Stream<Arguments> confirmControl() {
        return Stream.of(
                // A1 was registered by its owner, A2 by the commander: each side confirms the other's registration.
                Arguments.of(DcisPersonas.COMMANDER, DcisUiData.OPERATIVE_A1, DcisUiData.OPERATIVE_A1_NAME, true),
                Arguments.of(DcisPersonas.COMMANDER, DcisUiData.OPERATIVE_A2, DcisUiData.OPERATIVE_A2_NAME, false),
                Arguments.of(DcisPersonas.HANDLER_A, DcisUiData.OPERATIVE_A1, DcisUiData.OPERATIVE_A1_NAME, false),
                Arguments.of(DcisPersonas.HANDLER_A, DcisUiData.OPERATIVE_A2, DcisUiData.OPERATIVE_A2_NAME, true),
                // JUDGE and ADMIN confirm always, ORGA never.
                Arguments.of(DcisPersonas.JUDGE, DcisUiData.OPERATIVE_A1, DcisUiData.OPERATIVE_A1_NAME, true),
                Arguments.of(DcisPersonas.JUDGE, DcisUiData.OPERATIVE_A2, DcisUiData.OPERATIVE_A2_NAME, true),
                Arguments.of(DcisPersonas.ADMIN, DcisUiData.OPERATIVE_A2, DcisUiData.OPERATIVE_A2_NAME, true),
                Arguments.of(DcisPersonas.ORGA, DcisUiData.OPERATIVE_A1, DcisUiData.OPERATIVE_A1_NAME, false),
                Arguments.of(DcisPersonas.ORGA, DcisUiData.OPERATIVE_A2, DcisUiData.OPERATIVE_A2_NAME, false));
    }

    @ParameterizedTest(name = "{0}: confirm control of {2} shown = {3}")
    @MethodSource
    void confirmControl(final Persona persona, final UUID operative, final String name, final boolean expected) {
        Page page = openTeam(persona, BRIEFING_TWO_SIDES);

        // The tile of the operative is the known entry: the team is loaded, whatever the control shows.
        LayoutRules.assertVisible(participant(page, operative, name));
        Locator control = confirmControl(page, operative);
        if (expected) {
            LayoutRules.assertVisible(control);
        } else {
            LayoutRules.assertAbsent(control);
        }
    }

    @Test
    void theConfirmationOfTheOwnerIsInTheHistoryOfTheOperativeForTheOwnerOnly() {
        Page page = openTeam(DcisPersonas.HANDLER_A, BRIEFING_TO_CONFIRM);
        LayoutRules.assertVisible(participant(page, DcisUiData.OPERATIVE_A2, DcisUiData.OPERATIVE_A2_NAME));
        confirmControl(page, DcisUiData.OPERATIVE_A2).locator("button[type='submit']").click();
        // The commander consented by registering: the consent of the owner confirms, so the reloaded page has no
        // control any more, and the tile stays on the team.
        LayoutRules.assertAbsent(confirmControl(page, DcisUiData.OPERATIVE_A2));
        page.locator(TEAM_TAB).click();
        LayoutRules.assertVisible(participant(page, DcisUiData.OPERATIVE_A2, DcisUiData.OPERATIVE_A2_NAME));
        String text = "Confirmed the registration for briefing " + BRIEFING_TO_CONFIRM;

        Page owner = openHistory(DcisPersonas.HANDLER_A, "/operative/" + DcisUiData.OPERATIVE_A2);
        LayoutRules.assertVisible(entry(owner, PUBLIC_TEXT_OF_A2));
        LayoutRules.assertVisible(entry(owner, text));

        Page otherHandler = openHistory(DcisPersonas.HANDLER_B, "/operative/" + DcisUiData.OPERATIVE_A2);
        LayoutRules.assertVisible(entry(otherHandler, PUBLIC_TEXT_OF_A2));
        LayoutRules.assertAbsent(entry(otherHandler, text));
    }

    static Stream<Arguments> consentOnTheNarrowReportPage() {
        return Stream.of(
                // The owner of A2 may not read the report yet, but gives the consent on the narrow page.
                Arguments.of(DcisPersonas.HANDLER_A, true),
                Arguments.of(DcisPersonas.HANDLER_B, false));
    }

    @ParameterizedTest(name = "{0}: consent of A2 on the narrow report page shown = {1}")
    @MethodSource
    void consentOnTheNarrowReportPage(final Persona persona, final boolean expected) {
        Page page = open(persona, DESKTOP, "/reports/" + REPORT_TO_CONFIRM);

        // The name of the report is the known entry of the narrow page.
        LayoutRules.assertVisible(page.getByText(REPORT_TO_CONFIRM_NAME, new Page.GetByTextOptions().setExact(true)));
        Locator control = page.locator("#dcis-awaiting-consent form[action$='/team/" + DcisUiData.OPERATIVE_A2
                + "/confirm']");
        if (!expected) {
            LayoutRules.assertAbsent(control);
            return;
        }
        LayoutRules.assertVisible(control);

        // The consent of the owner completes the registration: the report opens with its team for the owner.
        control.locator("button[type='submit']").click();
        LayoutRules.assertVisible(participant(page, DcisUiData.OPERATIVE_A2, DcisUiData.OPERATIVE_A2_NAME));
        LayoutRules.assertAbsent(page.locator("#dcis-awaiting-consent"));
    }

    private Page openTeam(final Persona persona, final UUID briefing) {
        Page page = open(persona, DESKTOP, "/briefings/" + briefing);
        page.locator(TEAM_TAB).click();
        return page;
    }

    private Page openHistory(final Persona persona, final String path) {
        Page page = open(persona, DESKTOP, path);
        page.locator(HISTORY_TAB).click();
        // The tab loads the fragment with HTMX, once.
        LayoutRules.assertVisible(page.locator(HISTORY));
        return page;
    }

    private static Locator participant(final Page page, final UUID operative, final String name) {
        return page.locator("#dcis-pane-team a.dcis-participant-tile[href$='/operative/" + operative + "']")
                .filter(new Locator.FilterOptions().setHasText(name));
    }

    private static Locator confirmControl(final Page page, final UUID operative) {
        return page.locator("#dcis-pane-team form[action$='/confirm']").filter(new Locator.FilterOptions()
                .setHas(page.locator("input[name='operative'][value='" + operative + "']")));
    }

    private static Locator entry(final Page page, final String text) {
        return page.locator(ENTRY_TEXT).filter(new Locator.FilterOptions().setHasText(text));
    }
}
