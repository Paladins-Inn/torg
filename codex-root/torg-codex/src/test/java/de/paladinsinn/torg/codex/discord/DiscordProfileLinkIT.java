/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord;

import de.paladinsinn.torg.core.security.discord.DiscordMessagingPort;
import de.paladinsinn.torg.core.security.discord.DiscordMessages.Message;
import de.paladinsinn.torg.codex.discord.security.DiscordSessionRegistry;
import de.paladinsinn.torg.codex.web.admin.EditorialTestSupport;
import de.paladinsinn.torg.core.security.discord.DiscordInteractionController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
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
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The persistent Discord link of a user profile (ADR-038, ADR-064): the profile page issues a one-time code, the bot
 * command {@code /codex link <code>} stores the Discord id in the profile, and the bot then registers the DriveThruRPG
 * key stored in the profile instead of asking for {@code /codex register}. A used or unknown code links nothing.
 */
@TestPropertySource(properties = {
        "torg.codex.discord.enabled=true",
        "torg.codex.discord.application-id=app-link-it",
        "torg.codex.discord.bot-token=bot-token-link-it",
        "torg.codex.discord.register-commands=false",
        "torg.codex.discord.public-base-url=https://codex.example"})
@lombok.RequiredArgsConstructor(onConstructor_ = @Autowired)
class DiscordProfileLinkIT extends EditorialTestSupport {
    private static final KeyPair DISCORD_KEYS = keys();
    /** The synthetic DriveThruRPG application key of the WireMock mappings. */
    private static final String DRIVETHRU_KEY = "aabbccddeeff00112233445566778899aabbccdd";
    private static final String DISCORD_USER = "710000000000000001";
    private static final String OTHER_DISCORD_USER = "710000000000000002";
    private static final Pattern CODE = Pattern.compile("<code class=\"fs-5\">([^<]+)</code>");
    private static final long WAIT_MS = 15_000;

    private final WebApplicationContext context;
    private final JdbcTemplate db;
    private final DiscordSessionRegistry sessions;

    @MockitoBean
    private DiscordMessagingPort messaging;
    private MockMvc mvc;

    @DynamicPropertySource
    static void discordPublicKey(final DynamicPropertyRegistry registry) {
        byte[] encoded = DISCORD_KEYS.getPublic().getEncoded();
        registry.add("torg.codex.discord.public-key",
                () -> HexFormat.of().formatHex(Arrays.copyOfRange(encoded, encoded.length - 32, encoded.length)));
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        sessions.remove(DISCORD_USER);
        sessions.remove(OTHER_DISCORD_USER);
    }

    @Test
    void theLinkStoresTheDiscordIdAndRegistersTheStoredKey() throws Exception {
        MockHttpSession session = browserLogin(mvc, "discord-link", "discord-link", List.of());
        UUID id = profileId(db, "discord-link");
        mvc.perform(post("/user-profile/" + id + "/drivethrurpg-key").session(session).with(csrf())
                .param("key", DRIVETHRU_KEY)).andExpect(status().is3xxRedirection());
        String code = issueCode(session, id);

        IDP.resetRequests();
        signed(link("token-link", DISCORD_USER, code)).andExpect(jsonPath("$.type").value(5));

        assertThat(editedOriginal("token-link").content()).contains("linked to your Torg Codex profile");
        assertThat(db.queryForObject("select discord_id_digest from torg_user_profile where id = ?", String.class, id))
                .as("only a keyed digest is unique").isNotBlank().doesNotContain(DISCORD_USER);
        assertThat(db.queryForObject("select discord_id from torg_user_profile where id = ?", String.class, id))
                .as("stored only encrypted").startsWith("v1:" + TEST_KEY_ID + ":").doesNotContain(DISCORD_USER);
        IDP.verify(postRequestedFor(urlPathEqualTo("/api/vBeta/auth_key"))
                .withQueryParam("applicationKey", equalTo(DRIVETHRU_KEY)));
        assertThat(sessions.find(DISCORD_USER)).as("registered from the stored key").isPresent();

        // The code is used up: a second use links nothing.
        signed(link("token-link-again", OTHER_DISCORD_USER, code)).andExpect(jsonPath("$.type").value(5));
        assertThat(editedOriginal("token-link-again").content()).contains("unknown or expired");
        assertThat(sessions.find(OTHER_DISCORD_USER)).isEmpty();
    }

    @Test
    void anUnknownCodeLinksNothing() throws Exception {
        signed(link("token-link-unknown", OTHER_DISCORD_USER, "NO-SUCH-CODE")).andExpect(jsonPath("$.type").value(5));

        assertThat(editedOriginal("token-link-unknown").content()).contains("unknown or expired");
        assertThat(sessions.find(OTHER_DISCORD_USER)).isEmpty();
    }

    private String issueCode(final MockHttpSession session, final UUID id) throws Exception {
        String page = mvc.perform(post("/user-profile/" + id + "/discord/code").session(session).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        Matcher matcher = CODE.matcher(page);
        assertThat(matcher.find()).as("the page shows the code once").isTrue();
        return matcher.group(1).strip();
    }

    private Message editedOriginal(final String token) {
        ArgumentCaptor<Message> message = ArgumentCaptor.forClass(Message.class);
        verify(messaging, timeout(WAIT_MS)).editOriginal(eq(token), message.capture());
        return message.getValue();
    }

    private static String link(final String token, final String user, final String code) {
        return "{\"id\":\"6\",\"type\":2,\"token\":\"" + token + "\",\"application_id\":\"app-link-it\","
                + "\"user\":{\"id\":\"" + user + "\",\"username\":\"someone\"},"
                + "\"data\":{\"name\":\"codex\",\"options\":[{\"name\":\"link\",\"type\":1,"
                + "\"options\":[{\"name\":\"code\",\"type\":3,\"value\":\"" + code + "\"}]}]}}";
    }

    private ResultActions signed(final String json) throws Exception {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        String timestamp = Long.toString(Instant.now().getEpochSecond());
        return mvc.perform(post(DiscordInteractionController.PATH).contentType(MediaType.APPLICATION_JSON)
                .header(DiscordInteractionController.SIGNATURE_HEADER, sign(timestamp, body))
                .header(DiscordInteractionController.TIMESTAMP_HEADER, timestamp)
                .content(body));
    }

    private static String sign(final String timestamp, final byte[] body) throws GeneralSecurityException {
        Signature signature = Signature.getInstance("Ed25519");
        signature.initSign(DISCORD_KEYS.getPrivate());
        signature.update(timestamp.getBytes(StandardCharsets.UTF_8));
        signature.update(body);
        return HexFormat.of().formatHex(signature.sign());
    }

    private static KeyPair keys() {
        try {
            return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (GeneralSecurityException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
