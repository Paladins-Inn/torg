/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.HistoryChanges;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChanges.Change;
import de.paladinsinn.torg.dcis.application.port.in.HistoryEntryNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ChangeLogPort;
import de.paladinsinn.torg.dcis.application.port.out.ChangeLogPort.RecordedChange;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Every reader gets exactly the changed fields that the reader sees on the data object (ADR-053, ADR-066). */
class HistoryChangeServiceTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-28T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-29T10:00:00Z"), ZoneOffset.UTC);
    private static final long REVISION = 7L;
    private static final UUID OBJECT = uuid(1);
    private static final UUID ENTRY = uuid(2);
    private static final UUID OWNER_ID = uuid(3);
    private static final UUID OTHER_ID = uuid(4);
    private static final UUID MINE = uuid(5);
    private static final UUID THEIRS = uuid(6);

    private static final OperativeCaller ANONYMOUS = OperativeCaller.anonymous();
    private static final OperativeCaller OWNER = new OperativeCaller("owner", Set.of("HANDLER"), OWNER_ID);
    private static final OperativeCaller OTHER = new OperativeCaller("other", Set.of("HANDLER"), OTHER_ID);
    private static final OperativeCaller JUDGE = new OperativeCaller("judge", Set.of("JUDGE"), uuid(7));
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"), uuid(8));
    private static final OperativeCaller ADMIN = new OperativeCaller("admin", Set.of("ADMIN"), uuid(9));

    private final HistoryPersistencePort history = mock(HistoryPersistencePort.class);
    private final ChangeLogPort changeLog = mock(ChangeLogPort.class);
    private final OperativePersistencePort operatives = mock(OperativePersistencePort.class);
    private final MissionPersistencePort missions = mock(MissionPersistencePort.class);
    private final UserProfilePersistencePort profiles = mock(UserProfilePersistencePort.class);
    private final ArbitrationPersistencePort arbitrations = mock(ArbitrationPersistencePort.class);
    private final HistoryChangeService service = new HistoryChangeService(history, changeLog, operatives, missions,
            profiles, CLOCK, arbitrations);

    private static UUID uuid(final int number) {
        return UUID.fromString("00000000-0000-4000-8000-00000000000" + number);
    }

    private static HistoryEntry.HistoryEntryBuilder entry(final HistoryOwnerType type) {
        return HistoryEntry.builder().id(ENTRY).ownerType(type).ownerId(OBJECT).created(NOW).revision(REVISION);
    }

    private void stored(final HistoryEntry.HistoryEntryBuilder entry) {
        when(history.findById(ENTRY)).thenReturn(Optional.of(entry.build()));
    }

    private HistoryOwner object(final HistoryOwnerType type, final Map<String, Object> state, final Change... changes) {
        stored(entry(type));
        when(changeLog.find(type, OBJECT, REVISION)).thenReturn(Optional.of(new RecordedChange(false, true,
                List.of(changes), state)));
        return new HistoryOwner(type, OBJECT, OWNER_ID);
    }

    private HistoryOwner object(final HistoryOwnerType type, final String... fields) {
        return object(type, Map.of(), Arrays.stream(fields).map(field -> new Change(field, "old", "new"))
                .toArray(Change[]::new));
    }

    private List<Change> changes(final HistoryOwner owner, final OperativeCaller caller) {
        return service.changes(owner, ENTRY, caller).orElseThrow().changes();
    }

    private List<String> fields(final HistoryOwner owner, final OperativeCaller caller) {
        return changes(owner, caller).stream().map(Change::field).toList();
    }

    @Test
    void eachRoleSeesTheFieldsOfAnOperativeThatItSeesOnItsPage() {
        HistoryOwner operative = object(HistoryOwnerType.OPERATIVE, Map.of(), new Change("name", "a", "b"),
                new Change("notes", "a", "b"), new Change("owner", null, OWNER_ID), new Change("newsConsentSince", null, NOW),
                new Change("newsConsentDeclaration", null, "1"), new Change("somethingNew", 1, 2));

        assertThat(fields(operative, ANONYMOUS)).containsExactly("name");
        assertThat(fields(operative, OTHER)).containsExactly("name");
        assertThat(fields(operative, OWNER)).containsExactly("name", "owner", "newsConsentSince",
                "newsConsentDeclaration");
        assertThat(fields(operative, JUDGE)).containsExactly("name", "owner", "newsConsentSince",
                "newsConsentDeclaration");
        assertThat(fields(operative, ORGA)).containsExactly("name", "notes", "owner", "newsConsentSince",
                "newsConsentDeclaration");
        assertThat(fields(operative, ADMIN)).isEqualTo(fields(operative, ORGA));
    }

    @Test
    void thePresentOwnerDoesNotLearnTheFormerOwners() {
        object(HistoryOwnerType.OPERATIVE, Map.of(), new Change("owner", null, OWNER_ID),
                new Change("newsConsentSince", null, NOW));

        assertThat(fields(owned(NOW.plusHours(1), false), OWNER)).containsExactly("newsConsentSince");
        assertThat(fields(owned(NOW, false), OWNER)).containsExactly("owner", "newsConsentSince");
        assertThat(fields(owned(null, true), OWNER)).as("an owner of unknown time counts as new")
                .containsExactly("newsConsentSince");
        when(history.isFirstController(HistoryOwnerType.OPERATIVE, OBJECT, OWNER_ID)).thenReturn(true);
        assertThat(fields(owned(null, true), OWNER)).containsExactly("owner", "newsConsentSince");
        assertThat(fields(owned(null, true), OTHER)).isEmpty();
    }

    @Test
    void theEntryOfTheAssignmentDoesNotShowTheFormerOwnerToTheNewOne() {
        Change assignment = new Change("owner", OTHER_ID, OWNER_ID);
        object(HistoryOwnerType.OPERATIVE, Map.of(), assignment);
        when(profiles.findAllById(any())).thenReturn(List.of(profile(OWNER_ID, false)));

        for (HistoryOwner owner : List.of(owned(NOW, false), owned(NOW.minusNanos(1), false))) {
            assertThat(changes(owner, OWNER)).containsExactly(new Change("owner", null, OWNER_ID, true));
            for (OperativeCaller manager : List.of(JUDGE, ORGA, ADMIN)) {
                assertThat(changes(owner, manager)).containsExactly(assignment);
            }
        }
        // Without a limit nobody owned the operative before; even then, an owner sees no other profile.
        assertThat(changes(owned(null, false), OWNER)).containsExactly(new Change("owner", null, OWNER_ID, true));
        assertThat(changes(object(HistoryOwnerType.OPERATIVE, Map.of(), new Change("owner", OWNER_ID, OTHER_ID)), OWNER))
                .containsExactly(new Change("owner", OWNER_ID, null));
    }

    private static UserProfile profile(final UUID id, final boolean visible) {
        return UserProfile.builder().id(id).name("SYN " + id).publiclyVisible(visible).build();
    }

    @Test
    void theNamesOfHiddenProfilesShowOnlyToTheReadersWhoSeeThem() {
        HistoryOwner arbitration = object(HistoryOwnerType.ARBITRATION, Map.of(), new Change("judge", MINE, THEIRS),
                new Change("startedBy", null, OTHER_ID));
        when(profiles.findAllById(any())).thenReturn(List.of(profile(MINE, false), profile(THEIRS, true),
                profile(OTHER_ID, false)));

        assertThat(service.changes(arbitration, ENTRY, OTHER).orElseThrow().names()).containsOnlyKeys(THEIRS, OTHER_ID);
        for (OperativeCaller manager : List.of(JUDGE, ORGA, ADMIN)) {
            assertThat(service.changes(arbitration, ENTRY, manager).orElseThrow().names())
                    .containsOnlyKeys(MINE, THEIRS, OTHER_ID);
        }
    }

    private static HistoryOwner owned(final OffsetDateTime since, final boolean unknown) {
        return new HistoryOwner(HistoryOwnerType.OPERATIVE, OBJECT, OWNER_ID, since, unknown);
    }

    @Test
    void theSourceOfAnImageOfAFactionIsForOrgaAndAdmin() {
        Map<String, Object> before = Map.of("sourceUrl", "https://example.invalid/a.png");
        Map<String, Object> after = Map.of("sourceUrl", "https://example.invalid/b.png", "alt", "SYN");
        HistoryOwner faction = object(HistoryOwnerType.FACTION, Map.of(), new Change("logo", before, after),
                new Change("favicon", null, before), new Change("name", "SYN A", "SYN B"));

        assertThat(changes(faction, OTHER)).containsExactly(new Change("logo", null, Map.of("alt", "SYN")),
                new Change("name", "SYN A", "SYN B"));
        assertThat(changes(faction, JUDGE)).isEqualTo(changes(faction, OTHER));
        assertThat(changes(faction, ORGA)).contains(new Change("logo", before, after)).hasSize(3);
    }

    @Test
    void aMissionShowsNothingOfTheTimeBeforeItsPublication() {
        Change name = new Change("name", "SYN Draft", "SYN Mission");
        HistoryOwner draft = object(HistoryOwnerType.MISSION, Map.of("published", false), name);
        assertThat(changes(draft, OTHER)).isEmpty();
        assertThat(changes(draft, JUDGE)).containsExactly(name);

        HistoryOwner published = object(HistoryOwnerType.MISSION, Map.of("published", true), name);
        assertThat(changes(published, OTHER)).containsExactly(name);

        Change publication = new Change("published", false, true);
        HistoryOwner now = object(HistoryOwnerType.MISSION, Map.of("published", true), name, publication,
                new Change("imageUrl", "https://example.invalid/draft.png", null));
        assertThat(changes(now, OTHER)).containsExactly(new Change("name", null, "SYN Mission", true),
                new Change("published", null, true, true));
        assertThat(changes(now, ORGA)).hasSize(3).contains(name, publication);
    }

    @Test
    void aNoteShowsItsInternalNoteToTheManagersAndItsTextFromThePublishDateOn() {
        Change text = new Change("description", "SYN old", "SYN new");
        Change internal = new Change("internalNote", null, "SYN internal");
        HistoryOwner planned = object(HistoryOwnerType.NOTE_TO_OPERATIVE, Map.of("publishDate", NOW.plusDays(1)), text,
                internal, new Change("somethingNew", 1, 2));
        assertThat(changes(planned, OTHER)).isEmpty();
        assertThat(changes(planned, ORGA)).containsExactly(text, internal);

        HistoryOwner open = object(HistoryOwnerType.NOTE_TO_OPERATIVE, Map.of("publishDate", NOW), text, internal);
        assertThat(changes(open, OTHER)).containsExactly(text);

        HistoryOwner moved = object(HistoryOwnerType.NOTE_TO_OPERATIVE, Map.of("publishDate", NOW), text,
                new Change("publishDate", NOW.minusDays(2), NOW));
        assertThat(changes(moved, OTHER)).as("it was public before, too").contains(text);
    }

    private static Map<String, Object> member(final UUID operative, final String status, final boolean consent) {
        return Map.of("operative", operative, "status", status, "ownerConsent", consent);
    }

    @Test
    void theTeamOfABriefingShowsTheConsentsOnlyToTheInvolved() {
        when(operatives.findByOwner(OTHER_ID)).thenReturn(List.of(Operative.builder().id(MINE).build()));
        List<Object> before = List.of(member(MINE, "TENTATIVE", false), member(THEIRS, "TENTATIVE", false));
        List<Object> after = List.of(member(MINE, "TENTATIVE", true), member(THEIRS, "CONFIRMED", true));
        HistoryOwner briefing = object(HistoryOwnerType.BRIEFING, Map.of(), new Change("team", before, after));

        assertThat(changes(briefing, OTHER)).containsExactly(new Change("team",
                List.of(member(MINE, "TENTATIVE", false), Map.of("operative", THEIRS, "status", "TENTATIVE")),
                List.of(member(MINE, "TENTATIVE", true), Map.of("operative", THEIRS, "status", "CONFIRMED"))));
        assertThat(changes(briefing, OWNER)).as("the commander").containsExactly(new Change("team", before, after));
        assertThat(changes(briefing, JUDGE)).containsExactly(new Change("team", before, after));

        HistoryOwner consent = object(HistoryOwnerType.BRIEFING, Map.of(), new Change("team",
                List.of(member(THEIRS, "TENTATIVE", false)), List.of(member(THEIRS, "TENTATIVE", true))));
        assertThat(changes(consent, OTHER)).as("only a hidden part changed").isEmpty();
    }

    @Test
    void theRatingsOfADebriefAreForTheInvolved() {
        when(operatives.findByOwner(OTHER_ID)).thenReturn(List.of(Operative.builder().id(MINE).build()));
        Map<String, Object> mine = Map.of("operative", MINE, "success", "GOOD");
        Map<String, Object> theirs = Map.of("operative", THEIRS, "success", "FAILED");
        HistoryOwner debrief = object(HistoryOwnerType.DEBRIEF, Map.of(), new Change("team", null, List.of(mine, theirs)));

        assertThat(changes(debrief, OTHER)).containsExactly(new Change("team", null, List.of(mine)));
        assertThat(changes(debrief, OWNER)).containsExactly(new Change("team", null, List.of(mine, theirs)));
        assertThat(changes(debrief, ANONYMOUS)).isEmpty();
    }

    @Test
    void theNoteOfAReportIsForTheManagers() {
        HistoryOwner report = object(HistoryOwnerType.REPORT, "name", "note", "somethingNew");

        assertThat(fields(report, OTHER)).containsExactly("name");
        assertThat(fields(report, OWNER)).containsExactly("name");
        assertThat(fields(report, JUDGE)).containsExactly("name", "note");
    }

    @Test
    void theAuthorOfABlockIsForTheJudges() {
        Map<String, Object> block = Map.of("first", MINE, "second", THEIRS, "addedBy", OTHER_ID);
        HistoryOwner arbitration = object(HistoryOwnerType.ARBITRATION, Map.of(), new Change("blocklist", null,
                List.of(block)));

        assertThat(changes(arbitration, OTHER)).containsExactly(new Change("blocklist", null,
                List.of(Map.of("first", MINE, "second", THEIRS))));
        assertThat(changes(arbitration, JUDGE)).containsExactly(new Change("blocklist", null, List.of(block)));
    }

    @ParameterizedTest
    @EnumSource(value = HistoryOwnerType.class, names = {"DECISION_POINT", "USER_PROFILE"})
    void anObjectWithoutRulesShowsNothing(final HistoryOwnerType type) {
        assertThat(changes(object(type, "name", "note"), ADMIN)).isEmpty();
    }

    private boolean reads(final HistoryOwner owner, final OperativeCaller caller) {
        return service.changes(owner, ENTRY, caller).isPresent();
    }

    @Test
    void onlyTheReadersOfAnEntryReadItsChanges() {
        HistoryOwner operative = object(HistoryOwnerType.OPERATIVE, "name");
        stored(entry(HistoryOwnerType.OPERATIVE).type(HistoryType.PRIVATE).creator(OTHER_ID));
        assertThat(List.of(OWNER, OTHER, ORGA)).allMatch(caller -> reads(operative, caller));
        assertThat(reads(operative, ANONYMOUS)).isFalse();
        assertThat(reads(owned(NOW.plusHours(1), false), OWNER)).as("written for a former owner").isFalse();
        assertThat(reads(owned(NOW, false), OWNER)).isTrue();

        stored(entry(HistoryOwnerType.OPERATIVE).type(HistoryType.PRIVATE).legal(true));
        assertThat(reads(owned(NOW.plusHours(1), false), OWNER)).as("the present owner checks the consents").isTrue();
        assertThat(reads(operative, OTHER)).isFalse();

        stored(entry(HistoryOwnerType.OPERATIVE).type(HistoryType.SECRET).creator(OTHER_ID));
        assertThat(List.of(OWNER, OTHER)).noneMatch(caller -> reads(operative, caller));
        assertThat(reads(operative, JUDGE)).isTrue();

        stored(entry(HistoryOwnerType.OPERATIVE).deleted(NOW));
        assertThat(reads(operative, OWNER)).isFalse();
        assertThat(reads(operative, ADMIN)).isTrue();
    }

    @Test
    void anEntryWithoutRevisionOrOfAnotherObjectHasNoChanges() {
        HistoryOwner operative = object(HistoryOwnerType.OPERATIVE, "name");
        assertThat(service.changes(operative, uuid(9), ADMIN)).isEmpty();
        assertThat(reads(new HistoryOwner(HistoryOwnerType.FACTION, OBJECT, null), ADMIN)).isFalse();
        assertThat(reads(new HistoryOwner(HistoryOwnerType.OPERATIVE, OTHER_ID, null), ADMIN)).isFalse();
        stored(entry(HistoryOwnerType.OPERATIVE).revision(null));
        assertThat(reads(operative, ADMIN)).isFalse();
        assertThat(new HistoryEntryNotFoundException(ENTRY)).hasMessageContaining(ENTRY.toString());
    }

    @Test
    void theAnswerNamesTheKindOfTheChangeAndTheObjectsThatTheReaderSees() {
        object(HistoryOwnerType.ARBITRATION, "name");
        List<Object> parties = List.of(Map.of("profile", OTHER_ID, "role", "CLAIMANT"));
        when(changeLog.find(any(), any(), org.mockito.ArgumentMatchers.anyLong())).thenReturn(Optional.of(
                new RecordedChange(true, false, List.of(new Change("subjectId", null, MINE),
                        new Change("parties", null, parties), new Change("judge", null, THEIRS)), Map.of())));
        when(operatives.findByIds(any())).thenReturn(List.of(Operative.builder().id(MINE).name("SYN Agent").build()));
        Mission draft = Mission.builder().id(uuid(1)).name("SYN Draft").published(false).build();
        Mission open = Mission.builder().id(uuid(2)).name("SYN Open").published(true).build();
        when(missions.findByIds(any())).thenReturn(List.of(draft, open));
        when(profiles.findAllById(any())).thenReturn(List.of(
                UserProfile.builder().id(OTHER_ID).name("SYN User").build(),
                UserProfile.builder().id(THEIRS).name("SYN Closed").deleted(NOW).build(),
                UserProfile.builder().id(uuid(8)).build()));

        HistoryChanges read = service.changes(new HistoryOwner(HistoryOwnerType.ARBITRATION, OBJECT, null), ENTRY, OTHER)
                .orElseThrow();

        assertThat(read.entry()).isEqualTo(ENTRY);
        assertThat(read.created()).isTrue();
        assertThat(read.previousKnown()).isFalse();
        assertThat(read.names()).containsOnly(Map.entry(MINE, "SYN Agent"), Map.entry(uuid(2), "SYN Open"),
                Map.entry(OTHER_ID, "SYN User"));
    }

    @Test
    void aRevisionThatDidNotTouchTheObjectHasNoFields() {
        HistoryOwner operative = object(HistoryOwnerType.OPERATIVE, "name");
        when(changeLog.find(HistoryOwnerType.OPERATIVE, OBJECT, REVISION)).thenReturn(Optional.empty());

        assertThat(service.changes(operative, ENTRY, OWNER)).contains(new HistoryChanges(ENTRY, false, true, List.of(),
                Map.of()));
    }

    /** The former text of a faction that the Torg Codex hides now is hidden from everybody (ADR-043). */
    @Test
    void theWithheldFieldsOfAFactionAreHiddenFromEveryReader() {
        object(HistoryOwnerType.FACTION, "name", "cosm", "systemName", "description");
        HistoryOwner free = new HistoryOwner(HistoryOwnerType.FACTION, OBJECT, null);
        HistoryOwner bound = new HistoryOwner(HistoryOwnerType.FACTION, OBJECT, null, null, false,
                Set.of("cosm", "systemName", "description"));

        for (OperativeCaller caller : List.of(ANONYMOUS, JUDGE, ORGA, ADMIN)) {
            assertThat(fields(bound, caller)).containsExactly("name");
            assertThat(fields(free, caller)).containsExactly("name", "cosm", "systemName", "description");
        }
    }

    /** The names of the page of the arbitration (ADR-053, ADR-060): only its present participants, only for its readers. */
    @Test
    void theComparisonOfAnArbitrationNamesTheParticipantsLikeItsPage() {
        UUID claimant = uuid(1);
        UUID former = uuid(2);
        UUID presiding = uuid(3);
        OperativeCaller party = new OperativeCaller("party", Set.of("HANDLER"), claimant);
        HistoryOwner owner = object(HistoryOwnerType.ARBITRATION, Map.of(), new Change("judge", former, presiding),
                new Change("startedBy", null, OTHER_ID), new Change("parties", List.of(Map.of("profile", former)),
                        List.of(Map.of("profile", claimant))));
        when(arbitrations.findById(OBJECT)).thenReturn(Optional.of(Arbitration.builder().id(OBJECT)
                .party(ArbitrationParty.builder().profile(claimant).name("SYN Claimant").role(ArbitrationPartyRole.CLAIMANT)
                        .build())
                .party(ArbitrationParty.of(new UUID(9, 9), ArbitrationPartyRole.RESPONDENT))
                .party(ArbitrationParty.builder().profile(uuid(5)).name(" ").role(ArbitrationPartyRole.RESPONDENT).build())
                .judge(presiding).judgeName("SYN Judge").startedBy(OTHER_ID).startedByName("SYN Starter").build()));
        // Every profile is hidden, so only the page names anybody to the parties.
        when(profiles.findAllById(any())).thenReturn(List.of(UserProfile.builder().id(former).name("SYN Former").build()));

        Map<UUID, String> page = Map.of(claimant, "SYN Claimant", presiding, "SYN Judge", OTHER_ID, "SYN Starter");
        assertThat(names(owner, party)).as("a participant; the former one stays an id").isEqualTo(page);
        assertThat(names(owner, OTHER)).as("the user who started it").isEqualTo(page);
        assertThat(names(owner, new OperativeCaller("former", Set.of("HANDLER"), former))).as("a former participant")
                .containsOnly(Map.entry(former, "SYN Former"));
        assertThat(names(owner, new OperativeCaller("stranger", Set.of("HANDLER"), uuid(6)))).as("uninvolved").isEmpty();
        assertThat(names(owner, ANONYMOUS)).isEmpty();
        assertThat(names(owner, JUDGE)).as("a judge sees every name").hasSize(4).containsAllEntriesOf(page);
        assertThat(names(owner, ORGA)).as("an orga who does not take part sees the profiles, not the page")
                .containsOnly(Map.entry(former, "SYN Former"));
    }

    private Map<UUID, String> names(final HistoryOwner owner, final OperativeCaller caller) {
        return service.changes(owner, ENTRY, caller).orElseThrow().names();
    }

    /** A hidden former owner does not look like an empty field, and a creation has no former owner (ADR-066). */
    @Test
    void aHiddenFormerValueSaysSoWithoutTellingWhetherThereWasOne() {
        Change first = new Change("owner", null, OWNER_ID);
        object(HistoryOwnerType.OPERATIVE, Map.of(), first);
        assertThat(changes(owned(NOW, false), OWNER)).containsExactly(new Change("owner", null, OWNER_ID, true));
        assertThat(changes(owned(NOW, false), ORGA)).containsExactly(first);

        when(changeLog.find(HistoryOwnerType.OPERATIVE, OBJECT, REVISION)).thenReturn(Optional.of(
                new RecordedChange(true, true, List.of(first), Map.of())));
        assertThat(changes(owned(NOW, false), OWNER)).containsExactly(first);
    }
}
