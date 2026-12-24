/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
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

/**
 * The arbitration resource against its authoritative OpenAPI contract (ADR-006, ADR-007, ADR-060) with bearer tokens of
 * the shared test decoder and the real use cases and persistence: every request needs a login, the visibility of the
 * list, unknown arbitrations and subjects, and the answers for callers without a user profile. The tests change no data.
 * The rules of the use cases are tested with {@code ArbitrationService}.
 */
class ArbitrationsApiContractIT extends BearerTokenApiTestSupport {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "arbitrations-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String BASE = "/api/arbitration";
    private static final String UNKNOWN = "60000000-0000-4000-8000-0000000000ff";
    private static final String OTHER = "60000000-0000-4000-8000-0000000000fe";

    private static OpenApiContract contract;

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeAll
    static void loadContract() {
        contract = OpenApiContract.load(SPECIFICATION);
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B bearer(
            final B request, final String role) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + role + "_" + role);
    }

    /** Performs the request, checks the status and validates the response against the contract. */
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

    @Test
    void theSpecificationIsValid() {
        assertThat(contract.problems()).isEmpty();
    }

    @Test
    void everyRequestNeedsALogin() throws Exception {
        call(get(BASE), 401);
        call(get(BASE + "/" + UNKNOWN), 401);
        call(get(BASE + "/may-start").queryParam("type", "REPORT").queryParam("id", UNKNOWN), 401);
        call(post(BASE).contentType(MEDIA_TYPE).content("{\"name\":\"N\"}"), 401);
        call(put(BASE + "/" + UNKNOWN).contentType(MEDIA_TYPE).content("{\"name\":\"N\"}"), 401);
        call(post(BASE + "/" + UNKNOWN + "/conclude").contentType(MEDIA_TYPE).content("{\"judgment\":\"J\"}"), 401);
        call(delete(BASE + "/" + UNKNOWN), 401);
        call(post(BASE + "/" + UNKNOWN + "/restore"), 401);
        call(put(BASE + "/" + UNKNOWN + "/judge").contentType(MEDIA_TYPE).content("{\"judge\":\"" + OTHER + "\"}"),
                401);
        call(post(BASE + "/" + UNKNOWN + "/blocklist").contentType(MEDIA_TYPE)
                .content("{\"first\":\"" + OTHER + "\",\"second\":\"" + UNKNOWN + "\"}"), 401);
        call(delete(BASE + "/" + UNKNOWN + "/blocklist").queryParam("first", OTHER).queryParam("second", UNKNOWN),
                401);
    }

    @Test
    void theListIsPagedAndDeletedArbitrationsAreForManagersOnly() throws Exception {
        String page = call(bearer(get(BASE).accept(MEDIA_TYPE), "admin"), 200).getContentAsString();
        assertThat((Integer) JsonPath.read(page, "$.page")).isZero();
        call(bearer(get(BASE).queryParam("includeConcluded", "true").queryParam("size", "500"), "judge"), 200);
        call(bearer(get(BASE).queryParam("includeDeleted", "true"), "orga"), 200);
        call(bearer(get(BASE).queryParam("includeDeleted", "true"), "player"), 403);
        call(bearer(get(BASE).queryParam("page", "-1"), "admin"), 400);
    }

    @Test
    void unknownArbitrationsAnswer404AndMalformedIdsAnswer400() throws Exception {
        call(bearer(get(BASE + "/" + UNKNOWN), "admin"), 404);
        call(bearer(get(BASE + "/not-a-uuid"), "admin"), 400);
        call(bearer(put(BASE + "/" + UNKNOWN).contentType(MEDIA_TYPE).content("{\"name\":\"N\"}"), "admin"), 404);
        call(bearer(post(BASE + "/" + UNKNOWN + "/restore"), "admin"), 404);
        // A delete of a missing arbitration changes nothing.
        call(bearer(delete(BASE + "/" + UNKNOWN), "admin"), 204);
        call(bearer(post(BASE).contentType(MEDIA_TYPE).content("{not json"), "admin"), 400);
    }

    @Test
    void aCallerWithoutAUserProfileStartsNoArbitrationAndMayNotStartOne() throws Exception {
        // The shared test tokens without a realm own no user profile (ADR-056), so they cannot start an arbitration.
        call(bearer(post(BASE).contentType(MEDIA_TYPE).content("{\"name\":\"N\",\"claim\":\"C\",\"subject\":"
                + "{\"type\":\"REPORT\",\"id\":\"" + UNKNOWN + "\"}}"), "orga"), 403);
        String answer = call(bearer(get(BASE + "/may-start").queryParam("type", "REPORT")
                .queryParam("id", UNKNOWN), "orga"), 200).getContentAsString();
        assertThat((Boolean) JsonPath.read(answer, "$.allowed")).isFalse();
        call(bearer(get(BASE + "/may-start").queryParam("type", "NOTHING").queryParam("id", UNKNOWN), "orga"), 400);
    }
}
