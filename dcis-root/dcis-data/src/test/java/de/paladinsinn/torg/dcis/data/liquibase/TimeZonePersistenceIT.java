/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.liquibase;

import de.paladinsinn.torg.dcis.data.CampaignTestData;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaBriefingPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaMissionPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaUserProfilePersistenceAdapter;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.ALPHA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.CLOCK;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.ORGA;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The time zones of user profiles and briefings against PostgreSQL (ADR-044): the columns of the expand changesets
 * default to UTC for existing rows, and a stored zone round-trips. All data is synthetic.
 */
class TimeZonePersistenceIT extends DcisPersistenceTestSupport {
    @Autowired
    private JpaUserProfilePersistenceAdapter profiles;

    @Autowired
    private JpaMissionPersistenceAdapter missions;

    @Autowired
    private JpaBriefingPersistenceAdapter briefings;

    @Test
    void aProfileInsertedWithoutZoneHasUtcAndAChangedZoneRoundTrips() {
        // The support class inserts the profiles without the column time_zone, like an older application.
        UserProfile existing = profiles.findById(COMMANDER).orElseThrow();
        assertThat(existing.getTimeZone()).isEqualTo("UTC");

        UserProfile changed = profiles.save(existing.withDetails(existing.getName(), false, Set.of(),
                "Europe/Berlin", CLOCK), CampaignTestData.entry(HistoryOwnerType.USER_PROFILE, COMMANDER, COMMANDER,
                "Changed"));

        assertThat(changed.getTimeZone()).isEqualTo("Europe/Berlin");
        assertThat(profiles.findById(COMMANDER).orElseThrow().getTimeZone()).isEqualTo("Europe/Berlin");
        assertThat(jdbc.queryForObject("SELECT time_zone FROM dcis_user_profile WHERE id = ?", String.class,
                COMMANDER)).isEqualTo("Europe/Berlin");
    }

    @Test
    void aNewProfileStoresTheZoneOfTheBrowser() {
        UserProfile created = profiles.save(UserProfile.newFor("https://sso.example.invalid/realms/syn",
                "sub-syn-zone", "syn-zone", "SYN Zone", null, Set.of(), "America/New_York", CLOCK),
                CampaignTestData.entry(HistoryOwnerType.USER_PROFILE, UUID.randomUUID(), null, "Created"));

        assertThat(profiles.findById(created.getId()).orElseThrow().getTimeZone()).isEqualTo("America/New_York");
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
