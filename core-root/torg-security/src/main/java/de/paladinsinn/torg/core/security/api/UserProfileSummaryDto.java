/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

import java.util.List;
import java.util.UUID;

/**
 * A user profile in the list of the REST API (ADR-064): the lean view that every caller of the list sees.
 *
 * @param id       the id.
 * @param userName the user name of the login.
 * @param name     the name.
 * @param roles    the roles of the role catalogue, sorted.
 * @param status   {@code active}, {@code locked}, or {@code closed}.
 */
public record UserProfileSummaryDto(UUID id, String userName, String name, List<String> roles, String status) {
}
