/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.NewsConsentDeclaration;

import java.util.Optional;

/**
 * Driving port: the texts of the declaration that belongs to the consent to the naming of an operative in Core Earth
 * News (ADR-041). The texts are public: the privacy policy holds the present version.
 *
 * @author klenkes74
 * @since 4.2.0
 */
public interface NewsConsentQuery {
    /**
     * @param language the ISO 639-1 code of the wanted language.
     * @return the present declaration in this language, or in English if there is no text in it.
     */
    NewsConsentDeclaration presentDeclaration(String language);

    /**
     * @param version  a version that a user confirmed.
     * @param language the ISO 639-1 code of the language in which the user read it.
     * @return the declaration of this version, if it is known.
     */
    Optional<NewsConsentDeclaration> declaration(String version, String language);
}
