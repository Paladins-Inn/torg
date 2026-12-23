/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.data.mapper.CosmEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.DeckEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.ItemEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.MiracleEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.MiracleListEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.PerkEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.PerkGroupEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.PowerEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.PowerListEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.PublicationEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.RaceEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.ShardEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.SpellEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.SpellListEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.TagEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.ThreatEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.VehicleEntityMapper;
import de.paladinsinn.torg.codex.data.model.Cosm;
import de.paladinsinn.torg.codex.data.model.Deck;
import de.paladinsinn.torg.codex.data.model.Item;
import de.paladinsinn.torg.codex.data.model.Miracle;
import de.paladinsinn.torg.codex.data.model.MiracleList;
import de.paladinsinn.torg.codex.data.model.Perk;
import de.paladinsinn.torg.codex.data.model.PerkGroup;
import de.paladinsinn.torg.codex.data.model.Power;
import de.paladinsinn.torg.codex.data.model.PowerList;
import de.paladinsinn.torg.codex.data.model.Publication;
import de.paladinsinn.torg.codex.data.model.Race;
import de.paladinsinn.torg.codex.data.model.Shard;
import de.paladinsinn.torg.codex.data.model.Spell;
import de.paladinsinn.torg.codex.data.model.SpellList;
import de.paladinsinn.torg.codex.data.model.Tag;
import de.paladinsinn.torg.codex.data.model.Threat;
import de.paladinsinn.torg.codex.data.model.Vehicle;
import de.paladinsinn.torg.codex.data.repository.CosmRepository;
import de.paladinsinn.torg.codex.data.repository.DeckRepository;
import de.paladinsinn.torg.codex.data.repository.ItemRepository;
import de.paladinsinn.torg.codex.data.repository.MiracleListRepository;
import de.paladinsinn.torg.codex.data.repository.MiracleRepository;
import de.paladinsinn.torg.codex.data.repository.PerkGroupRepository;
import de.paladinsinn.torg.codex.data.repository.PerkRepository;
import de.paladinsinn.torg.codex.data.repository.PowerListRepository;
import de.paladinsinn.torg.codex.data.repository.PowerRepository;
import de.paladinsinn.torg.codex.data.repository.PublicationRepository;
import de.paladinsinn.torg.codex.data.repository.RaceRepository;
import de.paladinsinn.torg.codex.data.repository.ShardRepository;
import de.paladinsinn.torg.codex.data.repository.SpellListRepository;
import de.paladinsinn.torg.codex.data.repository.SpellRepository;
import de.paladinsinn.torg.codex.data.repository.TagRepository;
import de.paladinsinn.torg.codex.data.repository.ThreatRepository;
import de.paladinsinn.torg.codex.data.repository.VehicleRepository;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.mockito.stubbing.Answer;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies the thin delegating persistence adapters: each read goes to its repository, each result passes through
 * its mapper, and each area without a cosm filter rejects the cosm query. The repository and the mapper of every
 * adapter are mocks that are created by reflection, because all adapters share the same shape.
 */
class SimplePersistenceAdaptersTest {

    /** One adapter with the types of its collaborators and the information whether it filters by cosm. */
    private record Family(Class<?> adapter, Class<?> repository, Class<?> mapper, Class<?> entity,
            boolean filtersByCosm) {
    }

    private static final List<Family> FAMILIES = List.of(
            new Family(JpaCosmPersistenceAdapter.class, CosmRepository.class, CosmEntityMapper.class, Cosm.class, false),
            new Family(JpaItemPersistenceAdapter.class, ItemRepository.class, ItemEntityMapper.class, Item.class, true),
            new Family(JpaMiracleListPersistenceAdapter.class, MiracleListRepository.class,
                    MiracleListEntityMapper.class, MiracleList.class, true),
            new Family(JpaMiraclePersistenceAdapter.class, MiracleRepository.class, MiracleEntityMapper.class,
                    Miracle.class, false),
            new Family(JpaPerkGroupPersistenceAdapter.class, PerkGroupRepository.class, PerkGroupEntityMapper.class,
                    PerkGroup.class, false),
            new Family(JpaPerkPersistenceAdapter.class, PerkRepository.class, PerkEntityMapper.class, Perk.class, true),
            new Family(JpaPowerListPersistenceAdapter.class, PowerListRepository.class, PowerListEntityMapper.class,
                    PowerList.class, true),
            new Family(JpaPowerPersistenceAdapter.class, PowerRepository.class, PowerEntityMapper.class, Power.class,
                    false),
            new Family(JpaPublicationPersistenceAdapter.class, PublicationRepository.class,
                    PublicationEntityMapper.class, Publication.class, false),
            new Family(JpaRacePersistenceAdapter.class, RaceRepository.class, RaceEntityMapper.class, Race.class, false),
            new Family(JpaShardPersistenceAdapter.class, ShardRepository.class, ShardEntityMapper.class, Shard.class,
                    true),
            new Family(JpaSpellListPersistenceAdapter.class, SpellListRepository.class, SpellListEntityMapper.class,
                    SpellList.class, true),
            new Family(JpaSpellPersistenceAdapter.class, SpellRepository.class, SpellEntityMapper.class, Spell.class,
                    false),
            new Family(JpaTagPersistenceAdapter.class, TagRepository.class, TagEntityMapper.class, Tag.class, false),
            new Family(JpaThreatPersistenceAdapter.class, ThreatRepository.class, ThreatEntityMapper.class,
                    Threat.class, true),
            new Family(JpaVehiclePersistenceAdapter.class, VehicleRepository.class, VehicleEntityMapper.class,
                    Vehicle.class, true));

