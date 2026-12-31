/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.ui;

import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.LoadState;
import de.paladinsinn.torg.cen.CenNewsData;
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
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The profile pages of CEN in the browser on every device (ADR-058, ADR-064, ADR-065, concept
 * {@code accessability.adoc}): the way from the banner to the own profile, the new name in the banner, the tabs, the
 * readable colours, the reflow at 320 CSS px, the closing of the own account, the hint for an administrator, who does not
 * close the own account, the page of a refused request, and the profile of another user as an administrator sees it.
 */
class ProfileUiIT extends CenUiTestSupport {
    private static final String NAME = "SYN-UP Editor";
    private static final Persona EDITOR = new Persona("syn-up-editor", "syn-up-editor", NAME,
            List.of("/cen/editor/" + CenNewsData.FACTION));
    private static final Persona ADMIN = new Persona("syn-up-admin", "syn-up-admin", "SYN-UP Administrator",
            List.of("/cen/admin"));
    private static final Persona GUEST = new Persona("syn-up-guest", "syn-up-guest", "SYN-UP Guest", List.of());
    private static final String HOME = "/?faction=" + CenNewsData.FACTION;
    /** The name of the faction {@link CenNewsData#FACTION} in the bundles of CEN. */
    private static final String FACTION_NAME = "Delphi Council";
    private static final int REFLOW_WIDTH = 320;
    /** The contrast of the text of an element to the first opaque background behind it (WCAG 2.1, 1.4.3). */
    private static final String CONTRAST = "e => { const c = s => s.match(/[0-9.]+/g).map(Number);"
            + " const l = v => { const p = v.slice(0, 3).map(x => x / 255)"
            + ".map(x => x <= 0.03928 ? x / 12.92 : ((x + 0.055) / 1.055) ** 2.4);"
            + " return 0.2126 * p[0] + 0.7152 * p[1] + 0.0722 * p[2]; };"
            + " let b = e; let g = c(getComputedStyle(b).backgroundColor);"
            + " while (g.length === 4 && g[3] < 1 && b.parentElement) {"
            + " b = b.parentElement; g = c(getComputedStyle(b).backgroundColor); }"
            + " const f = l(c(getComputedStyle(e).color)); const h = l(g);"
            + " return (Math.max(f, h) + 0.05) / (Math.min(f, h) + 0.05); }";

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    @AfterEach
    void removeProfiles() {
        jdbc.update("DELETE FROM torg_user_profile WHERE user_name LIKE 'syn-up-%'");
    }

    private static Locator profileLink(final Page page) {
        return page.locator(".cen-banner #cen-own-profile");
    }

    /** The page at 320 CSS px: the layout follows the new width a moment after the resize. */
    private static void reflow(final Page page) {
        page.setViewportSize(REFLOW_WIDTH, 640);
        page.waitForFunction("() => window.innerWidth === " + REFLOW_WIDTH
                + " && document.documentElement.scrollWidth <= " + REFLOW_WIDTH);
        LayoutRules.assertNoHorizontalOverflow(page);
    }

