/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.dcis.application.port.Page;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The paging of a list built from a found page.
 */
class PagingTest {
    @Test
    void aMiddlePageLinksBothNeighbours() {
        Paging paging = Paging.of(new Page<>(List.of(), 1, 10, 25), number -> "/x?page=" + number);

        assertThat(paging).isEqualTo(new Paging(2, 3, 25, "/x?page=1", "/x?page=3"));
    }

    @Test
    void anEmptyListHasOnePageAndNoLinks() {
        Paging paging = Paging.of(new Page<>(List.of(), 0, 10, 0), number -> "/x?page=" + number);

        assertThat(paging).isEqualTo(new Paging(1, 1, 0, null, null));
    }
}
