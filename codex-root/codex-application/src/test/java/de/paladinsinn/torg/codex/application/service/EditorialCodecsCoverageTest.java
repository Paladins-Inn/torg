/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Issue;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Kind;
import de.paladinsinn.torg.codex.application.service.EditorialCodecs.Codec;
import de.paladinsinn.torg.codex.application.service.EditorialCodecs.PriceValue;
import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.core.domain.rules.DifficultyNumber;
import de.paladinsinn.torg.codex.domain.model.VehicleWeapon;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Stream;

import static de.paladinsinn.torg.codex.application.service.EditorialCodecs.INVALID;
import static de.paladinsinn.torg.codex.application.service.EditorialFieldsFixtures.OTHER_WEAPON_ID;
import static de.paladinsinn.torg.codex.application.service.EditorialFieldsFixtures.WEAPON_ID;
import static org.assertj.core.api.Assertions.assertThat;

class EditorialCodecsCoverageTest {

    private final List<Issue> issues = new ArrayList<>();

    private static Map<String, Object> row(Object... keysAndValues) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            row.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return row;
    }

    private static List<Object> listOf(Object... items) {
        return new ArrayList<>(Arrays.asList(items));
    }

    private void assertSingleIssue(String field, String code, String message) {
        assertThat(issues).containsExactly(new Issue(field, code, message));
    }

    @Nested
    class Helpers {
        @Test
        void issueCarriesFieldCodeAndMessage() {
            assertThat(EditorialCodecs.issue("name", "type", "Expected text."))
                    .isEqualTo(new Issue("name", "type", "Expected text."));
        }

        @Test
        void blankToNullKeepsOnlyNonBlankText() {
            assertThat(EditorialCodecs.blankToNull(null)).isNull();
            assertThat(EditorialCodecs.blankToNull("  ")).isNull();
            assertThat(EditorialCodecs.blankToNull(" x ")).isEqualTo(" x ");
        }

        @Test
        void leafIsAMutableSingleValuedFieldWithoutChildren() {
            assertThat(EditorialCodecs.leaf("skill", "Skill", Kind.TEXT, true))
                    .isEqualTo(new Field("skill", "Skill", Kind.TEXT, true, true, false, List.of(), List.of(), null, false));
        }

        @Test
        void clearanceChoicesListAllFullNamesInOrder() {
            assertThat(EditorialCodecs.clearanceChoices()).containsExactly("alpha", "beta", "gamma", "delta", "omega");
        }
    }

    @Nested
    class Text {
        @ParameterizedTest
        @EnumSource(value = Kind.class, names = {"TEXT", "MARKDOWN"})
        void describesASingleValuedTextFieldOfTheGivenKind(Kind kind) {
            Codec codec = EditorialCodecs.text(kind);

            assertThat(codec.kind()).isEqualTo(kind);
            assertThat(codec.repeated()).isFalse();
            assertThat(codec.children()).isEmpty();
            assertThat(codec.empty()).isNull();
            assertThat(codec.render("value")).isEqualTo("value");
        }

        @Test
        void parsesTextAndNull() {
            Codec codec = EditorialCodecs.text(Kind.TEXT);

            assertThat(codec.parse("name", "Aysle", issues)).isEqualTo("Aysle");
            assertThat(codec.parse("name", null, issues)).isNull();
            assertThat(issues).isEmpty();
        }

        @Test
        void rejectsNonTextValues() {
            assertThat(EditorialCodecs.text(Kind.TEXT).parse("name", 5, issues)).isSameAs(INVALID);
            assertSingleIssue("name", "type", "Expected text.");
        }

        @Test
        void treatsBlankAndNullAsTheSameMissingValue() {
            Codec codec = EditorialCodecs.text(Kind.TEXT);

            assertThat(codec.same(" ", null)).isTrue();
            assertThat(codec.same("a", "a")).isTrue();
            assertThat(codec.same("a", "b")).isFalse();
            assertThat(codec.missing(" ")).isTrue();
            assertThat(codec.missing(null)).isTrue();
            assertThat(codec.missing("a")).isFalse();
        }

        @Test
        void contributesItsMarkupTextAndPlainValue() {
            Codec codec = EditorialCodecs.text(Kind.MARKDOWN);
            Map<String, String> texts = new LinkedHashMap<>();

            codec.texts("text", "**bold**", texts);

            assertThat(texts).containsExactly(Map.entry("text", "**bold**"));
            assertThat(codec.plain("**bold**")).isEqualTo("**bold**");
            assertThat(codec.plain(null)).isEmpty();
        }
    }

    @Nested
    class Integers {
        @Test
        void optionalStorefrontIdMapsZeroToNoValue() {
            Codec codec = EditorialCodecs.integer(true);

            assertThat(codec.kind()).isEqualTo(Kind.INTEGER);
            assertThat(codec.empty()).isEqualTo(0);
            assertThat(codec.render(0)).isNull();
            assertThat(codec.render(7)).isEqualTo(7);
            assertThat(codec.missing(0)).isTrue();
            assertThat(codec.missing(7)).isFalse();
            assertThat(codec.same(0, null)).isTrue();
            assertThat(codec.plain(0)).isEmpty();
            assertThat(codec.plain(7)).isEqualTo("7");
        }

        @Test
        void numbersCarryNoMarkupText() {
            Map<String, String> texts = new LinkedHashMap<>();

            EditorialCodecs.integer(false).texts("primaryProductId", 7, texts);
            EditorialCodecs.bool().texts("major", true, texts);

            assertThat(texts).isEmpty();
        }

        @Test
        void plainNumberKeepsZero() {
            Codec codec = EditorialCodecs.integer(false);

            assertThat(codec.empty()).isNull();
            assertThat(codec.render(0)).isEqualTo(0);
            assertThat(codec.missing(null)).isTrue();
        }

        @Test
        void emptyInputYieldsTheEmptyValue() {
            assertThat(EditorialCodecs.integer(true).parse("id", null, issues)).isEqualTo(0);
            assertThat(EditorialCodecs.integer(true).parse("id", " ", issues)).isEqualTo(0);
            assertThat(EditorialCodecs.integer(false).parse("id", "", issues)).isNull();
            assertThat(issues).isEmpty();
        }

        @Test
        void parsesNumbersAndDigitStrings() {
            Codec codec = EditorialCodecs.integer(true);

            assertThat(codec.parse("id", 42, issues)).isEqualTo(42);
            assertThat(codec.parse("id", 42.0d, issues)).isEqualTo(42);
            assertThat(codec.parse("id", " 17 ", issues)).isEqualTo(17);
            assertThat(EditorialCodecs.integer(false).parse("id", -3, issues)).isEqualTo(-3);
            assertThat(issues).isEmpty();
        }

        @Test
        void rejectsNegativeStorefrontIds() {
            assertThat(EditorialCodecs.integer(true).parse("id", -1, issues)).isSameAs(INVALID);
            assertSingleIssue("id", "range", "Expected a positive number.");
        }

        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialCodecsCoverageTest#notWholeNumbers")
        void rejectsValuesThatAreNoWholeNumber(Object value) {
            assertThat(EditorialCodecs.integer(true).parse("id", value, issues)).isSameAs(INVALID);
            assertSingleIssue("id", "type", "Expected a whole number.");
        }

        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialCodecsCoverageTest#notWholeNumbers")
        void rejectsValuesThatAreNoWholeNumberWithoutRangeCheck(Object value) {
            assertThat(EditorialCodecs.integer(false).parse("id", value, issues)).isSameAs(INVALID);
            assertSingleIssue("id", "type", "Expected a whole number.");
        }
    }

    static Stream<Object> notWholeNumbers() {
        return Stream.of(1.5d, "abc", "99999999999", true);
    }

    @Nested
    class Booleans {
        @Test
        void describesAFlagThatDefaultsToFalse() {
            Codec codec = EditorialCodecs.bool();

            assertThat(codec.kind()).isEqualTo(Kind.BOOLEAN);
            assertThat(codec.empty()).isEqualTo(false);
            assertThat(codec.render(true)).isEqualTo(true);
            assertThat(codec.same(true, true)).isTrue();
            assertThat(codec.same(true, false)).isFalse();
        }

        @Test
        void parsesBooleansAndTheirFormValues() {
            Codec codec = EditorialCodecs.bool();

            assertThat(codec.parse("major", Boolean.TRUE, issues)).isEqualTo(true);
            assertThat(codec.parse("major", "true", issues)).isEqualTo(true);
            assertThat(codec.parse("major", "false", issues)).isEqualTo(false);
            assertThat(issues).isEmpty();
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"yes", "TRUE", ""})
        void rejectsOtherValues(String value) {
            assertThat(EditorialCodecs.bool().parse("major", value, issues)).isSameAs(INVALID);
            assertSingleIssue("major", "type", "Expected true or false.");
        }

        @Test
        void previewsAsYesOrNo() {
            Codec codec = EditorialCodecs.bool();

            assertThat(codec.plain(true)).isEqualTo("Yes");
            assertThat(codec.plain(false)).isEqualTo("No");
            assertThat(codec.plain(null)).isEqualTo("No");
        }
    }

    @Nested
    class Clearance {
        @Test
        void rendersTheFullName() {
            Codec codec = EditorialCodecs.clearance();

            assertThat(codec.kind()).isEqualTo(Kind.ENUM);
            assertThat(codec.empty()).isNull();
            assertThat(codec.render(null)).isNull();
            assertThat(codec.render(ClearanceLevel.DELTA)).isEqualTo("delta");
            assertThat(codec.plain(ClearanceLevel.DELTA)).isEqualTo("delta");
        }

        @ParameterizedTest
        @EnumSource(ClearanceLevel.class)
        void roundTripsEveryLevel(ClearanceLevel level) {
            Codec codec = EditorialCodecs.clearance();

            assertThat(codec.parse("clearanceLevel", codec.render(level), issues)).isEqualTo(level);
            assertThat(issues).isEmpty();
        }

        @Test
        void emptyInputClearsTheLevel() {
            assertThat(EditorialCodecs.clearance().parse("clearanceLevel", null, issues)).isNull();
            assertThat(EditorialCodecs.clearance().parse("clearanceLevel", "  ", issues)).isNull();
            assertThat(issues).isEmpty();
        }

        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialCodecsCoverageTest#unknownClearances")
        void rejectsUnknownLevels(Object value) {
            assertThat(EditorialCodecs.clearance().parse("clearanceLevel", value, issues)).isSameAs(INVALID);
            assertSingleIssue("clearanceLevel", "choice", "Choose one of the listed clearance levels.");
        }
    }

    static Stream<Object> unknownClearances() {
        return Stream.of("ALPHA", "α", "unknown", 1);
    }

    @Nested
    class Keys {
        @Test
        void describesAnUnorderedRepeatedField() {
            Codec codec = EditorialCodecs.keys(Kind.REFERENCE);

            assertThat(codec.kind()).isEqualTo(Kind.REFERENCE);
            assertThat(codec.repeated()).isTrue();
            assertThat(codec.empty()).isEqualTo(Set.of());
            assertThat(codec.render(null)).isEqualTo(List.of());
            assertThat(codec.render(Set.of("b", "a", "c"))).isEqualTo(List.of("a", "b", "c"));
            assertThat(codec.plain(Set.of("b", "a"))).isEqualTo("a, b");
            assertThat(codec.missing(Set.of())).isTrue();
            assertThat(codec.missing(Set.of("a"))).isFalse();
            assertThat(codec.same(Set.of("a", "b"), Set.of("b", "a"))).isTrue();
        }

        @Test
        void parsesADistinctStrippedSetWithoutBlanks() {
            Object parsed = EditorialCodecs.keys(Kind.REFERENCE).parse("cosms", listOf(" aysle", "aysle", null, " ", "orrorsh"),
                    issues);

            assertThat(parsed).isEqualTo(Set.of("aysle", "orrorsh"));
            assertThat(issues).isEmpty();
        }

        @Test
        void nullParsesToTheEmptySet() {
            assertThat(EditorialCodecs.keys(Kind.REFERENCE).parse("cosms", null, issues)).isEqualTo(Set.of());
            assertThat(issues).isEmpty();
        }

        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialCodecsCoverageTest#notTextLists")
        void rejectsValuesThatAreNoTextList(Object value) {
            assertThat(EditorialCodecs.keys(Kind.REFERENCE).parse("cosms", value, issues)).isSameAs(INVALID);
            assertSingleIssue("cosms", "type", "Expected a list of text values.");
        }

        @Test
        void textKeysContributeEveryValueAsMarkupText() {
            Map<String, String> texts = new TreeMap<>();

            EditorialCodecs.keys(Kind.TEXT).texts("tags", Set.of("a", "b"), texts);

            assertThat(texts).containsExactly(Map.entry("tags.a", "a"), Map.entry("tags.b", "b"));
        }

        @Test
        void referenceKeysContributeNoMarkupText() {
            Map<String, String> texts = new TreeMap<>();

            EditorialCodecs.keys(Kind.REFERENCE).texts("cosms", Set.of("a"), texts);

            assertThat(texts).isEmpty();
        }
    }

    static Stream<Object> notTextLists() {
        return Stream.of("aysle", Set.of("aysle"), listOf("aysle", 3));
    }

    @Nested
    class TextList {
        @Test
        void describesAnOrderedRepeatedTextField() {
            Codec codec = EditorialCodecs.textList();

            assertThat(codec.kind()).isEqualTo(Kind.TEXT);
            assertThat(codec.repeated()).isTrue();
            assertThat(codec.empty()).isEqualTo(List.of());
            assertThat(codec.render(null)).isEqualTo(List.of());
            assertThat(codec.render(List.of("b", "a"))).isEqualTo(List.of("b", "a"));
            assertThat(codec.plain(List.of("b", "a"))).isEqualTo("b, a");
            assertThat(codec.plain(null)).isEmpty();
        }

        @Test
        void parsesKeepingOrder() {
            Object parsed = EditorialCodecs.textList().parse("equipment", listOf("Shield ", "Axe", "", "Shield"), issues);

            assertThat(parsed).isEqualTo(List.of("Shield", "Axe"));
            assertThat(EditorialCodecs.textList().parse("equipment", null, issues)).isEqualTo(List.of());
            assertThat(issues).isEmpty();
        }

        @Test
        void rejectsValuesThatAreNoTextList() {
            assertThat(EditorialCodecs.textList().parse("equipment", "Axe", issues)).isSameAs(INVALID);
            assertSingleIssue("equipment", "type", "Expected a list of text values.");
        }

        @Test
        void contributesEveryItemByIndex() {
            Map<String, String> texts = new LinkedHashMap<>();

            EditorialCodecs.textList().texts("equipment", List.of("Axe", "Shield"), texts);
            EditorialCodecs.textList().texts("perks", null, texts);

            assertThat(texts).containsExactly(Map.entry("equipment.0", "Axe"), Map.entry("equipment.1", "Shield"));
        }
    }

    @Nested
    class Numbers {
        @Test
        void describesAnUnorderedRepeatedNumberField() {
            Codec codec = EditorialCodecs.numbers();

            assertThat(codec.kind()).isEqualTo(Kind.INTEGER);
            assertThat(codec.repeated()).isTrue();
            assertThat(codec.empty()).isEqualTo(Set.of());
            assertThat(codec.render(null)).isEqualTo(List.of());
            assertThat(codec.render(Set.of(3, 1, 2))).isEqualTo(List.of(1, 2, 3));
            assertThat(codec.plain(Set.of(2, 1))).isEqualTo("[1, 2]");
        }

        @Test
        void parsesNumbersAndDigitStringsSkippingBlanks() {
            Object parsed = EditorialCodecs.numbers().parse("productIds", listOf(3, " 1 ", null, "", 3), issues);

            assertThat(parsed).isEqualTo(Set.of(1, 3));
            assertThat(issues).isEmpty();
        }

        @Test
        void rejectsValuesThatAreNoList() {
            assertThat(EditorialCodecs.numbers().parse("productIds", "1", issues)).isSameAs(INVALID);
            assertThat(EditorialCodecs.numbers().parse("productIds", null, issues)).isSameAs(INVALID);
            assertThat(issues).containsOnly(new Issue("productIds", "type", "Expected a list of whole numbers."));
        }

        @Test
        void rejectsListsWithInvalidNumbers() {
            assertThat(EditorialCodecs.numbers().parse("productIds", listOf(1, "x"), issues)).isSameAs(INVALID);
            assertSingleIssue("productIds", "type", "Expected a whole number.");
        }
    }

    static Stream<Arguments> invalidRows() {
        return Stream.of(
                Arguments.of("not a list", "Expected a list of rows."),
                Arguments.of(listOf("Magic"), "Each row needs a axiom and a value."),
                Arguments.of(listOf(row("axiom", "Magic")), "Each row needs a axiom and a value."),
                Arguments.of(listOf(row("axiom", "Magic", "value", 1, "extra", 2)), "Each row needs a axiom and a value."),
                Arguments.of(listOf(row("axiom", 5, "value", 1)), "Each row needs a axiom and a value."),
                Arguments.of(listOf(row("axiom", " ", "value", 1)), "Each row needs a axiom and a value."),
                Arguments.of(listOf(row("axiom", "Magic", "value", null)), "Each row needs a valid value."),
                Arguments.of(listOf(row("axiom", "Magic", "value", "x")), "Expected a whole number."),
                Arguments.of(listOf(row("axiom", "Magic", "value", 1), row("axiom", " Magic", "value", 2)),
                        "A row is listed more than once."));
    }

    static Stream<Arguments> invalidTextRows() {
        return Stream.of(
                Arguments.of(listOf(row("name", "Rage", "text", null))),
                Arguments.of(listOf(row("name", "Rage", "text", 5))));
    }

    @Nested
    class Rows {
        private final Field axiom = EditorialCodecs.leaf("axiom", "Axiom", Kind.TEXT, true);
        private final Field value = EditorialCodecs.leaf("value", "Value", Kind.INTEGER, true);
        private final Field name = EditorialCodecs.leaf("name", "Name", Kind.TEXT, true);
        private final Field text = EditorialCodecs.leaf("text", "Text", Kind.MARKDOWN, true);

        @Test
        void describesARepeatedRecordOfNameAndValue() {
            Codec codec = EditorialCodecs.rows(axiom, value, true);

            assertThat(codec.kind()).isEqualTo(Kind.RECORD);
            assertThat(codec.repeated()).isTrue();
            assertThat(codec.children()).containsExactly(axiom, value);
            assertThat(codec.empty()).isEqualTo(Map.of());
            assertThat(codec.render(null)).isEqualTo(List.of());
        }

        @Test
        void sortedRowsRenderInKeyOrder() {
            Map<String, Integer> axioms = new LinkedHashMap<>();
            axioms.put("Social", 16);
            axioms.put("Magic", 24);

            assertThat(EditorialCodecs.rows(axiom, value, true).render(axioms))
                    .isEqualTo(List.of(row("axiom", "Magic", "value", 24), row("axiom", "Social", "value", 16)));
            assertThat(EditorialCodecs.rows(axiom, value, false).render(axioms))
                    .isEqualTo(List.of(row("axiom", "Social", "value", 16), row("axiom", "Magic", "value", 24)));
        }

        @Test
        void sortedRowsAcceptKeysWithoutNaturalOrder() {
            Object first = new Object() {
                @Override
                public String toString() {
                    return "Magic";
                }
            };
            Object second = new Object() {
                @Override
                public String toString() {
                    return "Social";
                }
            };
            Map<Object, Integer> axioms = new LinkedHashMap<>();
            axioms.put(second, 16);
            axioms.put(first, 24);

            assertThat(EditorialCodecs.rows(axiom, value, true).render(axioms))
                    .isEqualTo(List.of(row("axiom", first, "value", 24), row("axiom", second, "value", 16)));
        }

        @Test
        void numericRowsRoundTrip() {
            Codec codec = EditorialCodecs.rows(axiom, value, true);
            Map<String, Integer> axioms = new TreeMap<>(Map.of("Magic", 24, "Social", 16));

            Object parsed = codec.parse("axioms", codec.render(axioms), issues);

            assertThat(parsed).isEqualTo(axioms);
            assertThat(issues).isEmpty();
            assertThat(codec.same(parsed, axioms)).isTrue();
            assertThat(codec.parse("axioms", null, issues)).isEqualTo(Map.of());
        }

        @Test
        void numericCellsAcceptDigitStringsAndStripLabels() {
            Object parsed = EditorialCodecs.rows(axiom, value, true)
                    .parse("axioms", listOf(row("axiom", " Magic ", "value", "24")), issues);

            assertThat(parsed).isEqualTo(Map.of("Magic", 24));
        }

        @Test
        void textRowsRoundTripKeepingOrder() {
            Codec codec = EditorialCodecs.rows(name, text, false);
            List<Object> rows = listOf(row("name", "Rage", "text", "Furious"), row("name", "Armor", "text", "Thick"));

            Object parsed = codec.parse("specialAbilities", rows, issues);

            assertThat(issues).isEmpty();
            assertThat(parsed).isEqualTo(Map.of("Rage", "Furious", "Armor", "Thick"));
            assertThat(codec.render(parsed)).isEqualTo(rows);
        }

        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialCodecsCoverageTest#invalidRows")
        void rejectsMalformedNumericRows(Object rows, String message) {
            assertThat(EditorialCodecs.rows(axiom, value, true).parse("axioms", rows, issues)).isSameAs(INVALID);
            assertThat(issues).singleElement().extracting(Issue::field, Issue::message).containsExactly("axioms", message);
        }

        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialCodecsCoverageTest#invalidTextRows")
        void rejectsTextRowsWithoutTextValue(Object rows) {
            assertThat(EditorialCodecs.rows(name, text, false).parse("specialAbilities", rows, issues)).isSameAs(INVALID);
            assertSingleIssue("specialAbilities", "type", "Each row needs a valid text.");
        }

        @Test
        void contributesLabelsAndTextCells() {
            Map<String, String> texts = new LinkedHashMap<>();

            EditorialCodecs.rows(axiom, value, true).texts("axioms", Map.of("Magic", 24), texts);
            EditorialCodecs.rows(name, text, false).texts("specialAbilities", Map.of("Rage", "Furious"), texts);

            assertThat(texts).containsExactly(Map.entry("axioms.Magic", "Magic"),
                    Map.entry("specialAbilities.Rage", "Rage"), Map.entry("specialAbilities.Rage.text", "Furious"));
        }

        @Test
        void previewsLabelValuePairs() {
            Map<String, Integer> axioms = new LinkedHashMap<>();
            axioms.put("Magic", 24);
            axioms.put("Social", 16);

            assertThat(EditorialCodecs.rows(axiom, value, true).plain(axioms)).isEqualTo("Magic 24, Social 16");
            assertThat(EditorialCodecs.rows(axiom, value, true).plain(Map.of())).isEmpty();
        }

        @Test
        void missingOnlyWithoutRows() {
            Codec codec = EditorialCodecs.rows(axiom, value, true);

            assertThat(codec.missing(Map.of())).isTrue();
            assertThat(codec.missing(Map.of("Magic", 1))).isFalse();
        }
    }

    static Stream<Object> invalidDifficulties() {
        Map<String, Object> nonText = new HashMap<>();
        nonText.put("level", 5);
        return Stream.of("Standard", row("level", "Standard", "other", "x"), nonText);
    }

    @Nested
    class Difficulty {
        private final Codec codec = EditorialCodecs.difficulty();

        @Test
        void describesALevelAndTextRecord() {
            assertThat(codec.kind()).isEqualTo(Kind.RECORD);
            assertThat(codec.repeated()).isFalse();
            assertThat(codec.children()).extracting(Field::key).containsExactly("level", "text");
            assertThat(codec.empty()).isNull();
            assertThat(codec.render(null)).isNull();
            assertThat(codec.render(new DifficultyNumber("Standard", "10")))
                    .isEqualTo(row("level", "Standard", "text", "10"));
        }

        @Test
        void roundTripsADifficulty() {
            DifficultyNumber dn = new DifficultyNumber("Standard", "10");

            assertThat(codec.parse("dn", codec.render(dn), issues)).isEqualTo(dn);
            assertThat(issues).isEmpty();
        }

        @Test
        void parsesPartialAndEmptyDifficulties() {
            assertThat(codec.parse("dn", null, issues)).isNull();
            assertThat(codec.parse("dn", row("level", " ", "text", null), issues)).isNull();
            assertThat(codec.parse("dn", row("level", "Hard"), issues)).isEqualTo(new DifficultyNumber("Hard", null));
            assertThat(codec.parse("dn", row("text", "12"), issues)).isEqualTo(new DifficultyNumber(null, "12"));
            assertThat(issues).isEmpty();
        }

        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialCodecsCoverageTest#invalidDifficulties")
        void rejectsMalformedDifficulties(Object value) {
            assertThat(codec.parse("dn", value, issues)).isSameAs(INVALID);
            assertSingleIssue("dn", "type", "Expected a difficulty with level and text.");
        }

        @Test
        void comparesIgnoringBlankParts() {
            DifficultyNumber dn = new DifficultyNumber("Standard", "10");

            assertThat(codec.same(null, null)).isTrue();
            assertThat(codec.same(new DifficultyNumber(" ", ""), null)).isTrue();
            assertThat(codec.same(dn, new DifficultyNumber("Standard", "10"))).isTrue();
            assertThat(codec.same(dn, new DifficultyNumber("Hard", "10"))).isFalse();
            assertThat(codec.same(dn, new DifficultyNumber("Standard", "12"))).isFalse();
            assertThat(codec.same(dn, null)).isFalse();
        }

        @Test
        void contributesBothParts() {
            Map<String, String> texts = new LinkedHashMap<>();

            codec.texts("dn", new DifficultyNumber("Standard", "10"), texts);

            assertThat(texts).containsExactly(Map.entry("dn.level", "Standard"), Map.entry("dn.text", "10"));

            codec.texts("dn", null, texts);

            assertThat(texts).containsEntry("dn.level", null).containsEntry("dn.text", null);
        }

        @Test
        void previewsTheTextOrElseTheLevel() {
            assertThat(codec.plain(null)).isEmpty();
            assertThat(codec.plain(new DifficultyNumber("Standard", "10"))).isEqualTo("10");
            assertThat(codec.plain(new DifficultyNumber("Standard", null))).isEqualTo("Standard");
            assertThat(codec.plain(new DifficultyNumber(null, null))).isEmpty();
        }

        @Test
        void missingOnlyWithoutDifficulty() {
            assertThat(codec.missing(null)).isTrue();
            assertThat(codec.missing(new DifficultyNumber("Standard", null))).isFalse();
        }
    }

    static Stream<Arguments> invalidPrices() {
        return Stream.of(
                Arguments.of("300", "price"),
                Arguments.of(row("money", 300, "other", 1), "price"),
                Arguments.of(row("money", 1.5d), "price.money"),
                Arguments.of(row("money", true), "price.money"),
                Arguments.of(row("money", "99999999999999999999"), "price.money"),
                Arguments.of(row("influence", "99999999999"), "price.influence"),
                Arguments.of(row("influence", 2.5d), "price.influence"));
    }

    @Nested
    class Price {
        private final Codec codec = EditorialCodecs.price();

        @Test
        void describesAMoneyAndInfluenceRecord() {
            assertThat(codec.kind()).isEqualTo(Kind.RECORD);
            assertThat(codec.repeated()).isFalse();
            assertThat(codec.children()).extracting(Field::key).containsExactly("money", "influence");
            assertThat(codec.empty()).isNull();
        }

        @Test
        void parsesEitherPart() {
            assertThat(codec.parse("price", null, issues)).isNull();
            assertThat(codec.parse("price", row("money", 10_000_000_000L), issues)).isEqualTo(new PriceValue(10_000_000_000L, null));
            assertThat(codec.parse("price", row("money", " 5 "), issues)).isEqualTo(new PriceValue(5L, null));
            assertThat(codec.parse("price", row("influence", 3), issues)).isEqualTo(new PriceValue(null, 3));
            assertThat(codec.parse("price", row(), issues)).isNull();
            assertThat(issues).isEmpty();
        }

        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialCodecsCoverageTest#invalidPrices")
        void rejectsMalformedPrices(Object value, String field) {
            assertThat(codec.parse("price", value, issues)).isSameAs(INVALID);
            assertThat(issues).singleElement().extracting(Issue::field).isEqualTo(field);
        }

        @Test
        void previewsPartialPrices() {
            assertThat(codec.plain(new PriceValue(null, null))).isEmpty();
            assertThat(codec.plain(new PriceValue(300L, null))).isEqualTo("300");
            assertThat(codec.plain(new PriceValue(null, 12))).isEqualTo("(12)");
        }

        @Test
        void comparesByRenderedValue() {
            assertThat(codec.same(new PriceValue(1L, 2), new PriceValue(1L, 2))).isTrue();
            assertThat(codec.same(new PriceValue(1L, 2), null)).isFalse();
            assertThat(codec.missing(null)).isTrue();
            assertThat(codec.missing(new PriceValue(null, null))).isFalse();
        }
    }

    static Stream<Arguments> invalidWeapons() {
        String expectedItem = "Each weapon needs an item.";
        return Stream.of(
                Arguments.of("weapon", "Expected a list of weapons."),
                Arguments.of(listOf("weapon"), expectedItem),
                Arguments.of(listOf(row("weapon", WEAPON_ID.toString(), "other", "x")), expectedItem),
                Arguments.of(listOf(row("ammo", "10")), expectedItem),
                Arguments.of(listOf(row("weapon", WEAPON_ID)), expectedItem),
                Arguments.of(listOf(row("weapon", "not-a-uuid")), "Each weapon needs an item UUID."));
    }

    @Nested
    class Weapons {
        private final Codec codec = EditorialCodecs.weapons();

        @Test
        void describesRepeatedWeaponRecords() {
            assertThat(codec.kind()).isEqualTo(Kind.RECORD);
            assertThat(codec.repeated()).isTrue();
            assertThat(codec.children()).extracting(Field::key).containsExactly("weapon", "ammo", "amount");
            assertThat(codec.children().get(0).targetArea()).isEqualTo("items");
            assertThat(codec.empty()).isEqualTo(List.of());
            assertThat(codec.render(null)).isEqualTo(List.of());
        }

        @Test
        void rendersWeaponsWithAndWithoutItem() {
            assertThat(codec.render(List.of(new VehicleWeapon(WEAPON_ID, "100", "2"), new VehicleWeapon(null, null, null))))
                    .isEqualTo(List.of(row("weapon", WEAPON_ID.toString(), "ammo", "100", "amount", "2"),
                            row("weapon", null, "ammo", null, "amount", null)));
        }

        @Test
        void parsesWeaponsNormalizingOptionalParts() {
            Object parsed = codec.parse("weaponry", listOf(
                    row("weapon", " " + WEAPON_ID + " ", "ammo", "100", "amount", "2"),
                    row("weapon", OTHER_WEAPON_ID.toString(), "ammo", " ", "amount", 3)), issues);

            assertThat(issues).isEmpty();
            assertThat(parsed).isEqualTo(List.of(new VehicleWeapon(WEAPON_ID, "100", "2"),
                    new VehicleWeapon(OTHER_WEAPON_ID, null, null)));
            assertThat(codec.parse("weaponry", null, issues)).isEqualTo(List.of());
        }

        @ParameterizedTest
        @MethodSource("de.paladinsinn.torg.codex.application.service.EditorialCodecsCoverageTest#invalidWeapons")
        void rejectsMalformedWeapons(Object value, String message) {
            assertThat(codec.parse("weaponry", value, issues)).isSameAs(INVALID);
            assertSingleIssue("weaponry", "type", message);
        }

        @Test
        void contributesAmmoAndAmountByIndex() {
            Map<String, String> texts = new LinkedHashMap<>();

            codec.texts("weaponry", List.of(new VehicleWeapon(WEAPON_ID, "100", "2")), texts);

            assertThat(texts).containsExactly(Map.entry("weaponry.0.ammo", "100"), Map.entry("weaponry.0.amount", "2"));
        }
    }

    @Nested
    class Reference {
        private final Codec codec = EditorialCodecs.reference();

        @Test
        void rendersTheUuidAsText() {
            assertThat(codec.kind()).isEqualTo(Kind.REFERENCE);
            assertThat(codec.repeated()).isFalse();
            assertThat(codec.empty()).isNull();
            assertThat(codec.render(null)).isNull();
            assertThat(codec.render(WEAPON_ID)).isEqualTo(WEAPON_ID.toString());
            assertThat(codec.plain(WEAPON_ID)).isEqualTo(WEAPON_ID.toString());
        }

        @Test
        void parsesUuidsAndEmptyValues() {
            assertThat(codec.parse("parent", null, issues)).isNull();
            assertThat(codec.parse("parent", " ", issues)).isNull();
            assertThat(codec.parse("parent", " " + WEAPON_ID + " ", issues)).isEqualTo(WEAPON_ID);
            assertThat(codec.parse("parent", WEAPON_ID, issues)).isEqualTo(WEAPON_ID);
            assertThat(issues).isEmpty();
        }

        @Test
        void rejectsOtherValues() {
            assertThat(codec.parse("parent", "parent-tag", issues)).isSameAs(INVALID);
            assertSingleIssue("parent", "type", "Expected a record UUID.");
        }

        @Test
        void comparesByUuid() {
            assertThat(codec.same(UUID.fromString(WEAPON_ID.toString()), WEAPON_ID)).isTrue();
            assertThat(codec.same(WEAPON_ID, null)).isFalse();
        }
    }
}
