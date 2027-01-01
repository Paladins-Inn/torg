/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.ui;

import com.microsoft.playwright.Dialog;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.BoundingBox;
import com.microsoft.playwright.options.FilePayload;
import com.microsoft.playwright.options.LoadState;
import de.paladinsinn.torg.cen.EditorNewsData;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.core.application.paging.PageSize;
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
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The editor area in the browser on every device (ADR-058, ADR-065, concept {@code accessability.adoc}): the way of an
 * article from the draft to the main page, with an image dropped into the text, the alternative texts, a DCIS link, a
 * Torg Codex link, and the preview; the work with the keyboard only; the errors of the form and of a dropped file; a
 * concurrent change that keeps the text; and the warning about unsaved text. The editor signs in through the OIDC
 * stand-in. The articles are generated for each test.
 */
class ArticleEditorUiIT extends CenUiTestSupport {
    private static final Persona EDITOR = new Persona("syn-ui-editor", EditorNewsData.EDITOR, "SYN UI Editor",
            List.of("/cen/editor/" + EditorNewsData.FACTION));
    private static final String LIVE = "#cen-live";
    private static final String TEXT_EDITOR = "#f-text ~ .EasyMDEContainer .CodeMirror";
    private static final String TEASER_EDITOR = "#f-teaser ~ .EasyMDEContainer .CodeMirror";
    private static final String TRANSFER = "([name, type, base64]) => { const dt = new DataTransfer();"
            + " const bytes = Uint8Array.from(atob(base64), c => c.charCodeAt(0));"
            + " dt.items.add(new File([bytes], name, {type})); return dt; }";
    private static final byte[] PNG = EditorNewsData.png(320, 320);
    private static final int REFLOW_WIDTH = 320;
    /** The smallest side of a target in pixels (WCAG 2.2, 2.5.8). */
    private static final double MIN_TARGET = 24;

    @Autowired
    private SourcePersistencePort sources;
    @Autowired
    private ArticlePersistencePort articles;
    @Autowired
    private JdbcTemplate jdbc;

    private EditorNewsData data;
    private Article draft;

    @BeforeEach
    void createDraft() {
        EditorNewsData.remove(jdbc);
        data = new EditorNewsData(sources, articles);
        draft = data.draft(SourceKind.MISSION, "SYN-ED Mission");
    }

    /** The errors of the scripts; every test ends without one. */
    private final List<String> scriptErrors = new java.util.ArrayList<>();

    @AfterEach
    void removeDraftAndCheckTheScripts() {
        EditorNewsData.remove(jdbc);
        assertThat(scriptErrors).isEmpty();
    }

    @Override
    protected Page signIn(final Persona persona, final UiDevice device, final String path) {
        Page page = super.signIn(persona, device, path);
        page.onPageError(scriptErrors::add);
        return page;
    }

    private Page edit(final UiDevice device) {
        Page page = signIn(EDITOR, device, "/editor/articles/" + draft.id());
        assertThat(page.locator(TEXT_EDITOR)).isVisible();
        return page;
    }

    private static String value(final Page page, final String editor) {
        return (String) page.locator(editor).evaluate("e => e.CodeMirror.getValue()");
    }

    private static void write(final Page page, final String editor, final String text) {
        page.locator(editor).evaluate("(e, text) => { e.CodeMirror.setValue(text); e.CodeMirror.focus();"
                + " e.CodeMirror.execCommand('goDocEnd'); }", text);
    }

    private static void drop(final Page page, final String name, final String type, final byte[] content) {
        var transfer = page.evaluateHandle(TRANSFER,
                new Object[] {name, type, Base64.getEncoder().encodeToString(content)});
        page.locator(TEXT_EDITOR).scrollIntoViewIfNeeded();
        // the end of the text
        Map<?, ?> end = (Map<?, ?>) page.locator(TEXT_EDITOR).evaluate("e => { const c = e.CodeMirror.cursorCoords("
                + "{line: e.CodeMirror.lastLine()}, 'window'); return {x: c.left, y: (c.top + c.bottom) / 2}; }");
        page.locator(TEXT_EDITOR + " .CodeMirror-scroll").dispatchEvent("drop", Map.of("dataTransfer", transfer,
                "clientX", end.get("x"), "clientY", end.get("y")));
    }

