/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationDraft;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;

import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The contrast of controls and links in the DCIS theme (ADR-029, ADR-058, concept {@code accessability.adoc}): text
 * fields, select boxes, and check boxes have the control border of at least 3:1 (A11Y-17), and links in the system
 * information bar are dark on its warning background (A11Y-35). The ratios are recorded in the concept.
 */
class ControlContrastUiIT extends DcisUiTestSupport {
    /** The control border --dcis-control-border. */
    private static final String CONTROL_BORDER = "rgba(60, 45, 25, 0.62)";
    private static final SystemInformationCaller ADMIN = new SystemInformationCaller("ui-admin", true);

    @Autowired
    private SystemInformationCommand command;

    @AfterEach
    void withdraw() {
        command.withdraw(ADMIN);
    }

    private static String border(final Locator control) {
        return (String) control.evaluate("el => getComputedStyle(el).borderTopColor");
    }

    @Test
    void textFieldsSelectBoxesAndCheckBoxesHaveTheControlBorder() {
        Page page = open(DcisPersonas.ORGA, DESKTOP, "/missions/new");
        Locator published = page.locator("#f-published");
        published.uncheck();

        assertThat(border(page.locator("#f-name"))).isEqualTo(CONTROL_BORDER);
        assertThat(border(page.locator("#f-description"))).isEqualTo(CONTROL_BORDER);
        assertThat(border(published)).isEqualTo(CONTROL_BORDER);
        assertThat(border(open(DcisPersonas.ANONYMOUS, DESKTOP, "/operative")
                .locator("#dcis-main select.form-select").first())).isEqualTo(CONTROL_BORDER);
    }

    @Test
    void aLinkInTheSystemInformationBarIsDark() {
        command.publish(new SystemInformationDraft(Map.of("en", "SYN-UI-Maintenance, see [SYN-UI-Plan](/articles/"
                + "changelog)."), null, null), ADMIN);

        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, "/operative");
        Locator link = page.locator("#torg-system-information a");
        LayoutRules.assertVisible(link);

        assertThat(link.evaluate("el => getComputedStyle(el).color")).isEqualTo("rgb(33, 37, 41)");
    }
}
