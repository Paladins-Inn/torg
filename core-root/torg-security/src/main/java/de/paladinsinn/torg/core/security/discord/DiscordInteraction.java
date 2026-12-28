/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.discord;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Optional;

/**
 * Incoming Discord interaction as sent to the interactions endpoint. Only the fields that the
 * commands of the applications use are mapped (ADR-038).
 *
 * @param id            interaction id
 * @param type          interaction type ({@link #PING}, {@link #APPLICATION_COMMAND}, ...)
 * @param token         continuation token for follow-up messages (valid for 15 minutes)
 * @param applicationId id of the Discord application
 * @param locale        language that the Discord user selected, for example {@code de} or {@code en-US}
 * @param guildId       guild id, absent in direct messages
 * @param member        guild member who invoked the interaction (guild only)
 * @param user          user who invoked the interaction (direct messages only)
 * @param data          command, autocomplete or modal data
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DiscordInteraction(
        String id,
        int type,
        String token,
        @JsonProperty("application_id") String applicationId,
        String locale,
        @JsonProperty("guild_id") String guildId,
        Member member,
        User user,
        Data data) {

    public static final int PING = 1;
    public static final int APPLICATION_COMMAND = 2;
    public static final int MESSAGE_COMPONENT = 3;
    public static final int APPLICATION_COMMAND_AUTOCOMPLETE = 4;
    public static final int MODAL_SUBMIT = 5;

    /** Option type of a sub-command. */
    private static final int SUB_COMMAND = 1;

    /**
     * Discord user.
     *
     * @param id       Discord user id
     * @param username Discord user name
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record User(String id, String username) {
    }

    /**
     * Guild member wrapping the invoking user.
     *
     * @param user the invoking user
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Member(User user) {
    }

    /**
     * Command, autocomplete or modal payload.
     *
     * @param name       command name
     * @param options    command options (sub-commands carry their own options)
     * @param customId   modal id for modal submissions
     * @param components modal action rows
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
            String name,
            List<Option> options,
            @JsonProperty("custom_id") String customId,
            List<ActionRow> components) {

        public Data {
            options = options == null ? List.of() : List.copyOf(options);
            components = components == null ? List.of() : List.copyOf(components);
        }
    }

    /**
     * Command option or sub-command.
     *
     * @param name    option name
     * @param type    option type
     * @param value   string value (absent for sub-commands)
     * @param focused whether the option is the one being autocompleted; Discord omits it unless it is true
     * @param options nested options of a sub-command
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Option(String name, int type, String value, Boolean focused, List<Option> options) {

        public Option {
            options = options == null ? List.of() : List.copyOf(options);
        }
    }

    /**
     * Modal action row.
     *
     * @param components the text inputs of the row
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ActionRow(List<Component> components) {

        public ActionRow {
            components = components == null ? List.of() : List.copyOf(components);
        }
    }

    /**
     * Modal text input with its submitted value.
     *
     * @param customId id of the text input
     * @param value    submitted value
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Component(@JsonProperty("custom_id") String customId, String value) {
    }

    /** Returns the invoking user, whether the interaction came from a guild or a direct message. */
    public Optional<User> invoker() {
        if (member != null && member.user() != null) {
            return Optional.of(member.user());
        }
        return Optional.ofNullable(user);
    }

    /** Returns {@code true} when the interaction was triggered in a guild channel. */
    public boolean inGuild() {
        return guildId != null && !guildId.isBlank();
    }

    /** Returns the first sub-command of the invoked command, if any. */
    public Optional<Option> subCommand() {
        return data == null ? Optional.empty()
                : data.options().stream().findFirst().filter(option -> option.type() == SUB_COMMAND);
    }

    /** Returns the value of a named option of the sub-command, or of the command if it has no sub-command. */
    public Optional<String> optionValue(final String name) {
        return options().stream()
                .filter(option -> name.equals(option.name()))
                .map(Option::value)
                .filter(value -> value != null && !value.isBlank())
                .findFirst();
    }

    /** Returns the option that is currently being autocompleted. */
    public Optional<Option> focusedOption() {
        return options().stream()
                .filter(option -> Boolean.TRUE.equals(option.focused()))
                .findFirst();
    }

    private List<Option> options() {
        if (data == null) {
            return List.of();
        }
        return subCommand().map(Option::options).orElse(data.options());
    }

    /** Returns the submitted value of a modal text input. */
    public Optional<String> modalValue(final String customId) {
        if (data == null) {
            return Optional.empty();
        }
        return data.components().stream()
                .flatMap(row -> row.components().stream())
                .filter(component -> customId.equals(component.customId()))
                .map(Component::value)
                .filter(value -> value != null && !value.isBlank())
                .findFirst();
    }
}
