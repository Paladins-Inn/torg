/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.Optional;

/**
 * Incoming Discord interaction as sent to the interactions endpoint. Only the fields that the adapter uses are mapped.
 *
 * @param type   the interaction type ({@link #PING} or {@link #APPLICATION_COMMAND}).
 * @param locale the language that the Discord user selected, for example {@code de} or {@code en-US}.
 * @param member the guild member who invoked the interaction (guild only).
 * @param user   the user who invoked the interaction (direct messages only).
 * @param data   the command and its options.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DiscordInteraction(int type, String locale, Member member, User user, Data data) {
    /** The check of Discord that the endpoint is alive. */
    public static final int PING = 1;
    /** A slash command. */
    public static final int APPLICATION_COMMAND = 2;

    /**
     * Discord user.
     *
     * @param id the Discord user id.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record User(String id) {
    }

    /**
     * Guild member wrapping the invoking user.
     *
     * @param user the invoking user.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Member(User user) {
    }

    /**
     * Command payload.
     *
     * @param name    the command name.
     * @param options the options of the command.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(String name, List<Option> options) {
        /** Makes the list of options immutable and never {@code null}. */
        public Data {
            options = options == null ? List.of() : List.copyOf(options);
        }
    }

    /**
     * Option of a command.
     *
     * @param name  the option name.
     * @param value the value of the option.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Option(String name, String value) {
    }

    /**
     * @return the invoking user, whether the interaction came from a guild or a direct message.
     */
    public Optional<User> invoker() {
        if (member != null && member.user() != null) {
            return Optional.of(member.user());
        }
        return Optional.ofNullable(user);
    }

    /**
     * @param name the name of the option.
     * @return the value of the option; empty if the option is missing or blank.
     */
    public Optional<String> optionValue(final String name) {
        if (data == null) {
            return Optional.empty();
        }
        return data.options().stream()
                .filter(option -> name.equals(option.name()))
                .map(Option::value)
                .filter(value -> value != null && !value.isBlank())
                .findFirst();
    }
}
