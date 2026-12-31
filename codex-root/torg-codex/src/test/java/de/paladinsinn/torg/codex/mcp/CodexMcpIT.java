/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.mcp;

import de.paladinsinn.drivethru.DriveThruLibraryCacheConfig;
import de.paladinsinn.torg.codex.web.admin.EditorialTestSupport;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyDetails;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The MCP server of the Torg Codex end to end (ADR-019, ADR-025, ADR-064, ADR-070): the tools of each kind of caller,
 * the censoring proof for every credential (anonymous, DriveThruRPG key, bearer token and profile API key with the
 * DriveThruRPG key stored in the profile), the free tier while the library of a profile loads, the scope of an editor,
 * no ownership from an editorial role or a locked profile, the confirmation of destructive tools, the OAuth discovery
 * of {@code /mcp/sso}, no key in the log, and the contract of {@code tools/list}. DriveThruRPG is the WireMock stub of
 * the file-based mappings (ADR-012); all data is synthetic.
 */
@TestPropertySource(properties = {
    "torg.mcp.rate-limit.anonymous-per-minute=100000",
    "torg.mcp.rate-limit.profile-per-minute=100000",
    "torg.mcp.rate-limit.drivethru-per-minute=100000",
    "torg.mcp.rate-limit.writes-per-minute=100000"})
@Sql(scripts = "/sql/mcp-seed.sql", executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = "/sql/mcp-cleanup.sql", executionPhase = AFTER_TEST_CLASS)
@ExtendWith(OutputCaptureExtension.class)
class CodexMcpIT extends EditorialTestSupport {
    /** The synthetic DriveThruRPG application key of the WireMock mappings. */
    private static final String DRIVETHRU_KEY = "aabbccddeeff00112233445566778899aabbccdd";
    private static final String GATED = "6dc00000-0000-4000-8000-000000000002";
    private static final String OWNED = "6dc00000-0000-4000-8000-000000000003";
    private static final String MCP = "/mcp";
    private static final String SSO = "/mcp/sso";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Path SNAPSHOT = Path.of("src", "test", "resources", "mcp", "tools.json");
    private static final Set<String> PUBLIC_TOOLS = Set.of("catalog_overview", "catalog_browse", "catalog_members",
            "catalog_list", "catalog_entry", "publication_lookup", "deck_download_link", "article_list", "article_get",
            "system_information_current");

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate db;
    @Autowired
    private UserProfileCommand profiles;
    @Autowired
    private ApiKeyCommand apiKeys;
    @Autowired
    private CacheManager caches;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    // ------------------------------------------------------------------------------------------------------------
    // Callers and their tools
    // ------------------------------------------------------------------------------------------------------------

    @Test
    void anonymousCallersSeeTheReaderToolsAndAreRefusedTheOthersByName() throws Exception {
        assertThat(toolNames(MCP)).containsExactlyInAnyOrderElementsOf(PUBLIC_TOOLS);
        assertThat(code(call(MCP, "editorial_search", Map.of("area", "spells")))).isEqualTo("denied");
        assertThat(code(call(MCP, "my_publications", Map.of()))).isEqualTo("denied");
    }

    @Test
    void theDriveThruKeyOwnsItsLibraryButGetsNoProfileTools() throws Exception {
        String[] key = {"Authorization", "ApiKey " + DRIVETHRU_KEY};

        assertThat(toolNames(MCP, key)).contains("my_publications").doesNotContain("editorial_search", "profile_me",
                "system_information_list", "catalog_events_resend");
        assertThat(text(call(MCP, "catalog_entry", Map.of("area", "spell", "id", GATED), key)))
                .contains("Owned passage").doesNotContain("Alternative");
        assertThat(structured(call(MCP, "catalog_entry", Map.of("area", "spells", "id", OWNED), key))
                .get("access").asString()).isEqualTo("granted");
        assertThat(structured(call(MCP, "my_publications", Map.of(), key)).get("ownership").asString())
                .isEqualTo("owned");
        assertThat(code(call(MCP, "editorial_search", Map.of("area", "spells"), key))).isEqualTo("denied");
        assertThat(code(call(MCP, "profile_me", Map.of(), key))).isEqualTo("denied");
    }

    // ------------------------------------------------------------------------------------------------------------
    // Censoring proof per credential (constitution VIII)
    // ------------------------------------------------------------------------------------------------------------

    @Test
    void anonymousCallersReadTheFreeTier() throws Exception {
        JsonNode gated = call(MCP, "catalog_entry", Map.of("area", "spell", "id", GATED));
        assertThat(text(gated)).contains("Alternative").doesNotContain("Owned passage");
        assertThat(structured(gated).get("ownership").asString()).isEqualTo("free");
        assertThat(structured(call(MCP, "catalog_entry", Map.of("area", "spell", "id", OWNED))).get("access")
                .asString()).isEqualTo("teaser");
        assertThat(code(call(MCP, "catalog_entry", Map.of("area", "spell", "id", UUID.randomUUID().toString()))))
                .isEqualTo("not_found");
    }

