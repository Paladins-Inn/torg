/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events;

import de.paladinsinn.torg.core.security.domain.event.UserProfileClosed;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRolesChanged;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.domain.event.JudgeRoleLost;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;

/**
 * Turns the events of the shared user profiles of torg-security into the domain event {@link JudgeRoleLost} of the
 * DCIS (ADR-060, ADR-064). torg-security publishes its events synchronously in the transaction of the change, on every
 * path that changes roles (a change, a resignation, a reload, the synchronisation at a login, and the role check of an
 * API key) and when it closes an account. A profile that loses the role {@code judge}, and a closed profile that held
 * it, releases its arbitrations in the same transaction: if that fails, the change of the profile fails as well.
 *
 * @author klenkes74
 * @since 4.0.0
 */
@Slf4j
@RequiredArgsConstructor
public class UserProfileEventListener {
    /** The role group of the judges in the shared profile. */
    static final String JUDGE = UserRole.JUDGE.getGroup();

    @NonNull
    private final DcisEventPort events;

    /**
     * @param event the change of the roles of a shared profile.
     */
    @EventListener
    public void onRolesChanged(final UserProfileRolesChanged event) {
        if (event.lost(JUDGE)) {
            log.info("User profile lost the role JUDGE. profile={}, cause={}", event.profileId(), event.cause());
            events.publish(new JudgeRoleLost(event.profileId()));
        }
    }

    /**
     * @param event the closing of a shared profile.
     */
    @EventListener
    public void onClosed(final UserProfileClosed event) {
        if (event.roles().contains(JUDGE)) {
            log.info("Closed user profile held the role JUDGE. profile={}", event.profileId());
            events.publish(new JudgeRoleLost(event.profileId()));
        }
    }
}
