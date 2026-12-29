/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain.event;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/** The event of a deletion names at least one article (ADR-065). */
class ArticlesDeletedTest {
    @Test
    void aDeletionHasAtLeastOneArticle() {
        assertThat(new ArticlesDeleted(1).count()).isEqualTo(1);
        assertThatIllegalArgumentException().isThrownBy(() -> new ArticlesDeleted(0));
    }
}
