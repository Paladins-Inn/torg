/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The Discord interactions endpoint of the DCIS with a generated Ed25519 key pair (ADR-038, ADR-064): the endpoint
 * is reachable without a login but only with a valid signature, answers the ping, and links a Discord account to a
 * profile with the one-time code of the profile page. The Discord id is stored only encrypted, and the used code links
 * nothing a second time.
 */
@SpringBootTest(properties = {
        "dcis.discord.enabled=true",
        "dcis.discord.application-id=app-it",
        "dcis.discord.bot-token=bot-token-it",
        "dcis.discord.register-commands=false"})
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class DiscordInteractionsIT {
    private static final DiscordTestKeys KEYS = DiscordTestKeys.generate();
    private static final Pattern CODE = Pattern.compile("<code class=\"fs-5\">([^<]+)</code>");
    private static final String DISCORD_USER = "710000000000000001";
    private static final String OTHER_DISCORD_USER = "710000000000000002";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserProfileLogin profileLogin;
    @Autowired
    private DiscordLink discordLink;
    @Autowired
    private JdbcTemplate db;

    private MockMvc mvc;

    @DynamicPropertySource
    static void discordPublicKey(final DynamicPropertyRegistry registry) {
        registry.add("dcis.discord.public-key", KEYS::publicKeyHex);
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private static String link(final String locale, final String user, final String code) {
        return "{\"id\":\"6\",\"type\":2,\"token\":\"t\",\"locale\":\"" + locale + "\","
                + "\"user\":{\"id\":\"" + user + "\",\"username\":\"someone\"},"
                + "\"data\":{\"name\":\"link\",\"options\":[{\"name\":\"code\",\"type\":3,\"value\":\"" + code
                + "\"}]}}";
    }

    private ResultActions send(final DiscordTestKeys signer, final String timestamp, final String json)
            throws Exception {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        return mvc.perform(post(DiscordInteractionController.PATH).contentType(MediaType.APPLICATION_JSON)
                .header(DiscordInteractionController.SIGNATURE_HEADER, signer.sign(timestamp, body))
                .header(DiscordInteractionController.TIMESTAMP_HEADER, timestamp)
                .content(body));
    }

    private ResultActions signed(final String json) throws Exception {
        return send(KEYS, Long.toString(Instant.now().getEpochSecond()), json);
    }

    @Test
    void rejectsRequestsWithoutAValidSignatureWithoutAnyLogin() throws Exception {
        String body = "{\"type\":1}";
        String now = Long.toString(Instant.now().getEpochSecond());

        mvc.perform(post(DiscordInteractionController.PATH).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        send(DiscordTestKeys.generate(), now, body).andExpect(status().isUnauthorized());
        send(KEYS, Long.toString(Instant.now().minusSeconds(600).getEpochSecond()), body)
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsABodyAboveTheLimitBeforeVerifyingIt() throws Exception {
        String body = "{\"type\":1,\"padding\":\"" + "x".repeat(70 * 1024) + "\"}";

        signed(body).andExpect(status().is(413));
        mvc.perform(post(DiscordInteractionController.PATH).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void theEndpointIsNoReadablePageAndOtherPathsStayProtected() throws Exception {
        // No CSRF rejection and no redirect to the login: the chain of /discord/** is stateless and open for the path.
        mvc.perform(get(DiscordInteractionController.PATH)).andExpect(status().isMethodNotAllowed());
        // An unknown path below /discord is a missing page like everywhere in the DCIS (the not-found handling leads to
        // the home page), never a demand for a login or a CSRF token.
        MockHttpServletResponse unknown = mvc.perform(post("/discord/unknown").contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andReturn().getResponse();
        assertThat(unknown.getStatus()).isIn(404, 303);
        assertThat(String.valueOf(unknown.getHeader("Location"))).doesNotContain("oauth2").doesNotContain("login");
        mvc.perform(post("/operative/new").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void answersThePingWithAPong() throws Exception {
        signed("{\"type\":1}").andExpect(status().isOk()).andExpect(jsonPath("$.type").value(1));
    }

    @Test
    void anUnreadablePayloadIsABadRequest() throws Exception {
        signed("no json").andExpect(status().isBadRequest());
    }

    @Test
    void aCommandWithoutProfileOrWithAnUnknownCodeLinksNothing() throws Exception {
        signed(link("de", OTHER_DISCORD_USER, "NO-SUCH-CODE")).andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value(4))
                .andExpect(jsonPath("$.data.flags").value(DiscordMessages.EPHEMERAL))
                .andExpect(content().string(containsString("unbekannt oder abgelaufen")));

        assertThat(discordLink.findProfile(OTHER_DISCORD_USER)).isEmpty();
    }

    @Test
    void theCodeOfTheProfilePageLinksTheDiscordAccountOnce() throws Exception {
        TestUserProfiles.TestUser owner = TestUserProfiles.signIn(profileLogin, "discord-" + UUID.randomUUID());
        UUID id = owner.profileId();

        // The profile page of the owner shows the link section with the command of the DCIS bot (/link, not /codex link).
        String page = mvc.perform(post("/user-profile/" + id + "/discord/code").with(owner.login()).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(page).contains("/link ");
        Matcher matcher = CODE.matcher(page);
        assertThat(matcher.find()).as("the page shows the code once").isTrue();
        String code = matcher.group(1).strip();

        signed(link("en-GB", DISCORD_USER, code)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.flags").value(DiscordMessages.EPHEMERAL))
                .andExpect(content().string(containsString("now linked to your DCIS profile")));

        assertThat(discordLink.findProfile(DISCORD_USER)).get().extracting("id").isEqualTo(id);
        assertThat(discordLink.discordIdOf(id)).contains(DISCORD_USER);
        assertThat(db.queryForObject("select discord_id_digest from torg_user_profile where id = ?", String.class, id))
                .as("only a keyed digest is unique").isNotBlank().doesNotContain(DISCORD_USER);
        assertThat(db.queryForObject("select discord_id from torg_user_profile where id = ?", String.class, id))
                .as("stored only encrypted").startsWith("v1:").doesNotContain(DISCORD_USER);

        // The code is used up: a second use links nothing.
        signed(link("en", OTHER_DISCORD_USER, code)).andExpect(status().isOk())
                .andExpect(content().string(containsString("unknown or expired")));
        assertThat(discordLink.findProfile(OTHER_DISCORD_USER)).isEmpty();

        // The Discord account links to one profile only.
        TestUserProfiles.TestUser other = TestUserProfiles.signIn(profileLogin, "discord-" + UUID.randomUUID());
        String otherCode = CODE.matcher(mvc.perform(post("/user-profile/" + other.profileId() + "/discord/code")
                        .with(other.login()).with(csrf())).andReturn().getResponse().getContentAsString())
                .results().findFirst().orElseThrow().group(1).strip();
        signed(link("en", DISCORD_USER, otherCode)).andExpect(status().isOk())
                .andExpect(content().string(containsString("already linked to another DCIS profile")));
    }
}
