/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Change;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Issue;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Kind;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.RelationDelta;
import de.paladinsinn.torg.codex.application.service.EditorialFields.Access;
import de.paladinsinn.torg.codex.application.service.EditorialFields.Merge;
import de.paladinsinn.torg.codex.application.service.EditorialFields.Prop;
import de.paladinsinn.torg.codex.application.service.EditorialFields.Values;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.Article;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.Item;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.SpellList;
import de.paladinsinn.torg.codex.domain.model.Tag;
import de.paladinsinn.torg.codex.domain.model.Vehicle;
import de.paladinsinn.torg.codex.domain.model.VehicleWeapon;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static de.paladinsinn.torg.codex.application.service.EditorialFieldsFixtures.GROUP_ID;
import static de.paladinsinn.torg.codex.application.service.EditorialFieldsFixtures.ID;
import static de.paladinsinn.torg.codex.application.service.EditorialFieldsFixtures.MEMBER_ID;
import static de.paladinsinn.torg.codex.application.service.EditorialFieldsFixtures.OTHER_ID;
import static de.paladinsinn.torg.codex.application.service.EditorialFieldsFixtures.OTHER_WEAPON_ID;
import static de.paladinsinn.torg.codex.application.service.EditorialFieldsFixtures.PARENT_ID;
import static de.paladinsinn.torg.codex.application.service.EditorialFieldsFixtures.WEAPON_ID;
import static de.paladinsinn.torg.codex.application.service.EditorialFieldsFixtures.full;
import static de.paladinsinn.torg.codex.application.service.EditorialFieldsFixtures.sparse;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;
import static org.assertj.core.api.Assertions.tuple;

class EditorialFieldsTest {
    private static final UUID NEW_RECORD = new UUID(0L, 0L);
    private static final Set<String> IDENTITY = Set.of("name", "publications", "clearanceLevel", "codexId", "slug");

    private final List<Issue> issues = new ArrayList<>();

    static Stream<CatalogArea> areas() {
        return EditorialFieldsFixtures.supportedAreas();
    }

    static Stream<Arguments> relationshipKeys() {
        return Stream.of(
                Arguments.of(CatalogArea.PERK, List.of("group")),
                Arguments.of(CatalogArea.PERK_GROUP, List.of("perks")),
                Arguments.of(CatalogArea.SPELL, List.of("lists")),
                Arguments.of(CatalogArea.MIRACLE, List.of("lists")),
                Arguments.of(CatalogArea.POWER, List.of("lists")),
                Arguments.of(CatalogArea.SPELL_LIST, List.of("unlockingPerks", "spells")),
                Arguments.of(CatalogArea.MIRACLE_LIST, List.of("unlockingPerks", "miracles")),
                Arguments.of(CatalogArea.POWER_LIST, List.of("unlockingPerks", "powers")),
                Arguments.of(CatalogArea.COSM, List.of()),
                Arguments.of(CatalogArea.ITEM, List.of()),
                Arguments.of(CatalogArea.TAG, List.of()));
    }

    private static Map<String, Object> map(Object... keysAndValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            map.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return map;
    }

    private Merge update(CatalogArea area, CatalogEntry saved, boolean chief, Object... keysAndValues) {
        return EditorialFields.merge(area, saved, new Change(map(keysAndValues), null), chief, issues);
    }

    private Merge create(CatalogArea area, Object... keysAndValues) {
        return EditorialFields.merge(area, null, new Change(map(keysAndValues), null), true, issues);
    }

    @Nested
    class Categories {
        @Test
        void supportsTheSeventeenEditorialCategoriesButNoDecks() {
            assertThat(areas()).hasSize(17);
            assertThat(EditorialFields.supported(CatalogArea.DECK)).isFalse();
        }

