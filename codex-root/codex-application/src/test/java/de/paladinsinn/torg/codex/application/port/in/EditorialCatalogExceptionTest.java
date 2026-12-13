/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException.Reason;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Verifies the factories of {@link EditorialCatalogException}. */
class EditorialCatalogExceptionTest {

    private final EditorialCatalog.Issue issue = new EditorialCatalog.Issue("name", "required", "Name is required");

    @Test
    void factoriesMapToTheirReasons() {
        assertThat(EditorialCatalogException.notFound().reason()).isEqualTo(Reason.NOT_FOUND);
        assertThat(EditorialCatalogException.denied("nope").reason()).isEqualTo(Reason.DENIED);
        assertThat(EditorialCatalogException.denied("nope")).hasMessage("nope");
        assertThat(EditorialCatalogException.stale().reason()).isEqualTo(Reason.STALE);
        assertThat(EditorialCatalogException.stale()).hasMessageContaining("changed since it was opened");
        assertThat(EditorialCatalogException.unavailable().reason()).isEqualTo(Reason.UNAVAILABLE);
        assertThat(EditorialCatalogException.unavailable()).hasMessageContaining("cannot be checked right now");
        assertThat(EditorialCatalogException.invalid(List.of(issue)).reason()).isEqualTo(Reason.INVALID);
    }

    @Test
    void conflictsCarryAnImmutableCopyOfTheirIssues() {
        var issues = new ArrayList<>(List.of(issue));
        var conflict = EditorialCatalogException.conflict(issues);
        issues.clear();

        assertThat(conflict.reason()).isEqualTo(Reason.CONFLICT);
        assertThat(conflict).hasMessage("The change conflicts with an existing record.");
        assertThat(conflict.issues()).containsExactly(issue);
        assertThat(conflict.getStackTrace()).isEmpty();
        assertThat(EditorialCatalogException.stale().issues()).isEmpty();
    }
}
