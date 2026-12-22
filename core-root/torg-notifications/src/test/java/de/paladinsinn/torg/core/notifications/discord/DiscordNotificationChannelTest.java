/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.discord;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import de.paladinsinn.torg.core.notifications.api.BodyType;
import de.paladinsinn.torg.core.notifications.api.Delivered;
import de.paladinsinn.torg.core.notifications.api.DiscordChannelDestination;
import de.paladinsinn.torg.core.notifications.api.DiscordOptions;
import de.paladinsinn.torg.core.notifications.api.DiscordUserDestination;
import de.paladinsinn.torg.core.notifications.api.EmailDestination;
import de.paladinsinn.torg.core.notifications.api.MailOptions;
import de.paladinsinn.torg.core.notifications.api.OutputFormat;
import de.paladinsinn.torg.core.notifications.api.Rejected;
import de.paladinsinn.torg.core.notifications.api.RenderedBody;
import de.paladinsinn.torg.core.notifications.api.RenderedNotification;
import de.paladinsinn.torg.core.notifications.api.RetryLater;
import de.paladinsinn.torg.core.notifications.api.SenderProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Discord delivery channel against WireMock with the file-based mappings in {@code mappings/discord} (ADR-012).
 * All ids and the token are synthetic.
 */
@WireMockTest
class DiscordNotificationChannelTest {
    static final String TOKEN = "synthetic-test-token";
    static final SenderProfile SENDER = new SenderProfile("faction-a", "Faction A", null, null, "#336699", null,
            "200000000000000002", Map.of("welcome", "300000000000000003", "limited", "300000000000000004",
            "unauthorised", "300000000000000006", "broken", "300000000000000007", "header-only", "300000000000000010"),
            List.of("400000000000000004"),
            Duration.ofHours(1));
    private static final DiscordUserDestination DM = new DiscordUserDestination("100000000000000001");

    private DiscordNotificationChannel channel;

    static DiscordClient client(String baseUrl) {
        return new DiscordClient(DiscordClient.restClient(RestClient.builder(), baseUrl + "/api/v10", TOKEN,
                Duration.ofSeconds(2)));
    }

    @BeforeEach
    void setUp(WireMockRuntimeInfo wireMock) {
        channel = new DiscordNotificationChannel(client(wireMock.getHttpBaseUrl()));
    }

    private static RenderedNotification discord(String... parts) {
        var bodies = new java.util.ArrayList<RenderedBody>();
        for (var part : parts) {
            bodies.add(new RenderedBody(BodyType.DISCORD_MARKDOWN, part));
        }
        bodies.add(new RenderedBody(BodyType.DISCORD_EMBED, "Embed \\@everyone"));
        return new RenderedNotification(OutputFormat.DISCORD, Locale.UK, "Subject\nline", bodies);
    }

    private static DiscordChannelDestination channel(String id) {
        return new DiscordChannelDestination("200000000000000002", id);
    }

    @Test
    void describesItself() {
        assertThat(channel.name()).isEqualTo("discord");
        assertThat(channel.format()).isEqualTo(OutputFormat.DISCORD);
        assertThat(channel.accepts(DM)).isTrue();
        assertThat(channel.accepts(channel("300000000000000003"))).isTrue();
        assertThat(channel.accepts(EmailDestination.of("operative@example.org"))).isFalse();
    }

    @Test
    void sendsADirectMessageWithoutMentionsAndWithoutLinkPreviews() {
        var result = channel.deliver(discord("Hello \\@everyone \\<\\@123\\>"), DM, SENDER,
                List.of(new MailOptions(Optional.empty(), List.of())));

        assertThat(result).isEqualTo(new Delivered());
        verify(postRequestedFor(urlEqualTo("/api/v10/users/@me/channels"))
                .withHeader(HttpHeaders.AUTHORIZATION, equalTo("Bot " + TOKEN))
                .withHeader(HttpHeaders.USER_AGENT, equalTo(DiscordClient.USER_AGENT))
                .withRequestBody(equalToJson("{\"recipient_id\":\"100000000000000001\"}")));
        verify(postRequestedFor(urlEqualTo("/api/v10/channels/500000000000000005/messages"))
                .withRequestBody(equalToJson("{\"allowed_mentions\":{\"parse\":[],\"users\":[]},\"flags\":4,"
                        + "\"content\":\"Hello \\\\@everyone \\\\<\\\\@123\\\\>\"}")));
    }

    @Test
    void sendsEveryPartToADiscordChannelOfTheTenant() {
        var result = channel.deliver(discord("one", "two"), channel("300000000000000003"), SENDER,
                List.of(new DiscordOptions(false, true, null)));

        assertThat(result).isEqualTo(new Delivered());
        verify(2, postRequestedFor(urlEqualTo("/api/v10/channels/300000000000000003/messages"))
                .withRequestBody(matchingJsonPath("$.allowed_mentions.parse", equalToJson("[]")))
                .withRequestBody(matchingJsonPath("$[?(!@.flags)]")));
    }

    @Test
    void sendsAnEmbedThatPingsOnlyTheAllowedUsers() {
        var options = new DiscordOptions(true, false, Set.of("100000000000000002", "100000000000000001"));
        channel.deliver(discord("ignored"), channel("300000000000000003"), SENDER, List.of(options));

        verify(postRequestedFor(urlEqualTo("/api/v10/channels/300000000000000003/messages"))
                .withRequestBody(equalToJson("{\"allowed_mentions\":{\"parse\":[],\"users\":[\"100000000000000001\","
                        + "\"100000000000000002\"]},\"content\":\"<@100000000000000001> <@100000000000000002>\","
                        + "\"embeds\":[{\"title\":\"Subject line\",\"description\":\"Embed \\\\@everyone\","
                        + "\"color\":3368601}]}")));
    }

