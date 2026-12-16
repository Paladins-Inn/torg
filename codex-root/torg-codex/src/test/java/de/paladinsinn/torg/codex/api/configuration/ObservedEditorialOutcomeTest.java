/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.api.configuration;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialDisplayNames;
import de.paladinsinn.torg.codex.application.port.in.EditorialPreview;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Outcomes of the observed editorial operations that the admin tests do not reach: a denied operation keeps Spring
 * Security's exception, an unavailable authorization service of the display names becomes the shared
 * {@code unavailable} outcome, and an operation without area is tagged {@code unknown}.
 */
class ObservedEditorialOutcomeTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-0000000000ab");

    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final EditorialCatalog catalog = mock(EditorialCatalog.class);
    private final ObservedEditorialCatalog observedCatalog =
            new ObservedEditorialCatalog(catalog, mock(EditorialPreview.class), meters);
    private final EditorialDisplayNames names = mock(EditorialDisplayNames.class);
    private final ObservedEditorialDisplayNames observedNames = new ObservedEditorialDisplayNames(names, meters);

    @Test
    void deniedCatalogOperationWithoutAreaIsRecordedAsDeniedInTheUnknownArea() {
        AccessDeniedException denied = new AccessDeniedException("denied");
        when(catalog.read(null, ID)).thenThrow(denied);

        assertThatThrownBy(() -> observedCatalog.read(null, ID)).isSameAs(denied);

        assertThat(meters.find(ObservedEditorialCatalog.METRIC)
                .tags("operation", "read", "area", "unknown", "outcome", "denied").timer())
                .isNotNull()
                .satisfies(timer -> assertThat(timer.count()).isEqualTo(1L));
    }

    @Test
    void unavailableAuthorizationServiceOfTheDisplayNamesIsTheSharedUnavailableOutcome() {
        when(names.editors()).thenThrow(new EditorialPermissionsPort.UnavailableException());

        assertThatThrownBy(observedNames::editors)
                .isInstanceOfSatisfying(EditorialCatalogException.class, failure ->
                        assertThat(failure.reason()).isEqualTo(EditorialCatalogException.Reason.UNAVAILABLE));

        assertThat(meters.find(ObservedEditorialDisplayNames.METRIC)
                .tags("operation", "list-editors", "outcome", "unavailable").timer()).isNotNull();
    }

    @Test
    void deniedDisplayNameChangeKeepsTheAccessDeniedException() {
        AccessDeniedException denied = new AccessDeniedException("denied");
        when(names.rename(ID, "Quin")).thenThrow(denied);

        assertThatThrownBy(() -> observedNames.rename(ID, "Quin")).isSameAs(denied);

        assertThat(meters.find(ObservedEditorialDisplayNames.METRIC)
                .tags("operation", "rename-display-name", "outcome", "denied").timer()).isNotNull();
    }
}
