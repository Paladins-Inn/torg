/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.data.CodexDataPersistenceTestSupport;
import de.paladinsinn.torg.codex.data.model.Cosm;
import de.paladinsinn.torg.codex.data.model.MiracleList;
import de.paladinsinn.torg.codex.data.model.Perk;
import de.paladinsinn.torg.codex.data.model.PerkGroup;
import de.paladinsinn.torg.codex.data.model.PowerList;
import de.paladinsinn.torg.codex.data.model.Publication;
import de.paladinsinn.torg.codex.data.model.Spell;
import de.paladinsinn.torg.codex.data.model.SpellList;
import de.paladinsinn.torg.codex.data.model.TorgEntity;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogSlugs;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Resolution of editorial reference targets against the real schema. Every test runs in a transaction that is
 * rolled back afterwards, and every entity carries a unique synthetic name, because the database is shared with the
 * other test classes.
 */
@Transactional
class JpaEditorialReferenceAdapterIT extends CodexDataPersistenceTestSupport {

    @Autowired
    private JpaEditorialReferenceAdapter references;

    @Autowired
    private EntityManager entities;

    @Test
    void knownPublicationsAreTheStoredCodexIds() {
        Publication publication = new Publication();
        publication.setId(UUID.randomUUID());
        publication.setCodexId(unique("syn-pub"));
        publication.setName(unique("SYN publication"));
        publication.setPrimaryProductId(1);
        persist(publication);

        assertThat(references.knownPublications(Set.of(publication.getCodexId(), unique("syn-missing"))))
                .containsExactly(publication.getCodexId());
        assertThat(references.knownPublications(Set.of())).isEmpty();
    }

    @Test
    void referencesResolveByCanonicalSlugOrId() {
        Perk bySlug = named(new Perk());
        Perk seeded = named(new Perk());
        seeded.setSlugSeed(unique("syn-seed"));
        Perk byId = named(new Perk());
        persist(bySlug);
        persist(seeded);
        persist(byId);
        String slug = CatalogSlugs.normalize(bySlug.getName());
        String seed = CatalogSlugs.normalize(seeded.getSlugSeed());
        String id = byId.getId().toString();

        assertThat(references.resolvableReferences(EntityType.PERK, Set.of(slug, seed, id, unique("syn-missing"),
                CatalogSlugs.normalize(seeded.getName())))).containsExactlyInAnyOrder(slug, seed, id);
        assertThat(references.resolvableReferences(EntityType.PERK, Set.of())).isEmpty();
    }

    @Test
    void cosmReferencesResolveByTheirSlug() {
        Cosm cosm = named(new Cosm());
        cosm.setSlug(CatalogSlugs.normalize(unique("syn-cosm")));
        persist(cosm);

        assertThat(references.resolvableReferences(EntityType.COSM, Set.of(cosm.getSlug(),
                CatalogSlugs.normalize(cosm.getName())))).containsExactly(cosm.getSlug());
    }

    @Test
    void groupReferencesResolveByCanonicalSlug() {
        PerkGroup group = persist(named(new PerkGroup()));
        String slug = CatalogSlugs.normalize(group.getName());

        assertThat(references.resolvableReferences(EntityType.GROUP, Set.of(slug))).containsExactly(slug);
    }

    @Test
    void existingIdsAreFoundPerArea() {
        assertExisting(CatalogArea.PERK_GROUP, PerkGroup::new);
        assertExisting(CatalogArea.SPELL_LIST, SpellList::new);
        assertExisting(CatalogArea.MIRACLE_LIST, MiracleList::new);
        assertExisting(CatalogArea.POWER_LIST, PowerList::new);
        assertExisting(CatalogArea.SPELL, Spell::new);
        assertThat(references.existing(CatalogArea.SPELL, Set.of())).isEmpty();
    }

    private <T extends TorgEntity> void assertExisting(CatalogArea area, Supplier<T> factory) {
        T entity = persist(named(factory.get()));

        assertThat(references.existing(area, Set.of(entity.getId(), UUID.randomUUID())))
                .containsExactly(entity.getId());
    }

    private static String unique(String prefix) {
        return prefix + " " + UUID.randomUUID().toString().substring(0, 8);
    }

    private static <T extends TorgEntity> T named(T entity) {
        entity.setName(unique("SYN " + entity.getClass().getSimpleName()));
        return entity;
    }

    private <T> T persist(T entity) {
        entities.persist(entity);
        entities.flush();
        return entity;
    }
}
