/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeyCreatedView;
import de.paladinsinn.torg.core.test.ui.UiBrowser;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import de.paladinsinn.torg.core.test.ui.UiTest;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The shared script {@code /torg/js/copy.js} (ADR-061, ADR-064) on the page of a new API key: the button copies the key,
 * and it selects the key for a copy by hand if the browser refuses the copy or has no clipboard. The clipboard is
 * simulated, so the tests need no permission of the browser.
 */
@UiTest
class CopyScriptTest {
    private static final String SECURE = "https://torg.test/";
    /** Without HTTPS the browser offers no clipboard. */
    private static final String INSECURE = "http://torg.test/";
    private static final String KEY = "torg_syn.synthetic-secret";
    private static final String DONE = "The API key is in the clipboard.";
    private static final String BY_HAND = "Please copy it with Ctrl+C.";
    private static final String CLIPBOARD = "Object.defineProperty(navigator, 'clipboard', { value: { writeText: text => {"
            + " window.copied = (window.copied || []).concat(text); return %s; } } });";
    private static final String ACCEPTS = CLIPBOARD.formatted("Promise.resolve()");
    private static final String REFUSES = CLIPBOARD.formatted("Promise.reject(new Error('refused'))");
    private static final String SELECTED = "() => { const field = document.activeElement;"
            + " return field.value.substring(field.selectionStart, field.selectionEnd); }";

    private static TemplateEngine engine;
    private BrowserContext context;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-copy-script-test-classes"), ContentType.Html,
                CopyScriptTest.class.getClassLoader());
    }

    @AfterEach
    void close() {
        context.close();
    }

    private static String created() {
        var output = new StringOutput();
        engine.render("torg/user-profile/apiKeyCreated.jte", Map.of("view", new ApiKeyCreatedView(KEY, "torg_syn",
                "Synthetic", "No role", "2027-06-30", "X-API-Key", "/up/1?tab=api-keys"), "t", WebFixtures.EN), output);
        return output.toString();
    }

    private Page open(final String base, final String init, final String head, final String end) {
        context = UiBrowser.shared().newContext(UiDevice.DESKTOP);
        Page page = context.newPage();
        page.clock().install();
        page.addInitScript(init);
        page.route(base + "page.html", route -> route.fulfill(new Route.FulfillOptions().setStatus(200)
                .setContentType("text/html; charset=utf-8").setBody("<!doctype html><html lang=\"en\"><head>" + head
                        + "</head><body>" + created() + end + "</body></html>")));
        page.route(base + "copy.js", route -> route.fulfill(new Route.FulfillOptions().setStatus(200)
                .setContentType("application/javascript; charset=utf-8").setBody(script())));
        page.navigate(base + "page.html");
        return page;
    }

    private Page open(final String base, final String init) {
        return open(base, init, "<script src=\"copy.js\" defer></script>", "");
    }

    private static String script() {
        try {
            return new ClassPathResource("META-INF/resources/torg/js/copy.js")
                    .getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void click(final Page page) {
        page.locator("[data-torg-copy]").click();
    }

    private static void waitForStatus(final Page page, final String text) {
        page.waitForCondition(() -> text.equals(page.locator("#torg-up-ak-copy-status").textContent()));
    }

    private static String icon(final Page page) {
        return page.locator("[data-torg-copy] .bi").getAttribute("class");
    }

    @Test
    void theButtonCopiesTheKeyAndSaysSoForAShortTime() {
        Page page = open(SECURE, ACCEPTS);

        click(page);
        waitForStatus(page, DONE);

        assertThat(page.evaluate("() => window.copied")).isEqualTo(List.of(KEY));
        assertThat(icon(page)).contains("bi-check-lg").doesNotContain("bi-clipboard");
        assertThat(page.locator("#torg-up-ak-copy-status").getAttribute("role")).isEqualTo("status");
        page.clock().runFor(2_000);
        assertThat(icon(page)).contains("bi-clipboard").doesNotContain("bi-check-lg");
    }

    @Test
    void aSecondClickStartsTheTimeAgain() {
        Page page = open(SECURE, ACCEPTS);
        page.clock().pauseAt(System.currentTimeMillis() + 60_000);

        click(page);
        waitForStatus(page, DONE);
        page.clock().runFor(1_500);
        click(page);
        waitForStatus(page, DONE);
        page.clock().runFor(1_000);

        assertThat(page.evaluate("() => window.copied.length")).isEqualTo(2);
        assertThat(icon(page)).contains("bi-check-lg");
    }

    @Test
    void aRefusedCopySelectsTheKeyForACopyByHand() {
        Page page = open(SECURE, REFUSES);

        click(page);
        waitForStatus(page, BY_HAND);

        assertThat(page.evaluate(SELECTED)).isEqualTo(KEY);
        assertThat(icon(page)).contains("bi-clipboard").doesNotContain("bi-check-lg");
    }

    @Test
    void withoutASecureContextTheKeyIsSelectedForACopyByHand() {
        Page page = open(INSECURE, "");
        assertThat(page.evaluate("() => navigator.clipboard === undefined")).isEqualTo(true);

        click(page);
        waitForStatus(page, BY_HAND);

        assertThat(page.evaluate(SELECTED)).isEqualTo(KEY);
    }

    @Test
    void theKeyStaysInItsFieldOnly() {
        Page page = open(SECURE, ACCEPTS);

        click(page);
        waitForStatus(page, DONE);

        assertThat(page.locator("body").innerText()).doesNotContain(KEY);
        assertThat(page.locator("[data-torg-message]").count()).isZero();
    }

    /** The layouts load the script in the head, with or without {@code defer}, or at the end of the page. */
    @ParameterizedTest
    @ValueSource(strings = {"<script src=\"copy.js\" defer></script>|", "<script src=\"copy.js\"></script>|",
        "|<script src=\"copy.js\"></script>"})
    void theScriptShowsTheButtonWhereverThePageLoadsIt(final String places) {
        String[] parts = places.split("\\|", -1);

        Page page = open(SECURE, ACCEPTS, parts[0], parts[1]);

        assertThat(page.locator("[data-torg-copy]").isVisible()).isTrue();
    }

    @Test
    void withoutTheScriptTheButtonIsHidden() {
        Page page = open(SECURE, ACCEPTS, "", "");

        assertThat(page.locator("[data-torg-copy]").isHidden()).isTrue();
    }
}
