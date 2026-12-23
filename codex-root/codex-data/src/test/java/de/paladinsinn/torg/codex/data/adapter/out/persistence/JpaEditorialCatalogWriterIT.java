/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.ConflictException;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Guard;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Membership;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.MissingRecordException;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.RejectedWriteException;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.RelatedConflictException;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Relations;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.StaleRevisionException;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Tagging;
import de.paladinsinn.torg.codex.data.CodexDataPersistenceTestSupport;
import de.paladinsinn.torg.codex.data.model.EditorialIdentity;
import de.paladinsinn.torg.codex.data.repository.editorial.EditorialAuditRepository;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogSlugs;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.PerkGroup;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Race;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests of {@link JpaEditorialCatalogWriter} against PostgreSQL: compare-and-advance of revisions, the
 * stable slug seed, unique identifiers, relationship guards and deltas, tag creation, and the audit entries. Every
 * test runs in a transaction of its own that is rolled back afterwards, so the shared database keeps no synthetic
 * rows.
 */
@Transactional
class JpaEditorialCatalogWriterIT extends CodexDataPersistenceTestSupport {

    @Autowired
    private JpaEditorialCatalogWriter writer;

    @Autowired
    private JpaEntryTagAdapter entryTags;

    @Autowired
    private EditorialAuditRepository audits;

    @PersistenceContext
    private EntityManager entities;

    @Test
    void revisionOfAStoredRecordIsItsCurrentRevision() {
        UUID id = storedRace("SYN race " + unique(), null).getId();

        assertThat(writer.revision(CatalogArea.RACE, id)).hasValue(0L);
    }

    @Test
    void revisionOfAnUnknownRecordIsEmpty() {
        assertThat(writer.revision(CatalogArea.RACE, UUID.randomUUID())).isEmpty();
    }

    @Test
    void firstRenamePinsTheLegacySlugBase() {
        UUID actor = actor();
        String oldName = "SYN race " + unique();
        String newName = "SYN renamed " + unique();
        var stored = storedRace(oldName, null);

        long revision = writer.update(CatalogArea.RACE, race(stored.getId(), newName), 0L, Relations.NONE, actor);

        assertThat(revision).isEqualTo(1L);
        assertThat(writer.revision(CatalogArea.RACE, stored.getId())).hasValue(1L);
        assertThat(stored.getName()).isEqualTo(newName);
        assertThat(stored.getSlugSeed()).isEqualTo(CatalogSlugs.normalize(oldName));
        assertThat(audits.countByActorId(actor)).isEqualTo(1L);
    }

    @Test
    void updateWithoutRenameKeepsTheSlugDerivedFromTheName() {
        String name = "SYN race " + unique();
        var stored = storedRace(name, null);

        writer.update(CatalogArea.RACE, race(stored.getId(), name), 0L, Relations.NONE, actor());

        assertThat(stored.getSlugSeed()).isNull();
    }

    @Test
    void renameOfASeededRecordKeepsItsSeed() {
        String seed = "syn-seed-" + unique();
        var stored = storedRace("SYN race " + unique(), seed);

        writer.update(CatalogArea.RACE, race(stored.getId(), "SYN renamed " + unique()), 0L, Relations.NONE, actor());

        assertThat(stored.getSlugSeed()).isEqualTo(seed);
    }

    @Test
    void publicationUpdateReplacesItsFields() {
        UUID actor = actor();
        var stored = new de.paladinsinn.torg.codex.data.model.Publication();
        stored.setId(UUID.randomUUID());
        stored.setCodexId("syn-pub-" + unique());
        stored.setName("SYN publication");
        stored.setPrimaryProductId(1);
        entities.persist(stored);
        entities.flush();

        long revision = writer.update(CatalogArea.PUBLICATION, new Publication(stored.getId(), stored.getCodexId(),
                "SYN changed publication", 2, "SYN third party", Set.of(2)), 0L, Relations.NONE, actor);

        assertThat(revision).isEqualTo(1L);
        assertThat(stored.getName()).isEqualTo("SYN changed publication");
        assertThat(stored.getPrimaryProductId()).isEqualTo(2);
        assertThat(stored.getProductIds()).containsExactly(2);
        assertThat(audits.countByActorId(actor)).isEqualTo(1L);
    }

