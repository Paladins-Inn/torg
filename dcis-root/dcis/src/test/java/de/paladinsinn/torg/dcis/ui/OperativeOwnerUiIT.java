/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The owner of an operative in the browser (ADR-041, ADR-058): a judge sees the player of an operative, and a judge
 * gives an active operative without owner the profile of a handler on the page "Assign a new owner"; ORGA gets no such
 * action. The operative without owner is inserted by this class with an id of the UI data, so the clean-up of the UI
 * data removes it as well.
 */
class OperativeOwnerUiIT extends DcisUiTestSupport {
    private static final String OPERATIVE = "/operative/";
    /** An operative without owner; its name sorts after the other operatives of the UI data. */
    private static final UUID OWNERLESS = UUID.fromString(DcisUiData.ID_PREFIX + "0000-4000-8099-000000000001");
    private static final String OWNERLESS_NAME = "SYN-UI-Z Ownerless Runner";
    private static final String FACTS = "dl.dcis-facts";

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void insertOwnerlessOperative() {
        jdbc.update("INSERT INTO dcis_operative (id, version, created, owner_profile_id, name, faction_slug, cosm_slug,"
                        + " occupation, xp, money) VALUES (?, 0, now(), NULL, ?, ?, 'core-earth', 'pilot', 0, 0)",
                OWNERLESS, OWNERLESS_NAME, DcisUiData.FACTION_SLUG);
    }

    @AfterEach
    void removeOwnerlessOperative() {
        jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", OWNERLESS);
        jdbc.update("DELETE FROM dcis_operative WHERE id = ?", OWNERLESS);
    }

    @Test
    void aJudgeSeesThePlayerOfAnOperative() {
        Page page = open(DcisPersonas.JUDGE, DESKTOP, OPERATIVE + DcisUiData.OPERATIVE_A1);

        LayoutRules.assertVisible(page.locator(FACTS).getByText(DcisUiData.OPERATIVE_A1_NAME));
        LayoutRules.assertVisible(page.locator(FACTS).getByText(DcisPersonas.HANDLER_A.displayName()));
        // The judge sees the player, but edits nothing.
        LayoutRules.assertAbsent(page.locator("a[href$='" + OPERATIVE + DcisUiData.OPERATIVE_A1 + "/edit']"));
    }

    @Test
    void aJudgeAssignsTheProfileOfAHandlerAsNewOwner() {
        Page page = open(DcisPersonas.JUDGE, DESKTOP, OPERATIVE + OWNERLESS);
        LayoutRules.assertVisible(page.locator(FACTS).getByText(OWNERLESS_NAME));

        page.locator("a[href$='" + OPERATIVE + OWNERLESS + "/owner']").click();
        page.waitForURL(url -> url.endsWith(OPERATIVE + OWNERLESS + "/owner"));
        LayoutRules.assertVisible(page.locator("#f-owner").locator("xpath=.."));
        // With more than 20 profiles the select box becomes a searchable picker (ADR-034); the form sends the value of
        // the select box either way.
        page.evaluate("id => { document.querySelector('#f-owner').value = id; }",
                DcisUiData.PROFILE_HANDLER_B.toString());
        page.locator("#dcis-main form button[type=submit]").click();
        page.waitForURL(url -> url.endsWith(OPERATIVE + OWNERLESS));

        LayoutRules.assertVisible(page.locator(FACTS).getByText(DcisPersonas.HANDLER_B.displayName()));
        LayoutRules.assertAbsent(page.locator("a[href$='" + OPERATIVE + OWNERLESS + "/owner']"));
        assertThat(jdbc.queryForObject("SELECT owner_profile_id FROM dcis_operative WHERE id = ?", UUID.class,
                OWNERLESS)).isEqualTo(DcisUiData.PROFILE_HANDLER_B);
    }

    @Test
    void orgaGetsNoActionToAssignAnOwner() {
        Page page = open(DcisPersonas.ORGA, DESKTOP, OPERATIVE + OWNERLESS);

        LayoutRules.assertVisible(page.locator(FACTS).getByText(OWNERLESS_NAME));
        Locator assign = page.locator("a[href$='" + OPERATIVE + OWNERLESS + "/owner']");
        LayoutRules.assertAbsent(assign);
    }
}
