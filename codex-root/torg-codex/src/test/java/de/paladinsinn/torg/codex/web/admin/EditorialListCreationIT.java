/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.out.EditorialIdentityPort;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.json.JsonWriter;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Creation of perk groups and spell, miracle and power lists by scoped editors (T061, FR-020) on both admin
 * surfaces: with an own publication the collection is created and audited, then editable by that editor and
 * selectable from a member record; without any assignment it is rejected with {@code 422} and with a publication
 * outside the editorial scope (not assigned, or only readable) with {@code 403}, nothing being stored in either case.
 */
@Sql(scripts = {"/sql/editorial-suite-list-creation.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-catalog-seed.sql", "/sql/editorial-resource-seed.sql"}, executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = {"/sql/editorial-suite-list-creation.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-created-cleanup.sql", "/sql/editorial-resource-cleanup.sql",
        "/sql/editorial-catalog-cleanup.sql"}, executionPhase = AFTER_TEST_CLASS)
@lombok.RequiredArgsConstructor(onConstructor_ = @Autowired)
class EditorialListCreationIT extends EditorialTestSupport {
    private static final String SUITE = "creation";
    private static final String A = SUITE + "-a";
    private static final String B = SUITE + "-b";
    private static final String BASE = "/admin/catalog/";
    private static final String API = "/api/admin/catalog/";
    private static final String REQUIRED = "Assign at least one publication.";
    private static final Pattern REVISION = Pattern.compile("name=\"revision\" value=\"([^\"]+)\"");
    private static final List<Kind> KINDS = List.of(
            new Kind("groups", "Group", "torg_perk_group", "torg_perk_group_products", "group_id", "perks", 10, "group",
                    null, null),
            new Kind("spell-lists", "Spell list", "torg_spell_list", "torg_spell_list_products", "list_id", "spells", 4,
                    "lists", "torg_spell_list_entries", "spell_id"),
            new Kind("miracle-lists", "Miracle list", "torg_miracle_list", "torg_miracle_list_products", "list_id",
                    "miracles", 12, "lists", "torg_miracle_list_entries", "miracle_id"),
            new Kind("power-lists", "Power list", "torg_power_list", "torg_power_list_products", "list_id", "powers", 14,
                    "lists", "torg_power_list_entries", "power_id"));

