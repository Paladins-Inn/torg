/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.ui;

import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import de.paladinsinn.torg.core.test.ui.UiScreenshots;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.context.jdbc.Sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;

/**
 * The button <strong>Edit</strong> on the reader pages (ADR-025, ADR-058): an editor sees it on the page of an entry and
 * opens its editorial page; an anonymous reader sees no button. Both states keep the layout without a horizontal
 * overflow on every device. The entry is one of the synthetic shards of the catalog keyboard test.
 */
@Sql(scripts = "/sql/catalog-keyboard-ui-seed.sql", executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = "/sql/catalog-keyboard-ui-cleanup.sql", executionPhase = AFTER_TEST_CLASS)
class CatalogEditButtonUiIT extends CodexUiTestSupport {
    private static final String ENTRY = "/shards/syn-ui-shard-001";
    private final UiScreenshots screenshots = UiScreenshots.fromSystemProperty();
    private static final String BUTTON = "a.btn:has(i.bi-pencil):text-is('Edit')";

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void anEditorSeesTheButtonAndOpensTheEditorialPage(final UiDevice device) {
        Page page = open(CodexPersonas.editor("edit-button", "core-rulebook"), device, ENTRY);

        LayoutRules.assertVisible(page.locator(BUTTON));
        assertThat(page.locator(BUTTON).getAttribute("href")).startsWith("/admin/catalog/shards/");
        LayoutRules.assertNoHorizontalOverflow(page);
        screenshots.capture(page, "codex", "shards", "detail-edit", "editor", device);

        page.navigate(url("/shards?size=10"));
        LayoutRules.assertNoHorizontalOverflow(page);
        screenshots.capture(page, "codex", "shards", "list", "editor", device);
        page.navigate(url(ENTRY));

        page.click(BUTTON);
        page.waitForURL("**/admin/catalog/shards/**");
        assertThat(page.url()).contains("/admin/catalog/shards/");
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void anAnonymousReaderSeesNoButtonAndNoId(final UiDevice device) {
        Page page = open(CodexPersonas.ANONYMOUS, device, ENTRY);

        assertThat(page.locator(BUTTON).count()).isZero();
        assertThat(page.content()).doesNotContain("/admin/catalog/");
        LayoutRules.assertNoHorizontalOverflow(page);
    }
}
