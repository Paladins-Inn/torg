/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.core.persistence.history.ChangeKind;
import de.paladinsinn.torg.core.persistence.history.ChangeLog;
import de.paladinsinn.torg.core.persistence.history.FieldChange;
import de.paladinsinn.torg.core.persistence.history.ObjectChange;
import de.paladinsinn.torg.core.persistence.history.Revisions;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChanges.Change;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.data.model.UserProfileBlacklistEntry;
import de.paladinsinn.torg.dcis.data.model.UserProfileCommanderFaction;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.ALPHA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BETA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.CLOCK;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.ORGA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_A;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_B;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_C;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.briefing;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.debrief;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.entry;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.mission;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.note;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.operativeDebrief;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.registration;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.report;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The change log of the DCIS data objects (ADR-053, ADR-066) against PostgreSQL: each change of an object can be compared,
 * and the two erasures of personal data, the deletion of an operative and the purge of a user profile (ADR-041, ADR-064),
 * leave no former value behind. The data is synthetic.
 */
class ChangeLogPersistenceIT extends DcisPersistenceTestSupport {
    @Autowired
    private ChangeLog changes;
    @Autowired
    private Revisions revisions;
    @Autowired
    private TransactionTemplate transactions;
    @Autowired
    private JpaOperativePersistenceAdapter operatives;
    @Autowired
    private JpaMissionPersistenceAdapter missions;
    @Autowired
    private JpaBriefingPersistenceAdapter briefings;
    @Autowired
    private JpaDebriefPersistenceAdapter debriefs;
    @Autowired
    private JpaReportPersistenceAdapter reports;
    @Autowired
    private JpaNoteToOperativesPersistenceAdapter notes;
    @Autowired
    private JpaArbitrationPersistenceAdapter arbitrations;
    @Autowired
    private JpaUserProfileExtensionAdapter extensions;
    @Autowired
    private JpaProfileReferenceAdapter references;
    @Autowired
    private JpaHistoryPersistenceAdapter history;

    @AfterEach
    void deleteArbitrations() {
        jdbc.update("DELETE FROM dcis_arbitration");
    }

    /** Runs an action in a transaction, like a use case, and returns its revision. */
    private Long revisionOf(final Runnable action) {
        Supplier<Long> revision = transactions.execute(status -> {
            action.run();
            return revisions.current();
        });
        return revision.get();
    }

    private List<FieldChange> fields(final Class<?> type, final UUID id, final Long revision) {
        ObjectChange change = changes.find(type, id, revision).orElseThrow();
        assertThat(change.revision().kind()).isEqualTo(ChangeKind.CHANGED);
        assertThat(change.previousKnown()).isTrue();
        return change.fields();
    }

    private static Operative operative(final UUID owner, final String name) {
        return Operative.builder().id(UUID.randomUUID()).created(BASE).modified(BASE).owner(owner).ownerSince(BASE)
                .name(name).description("SYN secret description").portraitUrl("https://example.invalid/syn-face.png")
                .notes("SYN note").xp(5).build();
    }

    /** How many values of all audit tables contain the text. */
    private int formerValues(final String text) {
        int found = 0;
        for (Map<String, Object> column : jdbc.queryForList("SELECT table_name, column_name FROM"
                + " information_schema.columns WHERE table_schema = 'dcis' AND data_type <> 'boolean'"
                + " AND (table_name LIKE 'dcis%\\_aud' OR table_name = 'torg_revision')")) {
            found += jdbc.queryForObject("SELECT count(*) FROM " + column.get("table_name") + " WHERE "
                    + column.get("column_name") + "::text LIKE ?", Integer.class, "%" + text + "%");
        }
        return found;
    }

    @Test
    void theChangesOfAnOperativeAreCompared() {
        Operative stored = operatives.save(operative(PLAYER_A, "SYN Alpha"));

        Long revision = revisionOf(() -> operatives.save(stored.toBuilder().name("SYN Beta").xp(7).money(9).build()));

        assertThat(fields(de.paladinsinn.torg.dcis.data.model.Operative.class, stored.getId(), revision))
                .containsExactly(new FieldChange("name", "SYN Alpha", "SYN Beta"), new FieldChange("xp", 5L, 7L));
    }