    @Test
    void onlyChannelsOfTheTenantsServerAreAllowed() {
        var foreign = new DiscordChannelDestination("200000000000000099", "300000000000000003");
        var withoutGuild = new SenderProfile("faction-b", "Faction B", null, null, null, null, null, null, null, null);

        assertThat(channel.deliver(discord("x"), foreign, SENDER, List.of()))
                .isEqualTo(new Rejected("discord-foreign-guild"));
        assertThat(channel.deliver(discord("x"), channel("300000000000000099"), SENDER, List.of()))
                .isEqualTo(new Rejected("discord-unknown-channel"));
        verify(0, postRequestedFor(urlEqualTo("/api/v10/channels/300000000000000099/messages")));
        assertThat(channel.deliver(discord("x"), channel("300000000000000003"), withoutGuild, List.of()))
                .isEqualTo(new Rejected("discord-foreign-guild"));
    }

    @Test
    void aUserWhoCannotGetDirectMessagesIsAPermanentFailure() {
        assertThat(channel.deliver(discord("x"), new DiscordUserDestination("100000000000000009"), SENDER, List.of()))
                .isEqualTo(new Rejected("discord-50007"));
        assertThat(channel.deliver(discord("x"), new DiscordUserDestination("100000000000000007"), SENDER, List.of()))
                .isEqualTo(new Rejected("discord-50035"));
        assertThat(channel.deliver(discord("x"), new DiscordUserDestination("100000000000000008"), SENDER, List.of()))
                .isEqualTo(new Rejected("discord-invalid-response"));
    }

    @Test
    void rateLimitsWaitForTheirRetryAfter() {
        assertThat(channel.deliver(discord("x"), channel("300000000000000004"), SENDER, List.of()))
                .isEqualTo(new RetryLater(Duration.ofMillis(1500), "discord-429"));
        assertThat(channel.deliver(discord("x"), channel("300000000000000010"), SENDER, List.of()))
                .isEqualTo(new RetryLater(Duration.ofSeconds(3), "discord-429"));
    }

    @Test
    void serverErrorsAndAnUnreachableApiAreRetried() throws IOException {
        assertThat(channel.deliver(discord("x"), channel("300000000000000007"), SENDER, List.of()))
                .isEqualTo(new RetryLater(Duration.ZERO, "discord-5xx"));
        int port;
        try (var socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        var unreachable = new DiscordNotificationChannel(client("http://localhost:" + port));
        assertThat(unreachable.deliver(discord("x"), DM, SENDER, List.of()))
                .isEqualTo(new RetryLater(Duration.ZERO, "discord-unreachable"));
    }

    @Test
    void anInvalidTokenStopsTheChannel() {
        assertThat(channel.deliver(discord("x"), channel("300000000000000006"), SENDER, List.of()))
                .isEqualTo(new Rejected("discord-401"));
        assertThat(channel.stopped()).isTrue();
        assertThat(channel.deliver(discord("x"), channel("300000000000000003"), SENDER, List.of()))
                .isEqualTo(new Rejected("discord-stopped"));
    }

    @Test
    void anErrorWithoutCodeIsNamedByItsStatus() {
        assertThat(channel.classify(new DiscordResponse(404, null, Duration.ZERO))).isEqualTo(new Rejected("discord-404"));
    }

    @Test
    void mentionsGoInFrontOfTheFirstPartOrIntoAMessageOfTheirOwn() {
        var options = new DiscordOptions(false, false, Set.of("100000000000000001"));
        var mention = "<@100000000000000001>";

        assertThat(channel.messages(discord("short"), SENDER, options)).extracting(message -> message.get("content"))
                .containsExactly(mention + "\nshort");
        var full = "x".repeat(1990);
        assertThat(channel.messages(discord(full), SENDER, options)).extracting(message -> message.get("content"))
                .containsExactly(mention, full);
        assertThat(channel.messages(discord(), SENDER, options)).extracting(message -> message.get("content"))
                .containsExactly(mention);
    }

    @Test
    void aTooLongEmbedFallsBackToParts() {
        var long4097 = new RenderedNotification(OutputFormat.DISCORD, Locale.UK, "S", List.of(
                new RenderedBody(BodyType.DISCORD_MARKDOWN, "part"),
                new RenderedBody(BodyType.DISCORD_EMBED, "e".repeat(4097))));
        var noEmbed = new RenderedNotification(OutputFormat.DISCORD, Locale.UK, "S", List.of(
                new RenderedBody(BodyType.DISCORD_MARKDOWN, "part")));
        var embed = new DiscordOptions(true, false, null);

        assertThat(channel.messages(long4097, SENDER, embed)).extracting(message -> message.get("content"))
                .containsExactly("part");
        assertThat(channel.messages(noEmbed, SENDER, embed)).singleElement()
                .satisfies(message -> assertThat(message).containsKey("embeds").doesNotContainKey("content"));
    }

    @Test
    void retryAfterComesFromTheBodyOrTheHeaderOrTheDefault() {
        var headers = new HttpHeaders();
        assertThat(DiscordClient.retryAfter(Map.of("retry_after", 0.25), headers)).isEqualTo(Duration.ofMillis(250));
        assertThat(DiscordClient.retryAfter(null, headers)).isEqualTo(DiscordClient.DEFAULT_RETRY_AFTER);
        headers.set(HttpHeaders.RETRY_AFTER, "soon");
        assertThat(DiscordClient.retryAfter(Map.of(), headers)).isEqualTo(DiscordClient.DEFAULT_RETRY_AFTER);
        headers.set(HttpHeaders.RETRY_AFTER, "-5");
        assertThat(DiscordClient.retryAfter(Map.of(), headers)).isEqualTo(Duration.ZERO);
    }
}
