/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.data.mapper.CosmEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.CosmRepository;
import de.paladinsinn.torg.dcis.domain.model.Cosm;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The cosms in the table {@code dcis_cosm} (ADR-043). */
class JpaCosmPersistenceIT extends DcisPersistenceTestSupport {
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 29, 10, 0, 0, 0, ZoneOffset.UTC);

    @Autowired
    private CosmRepository repository;
    @Autowired
    private CosmEntityMapper mapper;

    @Test
    void roundTripsCosmsAndKeepsTheirSlug() {
        JpaCosmPersistenceAdapter cosms = new JpaCosmPersistenceAdapter(repository, mapper);
        UUID id = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        cosms.save(new Cosm(id, "syn-cosm", "SYN Zeta", null, 1L));
        cosms.save(new Cosm(second, "syn-other", "SYN Alpha", null, null));

        Cosm changed = cosms.save(new Cosm(id, "syn-cosm", "SYN Omega", NOW, 2L));

        assertThat(changed).isEqualTo(new Cosm(id, "syn-cosm", "SYN Omega", NOW, 2L));
        assertThat(cosms.findById(id)).get().returns(2L, Cosm::codexRevision).returns(true, Cosm::isDeleted);
        assertThat(cosms.findBySlug("syn-cosm")).get().returns(id, Cosm::id);
        assertThat(cosms.findBySlug("nowhere")).isEmpty();
        assertThat(cosms.findAll()).extracting(Cosm::slug).containsSubsequence("syn-other", "syn-cosm");
        repository.deleteAllById(List.of(id, second));
    }
}
