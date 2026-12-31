/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.EditorNewsData;
import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyDetails;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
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
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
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
 * The MCP server of Core Earth News with the real security chain, use cases, and persistence (ADR-070), driven by the
 * {@link McpSyncClient} of the MCP SDK: anonymous callers read the news with their authors and AI label; an editor
 * changes the articles of the own faction only, a hidden tool called by name is refused, a stale shown state answers
 * {@code conflict}, a destructive tool needs its confirmation, the API keys of the profiles work at {@code /mcp} and
 * nowhere else, and {@code /mcp/sso} asks for a bearer token. The document of {@code tools/list} is compared with the
 * snapshot {@code mcp/tools.json}; with the system property {@code mcp.snapshot.update=true} the test writes the
 * snapshot instead.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.security.oauth2.resourceserver.jwt.audiences=cen")
@Import({TestcontainersConfiguration.class, CenMcpIT.Tokens.class})
class CenMcpIT {
    private static final String ISSUER = "https://sso.test.invalid/realms/mcp";
    private static final String MCP = "/mcp";
    private static final String SSO = "/mcp/sso";
    private static final String EDITOR_GROUP = "cen/editor/" + EditorNewsData.FACTION;
    private static final String ADMIN_GROUP = "cen/admin";
    private static final Path SNAPSHOT = Path.of("src", "test", "resources", "mcp", "tools.json");
    /** A token stands for the roles that the identity provider has now (ADR-064). */
    private static final Instant ISSUED_AT = Instant.now().plus(Duration.ofDays(1));
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, SerializationFeature.INDENT_OUTPUT)
            .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
            .build();

    /**
     * Bearer tokens have the form {@code <user>_<group>[+<group>]}; the decoder validates them without an identity
     * provider and gives each the issuer of this test.
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class Tokens {
        @Bean
        JwtDecoder jwtDecoder() {
            return token -> {
                String[] parts = token.split("_");
                if (parts.length != 2) {
                    throw new BadJwtException("not a test token");
                }
                return Jwt.withTokenValue(token).header("alg", "none").subject("sub-" + parts[0]).issuer(ISSUER)
                        .issuedAt(ISSUED_AT).claim("preferred_username", parts[0])
                        .claim("groups", Arrays.stream(parts[1].split("\\+")).map(group -> "/" + group).toList())
                        .build();
            };
        }
    }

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
    @Autowired
    private SourcePersistencePort sources;
    @Autowired
    private ArticlePersistencePort articles;

    private final List<McpSyncClient> clients = new ArrayList<>();
    private final List<UUID> profiles = new ArrayList<>();
    private String run;

    @BeforeEach
    void setUp() {
        run = UUID.randomUUID().toString().substring(0, 8);
    }

    @AfterEach
    void tearDown() {
        clients.forEach(McpSyncClient::close);
        EditorNewsData.remove(jdbc);
        profiles.forEach(id -> jdbc.update("delete from torg_user_profile where id = ?", id));
    }

    /** Signs a synthetic user in, which creates the profile, and marks its roles as checked now. */
    private UUID profile(final String user, final String... roles) {
        UUID id = login.signIn(new LoginIdentity(ISSUER, "sub-" + user, user, "SYN " + user, null, Set.of(roles),
                null)).profileId();
        profiles.add(id);
        jdbc.update("update torg_user_profile set roles_verified = ? where id = ?",
                OffsetDateTime.now(ZoneOffset.UTC), id);
        return id;
    }

    private static String[] bearer(final String user, final String... groups) {
        return new String[] {"Authorization", "Bearer " + user + "_" + String.join("+", groups)};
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
    private static Map<String, Object> structured(final McpSchema.CallToolResult result) {
        return (Map<String, Object>) result.structuredContent();
    }

    private static String code(final McpSchema.CallToolResult result) {
        assertThat(result.isError()).as("error result of %s", result).isTrue();
        return String.valueOf(structured(result).get("code"));
    }

    @SuppressWarnings("unchecked")
    private static List<String> violations(final McpSchema.CallToolResult result) {
        return (List<String>) structured(result).get("violations");
    }

    private static String text(final McpSchema.CallToolResult result) {
        assertThat(result.isError()).as("result %s", result).isNotEqualTo(Boolean.TRUE);
        return ((McpSchema.TextContent) result.content().getFirst()).text();
    }

    private static JsonNode json(final McpSchema.CallToolResult result) {
        return JSON.readTree(text(result));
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

    private HttpResponse<String> get(final String path, final String... headers) throws IOException,
            InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET();
        for (int i = 0; i < headers.length; i += 2) {
            request.header(headers[i], headers[i + 1]);
        }
        try (HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build()) {
            return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    @Test
    void anonymousCallersSeeAndCallOnlyThePublicTools() {
        McpSyncClient anonymous = client(MCP);

        assertThat(names(anonymous)).contains("news_factions", "news_main_page", "news_article", "news_current_ced",
                        "info_articles_list", "system_information_shown")
                .doesNotContain("editor_worklist", "editor_variant_save", "profile_me", "profiles_list",
                        "system_information_publish");
        assertThat(text(call(anonymous, "news_factions", Map.of()))).contains(EditorNewsData.FACTION);
        assertThat(code(call(anonymous, "editor_worklist", Map.of("faction", EditorNewsData.FACTION))))
                .isEqualTo("denied");
        assertThat(code(call(anonymous, "profile_me", Map.of()))).isEqualTo("denied");
    }

    @Test
    void anEditorWritesAndReleasesAnArticleThatNamesTheAuthorAndCarriesTheAiLabel() {
        String user = "mcpeditor" + run;
        profile(user, "editor/" + EditorNewsData.FACTION);
        McpSyncClient editor = client(SSO, bearer(user, EDITOR_GROUP));
        Article draft = new EditorNewsData(sources, articles).draft(SourceKind.MISSION, "SYN-ED MCP Mission");
        String id = draft.id().toString();

        assertThat(names(editor)).contains("editor_worklist", "editor_article_get", "editor_variant_save",
                        "editor_article_release", "profile_me")
                .doesNotContain("profiles_list", "profile_lock", "system_information_publish");
        assertThat(code(call(editor, "profile_lock", Map.of("id", id, "confirm", id)))).isEqualTo("denied");
        assertThat(json(call(editor, "editor_worklist", Map.of("faction", EditorNewsData.FACTION)))
                .get("total").asLong()).isPositive();

        JsonNode read = json(call(editor, "editor_article_get", Map.of("id", id)));
        assertThat(read.get("state").asString()).isEqualTo("DRAFT");
        JsonNode saved = json(call(editor, "editor_variant_save", Map.of("id", id, "state", "DRAFT",
                "variant", Map.of("language", "en", "title", "SYN-ED MCP Title", "teaser", "SYN-ED teaser.",
                        "text", "SYN-ED text."))));
        assertThat(saved.get("authors").toString()).contains("SYN " + user);
        assertThat(saved.get("variants").get(0).get("aiAssisted").asBoolean()).isTrue();
        JsonNode released = json(call(editor, "editor_article_release", Map.of("id", id,
                "state", saved.get("state").asString())));
        assertThat(released.get("state").asString()).isEqualTo("RELEASED");

        JsonNode article = json(call(client(MCP), "news_article", Map.of("id", id)));
        assertThat(article.get("title").asString()).isEqualTo("SYN-ED MCP Title");
        assertThat(article.get("authors").toString()).contains("SYN " + user);
        assertThat(article.get("aiLabel").asBoolean()).isTrue();
    }

    @Test
    void anEditorSeesNoArticleOfAnotherFactionAndAStaleStateIsAConflict() {
        String user = "mcpother" + run;
        profile(user, "editor/other-faction");
        McpSyncClient other = client(SSO, bearer(user, "cen/editor/other-faction"));
        String scoped = "mcpscoped" + run;
        profile(scoped, "editor/" + EditorNewsData.FACTION);
        McpSyncClient editor = client(SSO, bearer(scoped, EDITOR_GROUP));
        String id = new EditorNewsData(sources, articles).draft(SourceKind.REPORT, "SYN-ED MCP Report").id()
                .toString();

        assertThat(code(call(other, "editor_article_get", Map.of("id", id)))).isEqualTo("not_found");
        assertThat(code(call(editor, "editor_variant_save", Map.of("id", id, "state", "RELEASED",
                "variant", Map.of("language", "en", "title", "SYN-ED")))))
                .isEqualTo("conflict");
    }

    @Test
    void aDestructiveToolNeedsTheExactConfirmation() {
        String user = "mcpdelete" + run;
        profile(user, "editor/" + EditorNewsData.FACTION);
        McpSyncClient editor = client(MCP, bearer(user, EDITOR_GROUP));
        String id = new EditorNewsData(sources, articles).draft(SourceKind.MISSION, "SYN-ED MCP Deleted").id()
                .toString();

        McpSchema.CallToolResult missing = call(editor, "editor_article_delete", Map.of("id", id, "state", "DRAFT"));
        assertThat(code(missing)).isEqualTo("invalid");
        assertThat(violations(missing)).containsExactly("confirm");
        assertThat(code(call(editor, "editor_article_delete", Map.of("id", id, "state", "DRAFT",
                "confirm", UUID.randomUUID().toString())))).isEqualTo("invalid");
        assertThat(json(call(editor, "editor_article_delete", Map.of("id", id, "state", "DRAFT", "confirm", id)))
                .get("deleted").toString()).contains(id);
    }

    @Test
    void theApiKeyOfAProfileWorksAtTheMcpUrlOnly() throws Exception {
        String user = "mcpkey" + run;
        UUID id = profile(user, "editor/" + EditorNewsData.FACTION);
        String key = keys.create(id, new ApiKeyDetails("SYN key of " + user, Set.of("editor/" + EditorNewsData.FACTION),
                Instant.now().plus(30, ChronoUnit.DAYS)), new SecurityCaller(id, ISSUER, "sub-" + user, Set.of()))
                .secret();

        McpSyncClient keyed = client(MCP, "X-API-Key", key);

        assertThat(text(call(keyed, "profile_me", Map.of()))).contains(id.toString());
        assertThat(names(keyed)).contains("editor_variant_save");
        assertThat(post(SSO, "X-API-Key", key).statusCode()).isEqualTo(403);
        assertThat(post(MCP, "X-API-Key", "cen_00000000_unknown").statusCode()).isEqualTo(401);
        // CEN has no REST API: the key opens neither the profile API nor a page.
        assertThat(get("/api/user-profile/me", "X-API-Key", key).statusCode()).isEqualTo(403);
        assertThat(get("/editor/articles", "X-API-Key", key).statusCode()).isNotEqualTo(200);
    }

    @Test
    void anAdministratorSeesTheProfilesAndTheSystemInformation() {
        String user = "mcpadmin" + run;
        profile(user, "admin");
        McpSyncClient admin = client(SSO, bearer(user, ADMIN_GROUP));

        assertThat(names(admin)).contains("profiles_list", "profile_lock", "system_information_publish")
                .doesNotContain("editor_worklist");
        assertThat(json(call(admin, "profiles_list", Map.of("text", "SYN " + user))).toString()).contains(user);
        assertThat(code(call(admin, "editor_worklist", Map.of("faction", EditorNewsData.FACTION))))
                .isEqualTo("denied");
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
        call(client(MCP), "news_factions", Map.of());

        Timer timer = meters.find("torg.mcp.tool.calls").tag("tool", "news_factions").timer();
        assertThat(timer).isNotNull();
        assertThat(Arrays.stream(timer.takeSnapshot().histogramCounts()).map(bucket -> bucket.bucket(TimeUnit.SECONDS)))
                .contains(2.0, 3.0);
        assertThat(Arrays.stream(timer.takeSnapshot().histogramCounts()).mapToDouble(CountAtBucket::count).sum())
                .isPositive();
    }

    @Test
    void theToolListMatchesTheSnapshot() throws IOException {
        String user = "mcpall" + run;
        profile(user, "admin", "editor");
        List<McpSchema.Tool> tools = client(SSO, bearer(user, ADMIN_GROUP, "cen/editor")).listTools().tools()
                .stream().sorted(Comparator.comparing(McpSchema.Tool::name)).toList();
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
        assertThat(tools).hasSize(47).allSatisfy(tool -> assertThat(tool.annotations().readOnlyHint()).isNotNull());
    }
}