    @Test
    void theChangedStateOfARegistrationIsAChangeOfTheTeam() {
        Mission mission = missions.save(mission("SYN Mission", BASE, true, ALPHA));
        UUID operative = operatives.save(operative(PLAYER_A, "SYN Player")).getId();
        Briefing stored = briefings.save(briefing(mission.getId(), ALPHA, COMMANDER, BASE,
                registration(operative, ParticipationStatus.TENTATIVE)));

        Long revision = revisionOf(() -> briefings.save(stored.toBuilder().clearTeam()
                .team(List.of(registration(operative, ParticipationStatus.DECLINED))).build()));

        assertThat(fields(de.paladinsinn.torg.dcis.data.model.Briefing.class, stored.getId(), revision))
                .singleElement().satisfies(team -> {
                    assertThat(team.field()).isEqualTo("team");
                    assertThat(team.oldValue().toString()).contains(operative.toString(), "TENTATIVE");
                    assertThat(team.newValue().toString()).contains(operative.toString(), "DECLINED")
                            .doesNotContain("TENTATIVE");
                });
        assertThat(jdbc.queryForList("SELECT column_name FROM information_schema.columns"
                + " WHERE table_name IN ('dcis_briefing_aud', 'dcis_report_aud')", String.class))
                .as("the commander is not in the change log").contains("faction_slug")
                .noneMatch(column -> column.startsWith("commander"));
    }

    @Test
    void theOtherObjectsOfTheCampaignAreComparedAsWell() {
        Mission mission = missions.save(mission("SYN Mission", BASE, true, ALPHA));
        Briefing briefing = briefings.save(briefing(mission.getId(), ALPHA, COMMANDER, BASE));
        UUID operative = operatives.save(operative(PLAYER_A, "SYN Player")).getId();
        Debrief debrief = debriefs.save(debrief(briefing.getId(), BASE, operativeDebrief(operative)));
        Report report = reports.save(report("SYN Report", ALPHA, COMMANDER, null, BASE));
        NoteToOperatives note = notes.save(note("SYN Note", BASE, ALPHA));

        Long revision = revisionOf(() -> {
            missions.save(mission.toBuilder().clearFactions().factions(List.of(ALPHA, BETA)).build());
            debriefs.save(debrief.toBuilder().description("SYN new text").build());
            reports.save(report.toBuilder().name("SYN Report Two").build());
            notes.save(note.toBuilder().internalNote("SYN internal").build());
        });

        assertThat(fields(de.paladinsinn.torg.dcis.data.model.Mission.class, mission.getId(), revision))
                .containsExactly(new FieldChange("factions", List.of(ALPHA), List.of(ALPHA, BETA)));
        assertThat(fields(de.paladinsinn.torg.dcis.data.model.Debrief.class, debrief.getId(), revision))
                .containsExactly(new FieldChange("description", "Synthetic debrief.", "SYN new text"));
        assertThat(fields(de.paladinsinn.torg.dcis.data.model.Report.class, report.getId(), revision))
                .containsExactly(new FieldChange("name", "SYN Report", "SYN Report Two"));
        assertThat(fields(de.paladinsinn.torg.dcis.data.model.NoteToOperatives.class, note.getId(), revision))
                .containsExactly(new FieldChange("internalNote", null, "SYN internal"));
        assertThat(changes.find(de.paladinsinn.torg.dcis.data.model.Briefing.class, briefing.getId(), revision))
                .as("the briefing took no part").isEmpty();
    }

    @Test
    void theDataOfAUserProfileIsComparedAsAWhole() {
        extensions.replaceBlacklist(COMMANDER, Set.of(PLAYER_A, PLAYER_B));
        extensions.replaceCommanderFactions(COMMANDER, Set.of(ALPHA));

        Long revision = revisionOf(() -> {
            extensions.replaceBlacklist(COMMANDER, Set.of(PLAYER_B, PLAYER_C));
            extensions.replaceCommanderFactions(COMMANDER, Set.of(ALPHA));
        });

        assertThat(changes.findMembers(UserProfileBlacklistEntry.class, "profile", COMMANDER, "blocked", revision))
                .contains(new FieldChange("blocked", List.of(PLAYER_A, PLAYER_B), List.of(PLAYER_B, PLAYER_C)));
        assertThat(changes.findMembers(UserProfileCommanderFaction.class, "profile", COMMANDER, "faction", revision))
                .as("the same factions").isEmpty();
    }

    @Test
    void aHistoryEntryKeepsTheRevisionOfItsChange() {
        Operative stored = operatives.save(operative(PLAYER_A, "SYN Entry"));
        history.append(entry(HistoryOwnerType.OPERATIVE, stored.getId(), PLAYER_A, "SYN change").toBuilder()
                .revision(42L).build());

        assertThat(jdbc.queryForObject("SELECT revision FROM history_entry WHERE owner_id = ?", Long.class,
                stored.getId())).isEqualTo(42L);
        assertThat(history.findByCreator(HistoryOwnerType.OPERATIVE, stored.getId(), PLAYER_A)).singleElement()
                .satisfies(found -> assertThat(found.getRevision()).isEqualTo(42L));
    }