    @Test
    void aBearerTokenOwnsTheLibraryOfItsStoredKeyAfterTheFirstLoad(final CapturedOutput output) throws Exception {
        String subject = "mcp-bearer-reader";
        String[] bearer = bearer(subject, List.of());
        toolNames(MCP, bearer);
        storeKey(subject);
        Objects.requireNonNull(caches.getCache(DriveThruLibraryCacheConfig.LIBRARY_CACHE)).clear();

        JsonNode first = call(MCP, "catalog_entry", Map.of("area", "spell", "id", GATED), bearer);
        assertThat(structured(first).get("ownership").asString()).isEqualTo("loading");
        assertThat(text(first)).contains("Alternative").doesNotContain("Owned passage");

        JsonNode owned = owned(MCP, bearer);
        assertThat(text(owned)).contains("Owned passage").doesNotContain("Alternative");
        assertThat(output.getAll()).doesNotContain(DRIVETHRU_KEY);
    }

    @Test
    void aProfileApiKeyOwnsTheLibraryOfItsStoredKey(final CapturedOutput output) throws Exception {
        String subject = "mcp-key-reader";
        toolNames(MCP, bearer(subject, List.of()));
        UUID id = storeKey(subject);
        String secret = apiKeys.create(id, new ApiKeyDetails("SYN mcp", Set.of(),
                Instant.now().plus(Duration.ofDays(7))), owner(subject, id)).secret();
        // The roles count as checked, so the API key needs no answer of the identity provider (ADR-061).
        db.update("update torg_user_profile set roles_verified = now() where id = ?", id);
        String[] key = {"X-API-Key", secret};

        assertThat(toolNames(MCP, key)).contains("profile_me", "my_publications").doesNotContain("editorial_search");
        JsonNode owned = owned(MCP, key);
        assertThat(text(owned)).contains("Owned passage").doesNotContain("Alternative");
        assertThat(output.getAll()).doesNotContain(DRIVETHRU_KEY).doesNotContain(secret);
    }

    @Test
    void anEditorialRoleGrantsNoOwnershipAndTheScopeHidesForeignRecords() throws Exception {
        String[] editor = bearer("mcp-editor", List.of(editorRole("mcp-owned")));

        assertThat(text(call(MCP, "catalog_entry", Map.of("area", "spell", "id", GATED), editor)))
                .contains("Alternative").doesNotContain("Owned passage");
        assertThat(structured(call(MCP, "catalog_entry", Map.of("area", "spell", "id", OWNED), editor))
                .get("access").asString()).isEqualTo("teaser");
        assertThat(text(call(MCP, "editorial_read", Map.of("area", "spells", "id", OWNED), editor)))
                .contains("Owned text.");
        assertThat(code(call(MCP, "editorial_read", Map.of("area", "spells", "id", GATED), editor)))
                .isEqualTo("not_found");
    }

    @Test
    void aLockedProfileOwnsNothingAndGetsNoProfileTools() throws Exception {
        String subject = "mcp-locked-reader";
        UUID id = actor(db, subject);
        profiles.setDriveThruRpgApiKey(id, DRIVETHRU_KEY, owner(subject, id));
        profiles.lock(id, new SecurityCaller(null, issuer(), "mcp-admin", Set.of("admin")));
        String[] bearer = bearer(subject, List.of());

        assertThat(text(call(MCP, "catalog_entry", Map.of("area", "spell", "id", GATED), bearer)))
                .contains("Alternative").doesNotContain("Owned passage");
        assertThat(code(call(MCP, "profile_me", Map.of(), bearer))).isEqualTo("denied");
    }

    // ------------------------------------------------------------------------------------------------------------
    // Safeguards and the second URL
    // ------------------------------------------------------------------------------------------------------------

    @Test
    void aDestructiveToolNeedsTheConfirmation() throws Exception {
        String[] chief = bearer("mcp-chief", List.of(CHIEF));
        String id = UUID.randomUUID().toString();

        JsonNode refused = call(MCP, "editorial_delete", Map.of("area", "factions", "id", id, "confirm", "x"), chief);
        assertThat(code(refused)).isEqualTo("invalid");
        assertThat(refused.get("structuredContent").get("violations").get(0).asString()).isEqualTo("confirm");
        assertThat(code(call(MCP, "editorial_delete", Map.of("area", "factions", "id", id, "confirm", id), chief)))
                .isEqualTo("not_found");
    }

    @Test
    void theSsoUrlNeedsABearerTokenAndDrivesTheDiscovery() throws Exception {
        MockHttpServletResponse anonymous = rpc(SSO, "tools/list", Map.of()).getResponse();
        assertThat(anonymous.getStatus()).isEqualTo(401);
        assertThat(anonymous.getHeader("WWW-Authenticate"))
                .contains("resource_metadata=").contains("/.well-known/oauth-protected-resource/mcp/sso");
        assertThat(rpc(SSO, "tools/list", Map.of(), "Authorization", "ApiKey " + DRIVETHRU_KEY).getResponse()
                .getStatus()).isEqualTo(403);
        assertThat(toolNames(SSO, bearer("mcp-sso", List.of()))).contains("profile_me");
    }

