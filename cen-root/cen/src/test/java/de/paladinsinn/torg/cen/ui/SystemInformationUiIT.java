/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.LoadState;
import de.paladinsinn.torg.cen.CenNewsData;
import de.paladinsinn.torg.cen.EditorNewsData;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationDraft;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.Persona;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The system information of CEN in the browser on every device (ADR-058, ADR-059, ADR-065, concept
 * {@code accessability.adoc}): the bar above the banner with readable colours, its place while the page scrolls, no
 * overlap with the banner, the ticker, the focus, and the action bar of the editor, the reflow at 320 CSS px, and the way
 * of a message through the admin pages.
 */
class SystemInformationUiIT extends CenUiTestSupport {
    private static final Persona ADMIN = new Persona("syn-ui-admin", "syn-ui-admin", "SYN UI Administrator",
            List.of("/cen/admin"));
    private static final Persona EDITOR = new Persona("syn-ui-editor", EditorNewsData.EDITOR, "SYN UI Editor",
            List.of("/cen/editor/" + EditorNewsData.FACTION));
    private static final SystemInformationCaller CORE = new SystemInformationCaller("syn-core", true);
    private static final String BAR = "#torg-system-information";
    private static final String HOME = "/?faction=" + CenNewsData.FACTION;
    private static final String MESSAGE = "SYN-SI **Maintenance** tonight, see the [status page](https://status.example.org)";
    /** A message of many lines, longer than the bar. */
    private static final String LONG = "SYN-SI line of a very long message.\n\n".repeat(20)
            + "[SYN-SI last link](https://status.example.org)";
    private static final int REFLOW_WIDTH = 320;
    private static final double MAX_BAR = 161;
    private static final double TOLERANCE = 1;
    /** The contrast of the text colour of an element to the background of the bar (WCAG 2.1, 1.4.3). */
    private static final String CONTRAST = "e => { const l = c => { const v = c.match(/[0-9.]+/g).slice(0, 3)"
            + ".map(x => x / 255).map(x => x <= 0.03928 ? x / 12.92 : ((x + 0.055) / 1.055) ** 2.4);"
            + " return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2]; };"
            + " const a = l(getComputedStyle(e).color);"
            + " const b = l(getComputedStyle(e.closest('.cen-system-information')).backgroundColor);"
            + " return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05); }";

    @Autowired
    private SystemInformationCommand command;
    @Autowired
    private SourcePersistencePort sources;
    @Autowired
    private ArticlePersistencePort articles;
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    @AfterEach
    void removeData() {
        command.withdraw(CORE);
        jdbc.update("DELETE FROM torg_system_information_text");
        jdbc.update("DELETE FROM torg_system_information");
        EditorNewsData.remove(jdbc);
    }

    private void publish(final String text) {
        command.publish(new SystemInformationDraft(Map.of("en", text), null, null), CORE);
    }

    private static double top(final Locator element) {
        return ((Number) element.evaluate("e => e.getBoundingClientRect().top")).doubleValue();
    }

    private static double bottom(final Locator element) {
        return ((Number) element.evaluate("e => e.getBoundingClientRect().bottom")).doubleValue();
    }

    /** Bootstrap scrolls smoothly to the focus; without it, the place is final at once. */
    private static void scrollAtOnce(final Page page) {
        page.evaluate("() => { document.documentElement.style.scrollBehavior = 'auto'; }");
    }

    private static void scrollTo(final Page page, final String position) {
        page.evaluate("() => window.scrollTo({top: " + position + ", behavior: 'instant'})");
    }

