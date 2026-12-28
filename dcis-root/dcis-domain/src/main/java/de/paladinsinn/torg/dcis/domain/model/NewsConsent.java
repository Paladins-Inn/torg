/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.time.OffsetDateTime;
import java.util.Objects;

/**
 * The consent of the handler to the naming of an operative in articles of Core Earth News (ADR-041, ADR-065): a mark of
 * the operative. Without a consent, the operative has none of these objects.
 *
 * @param since       the time of the consent or of its renewal.
 * @param declaration the version of the declaration that the handler confirmed.
 * @author klenkes74
 * @since 4.2.0
 */
public record NewsConsent(OffsetDateTime since, String declaration) {
    /**
     * Validates the consent.
     *
     * @param since       the time of the consent.
     * @param declaration the version of the declaration.
     */
    public NewsConsent {
        Objects.requireNonNull(since, "since");
        Objects.requireNonNull(declaration, "declaration");
    }
}
