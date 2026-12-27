/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.support;

import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;

import java.util.Objects;

/**
 * Translates the caller of the DCIS into the caller of the shared image function: the user profile owns the images
 * (ADR-042). A caller without a profile, or with an inactive one, owns none.
 */
public final class ImageCallers {
    private ImageCallers() {
    }

    /**
     * @param caller the caller.
     * @return the caller of the image function, with the privileges of its roles.
     */
    public static ImageCaller of(final OperativeCaller caller) {
        return of(caller, caller.isPrivileged());
    }

    /**
     * @param caller     the caller.
     * @param privileged whether the caller changes foreign images.
     * @return the caller of the image function.
     */
    public static ImageCaller of(final OperativeCaller caller, final boolean privileged) {
        // The user name is transitional: it owns the images that older instances store in a rolling update (ADR-042).
        return new ImageCaller(Objects.toString(caller.profileId(), null), caller.name(), privileged);
    }
}
