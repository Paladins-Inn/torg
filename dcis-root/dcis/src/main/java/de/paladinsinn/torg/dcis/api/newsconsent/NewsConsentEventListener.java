/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.newsconsent;

import de.paladinsinn.torg.core.security.domain.event.UserProfileClosed;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentCommand;
import de.paladinsinn.torg.dcis.application.service.NewsConsentRecorder;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;

/**
 * Keeps the evidences of the consents to the naming of operatives up to date (ADR-041). The listener is synchronous, so
 * everything joins the transaction of the change: if it fails, neither the change of the operative nor the closing of
 * the account takes place.
 *
 * @author klenkes74
 * @since 4.2.0
 */
@RequiredArgsConstructor
public class NewsConsentEventListener {
    @NonNull
    private final NewsConsentRecorder recorder;
    @NonNull
    private final NewsConsentCommand consents;

    /**
     * @param event the change of an operative.
     */
    @EventListener
    public void on(final OperativeEvent event) {
        recorder.record(event);
    }

    /**
     * The closing of the account of a handler ends the consents of the operatives.
     *
     * @param event the closing of a shared user profile of {@code torg-security} (ADR-064).
     */
    @EventListener
    public void onClosed(final UserProfileClosed event) {
        consents.endForClosedAccount(event.profileId(), event.actorProfileId());
    }
}
