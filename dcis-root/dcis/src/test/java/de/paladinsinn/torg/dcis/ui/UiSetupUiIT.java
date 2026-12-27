/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Page;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The setup of the DCIS UI tests (ADR-058): a persona signs in through the real OIDC login of the DCIS against the
 * stand-in, sees the UI faction, and every page opens in a browser context of its own.
 */
class UiSetupUiIT extends DcisUiTestSupport {
    private static final String LOGIN_LINK = "a[href*='" + LOGIN_PATH + "']";
    private static final String FACTIONS = "/factions";
    private static final String NEW_FACTION_LINK = "a[href$='" + FACTIONS + "/new']";
    private static final String OTHER_FACTION = "delphi-council";

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void handlerASignsInAndSeesTheUiFaction() {
        Page page = open(DcisPersonas.HANDLER_A, DESKTOP, "/operative");

        assertThat(page.locator(LOGOUT_FORM).count()).isEqualTo(1);
        assertThat(page.locator("aside").textContent()).contains(DcisPersonas.HANDLER_A.displayName());
        assertThat(page.locator(FACTION_SELECT).inputValue()).isEqualTo(DcisUiData.FACTION_SLUG);
        assertThat(page.locator(".dcis-tile .card-title").allTextContents())
                .filteredOn(name -> name.strip().startsWith(DcisUiData.HANDLER_A_OPERATIVE_PREFIX))
                .hasSizeGreaterThanOrEqualTo(2);
    }

    @Test
    void freshContextPerTestHasNoSession() {
        // The title bar of the faction list offers a new faction to ORGA and ADMIN; the sidebar offers it to nobody.
        Page admin = open(DcisPersonas.ADMIN, DESKTOP, FACTIONS);

        assertThat(admin.locator(NEW_FACTION_LINK).count()).isEqualTo(1);
        assertThat(admin.locator(LOGIN_LINK).count()).isZero();

        Page anonymous = open(DcisPersonas.ANONYMOUS, DESKTOP, FACTIONS);

        assertThat(anonymous.locator(LOGIN_LINK).count()).isEqualTo(1);
        assertThat(anonymous.locator(LOGOUT_FORM).count()).isZero();
        assertThat(anonymous.locator(NEW_FACTION_LINK).count()).isZero();
    }

    @Test
    void removeDeletesTheNotesAndMissionsOfTheUiFactionAndKeepsSharedOnes() {
        String issuer = jdbc.queryForObject("SELECT issuer FROM torg_user_profile WHERE id = ?", String.class,
                DcisUiData.PROFILE_HANDLER_A);
        UUID ownNote = UUID.randomUUID();
        UUID sharedNote = UUID.randomUUID();
        UUID ownMission = UUID.randomUUID();
        UUID sharedMission = UUID.randomUUID();
        insertNote(ownNote, DcisUiData.FACTION_SLUG);
        insertNote(sharedNote, DcisUiData.FACTION_SLUG, OTHER_FACTION);
        insertMission(ownMission, DcisUiData.FACTION_SLUG);
        insertMission(sharedMission, DcisUiData.FACTION_SLUG, OTHER_FACTION);
        // A report of the UI faction that answers the note: the report goes before the note.
        jdbc.update("UPDATE dcis_report SET note_id = ? WHERE id = ?", ownNote, DcisUiData.REPORT);

        try {
            DcisUiData.remove(jdbc);

            assertThat(count("dcis_note_to_operatives", "id", ownNote)).isZero();
            assertThat(count("dcis_mission", "id", ownMission)).isZero();
            assertThat(count("dcis_mission_faction", "mission_id", ownMission)).isZero();
            assertThat(count("dcis_note_to_operatives", "id", sharedNote)).isEqualTo(1);
            assertThat(count("dcis_mission", "id", sharedMission)).isEqualTo(1);
            assertThat(jdbc.queryForList("SELECT faction_slug FROM dcis_note_to_operatives_faction WHERE note_id = ?",
                    String.class, sharedNote)).containsExactly(OTHER_FACTION);
            assertThat(jdbc.queryForList("SELECT faction_slug FROM dcis_mission_faction WHERE mission_id = ?",
                    String.class, sharedMission)).containsExactly(OTHER_FACTION);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM dcis_faction WHERE slug = ?", Long.class,
                    DcisUiData.FACTION_SLUG)).isZero();
        } finally {
            jdbc.update("DELETE FROM dcis_note_to_operatives WHERE id = ?", sharedNote);
            jdbc.update("DELETE FROM dcis_mission_faction WHERE mission_id = ?", sharedMission);
            jdbc.update("DELETE FROM dcis_mission WHERE id = ?", sharedMission);
            // The later tests of the class need the UI data again.
            DcisUiData.remove(jdbc);
            DcisUiData.insert(jdbc, issuer);
        }
    }

    private void insertNote(final UUID id, final String... factions) {
        jdbc.update("INSERT INTO dcis_note_to_operatives (id, version, created, name, description, publish_date,"
                + " start_date, period) VALUES (?, 0, now(), 'SYN-UI-Note', 'Invented note.', now(), now(), 'P1M')",
                id);
        for (String faction : factions) {
            jdbc.update("INSERT INTO dcis_note_to_operatives_faction (note_id, faction_slug) VALUES (?, ?)", id,
                    faction);
        }
    }

    private void insertMission(final UUID id, final String... factions) {
        jdbc.update("INSERT INTO dcis_mission (id, version, created, name, description, start_date, period, published,"
                + " success_criteria, good_success_criteria, outstanding_success_criteria) VALUES (?, 0, now(),"
                + " 'SYN-UI-Extra Mission', 'Invented mission.', now(), 'P1M', false, 'S', 'G', 'O')", id);
        for (String faction : factions) {
            jdbc.update("INSERT INTO dcis_mission_faction (mission_id, faction_slug) VALUES (?, ?)", id, faction);
        }
    }

    private long count(final String table, final String column, final UUID id) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE " + column + " = ?", Long.class, id);
    }
}