    private final WebApplicationContext context;
    private final TransactionTemplate transactions;
    private final EntityManager entities;
    private final EditorialIdentityPort identities;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        grantBrowserPermissions(resourceId(SUITE, 1), resourceId(SUITE, 2));
    }

    @Test
    void scopedEditorsCreateEveryCollectionTypeInTheBrowserWithinTheirPublications() throws Exception {
        String subject = "creation-browser-a";
        var editor = browserLogin(mvc, subject, List.of(editorRole(A)));
        UUID actor = identities.resolveActive(issuer(), subject, null).orElseThrow();
        for (Kind kind : KINDS) {
            assertThat(mvc.perform(get(BASE + kind.area() + "/new").session(editor)).andReturn().getResponse()
                    .getStatus()).as(kind.area()).isEqualTo(200);
            String name = SUITE + " Browser " + kind.label();
            var created = post(editor, BASE + kind.area(), "values.name", name, "values.publications", A,
                    "values.text", "Created.");
            assertThat(created.getStatus()).as(created.getContentAsString()).isEqualTo(303);
            UUID id = UUID.fromString(created.getRedirectedUrl().replaceAll("^.*/([0-9a-f-]{36})\\?saved=1$", "$1"));
            assertThat(products(kind, id)).as(kind.area()).containsExactly(A);
            assertThat(audits(id, actor)).as(kind.area()).containsExactly("create");

            var page = open(editor, kind.area(), id);
            assertThat(post(editor, BASE + kind.area() + "/" + id, "revision", revision(page), "values.text", "Edited.")
                    .getStatus()).as(kind.area()).isEqualTo(303);
            assertThat(text(kind.table(), id)).as(kind.area()).isEqualTo("Edited.");
            assertThat(audits(id, actor)).as(kind.area()).containsExactly("create", "update");

            UUID member = fixtureId(SUITE, kind.memberSlot());
            String field = kind.memberField();
            var found = mvc.perform(get(BASE + kind.memberArea() + "/options/" + field).session(editor)
                    .param("record", member.toString()).param("q", name)).andReturn().getResponse();
            assertThat(found.getContentAsString()).as(kind.area()).contains("<option value=\"" + id + "\">");
            var selected = post(editor, BASE + kind.memberArea() + "/" + member, "revision",
                    revision(open(editor, kind.memberArea(), member)), "relationships." + field + ".add", id.toString());
            assertThat(selected.getStatus()).as(selected.getContentAsString()).isEqualTo(303);
            assertThat(open(editor, kind.memberArea(), member).getContentAsString()).as(kind.area())
                    .contains("<option value=\"" + id + "\" selected>");
            if (kind.entries() != null) {
                assertThat(members(kind, id)).as(kind.area()).containsExactly(member);
            }
        }
    }

    @Test
    void browserCreationWithoutAssignmentOrWithForeignPublicationsStoresNothing() throws Exception {
        var editor = browserLogin(mvc, "creation-browser-rejected", List.of(editorRole(A)));
        for (Kind kind : KINDS) {
            String path = BASE + kind.area();
            String unassigned = SUITE + " Unassigned browser " + kind.label();
            var missing = post(editor, path, "values.name", unassigned, "values.text", "None.");
            assertThat(missing.getStatus()).as(kind.area()).isEqualTo(422);
            assertThat(missing.getContentAsString()).as(kind.area()).contains(REQUIRED);
            var empty = post(editor, path, "values.name", unassigned, "values.publications", "");
            assertThat(empty.getStatus()).as(kind.area()).isEqualTo(422);
            assertThat(empty.getContentAsString()).as(kind.area()).contains(REQUIRED);

            String foreign = SUITE + " Foreign browser " + kind.label();
            assertThat(post(editor, path, "values.name", foreign, "values.publications", B).getStatus())
                    .as(kind.area()).isEqualTo(403);
            assertThat(post(editor, path, "values.name", foreign, "values.publications", A, "values.publications", B)
                    .getStatus()).as(kind.area()).isEqualTo(403);
            assertThat(count(kind, unassigned) + count(kind, foreign)).as(kind.area()).isZero();
        }

        IDP.stubFor(com.github.tomakehurst.wiremock.client.WireMock.post(urlEqualTo("/token")).atPriority(1)
                .withRequestBody(containing("response_mode=permissions"))
                .willReturn(okJson("[{\"rsid\":\"" + resourceId(SUITE, 1) + "\",\"scopes\":[\"" + READ + "\",\""
                        + WRITE + "\"]},{\"rsid\":\"" + resourceId(SUITE, 2) + "\",\"scopes\":[\"" + READ + "\"]}]")));
        var readOnlyB = browserLogin(mvc, "creation-browser-read-only-b", List.of(editorRole(A), editorRole(B)));
        for (Kind kind : KINDS) {
            String readable = SUITE + " Readable browser " + kind.label();
            assertThat(post(readOnlyB, BASE + kind.area(), "values.name", readable, "values.publications", B)
                    .getStatus()).as(kind.area()).isEqualTo(403);
            assertThat(count(kind, readable)).as(kind.area()).isZero();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void scopedEditorsCreateEveryCollectionTypeThroughTheApiWithinTheirPublications() throws Exception {
        String subject = "creation-api-a";
        String token = accessToken(subject, List.of(editorRole(A)),
                List.of(permission(resourceId(SUITE, 1), READ, WRITE)));
        for (Kind kind : KINDS) {
            String name = SUITE + " Api " + kind.label();
            var created = exchange("POST", API + kind.area(), Map.of(), token,
                    "{\"values\":{\"name\":\"" + name + "\",\"publications\":[\"" + A + "\"],\"text\":\"Created.\"}}",
                    null);
            assertThat(created.getStatus()).as(created.getContentAsString()).isEqualTo(201);
            UUID id = UUID.fromString((String) ((Map<String, Object>) json(created).get("record")).get("id"));
            assertThat(created.getHeader("Location")).isEqualTo(API + kind.area() + "/" + id);
            UUID actor = identities.resolveActive(issuer(), subject, null).orElseThrow();
            assertThat(products(kind, id)).as(kind.area()).containsExactly(A);
            assertThat(audits(id, actor)).as(kind.area()).containsExactly("create");

            var read = exchange("GET", API + kind.area() + "/" + id, Map.of(), token, null, null);
            assertThat(read.getStatus()).as(kind.area()).isEqualTo(200);
            assertThat(values(read)).containsEntry("name", name).containsEntry("publications", List.of(A));
            var edited = exchange("PATCH", API + kind.area() + "/" + id, Map.of(), token,
                    "{\"values\":{\"text\":\"Edited.\"}}", read.getHeader("ETag"));
            assertThat(edited.getStatus()).as(edited.getContentAsString()).isEqualTo(200);
            assertThat(edited.getHeader("ETag")).isEqualTo("\"1\"");
            assertThat(text(kind.table(), id)).as(kind.area()).isEqualTo("Edited.");
            assertThat(audits(id, actor)).as(kind.area()).containsExactly("create", "update");

            UUID member = fixtureId(SUITE, kind.memberSlot());
            String memberPath = API + kind.memberArea() + "/" + member;
            String field = kind.memberField();
            var choices = exchange("GET", API + kind.memberArea() + "/choices", Map.of("purpose", "relationship",
                    "field", field, "record", member.toString(), "q", name), token, null, null);
            assertThat(choices.getStatus()).as(kind.area()).isEqualTo(200);
            assertThat(((List<Map<String, Object>>) json(choices).get("items"))).as(kind.area())
                    .extracting(item -> item.get("id")).containsExactly(id.toString());
            var selected = exchange("PATCH", memberPath, Map.of(), token, delta(field, id),
                    exchange("GET", memberPath, Map.of(), token, null, null).getHeader("ETag"));
            assertThat(selected.getStatus()).as(selected.getContentAsString()).isEqualTo(200);
            assertThat((List<Map<String, Object>>) values(selected).get(field)).as(kind.area())
                    .contains(Map.of("id", id.toString(), "name", name, "editable", true));
            if (kind.entries() != null) {
                assertThat(members(kind, id)).as(kind.area()).containsExactly(member);
            }
        }
    }

    @Test
    void apiCreationWithoutAssignmentOrWithForeignPublicationsStoresNothing() throws Exception {
        String token = accessToken("creation-api-rejected", List.of(editorRole(A)),
                List.of(permission(resourceId(SUITE, 1), READ, WRITE)));
        String readOnlyB = accessToken("creation-api-read-only-b", List.of(editorRole(A), editorRole(B)),
                List.of(permission(resourceId(SUITE, 1), READ, WRITE), permission(resourceId(SUITE, 2), READ)));
        for (Kind kind : KINDS) {
            String path = API + kind.area();
            String unassigned = SUITE + " Unassigned api " + kind.label();
            var missing = exchange("POST", path, Map.of(), token, "{\"values\":{\"name\":\"" + unassigned + "\"}}", null);
            assertThat(missing.getStatus()).as(missing.getContentAsString()).isEqualTo(422);
            assertThat(missing.getContentAsString()).as(kind.area()).contains("publications");
            var empty = exchange("POST", path, Map.of(), token,
                    "{\"values\":{\"name\":\"" + unassigned + "\",\"publications\":[]}}", null);
            assertThat(empty.getStatus()).as(empty.getContentAsString()).isEqualTo(422);
            assertThat(empty.getContentAsString()).as(kind.area()).contains("publications");

            String foreign = SUITE + " Foreign api " + kind.label();
            for (String publications : List.of("[\"" + B + "\"]", "[\"" + A + "\",\"" + B + "\"]")) {
                var denied = exchange("POST", path, Map.of(), token,
                        "{\"values\":{\"name\":\"" + foreign + "\",\"publications\":" + publications + "}}", null);
                assertThat(denied.getStatus()).as(denied.getContentAsString()).isEqualTo(403);
            }
            var readable = exchange("POST", path, Map.of(), readOnlyB,
                    "{\"values\":{\"name\":\"" + foreign + "\",\"publications\":[\"" + B + "\"]}}", null);
            assertThat(readable.getStatus()).as(readable.getContentAsString()).isEqualTo(403);
            assertThat(count(kind, unassigned) + count(kind, foreign)).as(kind.area()).isZero();
        }
    }

    /**
     * A collection type with the member record it is selected from.
     * @param area admin area of the collection
     * @param label name part of created records
     * @param table collection table
     * @param productTable assignment table of the collection
     * @param productColumn collection column of the assignment table
     * @param memberArea admin area of the member record
     * @param memberSlot fixture slot of the member record (A only)
     * @param memberField member-side relationship field
     * @param entries list entry table, {@code null} for perk groups
     * @param column member column of the entry table
     */
    private record Kind(String area, String label, String table, String productTable, String productColumn,
                        String memberArea, int memberSlot, String memberField, String entries, String column) {
    }

    private MockHttpServletResponse open(MockHttpSession session, String area, UUID id) throws Exception {
        var response = mvc.perform(get(BASE + area + "/" + id).session(session)).andReturn().getResponse();
        assertThat(response.getStatus()).as("open %s/%s", area, id).isEqualTo(200);
        return response;
    }

    private MockHttpServletResponse post(MockHttpSession session, String path, String... params) throws Exception {
        var request = MockMvcRequestBuilders.post(path).session(session).with(csrf());
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return mvc.perform(request).andReturn().getResponse();
    }

    private MockHttpServletResponse exchange(String method, String path, Map<String, String> query, String token,
                                             String body, String ifMatch) throws Exception {
        var request = MockMvcRequestBuilders.request(HttpMethod.valueOf(method), path)
                .header("Authorization", "Bearer " + token).accept(MEDIA_TYPE);
        query.forEach(request::queryParam);
        if (body != null) {
            request.contentType(MEDIA_TYPE).content(body);
        }
        if (ifMatch != null) {
            request.header("If-Match", ifMatch);
        }
        return mvc.perform(request).andReturn().getResponse();
    }

    private static String delta(String field, UUID add) {
        return "{\"relationships\":{\"" + field + "\":{\"add\":" + JsonWriter.standard().writeToString(
                List.of(add.toString())) + ",\"remove\":[]}}}";
    }

    private static Map<String, Object> json(MockHttpServletResponse response) throws Exception {
        return JsonParserFactory.getJsonParser().parseMap(response.getContentAsString());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> values(MockHttpServletResponse response) throws Exception {
        return (Map<String, Object>) json(response).get("values");
    }

    private static String revision(MockHttpServletResponse page) throws Exception {
        var matcher = REVISION.matcher(page.getContentAsString());
        assertThat(matcher.find()).as("revision field").isTrue();
        return matcher.group(1);
    }

    @SuppressWarnings("unchecked")
    private List<String> products(Kind kind, UUID id) {
        return transactions.execute(tx -> entities.createNativeQuery("SELECT product FROM " + kind.productTable()
                + " WHERE " + kind.productColumn() + " = :id", String.class).setParameter("id", id).getResultList());
    }

    @SuppressWarnings("unchecked")
    private List<UUID> members(Kind kind, UUID list) {
        return transactions.execute(tx -> entities.createNativeQuery("SELECT " + kind.column() + " FROM "
                + kind.entries() + " WHERE list_id = :id ORDER BY entry_order", UUID.class).setParameter("id", list)
                .getResultList());
    }

    @SuppressWarnings("unchecked")
    private List<String> audits(UUID target, UUID actor) {
        return transactions.execute(tx -> entities.createNativeQuery("SELECT action FROM torg_editorial_audit"
                        + " WHERE target_id = :id AND actor_id = :actor ORDER BY id", String.class)
                .setParameter("id", target).setParameter("actor", actor).getResultList());
    }

    private String text(String table, UUID id) {
        return transactions.execute(tx -> (String) entities.createNativeQuery("SELECT text FROM " + table
                + " WHERE id = :id", String.class).setParameter("id", id).getSingleResult());
    }

    private long count(Kind kind, String name) {
        return transactions.execute(tx -> ((Number) entities.createNativeQuery("SELECT count(*) FROM " + kind.table()
                + " WHERE name = :name").setParameter("name", name).getSingleResult()).longValue());
    }
}
