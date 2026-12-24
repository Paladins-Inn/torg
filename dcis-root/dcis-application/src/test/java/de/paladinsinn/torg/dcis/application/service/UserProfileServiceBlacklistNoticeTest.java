/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.ArbitrationBlacklistNotice;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.TEXTS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * A new blacklist entry reaches the arbitrations in the transaction of the change; entries that exist already do not
 * (F48, ADR-060).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UserProfileServiceBlacklistNoticeTest {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    @Mock
    private UserProfilePersistencePort persistence;
    @Mock
    private IdentityProviderRolePort identityProvider;
    @Mock
    private HistoryPersistencePort historyPersistence;
    @Mock
    private CatalogReferencePort catalog;

    private Recording notice;
    private UserProfileService service;
    private UserProfile owner;
    private UserProfile blocked;
    private OperativeCaller caller;

    @BeforeEach
    void setUp() {
        notice = new Recording();
        service = new UserProfileService(persistence, identityProvider, new UserProfilePolicy(),
                new HistoryService(historyPersistence, TEXTS, CLOCK), CLOCK, catalog, DcisEventPort.NONE, notice);
        owner = UserProfile.newFor(ISSUER, "sub-syn-owner", "syn-owner", "SYN Owner", null,
                EnumSet.of(UserRole.HANDLER), CLOCK).toBuilder().version(1).build();
        blocked = UserProfile.newFor(ISSUER, "sub-syn-blocked", "syn-blocked", "SYN Blocked", null,
                EnumSet.of(UserRole.HANDLER, UserRole.JUDGE), CLOCK).toBuilder().publiclyVisible(true).build();
        caller = new OperativeCaller("syn-owner", Set.of("HANDLER"), ISSUER, "sub-syn-owner", owner.getId());
        when(persistence.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(persistence.findAllById(any())).thenAnswer(call -> {
            Collection<UUID> ids = call.getArgument(0);
            return ids.contains(blocked.getId()) ? List.of(blocked) : List.of();
        });
        when(persistence.save(any(), any())).thenAnswer(call -> call.getArgument(0));
    }

    private UserProfileChanges blocking(final Set<UUID> blacklist) {
        return new UserProfileChanges(1, "SYN Owner", false, blacklist, null);
    }

    @Test
    void theServiceNeedsTheNotice() {
        UserProfilePolicy policy = new UserProfilePolicy();
        HistoryService history = new HistoryService(historyPersistence, TEXTS, CLOCK);
        assertThatNullPointerException().isThrownBy(() -> new UserProfileService(persistence, identityProvider,
                policy, history, CLOCK, catalog, DcisEventPort.NONE, null));
    }

    @Test
    void aNewBlacklistEntryIsReportedToTheArbitrationsOnce() {
        service.update(owner.getId(), blocking(Set.of(blocked.getId())), null, caller);

        assertThat(notice.noted).containsExactly(owner.getId() + ">" + Set.of(blocked.getId()));
    }

    @Test
    void anEntryThatExistsAlreadyAndAChangeWithoutBlacklistReportNothing() {
        owner = owner.toBuilder().blacklist(Set.of(blocked.getId())).build();
        when(persistence.findById(owner.getId())).thenReturn(Optional.of(owner));

        service.update(owner.getId(), blocking(Set.of(blocked.getId())), null, caller);
        service.update(owner.getId(), blocking(Set.of()), null, caller);

        assertThat(notice.noted).isEmpty();
    }

    @Test
    void theQueryAsksTheArbitrationsForTheVisibleProfile() {
        assertThat(service.arbitrationsKeepingJudge(owner.getId(), Set.of(blocked.getId()), caller))
                .containsExactly(notice.stays);
    }

    @Test
    void theQueryAnswersLikeAMissingProfileForAHiddenOne() {
        UUID stranger = UUID.randomUUID();
        when(persistence.findById(stranger)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.arbitrationsKeepingJudge(stranger, Set.of(blocked.getId()), caller))
                .isInstanceOf(UserProfileNotFoundException.class);
    }

    @Test
    void theServiceWithoutArbitrationsNotesNothing() {
        service = new UserProfileService(persistence, identityProvider, new UserProfilePolicy(),
                new HistoryService(historyPersistence, TEXTS, CLOCK), CLOCK, catalog, DcisEventPort.NONE);

        service.update(owner.getId(), blocking(Set.of(blocked.getId())), null, caller);

        assertThat(service.arbitrationsKeepingJudge(owner.getId(), Set.of(blocked.getId()), caller)).isEmpty();
    }

    /** Records the reports; the arbitration of the answer is fixed. */
    private static final class Recording implements ArbitrationBlacklistNotice {
        private final UUID stays = UUID.fromString("00000000-0000-4000-8000-0000000000b1");
        private final java.util.ArrayList<String> noted = new java.util.ArrayList<>();

        @Override
        public List<UUID> affected(final UUID party, final Collection<UUID> blocked) {
            return List.of(stays);
        }

        @Override
        public List<UUID> judgesStay(final OperativeCaller caller, final UUID party, final Collection<UUID> blocked) {
            noted.add(party + ">" + Set.copyOf(blocked));
            return List.of(stays);
        }
    }
}
