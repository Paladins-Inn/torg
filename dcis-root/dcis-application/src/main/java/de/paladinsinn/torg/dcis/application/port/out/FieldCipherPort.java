/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

/**
 * Driven port: the encryption of the database fields with contact data (ADR-009). The adapter uses the field encryption
 * of {@code torg-security} (ADR-064), so the persistence of the DCIS needs no part of that module.
 *
 * @author klenkes74
 * @since 4.2.0
 */
public interface FieldCipherPort {
    /**
     * @param value the plain text; {@code null} stays {@code null}.
     * @return the encrypted text.
     */
    String encrypt(String value);

    /**
     * @param value the encrypted text; {@code null} stays {@code null}.
     * @return the plain text.
     */
    String decrypt(String value);
}
