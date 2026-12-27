/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/** The pseudonyms of deleted operatives are reserved, so no name imitates one (ADR-041). */
class OperativeReservedNameTest {
    private final OperativeNamingPolicy policy = new OperativeNamingPolicy();

    @ParameterizedTest
    @ValueSource(strings = {"pseudonym-", "pseudonym-0123456789abcdef0123456789abcdef", "Pseudonym-Quin", "PSEUDONYM-x"})
    void aNewNameNeverStartsLikeAPseudonym(final String name) {
        assertThat(policy.reservedNameViolation(name, null))
                .contains(Violation.of("name", Violation.RESERVED, "pseudonym-"));
        assertThat(policy.reservedNameViolation(name, "Quin")).isPresent();
        assertThat(policy.reservedNameViolation(name, name)).as("an unchanged name stays").isEmpty();
    }

    @Test
    void otherNamesAreFree() {
        assertThat(policy.reservedNameViolation("Quin", null)).isEmpty();
        assertThat(policy.reservedNameViolation("Pseudonymous-Quin", "Quin")).isEmpty();
        assertThat(policy.reservedNameViolation(null, "Quin")).as("reported as missing").isEmpty();
    }
}