        @Test
        void rejectsUnsupportedCategories() {
            assertThatThrownBy(() -> EditorialFields.fields(CatalogArea.DECK, true, true))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Unsupported editorial category DECK");
        }

        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialFieldsTest#areas")
        void describesEveryValueAndRelationshipField(CatalogArea area) {
            List<Field> fields = EditorialFields.fields(area, true, true);

            assertThat(fields).allMatch(Field::mutable);
            assertThat(fields).filteredOn(field -> !field.relationship()).extracting(Field::key)
                    .containsExactlyElementsOf(EditorialFields.values(full(area)).keySet());
            assertThat(fields).filteredOn(Field::relationship).extracting(Field::key)
                    .containsExactlyElementsOf(EditorialFields.relationships(area).stream().map(Prop::key).toList());
            assertThat(fields).filteredOn(field -> field.key().equals("name")).singleElement()
                    .satisfies(field -> assertThat(field.required()).isTrue());
        }

        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialFieldsTest#relationshipKeys")
        void listsRelationshipFieldsInDescriptorOrder(CatalogArea area, List<String> keys) {
            assertThat(EditorialFields.relationships(area)).extracting(Prop::key).containsExactlyElementsOf(keys);
            assertThat(EditorialFields.relationships(area)).allMatch(prop -> prop.targetArea() != null);
        }

        @Test
        void clearanceIsAnEnumWithChoices() {
            Field clearance = EditorialFields.fields(CatalogArea.TAG, false, false).stream()
                    .filter(field -> field.key().equals("clearanceLevel")).findFirst().orElseThrow();

            assertThat(clearance.kind()).isEqualTo(Kind.ENUM);
            assertThat(clearance.choices()).isEqualTo(EditorialCodecs.clearanceChoices());
        }

        @Test
        void identifiersAreFixedAfterCreationAndStorefrontIdsAreChiefOnly() {
            Map<String, Boolean> editor = mutability(CatalogArea.PUBLICATION, false, false);
            Map<String, Boolean> chief = mutability(CatalogArea.PUBLICATION, false, true);
            Map<String, Boolean> creation = mutability(CatalogArea.PUBLICATION, true, false);

            assertThat(editor).containsExactly(entry("codexId", false), entry("name", true), entry("thirdParty", true),
                    entry("primaryProductId", false), entry("productIds", false));
            assertThat(chief).containsEntry("codexId", false).containsEntry("primaryProductId", true)
                    .containsEntry("productIds", true);
            assertThat(creation).containsEntry("codexId", true).containsEntry("primaryProductId", false);
            assertThat(mutability(CatalogArea.COSM, false, true)).containsEntry("slug", false);
        }

        private Map<String, Boolean> mutability(CatalogArea area, boolean create, boolean chief) {
            Map<String, Boolean> mutable = new LinkedHashMap<>();
            EditorialFields.fields(area, create, chief).forEach(field -> mutable.put(field.key(), field.mutable()));
            return mutable;
        }

        @Test
        void neverFieldsAreNeverMutable() {
            Prop prop = new Prop("legacy", "Legacy", EditorialCodecs.text(Kind.TEXT), false, Access.NEVER, null, e -> null);

            assertThat(prop.field(true, true).mutable()).isFalse();
            assertThat(prop.field(true, true).relationship()).isFalse();
            assertThat(prop.field(true, true).choices()).isEmpty();
        }

        @Test
        void relationshipLookupIgnoresValueAndUnknownFields() {
            assertThat(EditorialFields.relationship(CatalogArea.SPELL, "lists")).get().extracting(Prop::targetArea)
                    .isEqualTo(CatalogArea.SPELL_LIST.slug());
            assertThat(EditorialFields.relationship(CatalogArea.SPELL, "name")).isEmpty();
            assertThat(EditorialFields.relationship(CatalogArea.SPELL, "unknown")).isEmpty();
        }

        @Test
        void referenceLookupFindsOnlyFieldsWithATargetArea() {
            assertThat(EditorialFields.reference(CatalogArea.ITEM, "publications")).get().extracting(Prop::targetArea)
                    .isEqualTo(CatalogArea.PUBLICATION.slug());
            assertThat(EditorialFields.reference(CatalogArea.VEHICLE, "weaponry")).get().extracting(Prop::targetArea)
                    .isEqualTo(CatalogArea.ITEM.slug());
            assertThat(EditorialFields.reference(CatalogArea.TAG, "parent")).get().extracting(Prop::targetArea)
                    .isEqualTo(CatalogArea.TAG.slug());
            assertThat(EditorialFields.reference(CatalogArea.ITEM, "name")).isEmpty();
            assertThat(EditorialFields.reference(CatalogArea.ITEM, "unknown")).isEmpty();
        }

