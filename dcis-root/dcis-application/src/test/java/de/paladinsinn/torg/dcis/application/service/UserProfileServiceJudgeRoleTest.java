/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.JudgeRoleLost;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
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

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.TEXTS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Every change that takes the role {@code JUDGE} from a user profile publishes {@link JudgeRoleLost} in the transaction
 * of the change, so the arbitrations of the former judge get a new preceding judge (ADR-056, ADR-060). Also the
 * history entries of the system and the use cases of the arbitrations ({@link HistoryService#actionEntryFor}).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UserProfileServiceJudgeRoleTest {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    @Mock
    private UserProfilePersistencePort persistence;
    @Mock
    private IdentityProviderRolePort identityProvider;
    @Mock
    private HistoryPersistencePort historyPersistence;
    @Mock
    private CatalogReferencePort catalog;

    private ArbitrationFixtures.RecordingEvents events;
    private HistoryService history;
    private UserProfileService service;
    private UserProfile judge;
    private OperativeCaller judgeCaller;

    @BeforeEach
    void setUp() {
        events = new ArbitrationFixtures.RecordingEvents();
        history = new HistoryService(historyPersistence, TEXTS, CLOCK);
        service = new UserProfileService(persistence, identityProvider, new UserProfilePolicy(), history, CLOCK,
                catalog, events);
        judge = UserProfile.newFor(ISSUER, "sub-syn-judge", "syn-judge", "SYN Judge", null,
                EnumSet.of(UserRole.HANDLER, UserRole.JUDGE), CLOCK).toBuilder().version(1).build();
        judgeCaller = new OperativeCaller("syn-judge", Set.of("HANDLER", "JUDGE"), ISSUER, "sub-syn-judge",
                judge.getId());
        when(persistence.findById(judge.getId())).thenReturn(Optional.of(judge));
        when(persistence.findByIdentity(ISSUER, "sub-syn-judge")).thenReturn(Optional.of(judge));
        when(persistence.findByUserName("syn-judge")).thenReturn(Optional.of(judge));
        when(persistence.save(any(), any())).thenAnswer(call -> call.getArgument(0));
        when(identityProvider.replaceRoles(any(), any())).thenReturn(judge.getRoles());
    }

    @Test
    void theNewConstructorRejectsAMissingPublisher() {
        UserProfilePolicy policy = new UserProfilePolicy();
        assertThatNullPointerException().isThrownBy(() -> new UserProfileService(persistence, identityProvider,
                policy, history, CLOCK, catalog, null));
    }

    @Test
    void aResignationOfTheRoleJudgePublishesTheLoss() {
        service.resign(judge.getId(), UserRole.JUDGE, 1, judgeCaller);

        assertThat(events.published).containsExactly(new JudgeRoleLost(judge.getId()));
    }

    @Test
    void anAdminWhoRemovesTheRoleJudgePublishesTheLossAndOtherChangesDoNot() {
        OperativeCaller admin = new OperativeCaller("syn-admin", Set.of("ADMIN"), UUID.randomUUID());

        service.changeRoles(judge.getId(), Set.of(UserRole.HANDLER, UserRole.JUDGE, UserRole.COMMANDER), null, null,
                admin);
        assertThat(events.published).isEmpty();

        service.changeRoles(judge.getId(), Set.of(UserRole.HANDLER), null, null, admin);
        assertThat(events.published).containsExactly(new JudgeRoleLost(judge.getId()));
    }

    @Test
    void aFailingReassignmentRollsTheRoleChangeBack() {
        service = new UserProfileService(persistence, identityProvider, new UserProfilePolicy(), history, CLOCK,
                catalog, event -> {
                    throw new IllegalStateException("syn reassignment failed");
                });

        assertThatThrownBy(() -> service.resign(judge.getId(), UserRole.JUDGE, 1, judgeCaller))
                .isInstanceOf(IllegalStateException.class);
        verify(identityProvider).replaceRoles(judge.getSubject(), judge.getRoles());
    }

    @Test
    void theDeactivationOfAJudgePublishesTheLossAndOfOthersNot() {
        OperativeCaller admin = new OperativeCaller("syn-admin", Set.of("ADMIN"), UUID.randomUUID());
        UserProfile handler = UserProfile.newFor(ISSUER, "sub-syn-handler", "syn-handler", null, null,
                EnumSet.of(UserRole.HANDLER), CLOCK);
        when(persistence.findById(handler.getId())).thenReturn(Optional.of(handler));

        service.delete(handler.getId(), admin);
        assertThat(events.published).isEmpty();

        service.delete(judge.getId(), admin);
        assertThat(events.published).containsExactly(new JudgeRoleLost(judge.getId()));
    }

    @Test
    void aReloadThatRevokesTheRoleJudgePublishesTheLoss() {
        OperativeCaller admin = new OperativeCaller("syn-admin", Set.of("ADMIN"), UUID.randomUUID());
        when(identityProvider.roles(judge.getSubject())).thenReturn(Set.of(UserRole.HANDLER, UserRole.JUDGE),
                Set.of(UserRole.HANDLER));

        service.reloadRoles(judge.getId(), admin);
        assertThat(events.published).isEmpty();

        service.reloadRoles(judge.getId(), admin);
        assertThat(events.published).containsExactly(new JudgeRoleLost(judge.getId()));
    }

    @Test
    void aLoginWithoutTheRoleJudgePublishesTheLoss() {
        service.signIn(new LoginIdentity(ISSUER, "sub-syn-judge", "syn-judge-renamed", null, null,
                Set.of("HANDLER", "JUDGE")));
        assertThat(events.published).isEmpty();

        service.signIn(new LoginIdentity(ISSUER, "sub-syn-judge", "syn-judge", null, null, Set.of("HANDLER")));
        assertThat(events.published).containsExactly(new JudgeRoleLost(judge.getId()));
    }

    @Test
    void theEntriesOfTheArbitrationsNameTheTypeAndTheObjects() {
        HistoryOwner owner = new HistoryOwner(HistoryOwnerType.ARBITRATION, UUID.randomUUID(), null);
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        assertThat(history.actionEntryFor(owner, HistoryAction.JUDGE_MISSING, ArbitrationAssignmentService.SYSTEM)
                .getData()).isEqualTo("No judge could be assigned to the arbitration");
        assertThat(history.actionEntryFor(owner, HistoryAction.BLOCK_ADDED, judgeCaller, first, second))
                .satisfies(entry -> {
                    assertThat(entry.getData()).isEqualTo("Added user pair " + first + " and " + second
                            + " to the blocklist");
                    assertThat(entry.getCreator()).isEqualTo(judge.getId());
                    assertThat(entry.getOwnerId()).isEqualTo(owner.id());
                });
    }
}