    @TestFactory
    Stream<DynamicTest> catalogAdaptersDelegateToRepositoryAndMapper() {
        return FAMILIES.stream().map(family -> DynamicTest.dynamicTest(family.adapter().getSimpleName(), () -> {
            Object entity = mock(family.entity());
            Method toDomain = family.mapper().getMethod("toDomain", family.entity());
            Object domain = mock(toDomain.getReturnType());
            Answer<Object> repositoryAnswer = invocation -> switch (invocation.getMethod().getName()) {
                case "findAll", "findAllById", "findByCosm" -> List.of(entity);
                case "findById" -> Optional.of(entity);
                default -> null;
            };
            Object repository = mock(family.repository(), repositoryAnswer);
            Object mapper = mock(family.mapper());
            when(toDomain.invoke(mapper, entity)).thenReturn(domain);
            Object adapter = family.adapter().getConstructor(family.repository(), family.mapper())
                    .newInstance(repository, mapper);

            assertThat(call(adapter, "findAll")).isEqualTo(List.of(domain));
            assertThat(call(adapter, "findById", UUID.randomUUID())).isEqualTo(Optional.of(domain));
            if (family.filtersByCosm()) {
                assertThat(call(adapter, "findByCosm", "any-cosm")).isEqualTo(List.of(domain));
            } else {
                assertThatThrownBy(() -> call(adapter, "findByCosm", "any-cosm"))
                        .hasCauseInstanceOf(UnsupportedOperationException.class)
                        .cause().hasMessageContaining("cannot be filtered by cosm");
            }
        }));
    }

    @Test
    void deckAdapterDelegatesToRepositoryAndMapper() {
        DeckRepository repository = mock(DeckRepository.class);
        DeckEntityMapper mapper = mock(DeckEntityMapper.class);
        Deck entity = mock(Deck.class);
        var domain = mock(de.paladinsinn.torg.codex.domain.deck.Deck.class);
        UUID id = UUID.randomUUID();
        when(repository.findAll()).thenReturn(List.of(entity));
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(repository.findBySlug("synthetic-deck")).thenReturn(Optional.of(entity));
        when(mapper.toDomain(entity)).thenReturn(domain);
        var adapter = new JpaDeckPersistenceAdapter(repository, mapper);

        assertThat(adapter.findAll()).containsExactly(domain);
        assertThat(adapter.findById(id)).containsSame(domain);
        assertThat(adapter.findBySlug("synthetic-deck")).containsSame(domain);
        verify(repository).findBySlug("synthetic-deck");
    }

    @Test
    void batchedReadsHandleNullAndEmptyIdsWithoutQuery() {
        for (Class<?> adapterType : List.of(JpaPowerPersistenceAdapter.class, JpaMiraclePersistenceAdapter.class,
                JpaSpellPersistenceAdapter.class)) {
            Family family = FAMILIES.stream().filter(candidate -> candidate.adapter() == adapterType).findFirst()
                    .orElseThrow();
            Object repository = mock(family.repository());
            Object adapter = construct(family, repository);

            assertThat((Collection<?>) invoke(adapter, "findAllById", (Collection<UUID>) null)).isEmpty();
            assertThat((Collection<?>) invoke(adapter, "findAllById", List.<UUID>of())).isEmpty();
            org.mockito.Mockito.verifyNoInteractions(repository);
        }
    }

    private static Object construct(Family family, Object repository) {
        try {
            return family.adapter().getConstructor(family.repository(), family.mapper())
                    .newInstance(repository, mock(family.mapper()));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object invoke(Object adapter, String name, Collection<UUID> argument) {
        try {
            return adapter.getClass().getMethod(name, Collection.class).invoke(adapter, argument);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object call(Object adapter, String name, Object... arguments) throws Exception {
        for (Method method : adapter.getClass().getMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == arguments.length
                    && !method.isBridge()) {
                try {
                    return method.invoke(adapter, arguments);
                } catch (InvocationTargetException e) {
                    throw new Exception(e.getCause());
                }
            }
        }
        throw new NoSuchMethodException(name);
    }
}