        @Test
        void storedCosmsOfRecordsWithoutCosmsAreEmpty() {
            Prop cosms = EditorialFields.reference(CatalogArea.ITEM, "cosms").orElseThrow();

            assertThat(cosms.getter().apply(full(CatalogArea.ARTICLE))).isEqualTo(Set.of());
            assertThat(cosms.getter().apply(full(CatalogArea.ITEM))).isEqualTo(Set.of("aysle"));
        }

        @Test
        void relationshipGettersExposeTheStoredMembers() {
            assertThat(EditorialFields.relationship(CatalogArea.SPELL_LIST, "spells").orElseThrow().getter()
                    .apply(full(CatalogArea.SPELL_LIST))).isEqualTo(List.of(MEMBER_ID));
            assertThat(EditorialFields.relationship(CatalogArea.SPELL_LIST, "unlockingPerks").orElseThrow().getter()
                    .apply(full(CatalogArea.SPELL_LIST))).isEqualTo(Set.of("arcane"));
            assertThat(EditorialFields.relationship(CatalogArea.PERK, "group").orElseThrow().getter()
                    .apply(full(CatalogArea.PERK))).isEqualTo(GROUP_ID);
            assertThat(EditorialFields.relationship(CatalogArea.PERK_GROUP, "perks").orElseThrow().getter()
                    .apply(full(CatalogArea.PERK_GROUP))).isEqualTo(Set.of());
        }
    }

    @Nested
    class ValuesAndTexts {
        @Test
        void rendersEditorialValuesOfAVehicle() {
            assertThat(EditorialFields.values(full(CatalogArea.VEHICLE)))
                    .containsEntry("name", "Car")
                    .containsEntry("publications", List.of("core-rules"))
                    .containsEntry("clearanceLevel", "alpha")
                    .containsEntry("cosms", List.of("aysle"))
                    .containsEntry("unique", true)
                    .containsEntry("price", map("money", 5000L, "influence", 15))
                    .containsEntry("weaponry", List.of(map("weapon", WEAPON_ID.toString(), "ammo", "100", "amount", "2")));
        }

        @Test
        void rendersEditorialValuesOfAPublication() {
            assertThat(EditorialFields.values(full(CatalogArea.PUBLICATION))).containsExactly(
                    entry("codexId", "core-rules"), entry("name", "Core Rules"), entry("thirdParty", "Ulisses"),
                    entry("primaryProductId", 123), entry("productIds", List.of(123, 456)));
        }

        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialFieldsTest#areas")
        void sparseRecordsRenderEmptyValues(CatalogArea area) {
            Map<String, Object> values = EditorialFields.values(sparse(area));

            assertThat(values).containsEntry("name", null);
            assertThat(values.values()).allMatch(value -> value == null || value instanceof List<?> list && list.isEmpty()
                    || value instanceof Map<?, ?> parts && parts.values().stream().allMatch(part -> part == null)
                    || Boolean.FALSE.equals(value) || Integer.valueOf(0).equals(value));
        }

        @Test
        void collectsAllTextFragmentsWithTheirPaths() {
            assertThat(EditorialFields.texts(full(CatalogArea.SPELL))).containsExactly(
                    entry("name", "Fireball"), entry("axiom", "Magic 12"), entry("requiredSkills.alteration", "alteration"),
                    entry("castingTime", "1 action"), entry("dn.level", "Standard"), entry("dn.text", "10"),
                    entry("range", "50 m"), entry("duration", "Instant"), entry("text", "Spell text"));
        }

