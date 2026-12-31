/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.in.ProfilePurgeCommand.ReleasedReferences;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.domain.model.BriefingHandlerBlock;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.ALPHA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_A;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_B;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.briefing;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.mission;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The handlers blocked from a briefing against PostgreSQL (ADR-056): a block is stored once, listed in the order of
 * its creation, removed, gone with its briefing, and released with the purge of a user profile. The data is synthetic.
 */
class BriefingHandlerBlockPersistenceIT extends DcisPersistenceTestSupport {
    @Autowired
    private JpaBriefingHandlerBlockAdapter blocks;
    @Autowired
    private JpaMissionPersistenceAdapter missions;
    @Autowired
    private JpaBriefingPersistenceAdapter briefings;
    @Autowired
    private JpaProfileReferenceAdapter references;

    @Test
    void storesListsAndRemovesTheBlocksOfABriefing() {
        UUID briefing = newBriefing();

        assertThat(blocks.save(new BriefingHandlerBlock(briefing, PLAYER_B, COMMANDER, BASE.plusHours(1)))).isTrue();
        assertThat(blocks.save(new BriefingHandlerBlock(briefing, PLAYER_A, null, BASE))).isTrue();
        assertThat(blocks.save(new BriefingHandlerBlock(briefing, PLAYER_A, COMMANDER, BASE.plusDays(1))))
                .as("a blocked handler keeps the first block").isFalse();

        assertThat(blocks.findByBriefing(briefing)).extracting(BriefingHandlerBlock::handler,
                BriefingHandlerBlock::blockedBy).containsExactly(
                org.assertj.core.groups.Tuple.tuple(PLAYER_A, null),
                org.assertj.core.groups.Tuple.tuple(PLAYER_B, COMMANDER));
        assertThat(blocks.findByBriefing(newBriefing())).isEmpty();

        assertThat(blocks.delete(briefing, PLAYER_A)).isTrue();
        assertThat(blocks.delete(briefing, PLAYER_A)).isFalse();
        assertThat(blocks.findByBriefing(briefing)).extracting(BriefingHandlerBlock::handler)
                .containsExactly(PLAYER_B);

        jdbc.update("DELETE FROM dcis_briefing WHERE id = ?", briefing);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dcis_briefing_blocked_handler", Integer.class))
                .as("the blocks go with their briefing").isZero();
    }

    @Test
    void thePurgeOfAProfileReleasesItsBlocks() {
        UUID briefing = newBriefing();
        blocks.save(new BriefingHandlerBlock(briefing, PLAYER_A, COMMANDER, BASE));
        blocks.save(new BriefingHandlerBlock(briefing, PLAYER_B, PLAYER_A, BASE));

        ReleasedReferences released = references.release(PLAYER_A, "Removed by pseudonymization", BASE.plusDays(1));

        assertThat(released.blocks()).isEqualTo(2);
        assertThat(blocks.findByBriefing(briefing)).singleElement().satisfies(block -> {
            assertThat(block.handler()).isEqualTo(PLAYER_B);
            assertThat(block.blockedBy()).isNull();
        });
    }

    private UUID newBriefing() {
        Mission mission = missions.save(mission("Syn Mission", BASE, true, ALPHA));
        return briefings.save(briefing(mission.getId(), ALPHA, COMMANDER, BASE)).getId();
    }
}
