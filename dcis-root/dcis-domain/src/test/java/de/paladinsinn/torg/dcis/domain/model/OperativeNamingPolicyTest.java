/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OperativeNamingPolicyTest {
    private final OperativeNamingPolicy policy = new OperativeNamingPolicy();

    @Test
    void acceptsValidNamespaceAndName() {
        assertThat(policy.violations(Operative.builder().nameSpace("klenkes74").name("Quin-Sebastian").build()))
                .isEmpty();
    }

    @Test
    void rejectsMissingValues() {
        assertThat(policy.violations(Operative.builder().build()))
                .containsExactly("nameSpace must not be null.", "name must not be null.");
    }

    @Test
    void rejectsTooShortValues() {
        assertThat(policy.violations(Operative.builder().nameSpace("ab").name("valid-name").build()))
                .singleElement().asString().startsWith("nameSpace: The length");
    }

    @Test
    void rejectsTooLongValues() {
        String tooLong = "a" + "b".repeat(OperativeNamingPolicy.MAX_LENGTH);

        assertThat(policy.violations(Operative.builder().nameSpace("klenkes74").name(tooLong).build()))
                .anySatisfy(violation -> assertThat(violation).startsWith("name: The length"));
    }

    @Test
    void rejectsValuesNotMatchingThePattern() {
        assertThat(policy.violations(Operative.builder().nameSpace("klenkes74").name("1nvalid name").build()))
                .singleElement().asString().startsWith("name: The string must match");
    }

    @Test
    void reportsTranslatableViolationCodes() {
        assertThat(policy.violationsOf(Operative.builder().nameSpace("ab").name(null).build()))
                .extracting(Violation::field, Violation::code)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("nameSpace", Violation.LENGTH),
                        org.assertj.core.groups.Tuple.tuple("name", Violation.REQUIRED));
        assertThat(policy.violationsOf(Operative.builder().nameSpace("klenkes74").name("1nvalid").build()))
                .singleElement().satisfies(violation -> {
                    assertThat(violation.code()).isEqualTo(Violation.PATTERN);
                    assertThat(violation.args()).containsExactly(OperativeNamingPolicy.NAME_PATTERN);
                });
    }
}
