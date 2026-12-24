/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.FactionEntityMapperImpl;
import de.paladinsinn.torg.dcis.data.mapper.OperativeEntityMapperImpl;
import de.paladinsinn.torg.dcis.data.repository.FactionRepository;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The persistence adapters of operatives and factions compare the version of the domain object with the stored one and
 * turn a failed optimistic lock of JPA into a {@link ConcurrentChangeException} (to-do 37). All data is synthetic.
 */
class OptimisticLockingAdapterTest {
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 24, 8, 0, 0, 0, ZoneOffset.UTC);
    private static final UUID OWNER = UUID.fromString("90000000-0000-4000-8000-0000000000f1");

    private OperativeRepository operativeRepository;
    private FactionRepository factionRepository;
    private HistoryPersistencePort history;
    private JpaOperativePersistenceAdapter operatives;
    private JpaFactionPersistenceAdapter factions;

    @BeforeEach
    void setUp() {
        operativeRepository = mock(OperativeRepository.class);
        factionRepository = mock(FactionRepository.class);
        history = mock(HistoryPersistencePort.class);
        operatives = new JpaOperativePersistenceAdapter(operativeRepository, new OperativeEntityMapperImpl(), history);
        factions = new JpaFactionPersistenceAdapter(factionRepository, new FactionEntityMapperImpl(),
                operativeRepository, history);
    }

    @Test
    void anOperativeReadInAnOlderVersionDoesNotOverwriteTheStoredOne() {
        UUID id = UUID.randomUUID();
        when(operativeRepository.findById(id)).thenReturn(Optional.of(operativeEntity(id, 4)));

        assertThatThrownBy(() -> operatives.save(operative(id, 3), entry(HistoryOwnerType.OPERATIVE, id)))
                .isInstanceOfSatisfying(ConcurrentChangeException.class, changed -> {
                    assertThat(changed.getType()).isEqualTo(HistoryOwnerType.OPERATIVE);
                    assertThat(changed.getId()).isEqualTo(id);
                });
        verify(operativeRepository, never()).saveAndFlush(any());
        verify(history, never()).append(any());
    }

    @Test
    void anOperativeOfTheStoredVersionOrWithoutVersionIsSavedAndReadWithItsVersion() {
        UUID id = UUID.randomUUID();
        when(operativeRepository.findById(id)).thenReturn(Optional.of(operativeEntity(id, 4)));
        when(operativeRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(operatives.save(operative(id, 4)).getVersion()).isEqualTo(4);
        assertThat(operatives.save(operative(id, null)).getVersion()).isEqualTo(4);
    }

    @Test
    void aChangeOfAnotherTransactionWhileSavingTheOperativeIsAConcurrentChange() {
        UUID id = UUID.randomUUID();
        when(operativeRepository.findById(id)).thenReturn(Optional.of(operativeEntity(id, 4)));
        when(operativeRepository.saveAndFlush(any()))
                .thenThrow(new ObjectOptimisticLockingFailureException(
                        de.paladinsinn.torg.dcis.data.model.Operative.class, id));

        assertThatThrownBy(() -> operatives.save(operative(id, 4), entry(HistoryOwnerType.OPERATIVE, id)))
                .isInstanceOf(ConcurrentChangeException.class).hasMessageContaining(id.toString());
        verify(history, never()).append(any());
    }

    @Test
    void aFactionReadInAnOlderVersionDoesNotOverwriteTheStoredOne() {
        UUID id = UUID.randomUUID();
        when(factionRepository.findById(id)).thenReturn(Optional.of(factionEntity(id, 2)));

        assertThatThrownBy(() -> factions.save(faction(id, 1), entry(HistoryOwnerType.FACTION, id)))
                .isInstanceOfSatisfying(ConcurrentChangeException.class,
                        changed -> assertThat(changed.getType()).isEqualTo(HistoryOwnerType.FACTION));
        verify(factionRepository, never()).saveAndFlush(any());
        verify(history, never()).append(any());
    }

    @Test
    void aFactionOfTheStoredVersionOrWithoutVersionIsSavedAndReadWithItsVersion() {
        UUID id = UUID.randomUUID();
        when(factionRepository.findById(id)).thenReturn(Optional.of(factionEntity(id, 2)));
        when(factionRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(factions.save(faction(id, 2), entry(HistoryOwnerType.FACTION, id)).getVersion()).isEqualTo(2);
        assertThat(factions.save(faction(id, null), entry(HistoryOwnerType.FACTION, id)).getVersion()).isEqualTo(2);
    }

    @Test
    void aChangeOfAnotherTransactionWhileSavingTheFactionIsAConcurrentChange() {
        UUID id = UUID.randomUUID();
        when(factionRepository.findById(id)).thenReturn(Optional.of(factionEntity(id, 2)));
        when(factionRepository.saveAndFlush(any()))
                .thenThrow(new ObjectOptimisticLockingFailureException(
                        de.paladinsinn.torg.dcis.data.model.Faction.class, id));

        assertThatThrownBy(() -> factions.save(faction(id, 2), entry(HistoryOwnerType.FACTION, id)))
                .isInstanceOf(ConcurrentChangeException.class).hasMessageContaining(id.toString());
        verify(history, never()).append(any());
    }

    private static HistoryEntry entry(final HistoryOwnerType type, final UUID id) {
        return HistoryEntry.builder().ownerType(type).ownerId(id).creator(OWNER).data("Modified").created(NOW).build();
    }

    private static Operative operative(final UUID id, final Integer version) {
        return Operative.builder().id(id).version(version).owner(OWNER).name("Syn Runner").created(NOW).build();
    }

    private static de.paladinsinn.torg.dcis.data.model.Operative operativeEntity(final UUID id, final int version) {
        de.paladinsinn.torg.dcis.data.model.Operative entity = new de.paladinsinn.torg.dcis.data.model.Operative();
        entity.setId(id);
        entity.setVersion(version);
        entity.setOwner(OWNER);
        entity.setName("Syn Runner");
        entity.setCosmSlug(Operative.CORE_EARTH);
        entity.setFactionSlug(Operative.DEFAULT_FACTION);
        entity.setCreated(NOW);
        return entity;
    }

    private static Faction faction(final UUID id, final Integer version) {
        return Faction.builder().id(id).version(version).slug("syn-faction").name("SYN Faction")
                .cosm(Faction.DEFAULT_COSM).cosmId(Faction.DEFAULT_COSM_ID).created(NOW).modified(NOW).build();
    }

    private static de.paladinsinn.torg.dcis.data.model.Faction factionEntity(final UUID id, final int version) {
        de.paladinsinn.torg.dcis.data.model.Faction entity = new de.paladinsinn.torg.dcis.data.model.Faction();
        entity.setId(id);
        entity.setVersion(version);
        entity.setSlug("syn-faction");
        entity.setName("SYN Faction");
        entity.setCosm(Faction.DEFAULT_COSM);
        entity.setCosmId(Faction.DEFAULT_COSM_ID);
        entity.setCreated(NOW);
        return entity;
    }
}
