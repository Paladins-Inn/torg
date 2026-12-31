/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp.dto;

import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * The fields of a user profile that its owner or a manager writes (ADR-064); the fields of the REST API, all optional
 * in the schema of the tool.
 *
 * @param name                         the name.
 * @param publiclyVisible              whether everyone sees the profile.
 * @param timeZone                     the IANA time zone.
 * @param attributes                   the extension fields of the application.
 * @param preferredNotificationChannel the preferred channel of the notifications, for example {@code email}.
 */
public record ProfileMcpWriteDto(@Nullable String name, @Nullable Boolean publiclyVisible, @Nullable String timeZone,
                                 @Nullable Map<String, String> attributes,
                                 @Nullable String preferredNotificationChannel) {
}
