/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

/** The output format a delivery channel needs; the templating has one renderer for each format. */
public enum OutputFormat {
    /** Email: plain text and HTML. */
    EMAIL,
    /** Discord: Discord Markdown in parts of at most 2000 characters. */
    DISCORD
}
