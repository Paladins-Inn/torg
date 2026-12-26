/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The contract of {@link EditorialPermissionsPort} (ADR-025, ADR-064): {@code chief()} follows the grants of the
 * caller, and an unavailable authorization service is reported without a stack trace or protected details.
 */
class EditorialPermissionsPortTest {

    @Test
    void chiefFollowsTheGrants() {
        EditorialPermissionsPort chief = () -> new EditorialScope.Grants(true, Set.of());
        EditorialPermissionsPort editor = () -> new EditorialScope.Grants(false, Set.of("core-rulebook"));

        assertThat(chief.chief()).isTrue();
        assertThat(editor.chief()).isFalse();
    }

    @Test
    void anUnavailableServiceIsReportedWithoutStackTrace() {
        var failure = new EditorialPermissionsPort.UnavailableException();

        assertThat(failure).hasMessage("Editorial authorization service unavailable").hasNoCause();
        assertThat(failure.getStackTrace()).isEmpty();
    }
}
