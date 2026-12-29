/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Change;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.ChoiceQuery;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Issue;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Purpose;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.RelationDelta;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Summary;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException.Reason;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntrySaved;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery.EditorialDetail;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery.EditorialPage;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery.EditorialSummary;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialReferenceLookup;
import de.paladinsinn.torg.codex.application.port.out.EditorialRelationshipLookup;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.event.DomainEvent;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.Item;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Shard;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.SpellList;
import de.paladinsinn.torg.codex.domain.model.Tag;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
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
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.spellList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Editorial use cases of the catalog (ADR-025): reads and choices are authorized with the caller's editorial grants,
 * drafts are merged, validated and authorized for their stored and proposed state before they reach the
 * transactional write port, and write-port failures are translated into editorial outcomes.
 */
class EditorialCatalogServiceTest {

    private static final String AYSLE = "sourcebook-aysle";
    private static final String THARKOLD = "sourcebook-tharkold";
    private static final EditorialScope.Grants CHIEF = new EditorialScope.Grants(true, Set.of());
    private static final EditorialScope.Grants AYSLE_ONLY = new EditorialScope.Grants(false, Set.of(AYSLE));
    private static final UUID ACTOR = id("actor");
    private static final UUID CREATED = id("created");

    private final Publication core = publication(OwnedProducts.FREE_TIER, "Core Rulebook");
    private final Publication aysle = publication(AYSLE, "Aysle");
    private final Publication tharkold = publication(THARKOLD, "Tharkold");
    private final Spell fireball = spell("Fireball", Set.of(AYSLE), "Burns.");
    private final Spell lightning = spell("Lightning", Set.of(THARKOLD), "Strikes.");
    private final Spell dual = spell("Dual", Set.of(AYSLE, THARKOLD), null);
    private final SpellList lore = spellList("Aysle Lore", Set.of(AYSLE), List.of(fireball.id()));
    private final Cosm aysleCosm = new Cosm(id("cosm:aysle"), "aysle", "Aysle", null, Set.of(AYSLE), Map.of(), null,
            null);
    private final Item sword = new Item(id("item:sword"), "Sword", null, Set.of(AYSLE), "melee", Set.of(), null, null,
            null, null, null, null, null, null, null, null, null);
    private final Shard visibleShard = shard("Heart of Coyote");
    private final Shard vanishedShard = shard("Vanished");
    private final Tag magic = new Tag(id("tag:magic"), "Magic", null, null, null);

    private EditorialScope.Grants grants = CHIEF;
    private Optional<UUID> actor = Optional.of(ACTOR);
    private final EditorialPermissionsPort permissions = () -> grants;
    private final EditorialCatalogWritePort writer = mock(EditorialCatalogWritePort.class);
    private final EditorialReferenceLookup references = mock(EditorialReferenceLookup.class);
    private final EditorialRelationshipLookup relationLookup = mock(EditorialRelationshipLookup.class);
    @SuppressWarnings("unchecked")
    private final RestrictedCatalogQuery<Shard> shards = mock(RestrictedCatalogQuery.class);
    private EditorialCatalogService catalog;

    private static Shard shard(final String name) {
        return new Shard(id("shard:" + name), name, null, Set.of(AYSLE), Set.of(), null, null, null, null, null, null,
                null);
    }

    @BeforeEach
    void setUp() {
        when(writer.revision(any(), any())).thenReturn(OptionalLong.of(3));
        catalog = catalog(List.of(tharkold, core, aysle));
        Set<String> known = Set.of(OwnedProducts.FREE_TIER, AYSLE, THARKOLD);
        when(references.knownPublications(any())).thenAnswer(invocation -> filter(invocation.getArgument(0), known));
        when(references.resolvableReferences(eq(EntityType.COSM), any()))
                .thenAnswer(invocation -> filter(invocation.getArgument(1), Set.of("aysle")));
        when(references.existing(any(), any()))
                .thenAnswer(invocation -> filter(invocation.getArgument(1), Set.of(magic.id(), sword.id())));
        when(shards.editorialSearch(any(), anyInt(), anyInt())).thenReturn(new EditorialPage(List.of(
                new EditorialSummary(visibleShard.id(), visibleShard.name()),
                new EditorialSummary(vanishedShard.id(), vanishedShard.name())), 2));
        when(shards.editorialDetail(visibleShard.id())).thenReturn(Optional.of(new EditorialDetail<>(visibleShard)));
    }