        @Test
        void collectsNestedThreatAndVehicleTexts() {
            assertThat(EditorialFields.texts(full(CatalogArea.THREAT)))
                    .containsEntry("skills.melee", "melee").containsEntry("skills.melee.value", "12")
                    .containsEntry("equipment.0", "Axe").containsEntry("equipment.1", "Shield")
                    .containsEntry("perks.0", "Brute")
                    .containsEntry("specialAbilities.Rage", "Rage").containsEntry("specialAbilities.Rage.text", "Furious");
            assertThat(EditorialFields.texts(full(CatalogArea.VEHICLE)))
                    .containsEntry("weaponry.0.ammo", "100").containsEntry("weaponry.0.amount", "2")
                    .doesNotContainKey("price").doesNotContainKey("publications");
        }

        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialFieldsTest#areas")
        void textsCoverTheNameButNoRelationships(CatalogArea area) {
            CatalogEntry entry = full(area);
            Map<String, String> texts = EditorialFields.texts(entry);

            assertThat(texts).containsEntry("name", entry.name());
            EditorialFields.relationships(area).forEach(prop -> assertThat(texts).doesNotContainKey(prop.key()));
            assertThat(EditorialFields.texts(sparse(area))).containsEntry("name", null);
        }

        @Test
        void noRecordHasNoTexts() {
            assertThat(EditorialFields.texts(null)).isEmpty();
        }

        @ParameterizedTest
        @CsvSource({
            "SPELL, name, name",
            "SPELL, dn.level, dn.level",
            "COSM, axioms.Magic, axioms",
            "THREAT, equipment.1, equipment",
            "VEHICLE, weaponry.0.ammo, weaponry",
            "SPELL, unknown.part, unknown"
        })
        void reportsRepeatedFragmentsAtTheirField(CatalogArea area, String textKey, String location) {
            assertThat(EditorialFields.location(area, textKey)).isEqualTo(location);
        }
    }

    @Nested
    class Preview {
        @Test
        void listsFilledValuesWithoutIdentityOrReferences() {
            assertThat(labelled(EditorialFields.previewValues(full(CatalogArea.PERK))))
                    .containsExactly(entry("Contradiction", "Yes"), entry("Prerequisites", "Prerequisites"),
                            entry("Text", "Perk text"));
        }

        @Test
        void rendersRecordsAsPlainText() {
            assertThat(labelled(EditorialFields.previewValues(full(CatalogArea.COSM))))
                    .containsExactly(entry("Axioms", "Magic 24, Social 16"), entry("Text", "Cosm text"),
                            entry("World laws", "World laws"));
            assertThat(labelled(EditorialFields.previewValues(full(CatalogArea.ITEM))))
                    .containsEntry("Price", "300 (12)").containsEntry("Type", "Melee");
        }

        @Test
        void skipsEmptyAndBlankValues() {
            Cosm blank = new Cosm(ID, "aysle", "Aysle", null, Set.of(), Map.of(), " ", null);

            assertThat(EditorialFields.previewValues(blank)).isEmpty();
            assertThat(EditorialFields.previewValues(full(CatalogArea.TAG))).isEmpty();
            assertThat(labelled(EditorialFields.previewValues(sparse(CatalogArea.RACE))))
                    .containsExactly(entry("Major race", "No"));
        }

        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialFieldsTest#areas")
        void neverPreviewsIdentityOrReferenceFields(CatalogArea area) {
            List<Map.Entry<Field, String>> preview = EditorialFields.previewValues(full(area));

            assertThat(preview).allSatisfy(value -> {
                assertThat(IDENTITY).doesNotContain(value.getKey().key());
                assertThat(value.getKey().kind()).isNotEqualTo(Kind.REFERENCE);
                assertThat(value.getValue()).isNotBlank();
            });
        }

        private Map<String, String> labelled(List<Map.Entry<Field, String>> preview) {
            Map<String, String> labelled = new LinkedHashMap<>();
            preview.forEach(value -> labelled.put(value.getKey().label(), value.getValue()));
            return labelled;
        }
    }

