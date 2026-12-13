/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.CatalogPublicationReference;
import de.paladinsinn.torg.codex.application.port.in.CatalogReference;
import de.paladinsinn.torg.codex.application.port.out.CatalogAccessObserver;
import de.paladinsinn.torg.codex.application.port.out.CatalogEntryReference;
import de.paladinsinn.torg.codex.application.port.out.CatalogReferencePersistencePort;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogReferenceQueryServiceTest {

    private final CatalogEntryReference aysle = new CatalogEntryReference(UUID.randomUUID(), "Aysle", Set.of("sourcebook-aysle"));
    private final CatalogEntryReference orphan = new CatalogEntryReference(UUID.randomUUID(), "Orphan", Set.of());
    private final CatalogReference publication = new CatalogReference(UUID.randomUUID(), "Aysle Sourcebook");
    private final List<String> reports = new ArrayList<>();
    private final CatalogAccessObserver observer = (area, id, name) -> reports.add(area.tag() + ":" + id + ":" + name);

    private final CatalogReferenceQueryService service = new CatalogReferenceQueryService(new CatalogReferencePersistencePort() {
        private final Map<String, CatalogEntryReference> cosms = Map.of("aysle", aysle, "orphan", orphan);

        @Override
        public Optional<CatalogEntryReference> findCosmBySlug(String slug) {
            return Optional.ofNullable(cosms.get(slug));
        }

        @Override
        public Optional<CatalogReference> findPublicationByCodexId(String codexId) {
            return "sourcebook-aysle".equals(codexId) ? Optional.of(publication) : Optional.empty();
        }

        @Override
        public List<CatalogPublicationReference> findPublicationsByProductId(int productId) {
            return List.of(new CatalogPublicationReference(publication.id(), publication.name(), "sourcebook-aysle"));
        }

        @Override
        public List<CatalogPublicationReference> findPublicationsByProductIds(Set<Integer> productIds) {
            return List.of(new CatalogPublicationReference(publication.id(), publication.name(), "sourcebook-aysle"));
        }
    }, observer, new CatalogAccessPolicy());

    @Test
    void assignedCosmResolvesToIdAndNameRegardlessOfOwnership() {
        assertThat(service.findCosmBySlug("aysle")).contains(new CatalogReference(aysle.id(), "Aysle"));
        assertThat(reports).isEmpty();
    }

    @Test
    void unassignedCosmIsHiddenAndReported() {
        assertThat(service.findCosmBySlug("orphan")).isEmpty();
        assertThat(reports).containsExactly(EntityType.COSM.tag() + ":" + orphan.id() + ":Orphan");
    }

    @Test
    void unknownCosmIsEmptyWithoutReport() {
        assertThat(service.findCosmBySlug("nowhere")).isEmpty();
        assertThat(reports).isEmpty();
    }

    @Test
    void publicationLookupsAreUnchanged() {
        assertThat(service.findPublicationByCodexId("sourcebook-aysle")).contains(publication);
        assertThat(service.findPublicationByCodexId("unknown")).isEmpty();
        assertThat(service.findPublicationsByProductId(42)).extracting(CatalogPublicationReference::codexId)
                .containsExactly("sourcebook-aysle");
    }

    @Test
    void entryReferenceIsAProductBoundCosm() {
        assertThat(aysle.entityType()).isEqualTo(EntityType.COSM);
    }

    @Test
    void bulkPublicationLookupAndEmptyLibrary() {
        assertThat(service.findPublicationsByProductIds(Set.of(1, 2)))
                .extracting(CatalogPublicationReference::codexId).containsExactly("sourcebook-aysle");
        assertThat(service.findPublicationsByProductIds(Set.of())).isEmpty();
    }
}
