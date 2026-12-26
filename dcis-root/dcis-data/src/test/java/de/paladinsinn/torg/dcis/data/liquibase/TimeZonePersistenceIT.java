/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.liquibase;

import de.paladinsinn.torg.dcis.data.CampaignTestData;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaBriefingPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaMissionPersistenceAdapter;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.ALPHA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.CLOCK;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.ORGA;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The time zones of user profiles and briefings against PostgreSQL (ADR-044): the columns of the expand changesets
 * default to UTC for existing rows, and a stored zone of a briefing round-trips. All data is synthetic.
 */
class TimeZonePersistenceIT extends DcisPersistenceTestSupport {
    @Autowired
    private JpaMissionPersistenceAdapter missions;

    @Autowired
    private JpaBriefingPersistenceAdapter briefings;

    @Test
    void aProfileInsertedWithoutZoneHasUtc() {
        // The support class inserts the shared profiles without the column time_zone, like an older application; the
        // time zone of a shared profile changes in torg-security (ADR-064).
        assertThat(jdbc.queryForObject("SELECT time_zone FROM torg_user_profile WHERE id = ?", String.class,
                COMMANDER)).isEqualTo("UTC");
    }

    @Test
    void aBriefingKeepsTheZoneOfItsCommanderAndOlderRowsHaveUtc() {
        Mission mission = missions.save(CampaignTestData.mission("Syn Mission", BASE, true, ALPHA),
                CampaignTestData.entry(HistoryOwnerType.MISSION, UUID.randomUUID(), ORGA, "Created"));
        Briefing zoned = briefings.save(CampaignTestData.briefing(mission.getId(), ALPHA, COMMANDER, BASE)
                .toBuilder().timeZone("Asia/Tokyo").build(),
                CampaignTestData.entry(HistoryOwnerType.BRIEFING, UUID.randomUUID(), COMMANDER, "Created"));
        Briefing plain = briefings.save(CampaignTestData.briefing(mission.getId(), ALPHA, COMMANDER, BASE),
                CampaignTestData.entry(HistoryOwnerType.BRIEFING, UUID.randomUUID(), COMMANDER, "Created"));

        assertThat(briefings.findById(zoned.getId()).orElseThrow().getTimeZone()).isEqualTo("Asia/Tokyo");
        assertThat(briefings.findById(plain.getId()).orElseThrow().getTimeZone()).isEqualTo("UTC");

        Briefing moved = briefings.save(zoned.withDetailsOf(zoned.toBuilder().timeZone("Europe/Berlin").build(),
                CLOCK), CampaignTestData.entry(HistoryOwnerType.BRIEFING, zoned.getId(), COMMANDER, "Changed"));
        assertThat(briefings.findById(moved.getId()).orElseThrow().getTimeZone()).isEqualTo("Europe/Berlin");
    }
}
