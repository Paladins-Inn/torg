/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.data.CodexDataPersistenceTestSupport;
import de.paladinsinn.torg.codex.data.model.Publication;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests of {@link JpaEditorialPublicationResourceAdapter} against PostgreSQL: the mapping of publications
 * to their resource identifiers. Every test runs in a transaction of its own that is rolled back afterwards. The
 * rejection of invalid or conflicting registrations is covered by {@link JpaEditorialPublicationResourceAdapterTest}.
 */
@Transactional
class JpaEditorialPublicationResourceAdapterIT extends CodexDataPersistenceTestSupport {

    @Autowired
    private JpaEditorialPublicationResourceAdapter adapter;

    @PersistenceContext
    private EntityManager entities;

    @Test
    void noCodexIdsHaveNoRegistrations() {
        assertThat(adapter.registered(Set.of())).isEmpty();
    }

    @Test
    void registeredResourceIsFoundByPublicationAndCodexId() {
        Publication publication = storedPublication();
        String resource = resourceId();

        adapter.register(publication.getId(), resource);

        assertThat(adapter.resourceOf(publication.getId())).contains(resource);
        assertThat(adapter.registered(Set.of(publication.getCodexId(), "syn-pub-unknown-" + unique())))
                .isEqualTo(Map.of(publication.getCodexId(), resource));
    }

    @Test
    void repeatedRegistrationWithTheSameResourceChangesNothing() {
        Publication publication = storedPublication();
        String resource = resourceId();
        adapter.register(publication.getId(), resource);

        adapter.register(publication.getId(), resource);

        assertThat(adapter.resourceOf(publication.getId())).contains(resource);
    }

    /**
     * The Spring bean hands the rejections of the port to its caller unchanged. A {@code @Repository} would translate
     * them into {@code InvalidDataAccessApiUsageException}, which {@code KeycloakEditorialPublicationRegistry} does not
     * catch, so a single bad registration would abort the whole reconciliation.
     */
    @Test
    void rejectionsReachTheCallerAsThePortDeclaresThem() {
        Publication publication = storedPublication();
        adapter.register(publication.getId(), resourceId());

        assertThatThrownBy(() -> adapter.register(publication.getId(), " "))
                .isExactlyInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.register(publication.getId(), resourceId()))
                .isExactlyInstanceOf(IllegalStateException.class);
    }

    @Test
    void unknownPublicationHasNoResource() {
        assertThat(adapter.resourceOf(UUID.randomUUID())).isEmpty();
    }

    @Test
    void unregisteredListsOnlyPublicationsWithoutResource() {
        Publication registered = storedPublication();
        Publication unregistered = storedPublication();
        adapter.register(registered.getId(), resourceId());

        Map<UUID, String> result = adapter.unregistered();

        assertThat(result).containsEntry(unregistered.getId(), unregistered.getCodexId())
                .doesNotContainKey(registered.getId());
    }

    private Publication storedPublication() {
        Publication publication = new Publication();
        publication.setId(UUID.randomUUID());
        publication.setCodexId("syn-pub-" + unique());
        publication.setName("SYN publication");
        publication.setPrimaryProductId(1);
        entities.persist(publication);
        entities.flush();
        return publication;
    }

    private static String resourceId() {
        return "syn-resource-" + UUID.randomUUID();
    }

    private static String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
