/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.core.domain.rules.SuccessState;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.PersonnelFileEntry;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPseudonymization;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeHistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.OperativeNamingPolicy;
import de.paladinsinn.torg.dcis.domain.model.OperativeProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportEntry;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OperativeServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-12T10:15:30Z"), ZoneOffset.UTC);
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);
    private static final OperativeCaller PLAYER = new OperativeCaller("tester42", Set.of("PLAYER"));
    private static final OperativeCaller ORGA = new OperativeCaller("orga-member", Set.of("ORGA"));

    private static final String FACTION = "delphi-council";
    private static final String OTHER_FACTION = "other-faction";

    @Mock
    private OperativePersistencePort persistence;
    @Mock
    private OperativePortraitPort portraits;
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

    @BeforeEach
    void setUp() {
        history = new HistoryService(historyPersistence, TEXTS, CLOCK);
        service = new OperativeService(persistence, catalog, portraits, new OperativeNamingPolicy(),
                new OperativeProfilePolicy(), history, CLOCK);
    }

    @Test
    void requiresAllCollaborators() {
        OperativeNamingPolicy naming = new OperativeNamingPolicy();
        OperativeProfilePolicy profile = new OperativeProfilePolicy();

        assertThatNullPointerException().isThrownBy(
                () -> new OperativeService(null, catalog, portraits, naming, profile, history, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeService(persistence, null, portraits, naming, profile, history, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeService(persistence, catalog, null, naming, profile, history, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeService(persistence, catalog, portraits, null, profile, history, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeService(persistence, catalog, portraits, naming, null, history, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeService(persistence, catalog, portraits, naming, profile, null, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeService(persistence, catalog, portraits, naming, profile, history, null));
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
        when(persistence.findByNameSpace("tester42")).thenReturn(List.of(operative));

        assertThat(service.findByOwner("tester42")).containsExactly(operative);
    }

    @Test
    void pagesOperativesOfAnOwner() {
        PageRequest request = new PageRequest(0, 50);
        Page<Operative> page = new Page<>(List.of(existing()), 0, 50, 1);
        when(persistence.findByNameSpace("tester42", request)).thenReturn(page);

        assertThat(service.findByOwner("tester42", request)).isSameAs(page);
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
        Operative operative = service.newOperative("tester42");

        assertThat(operative.getNameSpace()).isEqualTo("tester42");
        assertThat(operative.getCreated()).isEqualTo(NOW);
        verifyNoInteractions(persistence);
    }

    @Test
    void privilegedCallersSaveEverything() {
        Operative changed = existing().toBuilder().xp(250).money(1000).notes("internal").build();
        when(persistence.save(eq(changed), any())).thenReturn(changed);

        assertThat(service.save(changed, ORGA)).isSameAs(changed);
    }

    @Test
    void privilegedCallersMayChangeForeignOperatives() {
        Operative foreign = existing().toBuilder().nameSpace("someone-else").build();
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));
        when(persistence.save(eq(foreign), any())).thenReturn(foreign);

        assertThat(service.save(foreign, ORGA)).isSameAs(foreign);
    }

    @Test
    void playersMayOnlyChangeTheirProfileOfExistingOperatives() {
        Operative original = existing();
        Operative tampered = original.toBuilder().name("Renamed").description("New description").cosm("aysle")
                .occupation("Pilot").portraitUrl("https://example.org/a.png")
                .xp(9999).money(9999).notes("forged").faction("hijacked").build();
        when(persistence.findById(original.getId())).thenReturn(Optional.of(original));
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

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
        Operative fresh = service.newOperative("tester42").toBuilder()
                .name("Quin")
                .xp(500)
                .money(10_000)
                .notes("forged")
                .historyEntry(OperativeHistoryEntry.builder().missionName("forged").success(SuccessState.GOOD).build())
                .build();
        when(persistence.findById(fresh.getId())).thenReturn(Optional.empty());
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        Operative saved = service.save(fresh, PLAYER);

        assertThat(saved.getId()).isEqualTo(fresh.getId());
        assertThat(saved.getName()).isEqualTo("Quin");
        assertThat(saved.getNameSpace()).isEqualTo("tester42");
        assertThat(saved.getXp()).isZero();
        assertThat(saved.getMoney()).isZero();
        assertThat(saved.getNotes()).isNull();
        assertThat(saved.getHistory()).isEmpty();
    }

    @Test
    void playersCreateNewOperativesWithoutReportsLikeWithoutMissions() {
        Operative fresh = service.newOperative("tester42").toBuilder()
                .name("Quin-Reports")
                .reportEntry(OperativeReportEntry.builder().reportName("forged").success(SuccessState.GOOD).build())
                .build();
        when(persistence.findById(fresh.getId())).thenReturn(Optional.empty());
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.save(fresh, PLAYER).getReports()).isEmpty();
        assertThat(service.save(fresh, ORGA).getReports()).hasSize(1);
    }

    /** TR-010: a user named like the pseudonym namespace must not take over pseudonymized operatives. */
    @Test
    void aUserNamedLikeThePseudonymNamespaceCanNotUseIt() {
        OperativeCaller namesake = new OperativeCaller(Operative.PSEUDONYM_NAMESPACE, Set.of("PLAYER"));
        Operative pseudonymized = existing().pseudonymize(CLOCK);
        when(persistence.findById(pseudonymized.getId())).thenReturn(Optional.of(pseudonymized));
        Operative fresh = service.newOperative(Operative.PSEUDONYM_NAMESPACE).toBuilder().name("Quin").build();

        assertThatThrownBy(() -> service.save(FACTION, pseudonymized.toBuilder().name("Reclaimed").build(), namesake))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.retire(FACTION, pseudonymized.getId(), namesake))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.save(fresh, namesake)).isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void playersCreateOperativesWithoutIdAsNew() {
        Operative withoutId = Operative.builder().nameSpace("tester42").name("Quin").build();
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.save(withoutId, PLAYER).getName()).isEqualTo("Quin");
        verify(persistence, never()).findById(any());
    }

    @Test
    void playersMayNotSaveOperativesOfOthers() {
        Operative foreign = existing().toBuilder().nameSpace("someone-else").build();

        assertThatThrownBy(() -> service.save(foreign, PLAYER)).isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any(), any());
    }

    /**
     * A player must not change a foreign operative by submitting its id together with the player's own namespace.
     */
    @Test
    void playersMayNotTakeOverForeignOperativesById() {
        Operative foreign = existing().toBuilder().nameSpace("someone-else").build();
        Operative forged = foreign.toBuilder().nameSpace("tester42").name("Hijacked").build();
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.save(forged, PLAYER)).isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void invalidOperativesAreNotSaved() {
        Operative invalid = existing().toBuilder().name("1 invalid").build();

        assertThatThrownBy(() -> service.save(invalid, ORGA))
                .isInstanceOfSatisfying(InvalidOperativeException.class,
                        exception -> assertThat(exception.getViolations()).isNotEmpty());
        verify(persistence, never()).save(any(), any());
    }

    /**
     * Legacy bug: the former {@code retire} never persisted the retirement.
     */
    @Test
    void retiringPersistsTheRetirementOfTheStoredState() {
        Operative stored = existing();
        Operative tampered = stored.toBuilder().xp(9999).build();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        Operative retired = service.retire(tampered, PLAYER);

        ArgumentCaptor<Operative> saved = ArgumentCaptor.forClass(Operative.class);
        verify(persistence).save(saved.capture(), any());
        assertThat(saved.getValue().getDeleted()).isEqualTo(NOW);
        assertThat(saved.getValue().getXp()).isEqualTo(stored.getXp());
        assertThat(retired.isRetired()).isTrue();
    }

    @Test
    void retiringAnUnknownOperativeRetiresTheGivenOne() {
        Operative unknown = existing();
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.retire(unknown, PLAYER).isRetired()).isTrue();
    }

    @Test
    void retiringAnOperativeWithoutIdRetiresTheGivenOne() {
        Operative withoutId = existing().toBuilder().id(null).build();
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.retire(withoutId, PLAYER).isRetired()).isTrue();
        verify(persistence, never()).findById(any());
    }

    @Test
    void playersMayNotRetireForeignOperatives() {
        Operative foreign = existing().toBuilder().nameSpace("someone-else").build();
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.retire(foreign.toBuilder().nameSpace("tester42").build(), PLAYER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void ownersDeleteTheirOperativesByPseudonymizingThem() {
        Operative operative = existing().toBuilder().portraitUrl("/images/" + UUID.randomUUID()).build();
        when(persistence.findById(operative.getId())).thenReturn(Optional.of(operative));
        when(persistence.pseudonymize(any(), any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.delete(operative, PLAYER);

        ArgumentCaptor<Operative> saved = ArgumentCaptor.forClass(Operative.class);
        verify(persistence).pseudonymize(saved.capture(), any(), any());
        assertThat(saved.getValue().getNameSpace()).isEqualTo("torganized-play");
        assertThat(saved.getValue().isRetired()).isTrue();
        verify(portraits).delete(operative.getPortraitUrl(), "tester42");
        verify(persistence, never()).deleteById(any());
    }

    @Test
    void privilegedCallersDeleteForeignOperatives() {
        Operative foreign = existing().toBuilder().nameSpace("someone-else").build();
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));
        when(persistence.pseudonymize(any(), any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.delete(foreign, ORGA);

        verify(persistence).pseudonymize(any(), any(), any());
        verifyNoInteractions(portraits);
    }

    @Test
    void deletingUnknownOperativesDoesNothing() {
        Operative unknown = existing();

        service.delete(unknown, PLAYER);
        service.delete(unknown.toBuilder().id(null).build(), PLAYER);

        verify(persistence, never()).pseudonymize(any(), any(), any());
    }

    @Test
    void playersMayNotDeleteForeignOperatives() {
        Operative foreign = existing().toBuilder().nameSpace("someone-else").build();
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.delete(foreign.toBuilder().nameSpace("tester42").build(), PLAYER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).pseudonymize(any(), any(), any());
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
        Operative operative = service.newOperative(OTHER_FACTION, "tester42");

        assertThat(operative.getFaction()).isEqualTo(OTHER_FACTION);
        assertThat(operative.getNameSpace()).isEqualTo("tester42");
        verifyNoInteractions(persistence);
    }

    @Test
    void savingInAnUnknownFactionFails() {
        assertThatThrownBy(() -> service.save("unknown", existing(), ORGA))
                .isInstanceOf(UnknownFactionException.class).hasMessageContaining("unknown");
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void newOperativesGetThePathFaction() {
        Operative fresh = service.newOperative(OTHER_FACTION, "tester42").toBuilder()
                .faction(FACTION).name("Quin").cosm("aysle").occupation("Pilot").xp(50).notes("forged").build();
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        Operative player = service.save(OTHER_FACTION, fresh, PLAYER);
        Operative orga = service.save(OTHER_FACTION, fresh.toBuilder().nameSpace("someone").build(), ORGA);

        assertThat(player.getFaction()).isEqualTo(OTHER_FACTION);
        assertThat(player.getXp()).isZero();
        assertThat(player.getNotes()).isNull();
        assertThat(player.getOccupation()).isEqualTo("Pilot");
        assertThat(orga.getFaction()).isEqualTo(OTHER_FACTION);
        assertThat(orga.getXp()).isEqualTo(50);
        assertThat(orga.getNameSpace()).isEqualTo("someone");
    }

    @Test
    void operativesOfOtherFactionsAreNotFoundWhenSaving() {
        Operative stored = existing().toBuilder().faction(OTHER_FACTION).build();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> service.save(FACTION, stored, ORGA)).isInstanceOf(OperativeNotFoundException.class);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void unknownCosmsAreRejectedInTheTenantScope() {
        Operative fresh = service.newOperative(FACTION, "tester42").toBuilder().name("Quin").cosm("narnia").build();
        Operative nullCosm = fresh.toBuilder().cosm(null).build();

        assertThatThrownBy(() -> service.save(FACTION, fresh, PLAYER))
                .isInstanceOfSatisfying(InvalidOperativeException.class, exception -> assertThat(
                        exception.violationCodes()).extracting(Violation::code)
                        .containsExactly(Violation.UNKNOWN_COSM));
        assertThatThrownBy(() -> service.save(FACTION, nullCosm, PLAYER))
                .isInstanceOfSatisfying(InvalidOperativeException.class, exception -> assertThat(
                        exception.violationCodes()).extracting(Violation::code)
                        .containsExactly(Violation.REQUIRED));
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void privilegedCallersKeepFactionNamespaceAndLifecycleOfExistingOperatives() {
        Operative stored = existing().toBuilder().deleted(NOW.minusDays(2)).build();
        Operative submitted = stored.toBuilder().faction("hijacked").nameSpace("someone-else").xp(777)
                .created(NOW).deleted(null).notes("changed").build();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        Operative saved = service.save(FACTION, submitted, ORGA);

        assertThat(saved.getFaction()).isEqualTo(FACTION);
        assertThat(saved.getNameSpace()).isEqualTo("tester42");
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
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.save(FACTION, stored.toBuilder().portraitUrl("https://example.org/new.png").build(), PLAYER);
        service.save(FACTION, stored.toBuilder().portraitUrl(null).build(), PLAYER);

        verify(portraits, org.mockito.Mockito.times(2)).delete(oldPortrait, "tester42");
    }

    @Test
    void replacedPortraitsAreDeletedOnBehalfOfTheOperativeOwnerNotThePrivilegedCaller() {
        String oldPortrait = "/images/" + UUID.randomUUID();
        Operative stored = existing().toBuilder().nameSpace("someone-else").portraitUrl(oldPortrait).build();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.save(FACTION, stored.toBuilder().portraitUrl(null).build(), ORGA);

        verify(portraits).delete(oldPortrait, "someone-else");
    }

    @Test
    void unchangedPortraitsAreKept() {
        String portrait = "/images/" + UUID.randomUUID();
        Operative stored = existing().toBuilder().portraitUrl(portrait).build();
        Operative withoutPortrait = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.findById(withoutPortrait.getId())).thenReturn(Optional.of(withoutPortrait));
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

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
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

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
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void foreignOperativesCanNotBeRetiredOrPseudonymizedByPlayers() {
        Operative foreign = existing().toBuilder().nameSpace("someone-else").build();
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
        when(persistence.pseudonymize(any(), any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        Operative result = service.pseudonymize(FACTION, stored.getId(), PLAYER);

        assertThat(result.getNameSpace()).isEqualTo("torganized-play");
        assertThat(result.getName()).isEqualTo("pseudonym-" + stored.getId().toString().replace("-", ""));
        assertThat(result.getPortraitUrl()).isNull();
        assertThat(result.getDescription()).isNull();
        assertThat(result.isRetired()).isTrue();
        assertThat(result.getFaction()).isEqualTo(FACTION);
        verify(portraits).delete(portrait, "tester42");
    }

    @Test
    void pseudonymizingWithoutPortraitDeletesNothing() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.pseudonymize(any(), any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.pseudonymize(FACTION, stored.getId(), ORGA);

        verifyNoInteractions(portraits);
    }

    private static Operative existing() {
        return Operative.builder()
                .id(UUID.randomUUID())
                .nameSpace("tester42")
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
        verify(persistence).save(any(), entry.capture());
        return entry;
    }

    @Test
    void creatingWritesTheEntryCreatedOperativeOrTheTextOfTheUser() {
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));
        Operative fresh = service.newOperative(FACTION, "tester42").toBuilder().name("Quin-Fresh").build();

        Operative saved = service.save(FACTION, fresh, PLAYER);

        HistoryEntry entry = savedEntry().getValue();
        assertThat(entry.getData()).isEqualTo("Created operative");
        assertThat(entry.getType()).isEqualTo(HistoryType.PUBLIC);
        assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.OPERATIVE);
        assertThat(entry.getOwnerId()).isEqualTo(saved.getId());
        assertThat(entry.getCreator()).isEqualTo("tester42");
        assertThat(entry.getCreated()).isEqualTo(NOW);
    }

    @Test
    void theTextOfTheUserReplacesTheDefault() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.save(FACTION, stored.toBuilder().name("Quin-Renamed").build(), " Renamed after a ruling ", PLAYER);

        assertThat(savedEntry().getValue().getData()).isEqualTo("Renamed after a ruling");
    }

    @Test
    void modifyingWithoutTextWritesModifiedOperative() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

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
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void retiringAndPseudonymizingWriteTheirEntries() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(persistence.pseudonymize(any(), any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.retire(FACTION, stored.getId(), PLAYER);
        service.pseudonymize(FACTION, stored.getId(), ORGA);

        ArgumentCaptor<HistoryEntry> retired = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(any(), retired.capture());
        assertThat(retired.getValue().getData()).isEqualTo("Retired operative");
        assertThat(retired.getValue().getCreator()).isEqualTo("tester42");
        ArgumentCaptor<HistoryEntry> deleted = ArgumentCaptor.forClass(HistoryEntry.class);
        ArgumentCaptor<HistoryPseudonymization> rewrite = ArgumentCaptor.forClass(HistoryPseudonymization.class);
        verify(persistence).pseudonymize(any(), deleted.capture(), rewrite.capture());
        assertThat(deleted.getValue().getData()).isEqualTo("Deleted operative");
        assertThat(deleted.getValue().getCreator()).isEqualTo("orga-member");
        assertThat(rewrite.getValue()).isEqualTo(new HistoryPseudonymization(HistoryOwnerType.OPERATIVE,
                stored.getId(), "tester42", "torganized-play", "Removed by pseudonymization", NOW));
    }

    @Test
    void theEntryOfAnOwnersPseudonymizationNeverNamesTheOwner() {
        Operative stored = existing();
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.pseudonymize(any(), any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.pseudonymize(FACTION, stored.getId(), PLAYER);

        ArgumentCaptor<HistoryEntry> deleted = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).pseudonymize(any(), deleted.capture(), any());
        assertThat(deleted.getValue().getCreator()).isEqualTo("torganized-play");
        assertThat(deleted.getValue().getData()).doesNotContain("tester42");
        verify(persistence, never()).save(any(), any());
    }

    // ---- personnel file: missions and reports ----

    private Operative withPersonnelFile() {
        Operative operative = existing().toBuilder()
                .historyEntry(OperativeHistoryEntry.builder().missionName("mission-old").missionDate(NOW.minusDays(3))
                        .build())
                .historyEntry(OperativeHistoryEntry.builder().missionName("mission-undated").build())
                .historyEntry(OperativeHistoryEntry.builder().missionName("mission-deleted").missionDate(NOW)
                        .deleted(NOW).build())
                .reportEntry(OperativeReportEntry.builder().reportName("report-new").reportDate(NOW.minusDays(1))
                        .success(SuccessState.GOOD).report("Synthetic text").build())
                .reportEntry(OperativeReportEntry.builder().reportName("report-deleted").reportDate(NOW.minusDays(2))
                        .deleted(NOW).build())
                .build();
        when(persistence.findById(operative.getId())).thenReturn(Optional.of(operative));
        return operative;
    }

    private List<String> names(final Page<PersonnelFileEntry> page) {
        return page.content().stream().map(PersonnelFileEntry::name).toList();
    }

    @Test
    void thePersonnelFileListsMissionsAndReportsNewestFirst() {
        Operative operative = withPersonnelFile();
        PageRequest all = new PageRequest(0, 20);

        Page<PersonnelFileEntry> both = service.personnelFile(operative.getId(), null, null, false, all,
                OperativeCaller.anonymous());

        assertThat(names(both)).containsExactly("report-new", "mission-old", "mission-undated");
        assertThat(both.content().getFirst().kind()).isEqualTo(PersonnelFileEntry.Kind.REPORT);
        assertThat(both.content().getFirst().success()).isEqualTo(SuccessState.GOOD);
        assertThat(both.content().getFirst().report()).isEqualTo("Synthetic text");
        assertThat(names(service.personnelFile(operative.getId(), FACTION, PersonnelFileEntry.Kind.MISSION, false,
                all, PLAYER))).containsExactly("mission-old", "mission-undated");
        assertThat(names(service.personnelFile(operative.getId(), null, PersonnelFileEntry.Kind.REPORT, false,
                all, PLAYER))).containsExactly("report-new");
        Page<PersonnelFileEntry> second = service.personnelFile(operative.getId(), null, null, false,
                new PageRequest(1, 2), PLAYER);
        assertThat(names(second)).containsExactly("mission-undated");
        assertThat(second.totalElements()).isEqualTo(3);
        assertThat(service.personnelFile(operative.getId(), null, null, false, new PageRequest(5, 2), PLAYER)
                .content()).isEmpty();
    }

    @Test
    void deletedEntriesOfThePersonnelFileAreShownOnRequestToAdminJudgeAndOrgaOnly() {
        Operative operative = withPersonnelFile();
        PageRequest all = new PageRequest(0, 20);

        assertThat(names(service.personnelFile(operative.getId(), null, null, true, all, ORGA)))
                .containsExactly("mission-deleted", "report-new", "report-deleted", "mission-old",
                        "mission-undated");
        assertThat(names(service.personnelFile(operative.getId(), null, null, false, all, ORGA)))
                .containsExactly("report-new", "mission-old", "mission-undated");
        assertThatThrownBy(() -> service.personnelFile(operative.getId(), null, null, true, all, PLAYER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.personnelFile(operative.getId(), null, null, true, all,
                OperativeCaller.anonymous())).isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void thePersonnelFileOfAMissingOrForeignOperativeIsNotFound() {
        Operative operative = existing();
        when(persistence.findById(operative.getId())).thenReturn(Optional.of(operative));
        UUID unknown = UUID.randomUUID();
        when(persistence.findById(unknown)).thenReturn(Optional.empty());
        PageRequest all = new PageRequest(0, 20);

        assertThatThrownBy(() -> service.personnelFile(operative.getId(), OTHER_FACTION, null, false, all, ORGA))
                .isInstanceOf(OperativeNotFoundException.class);
        assertThatThrownBy(() -> service.personnelFile(unknown, null, null, true, all, PLAYER))
                .isInstanceOf(OperativeNotFoundException.class);
    }

    private static String capitalized(final String word) {
        return Character.toUpperCase(word.charAt(0)) + word.substring(1);
    }
}
