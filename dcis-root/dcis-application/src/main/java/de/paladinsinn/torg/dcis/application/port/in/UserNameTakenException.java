/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

/**
 * The user name of a login belongs to the profile of another OpenID Connect identity. The user name identifies the
 * user in the DCIS and in the shared image function, so the login is refused: otherwise the new identity would act as
 * the other user, for example on the uploaded images of that user (ADR-056).
 *
 * @author klenkes74
 * @since 2.0.1
 */
public class UserNameTakenException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * The message names no user: it ends up in logs (data protection concept).
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public UserNameTakenException() {
        super("The user name of the login belongs to the profile of another identity.");
    }
}
