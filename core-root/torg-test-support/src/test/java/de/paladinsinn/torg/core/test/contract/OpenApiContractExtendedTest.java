/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.contract;

import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractRequest;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import org.junit.jupiter.api.Test;

import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The less common parts of the contract helper: parameter kinds, security schemes, media types and references. */
class OpenApiContractExtendedTest {
    private static final OpenApiContract CONTRACT = load("extended");

    private static OpenApiContract load(String name) {
        return OpenApiContract.load(Path.of("src", "test", "resources", "openapi-contract", name + ".openapi.yaml"));
    }

    private static ContractRequest.Builder items() {
        return ContractRequest.builder("GET", "/items").header("Authorization", "Basic abc")
                .queryParam("required-query", "x").header("X-Needed", "1");
    }

    private static List<String> check(ContractRequest.Builder request) {
        return CONTRACT.validateRequest(request.build());
    }

    @Test
    void reportsForeignAndMissingReferencesAsProblems() {
        assertThat(CONTRACT.problems()).containsExactly(
                "/paths/~1items~1{id}/put/responses/200: unresolvable reference other.yaml#/components/responses/Foreign");
        assertThat(load("foreign").problems()).containsExactlyInAnyOrder(
                "/paths/~1x/get/responses/200/content/application~1json/schema/properties/a: unresolvable reference other.yaml#/Thing",
                "/paths/~1x/get/responses/200/content/application~1json/schema/properties/b: unresolvable reference #/components/schemas/Missing");
    }

    @Test
    void reportsAMissingPathsObjectAndBlankInfo() {
        assertThat(load("paths-missing").problems()).containsExactly(
                "info: title and version are required", "paths: object is required");
    }

    @Test
    void unreadableSpecificationsAreRejected() {
        assertThatThrownBy(() -> OpenApiContract.load(Path.of("does", "not", "exist.yaml")))
                .isInstanceOf(UncheckedIOException.class);
    }

    @Test
    void queryAndHeaderParametersAreCoerced() {
        assertThat(check(items().queryParam("ids", "1,2,3").queryParam("refs", "1.5,2").queryParam("flag", "true")
                .queryParam("price", "9.99").queryParam("kind", "a").header("X-Trace", "abc")
                .header("Accept", "text/html").header("Cookie", "x=y"))).isEmpty();
        assertThat(check(items().queryParam("ids", "1,x"))).anyMatch(v -> v.contains("query parameter 'ids'"));
        assertThat(check(items().queryParam("flag", "maybe"))).anyMatch(v -> v.contains("query parameter 'flag'"));
        assertThat(check(items().queryParam("price", "-1"))).anyMatch(v -> v.contains("query parameter 'price'"));
        assertThat(check(items().queryParam("price", "cheap"))).anyMatch(v -> v.contains("query parameter 'price'"));
        assertThat(check(items().queryParam("kind", "c"))).anyMatch(v -> v.contains("query parameter 'kind'"));
        assertThat(check(items().header("X-Trace", "toolong"))).anyMatch(v -> v.contains("header parameter 'X-Trace'"));
        assertThat(check(items().queryParam("flag", "false").queryParam("bare", "anything"))).isEmpty();
    }

