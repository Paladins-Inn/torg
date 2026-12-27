/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.core.security.application.port.in.SignedIn;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.function.Supplier;

/**
 * The attempts of a sign-in. Two requests of one user at the same time may create or change the profile together; the
 * second one then fails, although the profile is available. It tries once more and finds the result of the first one.
 */
final class SignInAttempts {
    private SignInAttempts() {
    }

    /**
     * @param signIn the sign-in, in a transaction of its own.
     * @return the result of the sign-in, or of the second attempt after a concurrent change.
     */
    static SignedIn signIn(final Supplier<SignedIn> signIn) {
        try {
            return signIn.get();
        } catch (ConcurrentChangeException | ConcurrencyFailureException | DataIntegrityViolationException conflict) {
            return signIn.get();
        }
    }
}
