/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OperativeExceptionsTest {
    @Test
    void accessDeniedNamesCallerAndOperative() {
        UUID id = UUID.randomUUID();

        assertThat(new OperativeAccessDeniedException("tester42", id))
                .hasMessageContaining("tester42")
                .hasMessageContaining(id.toString());
    }

    @Test
    void invalidOperativeCarriesTheViolations() {
        InvalidOperativeException exception = new InvalidOperativeException(List.of("name must not be null."));

        assertThat(exception.getViolations()).containsExactly("name must not be null.");
        assertThat(exception).hasMessageContaining("name must not be null.");
    }

    @Test
    void invalidOperativeCarriesTheViolationCodes() {
        Violation violation = Violation.of("cosm", Violation.UNKNOWN_COSM, "narnia");

        InvalidOperativeException exception = InvalidOperativeException.of(List.of(violation));

        assertThat(exception.violationCodes()).containsExactly(violation);
        assertThat(exception.getViolations()).containsExactly(violation.message());
        assertThat(new InvalidOperativeException(List.of("x")).violationCodes()).isEmpty();
    }

    @Test
    void notFoundAndUnknownFactionNameTheirSubject() {
        UUID id = UUID.randomUUID();

        assertThat(new OperativeNotFoundException("delphi-council", id))
                .hasMessageContaining("delphi-council").hasMessageContaining(id.toString());
        assertThat(new UnknownFactionException("nope")).hasMessageContaining("nope");
    }

    @Test
    void aPseudonymizedOperativeNamesFactionAndOperative() {
        UUID id = UUID.randomUUID();

        assertThat(new OperativePseudonymizedException("delphi-council", id))
                .hasMessageContaining("pseudonymized and retired")
                .hasMessageContaining("delphi-council")
                .hasMessageContaining(id.toString());
    }
}
