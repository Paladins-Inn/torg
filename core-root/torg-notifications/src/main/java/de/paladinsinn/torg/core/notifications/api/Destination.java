/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

/** A place a delivery channel can deliver to. Its {@code toString} hides personal data. */
public sealed interface Destination permits EmailDestination, DiscordUserDestination, DiscordChannelDestination {
}
