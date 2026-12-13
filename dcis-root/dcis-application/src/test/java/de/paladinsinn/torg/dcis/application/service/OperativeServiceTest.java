/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.codex.domain.model.SuccessState;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeHistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.OperativeNamingPolicy;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OperativeServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-12T10:15:30Z"), ZoneOffset.UTC);
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);
    private static final OperativeCaller PLAYER = new OperativeCaller("klenkes74", Set.of("PLAYER"));
    private static final OperativeCaller ORGA = new OperativeCaller("orga-member", Set.of("ORGA"));

    @Mock
    private OperativePersistencePort persistence;

    private OperativeService service;

    @BeforeEach
    void setUp() {
        service = new OperativeService(persistence, new OperativeNamingPolicy(), CLOCK);
    }

    @Test
    void requiresAllCollaborators() {
        OperativeNamingPolicy policy = new OperativeNamingPolicy();

        assertThatNullPointerException().isThrownBy(() -> new OperativeService(null, policy, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new OperativeService(persistence, null, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new OperativeService(persistence, policy, null));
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
        when(persistence.findByNameSpace("klenkes74")).thenReturn(List.of(operative));

        assertThat(service.findByOwner("klenkes74")).containsExactly(operative);
    }

    @Test
    void pagesOperativesOfAnOwner() {
        PageRequest request = new PageRequest(0, 50);
        Page<Operative> page = new Page<>(List.of(existing()), 0, 50, 1);
        when(persistence.findByNameSpace("klenkes74", request)).thenReturn(page);

        assertThat(service.findByOwner("klenkes74", request)).isSameAs(page);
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
        Operative operative = service.newOperative("klenkes74");

        assertThat(operative.getNameSpace()).isEqualTo("klenkes74");
        assertThat(operative.getCreated()).isEqualTo(NOW);
        verifyNoInteractions(persistence);
    }

    @Test
    void privilegedCallersSaveEverything() {
        Operative changed = existing().toBuilder().xp(250).money(1000).notes("internal").build();
        when(persistence.save(changed)).thenReturn(changed);

        assertThat(service.save(changed, ORGA)).isSameAs(changed);
    }

    @Test
    void privilegedCallersMayChangeForeignOperatives() {
        Operative foreign = existing().toBuilder().nameSpace("someone-else").build();
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));
        when(persistence.save(foreign)).thenReturn(foreign);

        assertThat(service.save(foreign, ORGA)).isSameAs(foreign);
    }

    @Test
    void playersMayOnlyRenameTheirExistingOperatives() {
        Operative original = existing();
        Operative tampered = original.toBuilder().name("Renamed").xp(9999).money(9999).notes("forged").build();
        when(persistence.findById(original.getId())).thenReturn(Optional.of(original));
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Operative saved = service.save(tampered, PLAYER);

        assertThat(saved.getName()).isEqualTo("Renamed");
        assertThat(saved.getXp()).isEqualTo(original.getXp());
        assertThat(saved.getMoney()).isEqualTo(original.getMoney());
        assertThat(saved.getNotes()).isEqualTo(original.getNotes());
    }

    /**
     * Legacy bug: the former {@code protectKnightData} returned {@code null} for operatives not yet stored, so
     * players could not create operatives at all.
     */
    @Test
    void playersCreateNewOperativesWithoutPrivilegedData() {
        Operative fresh = service.newOperative("klenkes74").toBuilder()
                .name("Quin")
                .xp(500)
                .money(10_000)
                .notes("forged")
                .historyEntry(OperativeHistoryEntry.builder().missionName("forged").success(SuccessState.GOOD).build())
                .build();
        when(persistence.findById(fresh.getId())).thenReturn(Optional.empty());
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Operative saved = service.save(fresh, PLAYER);

        assertThat(saved.getId()).isEqualTo(fresh.getId());
        assertThat(saved.getName()).isEqualTo("Quin");
        assertThat(saved.getNameSpace()).isEqualTo("klenkes74");
        assertThat(saved.getXp()).isZero();
        assertThat(saved.getMoney()).isZero();
        assertThat(saved.getNotes()).isNull();
        assertThat(saved.getHistory()).isEmpty();
    }

    @Test
    void playersCreateOperativesWithoutIdAsNew() {
        Operative withoutId = Operative.builder().nameSpace("klenkes74").name("Quin").build();
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.save(withoutId, PLAYER).getName()).isEqualTo("Quin");
        verify(persistence, never()).findById(any());
    }

    @Test
    void playersMayNotSaveOperativesOfOthers() {
        Operative foreign = existing().toBuilder().nameSpace("someone-else").build();

        assertThatThrownBy(() -> service.save(foreign, PLAYER)).isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any());
    }

    /**
     * A player must not change a foreign operative by submitting its id together with the player's own namespace.
     */
    @Test
    void playersMayNotTakeOverForeignOperativesById() {
        Operative foreign = existing().toBuilder().nameSpace("someone-else").build();
        Operative forged = foreign.toBuilder().nameSpace("klenkes74").name("Hijacked").build();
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
        Operative foreign = existing().toBuilder().nameSpace("someone-else").build();
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.retire(foreign.toBuilder().nameSpace("klenkes74").build(), PLAYER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void ownersDeleteTheirOperatives() {
        Operative operative = existing();
        when(persistence.findById(operative.getId())).thenReturn(Optional.of(operative));

        service.delete(operative, PLAYER);

        verify(persistence).deleteById(operative.getId());
    }

    @Test
    void privilegedCallersDeleteForeignOperatives() {
        Operative foreign = existing().toBuilder().nameSpace("someone-else").build();
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));

        service.delete(foreign, ORGA);

        verify(persistence).deleteById(foreign.getId());
    }

    @Test
    void deletingUnknownOperativesDoesNothing() {
        Operative unknown = existing();

        service.delete(unknown, PLAYER);
        service.delete(unknown.toBuilder().id(null).build(), PLAYER);

        verify(persistence, never()).deleteById(any());
    }

    @Test
    void playersMayNotDeleteForeignOperatives() {
        Operative foreign = existing().toBuilder().nameSpace("someone-else").build();
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.delete(foreign.toBuilder().nameSpace("klenkes74").build(), PLAYER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).deleteById(any());
    }

    private static Operative existing() {
        return Operative.builder()
                .id(UUID.randomUUID())
                .nameSpace("klenkes74")
                .name("Quin-Sebastian")
                .xp(120)
                .money(400)
                .notes("Delphi Council internal")
                .created(NOW.minusDays(10))
                .modified(NOW.minusDays(1))
                .build();
    }
}
