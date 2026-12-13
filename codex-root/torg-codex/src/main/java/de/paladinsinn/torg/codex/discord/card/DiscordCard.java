/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.card;

import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Embed;

import java.util.List;

/**
 * A rendered catalog card for Discord.
 *
 * @param kind  what the card shows
 * @param front embeds of the front side (header and attribute groups, no prose); safe to post in guild channels
 * @param full  embeds of the full card (front side, prose and references); only for the requester
 */
public record DiscordCard(Kind kind, List<Embed> front, List<Embed> full) {

    public DiscordCard {
        front = List.copyOf(front);
        full = List.copyOf(full);
    }

    /** Kind of card. */
    public enum Kind {
        /** A readable entry. */
        ENTRY,
        /** The requester does not own a product of the entry. */
        TEASER,
        /** No entry with the requested name exists. */
        ABSENT
    }

    /** Creates a card that looks the same on both sides, used for teasers and missing entries. */
    public static DiscordCard single(final Kind kind, final Embed embed) {
        return new DiscordCard(kind, List.of(embed), List.of(embed));
    }
}
