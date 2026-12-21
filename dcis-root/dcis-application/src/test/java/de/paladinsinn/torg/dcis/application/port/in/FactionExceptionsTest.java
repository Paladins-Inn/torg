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

class FactionExceptionsTest {
    @Test
    void notFoundNamesTheIdOrTheSlug() {
        UUID id = UUID.randomUUID();

        assertThat(new FactionNotFoundException(id)).hasMessageContaining(id.toString())
                .extracting(FactionNotFoundException::getReference).isEqualTo(id.toString());
        assertThat(new FactionNotFoundException("syn-faction")).hasMessageContaining("syn-faction")
                .extracting(FactionNotFoundException::getReference).isEqualTo("syn-faction");
    }

    @Test
    void slugTakenNamesTheSlug() {
        assertThat(new FactionSlugTakenException("syn-faction")).hasMessageContaining("syn-faction")
                .extracting(FactionSlugTakenException::getSlug).isEqualTo("syn-faction");
    }

    @Test
    void inUseNamesTheSlugAndTheNumberOfOperatives() {
        FactionInUseException exception = new FactionInUseException("syn-faction", 3);

        assertThat(exception).hasMessageContaining("syn-faction").hasMessageContaining("3");
        assertThat(exception.getSlug()).isEqualTo("syn-faction");
        assertThat(exception.getOperatives()).isEqualTo(3);
    }

    @Test
    void invalidFactionCarriesTheViolationCodesAndTheirMessages() {
        Violation violation = Violation.of("name", Violation.REQUIRED);

        InvalidFactionException exception = InvalidFactionException.of(List.of(violation));

        assertThat(exception.violationCodes()).containsExactly(violation);
        assertThat(exception.getViolations()).containsExactly("name must not be null.");
        assertThat(exception).hasMessageContaining("name must not be null.");
    }
}
