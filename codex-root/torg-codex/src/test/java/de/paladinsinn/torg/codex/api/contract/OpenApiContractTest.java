/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.contract;

import de.paladinsinn.torg.codex.api.contract.OpenApiContract.ContractRequest;
import de.paladinsinn.torg.codex.api.contract.OpenApiContract.ContractResponse;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves that {@link OpenApiContract} accepts conforming exchanges and reports each kind of violation, so the
 * contract tests that rely on it can not pass vacuously.
 */
class OpenApiContractTest {

    private static final String VENDOR_JSON = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String ID = "0b4f7e1c-2d3a-4c5b-8e9f-0a1b2c3d4e5f";
    private static final OpenApiContract CONTRACT =
            OpenApiContract.load(Path.of("src", "test", "resources", "openapi-contract", "sample.openapi.yaml"));

    @Test
    void validSpecificationHasNoProblemsAndExposesTheSwaggerModel() {
        assertThat(CONTRACT.problems()).isEmpty();
        assertThat(CONTRACT.openApi().getPaths()).containsKeys("/api/things", "/api/things/{id}");
        assertThat(CONTRACT.openApi().getComponents().getSchemas().get("Thing").getRequired()).containsExactly("id", "name");
    }

    @Test
    void brokenSpecificationReportsEveryStructuralProblem() {
        OpenApiContract broken = OpenApiContract.load(Path.of("src", "test", "resources", "openapi-contract", "broken.openapi.yaml"));

        assertThat(broken.problems())
                .anyMatch(problem -> problem.startsWith("openapi: expected a 3.0.x"))
                .anyMatch(problem -> problem.startsWith("info:"))
                .anyMatch(problem -> problem.contains("at least one response"))
                .anyMatch(problem -> problem.contains("path parameter 'id' is not declared"))
                .anyMatch(problem -> problem.contains("unresolvable reference #/components/responses/Missing"));
    }

    @Test
    void conformingResponsesPass() {
        assertThat(CONTRACT.validateResponse("/api/things", "GET", ContractResponse.status(200)
                .contentType(VENDOR_JSON + ";charset=UTF-8")
                .body("[{\"id\":\"" + ID + "\",\"name\":\"a\",\"note\":null}]").build())).isEmpty();
        assertThat(CONTRACT.validateResponse("/api/things/" + ID, "GET", ContractResponse.status(200)
                .contentType("application/json").header("etag", "\"1\"")
                .body("{\"id\":\"" + ID + "\",\"name\":\"a\"}").build())).isEmpty();
        assertThat(CONTRACT.validateResponse("/api/things/" + ID, "GET", ContractResponse.status(404)
                .contentType("application/problem+json").body("{\"title\":\"Not found\"}").build())).isEmpty();
        assertThat(CONTRACT.validateResponse("/api/things/" + ID, "PUT", ContractResponse.status(204).build())).isEmpty();
    }

    @Test
    void responseBodyViolationsAreReported() {
        assertThat(CONTRACT.validateResponse("/api/things", "GET", ContractResponse.status(200).contentType(VENDOR_JSON)
                .body("[{\"id\":\"not-a-uuid\",\"name\":\"far too long name\",\"extra\":1}]").build()))
                .hasSizeGreaterThanOrEqualTo(3)
                .anyMatch(violation -> violation.contains("uuid"))
                .anyMatch(violation -> violation.contains("10"))
                .anyMatch(violation -> violation.contains("extra"));
        assertThat(CONTRACT.validateResponse("/api/things", "GET", ContractResponse.status(200).contentType(VENDOR_JSON)
                .body("[{\"name\":\"a\"}]").build())).anyMatch(violation -> violation.contains("id"));
        assertThat(CONTRACT.validateResponse("/api/things", "GET", ContractResponse.status(200).contentType(VENDOR_JSON)
                .body("not json").build())).anyMatch(violation -> violation.contains("not valid JSON"));
        assertThat(CONTRACT.validateResponse("/api/things", "GET", ContractResponse.status(200).contentType(VENDOR_JSON)
                .build())).anyMatch(violation -> violation.contains("response body is missing"));
        assertThat(CONTRACT.validateResponse("/api/things/" + ID, "PUT", ContractResponse.status(204)
                .contentType("application/json").body("{}").build()))
                .anyMatch(violation -> violation.contains("no response body is documented"));
    }

    @Test
    void responseEnvelopeViolationsAreReported() {
        assertThat(CONTRACT.validateResponse("/api/unknown", "GET", ContractResponse.status(200).build()))
                .anyMatch(violation -> violation.contains("no documented path matches"));
        assertThat(CONTRACT.validateResponse("/api/things", "DELETE", ContractResponse.status(200).build()))
                .anyMatch(violation -> violation.contains("method is not documented"));
        assertThat(CONTRACT.validateResponse("/api/things", "GET", ContractResponse.status(500).build()))
                .anyMatch(violation -> violation.contains("status 500 is not documented"));
        assertThat(CONTRACT.validateResponse("/api/things", "GET", ContractResponse.status(200)
                .contentType("text/html").body("<p/>").build()))
                .anyMatch(violation -> violation.contains("media type 'text/html' is not documented"));
        assertThat(CONTRACT.validateResponse("/api/things", "GET", ContractResponse.status(200).body("[]").build()))
                .anyMatch(violation -> violation.contains("Content-Type is missing"));
        assertThat(CONTRACT.validateResponse("/api/things/" + ID, "GET", ContractResponse.status(200)
                .contentType("application/json").body("{\"id\":\"" + ID + "\",\"name\":\"a\"}").build()))
                .anyMatch(violation -> violation.contains("required header 'ETag' is missing"));
    }

    @Test
    void conformingRequestsPass() {
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("GET", "/api/things").queryParam("limit", "5").build())).isEmpty();
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("PUT", "/api/things/" + ID)
                .header("Authorization", "Bearer token").contentType("application/json")
                .body("{\"id\":\"" + ID + "\",\"name\":\"a\"}").build())).isEmpty();
    }

    @Test
    void requestViolationsAreReported() {
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("GET", "/api/things").queryParam("limit", "0").build()))
                .anyMatch(violation -> violation.contains("query parameter 'limit'"));
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("GET", "/api/things").queryParam("limit", "many").build()))
                .anyMatch(violation -> violation.contains("query parameter 'limit'"));
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("GET", "/api/things/not-a-uuid")
                .header("Authorization", "Bearer token").build()))
                .anyMatch(violation -> violation.contains("path parameter 'id'"));
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("GET", "/api/things/" + UUID.randomUUID()).build()))
                .anyMatch(violation -> violation.contains("no documented security requirement"));
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("PUT", "/api/things/" + ID)
                .header("Authorization", "Bearer token").build()))
                .anyMatch(violation -> violation.contains("request body is required"));
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("PUT", "/api/things/" + ID)
                .header("Authorization", "Bearer token").contentType("application/json").body("{\"name\":\"a\"}").build()))
                .anyMatch(violation -> violation.contains("id"));
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("GET", "/api/things").body("{}").build()))
                .anyMatch(violation -> violation.contains("no request body is documented"));
    }
}
