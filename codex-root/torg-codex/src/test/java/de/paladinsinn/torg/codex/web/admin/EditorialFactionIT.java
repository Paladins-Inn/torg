/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The factions from the editor to the reader (ADR-019, ADR-025, ADR-042, ADR-043): creation with the default
 * publication, scope of a scoped editor, images, soft deletion in the browser and through the admin API, and the
 * different output for an anonymous reader and an owner of the publication.
 */
class EditorialFactionIT extends EditorialTestSupport {
    private static final String BASE = "/admin/catalog/factions";
    private static final String API = "/api/admin/catalog/factions/";
    private static final String AYSLE = "sourcebook-aysle";
    private static final List<String> PUBLICATIONS = List.of("core-rulebook", AYSLE);
    private static final String GATED = "Shared text. <IF:" + AYSLE + ">SYN-OWNER-PASSAGE</IF><IF:!" + AYSLE
            + ">SYN-TEASER-PASSAGE</IF>";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;
    private MockMvc mvc;

    @BeforeAll
    static void publications(@Autowired final JdbcTemplate jdbc) {
        for (String codexId : PUBLICATIONS) {
            jdbc.update("INSERT INTO torg_publication (id, codex_id, name, primary_product_id) SELECT ?, ?, ?, 1 "
                            + "WHERE NOT EXISTS (SELECT 1 FROM torg_publication WHERE codex_id = ?)",
                    fixtureId("factions", codexId), codexId, "SYN " + codexId, codexId);
        }
        jdbc.update("INSERT INTO torg_cosm (id, name, slug) VALUES (?, 'SYN Core Earth', 'core-earth')",
                fixtureId("factions", "cosm"));
        jdbc.update("INSERT INTO torg_cosm_products (cosm_id, product) VALUES (?, 'core-rulebook')",
                fixtureId("factions", "cosm"));
    }

