/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.api.security.ProfileCatalogRepeatPermission;
import de.paladinsinn.torg.codex.application.port.in.CatalogRepeated;
import de.paladinsinn.torg.codex.domain.event.DomainEvent;
import de.paladinsinn.torg.core.application.message.UserToastRequested;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The caller of the repeated events of the factions and cosms: the toast and the permission (ADR-024, ADR-025). */
class CatalogRepeatToastTest {
    private static final UUID CALLER = new UUID(1, 1);

    private final List<Object> published = new ArrayList<>();
    private final EditorialToastListener listener = new EditorialToastListener(published::add);

    @BeforeEach
    void signIn() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("user", "x",
                List.of(new UserProfileAuthority(CALLER))));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void onlyTheCallerSeesTheToast() {
        listener.on(new DomainEvent<>(CatalogRepeated.TYPE, new CatalogRepeated(2, CALLER)));
        listener.on(new DomainEvent<>(CatalogRepeated.TYPE, new CatalogRepeated(2, new UUID(1, 2))));

        assertThat(published).containsExactly(UserToastRequested.of(UserToastRequested.Severity.SUCCESS,
                "catalog-events-repeated"));
    }

    @Test
    void aProfileWithoutTheRoleIsNoPermittedCaller() {
        assertThat(new ProfileCatalogRepeatPermission().permittedCaller()).isEmpty();
    }
}