    @Nested
    class RoundTrip {
        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialFieldsTest#areas")
        void createsAnEquivalentRecordFromTheRenderedValues(CatalogArea area) {
            Map<String, Object> values = EditorialFields.values(full(area));

            Merge merge = EditorialFields.merge(area, null, new Change(values, null), true, issues);

            assertThat(issues).isEmpty();
            assertThat(merge.denied()).isFalse();
            assertThat(merge.proposed().id()).isEqualTo(NEW_RECORD);
            assertThat(merge.proposed().catalogArea()).isEqualTo(area);
            assertThat(merge.proposed().slugSeed()).isNull();
            assertThat(EditorialFields.values(merge.proposed())).isEqualTo(values);
        }

        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialFieldsTest#areas")
        void resubmittingTheSavedValuesIsNoChange(CatalogArea area) {
            CatalogEntry saved = full(area);

            Merge merge = EditorialFields.merge(area, saved, new Change(EditorialFields.values(saved), null), false, issues);

            assertThat(issues).isEmpty();
            assertThat(merge.denied()).isFalse();
            assertThat(merge.added()).isEmpty();
            assertThat(merge.proposed()).isEqualTo(saved);
        }

        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialFieldsTest#areas")
        void rebuildsARecordWithAnotherIdentity(CatalogArea area) {
            CatalogEntry saved = full(area);

            CatalogEntry moved = EditorialFields.withId(saved, OTHER_ID);

            assertThat(moved.id()).isEqualTo(OTHER_ID);
            assertThat(moved.slugSeed()).isEqualTo(saved.slugSeed());
            assertThat(EditorialFields.values(moved)).isEqualTo(EditorialFields.values(saved));
            assertThat(EditorialFields.withId(saved, ID)).isEqualTo(saved);
        }

        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialFieldsTest#areas")
        void rebuildingASparseRecordReplacesMissingSetsWithEmptySets(CatalogArea area) {
            CatalogEntry rebuilt = EditorialFields.withId(sparse(area), ID);

            assertThat(rebuilt.id()).isEqualTo(ID);
            assertThat(rebuilt.name()).isNull();
            if (rebuilt instanceof ProductBoundEntry bound) {
                assertThat(bound.products()).isEmpty();
            }
        }

        @Test
        void sparseCollectionsAreKeptOnRebuild() {
            SpellList rebuilt = (SpellList) EditorialFields.withId(sparse(CatalogArea.SPELL_LIST), ID);

            assertThat(rebuilt.cosms()).isEmpty();
            assertThat(rebuilt.unlockingPerks()).isEmpty();
            assertThat(rebuilt.spells()).isNull();
        }

        @Test
        void createdCollectionsStartWithoutMembers() {
            SpellList created = (SpellList) create(CatalogArea.SPELL_LIST, "name", "Fire", "publications", List.of("core-rules"))
                    .proposed();

            assertThat(issues).isEmpty();
            assertThat(created.spells()).isEmpty();
            assertThat(created.unlockingPerks()).isEmpty();
        }
    }

    @Nested
    class Merging {
        @Test
        void reportsUnknownValueFields() {
            CatalogEntry saved = full(CatalogArea.ITEM);

            Merge merge = update(CatalogArea.ITEM, saved, false, "unknown", "x");

            assertThat(issues).containsExactly(new Issue("unknown", "unknown-field", "This field does not exist for the category."));
            assertThat(merge.proposed()).isEqualTo(saved);
        }

        @Test
        void reportsRelationshipDeltasOfUnknownOrValueFields() {
            RelationDelta delta = new RelationDelta(Set.of(MEMBER_ID), null);
            Change change = new Change(null, Map.of("lists", delta, "name", delta, "unknown", delta));

            EditorialFields.merge(CatalogArea.SPELL, full(CatalogArea.SPELL), change, false, issues);

            assertThat(issues).extracting(Issue::field, Issue::code).containsExactlyInAnyOrder(
                    tuple("name", "unknown-field"),
                    tuple("unknown", "unknown-field"));
        }

        @Test
        void rejectsRelationshipValuesSubmittedAsPlainValues() {
            update(CatalogArea.SPELL, full(CatalogArea.SPELL), false, "lists", List.of(MEMBER_ID.toString()));

            assertThat(issues).containsExactly(new Issue("lists", "relationship", "Change members with a relationship delta."));
        }

        @Test
        void invalidValuesKeepTheSavedValue() {
            Merge merge = update(CatalogArea.ITEM, full(CatalogArea.ITEM), false, "name", 5);

            assertThat(issues).containsExactly(new Issue("name", "type", "Expected text."));
            assertThat(merge.proposed().name()).isEqualTo("Sword");
        }

