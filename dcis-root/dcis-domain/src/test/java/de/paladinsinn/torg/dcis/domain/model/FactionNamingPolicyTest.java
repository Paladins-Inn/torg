/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

class FactionNamingPolicyTest {
    private final FactionNamingPolicy policy = new FactionNamingPolicy();

    private static Faction faction(final String slug, final String name, final String description) {
        return Faction.builder().slug(slug).name(name).description(description).cosm("core-earth").cosmId(Faction.DEFAULT_COSM_ID).build();
    }

    private static Faction faction(final String cosm, final String systemName) {
        return Faction.builder().slug("syn-faction").name("SYN Faction").cosm(cosm).cosmId(Faction.DEFAULT_COSM_ID).systemName(systemName).build();
    }

    @Test
    void acceptsValidFactions() {
        assertThat(policy.violationsOf(faction("delphi-council", "SYN Faction", "Synthetic text."))).isEmpty();
        assertThat(policy.violationsOf(faction("a1", "X", null))).isEmpty();
        assertThat(policy.violationsOf(faction("a1", "N".repeat(FactionNamingPolicy.NAME_MAX_LENGTH),
                "D".repeat(FactionNamingPolicy.DESCRIPTION_MAX_LENGTH)))).isEmpty();
    }

    @Test
    void rejectsMissingSlugAndName() {
        assertThat(policy.violationsOf(faction(null, null, null)))
                .extracting(Violation::field, Violation::code)
                .containsExactly(tuple("slug", Violation.REQUIRED), tuple("name", Violation.REQUIRED));
    }

    @Test
    void rejectsBlankNames() {
        assertThat(policy.violationsOf(faction("syn-faction", "  ", null)))
                .extracting(Violation::field, Violation::code)
                .containsExactly(tuple("name", Violation.REQUIRED));
    }

    @Test
    void rejectsSlugsThatBreakTheRule() {
        for (String slug : new String[] {"a3f1b2c4-0000-4000-8000-000000000001", "1abc", "A-b", "a", "-x", "",
                "a" + "b".repeat(63)}) {
            assertThat(policy.violationsOf(faction(slug, "SYN Faction", null)))
                    .as(slug)
                    .singleElement().satisfies(violation -> {
                        assertThat(violation.field()).isEqualTo("slug");
                        assertThat(violation.code()).isEqualTo(Violation.PATTERN);
                        assertThat(violation.args()).containsExactly(FactionSlug.PATTERN);
                    });
        }
    }

    @Test
    void rejectsTheReservedSlugWithAViolationOfItsOwn() {
        assertThat(policy.violationsOf(faction("new", "SYN Faction", null)))
                .singleElement().satisfies(violation -> {
                    assertThat(violation.field()).isEqualTo("slug");
                    assertThat(violation.code()).isEqualTo(Violation.RESERVED);
                    assertThat(violation.args()).containsExactly("new");
                });
        assertThat(policy.violationsOf(faction("news", "SYN Faction", null))).isEmpty();
    }

    @Test
    void rejectsTooLongNamesAndDescriptions() {
        assertThat(policy.violationsOf(faction("syn-faction",
                "N".repeat(FactionNamingPolicy.NAME_MAX_LENGTH + 1),
                "D".repeat(FactionNamingPolicy.DESCRIPTION_MAX_LENGTH + 1))))
                .extracting(Violation::field, Violation::code, Violation::args)
                .containsExactly(
                        tuple("name", Violation.LENGTH, java.util.List.of(1, 100)),
                        tuple("description", Violation.LENGTH, java.util.List.of(0, 5000)));
    }

    @Test
    void acceptsCosmsAndSystemNames() {
        assertThat(policy.violationsOf(faction("living-land", null))).isEmpty();
        assertThat(policy.violationsOf(faction("pan-pacifica", "S".repeat(FactionNamingPolicy.SYSTEM_NAME_MAX_LENGTH))))
                .isEmpty();
    }

    @Test
    void requiresTheCosm() {
        for (String cosm : new String[] {null, "", "  "}) {
            assertThat(policy.violationsOf(faction(cosm, null)))
                    .extracting(Violation::field, Violation::code)
                    .as("cosm '%s'", cosm)
                    .containsExactly(tuple("cosm", Violation.REQUIRED));
        }
    }

    @Test
    void rejectsCosmsThatAreNoSlugs() {
        assertThat(policy.violationsOf(faction("Living Land", null)))
                .extracting(Violation::field, Violation::code)
                .containsExactly(tuple("cosm", Violation.SLUG));
        assertThat(policy.violationsOf(faction("c".repeat(FactionSlug.MAX_LENGTH + 1), null)))
                .extracting(Violation::field, Violation::code, Violation::args)
                .containsExactly(tuple("cosm", Violation.LENGTH, java.util.List.of(1, 63)));
    }

    @Test
    void rejectsTooLongSystemNames() {
        assertThat(policy.violationsOf(faction("core-earth", "S".repeat(FactionNamingPolicy.SYSTEM_NAME_MAX_LENGTH + 1))))
                .extracting(Violation::field, Violation::code, Violation::args)
                .containsExactly(tuple("systemName", Violation.LENGTH, java.util.List.of(0, 100)));
    }
}
