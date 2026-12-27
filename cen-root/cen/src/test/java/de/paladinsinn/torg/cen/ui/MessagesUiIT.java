/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.BoundingBox;
import de.paladinsinn.torg.cen.CenNewsData;
import de.paladinsinn.torg.cen.EditorNewsData;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.Persona;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.List;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The messages of CEN in the browser on every device (ADR-024, ADR-058, ADR-065): the profile button and the bell of the
 * banner, the result of an action as a toast and in the history of the tab, the notice about the source, and the change
 * of the user in the same tab. The shared toasts and the history themselves are tested in {@code torg-content}.
 */
class MessagesUiIT extends CenUiTestSupport {
    private static final Persona EDITOR = new Persona("syn-ui-editor", EditorNewsData.EDITOR, "SYN UI Editor",
            List.of("/cen/editor/" + EditorNewsData.FACTION));
    private static final Persona BOTH = new Persona("syn-ui-both", "syn-ui-both", "SYN UI Editor and Administrator",
            List.of("/cen/admin", "/cen/editor"));
    private static final String HOME = "/?faction=" + CenNewsData.FACTION;
    private static final String BELL = ".cen-banner [data-notification-bell] button[data-bs-toggle]";
    private static final String ENTRIES = ".cen-banner [data-notification-entry]";
    private static final String SAVED = "The article is saved.";
    private static final double TOLERANCE = 1;
    /** The bell has the width of its icon; the number of the unread messages takes none. */
    private static final double BELL_WIDTH = 45;

    @Autowired
    private SourcePersistencePort sources;
    @Autowired
    private ArticlePersistencePort articles;
    @Autowired
    private JdbcTemplate jdbc;
    private Article draft;

    @BeforeEach
    void insertArticle() {
        EditorNewsData.remove(jdbc);
        draft = new EditorNewsData(sources, articles).draft(SourceKind.MISSION, "SYN-ED Mission");
    }

    @AfterEach
    void removeArticle() {
        EditorNewsData.remove(jdbc);
    }

    private String editingPage() {
        return "/editor/articles/" + draft.id();
    }

    private static void save(final Page page) {
        page.locator("#cen-save").click();
        assertThat(toast(page, "success", SAVED)).isVisible();
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theProfileButtonAndTheBellShareTheWidthOfOneButton(final UiDevice device) {
        Page page = signIn(BOTH, device, HOME);
        BoundingBox profile = page.locator("#cen-own-profile").boundingBox();
        BoundingBox bell = page.locator(BELL).boundingBox();
        assertThat(bell.width).isLessThan(BELL_WIDTH);

        assertThat(bell.x).isCloseTo(profile.x + profile.width, within(TOLERANCE));
        assertThat(bell.y).isCloseTo(profile.y, within(TOLERANCE));
        assertThat(bell.height).isCloseTo(profile.height, within(TOLERANCE));
        List<Locator> others = page.locator(".cen-banner .cen-banner-link").all();
        assertThat(others).hasSize(4);
        for (Locator other : others) {
            LayoutRules.assertInsideViewport(other);
            assertThat(other.boundingBox().width).isCloseTo(profile.width + bell.width, within(TOLERANCE));
        }
        LayoutRules.assertInsideViewport(page.locator("#cen-own-profile"));
        LayoutRules.assertInsideViewport(page.locator(BELL));
        LayoutRules.assertNoHorizontalOverflow(page);
        LayoutRules.assertAbsent(open(device, HOME).locator("[data-notification-bell]"));
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theResultOfAnActionIsAToastAndStaysInTheHistoryOfTheTab(final UiDevice device) {
        Page page = signIn(EDITOR, device, editingPage());
        assertThat(page.locator(BELL)).hasAccessibleName("Notifications");
        save(page);
        assertThat(page.locator("#cen-live")).containsText(SAVED);
        assertThat(page.locator("[data-torg-message]")).hasCount(0);

        // also on a public page
        page.navigate(url(HOME));
        assertThat(page.locator(BELL)).hasAccessibleName("Notifications (1 unread)");
        assertThat(page.locator(BELL).boundingBox().width).isLessThan(BELL_WIDTH);
        page.locator(BELL).click();
        assertThat(page.locator(ENTRIES)).containsText(SAVED);
        LayoutRules.assertInsideViewport(page.locator(".cen-banner .torg-bell-menu"));
        LayoutRules.assertNoHorizontalOverflow(page);
        assertThat(page.locator(BELL)).hasAccessibleName("Notifications");
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theNoticeAboutTheSourceIsAToastBesideItsButton(final UiDevice device) {
        articles.save(draft.noticed(SourceNotice.SOURCE_DELETED, Instant.now()));
        Page page = signIn(EDITOR, device, editingPage());
        Locator notice = toast(page, "warning", "The source was deleted in the DCIS.");

        assertThat(notice).containsText("Notice about the source");
        LayoutRules.assertInsideViewport(notice);
        notice.locator(".btn-close").click();
        // the result of an action does not repeat it, and the box with the button stays until it is acknowledged
        save(page);
        assertThat(notice).hasCount(0);
        page.locator("button[formaction$='/acknowledge']").click();
        assertThat(toast(page, "success", "The notice is removed.")).isVisible();
        LayoutRules.assertAbsent(page.locator("button[formaction$='/acknowledge']"));
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theNextUserOfTheTabSeesNoMessageOfTheUserBefore(final UiDevice device) {
        Page page = signIn(EDITOR, device, editingPage());
        save(page);
        assertThat(page.locator(ENTRIES)).hasCount(1);

        // the login replaces the session without a page for a signed-out visitor
        signInAgain(page, BOTH, HOME);
        assertThat(page.locator("#cen-own-profile")).containsText(BOTH.displayName());
        assertThat(page.locator(BELL)).hasAccessibleName("Notifications");
        assertThat(page.locator(ENTRIES)).hasCount(0);

        signInAgain(page, EDITOR, HOME);
        assertThat(page.locator("#cen-own-profile")).containsText(EDITOR.displayName());
        assertThat(page.locator(ENTRIES)).hasCount(0);
    }
}