        @Test
        void invalidRequiredValuesAreNotAlsoReportedAsMissing() {
            create(CatalogArea.RACE, "name", 5);

            assertThat(issues).containsExactly(new Issue("name", "type", "Expected text."),
                    new Issue("publications", "required", "Assign at least one publication."));
        }

        @Test
        void requiresANameAndPublications() {
            create(CatalogArea.ARTICLE, "name", " ");
            assertThat(issues).containsExactly(new Issue("name", "required", "This field is required."));

            issues.clear();
            create(CatalogArea.RACE, "name", "Elf");
            assertThat(issues).containsExactly(new Issue("publications", "required", "Assign at least one publication."));
        }

        @Test
        void appliesChangedValues() {
            Merge merge = update(CatalogArea.RACE, full(CatalogArea.RACE), false, "name", "High elf", "major", "false",
                    "clearanceLevel", "omega", "attributeLimits", List.of(map("attribute", "Mind", "value", "12")));

            assertThat(issues).isEmpty();
            assertThat(EditorialFields.values(merge.proposed())).containsEntry("name", "High elf")
                    .containsEntry("major", false).containsEntry("clearanceLevel", "omega")
                    .containsEntry("attributeLimits", List.of(map("attribute", "Mind", "value", 12)));
            assertThat(merge.proposed().slugSeed()).isEqualTo("elf-seed");
            assertThat(merge.added()).isEmpty();
        }

        @Test
        void chiefOnlyChangesByOtherEditorsAreDenied() {
            CatalogEntry saved = full(CatalogArea.PUBLICATION);

            Merge merge = update(CatalogArea.PUBLICATION, saved, false, "primaryProductId", 999, "productIds", List.of(1));

            assertThat(issues).isEmpty();
            assertThat(merge.denied()).isTrue();
            assertThat(merge.proposed()).isEqualTo(saved);
        }

        @Test
        void chiefsChangeStorefrontIds() {
            Merge merge = update(CatalogArea.PUBLICATION, full(CatalogArea.PUBLICATION), true, "primaryProductId", "",
                    "productIds", List.of(2, "1"));

            Publication proposed = (Publication) merge.proposed();
            assertThat(issues).isEmpty();
            assertThat(merge.denied()).isFalse();
            assertThat(proposed.primaryProductId()).isZero();
            assertThat(proposed.productIds()).isEqualTo(Set.of(1, 2));
        }

        @Test
        void identifiersCannotChangeAfterCreation() {
            update(CatalogArea.PUBLICATION, full(CatalogArea.PUBLICATION), true, "codexId", "other");
            update(CatalogArea.COSM, full(CatalogArea.COSM), true, "slug", "other");

            assertThat(issues).containsExactly(new Issue("codexId", "immutable", "This field cannot be changed here."),
                    new Issue("slug", "immutable", "This field cannot be changed here."));
        }

        @ParameterizedTest
        @CsvSource({"Bad ID", "-leading", "double--hyphen", "UPPER"})
        void identifiersMustBeLowercaseWords(String codexId) {
            create(CatalogArea.PUBLICATION, "codexId", codexId, "name", "Book");

            assertThat(issues).containsExactly(new Issue("codexId", "format", "Use lowercase letters, digits and single hyphens."));
        }

        @Test
        void identifiersAreLimitedInLength() {
            create(CatalogArea.COSM, "slug", "a".repeat(129), "name", "Cosm", "publications", List.of("core-rules"));

            assertThat(issues).containsExactly(new Issue("slug", "format", "Use lowercase letters, digits and single hyphens."));

            issues.clear();
            create(CatalogArea.COSM, "slug", "a".repeat(128), "name", "Cosm", "publications", List.of("core-rules"));

            assertThat(issues).isEmpty();
        }

        @Test
        void reportsNewlyAddedReferences() {
            Merge merge = update(CatalogArea.ITEM, full(CatalogArea.ITEM), false,
                    "publications", List.of("core-rules", "gm-screen"), "cosms", List.of());

            assertThat(issues).isEmpty();
            assertThat(merge.added()).containsExactly(entry("publications", Set.of("gm-screen")), entry("cosms", Set.of()));
            assertThat(((Item) merge.proposed()).cosms()).isEmpty();
        }

