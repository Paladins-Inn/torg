/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

/** Optional extension of the API for one delivery channel; the other delivery channels ignore it. */
public sealed interface ChannelOptions permits MailOptions, DiscordOptions {
}