    @Test
    void aParameterWithoutAUsableSchemaCanNotBeChecked() {
        assertThatThrownBy(() -> check(items().queryParam("broken", "x")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("no schema registered");
    }

    @Test
    void requiredParametersAreEnforcedExceptTheOnesTheTransportOwns() {
        var bare = ContractRequest.builder("GET", "/items").header("Authorization", "Basic abc");

        assertThat(check(bare)).containsExactlyInAnyOrder(
                "[request] GET /items: query parameter 'required-query' is required",
                "[request] GET /items: header parameter 'X-Needed' is required");
    }

    @Test
    void securityRequirementsAreAlternatives() {
        assertThat(check(ContractRequest.builder("GET", "/items").queryParam("required-query", "x").header("X-Needed", "1")
                .header("X-Key", "k"))).isEmpty();
        assertThat(check(ContractRequest.builder("GET", "/items").queryParam("required-query", "x").header("X-Needed", "1")))
                .containsExactly("[request] GET /items: no documented security requirement is satisfied");
        assertThat(check(ContractRequest.builder("GET", "/items").queryParam("required-query", "x").header("X-Needed", "1")
                .header("Authorization", "Bearer t"))).hasSize(1);
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("GET", "/secured").header("Authorization", "Basic a").build()))
                .hasSize(1);
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("GET", "/secured").header("Authorization", "Basic a")
                .header("X-Key", "k").build())).isEmpty();
        // query api keys and OAuth are not inspectable and therefore always satisfied
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("POST", "/items").build())).isEmpty();
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("GET", "/nosecurity").build())).isEmpty();
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("GET", "/secured").header("Authorization", "Basic a")
                .header("X-Key").build())).hasSize(1);
    }

    @Test
    void requestBodiesAreCheckedOnlyWhereTheyCanBe() {
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("DELETE", "/items/7").build())).isEmpty();
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("DELETE", "/items/7").body("").build())).isEmpty();
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("GET", "/items/special").body("").build())).isEmpty();
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("DELETE", "/items/7").contentType("application/json")
                .body("{}").build())).isEmpty();
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("POST", "/nosecurity").body("anything").build())).isEmpty();
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("PUT", "/nosecurity").contentType("application/json")
                .body("{").build())).isEmpty();
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("PUT", "/nosecurity").contentType("text/plain")
                .body("plain").build())).isEmpty();
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("POST", "/items").contentType("application/json")
                .body("{\"$ref\":1}").build())).anyMatch(v -> v.contains("body"));
    }

    @Test
    void pathsMatchTheMostSpecificTemplate() {
        assertThat(CONTRACT.validateResponse("/items/special?x=1", "GET", ContractResponse.status(200).build())).isEmpty();
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("GET", "/items/42").queryParam("verbose", "true").build()))
                .isEmpty();
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("GET", "/items/101").build()))
                .anyMatch(v -> v.contains("path parameter 'id'"));
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("GET", "/nothing/special").build()))
                .anyMatch(v -> v.contains("no documented path matches"));
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("GET", "/items/").build()))
                .anyMatch(v -> v.contains("no documented path matches"));
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("GET", "/items/1/2").build()))
                .anyMatch(v -> v.contains("no documented path matches"));
        assertThat(CONTRACT.validateRequest(ContractRequest.builder("TRACE", "/items/1").build()))
                .anyMatch(v -> v.contains("method is not documented"));
    }

    @Test
    void responseStatusesMatchExactRangeAndDefault() {
        var page = ContractResponse.status(200).contentType("application/json").body("{\"count\":1}").build();
        assertThat(CONTRACT.validateResponse("/items", "GET", page)).isEmpty();
        assertThat(CONTRACT.validateResponse("/items", "GET", ContractResponse.status(200).contentType("application/json")
                .body("{\"count\":\"x\"}").build())).hasSize(1);
        assertThat(CONTRACT.validateResponse("/items", "GET", ContractResponse.status(404).build())).isEmpty();
        assertThat(CONTRACT.validateResponse("/items", "GET", ContractResponse.status(200).contentType("application/json")
                .body("").build())).containsExactly("[response] GET /items 200: response body is missing");
        assertThat(CONTRACT.validateResponse("/items", "GET", ContractResponse.status(200).contentType(" ")
                .body("{}").build())).containsExactly("[response] GET /items 200: Content-Type is missing for a body");
        assertThat(CONTRACT.validateResponse("/items", "GET", ContractResponse.status(503).build())).isEmpty();
        assertThat(CONTRACT.validateResponse("/items", "GET", ContractResponse.status(302).contentType("text/plain").body("x").build()))
                .isEmpty();
        // only JSON bodies are checked against their schema
        assertThat(CONTRACT.validateResponse("/items", "GET", ContractResponse.status(302).contentType("text/plain").body("xx").build()))
                .isEmpty();
        assertThat(CONTRACT.validateResponse("/secured", "GET", ContractResponse.status(404).build()))
                .anyMatch(v -> v.contains("status 404 is not documented"));
    }

    @Test
    void responseHeadersAreValidatedWhereDefined() {
        assertThat(CONTRACT.validateResponse("/items", "POST", ContractResponse.status(201)
                .header("Location", "https://example.org/items/1").header("X-Rate", "5").header("X-Optional", "a")
                .header("X-Plain", "p").build())).isEmpty();
        assertThat(CONTRACT.validateResponse("/items", "POST", ContractResponse.status(201)
                .header("Location", "https://example.org/items/1").header("X-Rate", "many").build()))
                .anyMatch(v -> v.contains("header 'X-Rate'"));
        assertThat(CONTRACT.validateResponse("/items", "POST", ContractResponse.status(201).build()))
                .containsExactly("[response] POST /items 201: required header 'Location' is missing");
    }

    @Test
    void wildcardMediaTypesAndUnparsableTypes() {
        assertThat(CONTRACT.validateResponse("/items/1", "GET", ContractResponse.status(200)
                .contentType("application/json").body("{}").build())).isEmpty();
        assertThat(CONTRACT.validateResponse("/items/1", "GET", ContractResponse.status(200)
                .contentType("text/html").body("<p/>").build())).isEmpty();
        assertThat(CONTRACT.validateResponse("/items/1", "GET", ContractResponse.status(200)
                .contentType("image/png").body("x").build())).anyMatch(v -> v.contains("is not documented"));
        assertThat(CONTRACT.validateResponse("/items/1", "GET", ContractResponse.status(200)
                .contentType("not a mime type").body("x").build())).anyMatch(v -> v.contains("is not documented"));
    }

    @Test
    void unsupportedAndCyclicReferencesFailLoudly() {
        assertThatThrownBy(() -> CONTRACT.validateResponse("/items/1", "PUT", ContractResponse.status(200).build()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("other.yaml");
        assertThatThrownBy(() -> CONTRACT.validateResponse("/items/1", "PATCH", ContractResponse.status(200).build()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("cycle");
    }
}
