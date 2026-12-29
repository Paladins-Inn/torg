/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.CatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Change;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.ChoiceQuery;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Issue;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Kind;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Purpose;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Summary;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException.Reason;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntryDeleted;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntrySaved;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery.EditorialDetail;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.application.port.out.EditorialImagePort;
import de.paladinsinn.torg.codex.application.port.out.EditorialImagePort.StoredImage;
import de.paladinsinn.torg.codex.application.port.out.EditorialReferenceLookup;
import de.paladinsinn.torg.codex.application.port.out.EditorialRelationshipLookup;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.event.DomainEvent;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.Faction;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Tag;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.assertj.core.api.Assertions.entry;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The editorial use cases of the factions (ADR-025, ADR-043): scope, defaults, slug rule, images, and deletion. */
class EditorialFactionTest {
    private static final String CORE = "core-rulebook";
    private static final String AYSLE = "sourcebook-aysle";
    private static final UUID ACTOR = new UUID(1, 1);
    private static final UUID CREATED = new UUID(1, 2);
    private static final UUID LOGO = new UUID(2, 1);
    private static final UUID SQUARE = new UUID(2, 2);
    private static final UUID WIDE = new UUID(2, 3);
    private static final UUID JPEG = new UUID(2, 4);
    private static final UUID UNSIZED = new UUID(2, 5);
    private static final EditorialScope.Grants CHIEF = new EditorialScope.Grants(true, Set.of());
    private static final EditorialScope.Grants AYSLE_ONLY = new EditorialScope.Grants(false, Set.of(AYSLE));

