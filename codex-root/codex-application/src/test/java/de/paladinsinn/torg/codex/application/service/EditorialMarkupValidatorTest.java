/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Issue;
import de.paladinsinn.torg.codex.application.port.out.EditorialReferenceLookup;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Field and construct diagnostics of the shared editorial markup check (T042): valid positive/negative pairs and
 * Codex links, foreign or unknown markers, malformed or nested delimiters and unresolved changed references are
 * reported at their field and construct position without echoing source or target details, while untouched legacy
 * source is neither reported nor changed.
 */
class EditorialMarkupValidatorTest {
    private static final String A = "fixture-a";
    private static final String B = "fixture-b";
    private static final Set<String> PUBLICATIONS = Set.of(A, B);
    private static final Set<String> SPELLS = Set.of("fireball");
    private static final EditorialScope.Grants A_ONLY = new EditorialScope.Grants(false, Set.of(A));
    private static final EditorialScope.Grants CHIEF = new EditorialScope.Grants(true, Set.of());
    private static final UnaryOperator<String> SAME = UnaryOperator.identity();

    private final AtomicInteger lookups = new AtomicInteger();
    private final EditorialMarkupValidator validator = new EditorialMarkupValidator(new EditorialReferenceLookup() {
        @Override
        public Set<String> knownPublications(Set<String> codexIds) {
            lookups.incrementAndGet();
            return codexIds.stream().filter(PUBLICATIONS::contains).collect(Collectors.toUnmodifiableSet());
        }

        @Override
        public Set<String> resolvableReferences(EntityType type, Set<String> identifiers) {
            lookups.incrementAndGet();
            return type == EntityType.SPELL
                    ? identifiers.stream().filter(SPELLS::contains).collect(Collectors.toUnmodifiableSet()) : Set.of();
        }

        @Override
        public Set<UUID> existing(CatalogArea area, Set<UUID> ids) {
            return Set.of();
        }
    });

    @Test
    void acceptsValidPositiveAndNegativePairsAndCodexLinks() {
        String text = "Intro\n\n<IF:" + A + ">Owners.</IF><IF:!" + A + ">Others.</IF> See <spell:fireball>.";

        assertThat(check(Map.of("text", "Intro"), Map.of("text", text), A_ONLY)).isEmpty();
        assertThat(check(Map.of(), Map.of("text", text), CHIEF)).isEmpty();
    }