    /** The accessible name of the element with the focus. */
    private static String focused(final Page page) {
        return (String) page.evaluate("() => document.activeElement.id || document.activeElement.className");
    }

    /** The links stand below the source facts: beside the text on a wide screen, below the images on a narrow one. */
    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theLinksStandBelowTheSourceFacts(final UiDevice device) {
        Page page = signIn(EDITOR, device, "/editor/articles/" + draft.id());
        BoundingBox text = page.locator(TEXT_EDITOR).boundingBox();
        BoundingBox images = page.locator("#cen-image-list").locator("xpath=ancestor::section").boundingBox();
        BoundingBox source = page.locator("#cen-source").boundingBox();
        BoundingBox links = page.locator("section[aria-labelledby='cen-links-heading']").boundingBox();

        assertThat(links.y).isGreaterThanOrEqualTo(source.y + source.height);
        assertThat(links.x).isCloseTo(source.x, within(1.0));
        if (device == UiDevice.DESKTOP) {
            assertThat(links.x).isGreaterThan(text.x + text.width);
            assertThat(links.y).isLessThan(images.y + images.height);
        } else {
            assertThat(source.y).isGreaterThanOrEqualTo(images.y + images.height);
        }
        LayoutRules.assertNoHorizontalOverflow(page);
    }

    /** The upload of a new image is the last box of the right column, and the framing of a chosen image fits into it. */
    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theUploadOfAnImageStandsBelowTheLinks(final UiDevice device) {
        Page page = edit(device);
        Locator upload = page.locator(".cen-editor-side > .cen-new-image");
        BoundingBox links = page.locator(".cen-links").boundingBox();
        BoundingBox box = upload.boundingBox();

        assertThat(box.y).isGreaterThanOrEqualTo(links.y + links.height);
        assertThat(box.x).isCloseTo(links.x, within(1.0));
        assertThat(box.width).isCloseTo(links.width, within(1.0));
        assertThat(page.locator(".cen-new-image")).hasCount(1);

        page.locator("#f-new-image-file").setInputFiles(new FilePayload("syn.png", "image/png", PNG));
        assertThat(page.locator("#f-new-image-stage")).isVisible();
        LayoutRules.assertNoHorizontalOverflow(page);
        BoundingBox stage = page.locator("#f-new-image-stage").boundingBox();
        assertThat(stage.x).isGreaterThanOrEqualTo(box.x);
        assertThat(stage.x + stage.width).isLessThanOrEqualTo(box.x + box.width);
        upload.scrollIntoViewIfNeeded();
        page.waitForLoadState(LoadState.NETWORKIDLE);
        screenshots().capture(page, "cen", "editor", "article-upload", "editor", device);
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Add the image")).click();
        assertThat(toast(page, "success", "The image is added.")).isVisible();
        assertThat(page.locator("#cen-image-list > li")).hasCount(1);
    }

    /** The languages of the article are flags; the name of a language is only the text alternative of its flag. */
    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theLanguagesOfTheArticleAreFlags(final UiDevice device) {
        Page page = signIn(EDITOR, device, "/editor/articles/" + draft.id());
        Locator german = page.locator(".cen-language-tab[value='de']");

        assertThat(german).hasText("not yet written");
        assertThat(german).hasAccessibleName("Deutsch not yet written");
        assertThat(german.locator("img")).hasAttribute("lang", "de");
        assertThat(german.locator("img")).hasJSProperty("complete", true);
        assertThat(((Number) german.locator("img").evaluate("i => i.naturalWidth")).intValue()).isPositive();
        assertThat(page.locator(".cen-language-tab img")).hasCount(4);
        assertThat(page.locator(".cen-language-bar [title], .cen-language-tabs [title]")).hasCount(0);
    }

