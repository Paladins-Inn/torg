/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.it;

import static org.assertj.core.api.Assertions.assertThat;

import de.paladinsinn.torg.core.mcp.autoconfigure.McpSsoServer;
import de.paladinsinn.torg.core.mcp.tool.McpMetrics;
import io.micrometer.core.instrument.MeterRegistry;
import java.net.http.HttpResponse;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;

/**
 * The MCP server of torg-mcp in a running application with every credential (ADR-070). It verifies the open points of
 * the design: the tools run in the thread of the request with its security context, both URLs serve the same guarded
 * tools, {@code /mcp/sso} drives the OAuth discovery with {@code resource_metadata} (RFC 9728), the header
 * {@code Origin} is checked, the list filter hides tools that the guard still refuses by name, and the meters
 * {@code http.server.requests} carry the URI of the URL.
 */
@AutoConfigureMetrics
@SpringBootTest(classes = TestMcpApplication.Full.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "torg.mcp.enabled=true",
            "torg.mcp.allowed-origins=http://allowed.example",
            "torg.mcp.authorization-servers=https://idp.example/realms/test",
            "torg.mcp.scopes=openid",
            "torg.mcp.rate-limit.drivethru-per-minute=2",
            "torg.mcp.rate-limit.writes-per-minute=2",
            "spring.ai.mcp.server.name=torg-mcp-test",
            "spring.ai.mcp.server.version=1.0.0"
        })
class TorgMcpServerIT {
    private static final String MCP = "/mcp";
    private static final String SSO = "/mcp/sso";

    @LocalServerPort
    private int port;
    @Autowired
    private MeterRegistry meters;
    @Autowired
    private McpSsoServer ssoServer;

    private McpHttp mcp;

    @BeforeEach
    void client() {
        mcp = new McpHttp("http://localhost:" + port);
    }

    private static String[] bearer(final String token) {
        return new String[] {"Authorization", "Bearer " + token};
    }

    private static String code(final JsonNode result) {
        assertThat(result.get("isError").asBoolean()).isTrue();
        return result.get("structuredContent").get("code").asString();
    }

    @Test
    void anonymousCallersSeeOnlyThePublicToolsAndAreRefusedTheOthersByName() {
        assertThat(mcp.toolNames(MCP)).containsExactlyInAnyOrder("whoami", "fail_missing", "fail_classified",
                "fail_unexpected");
        assertThat(code(mcp.call(MCP, "secret", Map.of()))).isEqualTo("denied");
        assertThat(code(mcp.call(MCP, "policed", Map.of()))).isEqualTo("denied");
        assertThat(code(mcp.call(MCP, "delete_thing", Map.of("id", "1", "confirm", "1")))).isEqualTo("denied");
    }

    @Test
    void theToolRunsInTheRequestThreadWithTheSecurityContextOfTheChain() {
        JsonNode who = mcp.call(SSO, "whoami", Map.of(), bearer("user-thread")).get("structuredContent");

        assertThat(who.get("kind").asString()).isEqualTo("oidc");
        assertThat(who.get("principal").asString()).isEqualTo("user-thread");
        assertThat(who.get("contextMatches").asBoolean()).isTrue();
        assertThat(who.get("thread").asString()).doesNotContain("boundedElastic").doesNotContain("parallel");
    }

    @Test
    void theToolOfTheMcpUrlAlsoRunsInTheRequestThread() {
        JsonNode who = mcp.call(MCP, "whoami", Map.of(), bearer("user-thread-mcp")).get("structuredContent");

        assertThat(who.get("principal").asString()).isEqualTo("user-thread-mcp");
        assertThat(who.get("contextMatches").asBoolean()).isTrue();
        assertThat(who.get("thread").asString()).doesNotContain("boundedElastic").doesNotContain("parallel");
    }

    @Test
    void bothUrlsServeTheSameToolsForTheSameCaller() {
        assertThat(mcp.toolNames(SSO, bearer("admin-list")))
                .containsExactlyInAnyOrderElementsOf(mcp.toolNames(MCP, bearer("admin-list")))
                .contains("secret", "policed", "delete_thing");
        assertThat(ssoServer.listTools()).hasSize(7);
    }