    private EditorialCatalogService catalog(final List<Publication> publications) {
        return catalog(publications, permissions);
    }

    /** The use cases over sources that authorize with {@code sourcePermissions} instead of the caller's grants. */
    private EditorialCatalogService catalog(final List<Publication> publications,
                                            final EditorialPermissionsPort sourcePermissions) {
        EditorialSources sources = EditorialSources.builder(query(publications), sourcePermissions)
                .restricted(CatalogArea.SPELL, restricted(EntityType.SPELL, List.of(fireball, lightning, dual),
                        sourcePermissions))
                .restricted(CatalogArea.SPELL_LIST, restricted(EntityType.SPELL_LIST, List.of(lore),
                        sourcePermissions))
                .restricted(CatalogArea.COSM, restricted(EntityType.COSM, List.of(aysleCosm), sourcePermissions))
                .restricted(CatalogArea.ITEM, restricted(EntityType.ITEM, List.of(sword), sourcePermissions))
                .restricted(CatalogArea.SHARD, shards)
                .tags(query(List.of(magic)))
                .build();
        return new EditorialCatalogService(sources, permissions, () -> actor, writer, references,
                new EditorialRelationships(sources, relationLookup, writer), new EditorialMarkupValidator(references));
    }

    private static <T> Set<T> filter(final Set<T> requested, final Set<T> known) {
        Set<T> found = new HashSet<>(requested);
        found.retainAll(known);
        return found;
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

    private static ChoiceQuery choice(final Purpose purpose, final UUID record, final String field, final String query,
                                      final int offset, final int limit) {
        return new ChoiceQuery(purpose, record, field, query, offset, limit);
    }

    private static Field field(final List<Field> fields, final String key) {
        return fields.stream().filter(candidate -> candidate.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void searchListsTheEditoriallyReadableRecordsOfACategory() {
        var chief = catalog.search("spells", "", 0, 2);
        assertThat(chief.items()).containsExactly(new Summary("spells", dual.id(), "Dual"),
                new Summary("spells", fireball.id(), "Fireball"));
        assertThat(chief.nextOffset()).isEqualTo(2);

        grants = AYSLE_ONLY;
        assertThat(catalog.search("spells", null, 0, 10).items()).extracting(Summary::id).containsExactly(fireball.id());
    }

    @Test
    void unknownUnsupportedAndUnwiredCategoriesAreNotFound() {
        assertThat(failure(() -> catalog.search("nope", "", 0, 10)).reason()).isEqualTo(Reason.NOT_FOUND);
        assertThat(failure(() -> catalog.search("decks", "", 0, 10)).reason()).isEqualTo(Reason.NOT_FOUND);
        assertThat(failure(() -> catalog.search("races", "", 0, 10)).reason()).isEqualTo(Reason.NOT_FOUND);
    }

    @Test
    void pagesOutsideTheAllowedRangeAreInvalidAtTheirParameter() {
        assertThat(failure(() -> catalog.search("spells", "", -1, 10)).issues())
                .containsExactly(new Issue("offset", "range", "The page is outside the allowed range."));
        assertThat(failure(() -> catalog.search("spells", "", 0, 0)).issues()).extracting(Issue::field)
                .containsExactly("limit");
        assertThat(failure(() -> catalog.choices("spells", choice(Purpose.ASSIGNMENT, null, null, null, 0, 101)))
                .issues()).extracting(Issue::field).containsExactly("limit");
    }

    @Test
    void fieldsOfAStoredRecordFollowTheAuthorityOfTheCaller() {
        assertThat(field(catalog.fields("publications", aysle.id()), "primaryProductId").mutable()).isTrue();
        assertThat(field(catalog.fields("publications", aysle.id()), "codexId").mutable()).isFalse();

        grants = AYSLE_ONLY;
        assertThat(field(catalog.fields("publications", aysle.id()), "primaryProductId").mutable()).isFalse();
        assertThat(failure(() -> catalog.fields("spells", lightning.id())).reason()).isEqualTo(Reason.NOT_FOUND);
    }

    @Test
    void fieldsOfACreationRequireTheAuthorityToCreateInTheCategory() {
        assertThat(field(catalog.fields("tags", null), "name").mutable()).isTrue();

        grants = AYSLE_ONLY;
        assertThat(field(catalog.fields("spells", null), "name").mutable()).isTrue();
        assertThat(failure(() -> catalog.fields("tags", null)))
                .returns(Reason.DENIED, EditorialCatalogException::reason)
                .hasMessage("Only editors-in-chief can create records in this category.");

        grants = EditorialScope.Grants.NONE;
        assertThat(failure(() -> catalog.fields("spells", null)))
                .returns(Reason.DENIED, EditorialCatalogException::reason)
                .hasMessage("You have no editorial publication scope.");
    }

    @Test
    void readReturnsTheStoredValuesWithTheRelationships() {
        when(relationLookup.lists(CatalogArea.SPELL_LIST, fireball.id())).thenReturn(Set.of(lore.id()));

        var spell = catalog.read("spells", fireball.id());
        assertThat(spell.summary()).isEqualTo(new Summary("spells", fireball.id(), "Fireball"));
        assertThat(spell.values()).containsEntry("text", "Burns.").containsEntry("lists",
                List.of(Map.of("id", lore.id().toString(), "name", "Aysle Lore", "editable", true)));

        var tag = catalog.read("tags", magic.id());
        assertThat(tag.values()).containsOnlyKeys("name", "clearanceLevel", "parent");
        grants = AYSLE_ONLY;
        assertThat(failure(() -> catalog.read("spells", lightning.id())).reason()).isEqualTo(Reason.NOT_FOUND);
        when(writer.revision(any(), any())).thenReturn(OptionalLong.empty());
        assertThat(failure(() -> catalog.update("spells", fireball.id(), change("text", "New."))).reason())
                .as("gone at the same moment").isEqualTo(Reason.NOT_FOUND);
    }

    @Test
    void aCreationIsSavedAsTheActiveEditor() {
        when(writer.create(eq(CatalogArea.SPELL), any(), any(), eq(ACTOR))).thenReturn(CREATED);
        grants = AYSLE_ONLY;

        var created = catalog.create("spells", change("name", "Frost", "publications", List.of(AYSLE), "text", "Cold."));

        ArgumentCaptor<CatalogEntry> proposed = ArgumentCaptor.forClass(CatalogEntry.class);
        verify(writer).create(eq(CatalogArea.SPELL), proposed.capture(),
                eq(EditorialCatalogWritePort.Relations.NONE), eq(ACTOR));
        assertThat(proposed.getValue()).isInstanceOfSatisfying(Spell.class,
                spell -> assertThat(spell.products()).containsExactly(AYSLE));
        assertThat(created.summary()).isEqualTo(new Summary("spells", CREATED, "Frost"));

        grants = CHIEF;
        when(writer.create(eq(CatalogArea.PUBLICATION), any(), any(), eq(ACTOR))).thenReturn(CREATED);
        var publication = catalog.create("publications", change("codexId", "sourcebook-new", "name", "New Book"));
        assertThat(publication.summary()).isEqualTo(new Summary("publications", CREATED, "New Book"));
    }

    @Test
    void everySavedEntryPublishesItsEventAndARefusedOneNone() {
        List<DomainEvent<?>> published = new ArrayList<>();
        catalog = catalog.withEvents(published::add);
        when(writer.create(eq(CatalogArea.PUBLICATION), any(), any(), eq(ACTOR))).thenReturn(CREATED)
                .thenThrow(new EditorialCatalogWritePort.ConflictException("name"));
        when(writer.update(eq(CatalogArea.SPELL), any(), eq(3L), any(), eq(ACTOR))).thenReturn(4L);
        Change book = change("codexId", "sourcebook-new", "name", "New Book");

        catalog.create("publications", book);
        catalog.update("spells", fireball.id(), change("text", "Hotter."));
        failure(() -> catalog.create("publications", book));

        assertThat(published).extracting(DomainEvent::type).containsOnly(EditorialEntrySaved.TYPE);
        assertThat(published).extracting(event -> (Object) event.payload()).containsExactly(
                new EditorialEntrySaved("publications", CREATED, true, ACTOR),
                new EditorialEntrySaved("spells", fireball.id(), false, ACTOR));
    }

    @Test
    void aCreationWithoutActiveEditorialIdentityIsDeniedBeforeSaving() {
        actor = Optional.empty();

        assertThat(failure(() -> catalog.create("tags", change("name", "News"))))
                .returns(Reason.DENIED, EditorialCatalogException::reason)
                .hasMessage("No active editorial identity.");
        verify(writer, never()).create(any(), any(), any(), any());
    }

    @Test
    void writePortFailuresOfACreationBecomeEditorialOutcomes() {
        Change tag = change("name", "News");
        when(writer.create(any(), any(), any(), any())).thenThrow(new EditorialCatalogWritePort.ConflictException("name"))
                .thenThrow(new EditorialCatalogWritePort.RelatedConflictException())
                .thenThrow(new EditorialCatalogWritePort.RejectedWriteException());

        assertThat(failure(() -> catalog.create("tags", tag)))
                .returns(Reason.CONFLICT, EditorialCatalogException::reason)
                .extracting(EditorialCatalogException::issues).asList()
                .containsExactly(new Issue("name", "duplicate", "This identifier is already used by another record."));
        assertThat(failure(() -> catalog.create("tags", tag)).issues()).extracting(Issue::code)
                .containsExactly("related-changed");
        assertThat(failure(() -> catalog.create("tags", tag)))
                .returns(Reason.INVALID, EditorialCatalogException::reason)
                .hasMessageContaining("rejected a value");
    }

    @Test
    void anUpdateIsSavedAgainstTheRevisionReadBeforeTheRecord() {
        when(writer.update(eq(CatalogArea.SPELL), any(), eq(3L), any(), eq(ACTOR))).thenReturn(4L);
        grants = AYSLE_ONLY;

        var updated = catalog.update("spells", fireball.id(), change("text", "Hotter."));

        assertThat(updated.values()).containsEntry("text", "Hotter.");

        grants = CHIEF;
        when(writer.update(eq(CatalogArea.PUBLICATION), any(), eq(3L), any(), eq(ACTOR))).thenReturn(4L);
        assertThat(catalog.update("publications", aysle.id(), change("name", "Aysle Revised")).values())
                .containsEntry("name", "Aysle Revised");
    }

    @Test
    void writePortFailuresOfAnUpdateBecomeEditorialOutcomes() {
        Change text = change("text", "New.");
        doThrow(new EditorialCatalogWritePort.StaleRevisionException(),
                new EditorialCatalogWritePort.MissingRecordException(),
                new EditorialCatalogWritePort.ConflictException("slug"),
                new EditorialCatalogWritePort.RelatedConflictException(),
                new EditorialCatalogWritePort.RejectedWriteException())
                .when(writer).update(any(), any(), anyLong(), any(), any());

        assertThat(failure(() -> catalog.update("spells", fireball.id(), text)).reason()).isEqualTo(Reason.STALE);
        assertThat(failure(() -> catalog.update("spells", fireball.id(), text)).reason()).isEqualTo(Reason.NOT_FOUND);
        assertThat(failure(() -> catalog.update("spells", fireball.id(), text)).issues())
                .containsExactly(new Issue("slug", "duplicate", "This identifier is already used by another record."));
        assertThat(failure(() -> catalog.update("spells", fireball.id(), text)))
                .returns(Reason.CONFLICT, EditorialCatalogException::reason);
        assertThat(failure(() -> catalog.update("spells", fireball.id(), text)).reason()).isEqualTo(Reason.INVALID);
    }

    @Test
    void aStoredRecordOutsideTheScopeIsIndistinguishableFromAMissingOne() {
        grants = AYSLE_ONLY;

        assertThat(failure(() -> catalog.validate("spells", lightning.id(), change("text", "x"))).reason())
                .isEqualTo(Reason.NOT_FOUND);
        assertThat(failure(() -> catalog.validate("spells", id("missing"), change("text", "x"))).reason())
                .isEqualTo(Reason.NOT_FOUND);
    }

    @Test
    void theStoredRecordIsAuthorizedWithTheCallersGrantsEvenWhenTheSourceWouldShowIt() {
        EditorialCatalogService overShownSources = catalog(List.of(tharkold, core, aysle), () -> CHIEF);
        grants = AYSLE_ONLY;

        assertThat(failure(() -> overShownSources.validate("spells", lightning.id(), change("text", "x"))).reason())
                .isEqualTo(Reason.NOT_FOUND);
        assertThat(failure(() -> overShownSources.choices("spells", choice(Purpose.DRM_MARKER, lightning.id(), null,
                null, 0, 10))).reason()).isEqualTo(Reason.NOT_FOUND);
        assertThatCode(() -> overShownSources.validate("spells", fireball.id(), change("text", "x")))
                .doesNotThrowAnyException();
    }

    @Test
    void onlyEditorsInChiefChangeStorefrontIdentifiers() {
        grants = AYSLE_ONLY;

        assertThat(failure(() -> catalog.validate("publications", aysle.id(), change("productIds", List.of(1234)))))
                .returns(Reason.DENIED, EditorialCatalogException::reason)
                .hasMessage("Only editors-in-chief can change storefront identifiers.");
        assertThatCode(() -> catalog.validate("publications", aysle.id(), change("name", "Aysle 2"))).doesNotThrowAnyException();
    }

    @Test
    void malformedValuesAndUnknownReferencesAreInvalid() {
        assertThat(failure(() -> catalog.validate("spells", null, change("name", 5, "publications", List.of(AYSLE)))))
                .returns(Reason.INVALID, EditorialCatalogException::reason)
                .extracting(EditorialCatalogException::issues).asList().extracting("code").contains("type");
        assertThat(failure(() -> catalog.validate("spells", null,
                change("name", "Ghost", "publications", List.of("sourcebook-ghost")))).issues())
                .containsExactly(new Issue("publications", "unknown-reference", "A selected record does not exist."));
        assertThat(failure(() -> catalog.validate("items", null,
                change("name", "Lamp", "publications", List.of(AYSLE), "cosms", List.of("nowhere")))).issues())
                .extracting(Issue::field).containsExactly("cosms");
        assertThat(failure(() -> catalog.validate("tags", null,
                change("name", "Fire", "parent", id("no-tag").toString()))).issues())
                .extracting(Issue::field).containsExactly("parent");
        assertThat(failure(() -> catalog.validate("spells", fireball.id(),
                change("text", "<IF:sourcebook-ghost>x</IF>"))).issues())
                .extracting(Issue::code).containsExactly("unknown-publication");
    }

    @Test
    void knownReferencesOfEveryTargetKindAreAccepted() {
        assertThatCode(() -> catalog.validate("items", null,
                change("name", "Lamp", "publications", List.of(AYSLE), "cosms", List.of("aysle"))))
                .doesNotThrowAnyException();
        assertThatCode(() -> catalog.validate("tags", null, change("name", "Fire", "parent", magic.id().toString())))
                .doesNotThrowAnyException();
        clearInvocations(references);
        assertThatCode(() -> catalog.validate("spells", dual.id(), change("publications", List.of(AYSLE))))
                .doesNotThrowAnyException();
        verify(references, never()).knownPublications(any());
    }

    @Test
    void relationshipProblemsMakeTheDraftInvalid() {
        Change join = new Change(Map.of(), Map.of("lists", new RelationDelta(Set.of(id("no-list")), null)));

        assertThat(failure(() -> catalog.validate("spells", fireball.id(), join)).issues()).extracting(Issue::code)
                .containsExactly("unavailable");
    }

    @Test
    void foreignConditionsAndAssignmentsOfAScopedEditorAreDenied() {
        grants = AYSLE_ONLY;

        assertThat(failure(() -> catalog.validate("spells", fireball.id(), change("text", "<IF:sourcebook-tharkold>x</IF>"))))
                .returns(Reason.DENIED, EditorialCatalogException::reason)
                .hasMessage("The change refers to publications outside your editorial scope.")
                .extracting(EditorialCatalogException::issues).asList().extracting("code")
                .containsExactly(EditorialMarkupValidator.OUT_OF_SCOPE);
        assertThat(failure(() -> catalog.validate("spells", fireball.id(), change("publications", List.of(AYSLE, THARKOLD)))))
                .returns(Reason.DENIED, EditorialCatalogException::reason)
                .returns(List.of(), EditorialCatalogException::issues);
    }

    @Test
    void assignmentChoicesOfferThePublicationsTheCallerMayWrite() {
        assertThat(failure(() -> catalog.choices("tags", choice(Purpose.ASSIGNMENT, null, null, null, 0, 10)))
                .issues()).containsExactly(new Issue("purpose", "unsupported",
                        "This category has no publication assignments."));

        var all = catalog.choices("spells", choice(Purpose.ASSIGNMENT, null, null, null, 0, 2));
        assertThat(all.items()).containsExactly(new Summary("publications", aysle.id(), "Aysle", AYSLE),
                new Summary("publications", core.id(), "Core Rulebook", OwnedProducts.FREE_TIER));
        assertThat(all.nextOffset()).isEqualTo(2);
        var rest = catalog.choices("spells", choice(Purpose.ASSIGNMENT, null, null, null, 2, 2));
        assertThat(rest.items()).extracting(Summary::name).containsExactly("Tharkold");
        assertThat(rest.nextOffset()).isNull();
        assertThat(catalog.choices("spells", choice(Purpose.ASSIGNMENT, null, null, " THAR ", 0, 10)).items())
                .extracting(Summary::name).containsExactly("Tharkold");
        assertThat(catalog.choices("spells", choice(Purpose.ASSIGNMENT, null, null, "sourcebook", 0, 10)).items())
                .extracting(Summary::name).containsExactly("Aysle", "Tharkold");

        grants = AYSLE_ONLY;
        assertThat(catalog.choices("spells", choice(Purpose.ASSIGNMENT, null, null, "", 0, 10)).items())
                .extracting(Summary::name).containsExactly("Aysle");
    }

    @Test
    void markerChoicesNeverOfferTheFreeTierAndAuthorizeTheEditedRecord() {
        assertThat(failure(() -> catalog.choices("tags", choice(Purpose.DRM_MARKER, null, null, null, 0, 10))).issues())
                .extracting(Issue::code).containsExactly("unsupported");
        assertThat(catalog.choices("spells", choice(Purpose.DRM_MARKER, null, null, null, 0, 10)).items())
                .extracting(Summary::name).containsExactly("Aysle", "Tharkold");

        grants = AYSLE_ONLY;
        assertThat(catalog.choices("spells", choice(Purpose.DRM_MARKER, fireball.id(), null, null, 0, 10)).items())
                .extracting(Summary::name).containsExactly("Aysle");
        assertThat(failure(() -> catalog.choices("spells", choice(Purpose.DRM_MARKER, lightning.id(), null, null, 0,
                10))).reason()).isEqualTo(Reason.NOT_FOUND);
    }

    @Test
    void relationshipChoicesNeedAReferenceFieldOfTheCategory() {
        assertThat(failure(() -> catalog.choices("spells", choice(Purpose.RELATIONSHIP, null, null, null, 0, 10)))
                .issues()).containsExactly(new Issue("field", "unknown-field", "Choose a reference field of the category."));
        assertThat(failure(() -> catalog.choices("spells", choice(Purpose.RELATIONSHIP, null, "name", null, 0, 10)))
                .issues()).extracting(Issue::code).containsExactly("unknown-field");
    }

    @Test
    void relationshipChoicesOfferEditableRecordsWithTheirReferenceKeys() {
        when(relationLookup.lists(CatalogArea.SPELL_LIST, fireball.id())).thenReturn(Set.of(lore.id()));

        assertThat(catalog.choices("spells", choice(Purpose.RELATIONSHIP, null, "lists", null, 0, 10)).items())
                .containsExactly(new Summary("spell-lists", lore.id(), "Aysle Lore"));
        assertThat(catalog.choices("spells", choice(Purpose.RELATIONSHIP, fireball.id(), "lists", null, 0, 10))
                .items()).isEmpty();
        assertThat(catalog.choices("spells", choice(Purpose.RELATIONSHIP, null, "publications", "aysle", 0, 10))
                .items()).extracting(Summary::markupKey).containsExactly(AYSLE);
        assertThat(catalog.choices("items", choice(Purpose.RELATIONSHIP, null, "cosms", null, 0, 10)).items())
                .containsExactly(new Summary("cosms", aysleCosm.id(), "Aysle", "aysle"));
        assertThat(catalog.choices("tags", choice(Purpose.RELATIONSHIP, null, "parent", null, 0, 10)).items())
                .containsExactly(new Summary("tags", magic.id(), "Magic", magic.id().toString()));
        var shardRefs = catalog.choices("shards", choice(Purpose.RELATIONSHIP, null, "cosms", null, 0, 10));
        assertThat(shardRefs.items()).extracting(Summary::area).containsExactly("cosms");
    }

    @Test
    void codexLinkChoicesDependOnlyOnTheTargetCategory() {
        assertThat(failure(() -> catalog.choices("publications", choice(Purpose.CODEX_LINK, null, null, null, 0, 10)))
                .issues()).extracting(Issue::field).containsExactly("purpose");
        assertThat(failure(() -> catalog.choices("cosms", choice(Purpose.CODEX_LINK, aysleCosm.id(), null, null, 0, 10)))
                .issues()).extracting(Issue::field).containsExactly("record");
        assertThat(failure(() -> catalog.choices("cosms", choice(Purpose.CODEX_LINK, null, "text", null, 0, 10)))
                .issues()).extracting(Issue::field).containsExactly("field");

        assertThat(catalog.choices("cosms", choice(Purpose.CODEX_LINK, null, null, null, 0, 10)).items())
                .containsExactly(new Summary("cosms", aysleCosm.id(), "Aysle", "<cosm:aysle>"));
        assertThat(catalog.choices("spells", choice(Purpose.CODEX_LINK, null, null, "fire", 0, 10)).items())
                .extracting(Summary::markupKey).containsExactly("<spell:fireball>");
        assertThat(catalog.choices("items", choice(Purpose.CODEX_LINK, null, null, null, 0, 10)).items())
                .extracting(Summary::markupKey).containsExactly("<item:" + sword.id() + ">");
        var shardLinks = catalog.choices("shards", choice(Purpose.CODEX_LINK, null, null, null, 0, 10));
        assertThat(shardLinks.items()).extracting(Summary::markupKey).containsExactly("<shard:heart-of-coyote>");
        assertThat(shardLinks.nextOffset()).isEqualTo(2);
    }

    @Test
    void theSimulationNamesAssignedAndConditionedPublicationsWithinTheGrantsButNeverTheFreeTier() {
        var simulation = catalog.simulation("spells", fireball.id(),
                change("text", "<IF:sourcebook-tharkold>T</IF> <IF:core-rulebook>C</IF>"));

        assertThat(simulation.publications()).containsExactly(aysle, tharkold);
        assertThat(simulation.draft()).isInstanceOfSatisfying(Spell.class,
                spell -> assertThat(spell.text()).startsWith("<IF:sourcebook-tharkold>"));

        grants = new EditorialScope.Grants(false, Set.of(AYSLE, THARKOLD));
        assertThat(catalog.simulation("spells", dual.id(), change("text", "plain")).publications())
                .containsExactly(aysle, tharkold);

        grants = CHIEF;
        assertThat(catalog.simulation("tags", magic.id(), change("name", "Magic 2")).publications()).isEmpty();
    }

    @Test
    void legacyConditionsOfAPublicationOutsideTheScopeAreNeverSimulatedForAScopedEditor() {
        Publication partner = new Publication(id("publication:partner"), "partner-line", "Partner Line", 0,
                "<IF:sourcebook-tharkold>Tharkold partner</IF>", Set.of());
        EditorialCatalogService withPartner = catalog(List.of(tharkold, partner, aysle));
        grants = new EditorialScope.Grants(false, Set.of("partner-line"));

        var simulation = withPartner.simulation("publications", partner.id(), change("name", "Partner Line 2"));

        assertThat(simulation.publications()).isEmpty();
        assertThat(simulation.draft().name()).isEqualTo("Partner Line 2");

        grants = CHIEF;
        assertThat(withPartner.simulation("publications", partner.id(), change("name", "Partner Line 2"))
                .publications()).containsExactly(tharkold);
    }
}