        @Test
        void reportsNewlyMountedWeapons() {
            Merge merge = update(CatalogArea.VEHICLE, full(CatalogArea.VEHICLE), false, "weaponry", List.of(
                    map("weapon", WEAPON_ID.toString(), "ammo", "100", "amount", "2"),
                    map("weapon", OTHER_WEAPON_ID.toString())));

            assertThat(issues).isEmpty();
            assertThat(merge.added()).containsExactly(entry("weaponry", Set.of(OTHER_WEAPON_ID)));
            assertThat(((Vehicle) merge.proposed()).weaponry()).containsExactly(new VehicleWeapon(WEAPON_ID, "100", "2"),
                    new VehicleWeapon(OTHER_WEAPON_ID, null, null));
        }

        @Test
        void reportsANewParentTag() {
            Merge set = update(CatalogArea.TAG, sparse(CatalogArea.TAG), false, "name", "Magic", "parent", PARENT_ID.toString());

            assertThat(issues).isEmpty();
            assertThat(set.added()).containsExactly(entry("parent", Set.of(PARENT_ID)));
            assertThat(((Tag) set.proposed()).parent()).isEqualTo(PARENT_ID);

            Merge cleared = update(CatalogArea.TAG, full(CatalogArea.TAG), false, "parent", null);

            assertThat(cleared.added()).containsExactly(entry("parent", Set.of()));
            assertThat(((Tag) cleared.proposed()).parent()).isNull();
        }

        @Test
        void clearingThePriceRemovesBothParts() {
            Map<String, Object> values = new HashMap<>();
            values.put("price", null);

            Item item = (Item) EditorialFields.merge(CatalogArea.ITEM, full(CatalogArea.ITEM), new Change(values, null), false,
                    issues).proposed();
            Vehicle vehicle = (Vehicle) EditorialFields.merge(CatalogArea.VEHICLE, full(CatalogArea.VEHICLE),
                    new Change(values, null), false, issues).proposed();

            assertThat(issues).isEmpty();
            assertThat(item.priceMoney()).isNull();
            assertThat(item.priceInfluence()).isNull();
            assertThat(vehicle.priceMoney()).isNull();
            assertThat(vehicle.priceInfluence()).isNull();
        }

        @Test
        void createsMinimalRecordsWithEmptyDefaults() {
            Item item = (Item) create(CatalogArea.ITEM, "name", "Sword", "publications", List.of("core-rules")).proposed();
            Vehicle vehicle = (Vehicle) create(CatalogArea.VEHICLE, "name", "Car", "publications", List.of("core-rules"))
                    .proposed();
            Article article = (Article) create(CatalogArea.ARTICLE, "name", "Errata").proposed();

            assertThat(issues).isEmpty();
            assertThat(item.priceMoney()).isNull();
            assertThat(item.cosms()).isEmpty();
            assertThat(vehicle.unique()).isFalse();
            assertThat(vehicle.weaponry()).isEmpty();
            assertThat(vehicle.priceInfluence()).isNull();
            assertThat(article.text()).isNull();
            assertThat(article.clearanceLevel()).isNull();
        }

        @Test
        void sparseRecordsReportTheirMissingRequiredValues() {
            EditorialFields.merge(CatalogArea.COSM, sparse(CatalogArea.COSM), new Change(null, null), false, issues);

            assertThat(issues).extracting(Issue::field).containsExactly("name", "slug", "publications");
        }
    }

    @Nested
    class TypedValues {
        @Test
        void readsTypedValuesAndKeepsSavedMembersOnlyOfTheSameType() {
            Map<String, Object> map = new HashMap<>();
            map.put("major", null);
            map.put("unique", true);
            map.put("name", "Fire");
            Values values = new Values(ID, "seed", full(CatalogArea.SPELL_LIST), map);

            assertThat(values.flag("major")).isFalse();
            assertThat(values.flag("unique")).isTrue();
            assertThat(values.text("name")).isEqualTo("Fire");
            assertThat(values.clearance()).isNull();
            assertThat(values.kept(SpellList.class, SpellList::spells, List.of())).containsExactly(MEMBER_ID);
            assertThat(values.kept(Item.class, Item::cosms, Set.of("none"))).containsExactly("none");
        }
    }
}
