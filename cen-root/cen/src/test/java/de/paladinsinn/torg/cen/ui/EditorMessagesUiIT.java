/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.options.BoundingBox;
import com.microsoft.playwright.options.FilePayload;
import de.paladinsinn.torg.cen.EditorNewsData;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.SourceKind;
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
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * One click of an editor that makes several changes shows the message of each of them on every device (ADR-024, ADR-065):
 * in the order of the changes, above the action bar, announced once, and in the history of the tab. A refused step shows
 * no success, and a text that is not stored has a warning of its own.
 */
class EditorMessagesUiIT extends CenUiTestSupport {
    private static final Persona EDITOR = new Persona("syn-ui-editor", EditorNewsData.EDITOR, "SYN UI Editor",
            List.of("/cen/editor/" + EditorNewsData.FACTION));
    private static final String TOASTS = "#cen-toasts .torg-toast";
    private static final String BELL = ".cen-banner [data-notification-bell] button[data-bs-toggle]";
    private static final String TEXT_EDITOR = "#f-text ~ .EasyMDEContainer .CodeMirror";
    private static final String ADDED = "The image is added.";
    private static final String SAVED = "The article is saved.";
    private static final String RELEASED = "The article is released and appears on the main page.";
    private static final String UNSAVED = "Your text in the form is not saved yet.";

    @Autowired
    private SourcePersistencePort sources;
    @Autowired
    private ArticlePersistencePort articles;
    @Autowired
    private JdbcTemplate jdbc;
    private EditorNewsData data;
    private Article draft;

    @BeforeEach
    void insertArticle() {
        EditorNewsData.remove(jdbc);
        data = new EditorNewsData(sources, articles);
        draft = data.draft(SourceKind.MISSION, "SYN-ED Mission");
    }

    @AfterEach
    void removeArticle() {
        EditorNewsData.remove(jdbc);
    }

    private Page edit(final UiDevice device) {
        Page page = signIn(EDITOR, device, "/editor/articles/" + draft.id());
        assertThat(page.locator(TEXT_EDITOR)).isVisible();
        return page;
    }

    private static void write(final Page page, final String text) {
        page.locator(TEXT_EDITOR).evaluate("(e, text) => e.CodeMirror.setValue(text)", text);
    }

    private static void chooseImage(final Page page) {
        page.locator("#f-new-image-file").setInputFiles(
                new FilePayload("syn.png", "image/png", EditorNewsData.png(320, 320)));
    }

    /** The toasts stand one below the other inside the screen and leave the action bar free. */
    private static void assertReadable(final Page page) {
        LayoutRules.assertNoHorizontalOverflow(page);
        double lower = 0;
        for (Locator toast : page.locator(TOASTS).all()) {
            LayoutRules.assertInsideViewport(toast);
            BoundingBox box = toast.boundingBox();
            assertThat(box.y).isGreaterThanOrEqualTo(lower);
            lower = box.y + box.height;
        }
        assertAboveTheActionBar(page, lower);
    }

    private static void assertAboveTheActionBar(final Page page, final double lower) {
        assertThat(lower).isLessThanOrEqualTo(page.locator(".cen-action-bar").boundingBox().y);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void oneClickShowsEveryChangeInItsOrder(final UiDevice device) {
        Page page = edit(device);
        write(page, "SYN-ED new words");
        chooseImage(page);
        page.locator("#cen-release").click();

        assertThat(page.locator(TOASTS + " .torg-toast-text")).hasText(new String[] {ADDED, SAVED, RELEASED});
        assertReadable(page);
        assertThat(page.locator("#cen-live")).hasText("Success: " + ADDED + " Success: " + SAVED + " Success: "
                + RELEASED);
        assertThat(page.evaluate("() => [...document.querySelectorAll('.torg-toast')]"
                + ".map(t => bootstrap.Toast.getInstance(t)._config.delay).join()")).isEqualTo("6000,12000,18000");
        page.locator(TOASTS + " .btn-close").nth(1).click();
        assertThat(page.locator(TOASTS + " .torg-toast-text")).not().containsText(new String[] {SAVED});

        assertThat(page.locator(BELL)).hasAccessibleName("Notifications (3 unread)");
        page.locator(BELL).click();
        assertThat(page.locator(".cen-banner [data-notification-entry]"))
                .containsText(new String[] {RELEASED, SAVED, ADDED});
        assertThat(articles.findById(draft.id()).orElseThrow().state()).isEqualTo(ArticleState.RELEASED);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void aRefusedReleaseShowsOnlyWhatIsStored(final UiDevice device) {
        Page page = edit(device);
        write(page, " ");
        chooseImage(page);
        page.locator("#cen-release").click();

        assertThat(page.locator("#cen-error-summary")).isFocused();
        assertThat(page.locator("#cen-error-summary")).containsText("Enter an article text.");
        assertThat(page.locator(TOASTS + " .torg-toast-text")).hasText(new String[] {ADDED, SAVED});
        assertReadable(page);
        assertThat(articles.findById(draft.id()).orElseThrow().state()).isEqualTo(ArticleState.IN_EDIT);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void aTextThatIsNotStoredHasAWarningThatStays(final UiDevice device) {
        Article hero = data.draft(SourceKind.OPERATIVE, "SYN-ED Hero");
        articles.save(draft.release(Instant.now()));
        Page page = edit(device);
        write(page, "SYN-ED [hero](https://dcis.example.org/operative/" + hero.source().id() + ")");
        chooseImage(page);
        page.locator("#cen-save").click();

        assertThat(toast(page, "success", ADDED)).isVisible();
        Locator unsaved = toast(page, "warning", UNSAVED);
        assertThat(unsaved).hasAttribute("data-bs-autohide", "false");
        assertThat(page.locator("#cen-error-summary")).containsText("Remove the link");
        assertThat(toast(page, "success", SAVED)).hasCount(0);
        assertReadable(page);
        assertThat(articles.findById(draft.id()).orElseThrow().variants().get("en").text()).isEqualTo("SYN-ED text.");
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void moreToastsThanFitScrollAboveTheActionBar(final UiDevice device) {
        Page page = edit(device);
        page.evaluate("() => { for (let i = 1; i <= 12; i++) {"
                + " TorgMessages.show({severity: 'warning', text: 'SYN ' + i}); } }");

        BoundingBox region = page.locator("#cen-toasts").boundingBox();
        assertAboveTheActionBar(page, region.y + region.height);
        page.locator(TOASTS + " .btn-close").last().focus();
        assertThat(page.locator(TOASTS).last()).isInViewport();
    }

    /** Without JavaScript nobody can close a toast, so the messages stand in the page and cover nothing. */
    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void withoutJavaScriptTheMessagesStandInThePage(final UiDevice device) {
        Page page = signIn(EDITOR, device, "/editor");
        page.route(Pattern.compile("\\.js$"), Route::abort);
        page.navigate(url("/editor/articles/" + draft.id()));
        page.locator("#f-text").fill("SYN-ED plain words");
        page.locator("#cen-release").click();

        assertThat(page.locator(TOASTS + " .torg-toast-text")).hasText(new String[] {SAVED, RELEASED});
        BoundingBox region = page.locator("#cen-toasts").boundingBox();
        assertThat(page.locator("#cen-toasts")).hasCSS("position", "static");
        assertThat(region.y + region.height).isLessThanOrEqualTo(page.locator("#cen-main").boundingBox().y);
        LayoutRules.assertNoHorizontalOverflow(page);
    }
}
