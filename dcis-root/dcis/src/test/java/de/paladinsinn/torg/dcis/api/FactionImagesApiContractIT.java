/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.dcis.TestImages;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * The images of the faction resource against the authoritative OpenAPI contract (ADR-006, ADR-042, ADR-043): attach
 * an upload of the shared image function, the checks of the favicon and of the import URL, the rights, and the
 * removal. No test contacts another server: the import URLs are refused before any connection. Every faction a test
 * creates is deleted afterwards. All data is synthetic.
 */
class FactionImagesApiContractIT extends BearerTokenApiTestSupport {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "factions-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String BASE = "/api/faction";

    private static OpenApiContract contract;

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbc;

    private MockMvc mvc;
    private String run;
    private String orga;
    private final List<String> created = new ArrayList<>();

    @BeforeAll
    static void loadContract() {
        contract = OpenApiContract.load(SPECIFICATION);
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        run = UUID.randomUUID().toString().substring(0, 8);
        orga = "orga" + run;
    }

    @AfterEach
    void deleteCreatedFactions() throws Exception {
        for (String slug : created) {
            mvc.perform(bearer(delete(BASE + "/" + slug), orga, "orga"));
        }
    }

    /** The token carries an issuer, so the caller has a user profile, which owns its uploads (ADR-042). */
    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B bearer(
            final B request, final String user, final String group) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + user + "_" + group + "_images");
    }

    private MockHttpServletResponse call(final RequestBuilder request, final int status) throws Exception {
        var result = mvc.perform(request).andReturn();
        MockHttpServletResponse response = result.getResponse();
        String path = result.getRequest().getRequestURI();
        assertThat(response.getStatus()).as("status of %s: %s", path, response.getContentAsString()).isEqualTo(status);
        ContractResponse.Builder builder = ContractResponse.status(response.getStatus());
        if (response.getContentType() != null) {
            builder.contentType(response.getContentType());
        }
        if (!response.getContentAsString().isEmpty()) {
            builder.body(response.getContentAsString());
        }
        for (String header : response.getHeaderNames()) {
            builder.header(header, response.getHeaders(header).toArray(String[]::new));
        }
        List<String> violations = contract.validateResponse(path, result.getRequest().getMethod(), builder.build());
        assertThat(violations).as("contract violations of %s %s", path, response.getContentAsString()).isEmpty();
        return response;
    }

    private String createFaction() throws Exception {
        String slug = "images-" + run;
        created.add(slug);
        call(bearer(post(BASE), orga, "orga").contentType(MEDIA_TYPE).content("{\"slug\":\"" + slug
                + "\",\"name\":\"Images " + run + "\",\"cosm\":\"aysle\"}"), 201);
        return slug;
    }

    private String upload(final byte[] image) throws Exception {
        String body = mvc.perform(bearer(multipart("/api/images").file(new MockMultipartFile("file", "x.png",
                        "image/png", image)), orga, "orga")).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private static String write(final String imageId, final String sourceUrl, final String alt) {
        List<String> fields = new ArrayList<>();
        if (imageId != null) {
            fields.add("\"imageId\":\"" + imageId + "\"");
        }
        if (sourceUrl != null) {
            fields.add("\"sourceUrl\":\"" + sourceUrl + "\"");
        }
        if (alt != null) {
            fields.add("\"alt\":\"" + alt + "\"");
        }
        return "{" + String.join(",", fields) + "}";
    }

    @Test
    void orgaAttachesAnUploadChangesItsTextAndRemovesIt() throws Exception {
        String slug = createFaction();
        String logo = upload(png(48, 16));
        String favicon = upload(png(32, 32));

        String withLogo = call(bearer(put(BASE + "/" + slug + "/images/logo"), orga, "orga").contentType(MEDIA_TYPE)
                .content(write(logo, null, "SYN logo")), 200).getContentAsString();
        assertThat((String) JsonPath.read(withLogo, "$.logo.url")).isEqualTo("/images/" + logo);
        assertThat((String) JsonPath.read(withLogo, "$.logo.alt")).isEqualTo("SYN logo");
        assertThat(withLogo).doesNotContain("sourceUrl", "favicon");

        call(bearer(put(BASE + "/" + slug + "/images/favicon"), orga, "orga").contentType(MEDIA_TYPE)
                .content(write(favicon, null, null)), 200);
        String text = call(bearer(put(BASE + "/" + slug + "/images/logo"), orga, "orga").contentType(MEDIA_TYPE)
                .content(write(null, null, "SYN new text")), 200).getContentAsString();
        assertThat((String) JsonPath.read(text, "$.logo.imageId")).isEqualTo(logo);
        assertThat((String) JsonPath.read(text, "$.logo.alt")).isEqualTo("SYN new text");
        assertThat((String) JsonPath.read(text, "$.favicon.url")).isEqualTo("/images/" + favicon);

        call(bearer(delete(BASE + "/" + slug + "/images/logo"), orga, "orga").queryParam("historyEntry", "SYN"), 204);
        String read = call(get(BASE + "/" + slug), 200).getContentAsString();
        assertThat(read).doesNotContain("\"logo\"").contains("\"favicon\"");
        // The removed logo is no longer used by any data object, so the image function deleted it.
        assertThat(mvc.perform(get("/images/" + logo)).andReturn().getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    void onlyOrgaAndAdminReadTheSourceUrlOfAnImportedImage() throws Exception {
        String slug = createFaction();
        String logo = upload(png(48, 16));
        call(bearer(put(BASE + "/" + slug + "/images/logo"), orga, "orga").contentType(MEDIA_TYPE)
                .content(write(logo, null, null)), 200);
        // An imported image, without a download: the test sets the stored source directly.
        jdbc.update("UPDATE dcis_faction SET logo_source_url = ? WHERE slug = ?",
                "https://images.example.org/logo.png", slug);

        String anonymous = call(get(BASE + "/" + slug), 200).getContentAsString();
        String player = call(bearer(get(BASE + "/" + slug), "player" + run, "player"), 200).getContentAsString();
        String privileged = call(bearer(get(BASE + "/" + slug), orga, "orga"), 200).getContentAsString();

        assertThat(anonymous).contains("\"logo\"").doesNotContain("sourceUrl", "images.example.org");
        assertThat(player).doesNotContain("sourceUrl");
        assertThat((String) JsonPath.read(privileged, "$.logo.sourceUrl")).isEqualTo("https://images.example.org/logo.png");
    }

    @Test
    void theRulesOfTheImagesAreProblemsWithViolationCodes() throws Exception {
        String slug = createFaction();
        String wide = upload(png(48, 16));

        String favicon = call(bearer(put(BASE + "/" + slug + "/images/favicon"), orga, "orga")
                .contentType(MEDIA_TYPE).content(write(wide, null, null)), 400).getContentAsString();
        assertThat((String) JsonPath.read(favicon, "$.violations[0].code")).isEqualTo("violation.favicon");

        for (String url : List.of("http://images.example.org/a.png", "https://127.0.0.1/a.png",
                "https://10.0.0.1/a.png", "https://169.254.169.254/latest/meta-data/", "https://[::1]/a.png",
                "https://localhost/a.png")) {
            String forbidden = call(bearer(put(BASE + "/" + slug + "/images/symbol"), orga, "orga")
                    .contentType(MEDIA_TYPE).content(write(null, url, null)), 400).getContentAsString();
            assertThat((String) JsonPath.read(forbidden, "$.violations[0].code")).as(url)
                    .isEqualTo("violation.image-import-forbidden");
        }

        String unknown = call(bearer(put(BASE + "/" + slug + "/images/logo"), orga, "orga").contentType(MEDIA_TYPE)
                .content(write(UUID.randomUUID().toString(), null, null)), 400).getContentAsString();
        assertThat((String) JsonPath.read(unknown, "$.violations[0].code")).isEqualTo("violation.image-unknown");

        call(bearer(put(BASE + "/" + slug + "/images/logo"), orga, "orga").contentType(MEDIA_TYPE)
                .content(write(wide, "https://images.example.org/a.png", null)), 400);
        call(bearer(put(BASE + "/" + slug + "/images/logo"), orga, "orga").contentType(MEDIA_TYPE)
                .content(write(null, null, "x".repeat(251))), 400);
    }

    @Test
    void onlyOrgaAndAdminChangeTheImages() throws Exception {
        String slug = createFaction();

        call(put(BASE + "/" + slug + "/images/logo").contentType(MEDIA_TYPE).content("{}"), 401);
        call(bearer(put(BASE + "/" + slug + "/images/logo"), "player" + run, "player").contentType(MEDIA_TYPE)
                .content("{}"), 403);
        call(bearer(delete(BASE + "/" + slug + "/images/symbol"), "judge" + run, "judge"), 403);
        call(bearer(put(BASE + "/unknown-" + run + "/images/logo"), orga, "orga").contentType(MEDIA_TYPE)
                .content("{}"), 404);
        call(bearer(delete(BASE + "/" + UUID.randomUUID() + "/images/logo"), orga, "orga"), 404);
        call(bearer(put(BASE + "/" + UUID.randomUUID() + "/images/logo"), "admin" + run, "admin")
                .contentType(MEDIA_TYPE).content("{}"), 404);
    }

    private static byte[] png(final int width, final int height) {
        return TestImages.png(width, height);
    }
}