    @Test
    void staleRevisionIsRejected() {
        UUID actor = actor();
        var stored = storedRace("SYN race " + unique(), null);
        Race proposed = race(stored.getId(), "SYN renamed " + unique());

        assertThatThrownBy(() -> writer.update(CatalogArea.RACE, proposed, 3L, Relations.NONE, actor))
                .isInstanceOf(StaleRevisionException.class);
        assertThat(writer.revision(CatalogArea.RACE, stored.getId())).hasValue(0L);
        assertThat(audits.countByActorId(actor)).isZero();
    }

    @Test
    void updateOfAnUnknownRecordReportsItMissing() {
        UUID actor = actor();
        Race proposed = race(UUID.randomUUID(), "SYN race " + unique());

        assertThatThrownBy(() -> writer.update(CatalogArea.RACE, proposed, 0L, Relations.NONE, actor))
                .isInstanceOf(MissingRecordException.class);
    }

    @Test
    void creationReservesACollisionFreeSlugSeed() {
        UUID actor = actor();
        String name = "SYN race " + unique();

        UUID first = writer.create(CatalogArea.RACE, race(UUID.randomUUID(), name), Relations.NONE, actor);
        UUID second = writer.create(CatalogArea.RACE, race(UUID.randomUUID(), name), Relations.NONE, actor);

        String base = CatalogSlugs.normalize(name);
        assertThat(seedOf(first)).isEqualTo(base);
        assertThat(seedOf(second)).isEqualTo(base + "-" + second.toString().substring(0, 8));
        assertThat(writer.revision(CatalogArea.RACE, second)).hasValue(0L);
        assertThat(audits.countByActorId(actor)).isEqualTo(2L);
    }

    @Test
    void publicationIsCreatedWithAGeneratedIdAndAUniqueCodexId() {
        UUID actor = actor();
        String codexId = "syn-pub-" + unique();
        UUID ignored = UUID.randomUUID();

        UUID id = writer.create(CatalogArea.PUBLICATION, new Publication(ignored, codexId, "SYN publication", 7, null,
                Set.of(7)), Relations.NONE, actor);

        var created = entities.find(de.paladinsinn.torg.codex.data.model.Publication.class, id);
        assertThat(id).isNotEqualTo(ignored);
        assertThat(created.getCodexId()).isEqualTo(codexId);
        assertThat(created.getName()).isEqualTo("SYN publication");
        assertThat(audits.countByActorId(actor)).isEqualTo(1L);
        Publication duplicate = new Publication(UUID.randomUUID(), codexId, "SYN other", 8, null, Set.of());
        assertThatThrownBy(() -> writer.create(CatalogArea.PUBLICATION, duplicate, Relations.NONE, actor))
                .isInstanceOfSatisfying(ConflictException.class,
                        conflict -> assertThat(conflict.field()).isEqualTo("codexId"));
    }

    @Test
    void cosmIsCreatedWithAUniqueSlugAndNoSlugSeed() {
        UUID actor = actor();
        String slug = "syn-cosm-" + unique();

        UUID id = writer.create(CatalogArea.COSM, cosm(slug), Relations.NONE, actor);

        var created = entities.find(de.paladinsinn.torg.codex.data.model.Cosm.class, id);
        assertThat(created.getSlug()).isEqualTo(slug);
        assertThat(created.getSlugSeed()).isNull();
        Cosm duplicate = cosm(slug);
        assertThatThrownBy(() -> writer.create(CatalogArea.COSM, duplicate, Relations.NONE, actor))
                .isInstanceOfSatisfying(ConflictException.class,
                        conflict -> assertThat(conflict.field()).isEqualTo("slug"));
    }

    @Test
    void creationGuardsTheRelatedRecordsAndAppliesTheMemberships() {
        UUID actor = actor();
        var perk = new de.paladinsinn.torg.codex.data.model.Perk();
        perk.setName("SYN perk " + unique());
        entities.persist(perk);
        entities.flush();
        String groupName = "SYN group " + unique();
        Relations relations = new Relations(Map.of("perks", new Membership(List.of(perk.getId()), Set.of())),
                List.of(new Guard(CatalogArea.PERK, perk.getId(), 0L)));

        UUID group = writer.create(CatalogArea.PERK_GROUP, new PerkGroup(UUID.randomUUID(), groupName, null,
                Set.of(), null, null, null), relations, actor);

        assertThat(perk.getGroup()).isEqualTo(CatalogSlugs.normalize(groupName));
        assertThat(writer.revision(CatalogArea.PERK, perk.getId())).hasValue(1L);
        assertThat(writer.revision(CatalogArea.PERK_GROUP, group)).hasValue(0L);
        assertThat(audits.countByActorId(actor)).isEqualTo(2L);
    }

