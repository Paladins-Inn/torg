/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.repository;

import de.paladinsinn.torg.codex.data.model.EditorialPublicationResource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface EditorialPublicationResourceRepository extends JpaRepository<EditorialPublicationResource, UUID> {
    interface Mapping {
        String getCodexId();
        String getResourceId();
    }

    /** A committed publication without resource mapping. */
    interface Publication {
        UUID getId();

        String getCodexId();
    }

    @Query("""
            select p.id as id, p.codexId as codexId from Publication p
            where not exists (select r from EditorialPublicationResource r where r.publication = p)
            """)
    List<Publication> unregistered();

    @Query("""
            select r.publication.codexId as codexId, r.resourceId as resourceId
            from EditorialPublicationResource r where r.publication.codexId in :ids
            """)
    List<Mapping> registered(Set<String> ids);
}
