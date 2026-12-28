/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import de.paladinsinn.torg.core.security.application.port.in.DiscordIdTakenException;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.LinkCodeInvalidException;
import de.paladinsinn.torg.core.security.discord.DiscordInteraction;
import de.paladinsinn.torg.core.security.discord.DiscordMessages;
import de.paladinsinn.torg.core.security.discord.DiscordMessages.InteractionResponse;
import de.paladinsinn.torg.core.security.discord.DiscordMessages.Message;
import de.paladinsinn.torg.core.security.discord.DiscordRateLimiter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The command {@code /link <code>} (ADR-038, ADR-064): it redeems the code with the Discord id of the invoker, answers
 * privately in the language of the user, and never puts the code or the Discord id into a log line or a metric.
 */
@ExtendWith(OutputCaptureExtension.class)
class DiscordInteractionDispatcherTest {
    private static final String USER = "710000000000000001";
    private static final String CODE = "SECRET-CODE-123";

    private final DiscordLink link = mock(DiscordLink.class);
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final DiscordInteractionDispatcher dispatcher = new DiscordInteractionDispatcher(link,
            new DiscordRateLimiter(2, Clock.systemUTC()), DiscordReplies.fromBundle(), meters);

    private static DiscordInteraction command(final String locale, final String user, final String code) {
        List<DiscordInteraction.Option> options = code == null ? List.of()
                : List.of(new DiscordInteraction.Option("code", 3, code, null, null));
        return interaction(DiscordInteraction.APPLICATION_COMMAND, locale,
                user == null ? null : new DiscordInteraction.User(user, "someone"), data("link", options));
    }

    private static DiscordInteraction interaction(final int type, final String locale,
                                                  final DiscordInteraction.User user,
                                                  final DiscordInteraction.Data data) {
        return new DiscordInteraction("1", type, "token", "app", locale, null, null, user, data);
    }

    private static DiscordInteraction.Data data(final String command, final List<DiscordInteraction.Option> options) {
        return new DiscordInteraction.Data(command, options, null, null);
    }

    private static Message message(final InteractionResponse response) {
        return (Message) response.data();
    }

    private double count(final String outcome) {
        return meters.counter(DiscordInteractionDispatcher.METRIC, "outcome", outcome).count();
    }

    @Test
    void answersAPingWithAPong() {
        InteractionResponse response = dispatcher.dispatch(
                interaction(DiscordInteraction.PING, null, null, null));

        assertThat(response.type()).isEqualTo(InteractionResponse.PONG_TYPE);
        assertThat(response.data()).isNull();
    }

    @Test
    void linksTheAccountWithTheCodeAndAnswersPrivately(final CapturedOutput output) {
        when(link.confirm(CODE, USER)).thenReturn(UUID.randomUUID());

        InteractionResponse response = dispatcher.dispatch(command("de", USER, " " + CODE + " "));

        verify(link).confirm(CODE, USER);
        assertThat(response.type()).isEqualTo(InteractionResponse.MESSAGE_TYPE);
        assertThat(message(response).content()).contains("Dein Discord-Konto ist jetzt mit deinem DCIS-Profil");
        assertThat(message(response).flags()).isEqualTo(DiscordMessages.EPHEMERAL);
        assertThat(count("linked")).isEqualTo(1);
        assertThat(output.getAll()).doesNotContain(CODE).doesNotContain(USER);
    }

    @Test
    void anUnknownOrUsedCodeLinksNothing() {
        when(link.confirm(anyString(), anyString())).thenThrow(new LinkCodeInvalidException());

        InteractionResponse response = dispatcher.dispatch(command("en-GB", USER, CODE));

        assertThat(message(response).content()).contains("unknown or expired");
        assertThat(count("invalid")).isEqualTo(1);
    }

    @Test
    void aDiscordAccountOfAnotherProfileIsRefused() {
        when(link.confirm(anyString(), anyString())).thenThrow(new DiscordIdTakenException());

        InteractionResponse response = dispatcher.dispatch(command("fr", USER, CODE));

        assertThat(message(response).content()).contains("déjà relié à un autre profil");
        assertThat(count("taken")).isEqualTo(1);
    }

    @Test
    void aFailureOfTheProfilesIsReportedAsUnavailableWithoutTheCode(final CapturedOutput output) {
        when(link.confirm(anyString(), anyString())).thenThrow(new IllegalStateException(CODE));

        InteractionResponse response = dispatcher.dispatch(command("es", USER, CODE));

        assertThat(message(response).content()).contains("problema técnico");
        assertThat(count("unavailable")).isEqualTo(1);
        assertThat(output.getAll()).contains("Discord link failed").doesNotContain(CODE);
    }

    @Test
    void aMissingCodeOrUserNeedsNoLookup() {
        assertThat(message(dispatcher.dispatch(command("en", USER, null))).content()).contains("`/link <code>`");
        assertThat(message(dispatcher.dispatch(command("en", null, CODE))).content()).contains("`/link <code>`");

        verify(link, never()).confirm(anyString(), anyString());
        assertThat(count("missing-code")).isEqualTo(2);
    }

    @Test
    void theOnlyDefinedCommandIsLink() {
        assertThat(dispatcher.definitions()).singleElement()
                .satisfies(command -> assertThat(command).containsEntry("name", "link"));
    }

    @Test
    void limitsTheCommandsOfAUser() {
        when(link.confirm(anyString(), anyString())).thenThrow(new LinkCodeInvalidException());
        dispatcher.dispatch(command("en", USER, "ONE"));
        dispatcher.dispatch(command("en", USER, "TWO"));

        InteractionResponse third = dispatcher.dispatch(command("en", USER, "THREE"));

        assertThat(message(third).content()).contains("too many commands");
        assertThat(count("rate-limited")).isEqualTo(1);
        verify(link, never()).confirm("THREE", USER);
    }

    @Test
    void otherCommandsAndOtherInteractionTypesAreUnknown() {
        DiscordInteraction other = interaction(DiscordInteraction.APPLICATION_COMMAND, "en", null,
                data("codex", List.of()));
        DiscordInteraction modal = interaction(5, "en", null, null);
        DiscordInteraction noData = interaction(DiscordInteraction.APPLICATION_COMMAND, "en", null, null);

        assertThat(message(dispatcher.dispatch(other)).content()).contains("not known");
        assertThat(message(dispatcher.dispatch(modal)).content()).contains("not known");
        assertThat(message(dispatcher.dispatch(noData)).content()).contains("not known");
        assertThat(count("unknown")).isEqualTo(3);
    }
}
