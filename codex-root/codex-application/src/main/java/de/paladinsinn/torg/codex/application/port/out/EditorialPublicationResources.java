/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Resolves exact stable publication identifiers to registered Keycloak resources. */
public interface EditorialPublicationResources {
    Map<String, String> registered(Set<String> codexIds);

    void register(UUID publicationId, String resourceId);

    /** The registered resource of a publication, if any. */
    Optional<String> resourceOf(UUID publicationId);

    /** Committed publications without a resource mapping, keyed by UUID with their Codex ID. */
    Map<UUID, String> unregistered();
}
