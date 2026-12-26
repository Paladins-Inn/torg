/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Outgoing Discord payloads of the interactions endpoint.
 */
public final class DiscordMessages {
    /** Message flag that shows a message only to the invoking user. */
    public static final int EPHEMERAL = 64;

    private DiscordMessages() {
    }

    /**
     * Response to an interaction request.
     *
     * @param type the response type ({@link #PONG} or {@link #MESSAGE}).
     * @param data the message that matches the type; {@code null} for {@link #PONG}.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record InteractionResponse(int type, Message data) {
        /** The answer to a {@link DiscordInteraction#PING}. */
        public static final int PONG = 1;
        /** An immediate message. */
        public static final int MESSAGE = 4;

        /**
         * @return the answer to a ping.
         */
        public static InteractionResponse pong() {
            return new InteractionResponse(PONG, null);
        }

        /**
         * @param content the text of the message.
         * @return a message that only the invoking user sees and that mentions nobody.
         */
        public static InteractionResponse ephemeral(final String content) {
            return new InteractionResponse(MESSAGE, new Message(content, EPHEMERAL, AllowedMentions.none()));
        }
    }

    /**
     * Message payload.
     *
     * @param content         the text of the message.
     * @param flags           the message flags, for example {@link #EPHEMERAL}.
     * @param allowedMentions the mention policy; an empty list renders mentions without a ping.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Message(String content, Integer flags, @JsonProperty("allowed_mentions") AllowedMentions allowedMentions) {
    }

    /**
     * Mention policy.
     *
     * @param parse the mention types that Discord resolves; empty for none.
     */
    public record AllowedMentions(List<String> parse) {
        /**
         * @return a policy without any mention.
         */
        public static AllowedMentions none() {
            return new AllowedMentions(List.of());
        }
    }
}
