/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.ui;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.BoundingBox;
import com.microsoft.playwright.options.LoadState;
import de.paladinsinn.torg.cen.EditorNewsData;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.Persona;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.List;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The work list and the deletion of articles in the browser on every device (ADR-058, ADR-065): the choice of all rows, the
 * deletion of a selection and of one row, the same without JavaScript, the contrast, and no page that scrolls sideways.
 */
class WorkListUiIT extends CenUiTestSupport {
    private static final Persona EDITOR = new Persona("syn-ui-editor", EditorNewsData.EDITOR, "SYN UI Editor",
            List.of("/cen/editor/" + EditorNewsData.FACTION));
    private static final double MIN_TARGET = 24;
    private static final double MIN_CONTRAST = 4.5;
    /** The contrast of the text of an element with its next opaque background (WCAG 2.1). */
    private static final String CONTRAST = "e => { const rgb = c => c.match(/[\\d.]+/g).map(Number);"
            + " const lum = c => { const [r, g, b] = rgb(c).slice(0, 3).map(v => v / 255)"
            + ".map(v => v <= 0.03928 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4); return 0.2126 * r + 0.7152 * g + 0.0722 * b; };"
            + " let back = e; while (back.parentElement && rgb(getComputedStyle(back).backgroundColor)[3] === 0) {"
            + " back = back.parentElement; } const a = lum(getComputedStyle(e).color);"
            + " const b = lum(getComputedStyle(back).backgroundColor);"
            + " return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05); }";

    @Autowired
    private SourcePersistencePort sources;
    @Autowired
    private ArticlePersistencePort articles;
    @Autowired
    private JdbcTemplate jdbc;

    private Article mission;
    private Article report;
    private Article released;

    @BeforeEach
    void insertArticles() {
        EditorNewsData.remove(jdbc);
        EditorNewsData data = new EditorNewsData(sources, articles);
        mission = data.draft(SourceKind.MISSION, "SYN-ED Mission");
        report = articles.save(data.draft(SourceKind.REPORT, "SYN-ED Report with a headline that needs more than one line")
                .withVariant(new ArticleVariant("de", "SYN-ED Bericht", "SYN-ED Anriss", "SYN-ED Text"), Instant.now())
                .noticed(SourceNotice.SOURCE_CHANGED, Instant.now()));
        released = articles.save(data.draft(SourceKind.DECISION_POINT, "SYN-ED Point").release(Instant.now()));
    }

    @AfterEach
    void removeArticles() {
        EditorNewsData.remove(jdbc);
    }

    private static Locator row(final Page page, final String title) {
        return page.locator(".cen-work-entry").filter(new Locator.FilterOptions().setHasText(title));
    }

    private static void assertReadable(final Page page, final String selector) {
        for (Locator element : page.locator(selector).all()) {
            assertThat(((Number) element.evaluate(CONTRAST)).doubleValue()).as(element.toString())
                    .isGreaterThanOrEqualTo(MIN_CONTRAST);
        }
    }

