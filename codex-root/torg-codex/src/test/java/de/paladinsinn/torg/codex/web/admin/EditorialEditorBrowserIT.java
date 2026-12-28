/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import de.paladinsinn.torg.codex.data.repository.SpellRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Real headless Chrome/Chromium authoring round trip (T018): EasyMDE toolbar formatting from local assets, a
 * server-rendered free-tier "Simulated reader" preview that leaves the draft untouched, error retention,
 * explicit save and reopen, discard, the native form fallback and parity with the anonymous reader view. T043:
 * positive and negated DRM markers and a Codex link inserted with the toolbar from eligible choices, ownership
 * switches that render the owner and non-owner passages and the purchase teaser exactly like saved reader views of
 * real readers, unchanged source, catalog and reader state, late preview responses that are dropped, and denied
 * previews for out-of-scope drafts and for irrelevant, unauthorized or free-tier ownership selections.
 */
@Sql(scripts = {"/sql/editorial-suite-browser.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-catalog-seed.sql"}, executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = {"/sql/editorial-suite-browser.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-tags-cleanup.sql", "/sql/editorial-created-cleanup.sql",
        "/sql/editorial-catalog-cleanup.sql"}, executionPhase = AFTER_TEST_CLASS)
@lombok.RequiredArgsConstructor(onConstructor_ = @Autowired)
class EditorialEditorBrowserIT extends EditorialTestSupport {
    private static final String SUITE = "browser";
    private static final String A = SUITE + "-a";
    private static final String B = SUITE + "-b";
    private static final String OWNED = "preview.owned";
    private static final String SLOW = "SlowPreviewMarker";
    private static final long LATE_MILLIS = 1500;
    /** A request body with this marker gets a server error from the proxy, without reaching the application. */
    private static final String FAIL = "FailingPreviewMarker";
    private static final String SOURCE = "Draft. <IF:" + B + ">Owned passage.</IF><IF:!" + B + ">Alternative.</IF>";
    private static final Set<String> FORWARDED = Set.of("content-type", "accept", "hx-request", "hx-target",
            "hx-trigger", "hx-current-url");
    private static final String EDITOR = "document.getElementById('field-text').editorialEditor";

    private final WebApplicationContext context;
    private final SpellRepository spells;
    private final TransactionTemplate transactions;
    private MockMvc mvc;
    private HttpServer server;
    private MockHttpSession session;
    private volatile RequestPostProcessor reader;
    private String base;

