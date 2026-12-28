/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.discord;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Outgoing Discord payloads (ADR-038): interaction responses, messages, embeds, autocomplete choices, and modals.
 */
public final class DiscordMessages {

    /** Message flag that shows a message only to the invoking user. */
    public static final int EPHEMERAL = 64;

    private DiscordMessages() {
    }

    /**
     * Response to an interaction request.
     *
     * @param type response type ({@link #PONG_TYPE}, {@link #MESSAGE_TYPE}, ...)
     * @param data payload matching the type, {@code null} for {@link #PONG_TYPE}
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record InteractionResponse(int type, Object data) {

        public static final int PONG_TYPE = 1;
        public static final int MESSAGE_TYPE = 4;
        public static final int DEFERRED_MESSAGE = 5;
        public static final int AUTOCOMPLETE_RESULT = 8;
        public static final int MODAL_TYPE = 9;

        public static InteractionResponse pong() {
            return new InteractionResponse(PONG_TYPE, null);
        }

        public static InteractionResponse message(final Message message) {
            return new InteractionResponse(MESSAGE_TYPE, message);
        }

        /** An immediate message that only the invoking user sees and that mentions nobody. */
        public static InteractionResponse ephemeral(final String content) {
            return message(Message.text(content, true));
        }

        public static InteractionResponse deferred(final boolean ephemeral) {
            return new InteractionResponse(DEFERRED_MESSAGE, new Message(null, null, ephemeral ? EPHEMERAL : null, null));
        }

        public static InteractionResponse autocomplete(final List<Choice> choices) {
            return new InteractionResponse(AUTOCOMPLETE_RESULT, new Autocomplete(choices));
        }

        public static InteractionResponse modal(final Modal modal) {
            return new InteractionResponse(MODAL_TYPE, modal);
        }
    }

    /**
     * Message payload for responses, follow-ups and edits.
     *
     * @param content         plain text content
     * @param embeds          embeds (cards)
     * @param flags           message flags, e.g. {@link #EPHEMERAL}
     * @param allowedMentions mention policy; an empty parse list renders mentions without pinging anyone
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Message(
            String content,
            List<Embed> embeds,
            Integer flags,
            @JsonProperty("allowed_mentions") AllowedMentions allowedMentions) {

        public static Message text(final String content, final boolean ephemeral) {
            return new Message(content, null, ephemeral ? EPHEMERAL : null, AllowedMentions.none());
        }

        public static Message embeds(final String content, final List<Embed> embeds, final boolean ephemeral) {
            return new Message(content, List.copyOf(embeds), ephemeral ? EPHEMERAL : null, AllowedMentions.none());
        }

        /** Returns {@code true} when the message is only visible to the invoking user. */
        public boolean ephemeral() {
            return flags != null && (flags & EPHEMERAL) != 0;
        }
    }

    /**
     * Mention policy.
     *
     * @param parse the mention types that Discord resolves; empty for none
     */
    public record AllowedMentions(List<String> parse) {

        public static AllowedMentions none() {
            return new AllowedMentions(List.of());
        }
    }

    /**
     * Discord embed.
     *
     * @param title       title (at most 256 characters)
     * @param url         link of the title
     * @param description description (at most 4096 characters)
     * @param color       side colour
     * @param fields      fields (at most 25)
     * @param footer      footer
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Embed(String title, String url, String description, Integer color, List<Field> fields,
                        Footer footer) {

        public Embed {
            fields = fields == null || fields.isEmpty() ? null : List.copyOf(fields);
        }

        /** Number of characters Discord counts against the 6000 character limit of a message. */
        public int characterCount() {
            int count = length(title) + length(description);
            if (fields != null) {
                for (Field field : fields) {
                    count += length(field.name()) + length(field.value());
                }
            }
            if (footer != null) {
                count += length(footer.text());
            }
            return count;
        }

        private static int length(final String value) {
            return value == null ? 0 : value.length();
        }
    }

    /**
     * Embed field.
     *
     * @param name   field name
     * @param value  field value
     * @param inline whether the field is shown next to other inline fields
     */
    public record Field(String name, String value, boolean inline) {
    }

    /**
     * Embed footer.
     *
     * @param text footer text
     */
    public record Footer(String text) {
    }

    /**
     * Autocomplete result.
     *
     * @param choices the suggested choices
     */
    public record Autocomplete(List<Choice> choices) {

        public Autocomplete {
            choices = List.copyOf(choices);
        }
    }

    /**
     * Autocomplete or option choice.
     *
     * @param name  the name shown to the user
     * @param value the value sent back to the application
     */
    public record Choice(String name, String value) {
    }

    /**
     * Modal with text inputs.
     *
     * @param customId   modal id echoed in the submission
     * @param title      modal title
     * @param components action rows with one text input each
     */
    public record Modal(@JsonProperty("custom_id") String customId, String title, List<ModalRow> components) {

        public Modal {
            components = List.copyOf(components);
        }
    }

    /**
     * Action row of a modal.
     *
     * @param type       Discord component type of the row (1 = action row)
     * @param components the text inputs of the row
     */
    public record ModalRow(int type, List<TextInput> components) {

        public static ModalRow of(final TextInput input) {
            return new ModalRow(1, List.of(input));
        }
    }

    /**
     * Single-line text input of a modal.
     *
     * @param type        component type (always 4)
     * @param customId    id of the input in the submission
     * @param label       label shown above the input
     * @param style       1 = short, 2 = paragraph
     * @param minLength   minimal length
     * @param maxLength   maximal length
     * @param required    whether the input is required
     * @param placeholder placeholder text
     */
    public record TextInput(
            int type,
            @JsonProperty("custom_id") String customId,
            String label,
            int style,
            @JsonProperty("min_length") int minLength,
            @JsonProperty("max_length") int maxLength,
            boolean required,
            String placeholder) {

        /** Discord component type of a text input. */
        static final int TEXT_INPUT_TYPE = 4;

        public static TextInput shortText(final String customId, final String label, final String placeholder,
                                          final int minLength, final int maxLength) {
            return new TextInput(TEXT_INPUT_TYPE, customId, label, 1, minLength, maxLength, true, placeholder);
        }
    }
}
