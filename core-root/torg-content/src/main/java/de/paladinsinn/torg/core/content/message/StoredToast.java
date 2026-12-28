/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.message;

import de.paladinsinn.torg.core.application.message.UserToastRequested;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.ArrayList;

/**
 * A toast that waits in the session for the page of a redirect (ADR-024). It carries only the code and the arguments,
 * so the page resolves the text in its own language, and only types that every session store serialises.
 *
 * @param severity  the name of the severity.
 * @param code      the code.
 * @param arguments the arguments of the text.
 * @param target    the path of the page that shows it, below the context path.
 * @param created   when the toast was requested.
 */
record StoredToast(String severity, String code, ArrayList<String> arguments, String target, Instant created)
        implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    static StoredToast of(final UserToastRequested toast, final String target, final Instant created) {
        return new StoredToast(toast.severity().name(), toast.code(), new ArrayList<>(toast.arguments()), target,
                created);
    }

    UserToastRequested event() {
        return new UserToastRequested(UserToastRequested.Severity.valueOf(severity), code, arguments);
    }
}
