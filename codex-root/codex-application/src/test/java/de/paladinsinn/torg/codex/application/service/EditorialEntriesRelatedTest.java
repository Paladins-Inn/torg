/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Change;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntriesRelated;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntrySaved;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Guard;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Relations;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialReferenceLookup;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.event.DomainEvent;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.SpellList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.id;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.publication;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.query;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.restricted;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.spellList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A save that changes related entries too announces them for the events of other systems (ADR-003, ADR-025). */
class EditorialEntriesRelatedTest {
    private static final UUID ACTOR = id("actor");
    private static final UUID PERK = id("perk:moved");
    private static final UUID GROUP = id("group:previous");
    private static final EditorialScope.Grants CHIEF = new EditorialScope.Grants(true, Set.of());

    private final SpellList lore = spellList("Lore", Set.of(OwnedProducts.FREE_TIER), List.of());
    private final EditorialCatalogWritePort writer = mock(EditorialCatalogWritePort.class);
    private final EditorialRelationships relationships = mock(EditorialRelationships.class);
    private final List<DomainEvent<?>> published = new ArrayList<>();
    private EditorialCatalogService catalog;

    @BeforeEach
    void setUp() {
        when(writer.revision(any(), any())).thenReturn(OptionalLong.of(3));
        EditorialPermissionsPort permissions = () -> CHIEF;
        EditorialSources sources = EditorialSources.builder(query(List.of(publication(OwnedProducts.FREE_TIER,
                        "Core Rulebook"))), permissions)
                .restricted(CatalogArea.SPELL_LIST, restricted(EntityType.SPELL_LIST, List.of(lore), permissions))
                .build();
        catalog = new EditorialCatalogService(sources, permissions, () -> java.util.Optional.of(ACTOR), writer,
                mock(EditorialReferenceLookup.class), relationships,
                new EditorialMarkupValidator(mock(EditorialReferenceLookup.class))).withEvents(published::add);
    }

    private void relations(final Guard... guards) {
        when(relationships.prepare(any(), any(), any(), any(), any())).thenReturn(new Relations(Map.of(),
                List.of(guards)));
    }

    @Test
    void theRelatedEntriesFollowTheSavedEntryOnceEach() {
        relations(new Guard(CatalogArea.PERK, PERK, 1), new Guard(CatalogArea.PERK_GROUP, GROUP, 2),
                new Guard(CatalogArea.PERK, PERK, 1));

        catalog.update("spell-lists", lore.id(), new Change(Map.of("text", "SYN changed"), null));

        assertThat(published).extracting(event -> (Object) event.payload()).containsExactly(
                new EditorialEntrySaved("spell-lists", lore.id(), false, ACTOR),
                new EditorialEntriesRelated(List.of(new EditorialEntriesRelated.Entry("perks", PERK),
                        new EditorialEntriesRelated.Entry("groups", GROUP)), ACTOR));
        assertThat(published.getLast().type()).isEqualTo(EditorialEntriesRelated.TYPE);
    }

    @Test
    void aSaveWithoutRelatedChangesAnnouncesOnlyItself() {
        relations();

        catalog.update("spell-lists", lore.id(), new Change(Map.of("text", "SYN changed"), null));

        assertThat(published).extracting(DomainEvent::type).containsExactly(EditorialEntrySaved.TYPE);
    }

    @Test
    void theEventNamesAtLeastOneEntry() {
        assertThatThrownBy(() -> new EditorialEntriesRelated(List.of(), ACTOR))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EditorialEntriesRelated(List.of(new EditorialEntriesRelated.Entry("perks", PERK)),
                null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new EditorialEntriesRelated.Entry(null, PERK)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new EditorialEntriesRelated.Entry("perks", null))
                .isInstanceOf(NullPointerException.class);
    }
}
