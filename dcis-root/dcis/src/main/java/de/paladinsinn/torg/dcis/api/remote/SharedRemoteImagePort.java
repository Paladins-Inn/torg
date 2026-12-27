/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.remote;

import de.paladinsinn.torg.core.application.image.RemoteImageImport;
import de.paladinsinn.torg.core.application.image.RemoteImageImportException;
import de.paladinsinn.torg.dcis.application.port.out.RemoteImageException;
import de.paladinsinn.torg.dcis.application.port.out.RemoteImagePort;

/**
 * The image import of the faction images (ADR-042, ADR-043) over the shared import of {@code torg-content}, which
 * guards against server-side request forgery. Without the shared import ({@code torg.images.remote-import.enabled} is
 * false) every URL is refused.
 */
public class SharedRemoteImagePort implements RemoteImagePort {
    private final RemoteImageImport remote;

    /**
     * @param remote the shared import; {@code null} if the import is disabled.
     */
    public SharedRemoteImagePort(final RemoteImageImport remote) {
        this.remote = remote;
    }

    /** @return whether the import is enabled. */
    public boolean enabled() {
        return remote != null;
    }

    @Override
    public byte[] fetch(final String url) {
        if (remote == null) {
            throw new RemoteImageException(RemoteImageException.Reason.FORBIDDEN, "The image import is disabled.");
        }
        try {
            return remote.fetch(url);
        } catch (RemoteImageImportException e) {
            throw new RemoteImageException(RemoteImageException.Reason.valueOf(e.getReason().name()), e.getMessage(),
                    e);
        }
    }
}