    @BeforeEach
    void setup() throws IOException {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/", this::proxy);
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private static UUID spell(int slot) {
        return fixtureId(SUITE, slot);
    }

    @Test
    void authorsFormatsPreviewsSavesAndReopensWithFreeTierParity() throws Exception {
        String chrome = CdpBrowser.findChrome();
        Assumptions.assumeTrue(chrome != null, "Headless Chrome/Chromium is required");
        session = browserLogin(mvc, "browser-chief", List.of(CHIEF));
        String edit = "/admin/catalog/spells/" + spell(3);

        try (var browser = CdpBrowser.launch(chrome, base + "/admin/catalog/spells?q=Editorial%20spell%203")) {
            browser.await("document.querySelector('#editorial-results a[data-record=\"" + spell(3) + "\"]')");
            browser.eval("document.querySelector('#editorial-results a[data-record=\"" + spell(3) + "\"]').click()");
            awaitEditor(browser);
            assertThat(browser.eval("location.pathname")).isEqualTo(edit);
            assertLocalAssetsOnly(browser);
            assertThat(browser.eval("['heading','bold','italic','unordered-list','ordered-list','link']"
                    + ".every(n => document.querySelector('.editor-toolbar button.' + n))")).isEqualTo("true");
            assertThat(browser.eval("['preview','side-by-side','fullscreen','guide','image','upload-image']"
                    + ".some(n => document.querySelector('.editor-toolbar .' + n))")).isEqualTo("false");
            assertThat(browser.eval(EDITOR + ".value()")).isEqualTo(SOURCE);

            browser.eval("(() => { const cm = " + EDITOR + ".codemirror; cm.setSelection({line:0,ch:0},{line:0,ch:6});"
                    + " document.querySelector('.editor-toolbar button.bold').click();"
                    + " cm.replaceRange('\\n\\nNew heading', {line: cm.lastLine()}); cm.setCursor({line: cm.lastLine(), ch: 2});"
                    + " document.querySelector('.editor-toolbar button.heading').click();"
                    + " cm.replaceRange('\\n\\nItem', {line: cm.lastLine()}); cm.setCursor({line: cm.lastLine(), ch: 1});"
                    + " document.querySelector('.editor-toolbar button.unordered-list').click(); return 'ok'; })()");
            String formatted = "**Draft.** <IF:" + B + ">Owned passage.</IF><IF:!" + B + ">Alternative.</IF>"
                    + "\n\n## New heading\n\n* Item";
            assertThat(browser.eval(EDITOR + ".value()")).isEqualTo(formatted);
            browser.eval("(() => { const f = document.getElementById('field-castingTime'); f.value = 'Edited casting';"
                    + " f.dispatchEvent(new Event('input', {bubbles: true})); return 'ok'; })()");

            browser.eval("document.getElementById('editorial-preview-button').click()");
            browser.await("document.querySelector('#editorial-preview .editorial-preview-prose strong')");
            String preview = browser.eval("document.getElementById('editorial-preview').innerHTML");
            assertThat(preview).contains("Simulated reader").contains("<strong>Draft.</strong>")
                    .contains("<h2>New heading</h2>").contains("<li>Item</li>").contains("Alternative.")
                    .doesNotContain("Owned passage").doesNotContain("&lt;IF");
            assertThat(browser.eval(EDITOR + ".value()")).isEqualTo(formatted);
            assertThat(browser.eval("document.getElementById('field-castingTime').value")).isEqualTo("Edited casting");
            assertThat(browser.eval("location.pathname")).isEqualTo(edit);
            assertThat(browser.eval("localStorage.length")).isEqualTo("0");
            assertThat(text(3)).isEqualTo(SOURCE);

            browser.eval(EDITOR + ".value(" + EDITOR + ".value() + ' <IF:" + B + ">broken')");
            browser.eval("document.getElementById('editorial-save').click()");
            browser.await("document.querySelector('#editorial-messages .alert-danger') && " + EDITOR);
            assertThat(browser.eval(EDITOR + ".value()")).isEqualTo(formatted + " <IF:" + B + ">broken");
            assertThat(browser.eval("document.getElementById('field-castingTime').value")).isEqualTo("Edited casting");
            assertThat(text(3)).isEqualTo(SOURCE);
            assertMarkupProblemBelowEditor(browser);
            assertThat(browser.eval("document.querySelector('#editorial-messages .alert-danger').textContent"))
                    .contains("text: A publication condition is malformed");
            browser.eval("document.getElementById('editorial-preview-button').click()");
            browser.await("document.querySelector('#editorial-preview .alert-warning')");
            assertMarkupProblemBelowEditor(browser);

            browser.eval(EDITOR + ".value(" + quoted(formatted) + ")");
            browser.eval("document.getElementById('editorial-save').click()");
            browser.await("document.querySelector('.torg-toast-success') && " + EDITOR);
            assertThat(text(3)).isEqualTo(formatted);
            assertThat(spells.findById(spell(3)).orElseThrow().getCastingTime()).isEqualTo("Edited casting");

            browser.navigate(base + edit);
            awaitEditor(browser);
            assertThat(browser.eval(EDITOR + ".value()")).isEqualTo(formatted);
            browser.eval("document.getElementById('editorial-preview-button').click()");
            browser.await("document.querySelector('#editorial-preview .editorial-preview-prose strong')");
            String simulated = browser.eval("document.querySelector('#editorial-preview .editorial-preview-prose').innerHTML");

            browser.navigate(base + "/spells/" + spell(3));
            browser.await("document.readyState === 'complete' && document.querySelector('.codex-prose')");
            String reader = browser.eval("[...document.querySelectorAll('.codex-prose')].map(e => e.innerHTML)"
                    + ".find(h => h.includes('Alternative.'))");
            assertThat(simulated).isEqualTo(reader).contains("Alternative.").doesNotContain("Owned passage")
                    .isNotEqualTo(formatted);

            browser.navigate(base + edit);
            awaitEditor(browser);
            browser.eval(EDITOR + ".value(" + EDITOR + ".value() + ' Discarded words')");
            browser.eval("window.confirm = () => true");
            browser.eval("document.getElementById('editorial-discard').click()");
            browser.await("document.readyState === 'complete' && " + EDITOR + " && !" + EDITOR
                    + ".value().includes('Discarded')");
            assertThat(text(3)).isEqualTo(formatted);

            browser.command("Emulation.setScriptExecutionDisabled", "{\"value\":true}");
            browser.navigate(base + edit + "?fallback");
            browser.await("document.readyState === 'complete' && location.search === '?fallback'"
                    + " && document.getElementById('field-text')");
            assertThat(browser.eval("document.querySelector('.EasyMDEContainer') === null")).isEqualTo("true");
            assertThat(browser.eval("document.getElementById('field-text').value")).isEqualTo(formatted);
            browser.eval("document.getElementById('field-text').value += '\\n\\nNative save.'");
            browser.eval("document.getElementById('editorial-preview-button').click()");
            browser.await("document.readyState === 'complete' && document.querySelector('#editorial-preview .editorial-preview-prose')"
                    + " && document.querySelector('#editorial-preview').innerHTML.includes('Native save.')");
            assertThat(browser.eval("document.getElementById('field-text').value")).endsWith("Native save.");
            assertThat(text(3)).isEqualTo(formatted);
            browser.eval("document.getElementById('editorial-save').click()");
            // The server renders the toast visible, so it shows without JavaScript (ADR-024).
            browser.await("document.readyState === 'complete'"
                    + " && document.querySelector('[data-torg-toast-code=\"editorial-entry-saved\"].show')");
            assertThat(text(3)).isEqualTo(formatted + "\n\nNative save.");
        }
    }

    @Test
    void outOfScopeEditorsAndNonEditorsReceiveNoPreview() throws Exception {
        var aOnly = browserLogin(mvc, "browser-a-only", List.of(editorRole(SUITE + "-a")));
        String draft = "Unauthorized draft words";
        var denied = mvc.perform(post("/admin/catalog/spells/" + spell(6) + "/preview").session(aOnly).with(csrf())
                .header("HX-Request", "true").param("revision", "0").param("values.text", draft)).andReturn().getResponse();
        assertThat(denied.getStatus()).isEqualTo(404);
        assertThat(denied.getContentAsString()).doesNotContain("Simulated reader").doesNotContain(draft)
                .doesNotContain("Owned passage");

        var anonymous = mvc.perform(post("/admin/catalog/spells/" + spell(3) + "/preview").with(csrf())
                .header("HX-Request", "true").param("values.text", draft)).andReturn().getResponse();
        assertThat(anonymous.getStatus()).isBetween(300, 403);
        assertThat(anonymous.getContentAsString()).doesNotContain("Simulated reader").doesNotContain(draft);
        assertThat(text(6)).isEqualTo(SOURCE);
    }

    @Test
    void insertsMarkersAndLinksAndSimulatesOwnershipLikeRealReaders() throws Exception {
        String chrome = CdpBrowser.findChrome();
        Assumptions.assumeTrue(chrome != null, "Headless Chrome/Chromium is required");
        session = browserLogin(mvc, "browser-a-b", List.of(editorRole(A), editorRole(B)));
        String edit = "/admin/catalog/spells/" + spell(7);
        String source = SOURCE + "\n\n<IF:" + B + ">Owners read this.</IF>\n\n<IF:!" + B + ">Others read this.</IF>"
                + " See <spell:editorial-spell-5>.";
        var anonymous = readerView(7);
        assertThat(anonymous.getStatus()).isEqualTo(403);
        assertThat(anonymous.getContentAsString()).doesNotContain("Alternative.");
        assertThat(readerView(7, A).getContentAsString()).contains("Alternative.").doesNotContain("read this.");

        try (var browser = CdpBrowser.launch(chrome, base + edit)) {
            awaitEditor(browser);
            assertThat(browser.eval("[...document.querySelectorAll('[data-marker-publication] option')]"
                    + ".map(o => o.value).join(',')")).isEqualTo(A + "," + B);
            assertThat(browser.eval("['owner-condition','non-owner-condition','codex-link']"
                    + ".every(n => document.querySelector('.editor-toolbar button.' + n))")).isEqualTo("true");
            browser.eval("(() => { const cm = " + EDITOR + ".codemirror;"
                    + " const select = document.querySelector('[data-marker-publication]');"
                    + " cm.replaceRange('\\n\\nOwners read this.', {line: cm.lastLine()}); let l = cm.lastLine();"
                    + " cm.setSelection({line: l, ch: 0}, {line: l, ch: cm.getLine(l).length}); select.value = '" + B + "';"
                    + " document.querySelector('.editor-toolbar button.owner-condition').click();"
                    + " cm.replaceRange('\\n\\nOthers read this.', {line: cm.lastLine()}); l = cm.lastLine();"
                    + " cm.setSelection({line: l, ch: 0}, {line: l, ch: cm.getLine(l).length});"
                    + " document.querySelector('.editor-toolbar button.non-owner-condition').click();"
                    + " cm.replaceRange(' See ', {line: cm.lastLine()}); cm.setCursor({line: cm.lastLine()});"
                    + " document.querySelector('.editor-toolbar button.codex-link').click();"
                    + " document.querySelector('[data-link-area]').value = 'spells';"
                    + " const search = document.querySelector('[data-link-search]'); search.value = 'Editorial spell';"
                    + " search.dispatchEvent(new Event('input', {bubbles: true})); return 'ok'; })()");
            browser.await("document.querySelector('[data-link-results] [data-codex-link]')");
            assertThat(browser.eval("[...document.querySelectorAll('[data-link-results] [data-codex-link]')]"
                    + ".map(b => b.dataset.codexLink).join(',')")).isEqualTo("<spell:editorial-spell-4>,<spell:editorial-spell-5>,"
                    + "<spell:editorial-spell-6>,<spell:editorial-spell-7>");
            browser.eval("(() => { document.querySelector('[data-link-results] [data-codex-link=\"<spell:editorial-spell-5>\"]').click();"
                    + " const cm = " + EDITOR + ".codemirror; cm.replaceRange('.', {line: cm.lastLine()}); return 'ok'; })()");
            assertThat(browser.eval(EDITOR + ".value()")).isEqualTo(source);
            assertThat(text(7)).isEqualTo(SOURCE);

            preview(browser);
            assertThat(browser.eval("document.getElementById('editorial-preview').innerHTML")).contains("purchase teaser")
                    .doesNotContain("read this.");
            assertThat(toggles(browser)).isEqualTo(A + ":false," + B + ":false");
            toggle(browser, A, "Others read this.");
            assertThat(prose(browser)).doesNotContain("Owners read this.");
            toggle(browser, B, "Owners read this.");
            assertThat(prose(browser)).doesNotContain("Others read this.").contains("href=\"/spells/editorial-spell-5\"");
            assertThat(toggles(browser)).isEqualTo(A + ":true," + B + ":true");

            browser.eval(EDITOR + ".value(" + quoted(source + " " + SLOW) + ")");
            browser.eval("document.getElementById('editorial-preview-button').click()");
            browser.eval(EDITOR + ".value(" + quoted(source) + ")");
            browser.eval("document.getElementById('editorial-preview-button').click()");
            browser.await("!document.getElementById('editorial-preview').classList.contains('editorial-preview-stale')"
                    + " && document.querySelector('#editorial-preview .editorial-preview-prose')");
            Thread.sleep(LATE_MILLIS * 2);
            assertThat(browser.eval("document.getElementById('editorial-preview').innerHTML")).doesNotContain(SLOW)
                    .contains("Owners read this.");
            assertThat(toggles(browser)).isEqualTo(A + ":true," + B + ":true");
            assertThat(browser.eval(EDITOR + ".value()")).isEqualTo(source);
            assertThat(browser.eval("localStorage.length")).isEqualTo("0");
            assertThat(browser.eval("JSON.stringify(Object.assign({}, sessionStorage))")).doesNotContain("read this")
                    .doesNotContain(B);
            assertThat(text(7)).isEqualTo(SOURCE);
            assertThat(readerView(7).getStatus()).isEqualTo(403);
            assertThat(readerView(7, A).getContentAsString()).contains("Alternative.").doesNotContain("read this.");

            browser.eval("document.getElementById('editorial-save').click()");
            browser.await("document.querySelector('.torg-toast-success') && " + EDITOR);
            assertThat(text(7)).isEqualTo(source);
            assertThat(browser.eval(EDITOR + ".value()")).isEqualTo(source);
            preview(browser);
            assertThat(toggles(browser)).isEqualTo(A + ":false," + B + ":false");
            toggle(browser, A, "Others read this.");
            String nonOwner = prose(browser);
            toggle(browser, B, "Owners read this.");
            String owner = prose(browser);

            reader = owner(A);
            browser.navigate(base + "/spells/" + spell(7));
            String readerOfA = readerProse(browser, "read this.");
            reader = owner(A, B);
            browser.navigate(base + "/spells/" + spell(7));
            String readerOfBoth = readerProse(browser, "read this.");
            reader = null;
            assertThat(nonOwner).isEqualTo(readerOfA).contains("Alternative.").contains("Others read this.")
                    .doesNotContain("Owne");
            assertThat(owner).isEqualTo(readerOfBoth).contains("Owned passage.").contains("Owners read this.")
                    .doesNotContain("Alternative.").doesNotContain("Others");
            assertThat(readerView(7).getStatus()).isEqualTo(403);
        } finally {
            reader = null;
        }
    }

    @Test
    void previewsDenyOutOfScopeDraftsAndIrrelevantOrUnauthorizedOwnership() throws Exception {
        List<String> before = List.of(text(3), text(4), text(5));
        var aOnly = browserLogin(mvc, "browser-a-only-simulation", List.of(editorRole(A)));
        String page = mvc.perform(get("/admin/catalog/spells/" + spell(4)).session(aOnly)).andReturn().getResponse()
                .getContentAsString();
        assertThat(page).contains("data-marker-publication").contains("<option value=\"" + A + "\"")
                .doesNotContain("<option value=\"" + B + "\"");

        String draft = "Simulated draft words";
        for (String owned : List.of("", A)) {
            var hidden = simulate(aOnly, 5, draft, owned);
            assertThat(hidden.getStatus()).isEqualTo(404);
            assertThat(hidden.getContentAsString()).doesNotContain("Simulated reader").doesNotContain(draft)
                    .doesNotContain(OWNED);
        }
        var readable = simulate(aOnly, 4, draft, A);
        assertThat(readable.getStatus()).isEqualTo(200);
        assertThat(readable.getContentAsString()).contains(draft).contains("value=\"" + A + "\"").contains("checked");
        for (String owned : List.of(B, "core-rulebook", "unknown-publication")) {
            var refused = simulate(aOnly, 4, draft, owned);
            assertThat(refused.getStatus()).as(owned).isEqualTo(403);
            assertThat(refused.getContentAsString()).contains("cannot be previewed").doesNotContain(draft)
                    .doesNotContain(OWNED);
        }

        var chief = browserLogin(mvc, "browser-chief-simulation", List.of(CHIEF));
        assertThat(simulate(chief, 3, null, "").getContentAsString()).contains("Alternative.")
                .doesNotContain("Owned passage").contains("value=\"" + B + "\"").doesNotContain("value=\"" + A + "\"")
                .doesNotContain("value=\"core-rulebook\"");
        assertThat(simulate(chief, 3, null, B).getContentAsString()).contains("Owned passage.")
                .doesNotContain("Alternative.");
        for (String owned : List.of(A, "core-rulebook")) {
            var irrelevant = simulate(chief, 3, null, owned);
            assertThat(irrelevant.getStatus()).as(owned).isEqualTo(403);
            assertThat(irrelevant.getContentAsString()).contains("cannot be previewed").doesNotContain("passage");
        }
        assertThat(List.of(text(3), text(4), text(5))).isEqualTo(before);
    }

    private org.springframework.mock.web.MockHttpServletResponse simulate(MockHttpSession editor, int slot, String draft,
                                                                          String owned) throws Exception {
        var request = post("/admin/catalog/spells/" + spell(slot) + "/preview").session(editor).with(csrf())
                .header("HX-Request", "true").param("revision", "0");
        if (draft != null) {
            request.param("values.text", draft);
        }
        if (!owned.isEmpty()) {
            request.param(OWNED, owned);
        }
        return mvc.perform(request).andReturn().getResponse();
    }

    private static RequestPostProcessor owner(String... codexIds) {
        return user("browser-reader-" + String.join("-", codexIds)).authorities(Arrays.stream(codexIds)
                .map(id -> new SimpleGrantedAuthority("ROLE_" + id)).toList());
    }

    private org.springframework.mock.web.MockHttpServletResponse readerView(int slot, String... codexIds)
            throws Exception {
        var request = get("/spells/" + spell(slot));
        if (codexIds.length > 0) {
            request.with(owner(codexIds));
        }
        return mvc.perform(request).andReturn().getResponse();
    }

    private static void preview(CdpBrowser browser) {
        browser.eval("document.getElementById('editorial-preview-button').click()");
        browser.await("document.querySelector('#editorial-preview .editorial-preview-card')"
                + " && !document.getElementById('editorial-preview').classList.contains('editorial-preview-stale')"
                + " && document.querySelector('#editorial-preview input[name=\"" + OWNED + "\"]')");
    }

    private static void toggle(CdpBrowser browser, String codexId, String expected) {
        browser.eval("document.getElementById('preview-owned-" + codexId + "').click()");
        browser.await("!document.getElementById('editorial-preview').classList.contains('editorial-preview-stale')"
                + " && document.getElementById('preview-owned-" + codexId + "')?.checked"
                + " && document.querySelector('#editorial-preview .editorial-preview-prose')"
                + " && document.querySelector('#editorial-preview .editorial-preview-prose').innerHTML.includes("
                + quoted(expected) + ")");
    }

    private static String toggles(CdpBrowser browser) {
        return browser.eval("[...document.querySelectorAll('#editorial-preview input[name=\"" + OWNED + "\"]')]"
                + ".map(i => i.value + ':' + i.checked).join(',')");
    }

    private static String prose(CdpBrowser browser) {
        return browser.eval("document.querySelector('#editorial-preview .editorial-preview-prose').innerHTML");
    }

    /**
     * ADR-034/ADR-035: reference fields are enhanced searchable selects, a new tag typed into the tag select is
     * saved and reopened with its name, and a preview switches to the Preview tab.
     */
    @Test
    void selectsCreateTagsAndThePreviewOpensInItsOwnTab() throws Exception {
        String chrome = CdpBrowser.findChrome();
        Assumptions.assumeTrue(chrome != null, "Headless Chrome/Chromium is required");
        session = browserLogin(mvc, "browser-chief-tags", List.of(CHIEF));
        String edit = "/admin/catalog/spells/" + spell(5);
        String tags = "document.getElementById('field-tags').tomselect";

        try (var browser = CdpBrowser.launch(chrome, base + edit)) {
            awaitEditor(browser);
            browser.await("document.getElementById('field-tags') && " + tags);
            assertThat(browser.eval("document.getElementById('field-publications').tomselect.items.length > 0"))
                    .isEqualTo("true");
            assertThat(browser.eval("document.getElementById('editorial-tab-edit').classList.contains('active')"))
                    .isEqualTo("true");
            browser.eval("(() => { " + tags + ".createItem('browser Tagged'); return 'ok'; })()");
            assertThat(browser.eval(tags + ".items.join(',')")).isEqualTo("new:browser Tagged");

            browser.eval("document.getElementById('editorial-preview-button').click()");
            browser.await("document.querySelector('#editorial-preview .editorial-preview-card')"
                    + " && document.getElementById('editorial-tab-preview').classList.contains('active')"
                    + " && document.getElementById('editorial-preview-pane').classList.contains('show')");
            assertThat(browser.eval("document.getElementById('editorial-edit-pane').classList.contains('active')"))
                    .isEqualTo("false");

            browser.eval("document.getElementById('editorial-save').click()");
            browser.await("document.readyState === 'complete' && document.querySelector('.torg-toast-success')"
                    + " && document.getElementById('field-tags') && " + tags);
            assertThat(browser.eval("[...document.getElementById('field-tags').selectedOptions]"
                    + ".map(o => o.textContent).join(',')")).isEqualTo("browser Tagged");
        }
    }

    @Test
    void aFailedPreviewKeepsTheEditTabAndSaysThePreviewIsUnavailable() throws Exception {
        String chrome = CdpBrowser.findChrome();
        Assumptions.assumeTrue(chrome != null, "Headless Chrome/Chromium is required");
        session = browserLogin(mvc, "browser-chief-failure", List.of(CHIEF));
        String edit = "/admin/catalog/spells/" + spell(5);

        try (var browser = CdpBrowser.launch(chrome, base + edit)) {
            awaitEditor(browser);
            browser.eval(EDITOR + ".value(" + EDITOR + ".value() + ' " + FAIL + "')");

            // A server error swaps nothing: the editor stays on the Edit tab, and the preview says it is unavailable.
            browser.eval("document.getElementById('editorial-preview-button').click()");
            browser.await("document.getElementById('editorial-preview').textContent"
                    + ".includes('The preview is unavailable.') && document.querySelector('.htmx-request') === null");
            assertThat(browser.eval("document.getElementById('editorial-tab-edit').classList.contains('active')"))
                    .isEqualTo("true");
            assertThat(browser.eval("document.getElementById('editorial-tab-preview').classList.contains('active')"))
                    .isEqualTo("false");
        }
    }

    private static String readerProse(CdpBrowser browser, String marker) {
        browser.await("document.readyState === 'complete' && [...document.querySelectorAll('.codex-prose')]"
                + ".some(e => e.innerHTML.includes(" + quoted(marker) + "))");
        return browser.eval("[...document.querySelectorAll('.codex-prose')].map(e => e.innerHTML)"
                + ".find(h => h.includes(" + quoted(marker) + "))");
    }

    /** FR-021: the markup problem of the EasyMDE-wrapped field is shown once, directly below the editor. */
    private static void assertMarkupProblemBelowEditor(CdpBrowser browser) {
        assertThat(browser.eval("(() => { const p = document.getElementById('field-text-problem');"
                + " const t = document.getElementById('field-text');"
                + " return document.querySelectorAll('[id=\"field-text-problem\"]').length === 1"
                + " && p.previousElementSibling.classList.contains('EasyMDEContainer')"
                + " && p.nextElementSibling.id === 'field-text-help' && getComputedStyle(p).display !== 'none'"
                + " && t.classList.contains('is-invalid')"
                + " && t.getAttribute('aria-describedby').split(' ').includes('field-text-problem')"
                + " && t.closest('.editorial-markdown').classList.contains('editorial-field-invalid'); })()"))
                .isEqualTo("true");
        assertThat(browser.eval("document.getElementById('field-text-problem').textContent"))
                .contains("A publication condition is malformed, unclosed or nested (line 5, column 8).");
    }

    private static void awaitEditor(CdpBrowser browser) {
        browser.await("document.readyState === 'complete' && document.querySelector('.EasyMDEContainer') && " + EDITOR);
    }

    private static void assertLocalAssetsOnly(CdpBrowser browser) {
        assertThat(browser.eval("[...document.querySelectorAll('script[src],link[href]')]"
                + ".every(e => (e.getAttribute('src') || e.getAttribute('href')).startsWith('/'))")).isEqualTo("true");
        assertThat(browser.eval("performance.getEntriesByType('resource').every(r => r.name.startsWith(location.origin))"))
                .isEqualTo("true");
    }

    private static String quoted(String value) {
        return "'" + value.replace("\\", "\\\\").replace("'", "\\'").replace("\n", "\\n") + "'";
    }

    private String text(int slot) {
        return transactions.execute(tx -> spells.findById(spell(slot)).orElseThrow().getRawText());
    }

    private void proxy(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getRawPath();
            if (path.endsWith("/notifications/stream")) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            String query = exchange.getRequestURI().getRawQuery();
            var builder = request(HttpMethod.valueOf(exchange.getRequestMethod()),
                    java.net.URI.create(query == null ? path : path + "?" + query));
            exchange.getRequestHeaders().forEach((name, values) -> {
                if (FORWARDED.contains(name.toLowerCase(java.util.Locale.ROOT))) {
                    values.forEach(value -> builder.header(name, value));
                }
            });
            byte[] body = exchange.getRequestBody().readAllBytes();
            if (body.length > 0) {
                builder.content(body);
            }
            if (new String(body, java.nio.charset.StandardCharsets.UTF_8).contains(FAIL)) {
                exchange.sendResponseHeaders(500, -1);
                return;
            }
            if (new String(body, java.nio.charset.StandardCharsets.UTF_8).contains(SLOW)) {
                Thread.sleep(LATE_MILLIS);
            }
            MockHttpServletResponse response;
            synchronized (this) {
                if (reader != null && !path.startsWith("/admin")) {
                    builder.with(reader);
                } else if (session != null) {
                    builder.session(session);
                }
                response = mvc.perform(builder).andReturn().getResponse();
            }
            byte[] content = response.getContentAsByteArray();
            for (String name : response.getHeaderNames()) {
                if (!"Content-Length".equalsIgnoreCase(name)) {
                    exchange.getResponseHeaders().put(name, response.getHeaders(name));
                }
            }
            exchange.sendResponseHeaders(response.getStatus(), content.length == 0 ? -1 : content.length);
            if (content.length > 0) {
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(content);
                }
            }
        } catch (Exception ex) {
            byte[] message = ex.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(500, message.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(message);
            }
        } finally {
            exchange.close();
        }
    }
}
