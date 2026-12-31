/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api;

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

/**
 * The handler blocks of a briefing against their authoritative OpenAPI contract (ADR-006, ADR-007, ADR-056) with bearer
 * tokens of the shared test decoder and the real use cases and persistence: every request needs a login, and an unknown
 * briefing answers 404. The tests change no data. The rules of the use cases are tested with
 * {@code BriefingHandlerBlockService}.
 */
class BriefingsApiContractIT extends BearerTokenApiTestSupport {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "briefings-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String UNKNOWN = "60000000-0000-4000-8000-0000000000ff";
    private static final String HANDLER = "60000000-0000-4000-8000-0000000000fe";
    private static final String BASE = "/api/briefing/" + UNKNOWN + "/blocked-handlers";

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

    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B bearer(final B request, final String role) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + role + "_" + role);
    }

    /** Performs the request, checks the status and validates the response against the contract. */
    private void call(final RequestBuilder request, final int status) throws Exception {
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
    }

    @Test
    void theSpecificationIsValid() {
        assertThat(contract.problems()).isEmpty();
    }

    @Test
    void everyRequestNeedsALogin() throws Exception {
        call(get(BASE), 401);
        call(post(BASE).contentType(MEDIA_TYPE).content("{\"handler\":\"" + HANDLER + "\"}"), 401);
        call(delete(BASE + "/" + HANDLER), 401);
    }

    @Test
    void anUnknownBriefingAnswers404AndAMalformedIdAnswers400() throws Exception {
        call(bearer(get(BASE).accept(MEDIA_TYPE), "admin"), 404);
        call(bearer(post(BASE).contentType(MEDIA_TYPE).content("{\"handler\":\"" + HANDLER + "\"}"), "admin"), 404);
        call(bearer(delete(BASE + "/" + HANDLER), "admin"), 404);
        call(bearer(get("/api/briefing/not-a-uuid/blocked-handlers"), "admin"), 400);
    }
}
