/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.newsconsent;

import de.paladinsinn.torg.core.security.application.service.FieldEncryption;
import de.paladinsinn.torg.dcis.application.port.out.FieldCipherPort;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

/**
 * The encryption of the contact data in the evidences of the consents (ADR-009, ADR-041) with the field encryption of
 * {@code torg-security} (ADR-064).
 *
 * @author klenkes74
 * @since 4.2.0
 */
@RequiredArgsConstructor
public class SharedFieldCipher implements FieldCipherPort {
    @NonNull
    private final FieldEncryption encryption;

    @Override
    public String encrypt(final String value) {
        return encryption.encrypt(value);
    }

    @Override
    public String decrypt(final String value) {
        return encryption.decrypt(value);
    }
}