    /** The tabs and the pager lead through the work list with the keyboard, and the filter and the page size stay. */
    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theWorkListHasTabsAndPages(final UiDevice device) {
        data.fillDrafts(SourceKind.MISSION, PageSize.LIST.limit() + 1);
        articles.save(data.draft(SourceKind.MISSION, "SYN-ED Released").release(Instant.now()));
        Page page = signIn(EDITOR, device, "/editor?kind=mission");
        Locator entries = page.locator(".cen-work-entry");
        Locator pager = page.getByRole(AriaRole.NAVIGATION, new Page.GetByRoleOptions().setName("Pages"));
        Locator tab = page.locator(".cen-tabs [aria-current='page']");

        assertThat(entries).hasCount(PageSize.LIST.limit());
        assertThat(tab).hasText("Unpublished (26)");
        LayoutRules.assertNoHorizontalOverflow(page);
        for (Locator link : pager.locator("a").all()) {
            BoundingBox box = link.boundingBox();
            assertThat(Math.min(box.width, box.height)).isGreaterThanOrEqualTo(MIN_TARGET);
            LayoutRules.assertInsideViewport(link);
        }
        pager.getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName("Next").setExact(true)).focus();
        page.keyboard().press("Enter");
        assertThat(entries).hasCount(1);
        assertThat(pager.locator("[aria-current='page']")).hasText("2");
        assertThat(page.locator("#cen-filter-kind")).hasValue("mission");

        page.locator("#page-size").selectOption("10");
        page.locator(".cen-pager form button").click();
        page.waitForURL(Pattern.compile("size=10$"));
        assertThat(entries).hasCount(10);
        assertThat(page.locator("#page-size")).hasValue("10");
        assertThat(page.locator("#cen-filter-kind")).hasValue("mission");

