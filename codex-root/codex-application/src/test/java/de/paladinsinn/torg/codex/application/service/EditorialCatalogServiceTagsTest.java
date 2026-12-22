/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Change;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.ChoiceQuery;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Relations;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPublicationRegistry;
import de.paladinsinn.torg.codex.application.port.out.EditorialReferenceLookup;
import de.paladinsinn.torg.codex.application.port.out.EditorialRelationshipLookup;
import de.paladinsinn.torg.codex.application.port.out.EntryTagPort;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.id;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.publication;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.query;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.restricted;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.spell;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tags in the editorial use cases (ADR-035): taggable categories expose the tag field and their stored tags, a save
 * passes the validated assignment to the transactional writer together with the entry, and tag choices list all
 * public tags for an entry the editor may edit.
 */
class EditorialCatalogServiceTagsTest {
    private static final String AYSLE = "sourcebook-aysle";
    private static final UUID ACTOR = id("actor");
    private static final UUID CREATED = id("created");
    private final EditorialScope.Grants grants = new EditorialScope.Grants(false, Set.of(AYSLE));
    private final EditorialPermissionsPort permissions = operation -> grants;
    private final Publication aysle = publication(AYSLE, "Aysle");
    private final Spell fireball = spell("Fireball", Set.of(AYSLE), "Burns.");
    private final Tag magic = new Tag(id("tag:magic"), "Magic", null, null, null);
    private final EditorialCatalogWritePort writer = mock(EditorialCatalogWritePort.class);
    private final EntryTagPort assignments = (area, entries) -> Map.of(fireball.id(), Set.of(magic.id()));
    private EditorialCatalogService catalog;

    @BeforeEach
    void setUp() {
        EditorialSources sources = EditorialSources.builder(query(List.of(aysle)), permissions)
                .restricted(CatalogArea.SPELL, restricted(EntityType.SPELL, List.of(fireball), permissions))
                .tags(query(List.of(magic)))
                .build();
        EditorialReferenceLookup references = mock(EditorialReferenceLookup.class);
        catalog = new EditorialCatalogService(sources, permissions, () -> Optional.of(ACTOR), writer,
                references, mock(EditorialPublicationRegistry.class),
                new EditorialRelationships(sources, mock(EditorialRelationshipLookup.class), writer),
                new EditorialMarkupValidator(references))
                .withTags(new EditorialTags(() -> List.of(magic), assignments));
        when(writer.revision(eq(CatalogArea.SPELL), any())).thenReturn(OptionalLong.of(3));
        when(writer.create(eq(CatalogArea.SPELL), any(), any(), eq(ACTOR))).thenReturn(CREATED);
        when(writer.update(eq(CatalogArea.SPELL), any(), anyLong(), any(), eq(ACTOR))).thenReturn(4L);
    }

    @Test
    void taggableCategoriesShowTheTagFieldAndTheStoredTags() {
        assertThat(catalog.fields("spells", fireball.id())).extracting(EditorialCatalog.Field::key).contains("tags");
        assertThat(catalog.fields("spells", null)).extracting(EditorialCatalog.Field::key).contains("tags");
        assertThat(catalog.read("spells", fireball.id()).values().get("tags"))
                .isEqualTo(List.of(Map.of("id", magic.id().toString(), "name", "Magic")));
    }

    @Test
    void savesPassTheAssignmentToTheWriterWithTheEntry() {
        var relations = ArgumentCaptor.forClass(Relations.class);

        catalog.update("spells", fireball.id(), 3L, new Change(Map.of("tags", List.of("new:Fire",
                magic.id().toString())), null));

        verify(writer).update(eq(CatalogArea.SPELL), any(), eq(3L), relations.capture(), eq(ACTOR));
        assertThat(relations.getValue().tagging().assigned()).containsExactly(magic.id());
        assertThat(relations.getValue().tagging().created()).containsExactly("Fire");
    }

    @Test
    void untouchedTagsKeepTheStoredAssignment() {
        var relations = ArgumentCaptor.forClass(Relations.class);

        catalog.update("spells", fireball.id(), 3L, new Change(Map.of("range", "Far"), null));

        verify(writer).update(eq(CatalogArea.SPELL), any(), eq(3L), relations.capture(), eq(ACTOR));
        assertThat(relations.getValue().tagging()).isNull();
    }

    @Test
    void invalidTagsRejectTheSaveBeforeTheWriter() {
        var failure = catchThrowableOfType(EditorialCatalogException.class, () -> catalog.update("spells",
                fireball.id(), 3L, new Change(Map.of("tags", List.of(UUID.randomUUID().toString())), null)));

        assertThat(failure.reason()).isEqualTo(EditorialCatalogException.Reason.INVALID);
        assertThat(failure.issues()).extracting(EditorialCatalog.Issue::field).containsExactly("tags");
        verify(writer, never()).update(any(), any(), anyLong(), any(), any());
    }

    @Test
    void tagChoicesListPublicTagsForAnEntryTheEditorMayEdit() {
        var choices = catalog.choices("spells", new ChoiceQuery(EditorialCatalog.Purpose.RELATIONSHIP,
                fireball.id(), "tags", "mag", 0, 10));
        var creation = catalog.choices("spells", new ChoiceQuery(EditorialCatalog.Purpose.RELATIONSHIP, null,
                "tags", null, 0, 10));
        var hidden = catchThrowableOfType(EditorialCatalogException.class, () -> catalog.choices("spells",
                new ChoiceQuery(EditorialCatalog.Purpose.RELATIONSHIP, UUID.randomUUID(), "tags", null, 0, 10)));

        assertThat(choices.items()).extracting(EditorialCatalog.Summary::markupKey)
                .containsExactly(magic.id().toString());
        assertThat(creation.items()).hasSize(1);
        assertThat(hidden.reason()).isEqualTo(EditorialCatalogException.Reason.NOT_FOUND);
    }

    @Test
    void publicationsHaveNoTagChoices() {
        var failure = catchThrowableOfType(EditorialCatalogException.class, () -> catalog.choices("publications",
                new ChoiceQuery(EditorialCatalog.Purpose.RELATIONSHIP, null, "tags", null, 0, 10)));

        assertThat(failure.reason()).isEqualTo(EditorialCatalogException.Reason.INVALID);
    }
}