    private static void assertReadable(final Page page, final String... selectors) {
        for (String selector : selectors) {
            for (Locator element : page.locator(".cen-profile " + selector).all()) {
                if (element.isVisible()) {
                    assertThat(((Number) element.evaluate(CONTRAST)).doubleValue()).as(selector)
                            .isGreaterThanOrEqualTo(4.5);
                }
            }
        }
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void anEditorChangesTheOwnNameAndSeesItInTheBannerOfThePublicPages(final UiDevice device) {
        Page page = signIn(EDITOR, device, HOME);
        assertThat(profileLink(page)).containsText(NAME);
        LayoutRules.assertInsideViewport(profileLink(page));
        profileLink(page).click();
        assertThat(page.locator("h1")).containsText(NAME);
        assertThat(page.locator(".torg-user-profile")).containsText("Editor of the faction " + FACTION_NAME);
        LayoutRules.assertAbsent(page.locator("#torg-up-tab-connections"));
        assertThat(page.locator("#torg-up-tab-api-keys")).isVisible();
        LayoutRules.assertNoHorizontalOverflow(page);
        assertReadable(page, "h1", "dt", "dd", ".badge", ".btn", ".nav-link", "code", ".text-body-secondary");
        page.waitForLoadState(LoadState.NETWORKIDLE);
        screenshots().capture(page, "cen", "editor", "own-profile", "editor", device);

        page.locator("#torg-up-tab-history").click();
        assertThat(page.locator("#torg-up-history table")).isVisible();
        assertReadable(page, "td", "th", "nav span");
        reflow(page);

        page.locator("#torg-up-tab-details").click();
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Edit").setExact(true)).click();
        LayoutRules.assertNoHorizontalOverflow(page);
        assertReadable(page, "label", ".form-text", "legend", ".btn");
        page.locator("#torg-up-name").fill("");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save")).click();
        assertThat(page.locator("#torg-up-errors")).isFocused();
        assertReadable(page, ".alert strong", ".alert li");
        String changed = "SYN-UP A Rather Long Name of an Editor of the Core Earth News";
        page.locator("#torg-up-name").fill(changed);
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save")).click();
        assertThat(page.locator("h1")).containsText(changed);

        page.navigate(url(HOME));
        assertThat(profileLink(page)).hasAccessibleName(Pattern.compile(changed + " ?\\(open my profile\\)"));
        LayoutRules.assertInsideViewport(profileLink(page));
        LayoutRules.assertNoHorizontalOverflow(page);
        LayoutRules.assertAbsent(profileLink(open(device, HOME)));
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void aUserWithoutARoleGetsAPageWithTheReasonAndTheWayOn(final UiDevice device) {
        Page page = signIn(GUEST, device, HOME);
        for (String path : List.of("/editor", "/admin/system-information")) {
            assertThat(page.navigate(url(path)).status()).isEqualTo(403);
            assertThat(page.locator("h1")).hasText("No access");
            assertThat(page.locator("#cen-main")).containsText("your account does not have the role");
            LayoutRules.assertNoHorizontalOverflow(page);
        }
        // a form without its CSRF token, for example after the end of the session
        APIResponse form = page.request().post(url("/editor/articles"));
        assertThat(form.status()).isEqualTo(403);
        assertThat(form.text()).contains("No access", "SYN-UP Guest");
        page.navigate(url("/editor?lang=de"));
        assertThat(page.locator("h1")).hasText("Kein Zugriff");
        page.locator(".cen-language-link[lang=en]").click();
        assertThat(page.locator("h1")).hasText("No access");
        reflow(page);

        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Open your profile").setExact(true)).click();
        assertThat(page.locator("h1")).containsText("SYN-UP Guest");
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void anAdministratorReadsWhyTheOwnAccountStaysOpen(final UiDevice device) {
        Page page = signIn(ADMIN, device, "/user-profile/me");

        assertThat(page.locator("#torg-up-close-own-hint")).containsText("ask another administrator to close yours");
        LayoutRules.assertAbsent(page.locator("[data-bs-target='#torg-up-close-own-modal']"));
        assertReadable(page, "#torg-up-close-own-hint");
        LayoutRules.assertNoHorizontalOverflow(page);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theClosedAccountEndsTheSession(final UiDevice device) {
        Page page = signIn(EDITOR, device, "/user-profile/me");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Close my account")).click();
        Locator confirm = page.locator("#torg-up-close-own-modal button[type=submit]");
        assertThat(confirm).isVisible();
        LayoutRules.assertInsideViewport(confirm);
        page.waitForFunction("() => getComputedStyle(document.querySelector('#torg-up-close-own-modal')).opacity === '1'");
        confirm.click();

        assertThat(page.locator(".cen-ticker, .cen-lead").first()).isVisible();
        LayoutRules.assertAbsent(profileLink(page));
        assertThat(jdbc.queryForObject("SELECT closed_at IS NOT NULL FROM torg_user_profile WHERE user_name = ?",
                Boolean.class, EDITOR.userName())).isTrue();
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void anAdministratorFindsAProfileAndChoosesItsRolesFromTheClosedList(final UiDevice device) {
        signIn(EDITOR, device, HOME);
        Page page = signIn(ADMIN, device, HOME);
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("User profiles")).click();
        assertThat(page.locator("h1")).containsText("User profiles");
        page.locator("#torg-up-text").fill(NAME);
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Filter")).click();
        assertThat(page.locator("#cen-live")).hasText("1 user profiles found");
        assertThat(page.locator("#torg-up-results tbody tr")).hasCount(1);
        LayoutRules.assertNoHorizontalOverflow(page);
        assertReadable(page, "td a", "td code", "th", ".form-check-label", ".btn");

        page.locator("#torg-up-results tbody a").click();
        assertThat(page.getByLabel("Editor of the faction " + FACTION_NAME)).isChecked();
        assertThat(page.getByLabel("Editor of the faction other-faction")).not().isChecked();
        LayoutRules.assertAbsent(page.locator("[name^='scope-']"));
        LayoutRules.assertNoHorizontalOverflow(page);
        assertReadable(page, "legend", ".form-check-label", ".form-text", ".btn", "h2");
        page.waitForLoadState(LoadState.NETWORKIDLE);
        screenshots().capture(page, "cen", "administrators", "user-profile", "admin", device);
        reflow(page);
    }
}