    @Test
    void reportsUnknownMarkersAtTheirConstructWithoutNamingThem() {
        var issues = check(Map.of("text", "Plain."), Map.of("text", "Plain.\nMore <IF:!fixture-x>x</IF>"), CHIEF);

        assertThat(issues).singleElement().satisfies(issue -> {
            assertThat(issue.field()).isEqualTo("text");
            assertThat(issue.code()).isEqualTo("unknown-publication");
            assertThat(issue.message()).contains("line 2, column 6").doesNotContain("fixture-x").doesNotContain("<");
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"<IF:" + B + ">x</IF>", "<IF:!" + B + ">x</IF>"})
    void reportsForeignMarkersOfEitherPolarityAsOutOfScope(String marker) {
        var issues = check(Map.of("text", "Plain."), Map.of("text", "Plain. " + marker), A_ONLY);

        assertThat(issues).singleElement().satisfies(issue -> {
            assertThat(issue.field()).isEqualTo("text");
            assertThat(issue.code()).isEqualTo(EditorialMarkupValidator.OUT_OF_SCOPE);
            assertThat(issue.message()).contains("line 1, column 8").doesNotContain(B).doesNotContain("<");
        });
        assertThat(check(Map.of("text", "Plain."), Map.of("text", "Plain. " + marker), CHIEF)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "<IF:fixture-a>never closed|1|1",
        "<IF:fixture-a>a <IF:fixture-a>nested</IF></IF>|1|17",
        "Stray close.</IF>|1|13",
        "x\\n<IF:Fixture-A>bad delimiter</IF>|2|1",
        "<IF:fixture-a>a</IF>\\n< IF:fixture-a>b</IF>|2|1"
    })
    void reportsMalformedOrNestedDelimitersAtTheFirstBrokenConstruct(String text, int line, int column) {
        var issues = check(Map.of("text", "Plain."), Map.of("text", text.replace("\\n", "\n")), CHIEF);

        assertThat(issues).singleElement().satisfies(issue -> {
            assertThat(issue.field()).isEqualTo("text");
            assertThat(issue.code()).isEqualTo("malformed-condition");
            assertThat(issue.message()).contains("line " + line + ", column " + column).doesNotContain("<")
                    .doesNotContain(A);
        });
    }

    @Test
    void reportsUnresolvedChangedReferencesWithoutTargetDetails() {
        var issues = check(Map.of("text", "See <spell:fireball>."),
                Map.of("text", "See <spell:fireball>.\n\nAnd <spell:hidden-or-missing>."), A_ONLY);

        assertThat(issues).singleElement().satisfies(issue -> {
            assertThat(issue.field()).isEqualTo("text");
            assertThat(issue.code()).isEqualTo("unresolved-reference");
            assertThat(issue.message()).contains("line 3, column 5").doesNotContain("hidden-or-missing")
                    .doesNotContain("spell:").doesNotContain("<");
        });
    }

    @Test
    void reportsEveryAffectedFieldAtAPreciseLocationButHidesValueKeyedPaths() {
        Map<String, String> proposed = new LinkedHashMap<>();
        proposed.put("dn.text", "<IF:fixture-x>x</IF>");
        proposed.put("features.Confidential feature", "See <spell:nowhere>.");
        proposed.put("text", "<IF:" + A + ">open");
        UnaryOperator<String> location = key -> key.startsWith("features.") ? "features" : key;

        var issues = validator.validate(Map.of(), proposed, CHIEF, location);

        assertThat(issues).extracting(Issue::field).containsExactly("dn.text", "features", "text");
        assertThat(issues).extracting(Issue::code)
                .containsExactly("unknown-publication", "unresolved-reference", "malformed-condition");
        assertThat(issues).allSatisfy(issue -> assertThat(issue.field() + issue.message())
                .doesNotContain("Confidential").doesNotContain("nowhere").doesNotContain("fixture-x"));
    }

    @Test
    void leavesUntouchedLegacySourceUnreportedAndUnchanged() {
        String legacy = "Legacy <IF:fixture-x>open <IF:" + B + ">foreign</IF> <spell:gone>";
        Map<String, String> saved = Map.of("text", legacy, "dn.text", "<IF:" + B + ">kept</IF>", "notes", "<spell:gone>");
        Map<String, String> proposed = new LinkedHashMap<>(Map.of("text", "Edited prose.\n\n" + legacy,
                "dn.text", "<IF:" + B + ">kept</IF> <IF:" + A + ">new</IF>", "notes", "<spell:gone>"));
        Map<String, String> before = Map.copyOf(proposed);

        assertThat(check(saved, proposed, A_ONLY)).isEmpty();
        assertThat(proposed).isEqualTo(before);

        lookups.set(0);
        assertThat(check(saved, saved, A_ONLY)).isEmpty();
        assertThat(lookups).hasValue(0);
    }

    @Test
    void doesNotNormalizeLegacyConstructsTheEditorDidNotTouch() {
        String legacy = "<IF:" + A + ">a <IF:" + A + ">nested</IF></IF>";

        assertThat(check(Map.of("text", legacy), Map.of("text", legacy + " More prose."), A_ONLY)).isEmpty();
        assertThat(check(Map.of("text", legacy), Map.of("text", legacy + " <IF:" + A + ">"), A_ONLY))
                .extracting(Issue::code).containsExactly("malformed-condition");
    }

    private List<Issue> check(Map<String, String> saved, Map<String, String> proposed, EditorialScope.Grants grants) {
        return validator.validate(saved, proposed, grants, SAME);
    }
}