    @Test
    void guardsWithoutMembershipsAdvanceTheRelatedRecords() {
        UUID actor = actor();
        var stored = storedRace("SYN race " + unique(), null);
        var related = storedRace("SYN related " + unique(), null);
        Relations relations = new Relations(Map.of(), List.of(new Guard(CatalogArea.RACE, related.getId(), 0L)));

        writer.update(CatalogArea.RACE, race(stored.getId(), stored.getName()), 0L, relations, actor);

        assertThat(writer.revision(CatalogArea.RACE, related.getId())).hasValue(1L);
        assertThat(audits.countByActorId(actor)).isEqualTo(2L);
    }

    @Test
    void changedRelatedRecordFailsTheSave() {
        UUID actor = actor();
        var stored = storedRace("SYN race " + unique(), null);
        var related = storedRace("SYN related " + unique(), null);
        Relations relations = new Relations(Map.of(), List.of(new Guard(CatalogArea.RACE, related.getId(), 5L)));
        Race proposed = race(stored.getId(), stored.getName());

        assertThatThrownBy(() -> writer.update(CatalogArea.RACE, proposed, 0L, relations, actor))
                .isInstanceOf(RelatedConflictException.class);
    }

    @Test
    void taggingCreatesNewTagsAndReusesTagsOfTheSameNameIgnoringCase() {
        UUID actor = actor();
        String tagName = "SYN-tag-" + unique();
        var existing = storedTag("SYN-kept-" + unique());

        UUID first = writer.create(CatalogArea.RACE, race(UUID.randomUUID(), "SYN race " + unique()),
                Relations.NONE.withTagging(new Tagging(Set.of(existing.getId()), List.of(tagName))), actor);
        UUID second = writer.create(CatalogArea.RACE, race(UUID.randomUUID(), "SYN race " + unique()),
                Relations.NONE.withTagging(new Tagging(Set.of(), List.of(tagName.toUpperCase()))), actor);

        Map<UUID, Set<UUID>> assigned = entryTags.tagsOf(CatalogArea.RACE, List.of(first, second));
        UUID created = assigned.get(second).iterator().next();
        assertThat(assigned.get(first)).containsExactlyInAnyOrder(existing.getId(), created);
        assertThat(assigned.get(second)).containsExactly(created);
        var tag = entities.find(de.paladinsinn.torg.codex.data.model.Tag.class, created);
        assertThat(tag.getName()).isEqualTo(tagName);
        assertThat(tag.getSlugSeed()).isEqualTo(CatalogSlugs.normalize(tagName));
        assertThat(audits.countByActorId(actor)).isEqualTo(3L);
    }

    @Test
    void valuesRejectedByTheStoreFailTheSave() {
        UUID actor = actor();
        Publication unnamed = new Publication(UUID.randomUUID(), "syn-pub-" + unique(), null, 1, null, Set.of());

        assertThatThrownBy(() -> writer.create(CatalogArea.PUBLICATION, unnamed, Relations.NONE, actor))
                .isInstanceOf(RejectedWriteException.class);
    }

    /** A local editor identity of its own, so the audit entries of the test can be counted exactly. */
    private UUID actor() {
        EditorialIdentity identity = new EditorialIdentity("https://issuer.test", "syn-" + UUID.randomUUID(),
                "SYN-editor-" + UUID.randomUUID());
        entities.persist(identity);
        entities.flush();
        return identity.getId();
    }

    private de.paladinsinn.torg.codex.data.model.Race storedRace(String name, String slugSeed) {
        var race = new de.paladinsinn.torg.codex.data.model.Race();
        race.setName(name);
        race.setSlugSeed(slugSeed);
        entities.persist(race);
        entities.flush();
        return race;
    }

    private de.paladinsinn.torg.codex.data.model.Tag storedTag(String name) {
        var tag = new de.paladinsinn.torg.codex.data.model.Tag();
        tag.setName(name);
        entities.persist(tag);
        entities.flush();
        return tag;
    }

    private String seedOf(UUID race) {
        return entities.find(de.paladinsinn.torg.codex.data.model.Race.class, race).getSlugSeed();
    }

    private static Race race(UUID id, String name) {
        return new Race(id, name, null, Set.of(), false, Map.of(), null, null, null, null);
    }

    private static Cosm cosm(String slug) {
        return new Cosm(UUID.randomUUID(), slug, "SYN cosm " + unique(), null, Set.of(), Map.of(), null, null);
    }

    private static String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