    /** The top element at the middle of an element is the element itself or a part of it, so nothing covers it. */
    private static boolean uncovered(final Locator element) {
        return (Boolean) element.evaluate("e => { const r = e.getBoundingClientRect();"
                + " const hit = document.elementFromPoint(r.left + r.width / 2, r.top + Math.min(r.height / 2, 10));"
                + " return hit !== null && (hit === e || e.contains(hit)); }");
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theBarStandsAboveTheBannerAndTheTickerOfThePublicPage(final UiDevice device) {
        publish(MESSAGE);
        Page page = open(device, HOME);
        Locator bar = page.locator(BAR);

        LayoutRules.assertVisible(bar);
        LayoutRules.assertInsideViewport(bar);
        assertThat(bar).hasAccessibleName("System information");
        assertThat(bar).containsText("SYN-SI Maintenance tonight");
        LayoutRules.assertNoHorizontalOverflow(page);
        assertThat(bottom(bar)).isLessThanOrEqualTo(top(page.locator(".cen-banner")) + TOLERANCE);
        assertThat(bottom(page.locator(".cen-banner"))).isLessThanOrEqualTo(top(page.locator(".cen-ticker"))
                + TOLERANCE);
        for (String text : List.of(".torg-system-information-text p", ".torg-system-information-text a", ".bi")) {
            assertThat(((Number) page.locator(BAR + " " + text).evaluate(CONTRAST)).doubleValue()).as(text)
                    .isGreaterThanOrEqualTo(4.5);
        }
        assertThat((String) page.locator(BAR + " a").evaluate("e => getComputedStyle(e).textDecorationLine"))
                .isEqualTo("underline");

        // the skip link shows above the bar
        page.locator(".cen-skip-link").focus();
        assertThat(uncovered(page.locator(".cen-skip-link"))).isTrue();

        scrollAtOnce(page);
        scrollTo(page, "600");
        assertThat(top(bar)).isBetween(-TOLERANCE, TOLERANCE);
        // the focus comes to rest below the bar
        Locator toggle = page.locator("[data-cen-ticker-toggle]");
        toggle.focus();
        assertThat(top(toggle)).isGreaterThanOrEqualTo(bottom(bar));
        assertThat(uncovered(toggle)).isTrue();
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void aLongMessageScrollsInTheBarAndReflows(final UiDevice device) {
        publish(LONG);
        Page page = open(device, HOME);
        Locator bar = page.locator(BAR);
        assertThat(bottom(bar) - top(bar)).isLessThanOrEqualTo(MAX_BAR);
        // the keyboard reaches the end of the message
        page.locator(BAR + " a").focus();
        assertThat(uncovered(page.locator(BAR + " a"))).isTrue();
        assertThat(bottom(page.locator(BAR + " a"))).isLessThanOrEqualTo(bottom(bar));

        page.setViewportSize(REFLOW_WIDTH, 640);
        LayoutRules.assertNoHorizontalOverflow(page);
        assertThat(bottom(bar) - top(bar)).isLessThanOrEqualTo(MAX_BAR);

        // 1280 x 1024 at a zoom of 400 %: the message scrolls with the page
        page.setViewportSize(REFLOW_WIDTH, 256);
        LayoutRules.assertNoHorizontalOverflow(page);
        assertThat((String) bar.evaluate("e => getComputedStyle(e).position")).isEqualTo("static");
        scrollTo(page, "document.body.scrollHeight");
        assertThat(bottom(bar)).isNegative();
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theBarAndTheActionBarOfTheEditorLeaveTheFormFree(final UiDevice device) {
        publish(LONG);
        Article draft = new EditorNewsData(sources, articles).draft(SourceKind.MISSION, "SYN-ED Mission");
        Page page = signIn(EDITOR, device, "/editor/articles/" + draft.id());
        Locator bar = page.locator(BAR);
        Locator actions = page.locator(".cen-action-bar");
        assertThat(page.locator("#f-text ~ .EasyMDEContainer .CodeMirror")).isVisible();
        LayoutRules.assertNoHorizontalOverflow(page);

        scrollAtOnce(page);
        for (String field : List.of("#f-codex-url", "#f-title", "#cen-link-query", "#f-title-image-alt")) {
            page.locator(field).focus();
            assertThat(top(page.locator(field))).as(field).isGreaterThanOrEqualTo(bottom(bar) - TOLERANCE);
            assertThat(bottom(page.locator(field))).as(field).isLessThanOrEqualTo(top(actions) + TOLERANCE);
            assertThat(uncovered(page.locator(field))).as(field).isTrue();
        }
        assertThat(top(bar)).isBetween(-TOLERANCE, TOLERANCE);
        assertThat(bottom(bar)).isLessThan(top(actions));
        LayoutRules.assertAbsent(page.getByRole(AriaRole.LINK,
                new Page.GetByRoleOptions().setName("System information")));
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void anAdministratorMaintainsTheMessage(final UiDevice device) {
        Page page = signIn(ADMIN, device, HOME);
        LayoutRules.assertAbsent(page.locator(BAR));
        LayoutRules.assertAbsent(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Work list")));
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("System information").setExact(true)).click();
        assertThat(page.locator("h1")).hasText("System information");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("New system information")).click();

        page.locator("textarea[name='texts[en]']").fill(MESSAGE);
        page.locator("textarea[name='texts[de]']").fill("SYN-SI Wartung heute Nacht");
        LayoutRules.assertNoHorizontalOverflow(page);
        page.waitForLoadState(LoadState.NETWORKIDLE);
        screenshots().capture(page, "cen", "administrators", "system-information-form", "admin", device);
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save")).click();

        assertThat(toast(page, "success", "The system information is saved.")).isVisible();
        // the toast never covers the message of the bar
        assertThat(uncovered(page.locator(BAR + " strong"))).isTrue();
        assertThat(page.locator(BAR)).containsText("SYN-SI Maintenance tonight");
        assertThat(page.locator(".torg-system-information-detail")).containsText("SYN UI Administrator");
        LayoutRules.assertNoHorizontalOverflow(page);
        page.waitForLoadState(LoadState.NETWORKIDLE);
        screenshots().capture(page, "cen", "administrators", "system-information", "admin", device);
        assertThat(open(device, HOME).locator(BAR)).containsText("SYN-SI Maintenance tonight");

        page.locator(".torg-system-information-detail a.btn-primary").click();
        page.locator("textarea[name='texts[en]']").fill("SYN-SI Changed");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save")).click();
        assertThat(page.locator(BAR)).containsText("SYN-SI Changed");

        // the toast of the change stands above a dialog until it closes
        toast(page, "success", "The system information is saved.").locator(".btn-close").click();
        assertThat(toast(page, "success", "The system information is saved.")).hasCount(0);
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Delete")).click();
        Locator confirm = page.locator("#system-information-delete-modal button[type=submit]");
        assertThat(confirm).isVisible();
        page.waitForFunction("() => getComputedStyle(document.querySelector('#system-information-delete-modal'))"
                + ".opacity === '1'");
        assertThat(uncovered(confirm)).isTrue();
        confirm.click();
        assertThat(toast(page, "success", "The system information is deleted.")).isVisible();
        LayoutRules.assertAbsent(page.locator(BAR));

        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("History")).click();
        assertThat(page.locator(".torg-system-information-history tbody tr")).hasCount(1);
        LayoutRules.assertNoHorizontalOverflow(page);
        page.setViewportSize(REFLOW_WIDTH, 640);
        LayoutRules.assertNoHorizontalOverflow(page);
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Sign out")).click();
        LayoutRules.assertAbsent(page.getByRole(AriaRole.LINK,
                new Page.GetByRoleOptions().setName("System information")));
    }
}
