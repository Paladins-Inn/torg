/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A one-time code that links an external account to a user profile (ADR-064), for example the Discord account: the
 * profile page shows the code, and the user sends it to the bot. The system stores only the digest of the code; the code
 * is valid until {@link #expires()} and only once.
 *
 * @param codeDigest the keyed digest of the code.
 * @param profileId  the profile that issued the code.
 * @param purpose    the purpose, for example {@value #DISCORD}; at most 32 characters.
 * @param expires    the end of the validity.
 */
public record LinkCode(String codeDigest, UUID profileId, String purpose, Instant expires) {
    /** The purpose of the link of a Discord account. */
    public static final String DISCORD = "discord";

    /**
     * Validates the code.
     */
    public LinkCode {
        Objects.requireNonNull(codeDigest, "codeDigest");
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(purpose, "purpose");
        Objects.requireNonNull(expires, "expires");
    }

    /**
     * @param now the current time.
     * @return {@code true} if the time has reached the expiry.
     */
    public boolean isExpired(final Instant now) {
        return !now.isBefore(expires);
    }

    @Override
    public String toString() {
        return "LinkCode[profileId=" + profileId + ", purpose=" + purpose + ", expires=" + expires + "]";
    }
}
