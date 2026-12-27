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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static de.paladinsinn.torg.core.test.ui.UiDevice.PHONE;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The bar of the system information and the admin menu in a real browser (ADR-059, ADR-058): every visitor sees the bar
 * above the content while a message is current, nobody sees it without a message, and only the administrator sees the
 * admin menu and can delete the message with the confirmation dialog.
 */
class SystemInformationUiIT extends DcisUiTestSupport {
    private static final String BAR = "#torg-system-information";
    private static final String MENU = ".dcis-admin-menu a[href$='/admin/system-information']";
    private static final SystemInformationCaller ADMIN = new SystemInformationCaller("ui-admin", true);

    @Autowired
    private SystemInformationCommand command;

    @BeforeEach
    @AfterEach
    void withdraw() {
        command.withdraw(ADMIN);
    }

    private void publish() {
        command.publish(new SystemInformationDraft(Map.of("en", "SYN-UI-Maintenance **tonight**",
                "de", "SYN-UI-Wartung heute Nacht"), null, null), ADMIN);
    }

    @Test
    void everyVisitorSeesTheBarAboveTheContentOnEveryDevice() {
        publish();

        Page desktop = open(DcisPersonas.ANONYMOUS, DESKTOP, "/operative");
        Locator bar = desktop.locator(BAR);
        LayoutRules.assertVisible(bar);
        assertThat(bar).hasAttribute("role", "region");
        assertThat(bar).hasAttribute("aria-label", "System information");
        assertThat(bar).containsText("SYN-UI-Maintenance tonight");
        assertThat(bar.boundingBox().y).isLessThan(desktop.locator("#dcis-main").boundingBox().y);
        LayoutRules.assertNoHorizontalOverflow(desktop);

        Page phone = open(DcisPersonas.HANDLER_A, PHONE, "/operative");
        LayoutRules.assertVisible(phone.locator(BAR));
        LayoutRules.assertInsideViewport(phone.locator(BAR));
        LayoutRules.assertNoHorizontalOverflow(phone);
    }

    @Test
    void theBarStaysAtTheTopWhenThePageScrolls() {
        publish();
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, "/operative");
        page.evaluate("() => { document.body.style.minHeight = '4000px'; window.scrollTo(0, 1500); }");

        LayoutRules.assertVisible(page.locator(BAR));
        assertThat(page.locator(BAR).boundingBox().y).isLessThan(2.0);
    }

    @Test
    void withoutAMessageThereIsNoBar() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, "/operative");

        LayoutRules.assertAbsent(page.locator(BAR));
    }

    @Test
    void onlyTheAdministratorSeesTheAdminMenu() {
        LayoutRules.assertVisible(open(DcisPersonas.ADMIN, DESKTOP, "/operative").locator(MENU));
        LayoutRules.assertAbsent(open(DcisPersonas.ORGA, DESKTOP, "/operative").locator(MENU));
        LayoutRules.assertAbsent(open(DcisPersonas.HANDLER_A, DESKTOP, "/operative").locator(MENU));
        LayoutRules.assertAbsent(open(DcisPersonas.ANONYMOUS, DESKTOP, "/operative").locator(MENU));
    }

    @Test
    void theAdministratorCreatesAndDeletesTheMessageInTheBrowser() {
        Page page = open(DcisPersonas.ADMIN, DESKTOP, "/operative");
        page.locator(MENU).click();
        page.waitForURL(url -> url.endsWith("/admin/system-information"));
        page.locator("a:has-text('New system information')").first().click();
        page.locator("#system-information-text-en, textarea[name='texts[en]']").fill("SYN-UI-Created in the browser");
        page.locator("button[type=submit]:has-text('Save')").click();

        page.waitForURL(url -> url.contains("notice=system-information-saved"));
        LayoutRules.assertVisible(page.locator("#dcis-toast-container [data-torg-toast-code='system-information-saved']"));
        assertThat(page.locator(BAR)).containsText("SYN-UI-Created in the browser");

        page.locator("button:has-text('Delete')").first().click();
        page.locator("#system-information-delete-modal button[type=submit]").click();
        page.waitForURL(url -> url.contains("notice=system-information-deleted"));
        LayoutRules.assertVisible(page.locator("#dcis-toast-container [data-torg-toast-code='system-information-deleted']"));
        LayoutRules.assertAbsent(page.locator(BAR));
    }
}
