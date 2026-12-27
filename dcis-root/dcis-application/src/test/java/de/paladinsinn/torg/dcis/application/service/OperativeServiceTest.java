/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativePseudonymizedException;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeNamingPolicy;
import de.paladinsinn.torg.dcis.domain.model.OperativeProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE_ID;

@ExtendWith(MockitoExtension.class)
class OperativeServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-12T10:15:30Z"), ZoneOffset.UTC);
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);
    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
    private static final UUID ORGA_ID = UUID.fromString("00000000-0000-4000-8000-0000000000a2");
    private static final UUID SOMEONE_ID = UUID.fromString("00000000-0000-4000-8000-0000000000a3");
    private static final OperativeCaller PLAYER = new OperativeCaller("tester42", Set.of("PLAYER"), PLAYER_ID);
    private static final OperativeCaller ORGA = new OperativeCaller("orga-member", Set.of("ORGA"), ORGA_ID);
    private static final UUID JUDGE_ID = UUID.fromString("00000000-0000-4000-8000-0000000000a4");
    private static final OperativeCaller JUDGE = new OperativeCaller("judge-member", Set.of("JUDGE"), JUDGE_ID);
    private static final OperativeCaller ADMIN =
            new OperativeCaller("admin-member", Set.of("ADMIN"), UUID.fromString("00000000-0000-4000-8000-0000000000a5"));

    private static final String FACTION = "delphi-council";
    private static final String OTHER_FACTION = "other-faction";

    @Mock
    private OperativePersistencePort persistence;
    @Mock
    private OperativePortraitPort portraits;
    @Mock
    private ImageReferencePort references;
    private TitleImages titleImages;
    @Mock
    private HistoryPersistencePort historyPersistence;

    /** Texts as the English bundle has them: "Created operative", "Modified operative", ... */
    private static final HistoryTextPort TEXTS = (key, arguments) -> arguments.length == 0
            ? key.substring(key.lastIndexOf('.') + 1)
            : capitalized(key.substring(key.lastIndexOf('.') + 1)) + " " + arguments[0];

    private final CatalogReferencePort catalog = new CatalogReferencePort() {
        @Override
        public List<String> factions() {
            return List.of(FACTION, OTHER_FACTION);
        }

        @Override
        public List<String> cosms() {
            return List.of("core-earth", "aysle");
        }
    };

    private OperativeService service;
    private HistoryService history;
    private ArbitrationFixtures.RecordingEvents events;

    @BeforeEach
    void setUp() {
        history = new HistoryService(historyPersistence, TEXTS, CLOCK);
        events = new ArbitrationFixtures.RecordingEvents(
                new HistoryRecorder(historyPersistence, historyPersistence::append, TEXTS, CLOCK));
        titleImages = new TitleImages(portraits, references);
        service = new OperativeService(persistence, catalog, titleImages, new OperativeNamingPolicy(),
                new OperativeProfilePolicy(), history, events, CLOCK);
    }

    @Test
    void requiresAllCollaborators() {
        OperativeNamingPolicy naming = new OperativeNamingPolicy();
        OperativeProfilePolicy profile = new OperativeProfilePolicy();

        assertThatNullPointerException().isThrownBy(
                () -> new OperativeService(null, catalog, titleImages, naming, profile, history, events, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeService(persistence, null, titleImages, naming, profile, history, events, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeService(persistence, catalog, null, naming, profile, history, events, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeService(persistence, catalog, titleImages, null, profile, history, events, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeService(persistence, catalog, titleImages, naming, null, history, events, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeService(persistence, catalog, titleImages, naming, profile, null, events, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeService(persistence, catalog, titleImages, naming, profile, history, null, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeService(persistence, catalog, titleImages, naming, profile, history, events, null));
    }

    @Test
    void findsOperativesById() {
        Operative operative = existing();
        when(persistence.findById(operative.getId())).thenReturn(Optional.of(operative));

        assertThat(service.findById(operative.getId())).contains(operative);
    }

    @Test
    void activeLookupIgnoresRetiredOperatives() {
        Operative active = existing();
        Operative retired = existing().retire(CLOCK);
        when(persistence.findById(active.getId())).thenReturn(Optional.of(active));
        when(persistence.findById(retired.getId())).thenReturn(Optional.of(retired));

        assertThat(service.findActiveById(active.getId())).contains(active);
        assertThat(service.findActiveById(retired.getId())).isEmpty();
    }

    @Test
    void listsOperativesOfAnOwner() {
        Operative operative = existing();
        when(persistence.findByOwner(PLAYER_ID)).thenReturn(List.of(operative));

        assertThat(service.findByOwner(PLAYER_ID)).containsExactly(operative);
    }

    @Test
    void pagesOperativesOfAnOwner() {
        PageRequest request = new PageRequest(0, 50);
        Page<Operative> page = new Page<>(List.of(existing()), 0, 50, 1);
        when(persistence.findByOwner(PLAYER_ID, request)).thenReturn(page);

        assertThat(service.findByOwner(PLAYER_ID, request)).isSameAs(page);
    }

    @Test
    void pagesAllOperatives() {
        PageRequest request = new PageRequest(1, 10);
        Page<Operative> page = new Page<>(List.of(), 1, 10, 3);
        when(persistence.findAll(request)).thenReturn(page);

        assertThat(service.findAll(request)).isSameAs(page);
    }

    @Test
    void preparesNewOperativesForTheOwner() {
        Operative operative = service.newOperative(PLAYER_ID);

        assertThat(operative.getOwner()).isEqualTo(PLAYER_ID);
        assertThat(operative.getCreated()).isEqualTo(NOW);
        verifyNoInteractions(persistence);
    }

    @Test
    void privilegedCallersSaveEverything() {
        Operative changed = existing().toBuilder().xp(250).money(1000).notes("internal").build();
        when(persistence.save(eq(changed))).thenReturn(changed);

        assertThat(service.save(changed, ORGA)).isSameAs(changed);
    }

    @Test
    void privilegedCallersMayChangeForeignOperatives() {
        Operative foreign = existing().toBuilder().owner(SOMEONE_ID).build();
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));
        when(persistence.save(eq(foreign))).thenReturn(foreign);

        assertThat(service.save(foreign, ORGA)).isSameAs(foreign);
    }

    @Test
    void playersMayOnlyChangeTheirProfileOfExistingOperatives() {
        Operative original = existing();
        Operative tampered = original.toBuilder().name("Renamed").description("New description").cosm("aysle")
                .occupation("Pilot").portraitUrl("https://example.org/a.png")
                .xp(9999).money(9999).notes("forged").faction("hijacked").build();
        when(persistence.findById(original.getId())).thenReturn(Optional.of(original));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Operative saved = service.save(tampered, PLAYER);

        assertThat(saved.getName()).isEqualTo("Renamed");
        assertThat(saved.getDescription()).isEqualTo("New description");
        assertThat(saved.getCosm()).isEqualTo("aysle");
        assertThat(saved.getOccupation()).isEqualTo("Pilot");
        assertThat(saved.getPortraitUrl()).isEqualTo("https://example.org/a.png");
        assertThat(saved.getXp()).isEqualTo(original.getXp());
        assertThat(saved.getMoney()).isEqualTo(original.getMoney());
        assertThat(saved.getNotes()).isEqualTo(original.getNotes());
        assertThat(saved.getFaction()).isEqualTo(original.getFaction());
    }

    /**
     * Legacy bug: the former {@code protectKnightData} returned {@code null} for operatives not yet stored, so
     * players could not create operatives at all.
     */
    @Test
    void playersCreateNewOperativesWithoutPrivilegedData() {
        Operative fresh = service.newOperative(PLAYER_ID).toBuilder()
                .name("Quin")
                .xp(500)
                .money(10_000)
                .notes("forged")
                .build();
        when(persistence.findById(fresh.getId())).thenReturn(Optional.empty());
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Operative saved = service.save(fresh, PLAYER);

        assertThat(saved.getId()).isEqualTo(fresh.getId());
        assertThat(saved.getName()).isEqualTo("Quin");
        assertThat(saved.getOwner()).isEqualTo(PLAYER_ID);
        assertThat(saved.getXp()).isZero();
        assertThat(saved.getMoney()).isZero();
        assertThat(saved.getNotes()).isNull();
    }

    /** TR-010: nobody owns the pseudonymized operatives of the organisation, whatever the name of the user. */
    @Test
    void nobodyOwnsAPseudonymizedOperative() {
        OperativeCaller withoutProfile = new OperativeCaller("tester42", Set.of("PLAYER"));
        OperativeCaller sameNameOtherProfile = new OperativeCaller("tester42", Set.of("PLAYER"), SOMEONE_ID);
        Operative pseudonymized = existing().releaseToOrganisation(CLOCK);
        when(persistence.findById(pseudonymized.getId())).thenReturn(Optional.of(pseudonymized));
        Operative fresh = service.newOperative((UUID) null).toBuilder().name("Quin").build();

        for (OperativeCaller namesake : List.of(withoutProfile, sameNameOtherProfile, PLAYER)) {
            assertThatThrownBy(() -> service.save(FACTION,
                    pseudonymized.toBuilder().name("Reclaimed").build(), namesake))
                    .isInstanceOf(OperativeAccessDeniedException.class);
            assertThatThrownBy(() -> service.retire(FACTION, pseudonymized.getId(), namesake))
                    .isInstanceOf(OperativeAccessDeniedException.class);
            assertThatThrownBy(() -> service.save(fresh, namesake))
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }
        verify(persistence, never()).save(any());
    }

    @Test
    void theSameUserNameWithAnotherProfileIdOwnsNothing() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        OperativeCaller namesake = new OperativeCaller("tester42", Set.of("PLAYER"), SOMEONE_ID);

        assertThatThrownBy(() -> service.save(FACTION, stored, namesake))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void playersCreateOperativesWithoutIdAsNew() {
        Operative withoutId = Operative.builder().owner(PLAYER_ID).name("Quin").build();
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.save(withoutId, PLAYER).getName()).isEqualTo("Quin");
        verify(persistence, never()).findById(any());
    }

    @Test
    void playersMayNotSaveOperativesOfOthers() {
        Operative foreign = existing().toBuilder().owner(SOMEONE_ID).build();

        assertThatThrownBy(() -> service.save(foreign, PLAYER)).isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any());
    }

    /**
     * A player must not change a foreign operative by submitting its id together with the player's own namespace.
     */
    @Test
    void playersMayNotTakeOverForeignOperativesById() {
        Operative foreign = existing().toBuilder().owner(SOMEONE_ID).build();
        Operative forged = foreign.toBuilder().owner(PLAYER_ID).name("Hijacked").build();
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.save(forged, PLAYER)).isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void invalidOperativesAreNotSaved() {
        Operative invalid = existing().toBuilder().name("1 invalid").build();

        assertThatThrownBy(() -> service.save(invalid, ORGA))
                .isInstanceOfSatisfying(InvalidOperativeException.class,
                        exception -> assertThat(exception.getViolations()).isNotEmpty());
        verify(persistence, never()).save(any());
    }

    /**
     * Legacy bug: the former {@code retire} never persisted the retirement.
     */
    @Test
    void retiringPersistsTheRetirementOfTheStoredState() {
        Operative stored = existing();
        Operative tampered = stored.toBuilder().xp(9999).build();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Operative retired = service.retire(tampered, PLAYER);

        ArgumentCaptor<Operative> saved = ArgumentCaptor.forClass(Operative.class);
        verify(persistence).save(saved.capture());
        assertThat(saved.getValue().getDeleted()).isEqualTo(NOW);
        assertThat(saved.getValue().getXp()).isEqualTo(stored.getXp());
        assertThat(retired.isRetired()).isTrue();
    }

    @Test
    void retiringAnUnknownOperativeRetiresTheGivenOne() {
        Operative unknown = existing();
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.retire(unknown, PLAYER).isRetired()).isTrue();
    }

    @Test
    void retiringAnOperativeWithoutIdRetiresTheGivenOne() {
        Operative withoutId = existing().toBuilder().id(null).build();
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.retire(withoutId, PLAYER).isRetired()).isTrue();
        verify(persistence, never()).findById(any());
    }

    @Test
    void playersMayNotRetireForeignOperatives() {
        Operative foreign = existing().toBuilder().owner(SOMEONE_ID).build();
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.retire(foreign.toBuilder().owner(PLAYER_ID).build(), PLAYER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void ownersDeleteTheirOperativesByPseudonymizingThem() {
        Operative operative = existing().toBuilder().portraitUrl("/images/" + UUID.randomUUID()).build();
        when(persistence.findById(operative.getId())).thenReturn(Optional.of(operative));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.delete(operative, PLAYER);

        ArgumentCaptor<Operative> saved = ArgumentCaptor.forClass(Operative.class);
        verify(persistence).save(saved.capture());
        assertThat(saved.getValue().getOwner()).as("stays assigned to its player").isEqualTo(PLAYER_ID);
        assertThat(saved.getValue().isRetired()).isTrue();
        verify(portraits).delete(operative.getPortraitUrl(), PLAYER_ID);
        verify(persistence, never()).deleteById(any());
    }

    @Test
    void judgesAndAdminsDeleteForeignOperatives() {
        Operative foreign = existing().toBuilder().owner(SOMEONE_ID).build();
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.delete(foreign, JUDGE);
        service.delete(foreign, ADMIN);

        verify(persistence, org.mockito.Mockito.times(2)).save(any());
        verifyNoInteractions(portraits);
    }

    @Test
    void orgaMayNotDeleteForeignOperatives() {
        Operative foreign = existing().toBuilder().owner(SOMEONE_ID).build();
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.delete(foreign, ORGA)).isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.pseudonymize(FACTION, foreign.getId(), ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void deletingUnknownOperativesDoesNothing() {
        Operative unknown = existing();

        service.delete(unknown, PLAYER);
        service.delete(unknown.toBuilder().id(null).build(), PLAYER);

        verify(persistence, never()).save(any());
    }

    @Test
    void playersMayNotDeleteForeignOperatives() {
        Operative foreign = existing().toBuilder().owner(SOMEONE_ID).build();
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.delete(foreign.toBuilder().owner(PLAYER_ID).build(), PLAYER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any());
    }

    // ---- tenant scoped ----

    @Test
    void findsOperativesOnlyInTheirFaction() {
        Operative operative = existing();
        when(persistence.findById(operative.getId())).thenReturn(Optional.of(operative));

        assertThat(service.findById(FACTION, operative.getId())).contains(operative);
        assertThat(service.findById(OTHER_FACTION, operative.getId())).isEmpty();
    }

    @Test
    void theStoredOperativeDeterminesTheFactionOfARequest() {
        Operative operative = existing().toBuilder().faction(OTHER_FACTION).build();
        when(persistence.findById(operative.getId())).thenReturn(Optional.of(operative));

        assertThat(service.findByIdForRequest(operative.getId(), null)).contains(operative);
        assertThat(service.findByIdForRequest(operative.getId(), OTHER_FACTION)).contains(operative);
        // a request naming another (or an unknown) faction gets no hint that the operative exists
        assertThat(service.findByIdForRequest(operative.getId(), FACTION)).isEmpty();
        assertThat(service.findByIdForRequest(operative.getId(), "nobody")).isEmpty();
    }

    @Test
    void operativesOfUnconfiguredFactionsAndMissingOnesAreNotFoundForARequest() {
        Operative orphan = existing().toBuilder().faction("dissolved-faction").build();
        UUID missing = UUID.randomUUID();
        when(persistence.findById(orphan.getId())).thenReturn(Optional.of(orphan));
        when(persistence.findById(missing)).thenReturn(Optional.empty());

        assertThat(service.findByIdForRequest(orphan.getId(), null)).isEmpty();
        assertThat(service.findByIdForRequest(orphan.getId(), "dissolved-faction")).isEmpty();
        assertThat(service.findByIdForRequest(missing, null)).isEmpty();
    }

    @Test
    void searchesWithinTheFaction() {
        PageRequest request = new PageRequest(0, 20);
        OperativeFilter filter = new OperativeFilter("qu", "aysle", null, true);
        Page<Operative> page = new Page<>(List.of(existing()), 0, 20, 1);
        when(persistence.search(FACTION, filter, request)).thenReturn(page);

        assertThat(service.search(FACTION, filter, request)).isSameAs(page);
    }

    @Test
    void preparesNewOperativesForTheFaction() {
        Operative operative = service.newOperative(OTHER_FACTION, PLAYER_ID);

        assertThat(operative.getFaction()).isEqualTo(OTHER_FACTION);
        assertThat(operative.getOwner()).isEqualTo(PLAYER_ID);
        verifyNoInteractions(persistence);
    }

    @Test
    void savingInAnUnknownFactionFails() {
        assertThatThrownBy(() -> service.save("unknown", existing(), ORGA))
                .isInstanceOf(UnknownFactionException.class).hasMessageContaining("unknown");
        verify(persistence, never()).save(any());
    }

    @Test
    void newOperativesGetThePathFaction() {
        Operative fresh = service.newOperative(OTHER_FACTION, PLAYER_ID).toBuilder()
                .faction(FACTION).name("Quin").cosm("aysle").occupation("Pilot").xp(50).notes("forged").build();
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Operative player = service.save(OTHER_FACTION, fresh, PLAYER);
        Operative orga = service.save(OTHER_FACTION, fresh.toBuilder().owner(SOMEONE_ID).build(), ORGA);

        assertThat(player.getFaction()).isEqualTo(OTHER_FACTION);
        assertThat(player.getXp()).isZero();
        assertThat(player.getNotes()).isNull();
        assertThat(player.getOccupation()).isEqualTo("Pilot");
        assertThat(orga.getFaction()).isEqualTo(OTHER_FACTION);
        assertThat(orga.getXp()).isEqualTo(50);
        assertThat(orga.getOwner()).isEqualTo(SOMEONE_ID);
    }

    @Test
    void operativesOfOtherFactionsAreNotFoundWhenSaving() {
        Operative stored = existing().toBuilder().faction(OTHER_FACTION).build();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> service.save(FACTION, stored, ORGA)).isInstanceOf(OperativeNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void unknownCosmsAreRejectedInTheTenantScope() {
        Operative fresh = service.newOperative(FACTION, PLAYER_ID).toBuilder().name("Quin").cosm("narnia").build();
        Operative nullCosm = fresh.toBuilder().cosm(null).build();

        assertThatThrownBy(() -> service.save(FACTION, fresh, PLAYER))
                .isInstanceOfSatisfying(InvalidOperativeException.class, exception -> assertThat(
                        exception.violationCodes()).extracting(Violation::code)
                        .containsExactly(Violation.UNKNOWN_COSM));
        assertThatThrownBy(() -> service.save(FACTION, nullCosm, PLAYER))
                .isInstanceOfSatisfying(InvalidOperativeException.class, exception -> assertThat(
                        exception.violationCodes()).extracting(Violation::code)
                        .containsExactly(Violation.REQUIRED));
        verify(persistence, never()).save(any());
    }

    @Test
    void privilegedCallersKeepFactionNamespaceAndLifecycleOfExistingOperatives() {
        Operative stored = existing().toBuilder().deleted(NOW.minusDays(2)).build();
        Operative submitted = stored.toBuilder().faction("hijacked").owner(SOMEONE_ID).xp(777)
                .created(NOW).deleted(null).notes("changed").build();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Operative saved = service.save(FACTION, submitted, ORGA);

        assertThat(saved.getFaction()).isEqualTo(FACTION);
        assertThat(saved.getOwner()).isEqualTo(PLAYER_ID);
        assertThat(saved.getCreated()).isEqualTo(stored.getCreated());
        assertThat(saved.getDeleted()).isEqualTo(stored.getDeleted());
        assertThat(saved.getXp()).isEqualTo(777);
        assertThat(saved.getNotes()).isEqualTo("changed");
    }

    @Test
    void replacedPortraitsAreDeletedAfterSaving() {
        String oldPortrait = "/images/" + UUID.randomUUID();
        Operative stored = existing().toBuilder().portraitUrl(oldPortrait).build();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.save(FACTION, stored.toBuilder().portraitUrl("https://example.org/new.png").build(), PLAYER);
        service.save(FACTION, stored.toBuilder().portraitUrl(null).build(), PLAYER);

        verify(portraits, org.mockito.Mockito.times(2)).delete(oldPortrait, PLAYER_ID);
    }

    @Test
    void aPortraitIsStoredCanonicalAndAnotherSpellingOfItDeletesNothing() {
        String portrait = "/images/0000000a-000b-400c-800d-0000000000ce";
        Operative stored = existing().toBuilder().portraitUrl(portrait).build();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Operative saved = service.save(FACTION, stored.toBuilder()
                .portraitUrl("/images/0000000A-000B-400C-800D-0000000000CE").build(), PLAYER);

        assertThat(saved.getPortraitUrl()).isEqualTo(portrait);
        verifyNoInteractions(portraits);
    }

    @Test
    void aReplacedPortraitThatAnotherObjectUsesIsKept() {
        String portrait = "/images/0000000a-000b-400c-800d-0000000000cf";
        Operative stored = existing().toBuilder().portraitUrl(portrait).build();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(references.isReferenced(portrait)).thenReturn(true);

        service.save(FACTION, stored.toBuilder().portraitUrl(null).build(), PLAYER);
        service.pseudonymize(FACTION, stored.getId(), PLAYER);

        verifyNoInteractions(portraits);
    }

    @Test
    void replacedPortraitsAreDeletedOnBehalfOfTheOperativeOwnerNotThePrivilegedCaller() {
        String oldPortrait = "/images/" + UUID.randomUUID();
        Operative stored = existing().toBuilder().owner(SOMEONE_ID).portraitUrl(oldPortrait).build();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.save(FACTION, stored.toBuilder().portraitUrl(null).build(), ORGA);

        verify(portraits).delete(oldPortrait, SOMEONE_ID);
    }

    @Test
    void unchangedPortraitsAreKept() {
        String portrait = "/images/" + UUID.randomUUID();
        Operative stored = existing().toBuilder().portraitUrl(portrait).build();
        Operative withoutPortrait = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.findById(withoutPortrait.getId())).thenReturn(Optional.of(withoutPortrait));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.save(FACTION, stored, PLAYER);
        service.save(FACTION, withoutPortrait.toBuilder().portraitUrl("https://example.org/a.png").build(), PLAYER);

        verifyNoInteractions(portraits);
    }

    @Test
    void invalidReplacementsKeepTheOldPortrait() {
        Operative stored = existing().toBuilder().portraitUrl("/images/" + UUID.randomUUID()).build();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> service.save(FACTION, stored.toBuilder().portraitUrl("http://insecure").build(), PLAYER))
                .isInstanceOf(InvalidOperativeException.class);
        verifyNoInteractions(portraits);
    }

    @Test
    void retiringInAFactionPersistsTheRetirement() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.retire(FACTION, stored.getId(), PLAYER).getDeleted()).isEqualTo(NOW);
    }

    @Test
    void retiringOrPseudonymizingInTheWrongFactionIsNotFound() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> service.retire(OTHER_FACTION, stored.getId(), ORGA))
                .isInstanceOf(OperativeNotFoundException.class);
        assertThatThrownBy(() -> service.pseudonymize(OTHER_FACTION, stored.getId(), ORGA))
                .isInstanceOf(OperativeNotFoundException.class);
        assertThatThrownBy(() -> service.retire(FACTION, unknown, ORGA))
                .isInstanceOf(OperativeNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void foreignOperativesCanNotBeRetiredOrPseudonymizedByPlayers() {
        Operative foreign = existing().toBuilder().owner(SOMEONE_ID).build();
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.retire(FACTION, foreign.getId(), PLAYER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.pseudonymize(FACTION, foreign.getId(), OperativeCaller.anonymous()))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void pseudonymizingRemovesTheUploadedPortrait() {
        String portrait = "/images/" + UUID.randomUUID();
        Operative stored = existing().toBuilder().portraitUrl(portrait).description("secret").build();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Operative result = service.pseudonymize(FACTION, stored.getId(), PLAYER);

        assertThat(result.getOwner()).isEqualTo(PLAYER_ID);
        assertThat(result.getName()).isEqualTo("pseudonym-" + stored.getId().toString().replace("-", ""));
        assertThat(result.getPortraitUrl()).isNull();
        assertThat(result.getDescription()).isNull();
        assertThat(result.isRetired()).isTrue();
        assertThat(result.getFaction()).isEqualTo(FACTION);
        verify(portraits).delete(portrait, PLAYER_ID);
    }

    @Test
    void pseudonymizingWithoutPortraitDeletesNothing() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.pseudonymize(FACTION, stored.getId(), JUDGE);

        verifyNoInteractions(portraits);
    }

    // ---- the name is unique among the operatives of its owner ----

    @Test
    void aNewOperativeWithANameOfTheSameOwnerIsRejected() {
        Operative fresh = service.newOperative(PLAYER_ID).toBuilder().name("Quin-Sebastian").build();
        when(persistence.existsByOwnerAndName(eq(PLAYER_ID), eq("Quin-Sebastian"), any())).thenReturn(true);

        assertThatThrownBy(() -> service.save(fresh, PLAYER))
                .isInstanceOfSatisfying(InvalidOperativeException.class, exception ->
                        assertThat(exception.violationCodes())
                                .containsExactly(Violation.of("name", Violation.NAME_TAKEN)));
        verify(persistence, never()).save(any());
    }

    @Test
    void aNewOperativeWithTheNameOfAnotherOwnerIsSaved() {
        Operative fresh = service.newOperative(SOMEONE_ID).toBuilder().name("Quin-Sebastian").build();
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.save(fresh, ORGA).getName()).isEqualTo("Quin-Sebastian");
        verify(persistence).existsByOwnerAndName(eq(SOMEONE_ID), eq("Quin-Sebastian"), any());
    }

    @Test
    void renamingToAnotherNameOfTheSameOwnerIsRejectedForPlayersAndPrivilegedCallers() {
        Operative original = existing();
        Operative renamed = original.toBuilder().name("Taken-Name").build();
        when(persistence.findById(original.getId())).thenReturn(Optional.of(original));
        when(persistence.existsByOwnerAndName(PLAYER_ID, "Taken-Name", original.getId())).thenReturn(true);

        for (OperativeCaller caller : List.of(PLAYER, ORGA)) {
            assertThatThrownBy(() -> service.save(renamed, caller))
                    .isInstanceOfSatisfying(InvalidOperativeException.class, exception ->
                            assertThat(exception.violationCodes())
                                    .containsExactly(Violation.of("name", Violation.NAME_TAKEN)));
        }
        verify(persistence, never()).save(any());
    }

    @Test
    void renamingToAFreeNameIsSaved() {
        Operative original = existing();
        when(persistence.findById(original.getId())).thenReturn(Optional.of(original));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.save(original.toBuilder().name("Free-Name").build(), PLAYER).getName())
                .isEqualTo("Free-Name");
        verify(persistence).existsByOwnerAndName(PLAYER_ID, "Free-Name", original.getId());
    }

    @Test
    void anUnchangedNameIsNoConflictWithTheOperativeItself() {
        Operative original = existing();
        when(persistence.findById(original.getId())).thenReturn(Optional.of(original));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.save(original.toBuilder().description("Changed").build(), PLAYER);

        verify(persistence, never()).existsByOwnerAndName(any(), any(), any());
    }

    @Test
    void anOperativeWithoutOwnerHasNoNameConflict() {
        Operative ownerless = existing().toBuilder().owner(null).build();
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.save(ownerless, ORGA);

        verify(persistence, never()).existsByOwnerAndName(any(), any(), any());
    }

    @Test
    void anInvalidNameIsNotLookedUp() {
        Operative invalid = existing().toBuilder().name("1 invalid").build();

        assertThatThrownBy(() -> service.save(invalid, ORGA)).isInstanceOf(InvalidOperativeException.class);
        verify(persistence, never()).existsByOwnerAndName(any(), any(), any());
    }

    private static Operative existing() {
        return Operative.builder()
                .id(UUID.randomUUID())
                .owner(PLAYER_ID)
                .ownerName("tester42")
                .name("Quin-Sebastian")
                .xp(120)
                .money(400)
                .notes("Delphi Council internal")
                .created(NOW.minusDays(10))
                .modified(NOW.minusDays(1))
                .build();
    }

    // ---- history of the changes (ADR-053) ----

    private ArgumentCaptor<HistoryEntry> savedEntry() {
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(any());
        verify(historyPersistence).append(entry.capture());
        return entry;
    }

    @Test
    void creatingWritesTheEntryCreatedOperativeOrTheTextOfTheUser() {
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        Operative fresh = service.newOperative(FACTION, PLAYER_ID).toBuilder().name("Quin-Fresh").build();

        Operative saved = service.save(FACTION, fresh, PLAYER);

        HistoryEntry entry = savedEntry().getValue();
        assertThat(entry.getData()).isEqualTo("Created operative");
        assertThat(entry.getType()).isEqualTo(HistoryType.PUBLIC);
        assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.OPERATIVE);
        assertThat(entry.getOwnerId()).isEqualTo(saved.getId());
        assertThat(entry.getCreator()).isEqualTo(PLAYER_ID);
        assertThat(entry.getCreated()).isEqualTo(NOW);
    }

    @Test
    void theTextOfTheUserReplacesTheDefault() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.save(FACTION, stored.toBuilder().name("Quin-Renamed").build(), " Renamed after a ruling ", PLAYER);

        assertThat(savedEntry().getValue().getData()).isEqualTo("Renamed after a ruling");
    }

    @Test
    void modifyingWithoutTextWritesModifiedOperative() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.save(FACTION, stored.toBuilder().name("Quin-Renamed").build(), "  ", PLAYER);

        assertThat(savedEntry().getValue().getData()).isEqualTo("Modified operative");
    }

    @Test
    void aTooLongTextStoresNothing() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> service.save(FACTION, stored, "x".repeat(5001), PLAYER))
                .isInstanceOf(InvalidOperativeException.class)
                .satisfies(error -> assertThat(((InvalidOperativeException) error).violationCodes())
                        .containsExactly(Violation.of("historyEntry", Violation.LENGTH, 1, 5000)));
        verify(persistence, never()).save(any());
    }

    @Test
    void retiringAndPseudonymizingWriteTheirEntries() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.retire(FACTION, stored.getId(), PLAYER);
        service.pseudonymize(FACTION, stored.getId(), JUDGE);

        ArgumentCaptor<HistoryEntry> written = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence, org.mockito.Mockito.times(2)).save(any());
        verify(historyPersistence, org.mockito.Mockito.times(2)).append(written.capture());
        HistoryEntry retired = written.getAllValues().get(0);
        assertThat(retired.getData()).isEqualTo("Retired operative");
        assertThat(retired.getCreator()).isEqualTo(PLAYER_ID);
        HistoryEntry deleted = written.getAllValues().get(1);
        verify(historyPersistence, never()).pseudonymize(any());
        assertThat(deleted.getData()).isEqualTo("Deleted operative");
        assertThat(deleted.getCreator()).isEqualTo(JUDGE_ID);
    }

    @Test
    void theOwnerReactivatesTheRetiredOperativeWithARestoreEntry() {
        Operative stored = existing().retire(Clock.offset(CLOCK, java.time.Duration.ofDays(-1)));
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Operative active = service.reactivate(FACTION, stored.getId(), PLAYER);

        assertThat(active.isRetired()).isFalse();
        assertThat(active.getModified()).isEqualTo(NOW);
        assertThat(active.getName()).isEqualTo(stored.getName());
        assertThat(active.getOwner()).isEqualTo(PLAYER_ID);
        ArgumentCaptor<Operative> saved = ArgumentCaptor.forClass(Operative.class);
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(saved.capture());
        verify(historyPersistence).append(entry.capture());
        assertThat(saved.getValue().getDeleted()).isNull();
        assertThat(entry.getValue().getData()).isEqualTo("Restored operative");
        assertThat(entry.getValue().getCreator()).isEqualTo(PLAYER_ID);
        assertThat(entry.getValue().getOwnerId()).isEqualTo(stored.getId());
        assertThat(entry.getValue().getType()).isEqualTo(HistoryType.PUBLIC);
    }

    @Test
    void judgesAndAdminsReactivateEveryRetiredOperative() {
        Operative stored = existing().toBuilder().owner(SOMEONE_ID).build().retire(CLOCK);
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        for (OperativeCaller caller : List.of(JUDGE, ADMIN)) {
            assertThat(service.reactivate(FACTION, stored.getId(), caller).isRetired()).isFalse();
        }
        verify(persistence, org.mockito.Mockito.times(2)).save(any());
    }

    @Test
    void othersMayNotReactivateAnOperative() {
        Operative stored = existing().toBuilder().owner(SOMEONE_ID).build().retire(CLOCK);
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        OperativeCaller commander = new OperativeCaller("commander", Set.of("COMMANDER"), UUID.randomUUID());

        for (OperativeCaller caller : List.of(PLAYER, ORGA, commander, OperativeCaller.anonymous())) {
            assertThatThrownBy(() -> service.reactivate(FACTION, stored.getId(), caller))
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }
        verify(persistence, never()).save(any());
    }

    @Test
    void reactivatingAMissingOrForeignOperativeIsNotFound() {
        Operative stored = existing().retire(CLOCK);
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> service.reactivate(OTHER_FACTION, stored.getId(), ORGA))
                .isInstanceOf(OperativeNotFoundException.class);
        assertThatThrownBy(() -> service.reactivate(FACTION, unknown, ORGA))
                .isInstanceOf(OperativeNotFoundException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void judgesAndAdminsReactivateAPseudonymizedOperative() {
        Operative stored = existing().pseudonymize(CLOCK);
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        for (OperativeCaller caller : List.of(JUDGE, ADMIN)) {
            Operative active = service.reactivate(FACTION, stored.getId(), caller);

            assertThat(active.isRetired()).isFalse();
            assertThat(active.isFrozen()).isFalse();
            assertThat(active.getOwner()).as("stays with its owner").isEqualTo(PLAYER_ID);
            assertThat(active.getName()).isEqualTo(stored.getName());
        }
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence, org.mockito.Mockito.times(2)).save(any());
        verify(historyPersistence, org.mockito.Mockito.times(2)).append(entry.capture());
        assertThat(entry.getAllValues()).extracting(HistoryEntry::getData)
                .containsExactly("Restored operative", "Restored operative");
    }

    @Test
    void theOwnerReactivatesTheOwnPseudonymizedOperativeAndGivesItNewData() {
        Operative stored = existing().pseudonymize(CLOCK);
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Operative active = service.reactivate(FACTION, stored.getId(), PLAYER);

        assertThat(active.isRetired()).isFalse();
        assertThat(active.getOwner()).isEqualTo(PLAYER_ID);
        assertThat(active.getName()).isEqualTo(stored.getName());
        assertThat(active.getDescription()).as("not restored").isNull();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(active));
        Operative renamed = service.save(FACTION, active.toBuilder().name("Quin-Again").description("New").build(),
                PLAYER);
        assertThat(renamed.getName()).isEqualTo("Quin-Again");
        assertThat(renamed.getDescription()).isEqualTo("New");
        assertThat(renamed.isPseudonymized()).isFalse();
    }

    @Test
    void anOwnerlessPseudonymizedOperativeIsReactivatedByNeitherOrgaNorPlayers() {
        Operative stored = existing().releaseToOrganisation(CLOCK);
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));

        // Its former owner owns nothing anymore and gets the answer of every other player.
        for (OperativeCaller caller : List.of(ORGA, PLAYER)) {
            assertThatThrownBy(() -> service.reactivate(FACTION, stored.getId(), caller))
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }
        verify(persistence, never()).save(any());
    }

    /** The time of the assignment limits what the owner reads in the history (ADR-053), so nobody changes it. */
    @Test
    void savingNeverChangesTheTimeOfTheAssignment() {
        Operative stored = existing().toBuilder().ownerSince(NOW.minusDays(2)).build();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        for (OperativeCaller caller : List.of(PLAYER, ORGA)) {
            assertThat(service.save(FACTION, stored.toBuilder().ownerSince(null).build(), caller).getOwnerSince())
                    .isEqualTo(NOW.minusDays(2));
        }
        Operative fresh = service.newOperative(FACTION, PLAYER_ID).toBuilder().name("Quin-Fresh")
                .ownerSince(NOW.minusDays(9)).build();
        for (OperativeCaller caller : List.of(PLAYER, new OperativeCaller("orga", Set.of("ORGA"), PLAYER_ID))) {
            assertThat(service.save(FACTION, fresh, caller).getOwnerSince()).as("the time of the creation")
                    .isEqualTo(fresh.getCreated());
        }
        Operative organisation = service.newOperative(FACTION, null).toBuilder().name("Quin-Nobody").ownerSince(NOW)
                .build();
        assertThat(service.save(FACTION, organisation, ORGA).getOwnerSince()).as("nobody owns it").isNull();
    }

    /** The erasure belongs to the deletion, whoever deletes; it concerns the present owner only (ADR-041). */
    @Test
    void theDeletionErasesTheTextsOfTheOwnerItselfAndPublishesNoEventForIt() {
        for (OperativeCaller caller : List.of(PLAYER, JUDGE, ADMIN)) {
            Operative stored = existing();
            UUID typed = UUID.randomUUID();
            when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
            when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
            when(historyPersistence.findByCreator(any(), eq(stored.getId()), eq(PLAYER_ID))).thenReturn(List.of(
                    HistoryEntry.builder().id(typed).data("Renamed from Old Name").build()));
            int before = events.all.size();

            service.pseudonymize(FACTION, stored.getId(), caller);

            verify(historyPersistence).replaceTexts(List.of(typed), HistoryEntry.ERASED_DATA, NOW);
            assertThat(events.all).hasSize(before + 1);
        }
    }

    @Test
    void nobodyGivesAnOperativeAPseudonymAsName() {
        Operative stored = existing();
        String pseudonym = stored.pseudonymize(CLOCK).getName();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));

        for (OperativeCaller caller : List.of(PLAYER, ORGA, ADMIN)) {
            assertThatThrownBy(() -> service.save(FACTION, stored.toBuilder().name(pseudonym).build(), caller))
                    .isInstanceOfSatisfying(InvalidOperativeException.class, invalid -> assertThat(
                            invalid.violationCodes()).containsExactly(
                            Violation.of("name", Violation.RESERVED, "pseudonym-")));
        }
        Operative fresh = service.newOperative(FACTION, PLAYER_ID).toBuilder().name("Pseudonym-Quin").build();
        assertThatThrownBy(() -> service.save(FACTION, fresh, PLAYER)).isInstanceOf(InvalidOperativeException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void aFrozenOperativeRefusesEveryChangeButTheReactivation() {
        Operative stored = existing().pseudonymize(CLOCK);
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        Operative renamed = stored.toBuilder().name("Renamed").build();

        for (OperativeCaller caller : List.of(PLAYER, ORGA, ADMIN)) {
            assertThatThrownBy(() -> service.save(FACTION, renamed, caller))
                    .isInstanceOf(OperativePseudonymizedException.class);
            assertThatThrownBy(() -> service.save(FACTION, renamed, "Synthetic rename", caller))
                    .isInstanceOf(OperativePseudonymizedException.class);
            assertThatThrownBy(() -> service.save(renamed, caller))
                    .isInstanceOf(OperativePseudonymizedException.class);
            assertThatThrownBy(() -> service.retire(FACTION, stored.getId(), caller))
                    .isInstanceOf(OperativePseudonymizedException.class);
            assertThatThrownBy(() -> service.retire(renamed, caller))
                    .isInstanceOf(OperativePseudonymizedException.class)
                    .hasMessageContaining(stored.getId().toString());
        }
        for (OperativeCaller caller : List.of(PLAYER, JUDGE, ADMIN)) {
            assertThatThrownBy(() -> service.pseudonymize(FACTION, stored.getId(), caller))
                    .isInstanceOf(OperativePseudonymizedException.class);
            assertThatThrownBy(() -> service.delete(stored, caller))
                    .isInstanceOf(OperativePseudonymizedException.class);
        }
        verify(persistence, never()).save(any());
        verify(persistence, never()).save(any());
    }

    @Test
    void aReactivatedPseudonymizedOperativeIsChangedUnderTheNormalRules() {
        Operative active = existing().pseudonymize(CLOCK).reactivate(CLOCK);
        when(persistence.findById(active.getId())).thenReturn(Optional.of(active));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.save(FACTION, active.toBuilder().occupation("Pilot").build(), ORGA).getOccupation())
                .isEqualTo("Pilot");
        assertThat(service.retire(FACTION, active.getId(), ADMIN).isFrozen()).as("retired again").isTrue();
        assertThatThrownBy(() -> service.save(FACTION, active.toBuilder().occupation("Pilot").build(), JUDGE))
                .as("editing keeps its rule: owner, ORGA, ADMIN").isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void anActiveOperativeStaysAsItIsWithoutAnEntry() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));

        assertThat(service.reactivate(FACTION, stored.getId(), PLAYER)).isSameAs(stored);
        verify(persistence, never()).save(any());
        verifyNoInteractions(historyPersistence);
    }

    @Test
    void aFailedReactivationReachesTheCaller() {
        Operative stored = existing().retire(CLOCK);
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenThrow(new IllegalStateException("database down"));

        assertThatThrownBy(() -> service.reactivate(FACTION, stored.getId(), PLAYER))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("database down");
    }

    @Test
    void theEntryOfAnOwnersPseudonymizationNamesItsCreatorByTheIdOnly() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.pseudonymize(FACTION, stored.getId(), PLAYER);

        ArgumentCaptor<HistoryEntry> deleted = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(any());
        verify(historyPersistence).append(deleted.capture());
        assertThat(deleted.getValue().getCreator()).isEqualTo(PLAYER_ID);
        assertThat(deleted.getValue().getData()).doesNotContain("tester42");
    }

    // ---- domain events (ADR-053): no use case skips its event ----

    @Test
    void creatingPublishesACreatedEventAndChangingAnUpdatedEvent() {
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        Operative fresh = service.newOperative(FACTION, PLAYER_ID).toBuilder().name("Quin-Fresh").build();

        Operative created = service.save(FACTION, fresh, " SYN text ", PLAYER);

        OperativeEvent createdEvent = EventAsserts.assertEvent(events.single(OperativeEvent.class),
                DcisChange.CREATED, PLAYER_ID, " SYN text ",
                HistoryEntries.change(HistoryOwner.of(created), HistoryAction.CREATED));
        assertThat(createdEvent.operative()).isEqualTo(created);

        when(persistence.findById(created.getId())).thenReturn(Optional.of(created));
        Operative changed = service.save(FACTION, created.toBuilder().name("Quin-Renamed").build(), null, PLAYER);

        assertThat(events.history(OperativeEvent.class)).hasSize(2);
        OperativeEvent changedEvent = EventAsserts.assertEvent(events.history(OperativeEvent.class).getLast(),
                DcisChange.UPDATED, PLAYER_ID, null,
                HistoryEntries.change(HistoryOwner.of(changed), HistoryAction.MODIFIED));
        assertThat(changedEvent.operative().getName()).isEqualTo("Quin-Renamed");
    }

    @Test
    void retiringPublishesADeletedEventAndReactivatingAnUpdatedEvent() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.retire(FACTION, stored.getId(), PLAYER);

        OperativeEvent retired = EventAsserts.assertEvent(events.single(OperativeEvent.class), DcisChange.DELETED,
                PLAYER_ID, null, HistoryEntries.change(HistoryOwner.of(stored), HistoryAction.RETIRED));
        assertThat(retired.operative().isRetired()).isTrue();

        when(persistence.findById(stored.getId())).thenReturn(Optional.of(retired.operative()));
        service.reactivate(FACTION, stored.getId(), PLAYER);

        assertThat(events.history(OperativeEvent.class)).hasSize(2);
        OperativeEvent reactivated = EventAsserts.assertEvent(events.history(OperativeEvent.class).getLast(),
                DcisChange.UPDATED, PLAYER_ID, null,
                HistoryEntries.change(HistoryOwner.of(stored), HistoryAction.RESTORED));
        assertThat(reactivated.operative().isRetired()).isFalse();
    }

    @Test
    void theOperativeFormOfRetireAndDeletePublishesTheSameEvents() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.retire(stored, PLAYER);
        service.delete(stored, PLAYER);

        assertThat(events.history(OperativeEvent.class)).extracting(OperativeEvent::change)
                .containsExactly(DcisChange.DELETED, DcisChange.UPDATED);
    }

    @Test
    void thePseudonymizationByTheOwnerPublishesAnUpdatedEventThatKeepsTheOwner() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.pseudonymize(FACTION, stored.getId(), PLAYER);

        OperativeEvent event = EventAsserts.assertEvent(events.single(OperativeEvent.class), DcisChange.UPDATED,
                PLAYER_ID, null, HistoryEntries.change(HistoryOwner.of(stored), HistoryAction.DELETED));
        assertThat(event.operative().getOwner()).isEqualTo(PLAYER_ID);
        assertThat(event.operative().isPseudonymized()).isTrue();
        assertThat(event.operative().isRetired()).isTrue();
        verify(historyPersistence, never()).pseudonymize(any());
    }

    @Test
    void thePseudonymizationByAJudgeNamesTheJudgeAsActor() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.pseudonymize(FACTION, stored.getId(), JUDGE);

        EventAsserts.assertEvent(events.single(OperativeEvent.class), DcisChange.UPDATED, JUDGE_ID, null,
                HistoryEntries.change(HistoryOwner.of(stored), HistoryAction.DELETED));
    }

    @Test
    void aRefusedUseCasePublishesNoEvent() {
        Operative foreign = existing().toBuilder().owner(SOMEONE_ID).build();
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.retire(FACTION, foreign.getId(), PLAYER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.pseudonymize(FACTION, foreign.getId(), PLAYER))
                .isInstanceOf(OperativeAccessDeniedException.class);

        assertThat(events.all).isEmpty();
    }

    private static String capitalized(final String word) {
        return Character.toUpperCase(word.charAt(0)) + word.substring(1);
    }

    @Test
    void listsTheOperativesOfAnOwnerWithinTheFaction() {
        PageRequest request = new PageRequest(0, 20);
        Page<Operative> page = new Page<>(List.of(existing()), 0, 20, 1);
        when(persistence.findByOwner(FACTION, PLAYER_ID, request)).thenReturn(page);

        assertThat(service.findByOwner(FACTION, PLAYER_ID, request)).isSameAs(page);
    }
}