    @AfterAll
    static void cleanUp(@Autowired final JdbcTemplate jdbc) {
        jdbc.update("DELETE FROM torg_faction WHERE slug LIKE 'syn-it-%'");
        jdbc.update("DELETE FROM torg_image");
        jdbc.update("DELETE FROM torg_cosm_products WHERE cosm_id = ?", fixtureId("factions", "cosm"));
        jdbc.update("DELETE FROM torg_cosm WHERE id = ?", fixtureId("factions", "cosm"));
        for (String codexId : PUBLICATIONS) {
            jdbc.update("DELETE FROM torg_publication WHERE id = ?", fixtureId("factions", codexId));
        }
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private MockHttpServletResponse perform(final MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andReturn().getResponse();
    }

    private MockHttpSession chief(final String subject) throws Exception {
        return browserLogin(mvc, "factions-" + subject, List.of(CHIEF));
    }

    private UUID create(final MockHttpSession session, final String slug, final String... more) throws Exception {
        var request = post(BASE).session(session).with(csrf()).param("values.slug", slug).param("values.name",
                "SYN IT " + slug);
        for (int i = 0; i < more.length; i += 2) {
            request.param(more[i], more[i + 1]);
        }
        var response = perform(request);
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(303);
        return UUID.fromString(response.getRedirectedUrl().substring(BASE.length() + 1));
    }

    private static byte[] png(final int width, final int height) throws Exception {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", bytes);
        return bytes.toByteArray();
    }

    @Test
    void aChiefEditorCreatesAFactionOfTheFreeTierByDefault() throws Exception {
        var session = chief("creator");
        String form = perform(get(BASE + "/new").session(session)).getContentAsString();
        assertThat(form).contains("<option value=\"core-rulebook\" selected>")
                .contains("<option value=\"core-earth\" selected>").contains("Create the entry first")
                .doesNotContain("id=\"editorial-delete\"");

        UUID id = create(session, "syn-it-default", "values.systemName", "SYN Archive");

        assertThat(jdbc.queryForList("SELECT product FROM torg_faction_products WHERE faction_id = ?", String.class, id))
                .containsExactly("core-rulebook");
        String detail = perform(get("/factions/syn-it-default")).getContentAsString();
        assertThat(detail).contains("SYN IT syn-it-default").contains("SYN Archive").contains("SYN Core Earth");
        assertThat(perform(get("/factions")).getContentAsString()).contains("SYN IT syn-it-default");

        var duplicate = perform(post(BASE).session(session).with(csrf()).param("values.slug", "syn-it-default")
                .param("values.name", "SYN IT second"));
        assertThat(duplicate.getStatus()).isEqualTo(409);
        assertThat(duplicate.getContentAsString()).contains("slug: This identifier is already used by another record.");
    }

    @Test
    void anAnonymousReaderAndAnOwnerSeeDifferentOutput() throws Exception {
        var session = chief("censor");
        create(session, "syn-it-gated", "values.text", GATED);
        UUID bound = create(session, "syn-it-aysle", "values.publications", AYSLE, "values.text", "SYN bound text.");
        var owner = user("factions-owner").authorities(new SimpleGrantedAuthority("ROLE_" + AYSLE));

        String anonymous = perform(get("/factions/syn-it-gated")).getContentAsString();
        String owned = perform(get("/factions/syn-it-gated").with(owner)).getContentAsString();
        assertThat(anonymous).contains("SYN-TEASER-PASSAGE").doesNotContain("SYN-OWNER-PASSAGE");
        assertThat(owned).contains("SYN-OWNER-PASSAGE").doesNotContain("SYN-TEASER-PASSAGE");

        var teaser = perform(get("/api/factions/" + bound));
        var detail = perform(get("/api/factions/" + bound).with(owner));
        assertThat(teaser.getStatus()).isEqualTo(403);
        assertThat(teaser.getContentAsString()).contains("SYN IT syn-it-aysle").doesNotContain("SYN bound text.");
        assertThat(detail.getStatus()).isEqualTo(200);
        assertThat(detail.getContentAsString()).contains("SYN bound text.").contains("\"slug\":\"syn-it-aysle\"");
        assertThat(perform(get("/api/factions").queryParam("cosm", "core-earth")).getContentAsString())
                .contains("syn-it-gated").doesNotContain("syn-it-aysle");
    }

    private long audits() {
        return jdbc.queryForObject("SELECT count(*) FROM torg_editorial_audit WHERE target_category = 'faction'",
                Long.class);
    }

    private long storedImages() {
        return jdbc.queryForObject("SELECT count(*) FROM torg_image", Long.class);
    }

    @Test
    void theImagesAndTheTextsOfAFactionAreSavedTogetherOnItsEditPage() throws Exception {
        var session = chief("images");
        UUID id = create(session, "syn-it-images");
        String page = BASE + "/" + id;
        String form = perform(get(page).session(session)).getContentAsString();
        assertThat(form).contains("name=\"logoFile\"").contains("name=\"faviconFile\"").contains("name=\"iconFile\"")
                .contains("enctype=\"multipart/form-data\"").contains("col-lg-8").contains("col-lg-4")
                .contains("/torg/js/image-field.js").doesNotContain("Change the images").doesNotContain("/images\"");
        assertThat(perform(get(page + "/images").session(session)).getStatus()).isEqualTo(404);

        long changes = audits();
        var saved = mvc.perform(multipart(page).file(new MockMultipartFile("logoFile", png(8, 4)))
                .file(new MockMultipartFile("faviconFile", png(8, 8))).param("values.name", "SYN IT renamed")
                .session(session).with(csrf())).andReturn().getResponse();
        assertThat(saved.getStatus()).as(saved.getContentAsString()).isEqualTo(303);
        assertThat(audits()).as("one change for the texts and the images").isEqualTo(changes + 1);
        String body = perform(get("/api/factions/" + id)).getContentAsString();
        assertThat(body).containsPattern("\"logoUrl\":\"/images/[0-9a-f-]{36}\"")
                .containsPattern("\"faviconUrl\":\"/images/[0-9a-f-]{36}\"").contains("\"iconUrl\":null")
                .contains("\"name\":\"SYN IT renamed\"");
        assertThat(perform(get("/factions/syn-it-images")).getContentAsString())
                .contains("alt=\"Logo of SYN IT renamed\"");
        assertThat(perform(get(page).session(session)).getContentAsString())
                .contains("alt=\"Logo of SYN IT renamed\"");

        var removed = mvc.perform(multipart(page).param("logoRemove", "true").param("values.name", "SYN IT again")
                .session(session).with(csrf())).andReturn().getResponse();
        assertThat(removed.getStatus()).isEqualTo(303);
        assertThat(perform(get("/api/factions/" + id)).getContentAsString()).contains("\"logoUrl\":null")
                .contains("\"name\":\"SYN IT again\"").containsPattern("\"faviconUrl\":\"/images/[0-9a-f-]{36}\"");
    }

    @Test
    void aRefusedFormKeepsTheTextsStoresNoImageAndSaysThatTheFilesAreLost() throws Exception {
        var session = chief("refused");
        UUID id = create(session, "syn-it-refused");
        String page = BASE + "/" + id;
        long before = storedImages();
        long changes = audits();

        var wide = mvc.perform(multipart(page).file(new MockMultipartFile("faviconFile", png(8, 4)))
                .file(new MockMultipartFile("logoFile", png(8, 4))).param("values.name", "SYN IT kept text")
                .session(session).with(csrf())).andReturn().getResponse();

        assertThat(wide.getStatus()).isEqualTo(422);
        assertThat(wide.getContentAsString()).contains("The favicon must be a square PNG image.")
                .contains("id=\"image-favicon-error\"").contains("value=\"SYN IT kept text\"")
                .contains("Your browser cannot keep the chosen image files. Choose them again.")
                .contains("data-error-field=\"field-favicon\"");
        assertThat(storedImages()).as("the new logo is deleted again").isEqualTo(before);
        assertThat(audits()).isEqualTo(changes);
        assertThat(perform(get("/api/factions/" + id)).getContentAsString()).contains("\"name\":\"SYN IT syn-it-refused\"")
                .contains("\"logoUrl\":null");
    }

    @Test
    void thePreviewStoresNoImage() throws Exception {
        var session = chief("preview");
        UUID id = create(session, "syn-it-preview");
        long before = storedImages();

        var preview = mvc.perform(multipart(BASE + "/" + id + "/preview").file(new MockMultipartFile("logoFile", png(8, 4)))
                .param("values.name", "SYN IT preview").session(session).with(csrf())).andReturn().getResponse();
        var window = mvc.perform(multipart(BASE + "/" + id + "/preview/window")
                .file(new MockMultipartFile("logoFile", png(8, 4))).param("values.name", "SYN IT preview")
                .session(session).with(csrf())).andReturn().getResponse();

        assertThat(preview.getStatus()).isEqualTo(200);
        assertThat(window.getStatus()).isEqualTo(200);
        assertThat(storedImages()).isEqualTo(before);
    }

    @Test
    void anImageUploadNeedsTheCsrfTokenAndTheScopeOfTheRecord() throws Exception {
        var chief = chief("scope");
        UUID foreign = create(chief, "syn-it-scope");
        long before = storedImages();
        var editor = browserLogin(mvc, "factions-scope-editor", List.of(editorRole(AYSLE)));

        var withoutToken = mvc.perform(multipart(BASE + "/" + foreign).file(new MockMultipartFile("logoFile", png(8, 4)))
                .session(chief)).andReturn().getResponse();
        var outside = mvc.perform(multipart(BASE + "/" + foreign).file(new MockMultipartFile("logoFile", png(8, 4)))
                .session(editor).with(csrf())).andReturn().getResponse();

        assertThat(withoutToken.getStatus()).isEqualTo(403);
        assertThat(outside.getStatus()).isEqualTo(404);
        assertThat(storedImages()).as("a record outside the scope stores nothing").isEqualTo(before);
    }

    @Test
    void aScopedEditorDeletesOnlyFactionsOfTheOwnPublication() throws Exception {
        var chief = chief("owner");
        UUID own = create(chief, "syn-it-own", "values.publications", AYSLE);
        UUID foreign = create(chief, "syn-it-foreign");
        var editor = browserLogin(mvc, "factions-editor", List.of(editorRole(AYSLE)));

        assertThat(perform(get(BASE + "/" + foreign + "/delete").session(editor)).getStatus()).isEqualTo(404);
        assertThat(perform(post(BASE + "/" + foreign + "/delete").session(editor).with(csrf()))
                .getStatus()).isEqualTo(404);
        assertThat(perform(get(BASE + "/" + own).session(editor)).getContentAsString())
                .contains("href=\"" + BASE + "/" + own + "/delete\"");
        assertThat(perform(get(BASE + "/" + own + "/delete").session(editor)).getContentAsString())
                .contains("Delete SYN IT syn-it-own?").doesNotContain("name=\"revision\"");
        var deleted = perform(post(BASE + "/" + own + "/delete").session(editor).with(csrf()));
        assertThat(deleted.getStatus()).isEqualTo(303);
        assertThat(deleted.getRedirectedUrl()).isEqualTo(BASE);
        assertThat(perform(get(BASE).session(editor)).getContentAsString()).contains("The entry is deleted.")
                .doesNotContain("SYN IT syn-it-own");
        assertThat(perform(get(BASE + "/" + own).session(chief)).getStatus()).isEqualTo(404);
        assertThat(perform(get("/factions/syn-it-own").with(user("factions-owner")
                .authorities(new SimpleGrantedAuthority("ROLE_" + AYSLE)))).getStatus()).isEqualTo(404);
        assertThat(jdbc.queryForObject("SELECT deleted IS NOT NULL FROM torg_faction WHERE id = ?", Boolean.class, own))
                .isTrue();
        assertThat(jdbc.queryForList("SELECT action FROM torg_editorial_audit WHERE target_id = ? ORDER BY id",
                String.class, own)).containsExactly("create", "delete");
        assertThat(perform(post(BASE).session(chief).with(csrf()).param("values.slug", "syn-it-own")
                .param("values.name", "SYN IT again")).getStatus()).isEqualTo(409);
    }

    @Test
    void theAdminApiDeletesAFactionAndNothingElse() throws Exception {
        UUID id = create(chief("api"), "syn-it-api");
        var contract = OpenApiContract.load(Path.of("src", "test", "resources", "contracts", "admin-catalog.openapi.yaml")
                .toAbsolutePath().normalize());
        assertThat(contract.problems()).isEmpty();
        String chief = "Bearer " + accessToken("factions-api", List.of(CHIEF));
        String scoped = "Bearer " + accessToken("factions-api-editor", List.of(editorRole(AYSLE)));

        assertThat(perform(delete(API + id).header("Authorization", scoped)).getStatus())
                .isEqualTo(404);
        assertThat(perform(delete("/api/admin/catalog/cosms/" + fixtureId("factions", "cosm"))
                .header("Authorization", chief)).getStatus()).isEqualTo(405);

        var deleted = perform(delete(API + id).header("Authorization", chief));
        assertThat(deleted.getStatus()).isEqualTo(204);
        assertThat(deleted.getContentAsByteArray()).isEmpty();
        assertThat(deleted.getHeader("Cache-Control")).contains("no-store");
        assertThat(perform(delete(API + id).header("Authorization", chief)).getStatus()).as("deleted once").isEqualTo(404);
        assertThat(perform(get(API + id).header("Authorization", chief).accept(MediaType.parseMediaType(MEDIA_TYPE)))
                .getStatus()).isEqualTo(404);
    }
}
