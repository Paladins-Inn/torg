/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.liquibase;

import de.paladinsinn.torg.dcis.data.CampaignTestData;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaUserProfileExtensionAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The DCIS data of the user profiles against PostgreSQL (ADR-056, ADR-064): the mapping of the blacklists and the
 * commander factions validates against the schema, both round-trip and are replaced as a whole, and both reference the
 * shared user profiles of torg-security and go with them. The profiles themselves, their roles, their contact data,
 * and their search belong to torg-security and its tests. All profiles are synthetic and generated in the test.
 */
class UserProfilePersistenceIT extends DcisPersistenceTestSupport {
    @Autowired
    private JpaUserProfileExtensionAdapter adapter;

    @Test
    void aProfileRoundTripsWithBlacklistAndCommanderFactions() {
        adapter.replaceBlacklist(CampaignTestData.COMMANDER, Set.of(CampaignTestData.PLAYER_A,
                CampaignTestData.PLAYER_B));
        adapter.replaceCommanderFactions(CampaignTestData.COMMANDER, Set.of("syn-faction-b", "syn-faction-a"));

        Map<UUID, Set<UUID>> blacklists = adapter.blacklists(List.of(CampaignTestData.COMMANDER,
                CampaignTestData.ORGA));
        assertThat(blacklists).containsOnlyKeys(CampaignTestData.COMMANDER);
        assertThat(blacklists.get(CampaignTestData.COMMANDER))
                .containsExactlyInAnyOrder(CampaignTestData.PLAYER_A, CampaignTestData.PLAYER_B);
        assertThat(adapter.commanderFactions(List.of(CampaignTestData.COMMANDER)).get(CampaignTestData.COMMANDER))
                .containsExactly("syn-faction-a", "syn-faction-b");
        assertThat(adapter.blacklists(List.of())).isEmpty();
        assertThat(adapter.commanderFactions(List.of())).isEmpty();
    }

    @Test
    void anUpdateReplacesBlacklistAndCommanderFactions() {
        adapter.replaceBlacklist(CampaignTestData.COMMANDER, Set.of(CampaignTestData.PLAYER_A));
        adapter.replaceCommanderFactions(CampaignTestData.COMMANDER, Set.of("syn-faction-a"));

        adapter.replaceBlacklist(CampaignTestData.COMMANDER, Set.of(CampaignTestData.PLAYER_C));
        adapter.replaceCommanderFactions(CampaignTestData.COMMANDER, Set.of());

        assertThat(adapter.blacklists(List.of(CampaignTestData.COMMANDER)).get(CampaignTestData.COMMANDER))
                .containsExactly(CampaignTestData.PLAYER_C);
        assertThat(adapter.commanderFactions(List.of(CampaignTestData.COMMANDER))).isEmpty();
    }

    @Test
    void theRowsReferenceTheSharedProfilesAndGoWithThem() {
        UUID unknown = UUID.randomUUID();
        assertThatThrownBy(() -> adapter.replaceBlacklist(CampaignTestData.COMMANDER, Set.of(unknown)))
                .isInstanceOf(DataIntegrityViolationException.class);

        adapter.replaceBlacklist(CampaignTestData.COMMANDER, Set.of(CampaignTestData.PLAYER_A));
        adapter.replaceCommanderFactions(CampaignTestData.COMMANDER, Set.of("syn-faction-a"));
        adapter.replaceBlacklist(CampaignTestData.PLAYER_B, Set.of(CampaignTestData.PLAYER_A));
        jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", CampaignTestData.PLAYER_A);
        jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", CampaignTestData.COMMANDER);

        // ON DELETE CASCADE of both foreign keys (ADR-064): the blocking and the blocked profile take their rows along.
        assertThat(adapter.blacklists(List.of(CampaignTestData.COMMANDER, CampaignTestData.PLAYER_B))).isEmpty();
        assertThat(adapter.commanderFactions(List.of(CampaignTestData.COMMANDER))).isEmpty();
    }

    /** Only the factions of active commanders count, and those of a hidden one only for who lists every profile (ADR-064). */
    @Test
    void theUsedCommanderFactionsRevealNoHiddenProfile() {
        adapter.replaceCommanderFactions(CampaignTestData.COMMANDER, Set.of("syn-faction-a"));
        adapter.replaceCommanderFactions(CampaignTestData.COMMANDER_2, Set.of("syn-faction-b"));
        adapter.replaceCommanderFactions(CampaignTestData.PLAYER_A, Set.of("syn-faction-c"));
        for (UUID commander : List.of(CampaignTestData.COMMANDER, CampaignTestData.COMMANDER_2)) {
            jdbc.update("INSERT INTO torg_user_profile_role (user_profile_id, role) VALUES (?, 'commander')", commander);
        }
        jdbc.update("UPDATE torg_user_profile SET publicly_visible = true WHERE id = ?", CampaignTestData.COMMANDER);

        assertThat(adapter.usedCommanderFactions(false)).containsExactly("syn-faction-a");
        assertThat(adapter.usedCommanderFactions(true)).containsExactlyInAnyOrder("syn-faction-a", "syn-faction-b");
        deactivate(CampaignTestData.COMMANDER);
        assertThat(adapter.usedCommanderFactions(false)).isEmpty();
    }
}
