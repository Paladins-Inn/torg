/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.out;

import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceObject;

/**
 * Driven port of the draft texts (ADR-065): renders the {@code en} variant of a draft from the templates of the
 * resource bundle {@code i18n/cen-drafts}.
 */
public interface DraftTemplates {
    /**
     * @param source the source object; only its publishable fields exist.
     * @return the generated variant in {@code en}.
     */
    ArticleVariant render(SourceObject source);
}
