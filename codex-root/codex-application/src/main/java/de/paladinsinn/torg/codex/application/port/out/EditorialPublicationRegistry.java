/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import java.util.UUID;

/**
 * Registers committed publications as protected resources at the identity provider and records the resource
 * mapping. Registration never assigns roles, editorial grants or reader ownership; until a mapping and the
 * corresponding grants exist, scoped editors stay denied for the publication.
 */
public interface EditorialPublicationRegistry {

    /** Registry of contexts without an identity provider: nothing is registered, so scoped access stays denied. */
    EditorialPublicationRegistry NONE = new EditorialPublicationRegistry() {
        @Override
        public boolean register(UUID publicationId, String codexId) {
            return false;
        }

        @Override
        public int reconcile() {
            return 0;
        }
    };

    /**
     * Registers the committed publication if it has no resource mapping yet. Retry-safe and idempotent: an
     * existing mapping or an already registered resource is reused. Failures are reported, never thrown.
     *
     * @param publicationId the publication UUID
     * @param codexId the publication's immutable Codex ID
     * @return whether the publication has a resource mapping afterwards
     */
    boolean register(UUID publicationId, String codexId);

    /**
     * Registers every committed publication that still lacks a resource mapping.
     *
     * @return the number of mappings added
     */
    int reconcile();
}
