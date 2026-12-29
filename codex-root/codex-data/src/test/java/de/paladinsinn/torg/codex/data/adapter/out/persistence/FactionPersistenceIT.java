/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.ConflictException;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.MissingRecordException;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Relations;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.StaleRevisionException;
import de.paladinsinn.torg.codex.data.CodexDataPersistenceTestSupport;
import de.paladinsinn.torg.codex.data.mapper.FactionEntityMapper;
import de.paladinsinn.torg.codex.data.model.EditorialIdentity;
import de.paladinsinn.torg.codex.data.repository.FactionRepository;
import de.paladinsinn.torg.codex.data.repository.editorial.EditorialAuditRepository;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.Censor;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.Faction;
import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The factions in the database (ADR-019, ADR-025, ADR-043): writing, reading, and the soft deletion. */
@Transactional
class FactionPersistenceIT extends CodexDataPersistenceTestSupport {
    private static final UUID LOGO = new UUID(1, 1);
    private static final UUID FAVICON = new UUID(1, 2);
    private static final UUID ICON = new UUID(1, 3);

    @Autowired
    private JpaEditorialCatalogWriter writer;
    @Autowired
    private JpaEditorialReferenceAdapter references;
    @Autowired
    private FactionRepository repository;
    @Autowired
    private FactionEntityMapper mapper;
    @Autowired
    private EditorialAuditRepository audits;
    @PersistenceContext
    private EntityManager entities;

    private final String slug = "syn-" + UUID.randomUUID().toString().substring(0, 8);
    private JpaFactionPersistenceAdapter factions;
    private UUID actor;

    @BeforeEach
    void setUp() {
        factions = new JpaFactionPersistenceAdapter(repository, mapper);
        EditorialIdentity identity = new EditorialIdentity("https://issuer.test", slug, "SYN-editor-" + slug);
        entities.persist(identity);
        entities.flush();
        actor = identity.getId();
    }

    private Faction faction(final UUID id, final String name, final String text) {
        return new Faction(id, slug, name, ClearanceLevel.BETA, Set.of("core-rulebook", "syn-product"), "syn-cosm-" + slug,
                "SYN Archive", text, LOGO, FAVICON, ICON);
    }

    private UUID create() {
        UUID id = writer.create(CatalogArea.FACTION, faction(UUID.randomUUID(), "SYN faction", "Text."), Relations.NONE,
                actor);
        entities.flush();
        entities.clear();
        return id;
    }

    @Test
    void aCreatedFactionIsReadWithAllItsValues() {
        UUID id = create();

        assertThat(factions.findById(id)).contains(faction(id, "SYN faction", "Text."));
        assertThat(factions.findByCosm("syn-cosm-" + slug)).extracting(Faction::id).containsExactly(id);
        assertThat(factions.findAll()).extracting(Faction::slug).contains(slug);
        assertThat(references.resolvableReferences(EntityType.FACTION, Set.of(slug, "syn-missing"))).containsExactly(slug);
        assertThat(entities.find(de.paladinsinn.torg.codex.data.model.Faction.class, id).getSlugSeed()).isNull();
    }

    @Test
    void anUpdateReplacesTheValues() {
        UUID id = create();

        long revision = writer.update(CatalogArea.FACTION, faction(id, "SYN renamed", "New."), 0, Relations.NONE, actor);
        entities.flush();
        entities.clear();

        assertThat(revision).isEqualTo(1);
        assertThat(factions.findById(id)).contains(faction(id, "SYN renamed", "New."));
    }

    @Test
    void aDeletedFactionIsFoundNowhereAndKeepsItsSlug() {
        UUID id = create();

        assertThat(writer.delete(CatalogArea.FACTION, id, 0, actor)).isEqualTo(1);
        entities.clear();

        assertThat(factions.findById(id)).isEmpty();
        assertThat(factions.findAll()).extracting(Faction::id).doesNotContain(id);
        assertThat(factions.findByCosm("syn-cosm-" + slug)).isEmpty();
        assertThat(references.resolvableReferences(EntityType.FACTION, Set.of(slug))).isEmpty();
        assertThat(references.existing(CatalogArea.FACTION, Set.of(id))).isEmpty();
        assertThat(writer.revision(CatalogArea.FACTION, id)).isEmpty();
        assertThat(audits.countByActorId(actor)).isEqualTo(2);
        assertThat(entities.createNativeQuery("SELECT count(*) FROM torg_faction WHERE id = :id AND deleted IS NOT NULL "
                + "AND editorial_revision = 1").setParameter("id", id).getSingleResult()).isEqualTo(1L);

        Faction second = faction(UUID.randomUUID(), "SYN second", null);
        assertThatThrownBy(() -> writer.create(CatalogArea.FACTION, second, Relations.NONE, actor))
                .isInstanceOfSatisfying(ConflictException.class,
                        conflict -> assertThat(conflict.field()).isEqualTo("slug"));
        assertThatThrownBy(() -> writer.delete(CatalogArea.FACTION, id, 1, actor))
                .isInstanceOf(MissingRecordException.class);
        Faction changed = faction(id, "SYN late", null);
        assertThatThrownBy(() -> writer.update(CatalogArea.FACTION, changed, 1, Relations.NONE, actor))
                .isInstanceOf(MissingRecordException.class);
    }

    @Test
    void aDeletionNeedsTheCurrentRevisionAndADeletableArea() {
        UUID id = create();

        assertThatThrownBy(() -> writer.delete(CatalogArea.FACTION, id, 7, actor))
                .isInstanceOf(StaleRevisionException.class);
        assertThatThrownBy(() -> writer.delete(CatalogArea.SHARD, id, 0, actor))
                .isInstanceOf(UnsupportedOperationException.class).hasMessage("No editorial deletion for SHARD");
        assertThat(factions.findById(id)).isPresent();
    }

    @Test
    void theEntityRendersItsTextOnlyThroughTheCensor() {
        var entity = new de.paladinsinn.torg.codex.data.model.Faction();
        entity.setText("raw");

        assertThat(entity.getRawText()).isEqualTo("raw");
        assertThatThrownBy(entity::getText).isInstanceOf(IllegalStateException.class);
        Censor censor = mock(Censor.class);
        when(censor.apply("raw")).thenReturn("shown:raw");
        entity.withCensor(censor);
        assertThat(entity.getText()).isEqualTo("shown:raw");
    }
}
