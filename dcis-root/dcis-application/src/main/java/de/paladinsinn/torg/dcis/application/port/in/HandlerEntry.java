/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * A handler as the page of the handler blocks of a briefing shows it (ADR-056): a blocked handler, or a handler whom
 * the caller may block. The name is set only if the caller may see the user profile, so the page never reveals a
 * profile that the caller may not see; the operatives of the handler in the team of the briefing are visible to the
 * caller anyway.
 *
 * @param id         the id of the user profile of the handler.
 * @param name       the name of the profile; {@code null} if the caller may not see the profile.
 * @param operatives the names of the operatives of the handler with a registration for the briefing, sorted.
 * @author klenkes74
 * @since 5.0.1
 */
public record HandlerEntry(UUID id, String name, List<String> operatives) {
    /**
     * Validates the entry and copies the operatives.
     *
     * @param id         the id of the handler.
     * @param name       the name of the handler, may be {@code null}.
     * @param operatives the names of the operatives of the handler.
     */
    public HandlerEntry {
        Objects.requireNonNull(id, "id");
        operatives = List.copyOf(operatives);
    }
}
