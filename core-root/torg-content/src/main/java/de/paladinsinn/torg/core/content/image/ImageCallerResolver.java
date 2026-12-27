/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image;

import de.paladinsinn.torg.core.application.image.ImageCaller;
import org.springframework.security.core.Authentication;

/**
 * Names the caller of an upload through the REST API (ADR-042). The core does not know the users of an application: an
 * application that keeps user profiles provides its own resolver as a bean, so that the ID of the profile becomes the
 * owner. Without such a bean, {@link #PRINCIPAL_NAME} applies.
 */
@FunctionalInterface
public interface ImageCallerResolver {
    /** The default for an application without user profiles: the name of the principal is the owner. */
    ImageCallerResolver PRINCIPAL_NAME =
            (authentication, privileged) -> new ImageCaller(authentication.getName(), privileged);

    /**
     * @param authentication the authenticated user of the request; never anonymous.
     * @param privileged     whether the user holds a privileged role of the image function.
     * @return the caller of the use case; one without owner ID if the user has no profile.
     */
    ImageCaller resolve(Authentication authentication, boolean privileged);
}