    // ------------------------------------------------------------------------------------------------------------
    // Contract
    // ------------------------------------------------------------------------------------------------------------

    @Test
    void theToolListIsTheContract() throws Exception {
        JsonNode tools = result(rpc(MCP, "tools/list", Map.of(),
                bearer("mcp-contract", List.of(ADMIN, CHIEF)))).get("tools");
        List<JsonNode> sorted = new ArrayList<>();
        tools.forEach(sorted::add);
        sorted.sort(Comparator.comparing(tool -> tool.get("name").asString()));
        ArrayNode contract = JSON.createArrayNode();
        sorted.forEach(tool -> {
            ObjectNode entry = contract.addObject();
            entry.put("name", tool.get("name").asString());
            entry.set("description", tool.get("description"));
            entry.set("annotations", tool.get("annotations"));
            entry.set("inputSchema", tool.get("inputSchema"));
        });
        String actual = JSON.writerWithDefaultPrettyPrinter().writeValueAsString(contract) + "\n";
        Path written = Path.of("target", "mcp", "tools.json");
        Files.createDirectories(written.getParent());
        Files.writeString(written, actual, StandardCharsets.UTF_8);

        assertThat(sorted).hasSize(42);
        assertThat(SNAPSHOT).as("the contract snapshot; an intended change copies %s", written).exists();
        assertThat(JSON.readTree(Files.readString(SNAPSHOT, StandardCharsets.UTF_8)))
                .as("tools/list differs from %s; compare with %s", SNAPSHOT, written)
                .isEqualTo(JSON.readTree(actual));
    }

    // ------------------------------------------------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------------------------------------------------

    private UUID storeKey(final String subject) {
        UUID id = profileId(db, subject);
        profiles.setDriveThruRpgApiKey(id, DRIVETHRU_KEY, owner(subject, id));
        return id;
    }

    private static SecurityCaller owner(final String subject, final UUID id) {
        return new SecurityCaller(id, issuer(), subject, Set.of());
    }

    private static String[] bearer(final String subject, final List<String> roles) {
        return new String[] {"Authorization", "Bearer " + accessToken(subject, roles)};
    }

    /** Repeats the read until the library of the stored key is loaded. */
    private JsonNode owned(final String path, final String... headers) throws Exception {
        Instant until = Instant.now().plusSeconds(30);
        JsonNode result = call(path, "catalog_entry", Map.of("area", "spell", "id", GATED), headers);
        while (!"owned".equals(structured(result).get("ownership").asString()) && Instant.now().isBefore(until)) {
            Thread.sleep(200);
            result = call(path, "catalog_entry", Map.of("area", "spell", "id", GATED), headers);
        }
        assertThat(structured(result).get("ownership").asString()).isEqualTo("owned");
        return result;
    }

    private MvcResult rpc(final String path, final String method, final Map<String, Object> params,
                          final String... headers) throws Exception {
        var request = post(path).contentType("application/json").accept("application/json, text/event-stream")
                .content(JSON.writeValueAsString(Map.of("jsonrpc", "2.0", "id", 1, "method", method,
                        "params", params)));
        for (int i = 0; i + 1 < headers.length; i += 2) {
            request.header(headers[i], headers[i + 1]);
        }
        MvcResult result = mvc.perform(request).andReturn();
        if (result.getRequest().isAsyncStarted()) {
            result = mvc.perform(asyncDispatch(result)).andReturn();
        }
        return result;
    }

    private static JsonNode result(final MvcResult result) throws Exception {
        assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString()).isEqualTo(200);
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        String json = body.lines().filter(line -> line.startsWith("data:")).map(line -> line.substring(5).strip())
                .findFirst().orElse(body);
        return JSON.readTree(json).get("result");
    }

    private JsonNode call(final String path, final String tool, final Map<String, Object> args,
                          final String... headers) throws Exception {
        return result(rpc(path, "tools/call", Map.of("name", tool, "arguments", args), headers));
    }

    private List<String> toolNames(final String path, final String... headers) throws Exception {
        List<String> names = new ArrayList<>();
        result(rpc(path, "tools/list", Map.of(), headers)).get("tools")
                .forEach(tool -> names.add(tool.get("name").asString()));
        return names;
    }

    private static String code(final JsonNode result) {
        assertThat(result.get("isError").asBoolean()).as(result.toString()).isTrue();
        return result.get("structuredContent").get("code").asString();
    }

    private static String text(final JsonNode result) {
        assertThat(result.path("isError").asBoolean(false)).as(result.toString()).isFalse();
        return result.get("content").get(0).get("text").asString();
    }

    private static JsonNode structured(final JsonNode result) {
        return JSON.readTree(text(result));
    }
}
