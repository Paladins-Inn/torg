/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import de.paladinsinn.drivethru.client.DriveThruProperties;
import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.security.ApiKeyAuthenticationToken;
import de.paladinsinn.security.DriveThruUserDetails;
import de.paladinsinn.torg.codex.TestcontainersConfiguration;
import de.paladinsinn.torg.codex.discord.client.DiscordCommandRegistrar;
import de.paladinsinn.torg.codex.discord.client.DiscordMessagingPort;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Embed;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Message;
import de.paladinsinn.torg.codex.discord.security.DiscordSessionRegistry;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * End-to-end behaviour of the Discord interactions endpoint against the real catalog, DRM seed data and the single
 * censoring mechanism (ADR-038, SE06, SE07, SE08, constitution Principle V and VIII).
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "torg.codex.discord.enabled=true",
        "torg.codex.discord.application-id=app-it",
        "torg.codex.discord.bot-token=bot-token-it",
        "torg.codex.discord.register-commands=true",
        "torg.codex.discord.public-base-url=https://codex.example"})
@WireMockTest
@ExtendWith(OutputCaptureExtension.class)
@Sql(scripts = "/sql/catalog-drm-seed.sql", executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = "/sql/catalog-drm-cleanup.sql", executionPhase = AFTER_TEST_CLASS)
class DiscordInteractionsIT {

    private static final KeyPair DISCORD_KEYS = generateKeys();
    private static final String VALID_KEY = "aabbccddeeff00112233445566778899aabbccdd";
    private static final String OWNER = "700000000000000001";
    private static final String ANONYMOUS = "700000000000000002";
    private static final String NEWCOMER = "700000000000000003";
    private static final String GUILD = "800000000000000001";
    private static final long WAIT_MS = 15_000;

    @MockitoBean
    private DiscordMessagingPort messaging;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private DiscordSessionRegistry sessions;

    @Autowired
    private DriveThruProperties driveThruProperties;

    @Autowired
    private MeterRegistry meterRegistry;

    private MockMvc mockMvc;
    private String originalBaseUrl;

    @DynamicPropertySource
    static void discordPublicKey(final DynamicPropertyRegistry registry) {
        registry.add("torg.codex.discord.public-key", () -> rawPublicKeyHex(DISCORD_KEYS));
    }

    @BeforeEach
    void setUp(final WireMockRuntimeInfo wireMock) {
        originalBaseUrl = driveThruProperties.getBaseUrl();
        driveThruProperties.setBaseUrl(wireMock.getHttpBaseUrl() + "/api/vBeta");
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
        sessions.register(OWNER, ApiKeyAuthenticationToken.authenticated(
                new DriveThruUserDetails(new DrivethruToken(), List.of("sourcebook-aysle"))));
        sessions.remove(ANONYMOUS);
    }

    @AfterEach
    void tearDown() {
        driveThruProperties.setBaseUrl(originalBaseUrl);
    }

    @Test
    void commandRegistrarStartsInsideTheObservedApplicationAndRegistersTheCommands() {
        DiscordCommandRegistrar registrar = webApplicationContext.getBean(DiscordCommandRegistrar.class);

        registrar.registerOnStartup();

        verify(messaging).registerCommands(org.mockito.ArgumentMatchers.argThat(commands ->
                commands.size() == 1 && "codex".equals(commands.getFirst().get("name"))));
    }

    @Test
    void rejectsUnsignedForgedAndUnreadableRequests() throws Exception {
        byte[] ping = "{\"type\":1}".getBytes(StandardCharsets.UTF_8);

        mockMvc.perform(post(DiscordInteractionController.PATH).contentType(MediaType.APPLICATION_JSON).content(ping))
                .andExpect(status().isUnauthorized());
        KeyPair attacker = generateKeys();
        String now = Long.toString(Instant.now().getEpochSecond());
        mockMvc.perform(post(DiscordInteractionController.PATH).contentType(MediaType.APPLICATION_JSON)
                        .header(DiscordInteractionController.SIGNATURE_HEADER, sign(attacker, now, ping))
                        .header(DiscordInteractionController.TIMESTAMP_HEADER, now)
                        .content(ping))
                .andExpect(status().isUnauthorized());
        signed("not json").andExpect(status().isBadRequest());
    }

    @Test
    void answersDiscordsValidationPing() throws Exception {
        signed("{\"id\":\"1\",\"type\":1,\"token\":\"t\"}")
                .andExpect(status().isOk())
                .andExpect(content().json("{\"type\":1}"));
    }

    @Test
    void censorsTheSameEntryDifferentlyForAnonymousAndOwningUsers() throws Exception {
        signed(show("token-anonymous", ANONYMOUS, null, "drm-item-core")).andExpect(jsonPath("$.type").value(5));
        signed(show("token-owner", OWNER, null, "drm-item-core")).andExpect(jsonPath("$.type").value(5));

        String anonymousCard = text(editedOriginal("token-anonymous"));
        String ownerCard = text(editedOriginal("token-owner"));

        assertThat(anonymousCard).contains("DRM-CORE-PASSAGE", "DRM-AYSLE-TEASER").doesNotContain("DRM-AYSLE-OWNER-ONLY");
        assertThat(ownerCard).contains("DRM-CORE-PASSAGE", "DRM-AYSLE-OWNER-ONLY").doesNotContain("DRM-AYSLE-TEASER");
        assertThat(anonymousCard).isNotEqualTo(ownerCard);
        assertThat(editedOriginal("token-anonymous").content()).contains("/codex register");
        assertThat(editedOriginal("token-owner").content()).isNull();
    }

