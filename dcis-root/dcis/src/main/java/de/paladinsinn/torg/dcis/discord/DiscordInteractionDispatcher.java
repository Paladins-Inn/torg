/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import de.paladinsinn.torg.core.security.application.port.in.DiscordIdTakenException;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.LinkCodeInvalidException;
import de.paladinsinn.torg.core.security.discord.DiscordCommands;
import de.paladinsinn.torg.core.security.discord.DiscordInteraction;
import de.paladinsinn.torg.core.security.discord.DiscordMessages.InteractionResponse;
import de.paladinsinn.torg.core.security.discord.DiscordRateLimiter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Map;

/**
 * Answers the interactions of Discord (ADR-038): the ping and the command <code>/link &lt;code&gt;</code>. The command
 * redeems the one-time code of a profile page with the link flow of torg-security, which stores the Discord id in the profile
 * and uses up the code (ADR-064). Every answer is private to the invoking user and in the language of that user.
 * Neither the code nor the Discord id is logged or part of a metric.
 */
@Slf4j
@RequiredArgsConstructor
public class DiscordInteractionDispatcher implements DiscordCommands {
    static final String METRIC = "dcis.discord.link";

    private final DiscordLink link;
    private final DiscordRateLimiter rateLimiter;
    private final DiscordReplies replies;
    private final MeterRegistry meters;

    /**
     * @param interaction the verified interaction.
     * @return the answer to Discord.
     */
    @Override
    public InteractionResponse dispatch(final DiscordInteraction interaction) {
        if (interaction.type() == DiscordInteraction.PING) {
            return InteractionResponse.pong();
        }
        if (interaction.type() != DiscordInteraction.APPLICATION_COMMAND || interaction.data() == null
                || !DiscordLinkCommand.COMMAND.equals(interaction.data().name())) {
            return answer(Outcome.UNKNOWN, interaction);
        }
        return answer(link(interaction), interaction);
    }

    @Override
    public List<Map<String, Object>> definitions() {
        return new DiscordLinkCommand(replies).definitions();
    }

    private Outcome link(final DiscordInteraction interaction) {
        String user = interaction.invoker().map(DiscordInteraction.User::id).orElse(null);
        String code = interaction.optionValue(DiscordLinkCommand.OPTION_CODE).orElse(null);
        if (user == null || code == null) {
            return Outcome.MISSING_CODE;
        }
        if (!rateLimiter.tryAcquire(user)) {
            return Outcome.RATE_LIMITED;
        }
        try {
            link.confirm(code.strip(), user);
        } catch (LinkCodeInvalidException invalid) {
            return Outcome.INVALID;
        } catch (DiscordIdTakenException taken) {
            return Outcome.TAKEN;
        } catch (RuntimeException failure) {
            log.atWarn().addKeyValue("event.action", "discord-link").addKeyValue("event.outcome", "failure")
                    .addKeyValue("exceptionClass", failure.getClass().getName()).log("Discord link failed");
            return Outcome.UNAVAILABLE;
        }
        return Outcome.LINKED;
    }

    private InteractionResponse answer(final Outcome outcome, final DiscordInteraction interaction) {
        // Domain outcomes, such as a wrong code, are INFO (logging policy); only a failure of the profiles is WARN.
        log.atInfo().addKeyValue("event.action", "discord-link").addKeyValue("event.outcome", outcome.slug())
                .log("Discord interaction answered");
        meters.counter(METRIC, "outcome", outcome.slug()).increment();
        return InteractionResponse.ephemeral(replies.message(outcome.key(), interaction.locale()));
    }

    /** The outcome of an interaction; it names the reply and tags the metric. */
    enum Outcome {
        LINKED("linked"),
        INVALID("invalid"),
        TAKEN("taken"),
        UNAVAILABLE("unavailable"),
        RATE_LIMITED("rate-limited"),
        MISSING_CODE("missing-code"),
        UNKNOWN("unknown");

        private final String slug;

        Outcome(final String slug) {
            this.slug = slug;
        }

        String slug() {
            return slug;
        }

        String key() {
            return "discord.reply." + slug;
        }
    }
}
