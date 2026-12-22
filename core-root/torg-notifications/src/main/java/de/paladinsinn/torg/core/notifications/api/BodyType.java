/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

/** The type of one rendered body of a notification. */
public enum BodyType {
    /** Plain text of an email. */
    PLAIN_TEXT,
    /** Sanitised HTML of an email in the HTML frame. */
    HTML,
    /** One part of a Discord message of at most 2000 characters; a message can have several parts. */
    DISCORD_MARKDOWN,
    /** The Discord Markdown without the subject heading, in one piece, for the description of an embed. */
    DISCORD_EMBED
}
