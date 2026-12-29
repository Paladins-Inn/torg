/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.core.persistence.history.ChangeLog;
import de.paladinsinn.torg.core.persistence.history.FieldChange;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.data.mapper.CampaignEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.CampaignRepository;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The campaign in its tables and in the change log (ADR-062, ADR-066). */
class JpaCampaignPersistenceIT extends DcisPersistenceTestSupport {
    private static final UUID ID = UUID.fromString("4f000000-0000-4000-8000-0000000000c1");

    @Autowired
    private CampaignRepository repository;
    @Autowired
    private CampaignEntityMapper mapper;
    @Autowired
    private ChangeLog changes;

    @AfterEach
    void removeTheCampaign() {
        jdbc.update("DELETE FROM dcis_campaign WHERE id = ?", ID);
    }

    @Test
    void roundTripsTheCampaignAndRecordsItsChanges() {
        JpaCampaignPersistenceAdapter campaigns = new JpaCampaignPersistenceAdapter(repository, mapper);
        Campaign saved = campaigns.save(Campaign.builder().id(ID).slug("syn-campaign").name("SYN Campaign")
                .shortDescription("SYN text").ced(Campaign.START).heroFaction("syn-hero").villainFaction("syn-villain")
                .build());

        assertThat(saved.getHeroFactions()).containsExactly("syn-hero");
        assertThat(saved.getVillainFactions()).containsExactly("syn-villain");
        assertThat(saved.getCreated()).isNotNull();

        Campaign changed = campaigns.save(saved.toBuilder().ced(LocalDate.of(2018, 3, 1)).heroFaction("syn-another").build());
        assertThat(campaigns.findBySlug("syn-campaign")).get().satisfies(found -> {
            assertThat(found.getCed()).isEqualTo("2018-03-01");
            assertThat(found.getHeroFactions()).containsExactly("syn-another", "syn-hero");
            assertThat(found.getVersion()).isGreaterThan(saved.getVersion());
        });
        assertThat(campaigns.findBySlug("nowhere")).isEmpty();
        assertThatThrownBy(() -> campaigns.save(saved)).isInstanceOf(ConcurrentChangeException.class);
        Long revision = jdbc.queryForObject("SELECT max(rev) FROM dcis_campaign_aud WHERE id = ?", Long.class, ID);
        assertThat(changes.find(de.paladinsinn.torg.dcis.data.model.Campaign.class, ID, revision).orElseThrow().fields())
                .extracting(FieldChange::field).containsExactlyInAnyOrder("ced", "factions");
        assertThat(changed.getShortDescription()).isEqualTo("SYN text");
    }

    @Test
    void theDatabaseAllowsAFactionOnOneSideOnly() {
        new JpaCampaignPersistenceAdapter(repository, mapper).save(Campaign.builder().id(ID).slug("syn-campaign")
                .name("SYN Campaign").ced(Campaign.START).heroFaction("syn-hero").build());

        assertThatThrownBy(() -> jdbc.update("INSERT INTO dcis_campaign_faction VALUES (?, 'syn-hero', 'VILLAIN')", ID))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO dcis_campaign_faction VALUES (?, 'syn-other', 'OTHER')", ID))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
