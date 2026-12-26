/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

/** The caller sees the object but may not do what the use case asks for. */
public class ProfileAccessDeniedException extends RuntimeException {
    /**
     * @param callerLogId the id of the caller for logs.
     * @param target      the id of the target object; may be {@code null}.
     */
    public ProfileAccessDeniedException(final String callerLogId, final Object target) {
        super("Access denied. caller=" + callerLogId + ", target=" + target);
    }
}