        page.locator(".cen-tabs a").last().focus();
        page.keyboard().press("Enter");
        assertThat(tab).hasText("Published (1)");
        assertThat(entries).containsText(new String[] {"SYN-ED Released"});
        assertThat(page.locator("#cen-filter-kind")).hasValue("mission");
        assertThat(page.locator("#cen-filter-state")).hasCount(0);
        LayoutRules.assertNoHorizontalOverflow(page);
        LayoutRules.assertInsideViewport(entries.first().getByRole(AriaRole.LINK).first());
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void anArticleGoesFromTheDraftToTheMainPage(final UiDevice device) {
        Page page = signIn(EDITOR, device, "/editor");
        LayoutRules.assertNoHorizontalOverflow(page);
        page.waitForLoadState(LoadState.NETWORKIDLE);
        screenshots().capture(page, "cen", "editor", "work-list", "editor", device);
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Edit SYN-ED Mission")).click();
        assertThat(page.locator("h1")).hasText("Edit: SYN-ED Mission");
        assertThat(page.locator("#cen-source")).containsText("SYN-ED summary of SYN-ED Mission");
        LayoutRules.assertNoHorizontalOverflow(page);

        page.locator("#f-title").fill("SYN-ED Headline");
        write(page, TEASER_EDITOR, "SYN-ED new teaser.");
        write(page, TEXT_EDITOR, "SYN-ED new text. ");
        drop(page, "drop.png", "image/png", PNG);

        // the cursor waits at the place of the alternative text
        assertThat(toast(page, "success", "The image is inserted. Type its alternative text now.")).isVisible();
        page.keyboard().insertText("SYN-ED dropped");
        // on touch devices, CodeMirror reads the typed text a moment later
        page.waitForFunction("s => /^SYN-ED new text\\. !\\[SYN-ED dropped]\\(image:[0-9a-f-]{36}\\)$/"
                + ".test(document.querySelector(s).CodeMirror.getValue())", TEXT_EDITOR);
        assertThat(page.locator("#cen-image-list > li")).hasCount(1);

        page.locator("#f-image-1-title").check();
        page.locator("#f-title-image-alt").fill("SYN-ED title picture");
        // the focal point moves with the keyboard
        Locator marker = page.locator("#f-image-1-stage [data-framing-marker]");
        marker.focus();
        for (int step = 0; step < 5; step++) {
            page.keyboard().press("Shift+ArrowUp");
        }
        assertThat(page.locator("#f-image-1-focal-y")).hasValue("0");
        assertThat(page.locator(LIVE)).containsText("0 % from the top");

        page.locator("#cen-link-query").fill("syn-ed mis");
        assertThat(page.locator(LIVE)).hasText("Matches: 1.");
        page.locator(TEXT_EDITOR).evaluate("e => e.CodeMirror.execCommand('goDocEnd')");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Insert link to SYN-ED Mission")).click();
        assertThat(value(page, TEXT_EDITOR)).endsWith("[SYN-ED Mission](https://dcis.example.org/missions/"
                + draft.source().id() + ")");
        page.locator("#f-codex-url").fill("https://codex.example.org/spells/syn");
        page.locator("#f-codex-text").fill("SYN spell");
        page.locator("#cen-codex-insert").click();
        page.waitForFunction("s => document.querySelector(s).CodeMirror.getValue()"
                + ".endsWith('[SYN spell](https://codex.example.org/spells/syn)')", TEXT_EDITOR);
        assertThat(toast(page, "success", "The link is inserted.").first()).isVisible();
        LayoutRules.assertNoHorizontalOverflow(page);
        page.evaluate("() => { document.activeElement.blur(); window.scrollTo({top: 0, behavior: 'instant'}); }");
        // the screenshot shows the page without the toasts of the last seconds
        page.locator("#cen-toasts .toast").evaluateAll("toasts => toasts.forEach(toast => toast.remove())");
        // the bar sticks to the lower edge of the screen; in the picture of the whole page it stands at the end
        Locator bar = page.locator(".cen-action-bar");
        bar.evaluate("e => { e.style.position = 'static'; }");
        screenshots().capture(page, "cen", "editor", "article", "editor", device);
        bar.evaluate("e => { e.style.position = ''; }");

        Page preview = page.waitForPopup(() -> page.locator("#cen-preview").click());
        assertThat(preview.locator("h1")).hasText("SYN-ED Headline");
        assertThat(preview.locator(".cen-article-image img")).hasAttribute("alt", "SYN-ED title picture");
        assertThat(preview.locator(".cen-article-text img")).hasAttribute("alt", "SYN-ED dropped");
        assertThat(preview.locator(".cen-article-text a")).hasCount(2);
        assertThat(preview.locator("#cen-article-edit")).hasCount(0);
        LayoutRules.assertNoHorizontalOverflow(preview);
        preview.waitForLoadState(LoadState.NETWORKIDLE);
        screenshots().capture(preview, "cen", "editor", "preview", "editor", device);
        String previewStyle = preview.locator(".cen-article-image img").getAttribute("style");
        preview.close();
        assertThat(articles.findById(draft.id()).orElseThrow().state()).isEqualTo(ArticleState.IN_EDIT);

        page.locator("#cen-release").click();
        assertThat(toast(page, "success", "The article is released and appears on the main page.")).isVisible();
        assertThat(page.locator(LIVE)).containsText("The article is released and appears on the main page.");
        page.locator("#cen-article-state a").click();
        assertThat(page.locator("h1")).hasText("SYN-ED Headline");
        assertTheEditButton(page, device);
        assertThat(page.locator(".cen-article-image img")).hasAttribute("style", previewStyle);
        assertThat(previewStyle).contains("top:0%");
        page.locator(".cen-brand").click();
        assertThat(page.locator(".cen-lead .cen-teaser")).containsText("SYN-ED new teaser.");
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theKeyboardAloneWritesAndSaves(final UiDevice device) {
        Page page = edit(device);
        page.locator("#f-title").focus();
        page.keyboard().press("Control+a");
        page.keyboard().type("SYN-ED Keys");
        page.keyboard().press("Tab");
        assertThat(focused(page)).contains("heading");
        assertThat(page.locator(".editor-toolbar").first())
                .hasAttribute("aria-label", "Formatting tools: Teaser (required for the release)");
        page.keyboard().press("ArrowRight");
        assertThat(focused(page)).contains("bold");
        page.keyboard().press("Tab");
        assertThat(page.locator(TEASER_EDITOR)).hasClass(Pattern.compile("CodeMirror-focused"));
        assertThat((String) page.evaluate("() => document.activeElement.getAttribute('aria-labelledby')"))
                .isEqualTo("f-teaser-label");
        assertThat((String) page.evaluate("() => document.activeElement.getAttribute('aria-describedby')"))
                .isEqualTo("f-teaser-help f-teaser-keys");
        assertThat((String) page.locator(TEASER_EDITOR).evaluate("e => getComputedStyle(e).outlineStyle"))
                .isEqualTo("solid");
        page.keyboard().press("Control+a");
        page.keyboard().type("SYN-ED typed");
        page.keyboard().press("Escape");
        page.keyboard().press("Tab");
        assertThat(focused(page)).contains("heading");
        page.keyboard().press("Escape");
        page.keyboard().press("Shift+Tab");
        assertThat(page.locator(TEASER_EDITOR)).hasClass(Pattern.compile("CodeMirror-focused"));
        assertThat(value(page, TEASER_EDITOR)).isEqualTo("SYN-ED typed");

        // the Enter key searches in the link picker and does not save
        page.locator("#cen-link-query").focus();
        page.keyboard().type("syn-ed");
        page.keyboard().press("Enter");
        assertThat(page.locator("#cen-link-results li")).hasCount(1);
        assertThat(toast(page, "success", "The article is saved.")).hasCount(0);
        page.keyboard().press("Tab");
        page.keyboard().press("Tab");
        assertThat(page.locator("#cen-link-results button")).isFocused();
        page.keyboard().press("Enter");
        // the link goes to the editor that had the focus last
        assertThat(value(page, TEASER_EDITOR)).startsWith("SYN-ED typed[SYN-ED Mission](");

        page.locator("#cen-save").focus();
        page.keyboard().press("Enter");
        assertThat(toast(page, "success", "The article is saved.")).isVisible();
        assertThat(page.locator("#f-title")).hasValue("SYN-ED Keys");
        assertThat(articles.findById(draft.id()).orElseThrow().variants().get("en").teaser())
                .startsWith("SYN-ED typed[");

        // the image file is chosen with its native input; the Enter key in the alternative text inserts the image
        page.locator("#f-new-image-file").setInputFiles(new FilePayload("keys.png", "image/png", PNG));
        assertThat(page.locator(LIVE)).containsText("Image chosen: keys.png");
        page.locator("button[formaction$='/images']").focus();
        page.keyboard().press("Enter");
        assertThat(toast(page, "success", "The image is added.")).isVisible();
        page.locator("#f-image-1-insert-alt").focus();
        page.keyboard().type("SYN-ED [keys]");
        page.keyboard().press("Enter");
        assertThat(value(page, TEXT_EDITOR)).contains("![SYN-ED \\[keys\\]](image:");
        assertThat(page.locator(TEXT_EDITOR)).hasClass(Pattern.compile("CodeMirror-focused"));
        page.setViewportSize(REFLOW_WIDTH, 640);
        LayoutRules.assertNoHorizontalOverflow(page);
        LayoutRules.assertInsideViewport(page.locator("#cen-save"));
        LayoutRules.assertInsideViewport(page.locator("#f-image-1-title"));
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void errorsTakeTheFocusAndLeadToTheirFields(final UiDevice device) {
        Page page = edit(device);
        write(page, TEXT_EDITOR, " ");
        page.locator("#cen-release").click();

        Locator summary = page.locator("#cen-error-summary");
        assertThat(summary).isFocused();
        assertThat(summary).containsText("Enter an article text.");
        assertThat((String) page.locator(TEXT_EDITOR).evaluate("e => { const i = e.CodeMirror.getInputField();"
                + " return i.getAttribute('aria-invalid') + '|' + i.getAttribute('aria-describedby') + '|'"
                + " + (i.tagName === 'TEXTAREA' || i.getAttribute('role') === 'textbox'); }"))
                .isEqualTo("true|f-text-error f-text-help f-text-keys|true");
        summary.locator("a").click();
        assertThat(page.locator(TEXT_EDITOR)).hasClass(Pattern.compile("CodeMirror-focused"));
        LayoutRules.assertNoHorizontalOverflow(page);

        // a dropped file that is no image for the server, and one that is too large
        drop(page, "broken.png", "image/png", new byte[] {1, 2, 3});
        assertThat(page.locator("#cen-inline-error")).containsText("The image was not accepted.");
        assertThat(page.locator(LIVE)).containsText("The image was not accepted.");
        drop(page, "large.png", "image/png", new byte[1024 * 1024 + 1]);
        assertThat(page.locator("#cen-inline-error")).isVisible();
        assertThat(page.locator("#cen-image-list > li")).hasCount(0);
        page.locator("#f-new-image-file").setInputFiles(
                new FilePayload("large.png", "image/png", new byte[1024 * 1024 + 1]));
        page.locator("#cen-save").click();
        assertThat(page.locator("#f-new-image-file")).isFocused();
        assertThat(page.locator("#f-new-image-file")).hasAttribute("aria-invalid", "true");

        page.locator("#f-codex-url").fill("https://example.org/x");
        page.keyboard().press("Enter");
        assertThat(page.locator("#f-codex-url-error")).hasText("This is no address of the Torg Codex.");
        assertThat(page.locator("#f-codex-url")).isFocused();
        assertThat(page.locator("#f-codex-url")).hasAttribute("aria-describedby", "f-codex-url-error");
    }

    /** The deletion of a translation asks first, takes the focus, and works with the keyboard alone. */
    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void aTranslationIsDeletedAfterAQuestion(final UiDevice device) {
        articles.save(draft.withVariant(new ArticleVariant("de", "SYN-ED Titel", "SYN Anreisser", "SYN-ED Worte"),
                Instant.now()));
        Page page = signIn(EDITOR, device, "/editor/articles/" + draft.id() + "?language=de");
        write(page, TEXT_EDITOR, "SYN-ED unsaved words");

        page.locator("#cen-delete-variant").focus();
        page.keyboard().press("Enter");
        Locator question = page.locator("#cen-delete-variant-question");
        assertThat(question).isFocused();
        assertThat(question).hasAccessibleName("Delete the text in this language (Deutsch)?");
        LayoutRules.assertNoHorizontalOverflow(page);
        for (String button : List.of("#cen-delete-variant-confirm", "#cen-delete-variant-cancel")) {
            BoundingBox box = page.locator(button).boundingBox();
            assertThat(Math.min(box.width, box.height)).isGreaterThanOrEqualTo(MIN_TARGET);
        }
        page.keyboard().press("Tab");
        assertThat(page.locator("#cen-delete-variant-confirm")).isFocused();
        page.keyboard().press("Tab");
        page.keyboard().press("Enter");
        assertThat(toast(page, "warning", "The text is not deleted.")).isVisible();
        assertThat(value(page, TEXT_EDITOR)).isEqualTo("SYN-ED unsaved words");

        page.locator("#cen-delete-variant").click();
        page.locator("#cen-delete-variant-confirm").click();
        assertThat(toast(page, "success", "The text in this language is deleted.")).isVisible();
        Locator german = page.locator(".cen-language-tab[value='de']");
        assertThat(german).hasText("not yet written");
        assertThat(german).hasAttribute("aria-current", "page");
        assertThat(value(page, TEXT_EDITOR)).isEmpty();
        assertThat(page.locator("#cen-delete-variant")).hasCount(0);
        assertThat(articles.findById(draft.id()).orElseThrow().variants()).containsOnlyKeys("en");

        // the last text of the article stays, and the reason takes the focus
        page.locator(".cen-language-tab[value='en']").click();
        page.locator("#cen-delete-variant").click();
        assertThat(page.locator("#cen-error-summary")).isFocused();
        assertThat(page.locator("#cen-error-summary")).containsText("This is the only text of the article");
    }

    /** Without JavaScript, the question and both answers are plain buttons of the form. */
    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void aTranslationIsDeletedWithoutJavaScript(final UiDevice device) {
        articles.save(draft.withVariant(new ArticleVariant("de", "SYN-ED Titel", "SYN Anreisser", "SYN-ED Worte"),
                Instant.now()));
        Page page = signIn(EDITOR, device, "/editor");
        page.route("**/*.js", Route::abort);
        page.navigate(url("/editor/articles/" + draft.id() + "?language=de"));
        assertThat(page.locator(".CodeMirror")).hasCount(0);
        page.locator("#f-text").fill("SYN-ED unsaved words");

        page.locator("#cen-delete-variant").click();
        page.locator("#cen-delete-variant-cancel").click();
        assertThat(page.locator("#f-text")).hasValue("SYN-ED unsaved words");
        page.locator("#cen-delete-variant").click();
        page.locator("#cen-delete-variant-confirm").click();

        assertThat(toast(page, "success", "The text in this language is deleted.")).isVisible();
        assertThat(page.locator(".cen-language-tab[value='de']")).hasText("not yet written");
        assertThat(articles.findById(draft.id()).orElseThrow().variants()).containsOnlyKeys("en");
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void aPublicationBesideTheEditorNeverLosesTheText(final UiDevice device) {
        Page page = edit(device);
        write(page, TEXT_EDITOR, "SYN-ED my own words");
        articles.save(draft.withVariant(new ArticleVariant("en", "SYN-ED Mission", "SYN-ED teaser.",
                "SYN-ED words of another editor"), Instant.now()).release(Instant.now()));

        page.locator("#cen-save").click();

        assertThat(page.locator("#cen-conflict")).isFocused();
        Locator conflict = toast(page, "warning", "Nothing was saved.");
        assertThat(conflict).containsText("The article changed while you edited it");
        conflict.locator(".btn-close").click();
        assertThat(conflict).hasCount(0);
        assertThat(value(page, TEXT_EDITOR)).isEqualTo("SYN-ED my own words");
        assertThat(page.locator("#cen-stored-text")).hasValue("SYN-ED words of another editor");
        LayoutRules.assertNoHorizontalOverflow(page);
        page.locator("#cen-save").click();
        assertThat(toast(page, "success", "The article is saved.")).isVisible();
        assertThat(articles.findById(draft.id()).orElseThrow().variants().get("en").text())
                .isEqualTo("SYN-ED my own words");
    }

    /** Unsaved text travels with the form through the language tabs and is stored only by saving (ADR-071). */
    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void unsavedTextStaysThroughTheTabsUntilItIsSaved(final UiDevice device) {
        Page page = edit(device);
        write(page, TEXT_EDITOR, "SYN-ED unsaved \"words\"\n\nand a second line");

        page.locator(".cen-language-tab[value='de']").click();
        assertThat(page.locator("input[name='language']")).hasValue("de");
        assertThat(page.locator(".cen-language-tab[value='en']")).hasText("not saved");
        write(page, TEXT_EDITOR, "SYN-ED Worte");
        page.locator(".cen-language-tab[value='en']").click();
        assertThat(value(page, TEXT_EDITOR)).isEqualTo("SYN-ED unsaved \"words\"\n\nand a second line");
        assertThat(page.locator(".cen-language-tab[value='de']")).hasText("not saved");
        assertThat(articles.findById(draft.id()).orElseThrow().variants()).containsOnlyKeys("en");
        LayoutRules.assertNoHorizontalOverflow(page);

        page.locator("#cen-save").click();
        assertThat(toast(page, "success", "The article is saved.")).isVisible();
        Map<String, ArticleVariant> saved = articles.findById(draft.id()).orElseThrow().variants();
        assertThat(saved.get("en").text()).isEqualTo("SYN-ED unsaved \"words\"\n\nand a second line");
        assertThat(saved.get("de").text()).isEqualTo("SYN-ED Worte");
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void unsavedTextWarnsAndKeepsTheSessionAlive(final UiDevice device) {
        Page page = signIn(EDITOR, device, "/editor");
        page.clock().install();
        page.navigate(url("/editor/articles/" + draft.id()));
        assertThat(page.locator(TEXT_EDITOR)).isVisible();
        write(page, TEXT_EDITOR, "SYN-ED unsaved");

        page.waitForResponse(response -> response.url().endsWith("/editor/session") && response.status() == 204,
                () -> page.clock().runFor(600_000));
        List<String> dialogs = new java.util.ArrayList<>();
        page.onDialog(dialog -> {
            dialogs.add(dialog.type());
            dialog.dismiss();
        });
        // A link that leaves the page warns; a language tab keeps the text in the form instead.
        page.locator("#cen-delete-article").click();
        page.waitForCondition(() -> !dialogs.isEmpty());
        assertThat(dialogs).containsOnly("beforeunload");
        assertThat(value(page, TEXT_EDITOR)).isEqualTo("SYN-ED unsaved");
        page.offDialog(Dialog::dismiss);
        page.locator("#cen-save").click();
        assertThat(toast(page, "success", "The article is saved.")).isVisible();
        page.locator(".cen-language-tab[value='de']").click();
        assertThat(page.locator("input[name='language']")).hasValue("de");
        assertThat(page.locator(TEXT_EDITOR)).hasAttribute("lang", "de");
        assertThat(page.locator("html")).hasAttribute("lang", "en-GB");
    }

    /** The history opens on the page with the keyboard and leaves the unsaved text alone (ADR-066). */
    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theHistoryShowsTheChangedValuesBesideUnsavedText(final UiDevice device) {
        articles.save(draft.withVariant(new ArticleVariant("en", "SYN-ED Mission", "SYN-ED teaser.", "SYN-ED reworded."),
                java.time.Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS)));
        Page page = edit(device);
        page.waitForFunction("() => document.readyState === 'complete' && window.htmx");
        write(page, TEXT_EDITOR, "SYN-ED unsaved.");

        page.locator("#cen-history > summary").focus();
        page.keyboard().press("Enter");
        Locator entries = page.locator("#cen-history details.torg-history-changes");
        assertThat(entries).hasCount(2);
        entries.first().locator("summary").focus();
        page.keyboard().press("Enter");

        Locator values = entries.first().locator("table.torg-history-values");
        assertThat(values).containsText("SYN-ED reworded.");
        LayoutRules.assertVisible(values);
        LayoutRules.assertNoHorizontalOverflow(page);
        assertThat(value(page, TEXT_EDITOR)).isEqualTo("SYN-ED unsaved.");
    }

    /** The button above the published article opens its editing page. */
    private void assertTheEditButton(final Page page, final UiDevice device) {
        Locator edit = page.locator("#cen-article-edit");
        assertThat(edit).hasAccessibleName("Edit this article");
        LayoutRules.assertInsideViewport(edit);
        LayoutRules.assertNoHorizontalOverflow(page);
        page.waitForLoadState(LoadState.NETWORKIDLE);
        screenshots().capture(page, "cen", "news", "article-edit", "editor", device);
        edit.focus();
        page.keyboard().press("Enter");
        assertThat(page.locator("h1")).hasText("Edit: SYN-ED Headline");
        page.goBack();
        assertThat(page.locator("h1")).hasText("SYN-ED Headline");
    }
}
