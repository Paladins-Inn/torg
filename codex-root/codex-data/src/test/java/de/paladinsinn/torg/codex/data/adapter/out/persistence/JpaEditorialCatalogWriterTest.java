/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.MissingRecordException;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.RejectedWriteException;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Relations;
import de.paladinsinn.torg.codex.data.mapper.EditorialEntityMapper;
import de.paladinsinn.torg.codex.data.model.Cosm;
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
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.deck.Deck;
import de.paladinsinn.torg.codex.domain.deck.DeckType;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.Query;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests of {@link JpaEditorialCatalogWriter} with a stubbed {@link EntityManager}: the dispatch of a proposal to
 * the entity mapping of each of the 16 editable areas and the defensive paths that the database cannot provoke. The
 * transactional behaviour against PostgreSQL is covered by {@link JpaEditorialCatalogWriterIT}.
 */
class JpaEditorialCatalogWriterTest {

    private final EntityManager entities = mock(EntityManager.class);
    private final EditorialEntityMapper mapper = mock(EditorialEntityMapper.class);
    private final JpaEditorialAuditAdapter audit = mock(JpaEditorialAuditAdapter.class);
    private final JpaEditorialRelationships relationships = mock(JpaEditorialRelationships.class);
    private final JpaEntryTagAdapter tags = mock(JpaEntryTagAdapter.class);
    private final JpaEditorialCatalogWriter writer =
            new JpaEditorialCatalogWriter(entities, mapper, audit, relationships, tags);
    private final UUID actor = UUID.randomUUID();

    static Stream<Arguments> areas() {
        return Stream.of(
                arguments(CatalogArea.COSM, de.paladinsinn.torg.codex.domain.model.Cosm.class, Cosm.class),
                arguments(CatalogArea.ITEM, de.paladinsinn.torg.codex.domain.model.Item.class, Item.class),
                arguments(CatalogArea.MIRACLE, de.paladinsinn.torg.codex.domain.model.Miracle.class, Miracle.class),
                arguments(CatalogArea.MIRACLE_LIST, de.paladinsinn.torg.codex.domain.model.MiracleList.class,
                        MiracleList.class),
                arguments(CatalogArea.PERK, de.paladinsinn.torg.codex.domain.model.Perk.class, Perk.class),
                arguments(CatalogArea.PERK_GROUP, de.paladinsinn.torg.codex.domain.model.PerkGroup.class,
                        PerkGroup.class),
                arguments(CatalogArea.POWER, de.paladinsinn.torg.codex.domain.model.Power.class, Power.class),
                arguments(CatalogArea.POWER_LIST, de.paladinsinn.torg.codex.domain.model.PowerList.class,
                        PowerList.class),
                arguments(CatalogArea.PUBLICATION, de.paladinsinn.torg.codex.domain.model.Publication.class,
                        Publication.class),
                arguments(CatalogArea.RACE, de.paladinsinn.torg.codex.domain.model.Race.class, Race.class),
                arguments(CatalogArea.SHARD, de.paladinsinn.torg.codex.domain.model.Shard.class, Shard.class),
                arguments(CatalogArea.SPELL, de.paladinsinn.torg.codex.domain.model.Spell.class, Spell.class),
                arguments(CatalogArea.SPELL_LIST, de.paladinsinn.torg.codex.domain.model.SpellList.class,
                        SpellList.class),
                arguments(CatalogArea.TAG, de.paladinsinn.torg.codex.domain.model.Tag.class, Tag.class),
                arguments(CatalogArea.THREAT, de.paladinsinn.torg.codex.domain.model.Threat.class, Threat.class),
                arguments(CatalogArea.VEHICLE, de.paladinsinn.torg.codex.domain.model.Vehicle.class, Vehicle.class));
    }

    @ParameterizedTest
    @MethodSource("areas")
    void updateMapsTheProposalOntoTheEntityOfItsArea(CatalogArea area, Class<? extends CatalogEntry> proposalType,
                                                     Class<?> entityType) throws ReflectiveOperationException {
        UUID id = UUID.randomUUID();
        Object entity = entityType.getDeclaredConstructor().newInstance();
        CatalogEntry proposed = mock(proposalType);
        when(proposed.id()).thenReturn(id);
        advanceRevision(1);
        doReturn(entity).when(entities).find(entityType, id);

        long revision = writer.update(area, proposed, 4L, Relations.NONE, actor);

        assertThat(revision).isEqualTo(5L);
        assertThat(mockingDetails(mapper).getInvocations()).singleElement()
                .satisfies(call -> assertThat(call.getArguments()).containsExactly(proposed, entity));
        verify(audit).append(actor, area.singularTag(), id, "update", 5L);
        verifyNoInteractions(relationships, tags);
    }

    @Test
    void proposalOfAnAreaWithoutEditorialWriteIsRejected() {
        UUID id = UUID.randomUUID();
        Deck deck = new Deck(id, "syn-deck", "SYN deck", DeckType.DRAMA, "syn-cosm", null, 0, List.of());
        advanceRevision(1);
        doReturn(new Race()).when(entities).find(Race.class, id);

        assertThatThrownBy(() -> writer.update(CatalogArea.RACE, deck, 0L, Relations.NONE, actor))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessage("No editorial write for DECK");
        verifyNoInteractions(mapper, audit);
    }

    @Test
    void areaWithoutEditorialRevisionIsRejected() {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> writer.revision(CatalogArea.DECK, id))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessage("No editorial revision for DECK");
        verifyNoInteractions(entities);
    }

    @Test
    void recordThatVanishesAfterTheRevisionAdvancedIsReportedMissing() {
        UUID id = UUID.randomUUID();
        CatalogEntry proposed = mock(de.paladinsinn.torg.codex.domain.model.Race.class);
        when(proposed.id()).thenReturn(id);
        advanceRevision(1);

        assertThatThrownBy(() -> writer.update(CatalogArea.RACE, proposed, 0L, Relations.NONE, actor))
                .isInstanceOf(MissingRecordException.class);
        verifyNoInteractions(mapper, audit);
    }

    @Test
    void persistenceFailureOfAStepIsReportedAsRejectedWrite() {
        UUID id = UUID.randomUUID();
        CatalogEntry proposed = mock(de.paladinsinn.torg.codex.domain.model.Race.class);
        when(proposed.id()).thenReturn(id);
        advanceRevision(1);
        doReturn(new Race()).when(entities).find(Race.class, id);
        doThrow(new PersistenceException("synthetic failure")).when(audit)
                .append(actor, CatalogArea.RACE.singularTag(), id, "update", 1L);

        assertThatThrownBy(() -> writer.update(CatalogArea.RACE, proposed, 0L, Relations.NONE, actor))
                .isInstanceOf(RejectedWriteException.class);
    }

    /** Lets the compare-and-advance update of the record's revision report the given number of changed rows. */
    private void advanceRevision(int rows) {
        Query update = mock(Query.class, RETURNS_SELF);
        when(update.executeUpdate()).thenReturn(rows);
        when(entities.createQuery(anyString())).thenReturn(update);
    }
}
