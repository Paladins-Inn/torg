/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.security.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyDetails;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.api.BearerTokenApiTestSupport;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.distribution.CountAtBucket;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The MCP server of the DCIS with the real security chain, use cases, and persistence (ADR-070), driven by the
 * {@link McpSyncClient} of the MCP SDK: anonymous callers see and call only public tools, the tools of a caller follow
 * its roles, a hidden tool called by name is refused, a writing tool needs an active user profile, a destructive tool
 * needs its confirmation, the API keys of the profiles work at {@code /mcp}, and {@code /mcp/sso} asks for a bearer
 * token. The document of {@code tools/list} is compared with the snapshot {@code mcp/tools.json}; with the system
 * property {@code mcp.snapshot.update=true} the test writes the snapshot instead.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DcisMcpIT extends BearerTokenApiTestSupport {
    private static final String REALM = "mcp";
    private static final String ISSUER = ISSUER_PREFIX + REALM;
    private static final String MCP = "/mcp";
    private static final String SSO = "/mcp/sso";
    private static final Path SNAPSHOT = Path.of("src", "test", "resources", "mcp", "tools.json");
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, SerializationFeature.INDENT_OUTPUT)
            .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
            .build();

    @LocalServerPort
    private int port;
    @Autowired
    private UserProfileLogin login;
    @Autowired
    private ApiKeyCommand keys;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private MeterRegistry meters;

    private final List<McpSyncClient> clients = new ArrayList<>();
    private final List<UUID> profiles = new ArrayList<>();
    private String run;

    @BeforeEach
    void setUp() {
        run = UUID.randomUUID().toString().substring(0, 8).replace("-", "");
    }

    @AfterEach
    void tearDown() {
        clients.forEach(McpSyncClient::close);
        for (UUID id : profiles) {
            jdbc.update("delete from history_entry where owner_id = ? or creator_profile_id = ?", id, id);
            jdbc.update("delete from torg_user_profile where id = ?", id);
        }
    }

    /** Signs a synthetic user in to the web UI, which creates the profile, and marks its roles as checked now. */
    private UUID profile(final String user, final String... roles) {
        UUID id = login.signIn(new LoginIdentity(ISSUER, "sub-" + user, user, "SYN " + user, null, Set.of(roles),
                null)).profileId();
        profiles.add(id);
        jdbc.update("update torg_user_profile set roles_verified = ? where id = ?",
                OffsetDateTime.now(ZoneOffset.UTC), id);
        return id;
    }

    /** The bearer token of the shared test decoder for a user with a profile of the realm of this test. */
    private static String[] bearer(final String user, final String... roles) {
        return new String[] {"Authorization", "Bearer " + user + "_" + String.join("+", roles) + "_" + REALM};
    }

    private McpSyncClient client(final String path, final String... headers) {
        HttpRequest.Builder request = HttpRequest.newBuilder();
        for (int i = 0; i < headers.length; i += 2) {
            request.header(headers[i], headers[i + 1]);
        }
        McpSyncClient client = McpClient.sync(HttpClientStreamableHttpTransport.builder("http://localhost:" + port)
                        .endpoint(path).requestBuilder(request).build())
                .requestTimeout(Duration.ofSeconds(30)).build();
        clients.add(client);
        client.initialize();
        return client;
    }

    private static List<String> names(final McpSyncClient client) {
        return client.listTools().tools().stream().map(McpSchema.Tool::name).toList();
    }

    private static McpSchema.CallToolResult call(final McpSyncClient client, final String tool,
                                                 final Map<String, Object> arguments) {
        return client.callTool(new McpSchema.CallToolRequest(tool, arguments));
    }

    @SuppressWarnings("unchecked")
    private static String code(final McpSchema.CallToolResult result) {
        assertThat(result.isError()).as("error result of %s", result).isTrue();
        return String.valueOf(((Map<String, Object>) result.structuredContent()).get("code"));
    }

    @SuppressWarnings("unchecked")
    private static List<String> violations(final McpSchema.CallToolResult result) {
        return (List<String>) ((Map<String, Object>) result.structuredContent()).get("violations");
    }

    private static String text(final McpSchema.CallToolResult result) {
        assertThat(result.isError()).as("result %s", result).isNotEqualTo(Boolean.TRUE);
        return ((McpSchema.TextContent) result.content().getFirst()).text();
    }

    private HttpResponse<String> post(final String path, final String... headers) throws IOException,
            InterruptedException {
        List<String> all = new ArrayList<>(List.of("Content-Type", "application/json",
                "Accept", "application/json, text/event-stream"));
        all.addAll(Arrays.asList(headers));
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .headers(all.toArray(String[]::new))
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\",\"params\":{}}"))
                .build();
        try (HttpClient http = HttpClient.newHttpClient()) {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    @Test
    void anonymousCallersSeeAndCallOnlyThePublicTools() {
        McpSyncClient anonymous = client(MCP);

        assertThat(names(anonymous)).contains("factions_list", "operatives_search", "campaign_current",
                        "missions_search", "decision_points_search", "bulletin_board", "profiles_list",
                        "system_information_shown", "articles_list")
                .doesNotContain("operative_create", "briefings_search", "faction_create", "profile_lock",
                        "system_information_publish");
        assertThat(text(call(anonymous, "factions_list", Map.of()))).contains("\"content\"");
        assertThat(code(call(anonymous, "operative_create", Map.of("operative", Map.of("name", "SYN")))))
                .isEqualTo("denied");
        assertThat(code(call(anonymous, "briefings_search", Map.of()))).isEqualTo("denied");
    }

    @Test
    void aHandlerSeesTheToolsOfTheRoleAndIsRefusedTheHiddenOnes() {
        String user = "mcphandler" + run;
        UUID id = profile(user, "handler");
        McpSyncClient handler = client(SSO, bearer(user, "handler"));

        assertThat(names(handler)).contains("operative_create", "briefing_register", "profile_blacklist_update",
                        "briefings_search")
                .doesNotContain("faction_create", "profile_lock", "mission_create", "news_consent_evidences");
        assertThat(code(call(handler, "profile_lock", Map.of("id", id.toString(), "confirm", id.toString()))))
                .isEqualTo("denied");
        assertThat(code(call(handler, "faction_delete", Map.of("faction", "delphi-council", "confirm",
                "delphi-council")))).isEqualTo("denied");
        assertThat(text(call(handler, "profile_blacklist_update", Map.of("id", id.toString(), "blacklist", List.of()))))
                .contains("blacklist");
        assertThat(text(call(handler, "profile_me", Map.of()))).contains(id.toString());
    }

    @Test
    void aCallerWithoutActiveProfileWritesNothing() {
        McpSyncClient robot = client(SSO, "Authorization", "Bearer robot" + run + "_admin");

        assertThat(names(robot)).contains("arbitrations_search").doesNotContain("faction_create", "campaign_update");
        assertThat(code(call(robot, "campaign_repeat_events", Map.of()))).isEqualTo("denied");
    }

    @Test
    void aDestructiveToolNeedsTheExactConfirmation() {
        String user = "mcporga" + run;
        profile(user, "orga");
        McpSyncClient orga = client(MCP, bearer(user, "orga"));
        String mission = UUID.randomUUID().toString();

        McpSchema.CallToolResult missing = call(orga, "mission_delete", Map.of("id", mission));
        assertThat(code(missing)).isEqualTo("invalid");
        assertThat(violations(missing)).containsExactly("confirm");
        assertThat(code(call(orga, "mission_delete", Map.of("id", mission, "confirm", UUID.randomUUID().toString()))))
                .isEqualTo("invalid");
        // With the confirmation, the guard lets the call pass; deleting a missing mission changes nothing.
        assertThat(text(call(orga, "mission_delete", Map.of("id", mission, "confirm", mission)))).contains(mission);
    }

    @Test
    void theApiKeyOfAProfileWorksAtTheMcpUrlOnly() throws Exception {
        String user = "mcpkey" + run;
        UUID id = profile(user, "handler");
        String key = keys.create(id, new ApiKeyDetails("SYN key of " + user, Set.of("handler"),
                Instant.now().plus(30, ChronoUnit.DAYS)), new SecurityCaller(id, ISSUER, "sub-" + user, Set.of()))
                .secret();

        McpSyncClient keyed = client(MCP, "X-API-Key", key);

        assertThat(text(call(keyed, "profile_me", Map.of()))).contains(id.toString());
        assertThat(names(keyed)).contains("operative_create");
        assertThat(post(SSO, "X-API-Key", key).statusCode()).isEqualTo(403);
        assertThat(post(MCP, "X-API-Key", "dcis_00000000_unknown").statusCode()).isEqualTo(401);
    }

    @Test
    void theSsoUrlAsksForABearerToken() throws Exception {
        HttpResponse<String> response = post(SSO);

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("WWW-Authenticate")).hasValueSatisfying(header ->
                assertThat(header).contains("resource_metadata=")
                        .contains("/.well-known/oauth-protected-resource/mcp/sso"));
        assertThat(post(MCP, "Origin", "https://evil.example").statusCode()).isEqualTo(403);
    }

    @Test
    void theToolCallsHaveTheAlertBuckets() {
        call(client(MCP), "cosms_list", Map.of());

        Timer timer = meters.find("torg.mcp.tool.calls").tag("tool", "cosms_list").timer();
        assertThat(timer).isNotNull();
        assertThat(Arrays.stream(timer.takeSnapshot().histogramCounts()).map(bucket -> bucket.bucket(TimeUnit.SECONDS)))
                .contains(2.0, 3.0);
        assertThat(Arrays.stream(timer.takeSnapshot().histogramCounts()).mapToDouble(CountAtBucket::count).sum())
                .isPositive();
    }

    @Test
    void theToolListMatchesTheSnapshot() throws IOException {
        String user = "mcpadmin" + run;
        profile(user, "handler", "commander", "orga", "judge", "admin");
        List<McpSchema.Tool> tools = client(SSO, bearer(user, "handler", "commander", "orga", "judge", "admin"))
                .listTools().tools().stream().sorted(Comparator.comparing(McpSchema.Tool::name)).toList();
        List<Map<String, Object>> contract = tools.stream().map(tool -> {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("name", tool.name());
            entry.put("description", tool.description());
            entry.put("inputSchema", tool.inputSchema());
            entry.put("annotations", Map.of("readOnlyHint", tool.annotations().readOnlyHint(),
                    "destructiveHint", tool.annotations().destructiveHint(),
                    "idempotentHint", tool.annotations().idempotentHint(),
                    "openWorldHint", tool.annotations().openWorldHint()));
            return entry;
        }).toList();
        String actual = JSON.writeValueAsString(contract);

        if (Boolean.getBoolean("mcp.snapshot.update")) {
            Files.createDirectories(SNAPSHOT.getParent());
            Files.writeString(SNAPSHOT, actual + System.lineSeparator());
        }
        JsonNode expected = JSON.readTree(Files.readString(SNAPSHOT));
        assertThat(JSON.readTree(actual)).as("tools/list differs from %s; an incompatible change needs a new tool "
                + "name (ADR-070)", SNAPSHOT).isEqualTo(expected);
        assertThat(tools).allSatisfy(tool -> assertThat(tool.annotations().readOnlyHint()).isNotNull());
    }
}
