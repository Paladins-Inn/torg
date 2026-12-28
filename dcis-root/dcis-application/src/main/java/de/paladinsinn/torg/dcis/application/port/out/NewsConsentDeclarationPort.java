/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.domain.model.NewsConsentDeclaration;

import java.util.Optional;

/**
 * Driven port: the texts of the declaration of the consent to the naming of an operative (ADR-041), in every version
 * that a user may have confirmed.
 *
 * @author klenkes74
 * @since 4.2.0
 */
public interface NewsConsentDeclarationPort {
    /**
     * @return the present version.
     */
    String presentVersion();

    /**
     * @param version  the version.
     * @param language the ISO 639-1 code of the language.
     * @return the text, if there is one.
     */
    Optional<NewsConsentDeclaration> find(String version, String language);
}