    @Test
    void theSsoUrlAsksForABearerTokenWithTheProtectedResourceMetadata() {
        HttpResponse<String> response = mcp.rpc(SSO, "tools/list", Map.of());

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("WWW-Authenticate")).hasValueSatisfying(header -> assertThat(header)
                .startsWith("Bearer")
                .contains("resource_metadata=\"http://localhost:" + port
                        + "/.well-known/oauth-protected-resource/mcp/sso\""));
    }

    @Test
    void theProtectedResourceMetadataNamesTheSsoUrlAndTheAuthorizationServer() {
        HttpResponse<String> response = mcp.get("/.well-known/oauth-protected-resource/mcp/sso");

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode metadata = McpHttp.json(response.body());
        assertThat(metadata.get("resource").asString()).isEqualTo("http://localhost:" + port + SSO);
        assertThat(metadata.get("authorization_servers").get(0).asString())
                .isEqualTo("https://idp.example/realms/test");
        assertThat(metadata.get("scopes_supported").get(0).asString()).isEqualTo("openid");
    }

    @Test
    void theSsoUrlRefusesOtherCredentials() {
        assertThat(mcp.rpc(SSO, "tools/list", Map.of(), "X-API-Key", TestMcpApplication.ADMIN_KEY).statusCode())
                .isEqualTo(403);
    }

    @Test
    void theMcpUrlNeverAsksForACredentialButRefusesAnInvalidToken() {
        assertThat(mcp.rpc(MCP, "tools/list", Map.of()).statusCode()).isEqualTo(200);
        HttpResponse<String> invalid = mcp.rpc(MCP, "tools/list", Map.of(), bearer("bad"));

        assertThat(invalid.statusCode()).isEqualTo(401);
        assertThat(invalid.headers().firstValue("WWW-Authenticate")).hasValueSatisfying(header ->
                assertThat(header).contains("error=\"invalid_token\""));
    }

    @Test
    void aForeignOriginIsRefusedAndAnAllowedOnePasses() {
        assertThat(mcp.rpc(MCP, "tools/list", Map.of(), "Origin", "http://evil.example").statusCode())
                .isEqualTo(403);
        assertThat(mcp.rpc(MCP, "tools/list", Map.of(), "Origin", "http://allowed.example").statusCode())
                .isEqualTo(200);
    }

    @Test
    void twoCredentialsAreRefused() {
        assertThat(mcp.rpc(MCP, "tools/list", Map.of(), "Authorization", "Bearer user-two", "X-API-Key",
                TestMcpApplication.ADMIN_KEY).statusCode()).isEqualTo(400);
    }

    @Test
    void theCallerKindsOfApiKeysAndApplicationKeys() {
        assertThat(mcp.call(MCP, "whoami", Map.of(), "X-API-Key", TestMcpApplication.ADMIN_KEY)
                .get("structuredContent").get("kind").asString()).isEqualTo("api-key");
        assertThat(mcp.call(MCP, "secret", Map.of(), "X-API-Key", TestMcpApplication.ADMIN_KEY)
                .get("content").get(0).get("text").asString()).contains("secret");
        assertThat(mcp.call(MCP, "whoami", Map.of(), "Authorization", "ApiKey kinds")
                .get("structuredContent").get("kind").asString()).isEqualTo("drivethru-key");
        assertThat(mcp.call(MCP, "whoami", Map.of()).get("structuredContent").get("kind").asString())
                .isEqualTo("anonymous");
    }

    @Test
    void aPolicyOfTheApplicationDecides() {
        assertThat(mcp.call(SSO, "policed", Map.of(), bearer("user-policy")).get("isError").asBoolean()).isFalse();
        assertThat(code(mcp.call(MCP, "policed", Map.of(), "X-API-Key", TestMcpApplication.ADMIN_KEY)))
                .isEqualTo("denied");
    }

    @Test
    void aDestructiveToolNeedsTheExactConfirmationAndAnActiveProfile() {
        JsonNode missing = mcp.call(SSO, "delete_thing", Map.of("id", "thing-1"), bearer("user-delete"));
        assertThat(code(missing)).isEqualTo("invalid");
        assertThat(missing.get("structuredContent").get("violations").get(0).asString()).isEqualTo("confirm");
        assertThat(code(mcp.call(SSO, "delete_thing", Map.of("id", "thing-1", "confirm", "thing-2"),
                bearer("user-delete-2")))).isEqualTo("invalid");
        assertThat(mcp.call(SSO, "delete_thing", Map.of("id", "thing-1", "confirm", "thing-1"),
                bearer("user-delete-3")).get("content").get(0).get("text").asString()).contains("deleted thing-1");
        assertThat(code(mcp.call(SSO, "delete_thing", Map.of("id", "thing-1", "confirm", "thing-1"),
                bearer("inactive-delete")))).isEqualTo("denied");
        assertThat(meters.find(McpMetrics.WRITES).tag("tool", "delete_thing").tag("outcome", "success").counter())
                .isNotNull();
    }

    @Test
    void theWritesOfACallerAreLimited() {
        Map<String, Object> args = Map.of("id", "limited", "confirm", "limited");
        mcp.call(SSO, "delete_thing", args, bearer("user-writes"));
        mcp.call(SSO, "delete_thing", args, bearer("user-writes"));

        assertThat(code(mcp.call(SSO, "delete_thing", args, bearer("user-writes")))).isEqualTo("rate_limited");
        assertThat(meters.find(McpMetrics.RATE_LIMITED).tag("limit", "write").counter()).isNotNull();
    }

    @Test
    void theRequestsOfACallerAreLimited() {
        mcp.rpc(MCP, "tools/list", Map.of(), "Authorization", "ApiKey limited");
        mcp.rpc(MCP, "tools/list", Map.of(), "Authorization", "ApiKey limited");
        HttpResponse<String> refused = mcp.rpc(MCP, "tools/list", Map.of(), "Authorization", "ApiKey limited");

        assertThat(refused.statusCode()).isEqualTo(429);
        assertThat(refused.headers().firstValue("Retry-After")).hasValue("60");
        assertThat(meters.find(McpMetrics.RATE_LIMITED).tag("caller", "drivethru-key").tag("limit", "request")
                .counter()).isNotNull();
    }

    @Test
    void failuresAnswerStableCodesWithoutTheirMessages() {
        assertThat(code(mcp.call(MCP, "fail_missing", Map.of()))).isEqualTo("not_found");
        assertThat(code(mcp.call(MCP, "fail_classified", Map.of()))).isEqualTo("not_found");
        JsonNode unexpected = mcp.call(MCP, "fail_unexpected", Map.of());
        assertThat(code(unexpected)).isEqualTo("error");
        assertThat(unexpected.toString()).doesNotContain("protected text");
    }

    @Test
    void theMetersCarryTheUrlAndTheTool() {
        mcp.call(MCP, "whoami", Map.of());
        mcp.call(SSO, "whoami", Map.of(), bearer("user-meters"));

        assertThat(meters.find("http.server.requests").tag("uri", MCP).timer()).isNotNull();
        assertThat(meters.find("http.server.requests").tag("uri", SSO).timer()).isNotNull();
        assertThat(meters.find(McpMetrics.TOOL_CALLS).tag("tool", "whoami").tag("outcome", "success")
                .tag("caller", "oidc").timer()).isNotNull();
    }
}
