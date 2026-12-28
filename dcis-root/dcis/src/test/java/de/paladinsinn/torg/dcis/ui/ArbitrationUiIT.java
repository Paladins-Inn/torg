/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static de.paladinsinn.torg.core.test.ui.UiDevice.PHONE;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The arbitrations in a real browser (ADR-060, ADR-058): the button "Request arbitration" on the debrief shows for the
 * handler whose operative was debriefed and not for another handler; the handler starts the arbitration, and the
 * admin records the judgment, each with a toast. The test removes the arbitrations about the debrief of the UI data,
 * because {@link DcisUiData} does not know them.
 */
class ArbitrationUiIT extends DcisUiTestSupport {
    private static final String START = "[data-dcis-arbitration-start='debrief']";
    private static final Pattern DETAIL = Pattern.compile("/arbitrations/([0-9a-f-]{36})");

    @Autowired
    private JdbcTemplate jdbc;

    @AfterEach
    void removeArbitrations() {
        for (UUID id : jdbc.queryForList("SELECT id FROM dcis_arbitration WHERE subject_id = ?", UUID.class,
                DcisUiData.DEBRIEF)) {
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", id);
            jdbc.update("DELETE FROM dcis_arbitration WHERE id = ?", id);
        }
    }

    @Test
    void onlyTheInvolvedHandlerSeesTheButtonOnTheDebrief() {
        Page involved = open(DcisPersonas.HANDLER_A, DESKTOP, "/debriefs/" + DcisUiData.DEBRIEF);
        LayoutRules.assertVisible(involved.locator(START));
        assertThat(involved.locator(START)).hasAttribute("href",
                Pattern.compile(".*/arbitrations/new\\?type=DEBRIEF&id=" + DcisUiData.DEBRIEF));

        Page other = open(DcisPersonas.HANDLER_B, DESKTOP, "/debriefs/" + DcisUiData.DEBRIEF);
        LayoutRules.assertAbsent(other.locator(START));

        Page phone = open(DcisPersonas.HANDLER_A, PHONE, "/debriefs/" + DcisUiData.DEBRIEF);
        LayoutRules.assertVisible(phone.locator(START));
        LayoutRules.assertNoHorizontalOverflow(phone);
    }

    @Test
    void theHandlerStartsAnArbitrationAndTheAdminConcludesIt() {
        Page handler = open(DcisPersonas.HANDLER_A, DESKTOP, "/debriefs/" + DcisUiData.DEBRIEF);
        handler.locator(START).click();
        handler.waitForURL(url -> url.contains("/arbitrations/new"));
        handler.locator("#arb-name").fill("SYN-UI-Arbitration");
        handler.locator("#arb-claim-input").fill("SYN-UI claim about the debrief.");
        handler.locator("form:has(#arb-name) button[type=submit]").click();

        handler.waitForURL(url -> !url.contains("/new") && !url.contains("/edit"));
        LayoutRules.assertVisible(handler.locator("#dcis-toast-container [data-torg-toast-code='arbitration-saved']"));
        assertThat(handler.locator("h1")).containsText("SYN-UI-Arbitration");
        assertThat(handler.locator("#arb-status")).hasText("Active");
        LayoutRules.assertAbsent(handler.locator("#arb-conclude-form"));
        Matcher detail = DETAIL.matcher(handler.url());
        assertThat(detail.find()).isTrue();
        String path = "/arbitrations/" + detail.group(1);

        Page admin = open(DcisPersonas.ADMIN, DESKTOP, path);
        admin.locator("#arb-judgment-input").fill("SYN-UI judgment.");
        admin.locator("#arb-conclude-form button[type=submit]").click();

        admin.waitForURL(url -> !url.contains("/new") && !url.contains("/edit"));
        LayoutRules.assertVisible(admin.locator("#dcis-toast-container [data-torg-toast-code='arbitration-concluded']"));
        assertThat(admin.locator("#arb-status")).hasText("Concluded");
        assertThat(admin.locator("#arb-judgment-text")).containsText("SYN-UI judgment.");
        LayoutRules.assertNoHorizontalOverflow(admin);
    }
}
