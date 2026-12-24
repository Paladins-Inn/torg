/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.application.port.in.ArbitrationBlacklistNotice;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.service.HistoryService;
import de.paladinsinn.torg.dcis.application.service.UserProfileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Clock;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The user profile use cases get the note of the arbitrations when they are wired, and none otherwise (ADR-060).
 */
class UserProfileConfigurationNoticeTest {
    private final UserProfileConfiguration configuration = new UserProfileConfiguration();
    private final Clock clock = Clock.systemUTC();

    @SuppressWarnings("unchecked")
    private UserProfileService service(final ArbitrationBlacklistNotice available) {
        ObjectProvider<ArbitrationBlacklistNotice> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable(any(Supplier.class))).thenAnswer(call ->
                available != null ? available : ((Supplier<?>) call.getArgument(0)).get());
        return configuration.userProfileService(mock(UserProfilePersistencePort.class),
                mock(IdentityProviderRolePort.class),
                new HistoryService(mock(HistoryPersistencePort.class), (key, arguments) -> key, clock), clock,
                mock(CatalogReferencePort.class), DcisEventPort.NONE, provider);
    }

    @Test
    void withoutArbitrationsTheServiceNotesNothing() {
        assertThat(service(null)).isNotNull();
    }

    @Test
    void withArbitrationsTheServiceUsesTheirNote() {
        assertThat(service(ArbitrationBlacklistNotice.NONE)).isNotNull();
    }
}
