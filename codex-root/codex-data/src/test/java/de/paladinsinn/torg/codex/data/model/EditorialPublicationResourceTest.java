/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Verifies the constructor of {@link EditorialPublicationResource}. */
class EditorialPublicationResourceTest {

    @Test
    void constructorKeepsThePublicationAndTheResourceId() {
        final Publication publication = new Publication();

        final EditorialPublicationResource resource = new EditorialPublicationResource(publication, "resource-1");

        assertThat(resource.getPublication()).isSameAs(publication);
        assertThat(resource.getResourceId()).isEqualTo("resource-1");
        assertThat(resource.getPublicationId()).isNull();
    }
}
