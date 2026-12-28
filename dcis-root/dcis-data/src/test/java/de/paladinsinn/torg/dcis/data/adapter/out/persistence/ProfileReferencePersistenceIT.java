/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.in.ProfilePurgeCommand.ReleasedReferences;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.ALPHA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.ORGA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_A;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_B;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.briefing;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.entry;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.mission;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.report;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Releases every reference of the DCIS tables to a user profile before its purge (ADR-064) against PostgreSQL: the
 * history entries of the profile and the entries it wrote are rewritten (ADR-053), the commanders and the references
 * of the arbitrations become empty, and its parties and blocklist entries go. The references to other profiles stay.
 * The data is synthetic.
 */
class ProfileReferencePersistenceIT extends DcisPersistenceTestSupport {
    private static final String DATA = "Removed by pseudonymization";

    @Autowired
    private JpaProfileReferenceAdapter references;
    @Autowired
    private JpaArbitrationPersistenceAdapter arbitrations;
    @Autowired
    private JpaHistoryPersistenceAdapter history;
    @Autowired
    private JpaMissionPersistenceAdapter missions;
    @Autowired
    private JpaBriefingPersistenceAdapter briefings;
    @Autowired
    private JpaReportPersistenceAdapter reports;

    @AfterEach
    void deleteArbitrations() {
        jdbc.update("DELETE FROM dcis_arbitration");
    }

    @Test
    void everyReferenceToTheProfileIsReleasedAndTheOthersStay() {
        UUID arbitration = UUID.randomUUID();
        arbitrations.save(Arbitration.builder().id(arbitration).created(BASE).modified(BASE).name("Syn Arbitration")
                .subject(ArbitrationSubject.blocklistEntry(UUID.randomUUID(), PLAYER_A, PLAYER_B))
                .claim("Synthetic claim.").startedBy(PLAYER_A).judge(PLAYER_A).judgeAssignedAt(BASE)
                .party(ArbitrationParty.of(PLAYER_A, ArbitrationPartyRole.CLAIMANT))
                .party(ArbitrationParty.of(PLAYER_B, ArbitrationPartyRole.RESPONDENT))
                .block(ArbitrationBlock.of(PLAYER_A, PLAYER_B, ORGA))
                .block(ArbitrationBlock.of(PLAYER_B, ORGA, PLAYER_A)).build());
        Mission mission = missions.save(mission("Syn Mission", BASE, true, ALPHA));
        UUID briefing = briefings.save(briefing(mission.getId(), ALPHA, PLAYER_A, BASE)).getId();
        UUID otherBriefing = briefings.save(briefing(mission.getId(), ALPHA, COMMANDER, BASE)).getId();
        UUID report = reports.save(report("Syn Report", ALPHA, PLAYER_A, null, BASE)).getId();
        history.append(entry(HistoryOwnerType.ARBITRATION, arbitration, PLAYER_A, "Written by the profile"));
        history.append(entry(HistoryOwnerType.ARBITRATION, arbitration, ORGA, "Written by another user"));
        history.append(entry(HistoryOwnerType.USER_PROFILE, PLAYER_A, ORGA, "Note about the profile"));

        ReleasedReferences released = references.release(PLAYER_A, DATA, BASE.plusDays(1));

        assertThat(released).isEqualTo(new ReleasedReferences(2, 2, 3, 1, 2));
        assertThat(jdbc.queryForList("SELECT data FROM history_entry WHERE creator_profile_id IS NULL ORDER BY data",
                String.class)).containsExactly(DATA, DATA);
        assertThat(jdbc.queryForList("SELECT data FROM history_entry WHERE creator_profile_id = ?", String.class,
                ORGA)).containsExactly("Written by another user");
        assertThat(count("SELECT count(*) FROM dcis_briefing WHERE commander_profile_id IS NULL AND id = ?", briefing))
                .isOne();
        assertThat(count("SELECT count(*) FROM dcis_briefing WHERE commander_profile_id = ? AND id = ?", COMMANDER,
                otherBriefing)).isOne();
        assertThat(count("SELECT count(*) FROM dcis_report WHERE commander_profile_id IS NULL AND id = ?", report))
                .isOne();
        Arbitration loaded = arbitrations.findById(arbitration).orElseThrow();
        assertThat(loaded.getStartedBy()).isNull();
        assertThat(loaded.getJudge()).isNull();
        assertThat(loaded.getJudgeAssignedAt()).isNull();
        assertThat(loaded.getParties()).extracting(ArbitrationParty::getProfile).containsExactly(PLAYER_B);
        assertThat(loaded.getBlocklist()).singleElement().satisfies(block -> {
            assertThat(block.isPair(PLAYER_B, ORGA)).isTrue();
            assertThat(block.addedBy()).isNull();
        });
        assertThat(count("SELECT count(*) FROM dcis_arbitration WHERE ? IN (subject_first_profile_id,"
                + " subject_second_profile_id)", PLAYER_A)).isZero();
        assertThat(count("SELECT count(*) FROM dcis_arbitration WHERE ? IN (subject_first_profile_id,"
                + " subject_second_profile_id)", PLAYER_B)).isOne();

        // Nothing refers to the profile anymore, so it can be deleted; a second release only rewrites its own entry.
        jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", PLAYER_A);
        assertThat(references.release(PLAYER_A, DATA, BASE.plusDays(2)))
                .isEqualTo(new ReleasedReferences(1, 0, 0, 0, 0));
    }

    @Test
    void aLegalEntryLosesOnlyItsCreator() {
        UUID operative = UUID.randomUUID();
        HistoryEntry legal = entry(HistoryOwnerType.OPERATIVE, operative, PLAYER_A, "Synthetic legal entry").toBuilder()
                .legal(true).build();
        history.append(legal);
        history.append(entry(HistoryOwnerType.OPERATIVE, operative, PLAYER_A, "Written by the profile"));

        assertThat(references.release(PLAYER_A, DATA, BASE.plusDays(1)).historyEntries()).isEqualTo(2);

        assertThat(jdbc.queryForList("SELECT data FROM history_entry WHERE owner_id = ? AND creator_profile_id IS NULL"
                + " ORDER BY legal", String.class, operative)).containsExactly(DATA, "Synthetic legal entry");
        assertThat(count("SELECT count(*) FROM history_entry WHERE id = ? AND legal AND modified = created",
                legal.getId())).as("it keeps its times").isOne();
    }

    private int count(final String sql, final Object... arguments) {
        Integer result = jdbc.queryForObject(sql, Integer.class, arguments);
        return result == null ? 0 : result;
    }
}
