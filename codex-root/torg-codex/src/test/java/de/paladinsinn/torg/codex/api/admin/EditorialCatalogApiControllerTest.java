/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * What the admin API adds to the shared rules: an update needs no precondition and its answer carries no revision (ADR-006),
 * and only known choice purposes are passed on.
 */
class EditorialCatalogApiControllerTest {
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final EditorialCatalog catalog = mock(EditorialCatalog.class);
    private final EditorialCatalogApiController controller = new EditorialCatalogApiController(catalog,
            new EditorialApiMapperImpl());

    @Test
    void anUnknownChoicePurposeIsInvalid() {
        assertThatThrownBy(() -> controller.choices("spells", "everything", null, null, null, 0, 25))
                .isInstanceOfSatisfying(EditorialCatalogException.class, failure -> {
                    assertThat(failure.reason())
                            .isEqualTo(EditorialCatalogException.Reason.INVALID);
                    assertThat(failure.issues()).containsExactly(
                            new EditorialCatalog.Issue("purpose", "choice",
                                    "Use assignment, drm-marker, codex-link or relationship."));
                });
        verifyNoInteractions(catalog);
    }

    @Test
    void anUpdateAnswersTheRecordWithoutAnETag() {
        when(catalog.update(eq("spells"), eq(ID), any())).thenReturn(new EditorialCatalog.Record(
                new EditorialCatalog.Summary("spells", ID, "Fireball"), Map.of()));

        var response = controller.update("spells", ID, Map.of());

        assertThat(response.getHeaders().getETag()).isNull();
        assertThat(response.getBody().record().name()).isEqualTo("Fireball");
    }

    @Test
    void aKnownChoicePurposeIsPassedOn() {
        when(catalog.choices(eq("spells"), any())).thenReturn(new EditorialCatalog.Page(List.of(), null));

        assertThat(controller.choices("spells", "drm-marker", null, null, null, 0, 25).getBody().items()).isEmpty();

        verify(catalog).choices("spells", new EditorialCatalog.ChoiceQuery(EditorialCatalog.Purpose.DRM_MARKER, null,
                null, null, 0, 25));
    }
}