    @Test
    void anEntryIsFoundByItsIdAndLeadsToTheChange() {
        Operative stored = operatives.save(operative(PLAYER_A, "SYN Lookup"));
        Long revision = revisionOf(() -> operatives.save(stored.toBuilder().name("SYN Lookup Two").build()));
        var entry = history.append(entry(HistoryOwnerType.OPERATIVE, stored.getId(), PLAYER_A, "SYN change").toBuilder()
                .revision(revision).build());

        assertThat(history.findById(entry.getId())).get().satisfies(found ->
                assertThat(found.getRevision()).isEqualTo(revision));
        assertThat(history.findById(UUID.randomUUID())).isEmpty();
        assertThat(new JpaChangeLogAdapter(changes).find(HistoryOwnerType.OPERATIVE, stored.getId(), revision)).get()
                .satisfies(found -> {
                    assertThat(found.created()).isFalse();
                    assertThat(found.state()).containsEntry("name", "SYN Lookup Two");
                    assertThat(found.changes()).containsExactly(new Change("name", "SYN Lookup", "SYN Lookup Two"));
                });
    }

    @Test
    void theDeletionOfAnOperativeLeavesNoFormerPersonalData() {
        Operative first = operatives.save(operative(PLAYER_A, "SYN-ERASED One"));
        Operative second = operatives.save(first.toBuilder().name("SYN-ERASED Two")
                .description("SYN-ERASED description").portraitUrl("https://example.invalid/SYN-ERASED.png").build());
        assertThat(formerValues("SYN-ERASED")).isEqualTo(4);

        Long revision = revisionOf(() -> operatives.save(second.pseudonymize(CLOCK)));

        assertThat(formerValues("SYN-ERASED")).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dcis_operative_aud WHERE id = ?"
                        + " AND (description IS NOT NULL OR portrait_url IS NOT NULL OR name NOT LIKE 'pseudonym-%')",
                Integer.class, first.getId())).isZero();
        assertThat(fields(de.paladinsinn.torg.dcis.data.model.Operative.class, first.getId(), revision))
                .as("the change stays, its values are gone").extracting(FieldChange::field)
                .contains("name", "description", "portraitUrl", "deleted");
        assertThat(jdbc.queryForList("SELECT notes FROM dcis_operative_aud WHERE id = ?", String.class, first.getId()))
                .as("the data that the operative keeps stays").containsOnly("SYN note");
    }

    @Test
    void thePurgeOfAUserProfileLeavesNoReferenceInTheChangeLog() {
        Operative owned = operatives.save(operative(PLAYER_A, "SYN Owned"));
        operatives.save(owned.toBuilder().owner(PLAYER_B).build());
        UUID arbitration = UUID.randomUUID();
        arbitrations.save(Arbitration.builder().id(arbitration).created(BASE).modified(BASE).name("SYN Arbitration")
                .subject(ArbitrationSubject.blocklistEntry(UUID.randomUUID(), PLAYER_A, PLAYER_B))
                .claim("SYN claim.").startedBy(PLAYER_A).judge(PLAYER_A).judgeAssignedAt(BASE)
                .party(ArbitrationParty.of(PLAYER_A, ArbitrationPartyRole.CLAIMANT))
                .party(ArbitrationParty.of(PLAYER_B, ArbitrationPartyRole.RESPONDENT))
                .block(ArbitrationBlock.of(PLAYER_A, PLAYER_B, ORGA))
                .block(ArbitrationBlock.of(PLAYER_B, ORGA, PLAYER_A)).build());
        extensions.replaceBlacklist(PLAYER_A, Set.of(PLAYER_B));
        // A profile of this test only: a row of another test that names both profiles goes with the purged one.
        UUID uninvolved = UUID.randomUUID();
        profile(uninvolved, "SYN Uninvolved");
        extensions.replaceBlacklist(PLAYER_B, Set.of(PLAYER_A, uninvolved));
        extensions.replaceCommanderFactions(PLAYER_A, Set.of(ALPHA));
        assertThat(formerValues(PLAYER_A.toString())).isGreaterThanOrEqualTo(9);
        int others = formerValues(uninvolved.toString());
        assertThat(others).isPositive();

        references.release(PLAYER_A, "SYN removed", BASE);

        assertThat(formerValues(PLAYER_A.toString())).isZero();
        assertThat(formerValues(uninvolved.toString())).as("the other profiles stay").isEqualTo(others);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dcis_arbitration_party_aud WHERE profile_id = ?",
                Integer.class, PLAYER_B)).isPositive();
        assertThat(changes.find(de.paladinsinn.torg.dcis.data.model.Arbitration.class, arbitration,
                jdbc.queryForObject("SELECT max(rev) FROM dcis_arbitration_aud WHERE id = ?", Long.class, arbitration)))
                .as("the change itself stays").isPresent();
    }
}