    private static void assertTargets(final Page page, final String selector) {
        for (Locator element : page.locator(selector).all()) {
            BoundingBox box = element.boundingBox();
            assertThat(Math.min(box.width, box.height)).as(element.toString()).isGreaterThanOrEqualTo(MIN_TARGET);
        }
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theHeaderSelectsEveryRowAndTheSelectionIsDeleted(final UiDevice device) {
        Page page = signIn(EDITOR, device, "/editor");
        Locator all = page.getByRole(AriaRole.CHECKBOX,
                new Page.GetByRoleOptions().setName("Select all articles on this page"));
        Locator rows = page.locator(".cen-work-entry input[type='checkbox']");
        int shown = rows.count();

        assertThat(all).isVisible();
        all.focus();
        page.keyboard().press("Space");
        for (Locator row : rows.all()) {
            assertThat(row).isChecked();
        }
        rows.first().uncheck();
        assertThat(all).hasJSProperty("indeterminate", true);
        assertThat(all).not().isChecked();
        rows.first().check();
        assertThat(all).isChecked();
        assertThat(all).hasJSProperty("indeterminate", false);
        all.uncheck();
        assertThat(rows.first()).not().isChecked();

        LayoutRules.assertNoHorizontalOverflow(page);
        for (Locator action : page.locator(".cen-work-entry .cen-work-actions a").all()) {
            LayoutRules.assertInsideViewport(action);
        }
        assertTargets(page, ".cen-work-table input, .cen-work-table a, .cen-work-bar button, .cen-tabs a");
        assertReadable(page, ".cen-tabs a, .cen-work-table th, .cen-work-table td, .cen-work-table a, .cen-work-table .cen-notice,"
                + " .cen-work-bar button, .cen-work-count");
        page.waitForLoadState(LoadState.NETWORKIDLE);
        screenshots().capture(page, "cen", "editor", "work-list", "editor", device);

        row(page, "SYN-ED Mission").getByRole(AriaRole.CHECKBOX).check();
        row(page, "SYN-ED Report").getByRole(AriaRole.CHECKBOX).check();
        page.locator(".cen-work-bar button").first().click();
        assertThat(page.locator("h1")).hasText("Delete these 2 articles?");
        assertThat(page.locator("#cen-delete-published")).hasCount(0);
        page.locator("#cen-delete-confirm").click();

        assertThat(toast(page, "success", "Deleted articles: 2.")).isVisible();
        assertThat(rows).hasCount(shown - 2);
        assertThat(articles.findById(mission.id())).isEmpty();
        assertThat(articles.findById(report.id())).isEmpty();
        assertThat(articles.findById(released.id())).isPresent();
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void aPublishedArticleIsDeletedAfterAWarning(final UiDevice device) {
        Page page = signIn(EDITOR, device, "/editor?tab=published&kind=decision-point");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Delete SYN-ED Point")).click();

        assertThat(page.locator("h1")).hasText("Delete this article?");
        assertThat(page.locator("#cen-delete-published")).containsText("This article is published.");
        LayoutRules.assertNoHorizontalOverflow(page);
        assertTargets(page, "#cen-delete-confirm, #cen-delete-cancel");
        assertReadable(page, ".cen-main h1, .cen-main p, .cen-delete-list span, .cen-delete-bar .btn");
        page.waitForLoadState(LoadState.NETWORKIDLE);
        screenshots().capture(page, "cen", "editor", "delete", "editor", device);

        page.locator("#cen-delete-cancel").click();
        assertThat(page.locator(".cen-tabs [aria-current='page']")).containsText("Published");
        assertThat(page.locator("#cen-filter-kind")).hasValue("decision-point");
        assertThat(articles.findById(released.id())).isPresent();

        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Delete SYN-ED Point")).focus();
        page.keyboard().press("Enter");
        page.locator("#cen-delete-confirm").focus();
        page.keyboard().press("Enter");
        assertThat(toast(page, "success", "Deleted articles: 1.")).isVisible();
        assertThat(page.locator(".cen-tabs [aria-current='page']")).containsText("Published");
        assertThat(articles.findById(released.id())).isEmpty();
    }

    /** A browser without JavaScript: the check boxes, both steps of the deletion, and the choice of the page size. */
    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void aSelectionIsDeletedWithoutJavaScript(final UiDevice device) {
        new EditorNewsData(sources, articles).fillDrafts(SourceKind.BRIEFING, 11);
        Page signedIn = signIn(EDITOR, device, "/editor");
        try (BrowserContext context = signedIn.context().browser().newContext(new Browser.NewContextOptions()
                .setJavaScriptEnabled(false).setStorageState(signedIn.context().storageState())
                .setLocale("en-GB").setViewportSize(signedIn.viewportSize().width, signedIn.viewportSize().height))) {
            Page page = context.newPage();
            page.navigate(url("/editor?kind=briefing"));
            assertThat(page.locator("#cen-select-all")).isHidden();
            page.locator("#page-size").selectOption("10");
            page.locator(".cen-pager form button").click();
            assertThat(page.locator(".cen-work-entry")).hasCount(10);

            page.locator(".cen-work-bar button").last().click();
            assertThat(page.locator("#cen-toasts")).containsText("Select at least one article first.");
            page.locator(".cen-work-entry input").nth(0).check();
            page.locator(".cen-work-entry input").nth(1).check();
            page.locator(".cen-work-bar button").last().click();
            assertThat(page.locator("h1")).hasText("Delete these 2 articles?");
            page.locator("#cen-delete-confirm").click();

            assertThat(page.locator("#cen-toasts")).containsText("Deleted articles: 2.");
            assertThat(page.locator("#cen-filter-kind")).hasValue("briefing");
            assertThat(page.locator(".cen-work-entry")).hasCount(9);
        }
    }

    /** The form of the largest page stays below the limits of the server for the number of parameters. */
    @Test
    void theLargestPageIsDeletedInOneStep() {
        new EditorNewsData(sources, articles).fillDrafts(SourceKind.REPORT, PageSize.MAX_LIMIT + 1);
        Page page = signIn(EDITOR, UiDevice.DESKTOP, "/editor?kind=report&size=all");
        assertThat(page.locator(".cen-work-entry")).hasCount(PageSize.MAX_LIMIT);
        assertThat(page.locator(".cen-pager")).containsText("A page has at most 500 entries.");

        page.locator("#cen-select-all").check();
        page.locator(".cen-work-bar button").first().click();
        assertThat(page.locator("h1")).hasText("Delete these 500 articles?");
        page.locator("#cen-delete-confirm").click();

        assertThat(toast(page, "success", "Deleted articles: 500.")).isVisible();
    }
}