    @Test
    void guildChannelsSeeOnlyTheFrontSideWhileTheRequesterGetsTheFullCard() throws Exception {
        signed(show("token-guild", OWNER, GUILD, "drm-item-core"))
                .andExpect(jsonPath("$.type").value(5))
                .andExpect(jsonPath("$.data.flags").doesNotExist());

        Message publicPost = editedOriginal("token-guild");
        assertThat(publicPost.content()).isEqualTo("Requested by <@" + OWNER + ">");
        assertThat(text(publicPost)).contains("DRM-item-Core").doesNotContain("DRM-CORE-PASSAGE", "DRM-AYSLE-OWNER-ONLY");
        ArgumentCaptor<Message> privateCard = ArgumentCaptor.forClass(Message.class);
        verify(messaging, timeout(WAIT_MS)).followUp(eq("token-guild"), privateCard.capture());
        assertThat(privateCard.getValue().ephemeral()).isTrue();
        assertThat(text(privateCard.getValue())).contains("DRM-AYSLE-OWNER-ONLY");
    }

    @Test
    void unownedEntriesShowOnlyATeaser() throws Exception {
        signed(show("token-teaser", ANONYMOUS, null, "drm-item-aysle")).andExpect(jsonPath("$.type").value(5));

        Message teaser = editedOriginal("token-teaser");
        assertThat(teaser.embeds()).singleElement().satisfies(embed -> {
            assertThat(embed.title()).isEqualTo("DRM-item-Aysle");
            assertThat(embed.description()).contains("part of a publication");
        });
        assertThat(text(teaser)).doesNotContain("DRM-AYSLE-OWNER-ONLY", "DRM-CORE-PASSAGE");
        verify(messaging, after(500).never()).followUp(eq("token-teaser"), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void registrationValidatesTheKeyOnceAndNeverLogsIt(final CapturedOutput output) throws Exception {
        signed("""
                {"id":"9","type":5,"token":"token-register","application_id":"app-it",
                 "user":{"id":"%s","username":"newcomer"},
                 "data":{"custom_id":"codex-register","components":[
                   {"type":1,"components":[{"type":4,"custom_id":"api-key","value":"%s"}]}]}}
                """.formatted(NEWCOMER, VALID_KEY))
                .andExpect(jsonPath("$.type").value(5))
                .andExpect(jsonPath("$.data.flags").value(64));

        Message answer = editedOriginal("token-register");
        assertThat(answer.content()).startsWith("You are registered.");
        assertThat(sessions.find(NEWCOMER)).isPresent();
        assertThat(sessions.find(NEWCOMER).orElseThrow().getCredentials()).isNull();
        assertThat(output.getAll()).doesNotContain(VALID_KEY);
        assertThat(meterRegistry.getMeters()).as("no metric tag carries the API key (SE07)")
                .allSatisfy(meter -> assertThat(meter.getId().getTags())
                        .noneMatch(tag -> tag.getValue().contains(VALID_KEY)));
        assertThat(meterRegistry.find("http.client.requests").meters())
                .as("outbound calls are measured by Spring Boot's RestClient builder").isNotEmpty();
    }

    @Test
    void registerOpensTheKeyFormAndHelpExplainsTheBot() throws Exception {
        signed(command("token-form", ANONYMOUS, GUILD, "register", ""))
                .andExpect(jsonPath("$.type").value(9))
                .andExpect(jsonPath("$.data.custom_id").value("codex-register"));
        signed(command("token-help", ANONYMOUS, GUILD, "help", ""))
                .andExpect(jsonPath("$.type").value(4))
                .andExpect(jsonPath("$.data.flags").value(64))
                .andExpect(jsonPath("$.data.embeds[0].title").value("Torg Codex on Discord"));
    }

    @Test
    void autocompleteSuggestsOnlyReadableEntries() throws Exception {
        String request = """
                {"id":"7","type":4,"token":"token-auto","application_id":"app-it",
                 "user":{"id":"%s","username":"anon"},
                 "data":{"name":"codex","options":[{"name":"show","type":1,"options":[
                   {"name":"area","type":3,"value":"items"},
                   {"name":"entry","type":3,"value":"drm-item","focused":true}]}]}}
                """.formatted(ANONYMOUS);

        signed(request)
                .andExpect(jsonPath("$.type").value(8))
                .andExpect(jsonPath("$.data.choices[?(@.value == 'drm-item-core')]").exists())
                .andExpect(jsonPath("$.data.choices[?(@.value == 'drm-item-aysle')]").doesNotExist());
    }

    @Test
    void listsTheMembersOfOneListCensoredForAnonymousAndOwningUsers() throws Exception {
        signed(subareaList("token-members-anonymous", ANONYMOUS, "drm-spell-list-core"))
                .andExpect(jsonPath("$.type").value(5))
                .andExpect(jsonPath("$.data.flags").value(64));
        signed(subareaList("token-members-owner", OWNER, "drm-spell-list-core"))
                .andExpect(jsonPath("$.type").value(5));

        Embed anonymous = editedOriginal("token-members-anonymous").embeds().getFirst();
        Embed owner = editedOriginal("token-members-owner").embeds().getFirst();

        assertThat(anonymous.title()).isEqualTo("Spell List: DRM-spell-list-Core (1)");
        assertThat(anonymous.url()).isEqualTo("https://codex.example/spell-lists/drm-spell-list-core");
        assertThat(anonymous.description()).contains("[DRM-spell-Core](https://codex.example/spells/drm-spell-core)")
                .doesNotContain("DRM-spell-Aysle", "DRM-spell-Third", "DRM-spell-Unassigned");
        assertThat(owner.title()).isEqualTo("Spell List: DRM-spell-list-Core (2)");
        assertThat(owner.description()).contains("DRM-spell-Core", "DRM-spell-Aysle")
                .doesNotContain("DRM-spell-Third", "DRM-spell-Unassigned");
        assertThat(anonymous.description()).isNotEqualTo(owner.description());
        assertThat(editedOriginal("token-members-anonymous").content()).contains("/codex register");
    }

    @Test
    void listingTheMembersOfAnUnownedListShowsOnlyATeaser() throws Exception {
        signed(subareaList("token-members-teaser", ANONYMOUS, "drm-spell-list-aysle"))
                .andExpect(jsonPath("$.type").value(5));

        Message teaser = editedOriginal("token-members-teaser");
        assertThat(teaser.embeds()).singleElement().satisfies(embed -> {
            assertThat(embed.title()).isEqualTo("DRM-spell-list-Aysle");
            assertThat(embed.description()).contains("part of a publication").doesNotContain("DRM-spell-");
        });
    }

    private Message editedOriginal(final String token) {
        ArgumentCaptor<Message> message = ArgumentCaptor.forClass(Message.class);
        verify(messaging, timeout(WAIT_MS)).editOriginal(eq(token), message.capture());
        return message.getValue();
    }

    private static String text(final Message message) {
        StringBuilder text = new StringBuilder();
        for (Embed embed : message.embeds()) {
            text.append(embed.title()).append('\n').append(embed.description()).append('\n');
            if (embed.fields() != null) {
                embed.fields().forEach(field -> text.append(field.name()).append(": ").append(field.value()).append('\n'));
            }
        }
        return text.toString();
    }

    private static String show(final String token, final String user, final String guild, final String entry) {
        return command(token, user, guild, "show",
                ",\"options\":[{\"name\":\"area\",\"type\":3,\"value\":\"items\"},"
                        + "{\"name\":\"entry\",\"type\":3,\"value\":\"" + entry + "\"}]");
    }

    private static String subareaList(final String token, final String user, final String list) {
        return command(token, user, null, "list",
                ",\"options\":[{\"name\":\"area\",\"type\":3,\"value\":\"spell-lists\"},"
                        + "{\"name\":\"subarea\",\"type\":3,\"value\":\"" + list + "\"}]");
    }

    private static String command(final String token, final String user, final String guild, final String sub,
                                  final String subOptions) {
        String invoker = guild == null
                ? "\"user\":{\"id\":\"" + user + "\",\"username\":\"someone\"}"
                : "\"guild_id\":\"" + guild + "\",\"member\":{\"user\":{\"id\":\"" + user
                        + "\",\"username\":\"someone\"}}";
        return "{\"id\":\"5\",\"type\":2,\"token\":\"" + token + "\",\"application_id\":\"app-it\"," + invoker
                + ",\"data\":{\"name\":\"codex\",\"options\":[{\"name\":\"" + sub + "\",\"type\":1" + subOptions
                + "}]}}";
    }

    private ResultActions signed(final String json) throws Exception {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        String timestamp = Long.toString(Instant.now().getEpochSecond());
        return mockMvc.perform(post(DiscordInteractionController.PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .header(DiscordInteractionController.SIGNATURE_HEADER, sign(DISCORD_KEYS, timestamp, body))
                .header(DiscordInteractionController.TIMESTAMP_HEADER, timestamp)
                .content(body));
    }

    private static String sign(final KeyPair keys, final String timestamp, final byte[] body)
            throws GeneralSecurityException {
        Signature signature = Signature.getInstance("Ed25519");
        signature.initSign(keys.getPrivate());
        signature.update(timestamp.getBytes(StandardCharsets.UTF_8));
        signature.update(body);
        return HexFormat.of().formatHex(signature.sign());
    }

    private static String rawPublicKeyHex(final KeyPair keys) {
        byte[] encoded = keys.getPublic().getEncoded();
        return HexFormat.of().formatHex(Arrays.copyOfRange(encoded, encoded.length - 32, encoded.length));
    }

    private static KeyPair generateKeys() {
        try {
            return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (GeneralSecurityException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
