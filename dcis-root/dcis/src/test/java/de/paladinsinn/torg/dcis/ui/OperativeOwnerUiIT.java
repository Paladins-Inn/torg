/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import de.paladinsinn.torg.core.test.ui.UiSelects;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The owner of an operative in the browser (ADR-041, ADR-058): a judge sees the player of an operative, and a judge
 * and an orga assign an operative to a handler on the page "Assign a new owner"; a handler gets no such action. The
 * owner deletes, reactivates, and renames the own operative on every device. The operative without owner is inserted by this class with an id of the UI data, so the clean-up of the UI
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

    /** With more than 20 profiles the select box becomes a searchable picker (ADR-034); the helper operates both. */
    private static void chooseHandlerB(final Page page) {
        Locator owner = page.locator("#f-owner");
        String id = DcisUiData.PROFILE_HANDLER_B.toString();
        UiSelects.choose(owner, owner.locator("option[value='" + id + "']").textContent().strip());
        assertThat(UiSelects.chosenValues(owner)).containsExactly(id);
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
        chooseHandlerB(page);
        page.locator("#dcis-main form button[type=submit]").click();
        page.waitForURL(url -> url.endsWith(OPERATIVE + OWNERLESS));

        LayoutRules.assertVisible(page.locator(FACTS).getByText(DcisPersonas.HANDLER_B.displayName()));
        LayoutRules.assertVisible(page.locator("a[href$='" + OPERATIVE + OWNERLESS + "/owner']"));
        assertThat(jdbc.queryForObject("SELECT owner_profile_id FROM dcis_operative WHERE id = ?", UUID.class,
                OWNERLESS)).isEqualTo(DcisUiData.PROFILE_HANDLER_B);
    }

    @Test
    void anOrgaAssignsAndFindsTheOwnerByTheUuidOfTheHistory() {
        Page page = open(DcisPersonas.ORGA, DESKTOP, OPERATIVE + OWNERLESS + "/owner");
        chooseHandlerB(page);
        page.locator("#dcis-main form button[type=submit]").click();
        page.waitForURL(url -> url.endsWith(OPERATIVE + OWNERLESS));

        page.locator("#dcis-tab-history").click();
        Locator link = page.locator("#dcis-history a[href$='?text=" + DcisUiData.PROFILE_HANDLER_B + "']");
        LayoutRules.assertVisible(link);
        link.click();

        // The profile of handler B is not publicly visible: the orga finds it, but gets no link to it.
        Locator rows = page.locator("#torg-up-results tbody tr");
        LayoutRules.assertVisible(rows.getByText(DcisPersonas.HANDLER_B.displayName()));
        assertThat(rows.count()).isOne();
        LayoutRules.assertAbsent(page.locator("#torg-up-results a[href$='" + DcisUiData.PROFILE_HANDLER_B + "']"));
    }

    @Test
    void aHandlerGetsNoActionToAssignAnOwner() {
        Page page = open(DcisPersonas.HANDLER_A, DESKTOP, OPERATIVE + OWNERLESS);

        LayoutRules.assertVisible(page.locator(FACTS).getByText(OWNERLESS_NAME));
        LayoutRules.assertAbsent(page.locator("a[href$='" + OPERATIVE + OWNERLESS + "/owner']"));
    }

    @ParameterizedTest(name = "{0}: the owner deletes, reactivates, and renames")
    @EnumSource(UiDevice.class)
    void theOwnerDeletesReactivatesAndRenamesTheOwnOperative(final UiDevice device) {
        jdbc.update("UPDATE dcis_operative SET owner_profile_id = ?, description = 'SYN-UI secret' WHERE id = ?",
                DcisUiData.PROFILE_HANDLER_A, OWNERLESS);
        String pseudonym = "pseudonym-" + OWNERLESS.toString().replace("-", "");
        Page page = open(DcisPersonas.HANDLER_A, device, OPERATIVE + OWNERLESS);

        page.locator("[data-bs-target='#dcis-pseudonymize-modal']").click();
        Locator confirm = page.locator("#dcis-pseudonymize-modal button[type=submit]");
        LayoutRules.assertVisible(confirm);
        page.waitForNavigation(confirm::click);
        LayoutRules.assertVisible(page.locator(FACTS).getByText(pseudonym));
        LayoutRules.assertVisible(page.locator(FACTS).getByText(DcisPersonas.HANDLER_A.displayName()));
        LayoutRules.assertAbsent(page.getByText("SYN-UI secret"));
        LayoutRules.assertAbsent(page.locator("a[href$='" + OPERATIVE + OWNERLESS + "/edit']"));
        LayoutRules.assertNoHorizontalOverflow(page);

        page.waitForNavigation(() -> page.locator("form[action$='/reactivate'] button").click());
        page.locator("a[href$='" + OPERATIVE + OWNERLESS + "/edit']").click();
        page.waitForURL(url -> url.endsWith("/edit"));
        page.locator("#f-name").fill("Syn-Ui-Reborn");
        page.locator("#f-description").fill("SYN-UI a new life");
        page.waitForNavigation(() -> page.locator("#dcis-main form[enctype='multipart/form-data'] button[type=submit]")
                .first().click());

        LayoutRules.assertVisible(page.locator(FACTS).getByText("Syn-Ui-Reborn"));
        LayoutRules.assertVisible(page.getByText("SYN-UI a new life"));
        LayoutRules.assertNoHorizontalOverflow(page);
        assertThat(jdbc.queryForObject("SELECT owner_profile_id FROM dcis_operative WHERE id = ?", UUID.class,
                OWNERLESS)).isEqualTo(DcisUiData.PROFILE_HANDLER_A);
    }
}
