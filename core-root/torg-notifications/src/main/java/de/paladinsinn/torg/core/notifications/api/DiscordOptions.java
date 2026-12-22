/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.util.Set;

/**
 * Discord features of a notification.
 *
 * @param embed          sends the message as an embed, with the subject as its title
 * @param linkPreviews   lets Discord show link previews; without it the message sets {@code SUPPRESS_EMBEDS}
 * @param mentionUserIds the only Discord users a message MAY ping; {@code @everyone}, {@code @here}, and roles never
 */
public record DiscordOptions(boolean embed, boolean linkPreviews, Set<String> mentionUserIds)
        implements ChannelOptions {
    public DiscordOptions {
        mentionUserIds = mentionUserIds == null ? Set.of() : Set.copyOf(mentionUserIds);
        mentionUserIds.forEach(id -> Texts.requireSnowflake(id, "mentionUserIds"));
    }
}
