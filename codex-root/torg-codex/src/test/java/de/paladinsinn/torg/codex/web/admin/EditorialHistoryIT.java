/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The history of a catalog entry in the editor and in the admin API (ADR-025, ADR-066) for every kind of user. The spell
 * belonged to publication B first and belongs to publication A now, so its former text is out of the scope of an editor of A.
 * All texts are synthetic.
 */
@ExtendWith(OutputCaptureExtension.class)
class EditorialHistoryIT extends EditorialTestSupport {
    private static final String API = "/api/admin/catalog/spells";
    private static final String A = "syn-history-a";
    private static final String B = "syn-history-b";
    private static final String FOREIGN = "SYN-FOREIGN-PASSAGE";
    private static final String FIRST = "SYN-FIRST-PASSAGE";
    private static final String SECOND = "SYN-SECOND-PASSAGE";
    private static final OpenApiContract CONTRACT = OpenApiContract.load(Path.of("src", "test", "resources", "contracts",
            "admin-catalog.openapi.yaml").toAbsolutePath().normalize());

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;
    private MockMvc mvc;
    private String spell;

    @BeforeEach
    void createHistory() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        for (String codexId : List.of(A, B)) {
            jdbc.update("INSERT INTO torg_publication (id, codex_id, name, primary_product_id) VALUES (?, ?, ?, 1)",
                    fixtureId("history", codexId), codexId, "SYN " + codexId);
        }
        var created = perform(post(API).contentType(MEDIA_TYPE).content(body(B, FOREIGN)), chief());
        assertThat(created.getStatus()).as(created.getContentAsString()).isEqualTo(201);
        spell = JsonPath.read(created.getContentAsString(), "$.record.id");
        change(0, body(A, FIRST));
        change(1, body(A, SECOND));
    }

    @AfterEach
    void removeHistory() {
        jdbc.update("DELETE FROM torg_editorial_audit WHERE target_id = ?::uuid", spell);
        jdbc.update("DELETE FROM torg_spell_products WHERE spell_id = ?::uuid", spell);
        jdbc.update("DELETE FROM torg_spell WHERE id = ?::uuid", spell);
        jdbc.update("DELETE FROM torg_publication WHERE codex_id LIKE 'syn-history-%'");
    }

    private static String body(final String publication, final String text) {
        return "{\"values\":{\"name\":\"SYN history spell\",\"publications\":[\"" + publication + "\"],\"text\":\"" + text
                + "\"}}";
    }

    private void change(final int revision, final String body) throws Exception {
        var changed = perform(patch(API + "/" + spell).contentType(MEDIA_TYPE).header("If-Match", "\"" + revision + "\"")
                .content(body), chief());
        assertThat(changed.getStatus()).as(changed.getContentAsString()).isEqualTo(200);
    }

    private static String chief() {
        return accessToken("history-chief", "history-chief", List.of(CHIEF));
    }

    private static String editor(final String... publications) {
        return accessToken("history-" + String.join("-", publications),
                java.util.Arrays.stream(publications).map(EditorialTestSupport::editorRole).toList());
    }

    private MockHttpServletResponse perform(final MockHttpServletRequestBuilder request, final String token)
            throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(request.accept(MEDIA_TYPE)).andReturn().getResponse();
    }

    private String api(final String path, final String token, final int status) throws Exception {
        String url = API + "/" + spell + "/history" + path;
        var response = perform(get(url), token);
        assertThat(response.getStatus()).as(url).isEqualTo(status);
        String plain = url.contains("?") ? url.substring(0, url.indexOf('?')) : url;
        assertThat(CONTRACT.validateResponse(plain, "GET", ContractResponse.status(status)
                .contentType(response.getContentType()).body(response.getContentAsString()).build())).isEmpty();
        assertThat(response.getHeader("Cache-Control")).contains("no-store");
        return response.getContentAsString();
    }

    private List<Integer> revisions() throws Exception {
        return JsonPath.<List<String>>read(api("", chief(), 200), "$.content[*].changes").stream()
                .map(path -> Integer.valueOf(path.replaceAll(".*/history/(\\d+)/changes", "$1"))).toList();
    }

    @Test
    void theApiShowsEachEditorTheStatesOfItsScope(final CapturedOutput output) throws Exception {
        List<Integer> revisions = revisions();
        assertThat(revisions).hasSize(3);
        String newest = "/" + revisions.get(0) + "/changes";
        String move = "/" + revisions.get(1) + "/changes";
        String creation = "/" + revisions.get(2) + "/changes";

        String all = api("", chief(), 200);
        assertThat(JsonPath.<List<String>>read(all, "$.content[*].kind")).containsExactly("changed", "changed", "created");
        assertThat(all).as("neither a version nor a number of a revision as a value").doesNotContain("evision", "ersion");
        assertThat(JsonPath.<List<String>>read(all, "$.content[*].author")).hasSize(3)
                .containsOnly(profileId(jdbc, "history-chief").toString());
        assertThat(JsonPath.<Integer>read(api("?page=1&size=2", chief(), 200), "$.totalPages")).isEqualTo(2);
        assertThat(api(move, chief(), 200)).contains(FOREIGN, FIRST, "\"label\":\"Publications\"").doesNotContain(SECOND);
        assertThat(JsonPath.<Boolean>read(api(creation, chief(), 200), "$.previousKnown")).isTrue();

        // The editor of publication A: the entry is its own, the states of publication B are not.
        String own = api("", editor(A), 200);
        assertThat(JsonPath.<List<String>>read(own, "$.content[*].changes"))
                .containsExactly(API + "/" + spell + "/history" + newest);
        assertThat(own).doesNotContain("author", FOREIGN, FIRST);
        assertThat(api(newest, editor(A), 200)).contains(FIRST, SECOND).doesNotContain(FOREIGN);
        assertThat(api(move, editor(A), 404)).doesNotContain(FOREIGN, FIRST);
        assertThat(api(creation, editor(A), 404)).doesNotContain(FOREIGN);
        // The editor of the former publication has lost the entry; both publications together have all of it.
        for (String path : List.of("", newest, move, creation)) {
            assertThat(api(path, editor(B), 404)).doesNotContain(FOREIGN, FIRST, SECOND);
            api(path, accessToken("history-reader", List.of()), 403);
            api(path, null, 401);
        }
        assertThat(api(move, editor(A, B), 200)).contains(FOREIGN, FIRST);

        api("/999999999/changes", chief(), 404);
        api("?size=0", chief(), 422);
        assertThat(output.getAll()).as("no text of an entry in the log").doesNotContain(FOREIGN, FIRST, SECOND);
    }

    @Test
    void theEditorPageShowsTheSharedHistory() throws Exception {
        List<Integer> revisions = revisions();
        String page = "/admin/catalog/spells/" + spell;
        var chief = browserLogin(mvc, "history-chief", "history-chief", List.of(CHIEF));
        var editor = browserLogin(mvc, "history-" + A, List.of(editorRole(A)));
        var foreign = browserLogin(mvc, "history-" + B, List.of(editorRole(B)));

        assertThat(page(get(page).session(editor), 200)).contains("id=\"editorial-tab-history\"",
                "hx-get=\"" + page + "/history\"");
        String own = page(get(page + "/history").session(editor), 200);
        assertThat(own).contains("id=\"editorial-history\"", page + "/history/" + revisions.get(0) + "/changes")
                .doesNotContain("/history/" + revisions.get(1) + "/changes", "history-chief", "<html");
        assertThat(page(get(page + "/history").session(chief), 200)).contains("history-chief",
                page + "/history/" + revisions.get(1) + "/changes");
        assertThat(page(get(page + "/history/" + revisions.get(0) + "/changes").session(editor), 200))
                .contains(FIRST, SECOND, "Text").doesNotContain(FOREIGN);
        assertThat(page(get(page + "/history/" + revisions.get(1) + "/changes").session(editor), 404))
                .doesNotContain(FOREIGN, FIRST);
        assertThat(page(get(page + "/history").session(foreign), 404)).doesNotContain(FOREIGN);
        // A reader is no editor, not even as the owner of the publication: the way leads to the sign-in.
        assertThat(page(get(page + "/history").with(user("history-owner").authorities(
                new SimpleGrantedAuthority("ROLE_" + A))), 302)).isEmpty();
        assertThat(mvc.perform(get(page + "/history")).andReturn().getResponse().getStatus()).isEqualTo(302);

        // Nothing of the former states reaches a reader, not even an owner of both publications.
        String reader = page(get("/api/spells/" + spell).with(user("history-owner").authorities(
                new SimpleGrantedAuthority("ROLE_" + A), new SimpleGrantedAuthority("ROLE_" + B))), 200);
        assertThat(reader).contains(SECOND).doesNotContain(FOREIGN, FIRST);
    }

    private String page(final MockHttpServletRequestBuilder request, final int status) throws Exception {
        var response = mvc.perform(request).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(status);
        return response.getContentAsString();
    }
}
