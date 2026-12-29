/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** The campaign resource against its authoritative OpenAPI contract (ADR-006, ADR-062). */
class CampaignApiContractIT extends BearerTokenApiTestSupport {
    private static final OpenApiContract CONTRACT = OpenApiContract.load(Path.of("src", "test", "resources", "contracts",
            "campaign-api.openapi.yaml").toAbsolutePath().normalize());
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String BASE = "/api/campaign";
    private static final String ID = "4f000000-0000-4000-8000-000000000001";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @AfterEach
    void restoreTheCampaign() {
        jdbc.update("UPDATE dcis_campaign SET name = 'Synthetic Campaign', short_description = 'Invented campaign for tests.',"
                + " ced = DATE '2017-04-02', deleted = NULL WHERE id = ?::uuid", ID);
        jdbc.update("DELETE FROM dcis_campaign_faction WHERE campaign_id = ?::uuid", ID);
        jdbc.update("INSERT INTO dcis_campaign_faction VALUES (?::uuid, 'delphi-council', 'HERO'),"
                + " (?::uuid, 'other-faction', 'VILLAIN')", ID, ID);
        jdbc.update("DELETE FROM history_entry WHERE owner_id = ?::uuid", ID);
        jdbc.update("DELETE FROM dcis_campaign_faction_aud WHERE campaign_id = ?::uuid", ID);
        jdbc.update("DELETE FROM dcis_campaign_aud WHERE id = ?::uuid", ID);
    }

    private String call(final RequestBuilder request, final int status) throws Exception {
        var result = mvc.perform(request).andReturn();
        MockHttpServletResponse response = result.getResponse();
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(status);
        ContractResponse.Builder builder = ContractResponse.status(status);
        if (response.getContentType() != null) {
            builder.contentType(response.getContentType());
        }
        if (!response.getContentAsString().isEmpty()) {
            builder.body(response.getContentAsString());
        }
        for (String header : response.getHeaderNames()) {
            builder.header(header, response.getHeaders(header).toArray(String[]::new));
        }
        assertThat(CONTRACT.validateResponse(BASE, result.getRequest().getMethod(), builder.build())).isEmpty();
        return response.getContentAsString();
    }

    private static RequestBuilder change(final String role, final String body) {
        return put(BASE).header(HttpHeaders.AUTHORIZATION, "Bearer " + role + "_" + role).contentType(MEDIA_TYPE)
                .accept(MEDIA_TYPE).content(body);
    }

    @Test
    void everybodyReadsTheCampaign() throws Exception {
        assertThat(CONTRACT.problems()).isEmpty();
        String body = call(get(BASE).accept(MEDIA_TYPE), 200);

        assertThat(JsonPath.<String>read(body, "$.slug")).isEqualTo("delphi-council");
        assertThat(JsonPath.<String>read(body, "$.ced")).isEqualTo("2017-04-02");
        assertThat(JsonPath.<List<String>>read(body, "$.heroFactions")).containsExactly("delphi-council");
        assertThat(JsonPath.<List<String>>read(body, "$.villainFactions")).containsExactly("other-faction");
        jdbc.update("UPDATE dcis_campaign SET deleted = now() WHERE id = ?::uuid", ID);
        call(get(BASE).accept(MEDIA_TYPE), 404);
    }

    @Test
    void orgaChangesTheCampaign() throws Exception {
        assertThat(call(get(BASE).accept(MEDIA_TYPE), 200)).doesNotContain("version");
        // A version that a client sends has no effect: the last save wins (ADR-062).
        String body = "{\"version\":-1,\"name\":\"SYN API\",\"shortDescription\":\" \",\"ced\":\"2018-03-31\","
                + "\"heroFactions\":[\"other-faction\"],\"historyEntry\":\"SYN API entry\"}";

        String changed = call(change("orga", body), 200);
        assertThat(JsonPath.<String>read(changed, "$.ced")).isEqualTo("2018-03-31");
        assertThat(JsonPath.<List<String>>read(changed, "$.heroFactions")).containsExactly("other-faction");
        assertThat(JsonPath.<List<String>>read(changed, "$.villainFactions")).isEmpty();
        assertThat(changed).doesNotContain("shortDescription", "version");
        assertThat(jdbc.queryForList("SELECT data FROM history_entry WHERE owner_id = ?::uuid", String.class, ID))
                .containsExactly("SYN API entry");
        call(change("orga", body.replace("API entry", "API entry 2")), 200);
        assertThat(jdbc.queryForList("SELECT data FROM history_entry WHERE owner_id = ?::uuid ORDER BY created",
                String.class, ID)).containsExactly("SYN API entry", "SYN API entry 2");
    }

    @Test
    void refusedChangesNameTheirReason() throws Exception {
        String both = "{\"name\":\"\",\"heroFactions\":[\"other-faction\",\"nobody\"],\"villainFactions\":[\"other-faction\"]}";
        String problem = call(change("admin", both), 422);
        assertThat(JsonPath.<List<String>>read(problem, "$.violations[*].code")).containsExactlyInAnyOrder(
                "violation.required", "violation.required", "violation.faction-on-both-sides", "violation.unknown-faction");
        call(change("admin", "{\"name\":\"SYN\",\"ced\":\"no day\"}"), 400);
        call(change("judge", "{\"name\":\"SYN\",\"ced\":\"2018-01-01\"}"), 403);
        call(put(BASE).contentType(MEDIA_TYPE).content("{}"), 401);
    }

    @Test
    void nobodyCreatesOrDeletesTheCampaign() throws Exception {
        for (var request : List.of(post(BASE).contentType(MEDIA_TYPE).content("{}"), delete(BASE))) {
            assertThat(mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer admin_admin")).andReturn().getResponse()
                    .getStatus()).isEqualTo(405);
        }
    }
}