    private final Faction light = new Faction(new UUID(3, 1), "syn-light", "Syn Light", null, Set.of(AYSLE), "aysle",
            null, "Light.", LOGO, null, null);
    private final Faction council = new Faction(new UUID(3, 2), "syn-council", "Syn Council", null, Set.of(CORE),
            "core-earth", null, "Council.", null, null, null);
    private final Map<UUID, StoredImage> stored = new HashMap<>(Map.of(SQUARE, new StoredImage("image/png", 64, 64),
            WIDE, new StoredImage("image/png", 64, 32), JPEG, new StoredImage("image/jpeg", 64, 64),
            UNSIZED, new StoredImage("image/png", null, null)));
    private final EditorialCatalogWritePort writer = mock(EditorialCatalogWritePort.class);
    private final EditorialReferenceLookup references = mock(EditorialReferenceLookup.class);
    private final List<DomainEvent<?>> events = new ArrayList<>();
    private EditorialScope.Grants grants = CHIEF;
    private EditorialCatalogService catalog;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        when(writer.revision(any(), any())).thenReturn(OptionalLong.of(0));
        RestrictedCatalogQuery<Faction> factions = mock(RestrictedCatalogQuery.class);
        for (Faction faction : List.of(light, council)) {
            when(factions.editorialDetail(faction.id())).thenAnswer(call ->
                    Optional.of(new EditorialDetail<>(faction)).filter(detail -> grants.allows(detail.source())));
        }
        RestrictedCatalogQuery<Cosm> cosms = mock(RestrictedCatalogQuery.class);
        Cosm aysle = new Cosm(new UUID(4, 1), "aysle", "Aysle", null, Set.of(AYSLE), Map.of(), null, null);
        when(cosms.editorialSearch(any(), eq(0), eq(10))).thenReturn(new RestrictedCatalogQuery.EditorialPage(
                List.of(new RestrictedCatalogQuery.EditorialSummary(aysle.id(), aysle.name())), null));
        when(cosms.editorialDetail(aysle.id())).thenReturn(Optional.of(new EditorialDetail<>(aysle)));
        CatalogQuery<Publication> publications = mock(CatalogQuery.class);
        when(publications.peekAll()).thenReturn(List.of());
        CatalogQuery<Tag> tags = mock(CatalogQuery.class);
        when(references.knownPublications(any())).thenAnswer(call -> call.getArgument(0));
        when(references.resolvableReferences(any(), any())).thenReturn(Set.of("aysle", "core-earth"));
        EditorialSources sources = EditorialSources.builder(publications, () -> grants)
                .restricted(CatalogArea.FACTION, factions).restricted(CatalogArea.COSM, cosms).tags(tags).build();
        catalog = new EditorialCatalogService(sources, () -> grants, () -> Optional.of(ACTOR), writer, references,
                new EditorialRelationships(sources, mock(EditorialRelationshipLookup.class), writer),
                new EditorialMarkupValidator(references)).withEvents(events::add)
                .withImages(image -> Optional.ofNullable(stored.get(image)));
        when(writer.create(any(), any(), any(), any())).thenReturn(CREATED);
    }

    private static Change change(final Object... keysAndValues) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            values.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return new Change(values, null);
    }

    private static EditorialCatalogException failure(final ThrowingCallable call) {
        return catchThrowableOfType(EditorialCatalogException.class, call);
    }

    private Faction written() {
        ArgumentCaptor<CatalogEntry> proposed = ArgumentCaptor.forClass(CatalogEntry.class);
        verify(writer).create(eq(CatalogArea.FACTION), proposed.capture(), any(), eq(ACTOR));
        return (Faction) proposed.getValue();
    }

    @Test
    void aFactionWithoutPublicationAndCosmBelongsToTheFreeTierAndToCoreEarth() {
        catalog.create("factions", change("slug", "syn-new", "name", "Syn New"));

        assertThat(written()).returns("syn-new", Faction::slug).returns(Set.of(CORE), Faction::products)
                .returns("core-earth", Faction::cosm);
        assertThat(events).extracting(event -> (Object) event.payload())
                .containsExactly(new EditorialEntrySaved("factions", CREATED, true, ACTOR));
    }

    @Test
    void theFormStartsWithTheDefaultsWithinTheScopeOfTheEditor() {
        assertThat(catalog.initialValues("factions")).containsExactly(entry("publications", List.of(CORE)),
                entry("cosm", "core-earth"));
        assertThat(catalog.initialValues("cosms")).isEmpty();

        grants = AYSLE_ONLY;
        assertThat(catalog.initialValues("factions")).containsEntry("publications", List.of());
        grants = new EditorialScope.Grants(false, Set.of(CORE));
        assertThat(catalog.initialValues("factions")).containsEntry("publications", List.of(CORE));
        assertThat(failure(() -> catalog.initialValues("tags")).reason()).isEqualTo(Reason.DENIED);
    }

    @Test
    void anEditorCreatesOnlyFactionsOfTheOwnPublications() {
        grants = AYSLE_ONLY;

        assertThat(failure(() -> catalog.create("factions", change("slug", "syn-new", "name", "Syn New"))).reason())
                .isEqualTo(Reason.DENIED);
        catalog.create("factions", change("slug", "syn-new", "name", "Syn New", "publications", List.of(AYSLE),
                "cosm", " aysle "));

        assertThat(written()).returns(Set.of(AYSLE), Faction::products).returns("aysle", Faction::cosm);
    }

    @Test
    void theSlugAndTheCosmStayAfterTheCreation() {
        List<Field> fields = catalog.fields("factions", light.id());

        assertThat(fields).filteredOn(field -> !field.mutable()).extracting(Field::key).containsExactly("slug", "cosm");
        assertThat(fields).filteredOn(field -> field.kind() == Kind.IMAGE).extracting(Field::key)
                .containsExactly("logo", "favicon", "icon");
        assertThat(failure(() -> catalog.update("factions", light.id(), change("slug", "other", "cosm", "core-earth")))
                .issues()).extracting(Issue::field, Issue::code).containsExactly(
                tuple("slug", "immutable"),
                tuple("cosm", "immutable"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"new", "x", "1st", "Upper", "a1b2c3d4-0000-4000-8000-000000000001"})
    void aSlugOutsideTheRuleOfTheDcisIsRefused(final String slug) {
        assertThat(failure(() -> catalog.create("factions", change("slug", slug, "name", "Syn"))).issues())
                .extracting(Issue::field, Issue::code).containsExactly(
                        tuple("slug", "format"));
    }

    @ParameterizedTest
    @CsvSource({"name, 100", "systemName, 100", "text, 5000"})
    void theLengthsOfTheDcisApply(final String field, final int max) {
        Map<String, Object> values = new LinkedHashMap<>(Map.of("slug", "syn-new", "name", "Syn"));
        values.put(field, "x".repeat(max));
        catalog.validate("factions", null, new Change(values, null));

        values.put(field, "x".repeat(max + 1));
        assertThat(failure(() -> catalog.validate("factions", null, new Change(values, null))).issues())
                .containsExactly(new Issue(field, "length", "Use at most " + max + " characters."));
    }

    @Test
    void requiredValuesAndMalformedReferencesAreReported() {
        assertThat(failure(() -> catalog.create("factions", change("slug", null, "name", " ", "publications", List.of(),
                "cosm", " ", "logo", "https://example.org/logo.png"))).issues()).extracting(Issue::field)
                .containsExactlyInAnyOrder("slug", "name", "publications", "cosm", "logo");
        assertThat(failure(() -> catalog.create("factions", change("slug", "syn-new", "name", "Syn", "cosm", 5))).issues())
                .containsExactly(new Issue("cosm", "type", "Expected a reference key."));
        assertThat(failure(() -> catalog.create("factions", change("slug", "syn-new", "name", "Syn", "cosm", null,
                "logo", null, "icon", 5))).issues()).extracting(Issue::field, Issue::code).containsExactly(
                tuple("icon", "type"), tuple("cosm", "required"));
        when(references.resolvableReferences(any(), any())).thenReturn(Set.of());
        assertThat(failure(() -> catalog.create("factions", change("slug", "syn-new", "name", "Syn", "cosm", "nowhere")))
                .issues()).extracting(Issue::code).containsExactly("unknown-reference");
    }

    @Test
    void theCosmIsChosenByItsSlug() {
        var choices = catalog.choices("factions", new ChoiceQuery(Purpose.RELATIONSHIP, null, "cosm", null, 0, 10));

        assertThat(choices.items()).extracting(Summary::markupKey).containsExactly("aysle");
    }

    @Test
    void imagesMustExistAndTheFaviconIsASquarePng() {
        for (UUID refused : List.of(WIDE, JPEG, UNSIZED)) {
            assertThat(failure(() -> catalog.update("factions", council.id(), change("favicon", "/images/" + refused)))
                    .issues()).containsExactly(new Issue("favicon", "square-png",
                    "The favicon must be a square PNG image."));
        }
        assertThat(failure(() -> catalog.update("factions", council.id(), change("logo", "/images/" + CREATED)))
                .issues()).extracting(Issue::code).containsExactly("unknown-image");

        var saved = catalog.update("factions", council.id(), change("favicon", "/images/" + SQUARE, "icon",
                "/images/" + JPEG));
        assertThat(saved.values()).containsEntry("logo", null);
        verify(writer).update(eq(CatalogArea.FACTION), eq(new Faction(council.id(), council.slug(), council.name(), null,
                council.products(), council.cosm(), null, "Council.", null, SQUARE, JPEG)), eq(0L), any(), eq(ACTOR));
    }

    @Test
    void aKeptImageIsNotCheckedAgainAndCanBeRemoved() {
        catalog.validate("factions", light.id(), change("name", "Syn Light II", "logo", "/images/" + LOGO));
        catalog.update("factions", light.id(), change("logo", ""));

        verify(writer).update(eq(CatalogArea.FACTION), eq(new Faction(light.id(), light.slug(), light.name(), null,
                light.products(), light.cosm(), null, "Light.", null, null, null)), eq(0L), any(), eq(ACTOR));
        assertThat(EditorialImagePort.NONE.find(LOGO)).isEmpty();
        assertThat(EditorialFields.previewValues(light)).extracting(value -> value.getKey().key()).containsExactly("text");
    }

    @Test
    void anEditorDeletesAFactionOfTheOwnPublications() {
        when(writer.revision(CatalogArea.FACTION, light.id())).thenReturn(OptionalLong.of(4));
        when(writer.delete(CatalogArea.FACTION, light.id(), 4, ACTOR)).thenReturn(5L);
        grants = AYSLE_ONLY;

        catalog.delete("factions", light.id());

        assertThat(events).extracting(DomainEvent::type).containsExactly(EditorialEntryDeleted.TYPE);
        assertThat(events.getFirst().payload()).isEqualTo(new EditorialEntryDeleted("factions", light, 5, ACTOR));
    }

    @Test
    void aFactionOutsideTheScopeIsNotFoundAndStays() {
        grants = AYSLE_ONLY;

        assertThat(failure(() -> catalog.delete("factions", council.id())).reason()).isEqualTo(Reason.NOT_FOUND);
        verify(writer, never()).delete(any(), any(), anyLong(), any());
        assertThat(events).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"cosms", "tags", "publications", "shards"})
    void nobodyDeletesAnotherKindOfEntry(final String area) {
        assertThat(failure(() -> catalog.delete(area, light.id())))
                .returns(Reason.DENIED, EditorialCatalogException::reason)
                .hasMessage("Records of this category cannot be deleted.");
        verify(writer, never()).delete(any(), any(), anyLong(), any());
    }

    @Test
    void failuresOfADeletionBecomeEditorialOutcomesWithoutAnEvent() {
        when(writer.delete(any(), any(), anyLong(), any()))
                .thenThrow(new EditorialCatalogWritePort.StaleRevisionException())
                .thenThrow(new EditorialCatalogWritePort.MissingRecordException())
                .thenThrow(new EditorialCatalogWritePort.RejectedWriteException());

        assertThat(failure(() -> catalog.delete("factions", light.id())).reason()).isEqualTo(Reason.STALE);
        assertThat(failure(() -> catalog.delete("factions", light.id())).reason()).isEqualTo(Reason.NOT_FOUND);
        assertThat(failure(() -> catalog.delete("factions", light.id())).reason()).isEqualTo(Reason.INVALID);
        assertThat(events).isEmpty();
    }
}
